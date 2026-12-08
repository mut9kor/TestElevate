import fs from 'fs';
import path from 'path';
import { Properties } from '../analysis/Properties';
import { SelectorSpec } from './SelectorSpec';

/**
 * Writes a healed locator back into the generated Page Object, the
 * TypeScript twin of `SelfHealingLocator.attemptAutoFix` in the Java stack.
 *
 * Before:
 *     // TODO: MCP locator - Accept all (click)
 *     this.acceptAllButton =
 *         SelectorSpec.role('button', 'Accept all').as(...);
 *
 * After:
 *     // HEALED-OLD: SelectorSpec.role('button', 'Accept all').as(...)
 *     // HEALED: auto-replaced by SelfHealingLocator on <timestamp>
 *     this.acceptAllButton =
 *         SelectorSpec.testId('cookie-accept-all').as(...);
 *
 * Gated by `Auto_Fix_Locator` in test.properties. Page-verification
 * elements are never permanently rewritten (heals stay session-only),
 * exactly as in Java.
 *
 * Writes are serialised through Reports/.autofix.lock, so enabling
 * `workers > 1` later needs no further change.
 */

const PAGES_DIR = 'src/test/playwright/pages';
const LOCK_FILE = 'Reports/.autofix.lock';
const LOCK_TIMEOUT_MS = 10_000;
const LOCK_STALE_MS = 30_000;

export class PageObjectAutoFixer {

    static isEnabled(): boolean {
        return Properties.getBool('Auto_Fix_Locator', false);
    }

    /**
     * Replaces the locator assignment for `spec.fieldName` with the healed
     * expression. Returns the patched file path, or null when nothing was
     * changed.
     */
    static apply(original: SelectorSpec, healed: SelectorSpec): string | null {

        if (!this.isEnabled()) return null;

        if (original.pageVerification) {
            console.log(
                `  AUTO-FIX SKIPPED (page-verification, session-only): '${original.elementName}'`
            );
            return null;
        }

        if (!original.pageObject || !original.fieldName) {
            console.warn('  AUTO-FIX skipped: spec carries no page object / field identity.');
            return null;
        }

        const file = path.resolve(process.cwd(), PAGES_DIR, `${original.pageObject}.ts`);

        if (!fs.existsSync(file)) {
            console.warn(`  AUTO-FIX skipped: ${file} does not exist.`);
            return null;
        }

        if (!this.lock()) {
            console.warn('  AUTO-FIX skipped: could not acquire Reports/.autofix.lock.');
            return null;
        }

        try {
            const source = fs.readFileSync(file, 'utf-8');

            /*
             * Matches the generated assignment, with or without a preceding
             * comment block, so repeated heals stay idempotent. Same shape
             * as the regex used by tools/inject-locators.js.
             */
            const pattern = new RegExp(
                `([ \\t]*)this\\.${original.fieldName}\\s*=\\s*[\\s\\S]*?;`,
                'm'
            );

            const match = source.match(pattern);

            if (!match) {
                console.warn(
                    `  AUTO-FIX skipped: no assignment found for "this.${original.fieldName}".`
                );
                return null;
            }

            const indent = match[1] ?? '        ';
            const oldStatement = match[0].trim().replace(/\s+/g, ' ');
            const expression = this.expressionFor(original, healed);

            const replacement =
                `${indent}// HEALED-OLD: ${oldStatement}\n` +
                `${indent}// HEALED: auto-replaced by SelfHealingLocator on ${new Date().toISOString()}\n` +
                `${indent}this.${original.fieldName} =\n` +
                `${indent}    ${expression};`;

            fs.writeFileSync(file, source.replace(pattern, replacement), 'utf-8');

            console.log(`  AUTO-FIX applied - updated locator in: ${file}`);
            return file;

        } catch (error) {
            console.warn(`  AUTO-FIX failed: ${(error as Error).message}`);
            return null;
        } finally {
            this.unlock();
        }
    }

    /** Healed selector plus the original `.as(...)` identity call. */
    private static expressionFor(original: SelectorSpec, healed: SelectorSpec): string {

        const flags = [
            ...(original.pageVerification ? ['pageVerification: true'] : []),
            ...(original.mcpOnly ? ['mcpOnly: true'] : []),
        ];

        const identity =
            `.as('${original.pageObject}', '${original.fieldName}', ` +
            `'${original.elementName.replace(/'/g, "\\'")}'` +
            `${flags.length ? `, { ${flags.join(', ')} }` : ''})`;

        return `${healed.toSpecExpression()}${identity}`;
    }

    /* ------------------------------------------------------------------ */
    /* cross-worker lock                                                   */
    /* ------------------------------------------------------------------ */

    private static lock(): boolean {

        const lockPath = path.resolve(process.cwd(), LOCK_FILE);
        fs.mkdirSync(path.dirname(lockPath), { recursive: true });

        const deadline = Date.now() + LOCK_TIMEOUT_MS;

        while (Date.now() < deadline) {
            try {
                /* 'wx' fails when the file exists - atomic across processes. */
                fs.writeFileSync(lockPath, String(process.pid), { flag: 'wx' });
                return true;
            } catch {
                /* Recover from a lock left behind by a crashed worker. */
                try {
                    const age = Date.now() - fs.statSync(lockPath).mtimeMs;
                    if (age > LOCK_STALE_MS) fs.rmSync(lockPath, { force: true });
                } catch {
                    /* ignore - retry below */
                }
                Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 50);
            }
        }

        return false;
    }

    private static unlock(): void {
        fs.rmSync(path.resolve(process.cwd(), LOCK_FILE), { force: true });
    }
}

export default PageObjectAutoFixer;



