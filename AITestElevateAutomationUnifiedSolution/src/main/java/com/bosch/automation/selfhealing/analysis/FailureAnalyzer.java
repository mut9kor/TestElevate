package com.bosch.automation.selfhealing.analysis;

import com.bosch.automation.utilities.ApplicationProperties;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Correlates Cucumber JSON step results (ALL failures — env/bugs/unhealed) with the self-healing
 * logs (healing-log.json = successful heals, healing-failed-log.json = failed heal attempts) to
 * classify every failure and produce reviewable auto-fix candidates.
 * <p>
 * Primary correlation key: runId + browser + scenario (+ element, when available).
 * Legacy healing-log entries written before runId existed fall back to a timestamp-window match
 * against the scenario's start_timestamp.
 */
public class FailureAnalyzer {

    private static final Logger log = LoggerFactory.getLogger(FailureAnalyzer.class);
    private static final ApplicationProperties properties = new ApplicationProperties();

    public static final String HEALING_LOG_FILE = "Reports/healing-log.json";
    public static final String HEALING_FAILED_LOG_FILE = "Reports/healing-failed-log.json";
    private static final long LEGACY_MATCH_WINDOW_SECONDS = 120;

    public static class ClassifiedFailure {
        public FailedStep step;
        public FailureCategory category;
        public HealingLogEntry matchedHealing; // may be null for UNHANDLED_FAILURE
        public String screenshot;
    }

    public static class AnalysisResult {
        public List<ClassifiedFailure> failures = new ArrayList<>();
        public Map<String, PendingFix> pendingFixes = new LinkedHashMap<>();
    }
    /**
     * Scopes a list of healing-log entries down to just the most recent test run, using runId
     * (stamped once per suite invocation). Without this, every entry ever recorded since inception
     * gets reprocessed on every analysis run, making old/stale candidates reappear forever.
     * Falls back to returning everything unfiltered if no entry has a runId at all (very old logs).
     */
    private List<HealingLogEntry> filterToLatestRun(List<HealingLogEntry> entries) {
        String latestRunId = null;
        Instant latestTs = null;
        for (HealingLogEntry e : entries) {
            Instant ts = parseFlexible(e.timestamp);
            if (ts == null) continue;
            if (latestTs == null || ts.isAfter(latestTs)) {
                latestTs = ts;
                latestRunId = e.hasRunId() ? e.runId : null;
            }
        }
        if (latestRunId == null) {
            return entries; // no runId info available at all — best effort, don't filter
        }
        List<HealingLogEntry> filtered = new ArrayList<>();
        for (HealingLogEntry e : entries) {
            if (latestRunId.equals(e.runId)) filtered.add(e);
        }
        return filtered;
    }
    /** Which test report the failed steps are read from. Healing logs are shared by both. */
    public enum Source { CUCUMBER, PLAYWRIGHT }

    private final Source source;

    public FailureAnalyzer() {
        this(Source.CUCUMBER);
    }

    public FailureAnalyzer(Source source) {
        this.source = source == null ? Source.CUCUMBER : source;
    }

    public AnalysisResult analyze() {
        AnalysisResult result = new AnalysisResult();

        List<FailedStep> failedSteps = source == Source.PLAYWRIGHT
                ? loadPlaywrightFailures()
                : loadCucumberFailures();
//        List<HealingLogEntry> healedEntries = filterToLatestRun(loadHealingEntries(HEALING_LOG_FILE, false));
//        List<HealingLogEntry> failedHealEntries = filterToLatestRun(loadHealingEntries(HEALING_FAILED_LOG_FILE, true));
//        List<HealingLogEntry> healedEntries = loadHealingEntries(HEALING_LOG_FILE, false);
//        List<HealingLogEntry> failedHealEntries = loadHealingEntries(HEALING_FAILED_LOG_FILE, true);



        List<HealingLogEntry> rawHealed = loadHealingEntries(HEALING_LOG_FILE, false);
        List<HealingLogEntry> rawFailedHeal = loadHealingEntries(HEALING_FAILED_LOG_FILE, true);

        // Determine "the current run" from the marker file written at suite start (see
        // XrayResultReporter.onStart()) — NOT by finding the max-timestamp entry across the log
        // files. That approach is unreliable: if this run doesn't re-trigger a previously-healed
        // locator (the common case — once healed, the source is auto-fixed and won't fail again),
        // its stale entry from an OLD run never gets refreshed/replaced, yet may still hold the
        // max timestamp in the file if nothing newer was appended this run, wrongly making it look
        // like "the latest run".
        String latestRunId = readCurrentRunIdMarker();
        if (latestRunId == null) {
            // Fallback for legacy/manual invocations without a marker file present.
            List<HealingLogEntry> combined = new ArrayList<>(rawHealed);
            combined.addAll(rawFailedHeal);
            latestRunId = findLatestRunId(combined);
        }

        // Standalone Playwright analysis runs outside any Cucumber hook, so ScenarioContext has
        // no runId yet - seed it so findBestMatch's Tier-1 (runId) correlation still applies.
        if (source == Source.PLAYWRIGHT && latestRunId != null
                && com.bosch.automation.testbase.ScenarioContext.getRunId() == null) {
            com.bosch.automation.testbase.ScenarioContext.setRunId(latestRunId);
        }

        List<HealingLogEntry> healedEntries = filterByRunId(rawHealed, latestRunId);
        List<HealingLogEntry> failedHealEntries = filterByRunId(rawFailedHeal, latestRunId);

        // Build fresh candidates ONLY from current run (filtered healing logs), don't merge with
        // historical pending-locator-fixes.json. The review dashboard shows current run only.
        result.pendingFixes = new LinkedHashMap<>();

        // Track which healing-log entries got consumed via a genuinely-failed Cucumber step,
        // so we don't double-report them below.
        Set<HealingLogEntry> consumedHealed = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<HealingLogEntry> consumedFailedHeal = Collections.newSetFromMap(new IdentityHashMap<>());

        for (FailedStep step : failedSteps) {
            result.failures.add(classifyOne(step, healedEntries, failedHealEntries, result.pendingFixes,
                    consumedHealed, consumedFailedHeal));
        }

        // IMPORTANT: a successful self-heal makes the retried step ultimately PASS, so Cucumber's
        // JSON report never records it as "failed" — meaning the loop above (which only walks
        // Cucumber-reported failures) misses the vast majority of real healing events. Every
        // healing-log entry represents a locator that genuinely needs a permanent fix regardless
        // of whether the scenario it belongs to ultimately passed, so process ALL of them directly.
        for (HealingLogEntry e : healedEntries) {
            if (consumedHealed.contains(e)) continue;
            ClassifiedFailure cf = new ClassifiedFailure();
            cf.matchedHealing = e;
            cf.screenshot = e.screenshot;
            if (HealingLoggerReasons.PAGE_MISMATCH.equals(e.healingReason)) {
                cf.category = FailureCategory.PAGE_MISMATCH;
            } else {
                cf.category = FailureCategory.HEALED_TRANSIENT;
                if (e.healed != null && !e.healed.isEmpty()) {
                    PendingFixStore.merge(result.pendingFixes, e.element, e.page,
                            e.failed, e.healed, e.healingReason, e.timestamp, e.screenshot,
                            e.browser, e.scenario, e.feature, null);
                }
            }
            result.failures.add(cf);
        }

        // Same reasoning for failed-heal attempts — the step may still have ultimately passed via
        // a later fallback/MCP repair, so it won't show up as a Cucumber failure either.
        for (HealingLogEntry e : failedHealEntries) {
            if (consumedFailedHeal.contains(e)) continue;
            ClassifiedFailure cf = new ClassifiedFailure();
            cf.matchedHealing = e;
            cf.screenshot = e.screenshot;
            cf.category = FailureCategory.HEALING_FAILED;
            result.failures.add(cf);
        }

        // Append current run's candidates to the historical audit trail (pending-locator-fixes.json).
        // Load existing, merge in new candidates, save back. This preserves APPROVED/REJECTED statuses
        // from previous runs while adding fresh PENDING candidates from the current run.
        Map<String, PendingFix> auditTrail = PendingFixStore.load();
        for (Map.Entry<String, PendingFix> entry : result.pendingFixes.entrySet()) {
            PendingFix newFix = entry.getValue();
            PendingFix existing = auditTrail.get(newFix.id);
            if (existing != null) {
                // Merge: bump occurrences, update lastSeen, but reset status to PENDING if it appears again
                existing.occurrences++;
                existing.lastSeen = newFix.lastSeen;
                existing.status = "PENDING"; // Reset — if still breaking, needs fresh review
                if ((existing.screenshot == null || existing.screenshot.isEmpty()) && newFix.screenshot != null) {
                    existing.screenshot = newFix.screenshot;
                }
            } else {
                // New candidate — add to audit trail
                auditTrail.put(newFix.id, newFix);
            }
        }
        PendingFixStore.save(auditTrail);
        
        return result;
    }

    /** Reads the runId marker file written by XrayResultReporter.onStart() for the most recent
     *  suite invocation. Returns null if the marker doesn't exist (e.g. very first run, or an
     *  older build that hasn't been updated to write it yet). */
    private String readCurrentRunIdMarker() {
        try {
            Path marker = Paths.get("Reports/current-run-id.txt");
            if (!Files.exists(marker)) return null;
            String content = new String(Files.readAllBytes(marker), StandardCharsets.UTF_8).trim();
            return content.isEmpty() ? null : content;
        } catch (Exception e) {
            log.warn("[FailureAnalyzer] Failed to read current-run-id.txt marker: {}", e.getMessage());
            return null;
        }
    }

    /** Finds the runId of the entry with the latest timestamp across a combined entry list. */
    private String findLatestRunId(List<HealingLogEntry> entries) {
        String latestRunId = null;
        Instant latestTs = null;
        for (HealingLogEntry e : entries) {
            Instant ts = parseFlexible(e.timestamp);
            if (ts == null) continue;
            if (latestTs == null || ts.isAfter(latestTs)) {
                latestTs = ts;
                latestRunId = e.hasRunId() ? e.runId : null;
            }
        }
        return latestRunId;
    }
    /** Filters entries down to just the given runId; returns everything unfiltered if runId is null (legacy/no-runId data). */
    private List<HealingLogEntry> filterByRunId(List<HealingLogEntry> entries, String runId) {
        if (runId == null) return entries;
        List<HealingLogEntry> filtered = new ArrayList<>();
        for (HealingLogEntry e : entries) {
            if (runId.equals(e.runId)) filtered.add(e);
        }
        return filtered;
    }

    private ClassifiedFailure classifyOne(FailedStep step, List<HealingLogEntry> healedEntries,
                                           List<HealingLogEntry> failedHealEntries,
                                           Map<String, PendingFix> pendingFixes,
                                           Set<HealingLogEntry> consumedHealed,
                                           Set<HealingLogEntry> consumedFailedHeal) {
        ClassifiedFailure cf = new ClassifiedFailure();
        cf.step = step;

        // Test-data / non-locator issues (e.g. null/blank value passed to enterText) must NEVER be
        // correlated against healing logs at all. They didn't go through the self-healing catch
        // block, so any "match" found here (especially via findBestMatch's Tier-3 unambiguous
        // fallback) is a false positive against an unrelated stale healing entry from earlier in
        // the same scenario/browser. Route these straight to Unhandled Bugs / Env Failures.
        if (isLikelyDataIssue(step.errorMessage)) {
            cf.category = FailureCategory.UNHANDLED_FAILURE;
            return cf;
        }

        HealingLogEntry match = findBestMatch(healedEntries, step, false);
        if (match != null) {
            consumedHealed.add(match);
            cf.matchedHealing = match;
            cf.screenshot = match.screenshot;
            if (HealingLoggerReasons.PAGE_MISMATCH.equals(match.healingReason)) {
                cf.category = FailureCategory.PAGE_MISMATCH;
            } else {
                cf.category = FailureCategory.HEALED_TRANSIENT;
                if (match.healed != null && !match.healed.isEmpty()) {
                    // Only attribute this step's error message to the fix card if the healing entry
                    // is actually element-correlated with the failed step — otherwise an unrelated
                    // genuine failure elsewhere in the same scenario/browser gets wrongly mixed in.
                    String correlatedError = elementRelates(match, step) ? step.errorMessage : null;
                    PendingFixStore.merge(pendingFixes, match.element, match.page,
                            match.failed, match.healed, match.healingReason, match.timestamp, match.screenshot,
                            match.browser, match.scenario, match.feature,
                            correlatedError);
                }
            }
            return cf;
        }

//        HealingLogEntry failedMatch = findBestMatch(failedHealEntries, step, true);
//        if (failedMatch != null) {
//            consumedFailedHeal.add(failedMatch);
//            cf.matchedHealing = failedMatch;
//            cf.screenshot = failedMatch.screenshot;
//            cf.category = FailureCategory.HEALING_FAILED;
//            return cf;
//        }
//
//        cf.category = FailureCategory.UNHANDLED_FAILURE;
//        return cf;
//    }


        HealingLogEntry failedMatch = findBestMatch(failedHealEntries, step, true);
        if (failedMatch != null) {
            consumedFailedHeal.add(failedMatch);
            cf.matchedHealing = failedMatch;
            cf.screenshot = failedMatch.screenshot;
            cf.category = HealingLoggerReasons.PAGE_MISMATCH.equals(failedMatch.healingReason)
                    ? FailureCategory.PAGE_MISMATCH
                    : FailureCategory.HEALING_FAILED;
            return cf;
        }

        // No healing correlation at all — but the raw exception itself may still indicate a
        // page-navigation/context problem (stale element after reload, frame detached, alert
        // blocking navigation, etc.) rather than a genuine app/locator bug. Route these to
        // Page-Mismatch instead of Unhandled so they're triaged correctly.
        cf.category = isLikelyPageMismatch(step.errorMessage) ? FailureCategory.PAGE_MISMATCH : FailureCategory.UNHANDLED_FAILURE;
        return cf;
    }

    /**
     * Heuristic: true if the error message matches known Selenium/browser exception patterns that
     * typically indicate the page navigated/reloaded/changed context out from under the test
     * (stale elements, detached frames, unexpected alerts, closed windows) — as opposed to a
     * genuine application bug or a simple "locator no longer valid" case.
     */
    private boolean isLikelyPageMismatch(String errorMessage) {
        if (errorMessage == null || errorMessage.isBlank()) return false;
        String lower = errorMessage.toLowerCase();
        return lower.contains("stale element reference")
                || lower.contains("no such window")
                || lower.contains("target frame detached")
                || lower.contains("frame not found")
                || lower.contains("unable to locate frame")
                || lower.contains("current frame")
                || lower.contains("unexpected alert")
                || lower.contains("cannot determine loading status")
                || lower.contains("javascript error")
                || lower.contains("navigation");
    }

    /**
     * Heuristic: true if the error message indicates a genuine test-data / input-validation issue
     * (e.g. null value passed to enterText) rather than a locator or navigation problem. These must
     * be excluded from healing-log correlation entirely — see classifyOne() above.
     */
    private boolean isLikelyDataIssue(String errorMessage) {
        if (errorMessage == null || errorMessage.isBlank()) return false;
        String lower = errorMessage.toLowerCase();
        return lower.contains("test-data issue")
                || lower.contains("not a locator/healing issue")
                || lower.contains("value was null");
    }

    /**
     * Best-effort match: prefer runId+browser+scenario+element-correlated; falls back to legacy
     * timestamp-window matching (also element-correlated).
     * <p>
     * The ambiguous "only one candidate in this scenario" fallback is ONLY allowed when
     * {@code allowAmbiguousFallback} is true (used for failed-heal-attempt entries, where a
     * genuinely-failed Cucumber step legitimately correlates with the healing attempt that caused
     * it). It is deliberately disabled for successful heals: per design, a successful self-heal
     * makes the retried step ultimately PASS, so Cucumber's JSON report never records it as
     * failed — meaning any genuinely-failed step appearing in the same scenario as a successful
     * heal is always an unrelated event, and blindly correlating them would wrongly mix an
     * unrelated failure's error message into a clean auto-fix candidate (or hide the real failure
     * entirely from the Unhandled Bugs section).
     */
    private HealingLogEntry findBestMatch(List<HealingLogEntry> entries, FailedStep step, boolean allowAmbiguousFallback) {
        String runId = com.bosch.automation.testbase.ScenarioContext.getRunId();

        // Tier 1: runId + browser + scenario + element correlation (strongest signal)
        for (HealingLogEntry e : entries) {
            if (e.hasRunId() && runId != null && e.runId.equals(runId)
                    && sameOrBlank(e.browser, step.browser) && sameOrBlank(e.scenario, step.scenario)
                    && elementRelates(e, step)) {
                return e;
            }
        }
        // Tier 2: legacy timestamp-window + element correlation
        for (HealingLogEntry e : entries) {
            if (e.hasRunId()) continue; // already tried above
            if (!sameOrBlank(e.browser, step.browser)) continue;
            if (!sameOrBlank(e.scenario, step.scenario)) continue;
            if (withinWindow(e.timestamp, step.startTimestamp) && elementRelates(e, step)) return e;
        }

        if (!allowAmbiguousFallback) {
            return null;
        }

        // Tier 3: unambiguous fallback — only if exactly one candidate exists for this
        // browser+scenario combination (nothing else this failure could be correlated with).
        List<HealingLogEntry> sameScenario = new ArrayList<>();
        for (HealingLogEntry e : entries) {
            if (sameOrBlank(e.browser, step.browser) && sameOrBlank(e.scenario, step.scenario)) {
                sameScenario.add(e);
            }
        }
        if (sameScenario.size() == 1) {
            return sameScenario.get(0);
        }

        return null;
    }

    /**
     * True if the healing entry's element name plausibly relates to the failed step — i.e. the
     * element name (or a significant word from it) appears as a whole word in the step name.
     * Used to avoid cross-attributing an unrelated failure/healing pair within the same scenario.
     * <p>
     * Deliberately does NOT check step.errorMessage — Selenium/JVM stack traces are full of
     * generic class/method names (e.g. "ErrorCodec" contains "code" as a raw substring) that
     * produce false-positive correlations. The Gherkin step text is a much more reliable signal.
     */
    private boolean elementRelates(HealingLogEntry e, FailedStep step) {
        if (e.element == null || e.element.isBlank()) return false;
        if (step.stepName == null || step.stepName.isBlank()) return false;
        String elementLower = e.element.toLowerCase();
        String stepNameLower = step.stepName.toLowerCase();

        if (stepNameLower.contains(elementLower)) return true;

        // Fall back to matching on significant individual words (length > 4) from the element
        // name, using word-boundary regex so "code" doesn't match inside unrelated words.
        for (String word : elementLower.split("\\s+")) {
            if (word.length() > 4
                    && java.util.regex.Pattern.compile("\\b" + java.util.regex.Pattern.quote(word) + "\\b")
                            .matcher(stepNameLower).find()) {
                return true;
            }
        }
        return false;
    }

    private boolean sameOrBlank(String a, String b) {
        if (a == null || a.isEmpty() || b == null || b.isEmpty()) return true; // don't over-filter legacy/missing fields
        return a.equalsIgnoreCase(b);
    }

    private boolean withinWindow(String isoOrLegacyTimestamp, String scenarioStartIso) {
        if (isoOrLegacyTimestamp == null || scenarioStartIso == null) return false;
        try {
            Instant a = parseFlexible(isoOrLegacyTimestamp);
            Instant b = parseFlexible(scenarioStartIso);
            if (a == null || b == null) return false;
            return Math.abs(ChronoUnit.SECONDS.between(a, b)) <= LEGACY_MATCH_WINDOW_SECONDS;
        } catch (Exception e) {
            return false;
        }
    }

    private Instant parseFlexible(String s) {
        try { return Instant.parse(s); } catch (Exception ignored) {}
        try {
            return java.time.LocalDateTime.parse(s, java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                    .atZone(java.time.ZoneId.systemDefault()).toInstant();
        } catch (Exception ignored) {}
        return null;
    }

    private List<String> resolveBrowsers() {
        String csv = properties.readProperty("Failure_Analysis_Browsers");
        if (csv == null || csv.isBlank() || "Key not found".equals(csv)) {
            return Collections.singletonList("chrome");
        }
        List<String> list = new ArrayList<>();
        for (String s : csv.split(",")) {
            String b = s.trim().toLowerCase();
            if (!b.isEmpty()) list.add(b);
        }
        return list;
    }

    private List<FailedStep> loadCucumberFailures() {
        List<FailedStep> failedSteps = new ArrayList<>();
        for (String browser : resolveBrowsers()) {
            Path jsonPath = Paths.get("target/cucumber-reports/web-" + browser + ".json");
            if (!Files.exists(jsonPath)) {
                log.warn("[FailureAnalyzer] Cucumber JSON not found for browser '{}': {} — skipping.", browser, jsonPath);
                continue;
            }
            failedSteps.addAll(parseCucumberJson(jsonPath, browser));
        }
        return failedSteps;
    }

    private List<FailedStep> loadPlaywrightFailures() {
        String override = System.getProperty("playwright.report");
        Path jsonPath = Paths.get(override == null || override.isBlank()
                ? PlaywrightResultParser.DEFAULT_REPORT : override);
        if (!Files.exists(jsonPath)) {
            log.warn("[FailureAnalyzer] Playwright JSON report not found: {} — only healing logs will be analysed.", jsonPath);
            return new ArrayList<>();
        }
        return PlaywrightResultParser.parse(jsonPath);
    }

    private List<FailedStep> parseCucumberJson(Path jsonPath, String browser) {
        List<FailedStep> results = new ArrayList<>();
        try {
            String content = new String(Files.readAllBytes(jsonPath), StandardCharsets.UTF_8);
            JSONArray features = new JSONArray(content);
            for (int fi = 0; fi < features.length(); fi++) {
                JSONObject feature = features.getJSONObject(fi);
                String featureName = feature.optString("name", "UnknownFeature");
                JSONArray elements = feature.optJSONArray("elements");
                if (elements == null) continue;
                for (int ei = 0; ei < elements.length(); ei++) {
                    JSONObject element = elements.getJSONObject(ei);
                    if (!"scenario".equals(element.optString("type"))) continue; // skip backgrounds
                    String scenarioName = element.optString("name", "UnknownScenario");
                    String startTs = element.optString("start_timestamp", null);
                    JSONArray steps = element.optJSONArray("steps");
                    if (steps == null) continue;
                    for (int si = 0; si < steps.length(); si++) {
                        JSONObject step = steps.getJSONObject(si);
                        JSONObject resultObj = step.optJSONObject("result");
                        if (resultObj == null) continue;
                        String status = resultObj.optString("status", "unknown");
                        if (!("failed".equals(status) || "undefined".equals(status) || "ambiguous".equals(status))) {
                            continue;
                        }
                        FailedStep fs = new FailedStep();
                        fs.browser = browser;
                        fs.feature = featureName;
                        fs.scenario = scenarioName;
                        fs.stepName = step.optString("name", "");
                        fs.status = status;
                        fs.errorMessage = resultObj.optString("error_message", "");
                        fs.startTimestamp = startTs;
                        results.add(fs);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[FailureAnalyzer] Failed to parse {}: {}", jsonPath, e.getMessage());
        }
        return results;
    }

    /** Reads a JSON-lines file (one JSON object per line) into a list of HealingLogEntry. */
    private List<HealingLogEntry> loadHealingEntries(String path, boolean isFailedHeal) {
        List<HealingLogEntry> entries = new ArrayList<>();
        Path p = Paths.get(path);
        if (!Files.exists(p)) return entries;
        try {
            List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
            for (String line : lines) {
                if (line == null || line.isBlank()) continue;
                try {
                    JSONObject o = new JSONObject(line);
                    entries.add(HealingLogEntry.fromJson(o, isFailedHeal));
                } catch (Exception parseEx) {
                    log.debug("Skipping malformed healing-log line: {}", line);
                }
            }
        } catch (Exception e) {
            log.warn("[FailureAnalyzer] Failed to read {}: {}", path, e.getMessage());
        }
        return entries;
    }

    /** Local mirror of HealingLogger's reason constants to avoid a hard runtime dependency cycle. */
    static class HealingLoggerReasons {
        static final String PAGE_MISMATCH = "PAGE_MISMATCH";
    }
}




