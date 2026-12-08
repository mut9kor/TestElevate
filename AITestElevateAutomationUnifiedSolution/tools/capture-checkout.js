#!/usr/bin/env node
/**
 * tools/capture-checkout.js
 *
 * Focused snapshot capture for the states the generic walkthrough cannot
 * reach reliably: the location drawer, the checkout shipping form, the
 * delivery step and the payment step.
 *
 * The clicks here are throwaway - only the DOM digests are kept, and the
 * locators are still resolved offline by tools/resolve-locators.js.
 *
 * Usage:
 *   node tools/capture-checkout.js
 *   node tools/capture-checkout.js --headed
 */

const fs = require('fs');
const path = require('path');
const { chromium } = require('@playwright/test');
const { DIGEST_FUNCTION } = require('./dom-digest');
const { parseArgs, resolveTarget, ROOT } = require('./metadata');

const SEARCH_URL =
    'https://www.bosch-home.in/en/search?term=Series+6+washing+machine&empathyOrigin=search_box&tab=shop';
const CART_URL = 'https://www.bosch-home.in/en/checkout/cart';

const TEST_DATA = path.join(
    ROOT, 'src', 'main', 'resources', 'TestDataPlaywright', 'TestEnvironment', 'testdata.json'
);

(async () => {

    const args = parseArgs(process.argv);
    const target = resolveTarget({ ...args, page: args.page || 'BoschOnlineShopPage' });
    const snapshotsDir = target.snapshotsDir;
    fs.mkdirSync(snapshotsDir, { recursive: true });

    const data = JSON.parse(fs.readFileSync(TEST_DATA, 'utf-8')).TC_0001;

    const proxyServer =
        process.env.PLAYWRIGHT_PROXY ||
        process.env.HTTPS_PROXY ||
        process.env.HTTP_PROXY ||
        'http://rb-proxy-in.bosch.com:8080';

    const proxy = process.env.NO_PROXY_MODE === '1'
        ? undefined
        : { server: proxyServer, bypass: 'localhost,127.0.0.1,*.internal' };

    const browser = await chromium.launch({
        proxy,
        headless: !args.headed,
        channel: process.env.CHROME_CHANNEL || 'chrome',
    });

    const context = await browser.newContext({
        ignoreHTTPSErrors: true,
        viewport: { width: 1920, height: 1080 },
    });

    const page = await context.newPage();
    const digestFn = eval(`(${DIGEST_FUNCTION})`);

    const log = (message) => console.log(`[capture-checkout] ${message}`);

    const dump = async (file) => {
        const digest = await page.evaluate(digestFn);
        fs.writeFileSync(
            path.join(snapshotsDir, `${file}.json`),
            JSON.stringify(digest, null, 2),
            'utf-8'
        );
        log(`${file}: ${digest.candidates.length} candidate(s) @ ${digest.url}`);
        return digest;
    };

    try {
        /* ---------------------------------------------------------- */
        /* cookie banner                                               */
        /* ---------------------------------------------------------- */
        await page.goto('https://www.bosch-home.in/en', { waitUntil: 'domcontentloaded', timeout: 90_000 });
        await page.waitForTimeout(5_000);

        await page.getByRole('button', { name: 'Accept all' }).first()
            .click({ timeout: 20_000 })
            .catch(() => log('cookie banner not shown'));

        /* ---------------------------------------------------------- */
        /* product -> cart                                             */
        /* ---------------------------------------------------------- */
        await page.goto(SEARCH_URL, { waitUntil: 'domcontentloaded', timeout: 90_000 });
        await page.waitForTimeout(8_000);

        const addToCart = page.locator('[data-testid="add-to-cart-button"]').first();
        await addToCart.waitFor({ state: 'visible', timeout: 60_000 });
        await addToCart.scrollIntoViewIfNeeded().catch(() => { });
        await addToCart.click({ timeout: 30_000, force: true });
        log('added first result to cart');
        await page.waitForTimeout(8_000);

        await dump('07-continue-to-cart');

        await page.goto(CART_URL, { waitUntil: 'domcontentloaded', timeout: 90_000 });
        await page.waitForTimeout(8_000);
        await dump('08-your-location');

        /* ---------------------------------------------------------- */
        /* location drawer -> pin code                                 */
        /* ---------------------------------------------------------- */
        await page.locator('[data-testid="location-selector"]').first()
            .click({ timeout: 30_000 })
            .catch(() => log('location selector not clickable'));
        await page.waitForTimeout(4_000);

        const pin = page.getByRole('textbox', { name: 'Enter pin code' }).first();
        await pin.waitFor({ state: 'visible', timeout: 30_000 });
        await dump('09-post-code');

        await pin.fill(String(data.postCode));
        await page.waitForTimeout(1_000);
        await dump('10-apply-pin-code');

        await page.getByRole('button', { name: 'Apply pin code' }).first()
            .click({ timeout: 30_000 });
        await page.waitForTimeout(8_000);
        await dump('11-continue-to-checkout');

        /* ---------------------------------------------------------- */
        /* checkout -> shipping form                                   */
        /* ---------------------------------------------------------- */
        await page.locator('[data-testid="continue-button"]').first()
            .click({ timeout: 30_000 })
            .catch(async () => {
                await page.getByRole('button', { name: 'Continue to Checkout' }).first().click({ timeout: 30_000 });
            });

        await page.waitForLoadState('domcontentloaded', { timeout: 60_000 }).catch(() => { });
        await page.waitForTimeout(12_000);

        const shipping = await dump('12-shipping-information');

        log('--- shipping page candidates ---');
        for (const c of shipping.candidates) {
            if (['input', 'select', 'textarea', 'button'].includes(c.tag) || c.role === 'heading') {
                log(`${c.tag} | ${c.role} | name="${c.name}" | testId=${c.testId} | label="${c.label}" | ph="${c.placeholder}"`);
            }
        }

    } catch (error) {
        console.error('[capture-checkout] failed:', String(error).split('\n')[0]);
        await page.screenshot({ path: path.join(snapshotsDir, 'capture-failure.png') }).catch(() => { });
    } finally {
        await browser.close();
    }
})();

