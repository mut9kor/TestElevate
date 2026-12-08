package com.bosch.automation.selfhealing.analysis;

import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Maps a Playwright JSON report (reporter "json", default Reports/playwright-results.json) onto
 * the same {@link FailedStep} model produced from Cucumber JSON, so {@link FailureAnalyzer}
 * can apply the identical categorisation (HEALED_TRANSIENT / PAGE_MISMATCH / HEALING_FAILED /
 * UNHANDLED_FAILURE) without any Playwright-specific logic.
 * <p>
 * Mapping:
 * <ul>
 *   <li>feature   = spec file (matches HealingLogger.ts "feature" = titlePath[0])</li>
 *   <li>scenario  = test title (matches HealingLogger.ts "scenario" = info.title)</li>
 *   <li>stepName  = last "&lt;Action&gt; failed: &lt;element&gt;" line printed by DriverActions.ts,
 *                   else the failing page-object method from the stack, else the test title</li>
 *   <li>browser   = project name normalised to the Selenium names (chromium -&gt; chrome ...)</li>
 * </ul>
 * Only tests whose final outcome is "unexpected" are reported; the last attempt is used.
 */
public final class PlaywrightResultParser {

    private static final Logger log = LoggerFactory.getLogger(PlaywrightResultParser.class);

    public static final String DEFAULT_REPORT = "Reports/playwright-results.json";

    private static final Pattern ANSI = Pattern.compile("\\u001B\\[[;\\d]*[A-Za-z]");
    private static final Pattern FAILED_ACTION = Pattern.compile("^\\s*(.+?) failed: (.+?)\\s*$", Pattern.MULTILINE);
    private static final Pattern PAGE_METHOD = Pattern.compile("at \\w+Page\\.(\\w+) \\(");

    private PlaywrightResultParser() {
    }

    public static List<FailedStep> parse(Path jsonPath) {
        List<FailedStep> results = new ArrayList<>();
        try {
            String content = new String(Files.readAllBytes(jsonPath), StandardCharsets.UTF_8);
            JSONObject root = new JSONObject(content);
            JSONArray suites = root.optJSONArray("suites");
            if (suites != null) {
                for (int i = 0; i < suites.length(); i++) {
                    JSONObject suite = suites.getJSONObject(i);
                    walk(suite, suite.optString("file", suite.optString("title", "UnknownSpec")), results);
                }
            }
        } catch (Exception e) {
            log.warn("[PlaywrightResultParser] Failed to parse {}: {}", jsonPath, e.getMessage());
        }
        log.info("[PlaywrightResultParser] {} failed Playwright test(s) read from {}", results.size(), jsonPath);
        return results;
    }

    private static void walk(JSONObject suite, String specFile, List<FailedStep> out) {
        JSONArray specs = suite.optJSONArray("specs");
        if (specs != null) {
            for (int i = 0; i < specs.length(); i++) {
                JSONObject spec = specs.getJSONObject(i);
                JSONArray tests = spec.optJSONArray("tests");
                if (tests == null) continue;
                for (int t = 0; t < tests.length(); t++) {
                    FailedStep fs = toFailedStep(spec, tests.getJSONObject(t), specFile);
                    if (fs != null) out.add(fs);
                }
            }
        }
        JSONArray children = suite.optJSONArray("suites");
        if (children != null) {
            for (int i = 0; i < children.length(); i++) {
                JSONObject child = children.getJSONObject(i);
                walk(child, child.optString("file", specFile), out);
            }
        }
    }

    private static FailedStep toFailedStep(JSONObject spec, JSONObject test, String specFile) {
        if (!"unexpected".equals(test.optString("status"))) return null;
        JSONArray attempts = test.optJSONArray("results");
        JSONObject last = attempts == null || attempts.length() == 0 ? new JSONObject()
                : attempts.getJSONObject(attempts.length() - 1);

        String error = errorText(last);
        String stdout = stdoutText(last);

        FailedStep fs = new FailedStep();
        fs.browser = normaliseBrowser(test.optString("projectName", test.optString("projectId", "")));
        fs.feature = specFile;
        fs.scenario = spec.optString("title", "UnknownTest");
        fs.stepName = stepName(stdout, error, fs.scenario);
        fs.status = "failed";
        fs.errorMessage = error;
        fs.startTimestamp = last.optString("startTime", null);
        return fs;
    }

    private static String errorText(JSONObject attempt) {
        StringBuilder sb = new StringBuilder();
        JSONObject error = attempt.optJSONObject("error");
        if (error != null) {
            sb.append(error.optString("stack", error.optString("message", "")));
        } else {
            JSONArray errors = attempt.optJSONArray("errors");
            if (errors != null) {
                for (int i = 0; i < errors.length(); i++) {
                    JSONObject e = errors.optJSONObject(i);
                    if (e == null) continue;
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(e.optString("stack", e.optString("message", "")));
                }
            }
        }
        return ANSI.matcher(sb.toString()).replaceAll("");
    }

    private static String stdoutText(JSONObject attempt) {
        StringBuilder sb = new StringBuilder();
        JSONArray stdout = attempt.optJSONArray("stdout");
        if (stdout == null) return "";
        for (int i = 0; i < stdout.length(); i++) {
            JSONObject chunk = stdout.optJSONObject(i);
            if (chunk != null) sb.append(chunk.optString("text", "")).append('\n');
        }
        return ANSI.matcher(sb.toString()).replaceAll("");
    }

    private static String stepName(String stdout, String error, String fallback) {
        String lastAction = null;
        Matcher m = FAILED_ACTION.matcher(stdout + "\n" + error);
        while (m.find()) lastAction = m.group(1).trim() + " " + m.group(2).trim();
        if (lastAction != null) return lastAction;

        Matcher pm = PAGE_METHOD.matcher(error);
        if (pm.find()) return pm.group(1);

        return fallback;
    }

    /** Keep in sync with DriverActions.ts browserName(). */
    static String normaliseBrowser(String project) {
        String p = project == null ? "" : project.trim().toLowerCase();
        if (p.contains("edge")) return "edge";
        if (p.contains("chrom")) return "chrome";
        if (p.contains("firefox")) return "firefox";
        if (p.contains("webkit") || p.contains("safari")) return "safari";
        return p.isEmpty() ? "chrome" : p;
    }
}


