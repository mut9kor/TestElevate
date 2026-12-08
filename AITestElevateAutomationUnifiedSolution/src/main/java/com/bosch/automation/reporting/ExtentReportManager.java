package com.bosch.automation.reporting;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.reporter.ExtentSparkReporter;
import com.bosch.automation.utilities.ApplicationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Manages ExtentReports instances — one per logical report group (e.g. "Web Automation - Chrome").
 * Thread-safe: report creation is synchronised; the backing map is a synchronizedMap.
 */
public class ExtentReportManager {

    private static final Logger log = LoggerFactory.getLogger(ExtentReportManager.class);
    private static final ApplicationProperties properties = new ApplicationProperties();

    /** report-group-name → ExtentReports instance */
    private static final Map<String, ExtentReports> reportMap =
            Collections.synchronizedMap(new HashMap<>());

    private ExtentReportManager() {}

    // ---- Lifecycle ----

    /** Call from XrayResultReporter.onStart before each fresh suite run. */
    public static void reset() {
        reportMap.clear();
    }

    // ---- Report creation ----

    /** Returns the existing report for {@code groupName}, creating a new HTML file if needed. */
    public static synchronized ExtentReports getOrCreate(String groupName) {
        return reportMap.computeIfAbsent(groupName, name -> {
            String reportName = buildReportName(name);
            ExtentSparkReporter spark = new ExtentSparkReporter(
                    properties.readProperty("Html_Report_Path") + "/" + reportName);
            spark.config().setReportName(reportName);
            ExtentReports report = new ExtentReports();
            report.attachReporter(spark);
            log.info("[Report] Created '{}' for group '{}'", reportName, name);
            return report;
        });
    }

    // ---- Suite-level logger ----

    /**
     * Creates a "Setup" test node in the report matching {@code browserCapitalized}.
     * Returns {@code null} if no report exists for that browser yet.
     */
    public static ExtentTest createSuiteLogger(String browserCapitalized, String executionKey) {
        ExtentReports report = findByBrowser(browserCapitalized);
        if (report == null) {
            log.warn("[Report] No report found for browser '{}'", browserCapitalized);
            return null;
        }
        ExtentTest node = report.createTest("Test Execution Details Xray - " + browserCapitalized)
                .assignCategory("Setup");
        node.info("Execution Key: " + executionKey);
        return node;
    }

    // ---- Summary flushing ----

    /**
     * Appends an Xray summary block to reports whose name contains {@code browserFilter}.
     * Pass {@code null} to flush to all reports.
     */
    public static void flushSummary(String summaryHtml, String browserFilter) {
        boolean isFailed = summaryHtml.contains("Xray Execution FAILED");
        reportMap.forEach((name, report) -> {
            if (browserFilter != null && !name.toLowerCase().contains(browserFilter.toLowerCase())) {
                return;
            }
            try {
                ExtentTest node = report.createTest("Xray Execution Summary").assignCategory("Xray");
                if (isFailed) node.fail(summaryHtml);
                else          node.pass(summaryHtml);
                report.flush();
                log.info("[Report] Xray summary flushed to '{}'", name);
            } catch (Exception e) {
                log.warn("[Report] Could not flush summary to '{}': {}", name, e.getMessage());
            }
        });
    }

    /** Full map exposed so XrayResultReporter can do browser-keyed lookups if needed. */
    public static Map<String, ExtentReports> getReportMap() {
        return reportMap;
    }

    // ---- Helpers ----

    private static ExtentReports findByBrowser(String browserCapitalized) {
        for (Map.Entry<String, ExtentReports> entry : reportMap.entrySet()) {
            if (entry.getKey().contains(browserCapitalized)) return entry.getValue();
        }
        return null;
    }

    private static String buildReportName(String groupName) {
        if ("Yes".equalsIgnoreCase(properties.readProperty("Report_Path_Append_Date"))) {
            return groupName + " FinalReport" +
                    new SimpleDateFormat("dd_MM_yyyy_HH_mm_ss").format(new Date()) + ".html";
        }
        return groupName + "FinalReport.html";
    }
}

