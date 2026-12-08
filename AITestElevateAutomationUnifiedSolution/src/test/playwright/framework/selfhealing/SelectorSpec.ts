import { Locator, Page } from '@playwright/test';

/**
 * Structured, round-trippable description of a Playwright locator.
 *
 * Why not a raw `Locator`?
 *   `locator.toString()` yields Playwright's internal form
 *   (`internal:role=button[name="Accept all"i]`), which can neither be
 *   written back into a page object nor persisted as a stable override key.
 *
 * A SelectorSpec can:
 *   - build a live `Locator`            -> toLocator(page)
 *   - re-emit its own TypeScript source -> toSourceExpression()
 *   - be persisted / restored as JSON   -> toJSON() / fromJSON()
 *
 * This is the Playwright equivalent of Selenium's `By`, and is what the
 * self-healing chain (static DOM digest -> MCP) repairs and persists.
 */

export type SelectorKind =
    | 'testid'
    | 'role'
    | 'label'
    | 'placeholder'
    | 'text'
    | 'css';

/** Playwright's ARIA role union, derived from the public API. */
export type AriaRole = Parameters<Page['getByRole']>[0];

export interface SelectorSpecJson {
    kind: SelectorKind;
    /** testid | role | label | placeholder | text | css selector */
    value: string;
    /** accessible name, only for kind === 'role' */
    name?: string;
    exact?: boolean;
    firstMatch?: boolean;
    /** optional single level of scoping, e.g. banner > text */
    within?: SelectorSpecJson;

    /* identity - carried so heals can be persisted and written back */
    elementName?: string;
    fieldName?: string;
    pageObject?: string;
    pageVerification?: boolean;
    /** Skip static DOM-digest healing and go straight to the MCP agent. */
    mcpOnly?: boolean;
}

export class SelectorSpec {

    kind: SelectorKind;
    value: string;
    name?: string;
    exact?: boolean;
    firstMatch = false;
    within?: SelectorSpec;

    /** Human readable element name, e.g. "Accept all". */
    elementName = '';
    /** Page-object field, e.g. "acceptAllButton" - the auto-fix anchor. */
    fieldName = '';
    /** Page-object class, e.g. "BoschOnlineShopPage". */
    pageObject = '';
    /** True for page/heading verification steps (session-only heals). */
    pageVerification = false;
    /**
     * Static healing can only ever offer a selector that is UNIQUE inside the
     * DOM digest. Elements that repeat (product grids, list rows) therefore
     * either get no fallback at all, or get the fallback of a sibling - the
     * wrong element. Marking such a field `mcpOnly` skips the static pass so
     * the MCP agent, which may answer with `.first()`, handles it.
     */
    mcpOnly = false;

    private constructor(kind: SelectorKind, value: string, name?: string) {
        this.kind = kind;
        this.value = value;
        this.name = name;
    }

    /* ------------------------------------------------------------------ */
    /* factories                                                           */
    /* ------------------------------------------------------------------ */

    static testId(value: string): SelectorSpec {
        return new SelectorSpec('testid', value);
    }

    static role(role: AriaRole | string, name?: string): SelectorSpec {
        return new SelectorSpec('role', String(role), name);
    }

    static label(text: string): SelectorSpec {
        return new SelectorSpec('label', text);
    }

    static placeholder(text: string): SelectorSpec {
        return new SelectorSpec('placeholder', text);
    }

    static text(text: string): SelectorSpec {
        return new SelectorSpec('text', text);
    }

    static css(selector: string): SelectorSpec {
        return new SelectorSpec('css', selector);
    }

    /* ------------------------------------------------------------------ */
    /* builders                                                            */
    /* ------------------------------------------------------------------ */

    /** Use the first match (mirrors `.first()`). */
    first(): SelectorSpec {
        this.firstMatch = true;
        return this;
    }

    /** Require an exact name/text match. */
    strict(): SelectorSpec {
        this.exact = true;
        return this;
    }

    /** Scope this spec inside another one, e.g. banner > text. */
    in(scope: SelectorSpec): SelectorSpec {
        this.within = scope;
        return this;
    }

    /** Attaches the identity used for logging, overrides and auto-fix. */
    as(
        pageObject: string,
        fieldName: string,
        elementName: string,
        options: { pageVerification?: boolean; mcpOnly?: boolean } = {}
    ): SelectorSpec {
        this.pageObject = pageObject;
        this.fieldName = fieldName;
        this.elementName = elementName;
        this.pageVerification = options.pageVerification === true;
        this.mcpOnly = options.mcpOnly === true;
        return this;
    }

    /** Copy of this spec carrying a different selector but the same identity. */
    withSelector(selector: SelectorSpec): SelectorSpec {
        const next = new SelectorSpec(selector.kind, selector.value, selector.name);
        next.exact = selector.exact;
        next.firstMatch = selector.firstMatch;
        next.within = selector.within;
        next.elementName = this.elementName;
        next.fieldName = this.fieldName;
        next.pageObject = this.pageObject;
        next.pageVerification = this.pageVerification;
        next.mcpOnly = this.mcpOnly;
        return next;
    }

    /* ------------------------------------------------------------------ */
    /* resolution                                                          */
    /* ------------------------------------------------------------------ */

    toLocator(page: Page): Locator {

        const root: Page | Locator = this.within
            ? this.within.toLocator(page)
            : page;

        let locator: Locator;

        switch (this.kind) {

            case 'testid':
                locator = root.getByTestId(this.value);
                break;

            case 'role':
                locator = root.getByRole(
                    this.value as AriaRole,
                    this.name === undefined
                        ? undefined
                        : { name: this.name, ...(this.exact === undefined ? {} : { exact: this.exact }) }
                );
                break;

            case 'label':
                locator = root.getByLabel(
                    this.value,
                    this.exact === undefined ? undefined : { exact: this.exact }
                );
                break;

            case 'placeholder':
                locator = root.getByPlaceholder(
                    this.value,
                    this.exact === undefined ? undefined : { exact: this.exact }
                );
                break;

            case 'text':
                locator = root.getByText(
                    this.value,
                    this.exact === undefined ? undefined : { exact: this.exact }
                );
                break;

            case 'css':
            default:
                locator = root.locator(this.value);
                break;
        }

        return this.firstMatch ? locator.first() : locator;
    }

    /**
     * Re-emits this spec as TypeScript source, so a healed locator can be
     * written straight back into the page object.
     */
    toSourceExpression(root = 'page'): string {

        const base = this.within
            ? this.within.toSourceExpression(root)
            : root;

        const q = (value: string) => `'${value.replace(/\\/g, '\\\\').replace(/'/g, "\\'")}'`;

        const options: string[] = [];
        if (this.exact !== undefined) options.push(`exact: ${this.exact}`);

        let expression: string;

        switch (this.kind) {

            case 'testid':
                expression = `${base}.getByTestId(${q(this.value)})`;
                break;

            case 'role': {
                const roleOptions = [...options];
                if (this.name !== undefined) roleOptions.unshift(`name: ${q(this.name)}`);
                expression = roleOptions.length
                    ? `${base}.getByRole(${q(this.value)}, { ${roleOptions.join(', ')} })`
                    : `${base}.getByRole(${q(this.value)})`;
                break;
            }

            case 'label':
                expression = options.length
                    ? `${base}.getByLabel(${q(this.value)}, { ${options.join(', ')} })`
                    : `${base}.getByLabel(${q(this.value)})`;
                break;

            case 'placeholder':
                expression = options.length
                    ? `${base}.getByPlaceholder(${q(this.value)}, { ${options.join(', ')} })`
                    : `${base}.getByPlaceholder(${q(this.value)})`;
                break;

            case 'text':
                expression = options.length
                    ? `${base}.getByText(${q(this.value)}, { ${options.join(', ')} })`
                    : `${base}.getByText(${q(this.value)})`;
                break;

            case 'css':
            default:
                expression = `${base}.locator(${q(this.value)})`;
                break;
        }

        return this.firstMatch ? `${expression}.first()` : expression;
    }

    /**
     * Stable identity for overrides / logs.
     * Mirrors the Java repository key: "<elementName>||<locator>".
     */
    key(): string {
        return `${this.elementName || this.fieldName || 'unknown'}||${this.toSourceExpression()}`;
    }

    /**
     * Re-emits this spec as its own builder source, e.g.
     *   SelectorSpec.role('button', 'Save').strict().first()
     *
     * This is what the auto-fixer writes back into a page object, whereas
     * toSourceExpression() produces the equivalent raw Playwright call used
     * in logs and reports.
     */
    toSpecExpression(): string {

        const q = (value: string) => `'${value.replace(/\\/g, '\\\\').replace(/'/g, "\\'")}'`;

        let expression: string;

        switch (this.kind) {

            case 'testid':
                expression = `SelectorSpec.testId(${q(this.value)})`;
                break;

            case 'role':
                expression = this.name === undefined
                    ? `SelectorSpec.role(${q(this.value)})`
                    : `SelectorSpec.role(${q(this.value)}, ${q(this.name)})`;
                break;

            case 'label':
                expression = `SelectorSpec.label(${q(this.value)})`;
                break;

            case 'placeholder':
                expression = `SelectorSpec.placeholder(${q(this.value)})`;
                break;

            case 'text':
                expression = `SelectorSpec.text(${q(this.value)})`;
                break;

            case 'css':
            default:
                expression = `SelectorSpec.css(${q(this.value)})`;
                break;
        }

        if (this.exact === true) expression += '.strict()';
        if (this.firstMatch) expression += '.first()';
        if (this.within) expression += `.in(${this.within.toSpecExpression()})`;

        return expression;
    }

    /** Identity that survives a selector change - used to find the source line. */
    fieldKey(): string {
        return `${this.pageObject || 'UnknownPage'}.${this.fieldName || this.elementName}`;
    }

    equalsSelector(other: SelectorSpec | null | undefined): boolean {
        return !!other && other.toSourceExpression() === this.toSourceExpression();
    }

    /* ------------------------------------------------------------------ */
    /* serialisation                                                       */
    /* ------------------------------------------------------------------ */

    toJSON(): SelectorSpecJson {
        const json: SelectorSpecJson = {
            kind: this.kind,
            value: this.value,
        };
        if (this.name !== undefined) json.name = this.name;
        if (this.exact !== undefined) json.exact = this.exact;
        if (this.firstMatch) json.firstMatch = true;
        if (this.within) json.within = this.within.toJSON();
        if (this.elementName) json.elementName = this.elementName;
        if (this.fieldName) json.fieldName = this.fieldName;
        if (this.pageObject) json.pageObject = this.pageObject;
        if (this.pageVerification) json.pageVerification = true;
        if (this.mcpOnly) json.mcpOnly = true;
        return json;
    }

    static fromJSON(json: SelectorSpecJson): SelectorSpec {
        const spec = new SelectorSpec(json.kind, json.value, json.name);
        spec.exact = json.exact;
        spec.firstMatch = json.firstMatch === true;
        if (json.within) spec.within = SelectorSpec.fromJSON(json.within);
        spec.elementName = json.elementName ?? '';
        spec.fieldName = json.fieldName ?? '';
        spec.pageObject = json.pageObject ?? '';
        spec.pageVerification = json.pageVerification === true;
        spec.mcpOnly = json.mcpOnly === true;
        return spec;
    }

    /**
     * Best-effort conversion of a raw selector string (typically an MCP
     * suggestion) into a spec. CSS is preferred; XPath is wrapped so
     * Playwright still understands it, but is never generated by us.
     */
    static fromSuggestion(raw: string): SelectorSpec | null {

        if (!raw) return null;

        let value = raw.trim();

        if (
            (value.startsWith('"') && value.endsWith('"')) ||
            (value.startsWith("'") && value.endsWith("'"))
        ) {
            value = value.slice(1, -1);
        }

        if (!value) return null;

        /* Playwright source handed back verbatim, e.g. page.getByRole(...) */
        const roleMatch = value.match(
            /getByRole\(\s*['"]([^'"]+)['"]\s*(?:,\s*\{[^}]*name:\s*['"]([^'"]*)['"][^}]*\})?\s*\)/
        );
        if (roleMatch) {
            const spec = SelectorSpec.role(roleMatch[1], roleMatch[2]);
            if (/getByRole[\s\S]*\.first\(\)/.test(value)) spec.first();
            return spec;
        }

        const testIdMatch = value.match(/getByTestId\(\s*['"]([^'"]+)['"]\s*\)/);
        if (testIdMatch) return SelectorSpec.testId(testIdMatch[1]);

        const labelMatch = value.match(/getByLabel\(\s*['"]([^'"]+)['"]/);
        if (labelMatch) return SelectorSpec.label(labelMatch[1]);

        const placeholderMatch = value.match(/getByPlaceholder\(\s*['"]([^'"]+)['"]/);
        if (placeholderMatch) return SelectorSpec.placeholder(placeholderMatch[1]);

        if (value.startsWith('//') || value.startsWith('(//')) {
            return SelectorSpec.css(`xpath=${value}`);
        }

        return SelectorSpec.css(value);
    }
}

export default SelectorSpec;







