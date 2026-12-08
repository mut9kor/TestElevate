#!/usr/bin/env node
/**
 * tools/heal-accept.js
 *
 * Moves pending self-healing suggestions into the active overrides file,
 * the Playwright twin of LocatorRepository.acceptAllSuggestions() in Java.
 *
 * Only relevant when test.properties has:
 *   Self_Healing_Auto_Correct=approval
 *
 * INPUT   Reports/playwright-healing-suggestions.json
 * OUTPUT  src/test/playwright/locators/locator-overrides.json
 *
 * Selenium suggestions (Reports/healing-suggestions.json) are never touched.
 *
 * USAGE   npm run heal:accept
 */

const fs = require('fs');
const path = require('path');

const ROOT = process.cwd();
const SUGGESTIONS = path.join(ROOT, 'Reports', 'playwright-healing-suggestions.json');
const OVERRIDES = path.join(
    ROOT, 'src', 'test', 'playwright', 'locators', 'locator-overrides.json'
);

function read(file) {
    if (!fs.existsSync(file)) return {};
    try {
        return JSON.parse(fs.readFileSync(file, 'utf-8'));
    } catch (error) {
        console.error(`[heal-accept] Could not read ${file}: ${error.message}`);
        process.exit(1);
    }
}

function main() {

    const suggestions = read(SUGGESTIONS);
    const keys = Object.keys(suggestions);

    if (!keys.length) {
        console.log('[heal-accept] No pending suggestions.');
        return;
    }

    const overrides = read(OVERRIDES);

    for (const key of keys) {
        overrides[key] = { ...suggestions[key], status: 'accepted' };
    }

    fs.mkdirSync(path.dirname(OVERRIDES), { recursive: true });
    fs.writeFileSync(OVERRIDES, `${JSON.stringify(overrides, null, 2)}\n`, 'utf-8');
    fs.rmSync(SUGGESTIONS, { force: true });

    console.log(`[heal-accept] Accepted ${keys.length} suggestion(s) into ${OVERRIDES}`);
    for (const key of keys) console.log(`  - ${key}`);
}

main();


