#!/usr/bin/env node
/**
 * tools/capture-snapshot.js
 *
 * Fallback capture for environments where the Playwright MCP browser
 * cannot be driven interactively (for example behind a corporate proxy).
 *
 * It opens a URL with the same proxy settings as playwright.config.ts,
 * evaluates the shared DOM digest and writes it to
 * src/test/playwright/locators/snapshots/<Page>/<name>.json
 *
 * Usage:
 *   node tools/capture-snapshot.js --name 01-home --url https://example.com/
 *   node tools/capture-snapshot.js --name 01-home                # metadata baseUrl
 *   node tools/capture-snapshot.js --name 01-home --page BoschOnlineShop
 *
 * Prefer the MCP walkthrough (.github/prompts/playwright-locators.prompt.md)
 * when the browser can be driven interactively; this script only covers
 * pages reachable by a plain navigation.
 */

const fs = require('fs');
const path = require('path');
const { chromium } = require('@playwright/test');
const { DIGEST_FUNCTION } = require('./dom-digest');
const { parseArgs, resolveTarget } = require('./metadata');

(async () => {

    const args = parseArgs(process.argv);

    if (!args.name || args.name === true) {
        console.error(
            'Usage: node tools/capture-snapshot.js --name <NN-step> [--url <url>] [--page <Page>]'
        );
        process.exit(1);
    }

    const target = resolveTarget(args);
    const SNAPSHOTS_DIR = target.snapshotsDir;

    const url = args.url && args.url !== true ? args.url : target.metadata.baseUrl;

    if (!url) {
        console.error(`[capture-snapshot] No --url given and no baseUrl in ${target.file}`);
        process.exit(1);
    }

    const proxyServer =
        process.env.PLAYWRIGHT_PROXY ||
        process.env.HTTPS_PROXY ||
        process.env.HTTP_PROXY ||
        'http://rb-proxy-in.bosch.com:8080';

    const proxy = process.env.NO_PROXY_MODE === '1'
        ? undefined
        : { server: proxyServer, bypass: 'localhost,127.0.0.1,*.internal' };

    console.log(`[capture-snapshot] ${url}  proxy=${proxy ? proxy.server : 'disabled'}`);

    const browser = await chromium.launch({
        proxy,
        // AppLocker blocks Playwright's bundled Chromium; use the signed system Chrome.
        channel: process.env.CHROME_CHANNEL || 'chrome',
    });

    const context = await browser.newContext({
        ignoreHTTPSErrors: true,
        viewport: { width: 1920, height: 1080 },
    });

    const page = await context.newPage();

    try {
        await page.goto(url, { waitUntil: 'domcontentloaded', timeout: 90_000 });
        await page.waitForTimeout(Number(args.wait) || 4_000);

        const digest = await page.evaluate(eval(`(${DIGEST_FUNCTION})`));

        fs.mkdirSync(SNAPSHOTS_DIR, { recursive: true });

        const file = path.join(SNAPSHOTS_DIR, `${args.name}.json`);
        fs.writeFileSync(file, JSON.stringify(digest, null, 2), 'utf-8');

        console.log(`[capture-snapshot] ${digest.candidates.length} candidate(s) -> ${file}`);

    } finally {
        await browser.close();
    }
})();

