import { defineConfig, devices } from '@playwright/test';
import fs from 'node:fs';
import path from 'node:path';

/** Optional project files - referenced only when they actually exist. */
const optional = (rel: string) =>
  fs.existsSync(path.join(__dirname, rel)) ? rel : undefined;

const GLOBAL_SETUP = optional('./src/test/playwright/global-setup.ts');
const GLOBAL_TEARDOWN = optional('./src/test/playwright/global-teardown.ts');

/**
 * Base URL for the application under test.
 * Mirrors `webUrlTest` from src/main/resources/test.properties.
 * Override with:  $env:BASE_URL="https://..." ; npm run test:bosch
 */
const BASE_URL = process.env.BASE_URL ?? 'https://www.bosch-home.in/';

/**
 * Corporate proxy, mirroring the <proxies> block in settings.xml.
 * The PAC script (http://xyz.com/xyz.pac) resolves to rb-proxy-in.bosch.com:8080,
 * and Chromium/Firefox/WebKit launched by Playwright do NOT evaluate the PAC, so
 * the proxy has to be passed explicitly.
 *
 * Precedence:  PLAYWRIGHT_PROXY  >  HTTPS_PROXY  >  HTTP_PROXY  >  corporate default
 * Disable entirely with:  $env:NO_PROXY_MODE="1"
 */
const PROXY_SERVER =
  process.env.PLAYWRIGHT_PROXY ??
  process.env.HTTPS_PROXY ??
  process.env.HTTP_PROXY ??
  'http://rb-proxy-in.bosch.com:8080';

/** Comma-separated (Playwright), unlike the pipe-separated form Maven uses. */
const PROXY_BYPASS =
  process.env.PLAYWRIGHT_PROXY_BYPASS ??
  'localhost,127.0.0.1,*.bosch.com,*.internal';

const PROXY_DISABLED = process.env.NO_PROXY_MODE === '1';

/**
 * Browser channel used for the `chromium` project.
 * `chrome` / `msedge` resolve to the locally installed, code-signed browser in
 * C:\Program Files, which is the only location AppLocker permits here.
 */
const CHROME_CHANNEL = process.env.CHROME_CHANNEL ?? 'chrome';

const proxyConfig = PROXY_DISABLED
  ? undefined
  : { server: PROXY_SERVER, bypass: PROXY_BYPASS };

console.log(
  PROXY_DISABLED
    ? '[proxy] disabled (NO_PROXY_MODE=1)'
    : `[proxy] ${PROXY_SERVER}  bypass=${PROXY_BYPASS}`,
);

/**
 * See https://playwright.dev/docs/test-configuration.
 */
export default defineConfig({
  /**
   * Points at the real Playwright test folder so the Playwright Test MCP server
   * (`test_list` / `test_run`, used by the playwright-test-healer agent) can
   * actually discover BoschOnlineShop.spec.ts.
   */
  testDir: './src/test/playwright/tests',
  testMatch: '**/*.spec.ts',



  /* Checkout flows are stateful - keep them serial. */
  fullyParallel: false,
  forbidOnly: !!process.env.CI,
//  retries: process.env.CI ? 2 : 1,
  retries:0,
  workers: 1,

  timeout: 120_000,
  expect: { timeout: 20_000 },

  /* Stamps Reports/current-run-id.txt and starts the shared MCP server. */
  globalSetup: GLOBAL_SETUP,
  /* Stops the shared MCP server, clears the auto-fix lock. */
  globalTeardown: GLOBAL_TEARDOWN,

  reporter: [
    ['list'],
    ['html', { outputFolder: 'playwright-report', open: 'never' }],
    ['json', { outputFile: 'Reports/playwright-results.json' }],
    /*
     * Failure analysis intentionally has NO Playwright-side reporter:
     * self-healing writes Reports/healing-log.json and
     * Reports/healing-failed-log.json in the existing Java schema, so
     * run-failure-analysis.bat (mvn exec:java@failure-analysis) builds the
     * review dashboard for Playwright runs exactly as for Selenium runs.
     */
  ],

  use: {
    baseURL: BASE_URL,
   // proxy: proxyConfig,
    /* Corporate proxies terminate TLS, so the cert chain is re-signed. */
    ignoreHTTPSErrors: true,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    video: 'retain-on-failure',
    actionTimeout: 30_000,
    navigationTimeout: 60_000,
    headless: false,

    /**
     * Matches a maximised 1080p desktop browser. At the previous 1440x900 the
     * consentmanager dialog (381px tall) covered 42% of the viewport and its
     * `overflow:auto` made the lower half appear clipped compared with a manual
     * session.
     */
    viewport: { width: 1920, height: 1080 },
  },

  projects: [
    {
      name: 'chromium',
      /**
       * AppLocker on the corporate image blocks unsigned DLLs (chrome_elf.dll)
       * from any user-writable path, so Playwright's downloaded Chromium under
       * %LOCALAPPDATA%\ms-playwright - or any copy inside the repo - refuses to
       * start. The system Google Chrome in C:\Program Files is whitelisted, so
       * drive that instead. Override with CHROME_CHANNEL / CHROME_PATH.
       */
      use: {
        ...devices['Desktop Chrome'],
        channel: process.env.CHROME_PATH ? undefined : CHROME_CHANNEL,
        launchOptions: process.env.CHROME_PATH
          ? { executablePath: process.env.CHROME_PATH }
          : {},
      },
    },
    {
      name: 'firefox',
      use: { ...devices['Desktop Firefox'] },
    },
    {
      name: 'webkit',
      use: { ...devices['Desktop Safari'] },
    },
  ],
});
