#!/usr/bin/env node
/**
 * tools/codegen-locators.js
 *
 * Runs resolve + inject for one generated Page Object, forwarding every
 * argument to both steps (npm script chaining cannot do this).
 *
 *   npm run codegen:locators
 *   npm run codegen:locators -- --page BoschOnlineShop
 */

const path = require('path');
const { spawnSync } = require('child_process');

const forwarded = process.argv.slice(2);

for (const script of ['resolve-locators.js', 'inject-locators.js']) {

    const result = spawnSync(
        process.execPath,
        [path.join(__dirname, script), ...forwarded],
        { stdio: 'inherit' }
    );

    if (result.status !== 0) {
        process.exit(result.status ?? 1);
    }
}

