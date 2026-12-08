/**
 * Per-worker scenario/page context, mirroring the Java `ScenarioContext`.
 *
 * The only state the healing chain needs is the last page that was
 * positively verified, so a later "element not found" can be triaged as a
 * navigation problem (PAGE_MISMATCH) instead of a broken locator.
 */
export class PageContext {

    private static lastVerifiedPageUrl: string | null = null;

    static setLastVerifiedPageUrl(url: string): void {
        this.lastVerifiedPageUrl = url;
    }

    static getLastVerifiedPageUrl(): string | null {
        return this.lastVerifiedPageUrl;
    }

    static reset(): void {
        this.lastVerifiedPageUrl = null;
    }

    /**
     * Compares two URLs by path only (query strings / fragments ignored),
     * exactly like `DriverActions.isSamePageContext` in the Java stack.
     */
    static isSamePageContext(expectedUrl: string | null, actualUrl: string | null): boolean {

        if (!expectedUrl || !actualUrl) return true; // cannot tell - never false-positive

        try {
            return new URL(expectedUrl).pathname === new URL(actualUrl).pathname;
        } catch {
            return true; // malformed URL - never false-positive
        }
    }
}

export default PageContext;

