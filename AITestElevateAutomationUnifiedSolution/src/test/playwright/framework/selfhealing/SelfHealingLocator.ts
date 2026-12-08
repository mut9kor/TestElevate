import fs from 'fs';
import path from 'path';
import { Page } from '@playwright/test';
import { SelectorSpec } from './SelectorSpec';

/**
 * Static (offline-style) locator repair, the Playwright twin of
 * `com.bosch.automation.selfhealing.SelfHealingLocator`.
 *
 * Flow when a locator fails:
 *   1. capture the shared DOM digest from the live page (tools/dom-digest.js)
 *   2. score candidates against the element name (+ page aliases)
 *   3. build candidate specs in priority order:
 *        data-testid -> role + name -> label -> placeholder -> css
 *   4. accept only a candidate that is unique in the digest AND resolves to
 *      exactly one visible element in the live page
 *
 * XPath is never generated - identical rule to tools/resolve-locators.js.
 */

interface DigestCandidate {
    tag: string;
    type: string;
    role: string;
    name: string;
    testId: string;
    label: string;
    placeholder: string;
    id: string;
    nameAttr: string;
    css: string;
}

interface Digest {
    url: string;
    title: string;
    capturedAt: string;
    candidates: DigestCandidate[];
}

const LOCATORS_DIR = 'src/test/playwright/locators';

/** Loaded lazily so the tools folder stays the single source of truth. */
function digestFunction(): string {
    // eslint-disable-next-line @typescript-eslint/no-var-requires
    const { DIGEST_FUNCTION } = require(path.resolve(process.cwd(), 'tools/dom-digest.js'));
    return DIGEST_FUNCTION;
}

const normalise = (value: string | undefined) =>
    (value || '').toLowerCase().replace(/\s+/g, ' ').trim();

/** Same scoring as tools/resolve-locators.js. */
function nameScore(candidateName: string, wanted: string): number {

    const a = normalise(candidateName);
    const b = normalise(wanted);

    if (!a || !b) return 0;
    if (a === b) return 100;
    if (a.startsWith(b) || b.startsWith(a)) return 80;
    if (a.includes(b)) return 60;
    if (b.includes(a)) return 40;

    return 0;
}

export class SelfHealingLocator {

    /** Session cache: fieldKey -> healed spec (mirrors healedLocatorCache). */
    private static readonly healedCache = new Map<string, SelectorSpec>();

    static getCached(spec: SelectorSpec): SelectorSpec | null {
        return this.healedCache.get(spec.fieldKey()) ?? null;
    }

    static cache(spec: SelectorSpec, healed: SelectorSpec): void {
        this.healedCache.set(spec.fieldKey(), healed);
    }

    static clearCache(): void {
        this.healedCache.clear();
    }

    /**
     * Attempts to repair `spec` against the live page.
     * Returns a healed spec, or null when nothing unique was found.
     */
    static async tryHeal(page: Page, spec: SelectorSpec): Promise<SelectorSpec | null> {

        console.log(
            `Self-healing triggered for: '${spec.elementName}' [${spec.toSourceExpression()}]`
        );

        let digest: Digest;

        try {
            digest = (await page.evaluate(`(${digestFunction()})()`)) as Digest;
        } catch (error) {
            console.warn(`[SelfHealingLocator] Digest capture failed: ${(error as Error).message}`);
            return null;
        }

        const candidates = digest.candidates || [];
        console.log(`  Captured ${candidates.length} candidate element(s) from the DOM`);

        const wantedNames = this.namesFor(spec);

        const scored = candidates
            .map((candidate) => ({
                candidate,
                score: Math.max(...wantedNames.map((wanted) => nameScore(candidate.name, wanted))),
            }))
            .filter((entry) => entry.score > 0)
            .sort((a, b) => b.score - a.score);

        /* Prefer candidates whose role matches the one the action needs. */
        const roleMatched = spec.kind === 'role'
            ? scored.filter((entry) => entry.candidate.role === spec.value)
            : [];

        const pool = roleMatched.length ? roleMatched : scored;

        for (const { candidate } of pool) {

            for (const fallback of this.fallbacksFor(candidate, candidates)) {

                const healed = spec.withSelector(fallback);

                /* A fallback identical to the failing locator is not a heal. */
                if (healed.equalsSelector(spec)) continue;

                if (await this.isUniqueAndVisible(page, healed)) {
                    console.log(
                        `  HEALED: ${spec.toSourceExpression()} -> ${healed.toSourceExpression()}`
                    );
                    this.cache(spec, healed);
                    return healed;
                }
            }
        }

        console.log(`  Static healing found no unique candidate for '${spec.elementName}'`);
        return null;
    }

    /** Validates a spec resolves to exactly one visible element. */
    static async isUniqueAndVisible(page: Page, spec: SelectorSpec): Promise<boolean> {
        try {
            const locator = spec.toLocator(page);
            const count = await locator.count();
            if (count !== 1) return false;
            return await locator.first().isVisible();
        } catch {
            return false;
        }
    }

    /* ------------------------------------------------------------------ */
    /* internals                                                           */
    /* ------------------------------------------------------------------ */

    /**
     * Candidate specs in the framework's fixed priority order. Each one is
     * only offered when it is unique inside the captured digest.
     */
    private static fallbacksFor(
        candidate: DigestCandidate,
        all: DigestCandidate[]
    ): SelectorSpec[] {

        const unique = (predicate: (c: DigestCandidate) => boolean) =>
            all.filter(predicate).length === 1;

        const fallbacks: SelectorSpec[] = [];

        /* 1. data-testid */
        if (candidate.testId && unique((c) => c.testId === candidate.testId)) {
            fallbacks.push(SelectorSpec.testId(candidate.testId));
        }

        /* 2. role + accessible name */
        if (
            candidate.role &&
            candidate.name &&
            unique((c) => c.role === candidate.role && normalise(c.name) === normalise(candidate.name))
        ) {
            fallbacks.push(SelectorSpec.role(candidate.role, candidate.name).strict());
        }

        /* 3. label */
        if (candidate.label && unique((c) => normalise(c.label) === normalise(candidate.label))) {
            fallbacks.push(SelectorSpec.label(candidate.label).strict());
        }

        /* 4. placeholder */
        if (
            candidate.placeholder &&
            unique((c) => normalise(c.placeholder) === normalise(candidate.placeholder))
        ) {
            fallbacks.push(SelectorSpec.placeholder(candidate.placeholder).strict());
        }

        /* 5. css (last resort) */
        if (candidate.css && unique((c) => c.css === candidate.css)) {
            fallbacks.push(SelectorSpec.css(candidate.css));
        }

        return fallbacks;
    }

    /**
     * Element name plus any hand-maintained aliases, e.g.
     *   { "Post Code": ["Enter pin code"] }
     * Aliases only widen the search - a unique real candidate is still required.
     */
    private static namesFor(spec: SelectorSpec): string[] {

        const names = [spec.elementName, spec.name, spec.value].filter(
            (value): value is string => !!value
        );

        try {
            const base = (spec.pageObject || '').replace(/Page$/, '');
            if (!base) return names;

            const file = path.resolve(process.cwd(), LOCATORS_DIR, `${base}.aliases.json`);
            if (!fs.existsSync(file)) return names;

            const aliases = JSON.parse(fs.readFileSync(file, 'utf-8')) as Record<string, string[]>;
            const extra = aliases[spec.elementName] || [];

            return [...names, ...extra];
        } catch {
            return names;
        }
    }
}

export default SelfHealingLocator;

