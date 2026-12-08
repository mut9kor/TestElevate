package com.bosch.automation.selfhealing.analysis;

import org.json.JSONObject;

/**
 * A single reviewable auto-fix candidate, persisted in Reports/pending-locator-fixes.json.
 * Keyed by element+page+failedLocator+proposedLocator so repeated occurrences across analysis
 * runs are merged (occurrence count bumped) instead of duplicated.
 * <p>
 * Status is a state machine, not a one-way lock:
 * PENDING -> APPROVED -> (auto-fix write + validation) -> VERIFIED
 *                                                       -> REVERT_NEEDED (auto-reverted, kept as audit trail)
 * Re-approval from REJECTED/REVERT_NEEDED/VERIFIED is always allowed.
 */
public class PendingFix {
    public String id;               // stable key: sha of element|page|failedLocator|proposedLocator
    public String element;
    public String page;
    public String failedLocator;
    public String proposedLocator;
    public String healingReason;
    public String status = "PENDING"; // PENDING | APPROVED | VERIFIED | REVERT_NEEDED | REJECTED
    public int occurrences = 1;
    public String firstSeen;
    public String lastSeen;
    public String screenshot;
    public String appliedFilePath; // set once attemptAutoFix has written to a file, used for revert
    // Additional context so the review card shows WHY the heal happened, not just the locators
    public String browser;
    public String scenario;
    public String feature;
    public String errorMessage; // original Cucumber step failure message, when available
    // "selenium" | "playwright" - decides how Approve rewrites source (By.* vs SelectorSpec)
    public String framework;
    // Playwright only: "<PageObject>.<field>" rewritten on Approve (used for targeted revert)
    public String appliedField;

    public static final String FRAMEWORK_SELENIUM = "selenium";
    public static final String FRAMEWORK_PLAYWRIGHT = "playwright";

    /**
     * Playwright heals are logged by DriverActions.ts with a Playwright source expression
     * (page.getByRole(...)) and a *.spec.ts feature; everything else is Selenium.
     */
    public static String detectFramework(String failedLocator, String proposedLocator, String feature) {
        // The failed locator is what lives in source, so it decides first: a Selenium By.* locator
        // is always a Selenium fix, even when the proposal is a Playwright-style expression.
        if (failedLocator != null && failedLocator.trim().startsWith("By.")) return FRAMEWORK_SELENIUM;
        if (startsWithPage(failedLocator)) return FRAMEWORK_PLAYWRIGHT;
        if (startsWithPage(proposedLocator)) return FRAMEWORK_PLAYWRIGHT;
        if (feature != null && feature.trim().matches("(?i).*\\.(spec|test)\\.[cm]?[jt]s$")) return FRAMEWORK_PLAYWRIGHT;
        return FRAMEWORK_SELENIUM;
    }

    private static boolean startsWithPage(String s) {
        return s != null && s.trim().startsWith("page.");
    }

    public boolean isPlaywright() {
        if (framework == null || framework.isEmpty()) {
            framework = detectFramework(failedLocator, proposedLocator, feature);
        }
        return FRAMEWORK_PLAYWRIGHT.equals(framework);
    }

    public static String buildKey(String element, String page, String failedLocator, String proposedLocator) {
        String raw = safe(element) + "|" + safe(page) + "|" + safe(failedLocator) + "|" + safe(proposedLocator);
        return Integer.toHexString(raw.hashCode());
    }

    private static String safe(String s) { return s == null ? "" : s; }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("element", element);
        o.put("page", page);
        o.put("failedLocator", failedLocator);
        o.put("proposedLocator", proposedLocator);
        o.put("healingReason", healingReason);
        o.put("status", status);
        o.put("occurrences", occurrences);
        o.put("firstSeen", firstSeen);
        o.put("lastSeen", lastSeen);
        o.put("screenshot", screenshot == null ? "" : screenshot);
        o.put("appliedFilePath", appliedFilePath == null ? "" : appliedFilePath);
        o.put("browser", browser == null ? "" : browser);
        o.put("scenario", scenario == null ? "" : scenario);
        o.put("feature", feature == null ? "" : feature);
        o.put("errorMessage", errorMessage == null ? "" : errorMessage);
        o.put("framework", isPlaywright() ? FRAMEWORK_PLAYWRIGHT : FRAMEWORK_SELENIUM);
        o.put("appliedField", appliedField == null ? "" : appliedField);
        return o;
    }

    public static PendingFix fromJson(JSONObject o) {
        PendingFix f = new PendingFix();
        f.id = o.optString("id", null);
        f.element = o.optString("element", null);
        f.page = o.optString("page", null);
        f.failedLocator = o.optString("failedLocator", null);
        f.proposedLocator = o.optString("proposedLocator", null);
        f.healingReason = o.optString("healingReason", null);
        f.status = o.optString("status", "PENDING");
        f.occurrences = o.optInt("occurrences", 1);
        f.firstSeen = o.optString("firstSeen", null);
        f.lastSeen = o.optString("lastSeen", null);
        f.screenshot = o.optString("screenshot", null);
        f.appliedFilePath = o.optString("appliedFilePath", null);
        f.browser = o.optString("browser", null);
        f.scenario = o.optString("scenario", null);
        f.feature = o.optString("feature", null);
        f.errorMessage = o.optString("errorMessage", null);
        f.appliedField = o.optString("appliedField", null);
        String fw = o.optString("framework", "");
        f.framework = fw.isEmpty() || (f.failedLocator != null && f.failedLocator.trim().startsWith("By."))
                ? detectFramework(f.failedLocator, f.proposedLocator, f.feature) : fw;
        return f;
    }
}

