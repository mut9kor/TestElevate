import { expect, Locator, Page, test } from '@playwright/test';
import { PageContext } from './PageContext';
import { HealingLogger } from './selfhealing/HealingLogger';
import { LocatorRepository } from './selfhealing/LocatorRepository';
import { McpRepairAgent } from './selfhealing/McpRepairAgent';
import { PageObjectAutoFixer } from './selfhealing/PageObjectAutoFixer';
import { SelectorSpec } from './selfhealing/SelectorSpec';
import { SelfHealingLocator } from './selfhealing/SelfHealingLocator';
import { Properties } from './analysis/Properties';

/**
 * Logged wrappers around Playwright actions, with the same self-healing
 * chain as the Selenium `DriverActions`:
 *
 *   persisted override -> action -> page-mismatch guard
 *                      -> static healing (DOM digest)
 *                      -> MCP healing (last resort)
 *                      -> retry -> persist + auto-fix + log
 *
 * Page objects pass a `SelectorSpec` so a failure can be repaired,
 * persisted and written back to source. A raw `Locator` is still accepted
 * for hand-written/dynamic cases, but then only logging happens.
 */
export type Target = SelectorSpec | Locator;

export class DriverActions {

    /** Default action timeout in milliseconds. */
    private static readonly TIMEOUT = 15_000;

    /* ------------------------------------------------------------------ */
    /* public API                                                          */
    /* ------------------------------------------------------------------ */

    /**
     * Click an element.
     */
    static async click(page: Page, target: Target, elementName: string): Promise<void> {

        await this.perform(page, target, elementName, 'Click', async (locator) => {
            await locator.scrollIntoViewIfNeeded().catch(() => { /* non-fatal */ });
            await locator.click({ timeout: this.TIMEOUT });
        });
    }

    /** Scroll a target into view without interacting with it. */
    static async scrollIntoView(page: Page, target: Target, elementName: string): Promise<void> {

        await this.perform(page, target, elementName, 'Scroll into view', async (locator) => {
            await locator.scrollIntoViewIfNeeded({ timeout: this.TIMEOUT });
        });
    }

    /**
     * Enter text into an input.
     */
    static async fill(
        page: Page,
        target: Target,
        value: string,
        elementName: string
    ): Promise<void> {

        if (value === null || value === undefined) {
            /* Data problem, not a locator problem - never heal this. */
            throw new Error(
                `Text value was null for '${elementName}' - this is a test-data issue, not a locator issue.`
            );
        }

        await this.perform(page, target, elementName, 'Fill', async (locator) => {
            await locator.scrollIntoViewIfNeeded().catch(() => { /* non-fatal */ });
            await locator.fill(value, { timeout: this.TIMEOUT });
        });

        console.log(`Entered '${value}' in: ${elementName}`);
    }

    /**
     * Select an option from a dropdown.
     *
     * Handles both native <select> elements and custom combobox widgets
     * (the Bosch checkout renders a button plus a role="option" listbox).
     */
    static async selectOption(
        page: Page,
        target: Target,
        value: string,
        elementName: string
    ): Promise<void> {

        await this.perform(page, target, elementName, 'Select', async (locator) => {

            await locator.scrollIntoViewIfNeeded().catch(() => { /* non-fatal */ });

            const tag = await locator
                .evaluate((el: Element) => el.tagName.toLowerCase())
                .catch(() => '');

            if (tag === 'select') {

                await locator
                    .selectOption({ label: value })
                    .catch(async () => { await locator.selectOption(value); });

            } else {

                /* Custom widget: open the trigger, then pick the option. */
                await locator.click({ timeout: this.TIMEOUT });

                const escaped = value.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

                const option = page
                    .getByRole('option', { name: new RegExp(`^\\s*${escaped}\\s*$`, 'i') })
                    .first();

                await option.waitFor({ state: 'visible', timeout: 10_000 });
                await option.click();
            }
        });

        console.log(`Selected '${value}' in: ${elementName}`);
    }

    /**
     * Check a checkbox.
     */
    static async check(page: Page, target: Target, elementName: string): Promise<void> {

        await this.perform(page, target, elementName, 'Check', async (locator) => {
            await locator.check({ timeout: this.TIMEOUT });
        });
    }

    /**
     * Uncheck a checkbox.
     */
    static async uncheck(page: Page, target: Target, elementName: string): Promise<void> {

        await this.perform(page, target, elementName, 'Uncheck', async (locator) => {
            await locator.uncheck({ timeout: this.TIMEOUT });
        });
    }

    /**
     * Press a keyboard key.
     */
    static async press(
        page: Page,
        target: Target,
        key: string,
        elementName: string
    ): Promise<void> {

        await this.perform(page, target, elementName, `Press '${key}'`, async (locator) => {
            await locator.press(key, { timeout: this.TIMEOUT });
        });
    }

    /**
     * Wait for an element to become visible.
     */
    static async waitForVisible(
        page: Page,
        target: Target,
        elementName: string
    ): Promise<void> {

        await this.perform(page, target, elementName, 'Wait for visible', async (locator) => {
            await locator.waitFor({ state: 'visible', timeout: this.TIMEOUT });
        });
    }

    /**
     * Page/heading verification. Routed through the healing chain so a
     * renamed heading is triaged exactly like the Java stack: either healed
     * (session-only, never auto-fixed) or reported as PAGE_MISMATCH.
     *
     * On success the current URL becomes the page-mismatch baseline.
     */
    static async expectVisible(
        page: Page,
        target: Target,
        elementName: string
    ): Promise<void> {

        await this.perform(page, target, elementName, 'Verify page', async (locator) => {
            await expect(locator).toBeVisible();
        });

        PageContext.setLastVerifiedPageUrl(page.url());
    }

    /**
     * Check whether an element is visible.
     */
    static async isVisible(page: Page, target: Target): Promise<boolean> {
        return this.resolve(page, target).isVisible();
    }

    /**
     * Check whether an element is enabled.
     */
    static async isEnabled(page: Page, target: Target): Promise<boolean> {
        return this.resolve(page, target).isEnabled();
    }

    /** Live locator for a spec, honouring cached/persisted heals. */
    static resolve(page: Page, target: Target): Locator {
        return target instanceof SelectorSpec
            ? this.effectiveSpec(target).toLocator(page)
            : target;
    }

    /* ------------------------------------------------------------------ */
    /* healing pipeline                                                    */
    /* ------------------------------------------------------------------ */

    private static isSelfHealingEnabled(): boolean {
        return Properties.getBool('Enable_Self_Healing', false);
    }

    /** Session cache first, then the persisted override, then the coded spec. */
    private static effectiveSpec(spec: SelectorSpec): SelectorSpec {
        return (
            SelfHealingLocator.getCached(spec) ??
            LocatorRepository.getOverride(spec) ??
            spec
        );
    }

    private static async perform(
        page: Page,
        target: Target,
        elementName: string,
        actionLabel: string,
        action: (locator: Locator) => Promise<void>
    ): Promise<void> {

        const spec = target instanceof SelectorSpec ? this.effectiveSpec(target) : null;
        const locator = spec ? spec.toLocator(page) : (target as Locator);

        try {
            await action(locator);
            console.log(`${actionLabel} OK: ${elementName}`);
            return;

        } catch (error) {

            console.log(`${actionLabel} failed: ${elementName}`);

            /* Raw Locator or healing switched off - nothing to repair. */
            if (!spec || !this.isSelfHealingEnabled()) {
                throw error;
            }

            const failedExpression = spec.toSourceExpression();

            /*
             * Page-mismatch guard: the browser left the page that was last
             * verified (back button, unexpected redirect), so the element
             * genuinely is not here. That is a navigation bug, not a broken
             * locator - report it distinctly and do not heal.
             */
            const expectedPage = PageContext.getLastVerifiedPageUrl();
            const actualPage = page.url();

            if (expectedPage && !PageContext.isSamePageContext(expectedPage, actualPage)) {
                HealingLogger.logPageMismatch(
                    elementName,
                    failedExpression,
                    expectedPage,
                    actualPage,
                    this.context()
                );
                throw error;
            }

            /*
             * 1. static healing
             *
             * Skipped for `mcpOnly` fields: the static pass only accepts a
             * fallback that is unique in the DOM digest, so for a repeated
             * element (product grid, list row) it either finds nothing or
             * locks onto a sibling - a silent wrong-element heal.
             */
            let healed = spec.mcpOnly
                ? null
                : await SelfHealingLocator.tryHeal(page, spec);

            if (spec.mcpOnly) {
                console.log(
                    `Self-healing triggered for: '${spec.elementName}' [${failedExpression}]`
                );
                console.log('  Static healing skipped (mcpOnly: element repeats on the page)');
            }

            /* 2. MCP healing - last resort */
            if (!healed && McpRepairAgent.isEnabled()) {
                healed = await McpRepairAgent.tryRepair(page, spec);
            }

            if (healed) {
                try {
                    await action(healed.toLocator(page));

                    console.log(`${actionLabel} OK (self-healed): ${elementName}`);

                    this.recordHeal(page, spec, healed, elementName);
                    return;

                } catch (healError) {
                    console.log(`Healing retry failed: ${(healError as Error).message}`);
                }
            }

            HealingLogger.logHealingFailed(
                elementName,
                failedExpression,
                actualPage,
                this.context()
            );

            throw error;
        }
    }

    /** Persist, write back to source and log a successful heal. */
    private static recordHeal(
        page: Page,
        original: SelectorSpec,
        healed: SelectorSpec,
        elementName: string
    ): void {

        SelfHealingLocator.cache(original, healed);
        LocatorRepository.saveHealedLocator(original, healed, page.url());
        PageObjectAutoFixer.apply(original, healed);

        HealingLogger.logHealing(
            elementName,
            original.toSourceExpression(),
            healed.toSourceExpression(),
            page.url(),
            this.context()
        );
    }

    /**
     * Scenario/feature/screenshot context for the healing log, so the Java
     * FailureAnalyzer can correlate entries exactly like Cucumber runs.
     */
    private static context(): { browser: string; scenario: string; feature: string; screenshot: string } {

        try {
            const info = test.info();

            const screenshot = info.attachments.find(
                (attachment) => attachment.name === 'screenshot' && attachment.path
            )?.path;

            return {
                browser: DriverActions.browserName(info.project?.name ?? ''),
                scenario: info.title,
                feature: info.titlePath[0] ?? info.file ?? '',
                screenshot: screenshot ?? '',
            };
        } catch {
            /* Called outside a running test (e.g. a setup helper). */
            return { browser: '', scenario: '', feature: '', screenshot: '' };
        }
    }

    /** Keep in sync with PlaywrightResultParser.normaliseBrowser() on the Java side. */
    private static browserName(project: string): string {
        const p = (project || '').trim().toLowerCase();
        if (!p) return '';
        if (p.includes('edge')) return 'edge';
        if (p.includes('chrom')) return 'chrome';
        if (p.includes('firefox')) return 'firefox';
        if (p.includes('webkit') || p.includes('safari')) return 'safari';
        return p;
    }
}

export { SelectorSpec };
export default DriverActions;
