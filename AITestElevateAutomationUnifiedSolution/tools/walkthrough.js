#!/usr/bin/env node
/**
 * tools/walkthrough.js
 *
 * Drives a generated flow end to end and dumps one DOM digest per step,
 * producing exactly the artifacts the MCP walkthrough would produce:
 *
 *   src/test/playwright/locators/snapshots/<Page>/<NN>-<slug>.json
 *   src/test/playwright/locators/snapshots/<Page>/walkthrough-report.json
 *
 * Use this when the Playwright MCP server cannot be driven interactively
 * (corporate proxy, stale server, no interactive browser). The exploratory
 * clicks made here are throwaway - only the digests are kept, and locators
 * are still resolved offline by tools/resolve-locators.js.
 *
 * Usage:
 *   node tools/walkthrough.js --page BoschOnlineShopPage
 *   node tools/walkthrough.js --page BoschOnlineShopPage --headed
 *   node tools/walkthrough.js --page BoschOnlineShopPage --testcase TC_0001
 */

const fs = require('fs');
const path = require('path');
const { chromium } = require('@playwright/test');
const { DIGEST_FUNCTION } = require('./dom-digest');
const { parseArgs, resolveTarget, loadAliases, namesFor, ROOT } = require('./metadata');

const TEST_DATA_ROOT = path.join(ROOT, 'src', 'main', 'resources', 'TestDataPlaywright');

/* ------------------------------------------------------------------ */
/* helpers                                                             */
/* ------------------------------------------------------------------ */

const slug = (value) =>
    String(value)
        .toLowerCase()
        .replace(/[^a-z0-9]+/g, '-')
        .replace(/^-|-$/g, '');

const camel = (value) =>
    String(value)
        .replace(/[^a-zA-Z0-9]+(.)/g, (_m, c) => c.toUpperCase())
        .replace(/^[A-Z]/, (c) => c.toLowerCase());

const pad = (n) => String(n).padStart(2, '0');

/** Test data for the running test case, keyed exactly like the spec. */
function loadTestData(testCase) {

    const env = process.env.TEST_ENV === 'PreProd'
        ? 'PreProdEnvironment'
        : 'TestEnvironment';

    const file = path.join(TEST_DATA_ROOT, env, 'testdata.json');

    if (!fs.existsSync(file)) return {};

    const all = JSON.parse(fs.readFileSync(file, 'utf-8'));

    return all[testCase] || {};
}

/**
 * Best-effort *live* element lookup, used only to move through the flow.
 * Never written to disk - the resolver decides the real locator.
 *
 * `method.searchNames` holds the Excel wording first, then any aliases from
 * <Base>.aliases.json, so a field the site labels differently ("Enter pin
 * code" vs. "Post Code") is still reachable. Names are tried in order, so
 * the canonical name always wins when both are present on the page.
 *
 * The whole set is polled rather than probed once: this site hydrates its
 * search grid and its checkout drawers after `domcontentloaded`, so a
 * single-shot lookup reports ELEMENT_NOT_FOUND_LIVE for elements that
 * appear a second later.
 */
async function findLive(page, method, timeout = 20_000) {

    const role = method.role;
    const names = method.searchNames && method.searchNames.length
        ? method.searchNames
        : [method.elementName];

    const deadline = Date.now() + timeout;

    do {
        for (const name of names) {

            const attempts = [];

            if (role) {
                attempts.push(page.getByRole(role, { name, exact: true }));
                attempts.push(page.getByRole(role, { name }));
            }

            /* The Excel wording says "button" for elements the site renders
               as links (cart drawer, checkout drawer), so the interactive
               roles are tried as well - the resolver still decides the real
               locator from the digest. */
            for (const fallbackRole of ['link', 'button', 'combobox', 'textbox']) {
                if (fallbackRole === role) continue;
                attempts.push(page.getByRole(fallbackRole, { name, exact: true }));
                attempts.push(page.getByRole(fallbackRole, { name }));
            }

            attempts.push(page.getByLabel(name, { exact: true }));
            attempts.push(page.getByLabel(name));
            attempts.push(page.getByPlaceholder(name));
            attempts.push(page.getByText(name, { exact: true }));
            attempts.push(page.getByText(name));

            for (const candidate of attempts) {

                const visible = candidate.locator('visible=true').first();

                if (await visible.count().catch(() => 0)) {
                    return visible;
                }
            }
        }

        await page.waitForTimeout(1_000);

    } while (Date.now() < deadline);

    return null;
}

/**
 * Click that survives sticky headers, chat widgets and carousel tiles.
 *
 * The clicks made here only exist to advance the flow - the digests are the
 * real output - so falling back to a forced click and finally to a
 * dispatched event is acceptable, and much better than blocking the
 * remaining steps on an overlay that the resolver does not care about.
 */
async function robustClick(element, timeout = 15_000) {

    try {
        await element.click({ timeout });
        return 'click';
    } catch (first) {

        try {
            await element.click({ timeout: 5_000, force: true });
            return 'force-click';
        } catch (second) {
            await element.dispatchEvent('click');
            return 'dispatch-click';
        }
    }
}

/** Value the step needs, taken from test data or the CLI overrides. */
function valueFor(method, data, args) {

    if (!method.requiresValue) return null;

    const key = camel(method.elementName);

    if (data[key] !== undefined) return data[key];

    if (method.action === 'search' && args.search) return args.search;
    if (method.action === 'addToCart' && args.product) return args.product;

    return null;
}

/* ------------------------------------------------------------------ */
/* main                                                                */
/* ------------------------------------------------------------------ */

(async () => {

    const args = parseArgs(process.argv);
    const target = resolveTarget(args);
    const metadata = target.metadata;

    const testCase = args.testcase && args.testcase !== true ? args.testcase : 'TC_0001';
    const data = loadTestData(testCase);

    const snapshotsDir = target.snapshotsDir;
    fs.mkdirSync(snapshotsDir, { recursive: true });

    /* Site wording that differs from the Excel wording, e.g.
       "Post Code" -> "Enter pin code". Optional file. */
    const aliases = loadAliases(target);
    const aliasCount = Object.keys(aliases).length;

    const proxyServer =
        process.env.PLAYWRIGHT_PROXY ||
        process.env.HTTPS_PROXY ||
        process.env.HTTP_PROXY ||
        'http://rb-proxy-in.bosch.com:8080';

    const proxy = process.env.NO_PROXY_MODE === '1'
        ? undefined
        : { server: proxyServer, bypass: 'localhost,127.0.0.1,*.internal' };

    console.log(`[walkthrough] page  : ${metadata.page}`);
    console.log(`[walkthrough] url   : ${metadata.baseUrl}`);
    console.log(`[walkthrough] proxy : ${proxy ? proxy.server : 'disabled'}`);
    console.log(`[walkthrough] alias : ${aliasCount ? `${aliasCount} entr(y/ies)` : 'none'}`);

    const browser = await chromium.launch({
        proxy,
        headless: !args.headed,
        // AppLocker blocks Playwright's bundled Chromium; use the signed system Chrome.
        channel: process.env.CHROME_CHANNEL || 'chrome',
    });

    const context = await browser.newContext({
        ignoreHTTPSErrors: true,
        viewport: { width: 1920, height: 1080 },
    });

    const page = await context.newPage();

    const digestFn = eval(`(${DIGEST_FUNCTION})`);

    const captured = [];
    const failures = [];
    let blockedAt = null;

    try {
        await page.goto(metadata.baseUrl, { waitUntil: 'domcontentloaded', timeout: 90_000 });
        await page.waitForTimeout(5_000);

        for (const method of metadata.methods) {

            method.searchNames = namesFor(method, aliases);

            const label = `${pad(method.order)}-${slug(method.elementName)}`;

            /* 1. wait for the step's element first, so the digest below is
                  taken against a hydrated page, not a half-rendered one. */
            const element = await findLive(page, method, Number(args.timeout) || 20_000);

            if (!element && method.action !== 'verifyPage') {
                failures.push({
                    step: method.order,
                    method: method.method,
                    elementName: method.elementName,
                    triedNames: method.searchNames,
                    phase: 'interact',
                    error: 'ELEMENT_NOT_FOUND_LIVE',
                    hint:
                        `Add the site's wording for "${method.elementName}" to ` +
                        `${path.basename(target.aliasesFile)} and re-run.`,
                });
                blockedAt = method;
                break;
            }

            /* 2. digest - the element is on screen */
            let digest;

            try {
                digest = await page.evaluate(digestFn);
            } catch (error) {
                failures.push({ step: method.order, phase: 'digest', error: String(error) });
                blockedAt = method;
                break;
            }

            const file = path.join(snapshotsDir, `${label}.json`);
            fs.writeFileSync(file, JSON.stringify(digest, null, 2), 'utf-8');

            captured.push({
                step: method.order,
                file: path.basename(file),
                url: digest.url,
                candidates: digest.candidates.length,
            });

            console.log(
                `[walkthrough] ${label}: ${digest.candidates.length} candidate(s) @ ${digest.url}`
            );

            /* 3. act, so the next step's page state exists */
            if (method.action === 'verifyPage') continue;

            const value = valueFor(method, data, args);

            try {
                await element.scrollIntoViewIfNeeded({ timeout: 10_000 }).catch(() => { });

                switch (method.action) {

                    case 'enterText':
                        await element.fill(String(value ?? ''), { timeout: 15_000 });
                        break;

                    case 'search':
                        await element.fill(String(value ?? ''), { timeout: 15_000 });
                        await element.press('Enter');
                        break;

                    case 'selectDropdown':
                        await element.selectOption({ label: String(value ?? '') }, { timeout: 15_000 })
                            .catch(async () => {
                                await robustClick(element);
                                await page
                                    .getByRole('option', { name: String(value ?? '') })
                                    .first()
                                    .click({ timeout: 15_000 });
                            });
                        break;

                    default:
                        await robustClick(element);
                }

                await page.waitForLoadState('domcontentloaded', { timeout: 60_000 }).catch(() => { });
                await page.waitForTimeout(Number(args.wait) || 3_000);

            } catch (error) {
                failures.push({
                    step: method.order,
                    method: method.method,
                    elementName: method.elementName,
                    phase: 'interact',
                    error: String(error).split('\n')[0],
                });
                blockedAt = method;
                break;
            }
        }

    } finally {

        const report = {
            page: metadata.page,
            baseUrl: metadata.baseUrl,
            testCase,
            totalSteps: metadata.methods.length,
            capturedSteps: captured.length,
            captured,
            failures,
            blockedAt: blockedAt
                ? { step: blockedAt.order, method: blockedAt.method, elementName: blockedAt.elementName }
                : null,
            walkedAt: new Date().toISOString(),
        };

        fs.writeFileSync(
            path.join(snapshotsDir, 'walkthrough-report.json'),
            JSON.stringify(report, null, 2),
            'utf-8'
        );

        await browser.close();

        console.log(
            `[walkthrough] captured ${captured.length}/${metadata.methods.length} step(s)` +
            (blockedAt ? ` - blocked at #${blockedAt.order} ${blockedAt.method}` : '')
        );
    }
})();














