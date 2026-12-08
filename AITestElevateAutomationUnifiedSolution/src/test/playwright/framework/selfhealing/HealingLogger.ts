import fs from 'fs';
import path from 'path';
import { Properties } from '../analysis/Properties';

/**
 * Writes self-healing events into the SAME files, with the SAME line
 * format, that the existing Java failure-analysis pipeline already reads:
 *
 *   Reports/healing-log.json         - successful heals
 *   Reports/healing-failed-log.json  - failed heal attempts / page mismatches
 *
 * One JSON object per line, fields exactly as in
 * com.bosch.automation.selfhealing.analysis.HealingLogEntry:
 *
 *   runId, browser, scenario, feature, timestamp, element, failed,
 *   healed, page, healingReason, screenshot
 *
 * Nothing new is generated for reporting - run `run-failure-analysis.bat`
 * (mvn exec:java@failure-analysis) afterwards exactly as for Selenium runs.
 */

export const HEALING_LOG_FILE = 'Reports/healing-log.json';
export const HEALING_FAILED_LOG_FILE = 'Reports/healing-failed-log.json';
export const RUN_ID_MARKER = 'Reports/current-run-id.txt';

/** Values recognised by FailureAnalyzer.HealingLoggerReasons. */
export const HealingReason = {
    LOCATOR_NOT_FOUND: 'LOCATOR_NOT_FOUND',
    NO_FALLBACK_FOUND: 'NO_FALLBACK_FOUND',
    PAGE_MISMATCH: 'PAGE_MISMATCH',
} as const;

export interface HealingContext {
    /** Normalised browser (chrome|edge|firefox|safari); falls back to config when blank. */
    browser?: string;
    scenario?: string;
    feature?: string;
    screenshot?: string;
}

export class HealingLogger {

    private static healingCount = 0;

    static getHealingCount(): number {
        return this.healingCount;
    }

    static reset(): void {
        this.healingCount = 0;
    }

    /** Successful heal - the step passed after the locator was repaired. */
    static logHealing(
        elementName: string,
        failed: string,
        healed: string,
        pageUrl: string,
        context: HealingContext = {}
    ): void {

        this.healingCount++;

        console.log(`SELF-HEALED [${elementName}]: ${failed} -> ${healed}`);

        this.append(HEALING_LOG_FILE, {
            element: elementName,
            failed,
            healed,
            page: pageUrl,
            healingReason: HealingReason.LOCATOR_NOT_FOUND,
            ...context,
        });
    }

    /** No fallback and no MCP suggestion worked - a real locator defect. */
    static logHealingFailed(
        elementName: string,
        failed: string,
        pageUrl: string,
        context: HealingContext = {}
    ): void {

        console.log(`SELF-HEALING FAILED for: ${elementName} [${failed}]`);

        this.append(HEALING_FAILED_LOG_FILE, {
            element: elementName,
            failed,
            healed: '',
            page: pageUrl,
            healingReason: HealingReason.NO_FALLBACK_FOUND,
            ...context,
        });
    }

    /** The browser is no longer on the page that was last verified. */
    static logPageMismatch(
        elementName: string,
        failed: string,
        expectedPage: string,
        actualPage: string,
        context: HealingContext = {}
    ): void {

        console.log(
            `PAGE MISMATCH for [${elementName}]: expected '${expectedPage}', now on '${actualPage}'`
        );

        this.append(HEALING_FAILED_LOG_FILE, {
            element: elementName,
            failed,
            healed: '',
            page: actualPage,
            healingReason: HealingReason.PAGE_MISMATCH,
            ...context,
        });
    }

    /* ------------------------------------------------------------------ */
    /* internals                                                           */
    /* ------------------------------------------------------------------ */

    private static append(
        file: string,
        data: {
            element: string;
            failed: string;
            healed: string;
            page: string;
            healingReason: string;
        } & HealingContext
    ): void {

        try {
            const target = path.resolve(process.cwd(), file);
            fs.mkdirSync(path.dirname(target), { recursive: true });

            const entry = {
                runId: this.runId(),
                browser: data.browser || this.browser(),
                scenario: data.scenario ?? '',
                feature: data.feature ?? '',
                timestamp: new Date().toISOString(),
                element: data.element ?? '',
                failed: data.failed ?? '',
                healed: data.healed ?? '',
                page: data.page ?? '',
                healingReason: data.healingReason ?? '',
                screenshot: data.screenshot ?? '',
            };

            /* De-duplicate on element + failed + page, exactly like HealingLogger.java */
            const kept: string[] = [];

            if (fs.existsSync(target)) {
                for (const line of fs.readFileSync(target, 'utf-8').split(/\r?\n/)) {
                    if (!line.trim()) continue;
                    try {
                        const existing = JSON.parse(line);
                        if (
                            existing.element === entry.element &&
                            existing.failed === entry.failed &&
                            existing.page === entry.page
                        ) {
                            continue; // stale entry for the same key - replace it
                        }
                    } catch {
                        /* keep unparseable legacy lines untouched */
                    }
                    kept.push(line);
                }
            }

            kept.push(JSON.stringify(entry));
            fs.writeFileSync(target, `${kept.join('\n')}\n`, 'utf-8');

        } catch (error) {
            console.warn(`[HealingLogger] Failed to write ${file}: ${(error as Error).message}`);
        }
    }

    /** Run marker stamped by global-setup, read by FailureAnalyzer. */
    private static runId(): string {
        try {
            const marker = path.resolve(process.cwd(), RUN_ID_MARKER);
            if (fs.existsSync(marker)) {
                return fs.readFileSync(marker, 'utf-8').trim();
            }
        } catch {
            /* fall through */
        }
        return process.env.RUN_ID ?? '';
    }

    /**
     * Must match one of `Failure_Analysis_Browsers` so the Java analyzer
     * correlates Playwright heals with the same browser bucket.
     */
    private static browser(): string {
        const configured = Properties.get('Failure_Analysis_Browsers', 'chrome');
        return (process.env.PW_BROWSER || configured.split(',')[0] || 'chrome').trim();
    }
}

export default HealingLogger;



