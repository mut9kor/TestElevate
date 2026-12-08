#!/usr/bin/env node
/**
 * tools/resolve-locators.js
 *
 * Offline locator resolution. Works for any generated Page Object.
 *
 * INPUT
 *   src/test/playwright/generation-metadata/<Page>.json   (Java orchestrator)
 *   src/test/playwright/locators/snapshots/<Page>/*.json  (MCP walkthrough)
 *
 * OUTPUT
 *   src/test/playwright/locators/<Page>.locators.json
 *   src/test/playwright/locators/<Page>.locator-report.json
 *
 * USAGE
 *   node tools/resolve-locators.js                        # single generated page
 *   node tools/resolve-locators.js --page BoschOnlineShop
 *
 * PRIORITY (no XPath, ever)
 *   1. data-testid
 *   2. role + accessible name
 *   3. label / placeholder
 *   4. CSS
 *
 * A candidate is only accepted when it is unique across the snapshot it
 * came from. Unresolved elements are reported, never guessed.
 */

const fs = require('fs');
const path = require('path');
const { parseArgs, resolveTarget, loadAliases, namesFor, LOCATORS_DIR } = require('./metadata');

/* ------------------------------------------------------------------ */
/* helpers                                                             */
/* ------------------------------------------------------------------ */

const normalise = (value) =>
    (value || '').toLowerCase().replace(/\s+/g, ' ').trim();

const quote = (value) => `'${String(value).replace(/'/g, "\\'")}'`;

/** How well a candidate's accessible name matches the wanted element. */
function nameScore(candidateName, wanted) {

    const a = normalise(candidateName);
    const b = normalise(wanted);

    if (!a || !b) return 0;
    if (a === b) return 100;
    if (a.startsWith(b) || b.startsWith(a)) return 80;
    if (a.includes(b)) return 60;
    if (b.includes(a)) return 40;

    return 0;
}

/** Number of candidates in a snapshot matching a proposed locator. */
function countMatches(candidates, predicate) {
    return candidates.filter(predicate).length;
}

/**
 * Build the best Playwright locator expression for one element.
 * Returns { selector, strategy, score, snapshot } or null.
 */
function resolveElement(method, snapshot) {

    const wantedNames = method.searchNames || [method.elementName];
    const role = method.role;
    const candidates = snapshot.candidates || [];

    const scored = candidates
        .map((c) => ({
            c,
            score: Math.max(...wantedNames.map((wanted) => nameScore(c.name, wanted))),
        }))
        .filter((entry) => entry.score > 0)
        .sort((a, b) => b.score - a.score);

    /* Prefer candidates whose role matches what the action needs. */
    const roleMatched = scored.filter(
        (entry) => !role || entry.c.role === role
    );

    const pool = roleMatched.length ? roleMatched : scored;

    for (const { c, score } of pool) {

        /* 1. data-testid --------------------------------------------- */
        if (c.testId) {
            const unique = countMatches(candidates, (x) => x.testId === c.testId) === 1;
            if (unique) {
                return {
                    selector: `page.getByTestId(${quote(c.testId)})`,
                    strategy: 'testid',
                    score,
                    snapshot: snapshot.name,
                };
            }
        }

        /* 2. role + accessible name ---------------------------------- */
        if (c.role && c.name) {
            const unique = countMatches(
                candidates,
                (x) => x.role === c.role && normalise(x.name) === normalise(c.name)
            ) === 1;
            if (unique) {
                return {
                    selector:
                        `page.getByRole(${quote(c.role)}, { name: ${quote(c.name)}, exact: true })`,
                    strategy: 'role',
                    score,
                    snapshot: snapshot.name,
                };
            }
        }

        /* 3. label / placeholder ------------------------------------- */
        if (c.label) {
            const unique = countMatches(
                candidates,
                (x) => normalise(x.label) === normalise(c.label)
            ) === 1;
            if (unique) {
                return {
                    selector: `page.getByLabel(${quote(c.label)}, { exact: true })`,
                    strategy: 'label',
                    score,
                    snapshot: snapshot.name,
                };
            }
        }

        if (c.placeholder) {
            const unique = countMatches(
                candidates,
                (x) => normalise(x.placeholder) === normalise(c.placeholder)
            ) === 1;
            if (unique) {
                return {
                    selector: `page.getByPlaceholder(${quote(c.placeholder)}, { exact: true })`,
                    strategy: 'placeholder',
                    score,
                    snapshot: snapshot.name,
                };
            }
        }

        /* 4. CSS ------------------------------------------------------ */
        if (c.css) {
            const unique = countMatches(candidates, (x) => x.css === c.css) === 1;
            if (unique) {
                return {
                    selector: `page.locator(${quote(c.css)})`,
                    strategy: 'css',
                    score,
                    snapshot: snapshot.name,
                };
            }
        }
    }

    return null;
}

/* ------------------------------------------------------------------ */
/* main                                                                */
/* ------------------------------------------------------------------ */

function main() {

    const target = resolveTarget(parseArgs(process.argv));
    const metadata = target.metadata;
    const SNAPSHOTS_DIR = target.snapshotsDir;

    if (!fs.existsSync(SNAPSHOTS_DIR)) {
        console.error(
            `[resolve-locators] No snapshots in ${SNAPSHOTS_DIR}.\n` +
            `Run the MCP walkthrough first (see PLAYWRIGHT_LOCATORS_AND_CODEGENERATION.md).`
        );
        process.exit(1);
    }

    const snapshots = fs
        .readdirSync(SNAPSHOTS_DIR)
        .filter((f) => f.endsWith('.json') && !f.includes('report'))
        .sort()
        .map((f) => {
            const parsed = JSON.parse(fs.readFileSync(path.join(SNAPSHOTS_DIR, f), 'utf-8'));
            parsed.name = f;
            return parsed;
        });

    if (!snapshots.length) {
        console.error(`[resolve-locators] ${SNAPSHOTS_DIR} contains no snapshots.`);
        process.exit(1);
    }

    const locators = {};
    const resolved = [];
    const unresolved = [];

    const aliases = loadAliases(target);

    for (const method of metadata.methods) {

        method.searchNames = namesFor(method, aliases);

        let best = null;

        for (const snapshot of snapshots) {
            const hit = resolveElement(method, snapshot);
            if (hit && (!best || hit.score > best.score)) {
                best = hit;
            }
        }

        if (best) {
            locators[method.locator] = {
                elementName: method.elementName,
                method: method.method,
                action: method.action,
                role: method.role,
                strategy: best.strategy,
                selector: best.selector,
                source: best.snapshot,
            };
            resolved.push(method.elementName);
        } else {
            unresolved.push({
                elementName: method.elementName,
                method: method.method,
                action: method.action,
                role: method.role,
                reason: 'NO_UNIQUE_CANDIDATE',
            });
        }
    }

    fs.mkdirSync(LOCATORS_DIR, { recursive: true });

    const locatorsFile = target.locatorsFile;
    const reportFile = target.reportFile;

    fs.writeFileSync(locatorsFile, JSON.stringify(locators, null, 2), 'utf-8');

    fs.writeFileSync(
        reportFile,
        JSON.stringify(
            {
                page: metadata.page,
                baseUrl: metadata.baseUrl,
                snapshots: snapshots.map((s) => ({ file: s.name, url: s.url })),
                total: metadata.methods.length,
                resolvedCount: resolved.length,
                unresolvedCount: unresolved.length,
                unresolved,
                resolvedAt: new Date().toISOString(),
            },
            null,
            2
        ),
        'utf-8'
    );

    console.log(`[resolve-locators] Resolved ${resolved.length}/${metadata.methods.length}`);
    console.log(`[resolve-locators] Locators : ${locatorsFile}`);
    console.log(`[resolve-locators] Report   : ${reportFile}`);

    if (unresolved.length) {
        console.log('[resolve-locators] Unresolved elements (left as TODO in the page object):');
        for (const item of unresolved) {
            console.log(`  - ${item.elementName} (${item.action})`);
        }
    }
}

main();






