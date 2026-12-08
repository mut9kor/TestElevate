import fs from 'fs';
import path from 'path';
import { Properties } from '../analysis/Properties';
import { SelectorSpec, SelectorSpecJson } from './SelectorSpec';

/**
 * Persists healed locators so later runs start from the repaired selector,
 * mirroring `com.bosch.automation.selfhealing.repository.LocatorRepository`.
 *
 * Mode comes from test.properties -> Self_Healing_Auto_Correct:
 *   auto     -> written straight to locator-overrides.json (used next run)
 *   approval -> written to Reports/playwright-healing-suggestions.json for review
 *   off      -> nothing is persisted
 *
 * An override is only honoured while the page object still declares the
 * same original selector; if the source changed, the override is stale and
 * silently ignored.
 */

const OVERRIDES_FILE = 'src/test/playwright/locators/locator-overrides.json';
/* Kept apart from the Selenium Reports/healing-suggestions.json on purpose. */
const SUGGESTIONS_FILE = 'Reports/playwright-healing-suggestions.json';

interface OverrideEntry {
    original: string;
    healed: SelectorSpecJson;
    healedAt: string;
    healCount: number;
    page: string;
    elementName: string;
    pageObject: string;
    field: string;
    status?: string;
}

export class LocatorRepository {

    private static cache: Record<string, OverrideEntry> | null = null;

    static mode(): string {
        return Properties.get('Self_Healing_Auto_Correct', 'off').toLowerCase();
    }

    /** Healed selector recorded for this field, or null. */
    static getOverride(spec: SelectorSpec): SelectorSpec | null {

        const entry = this.load()[spec.fieldKey()];
        if (!entry || !entry.healed) return null;

        /* Human-approved entries (review dashboard / heal:accept) apply in every mode. */
        const approved = entry.status === 'approved' || entry.status === 'accepted';
        if (this.mode() === 'off' && !approved) return null;

        /* Source changed since the heal was recorded -> ignore it. */
        if (entry.original !== spec.toSourceExpression()) return null;

        try {
            return spec.withSelector(SelectorSpec.fromJSON(entry.healed));
        } catch {
            return null;
        }
    }

    /** Persists a heal according to Self_Healing_Auto_Correct. */
    static saveHealedLocator(
        original: SelectorSpec,
        healed: SelectorSpec,
        pageUrl: string
    ): void {

        const mode = this.mode();

        if (mode === 'auto') {
            this.saveTo(OVERRIDES_FILE, this.load(), original, healed, pageUrl);
            this.cache = null;
        } else if (mode === 'approval') {
            this.saveTo(SUGGESTIONS_FILE, this.read(SUGGESTIONS_FILE), original, healed, pageUrl, 'pending');
        }
    }

    /** Moves every pending suggestion into the active overrides file. */
    static acceptAllSuggestions(): number {

        const suggestions = this.read(SUGGESTIONS_FILE);
        const keys = Object.keys(suggestions);

        if (!keys.length) return 0;

        const overrides = this.read(OVERRIDES_FILE);

        for (const key of keys) {
            overrides[key] = { ...suggestions[key], status: 'accepted' };
        }

        this.write(OVERRIDES_FILE, overrides);
        fs.rmSync(path.resolve(process.cwd(), SUGGESTIONS_FILE), { force: true });
        this.cache = null;

        return keys.length;
    }

    static clearOverrides(): void {
        fs.rmSync(path.resolve(process.cwd(), OVERRIDES_FILE), { force: true });
        this.cache = null;
    }

    /* ------------------------------------------------------------------ */
    /* internals                                                           */
    /* ------------------------------------------------------------------ */

    private static saveTo(
        file: string,
        store: Record<string, OverrideEntry>,
        original: SelectorSpec,
        healed: SelectorSpec,
        pageUrl: string,
        status?: string
    ): void {

        const key = original.fieldKey();
        const previous = store[key];

        store[key] = {
            original: original.toSourceExpression(),
            healed: healed.toJSON(),
            healedAt: new Date().toISOString(),
            healCount: (previous?.healCount ?? 0) + 1,
            page: pageUrl ?? '',
            elementName: original.elementName,
            pageObject: original.pageObject,
            field: original.fieldName,
            ...(status ? { status } : {}),
        };

        this.write(file, store);

        console.log(
            `Saved healed locator (${status ?? 'auto'}): '${original.elementName}' -> ` +
            `${healed.toSourceExpression()}`
        );
    }

    private static load(): Record<string, OverrideEntry> {
        if (!this.cache) this.cache = this.read(OVERRIDES_FILE);
        return this.cache;
    }

    private static read(file: string): Record<string, OverrideEntry> {
        try {
            const target = path.resolve(process.cwd(), file);
            if (!fs.existsSync(target)) return {};
            return JSON.parse(fs.readFileSync(target, 'utf-8')) as Record<string, OverrideEntry>;
        } catch (error) {
            console.warn(`[LocatorRepository] Could not read ${file}: ${(error as Error).message}`);
            return {};
        }
    }

    private static write(file: string, store: Record<string, OverrideEntry>): void {
        try {
            const target = path.resolve(process.cwd(), file);
            fs.mkdirSync(path.dirname(target), { recursive: true });
            fs.writeFileSync(target, `${JSON.stringify(store, null, 2)}\n`, 'utf-8');
        } catch (error) {
            console.warn(`[LocatorRepository] Could not write ${file}: ${(error as Error).message}`);
        }
    }
}

export default LocatorRepository;




