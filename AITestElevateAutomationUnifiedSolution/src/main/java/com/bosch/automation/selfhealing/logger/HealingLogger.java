package com.bosch.automation.selfhealing.logger;

import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.bosch.automation.testbase.ScenarioContext;
import org.openqa.selenium.By;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Logs self-healing events to:
 * 1. ExtentReport (as WARNING — yellow highlight)
 * 2. JSON file (healing-log.json) for tracking which locators need manual fixing
 * 3. SLF4J console
 */
public class HealingLogger {

    private static final Logger log = LoggerFactory.getLogger(HealingLogger.class);
    private static final String HEALING_LOG_FILE = "Reports/healing-log.json";
    private static int healingCount = 0;
    private static final String HEALING_FAILED_LOG_FILE = "Reports/healing-failed-log.json";
    /**
     * Logs a successful healing event.
     */
    public static void logHealing(ExtentTest logger, By failedLocator, By healedLocator,
                                   String elementName, String pageUrl) {
        healingCount++;
        String timestamp = java.time.Instant.now().toString();

        // 1. Log to ExtentReport as WARNING (yellow)
        if (logger != null) {
            String html = String.format(
                    "<span style='color:#FF8C00;font-weight:bold;'>⚡ SELF-HEALED</span><br/>" +
                    "<b>Element:</b> %s<br/>" +
                    "<b>Failed:</b> <code>%s</code><br/>" +
                    "<b>Healed:</b> <code>%s</code><br/>" +
                    "<b>Page:</b> %s",
                    elementName, failedLocator.toString(), healedLocator.toString(), pageUrl
            );
            logger.log(Status.WARNING, html);
        }

        // 2. Log to console
        log.warn("⚡ SELF-HEALED [{}]: {} → {}", elementName, failedLocator, healedLocator);

        // 3. Append to JSON log file with full context
        appendToJsonLog(HEALING_LOG_FILE, timestamp, elementName, failedLocator.toString(),
                healedLocator.toString(), pageUrl, "LOCATOR_NOT_FOUND");
    }

//    /**
//     * Logs a failed healing attempt.
//     */
//    public static void logHealingFailed(ExtentTest logger, By failedLocator, String elementName) {
//        if (logger != null) {
//            String html = String.format(
//                    "<span style='color:#DC143C;'>❌ SELF-HEALING FAILED</span><br/>" +
//                    "<b>Element:</b> %s<br/>" +
//                    "<b>Locator:</b> <code>%s</code>",
//                    elementName, failedLocator.toString()
//            );
//            logger.log(Status.INFO, html);
//        }
//        log.warn("❌ Self-healing failed for: {} [{}]", elementName, failedLocator);
//    }
    /**
     * Logs a page-mismatch: the browser navigated to an unexpected page (e.g. manual back-button,
     * unexpected redirect) since the last verified page, so the element genuinely doesn't exist
     * here — this is a navigation bug, NOT a broken locator, and should not be conflated with
     * NO_FALLBACK_FOUND locator-healing failures.
     */
    public static void logPageMismatch(ExtentTest logger, By failedLocator, String elementName,
                                       String expectedPage, String actualPage) {
        String timestamp = java.time.Instant.now().toString();

        if (logger != null) {
            String html = String.format(
                    "<span style='color:#FFA500;'>⚠ PAGE MISMATCH DETECTED</span><br/>" +
                            "<b>Element:</b> %s<br/>" +
                            "<b>Expected Page:</b> %s<br/>" +
                            "<b>Actual Page:</b> %s<br/>" +
                            "<b>Locator:</b> <code>%s</code>",
                    elementName, expectedPage, actualPage, failedLocator.toString()
            );
            logger.log(Status.WARNING, html);
        }
        log.warn("⚠ PAGE MISMATCH for [{}]: expected page context lost — was on '{}', now on '{}'",
                elementName, expectedPage, actualPage);

        appendToJsonLog(HEALING_FAILED_LOG_FILE, timestamp, elementName, failedLocator.toString(),
                "", actualPage, "PAGE_MISMATCH");
    }

public static void logHealingFailed(ExtentTest logger, By failedLocator, String elementName) {
    String timestamp = java.time.Instant.now().toString();

    if (logger != null) {
        String html = String.format(
                "<span style='color:#DC143C;'>❌ SELF-HEALING FAILED</span><br/>" +
                        "<b>Element:</b> %s<br/>" +
                        "<b>Locator:</b> <code>%s</code>",
                elementName, failedLocator.toString()
        );
        logger.log(Status.INFO, html);
    }
    log.warn("❌ Self-healing failed for: {} [{}]", elementName, failedLocator);

    // Persist to healing-failed-log.json so FailureAnalyzer can correlate/classify it as
    // HEALING_FAILED — this was previously missing entirely, so no failed-heal attempt was
    // ever recorded, and this section of the dashboard was permanently empty.
    appendToJsonLog(HEALING_FAILED_LOG_FILE, timestamp, elementName, failedLocator.toString(),
            "", "", "NO_FALLBACK_FOUND");
}


    /**
     * Returns the total number of healings in this session.
     */
    public static int getHealingCount() {
        return healingCount;
    }

    /**
     * Resets the healing counter (call at suite start).
     */
    public static void reset() {
        healingCount = 0;
    }

    private static void appendToJsonLog(String logFile, String timestamp, String elementName,
                                        String failed, String healed, String pageUrl, String healingReason) {
    try {
        Path logPath = Paths.get(logFile);
        Files.createDirectories(logPath.getParent());

        String runId = ScenarioContext.getRunId();
        String browser = ScenarioContext.getCurrentBrowser();
        String scenario = ScenarioContext.getCurrentScenarioName();
        String feature = ScenarioContext.getCurrentFeatureName();
        String screenshot = ScenarioContext.getLastScreenshotPath();

        StringBuilder entry = new StringBuilder("{");
        entry.append("\"runId\":\"").append(escapeJson(runId)).append("\",");
        entry.append("\"browser\":\"").append(escapeJson(browser)).append("\",");
        entry.append("\"scenario\":\"").append(escapeJson(scenario)).append("\",");
        entry.append("\"feature\":\"").append(escapeJson(feature)).append("\",");
        entry.append("\"timestamp\":\"").append(escapeJson(timestamp)).append("\",");
        entry.append("\"element\":\"").append(escapeJson(elementName)).append("\",");
        entry.append("\"failed\":\"").append(escapeJson(failed)).append("\",");
        entry.append("\"healed\":\"").append(escapeJson(healed)).append("\",");
        entry.append("\"page\":\"").append(escapeJson(pageUrl)).append("\",");
        entry.append("\"healingReason\":\"").append(escapeJson(healingReason)).append("\",");
        entry.append("\"screenshot\":\"").append(escapeJson(screenshot)).append("\"");
        entry.append("}");

        // De-duplicate: key = element + failed + page. If an existing line matches,
        // drop it and write the fresh entry in its place instead of appending a duplicate.
        String keyElement = escapeJson(elementName);
        String keyFailed = escapeJson(failed);
        String keyPage = escapeJson(pageUrl);

        List<String> keptLines = new ArrayList<>();
        if (Files.exists(logPath)) {
            for (String line : Files.readAllLines(logPath)) {
                if (line.isBlank()) continue;
                if (isSameKey(line, keyElement, keyFailed, keyPage)) {
                    continue; // drop stale entry for this element+failed+page
                }
                keptLines.add(line);
            }
        }
        keptLines.add(entry.toString());

        Files.write(logPath,
                (String.join("\n", keptLines) + "\n").getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);

    } catch (Exception e) {
        log.debug("Failed to write healing log: {}", e.getMessage());
    }
}

    /** True if the given raw JSON-line's element/failed/page fields match the given (already-escaped) key parts. */
    private static boolean isSameKey(String line, String keyElement, String keyFailed, String keyPage) {
        String el = extractField(line, "element");
        String fl = extractField(line, "failed");
        String pg = extractField(line, "page");
        return keyElement.equals(el) && keyFailed.equals(fl) && keyPage.equals(pg);
    }

    /** Extracts the raw (still-escaped) string value of "key":"..." from a single JSON-line entry. */
    private static String extractField(String line, String key) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("\"" + key + "\":\"((?:[^\"\\\\]|\\\\.)*)\"")
                .matcher(line);
        return m.find() ? m.group(1) : "";
    }
    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}

