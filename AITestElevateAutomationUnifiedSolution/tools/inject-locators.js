#!/usr/bin/env node
/**
 * tools/inject-locators.js
 *
 * Injects resolved locators into a generated Page Object. Works for any
 * page produced by the Java orchestrator.
 *
 * INPUT
 *   src/test/playwright/generation-metadata/<Page>.json
 *   src/test/playwright/locators/<Page>.locators.json
 *
 * TARGET
 *   src/test/playwright/pages/<Page>.ts
 *
 * USAGE
 *   node tools/inject-locators.js
 *   node tools/inject-locators.js --page BoschOnlineShop
 *
 * Only the constructor's locator assignments are rewritten. Method
 * bodies (DriverActions / expect) are never touched, so the file stays
 * safe to regenerate. Unresolved elements keep their `// TODO: MCP
 * locator` marker and their placeholder locator.
 */

const fs = require('fs');
const { parseArgs, resolveTarget } = require('./metadata');

/**
 * Converts a resolver selector (page.getByRole('button', { name: 'X', exact: true }))
 * into the SelectorSpec form the page objects declare, keeping the element
 * identity so DriverActions can heal / persist / auto-fix it.
 */
function toSelectorSpec(entry, method) {

    const selector = entry.selector;
    let spec = null;

    let match = selector.match(/getByTestId\((.+?)\)/);
    if (match) spec = `SelectorSpec.testId(${match[1]})`;

    if (!spec) {
        match = selector.match(
            /getByRole\((.+?),\s*\{\s*name:\s*(.+?),\s*exact:\s*true\s*\}\)/
        );
        if (match) spec = `SelectorSpec.role(${match[1]}, ${match[2]}).strict()`;
    }

    if (!spec) {
        match = selector.match(/getByRole\((.+?)\)/);
        if (match) spec = `SelectorSpec.role(${match[1]})`;
    }

    if (!spec) {
        match = selector.match(/getByLabel\((.+?)(?:,\s*\{\s*exact:\s*true\s*\})?\)/);
        if (match) spec = `SelectorSpec.label(${match[1]}).strict()`;
    }

    if (!spec) {
        match = selector.match(/getByPlaceholder\((.+?)(?:,\s*\{\s*exact:\s*true\s*\})?\)/);
        if (match) spec = `SelectorSpec.placeholder(${match[1]}).strict()`;
    }

    if (!spec) {
        match = selector.match(/locator\((.+?)\)/);
        if (match) spec = `SelectorSpec.css(${match[1]})`;
    }

    if (!spec) return null;

    if (/\.first\(\)\s*$/.test(selector)) spec += '.first()';

    const pageVerification = method.action === 'verifyPage';
    const name = String(entry.elementName).replace(/'/g, "\\'");

    return (
        `${spec}\n                .as(P, '${method.locator}', '${name}'` +
        `${pageVerification ? ', { pageVerification: true }' : ''})`
    );
}

function main() {

    const target = resolveTarget(parseArgs(process.argv));

    const metadata = target.metadata;
    const locatorsFile = target.locatorsFile;
    const pageFile = target.pageFile;

    if (!fs.existsSync(locatorsFile)) {
        console.error(
            `[inject-locators] Missing ${locatorsFile}. Run "npm run resolve:locators" first.`
        );
        process.exit(1);
    }

    if (!fs.existsSync(pageFile)) {
        console.error(`[inject-locators] Missing ${pageFile}. Run the Java orchestrator first.`);
        process.exit(1);
    }

    const locators = JSON.parse(fs.readFileSync(locatorsFile, 'utf-8'));
    const source = fs.readFileSync(pageFile, 'utf-8');

    let injected = 0;
    let skipped = 0;

    let updated = source;

    for (const method of metadata.methods) {

        const entry = locators[method.locator];

        if (!entry || !entry.selector) {
            skipped++;
            continue;
        }

        /*
         * Matches the generated block:
         *
         *     // TODO: MCP locator - Accept all (click)
         *     this.acceptAllButton =
         *         page.getByRole('button', { name: 'Accept all' });
         *
         * and the already-injected form, so re-running is idempotent.
         */
        const pattern = new RegExp(
            `([ \\t]*)(?:\\/\\/[^\\n]*\\n[ \\t]*)?this\\.${method.locator}\\s*=\\s*[\\s\\S]*?;`,
            'm'
        );

        if (!pattern.test(updated)) {
            console.warn(`[inject-locators] Could not find assignment for "${method.locator}"`);
            skipped++;
            continue;
        }

        const specExpression = toSelectorSpec(entry, method);

        if (!specExpression) {
            console.warn(
                `[inject-locators] Unsupported selector for "${method.locator}": ${entry.selector}`
            );
            skipped++;
            continue;
        }

        updated = updated.replace(pattern, (_match, indent) => {
            const comment =
                `${indent}// ${entry.elementName} (${entry.action}) ` +
                `- ${entry.strategy} locator from ${entry.source}`;
            return `${comment}\n${indent}this.${method.locator} =\n${indent}    ${specExpression};`;
        });

        injected++;
    }

    fs.writeFileSync(pageFile, updated, 'utf-8');

    console.log(`[inject-locators] Injected ${injected} locator(s) into ${pageFile}`);

    if (skipped) {
        console.log(
            `[inject-locators] ${skipped} element(s) left as TODO - see ` +
            `${target.reportFile}`
        );
    }
}

main();


