const { chromium } = require('playwright');

(async () => {
    console.log('Launching Chromium...');

    const browser = await chromium.launch({
        headless: false,
        // AppLocker blocks Playwright's bundled Chromium; use the signed system Chrome.
        channel: process.env.CHROME_CHANNEL || 'chrome'
    });

    console.log('Chromium launched');

    const page = await browser.newPage();

    await page.goto('https://demo.playwright.dev/todomvc/', {
        waitUntil: 'domcontentloaded'
    });

    console.log('Page title:', await page.title());

    await page.waitForTimeout(10000);

    await browser.close();
})();
