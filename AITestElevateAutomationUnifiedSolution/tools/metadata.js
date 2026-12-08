#!/usr/bin/env node
/**
 * tools/metadata.js
 *
 * Shared path resolution for the locator codegen tools.
 *
 * Every generated Page Object owns one metadata file:
 *
 *   src/test/playwright/generation-metadata/<Page>.json
 *
 * and its own snapshot / locator / report files, so several generated
 * specs never overwrite each other:
 *
 *   src/test/playwright/locators/snapshots/<Page>/<NN>-<step>.json
 *   src/test/playwright/locators/<Page>.locators.json
 *   src/test/playwright/locators/<Page>.locator-report.json
 *
 * Usage from any tool:
 *
 *   const { parseArgs, resolveTarget } = require('./metadata');
 *   const target = resolveTarget(parseArgs(process.argv));
 */

const fs = require('fs');
const path = require('path');

const ROOT = process.cwd();
const PLAYWRIGHT_DIR = path.join(ROOT, 'src', 'test', 'playwright');
const METADATA_DIR = path.join(PLAYWRIGHT_DIR, 'generation-metadata');
const LEGACY_METADATA = path.join(PLAYWRIGHT_DIR, 'generation-metadata.json');
const LOCATORS_DIR = path.join(PLAYWRIGHT_DIR, 'locators');
const SNAPSHOTS_ROOT = path.join(LOCATORS_DIR, 'snapshots');
const PAGES_DIR = path.join(PLAYWRIGHT_DIR, 'pages');

/** Generic `--flag value` / `--flag=value` parser shared by the tools. */
function parseArgs(argv) {

    const out = {};

    for (let i = 2; i < argv.length; i++) {

        const token = argv[i];

        if (!token.startsWith('--')) continue;

        const eq = token.indexOf('=');

        if (eq !== -1) {
            out[token.slice(2, eq)] = token.slice(eq + 1);
            continue;
        }

        const next = argv[i + 1];

        if (next === undefined || next.startsWith('--')) {
            out[token.slice(2)] = true;
            continue;
        }

        out[token.slice(2)] = next;
        i++;
    }

    return out;
}

/** All metadata files, newest first. */
function listMetadataFiles() {

    if (!fs.existsSync(METADATA_DIR)) return [];

    return fs
        .readdirSync(METADATA_DIR)
        .filter((f) => f.endsWith('.json'))
        .map((f) => path.join(METADATA_DIR, f))
        .sort((a, b) => fs.statSync(b).mtimeMs - fs.statSync(a).mtimeMs);
}

/** `BoschOnlineShopPage` / `BoschOnlineShop` / a file path all resolve. */
function metadataFileFor(page) {

    if (!page || page === true) return null;

    if (page.endsWith('.json') && fs.existsSync(page)) {
        return path.resolve(page);
    }

    const name = page.endsWith('Page') ? page : `${page}Page`;
    const candidate = path.join(METADATA_DIR, `${name}.json`);

    return fs.existsSync(candidate) ? candidate : null;
}

/**
 * Resolves the metadata file plus every per-page output path.
 *
 * @param {{page?: string, metadata?: string}} args
 * @returns {{
 *   file: string, metadata: object, page: string, base: string,
 *   snapshotsDir: string, locatorsFile: string,
 *   reportFile: string, pageFile: string
 * }}
 */
function resolveTarget(args = {}) {

    const requested = args.metadata || args.page;

    let file = metadataFileFor(requested);

    if (!file && requested) {
        fail(
            `No metadata for "${requested}".\n` +
            `Available: ${describeAvailable()}`
        );
    }

    if (!file) {

        const all = listMetadataFiles();

        if (all.length > 1) {
            fail(
                `Several pages are generated - pass --page <Name>.\n` +
                `Available: ${describeAvailable()}`
            );
        }

        file = all[0] || (fs.existsSync(LEGACY_METADATA) ? LEGACY_METADATA : null);
    }

    if (!file) {
        fail(
            `No metadata found in ${METADATA_DIR}.\n` +
            `Run the Java orchestrator (PlaywrightWorkflowOrchestrator) first.`
        );
    }

    const metadata = JSON.parse(fs.readFileSync(file, 'utf-8'));
    const page = metadata.page || path.basename(file, '.json');
    const base = page.replace(/Page$/, '');

    return {
        file,
        metadata,
        page,
        base,
        snapshotsDir: path.join(SNAPSHOTS_ROOT, page),
        locatorsFile: path.join(LOCATORS_DIR, `${base}.locators.json`),
        reportFile: path.join(LOCATORS_DIR, `${base}.locator-report.json`),
        aliasesFile: path.join(LOCATORS_DIR, `${base}.aliases.json`),
        pageFile: path.join(PAGES_DIR, `${page}.ts`),
    };
}

/**
 * Optional hand-maintained aliases for elements whose accessible name on
 * the site differs from the wording in the Excel test case, e.g.
 *
 *   { "Post Code": ["Enter pin code"] }
 *
 * Aliases only widen the *search*; the resolver still requires a unique,
 * real candidate, so nothing is ever invented.
 */
function loadAliases(target) {

    if (!fs.existsSync(target.aliasesFile)) return {};

    return JSON.parse(fs.readFileSync(target.aliasesFile, 'utf-8'));
}

/** Every name to try for one metadata entry: its own first, then aliases. */
function namesFor(method, aliases) {

    const extra = aliases[method.elementName] || [];

    return [method.elementName, ...extra].filter(Boolean);
}

function describeAvailable() {

    const names = listMetadataFiles().map((f) => path.basename(f, '.json'));

    return names.length ? names.join(', ') : '(none)';
}

function fail(message) {
    console.error(`[codegen] ${message}`);
    process.exit(1);
}

module.exports = {
    ROOT,
    PLAYWRIGHT_DIR,
    METADATA_DIR,
    LOCATORS_DIR,
    SNAPSHOTS_ROOT,
    PAGES_DIR,
    parseArgs,
    listMetadataFiles,
    resolveTarget,
    loadAliases,
    namesFor,
};



