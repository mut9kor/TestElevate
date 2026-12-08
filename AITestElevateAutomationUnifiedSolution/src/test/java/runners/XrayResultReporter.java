package runners;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.APIHelper.RestAPIHelper;
import com.bosch.automation.reporting.ExtentReportManager;
import com.bosch.automation.testbase.*;
import com.bosch.automation.testdataproperties.PropertyNames;
import com.bosch.automation.utilities.ApplicationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testng.ISuite;
import org.testng.ISuiteListener;
import stepdefinitions.Hooks;

import java.io.File;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;

/**
 * TestNG suite listener that posts Xray test statuses and uploads the HTML report
 * to Jira after all tests complete.
 *
 * Flow:
 *   onStart  → reset static state
 *   onFinish → for each browser: post statuses to Xray, upload report, log summary
 */
public class XrayResultReporter implements ISuiteListener {

    private static final Logger log = LoggerFactory.getLogger(XrayResultReporter.class);
    private static final ApplicationProperties properties = new ApplicationProperties();
    private static final PropertyNames propertyNames = new PropertyNames();

    @Override
    public void onStart(ISuite suite) {
        // Generate unique runId for this test suite execution
        String runId = UUID.randomUUID().toString();
        ScenarioContext.setRunId(runId);
        log.info("[Xray] Suite started — runId: {}", runId);

        // Persist the runId to a marker file so that FailureAnalysisRunner (a SEPARATE JVM process
        // invoked later via `mvn exec:java@failure-analysis`) can reliably identify "this run"
        // without needing to guess from log-file timestamps — which is unreliable because a run
        // that doesn't re-trigger a previously-healed locator won't touch/refresh that entry at
        // all, letting a stale prior-run entry wrongly look like "the latest" by max-timestamp.
        try {
            java.nio.file.Path marker = java.nio.file.Paths.get("Reports/current-run-id.txt");
            java.nio.file.Files.createDirectories(marker.getParent());
            java.nio.file.Files.write(marker, runId.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (Exception e) {
            log.warn("[Xray] Failed to write current-run-id.txt marker: {}", e.getMessage());
        }

        Hooks.resetStaticState();
        TestStatusCollector.SharedTestStatusCollector.INSTANCE.getTestStatuses().clear();
        TestStatusCollector.SharedTestStatusCollector.INSTANCE.getAllBrowserStatuses().clear();
    }

    @Override
    public void onFinish(ISuite suite) {
        // Failure Analysis / Review Dashboard — only runs automatically when
        // Failure_Analysis_Trigger=auto in test.properties; otherwise use the manual Maven goal.
        try {
            com.bosch.automation.selfhealing.analysis.FailureAnalysisRunner.runIfAutoTriggered();
        } catch (Exception e) {
            log.warn("[FailureAnalysis] Auto-trigger failed: {}", e.getMessage());
        }

        if (!"true".equals(properties.readProperty(propertyNames.Execute_Xray_Tests))) {
            log.info("[Xray] Execute_Xray_Tests=false — skipping.");
            return;
        }

        Map<String, String> executionKeys = Hooks.getXrayExecutionKeys();
        if (executionKeys.isEmpty()) {
            log.warn("[Xray] No execution keys found.");
            return;
        }

        Map<String, Map<String, String>> allBrowserStatuses =
                TestStatusCollector.SharedTestStatusCollector.INSTANCE.getAllBrowserStatuses();
        String reportPath = System.getProperty("user.dir") + "\\Reports";

        for (Map.Entry<String, String> entry : executionKeys.entrySet()) {
            String browser           = entry.getKey();
            String executionKey      = entry.getValue();
            String browserCapitalized = capitalize(browser);

            Map<String, String> testStatuses = allBrowserStatuses.getOrDefault(browser, Map.of());
            if (testStatuses.isEmpty()) {
                log.warn("[Xray] [{}] No test statuses — skipping.", browserCapitalized);
                continue;
            }

            processBrowser(browserCapitalized, executionKey, testStatuses, reportPath);
        }
    }

    // ---- per-browser processing ----

    private void processBrowser(String browserCapitalized, String executionKey,
                                 Map<String, String> testStatuses, String reportPath) {
        // Create suite-level logger node in the browser's HTML report
        ExtentTest suiteLogger = ExtentReportManager.createSuiteLogger(browserCapitalized, executionKey);
        String xrayError = null;

        try {
            log.info("[Xray] [{}] Key={} | {} results to post", browserCapitalized, executionKey, testStatuses.size());
            logToSuite(suiteLogger, "Posting " + testStatuses.size() + " results to: " + executionKey);
            testStatuses.forEach((k, v) -> {
                log.info("[Xray]   {} → {}", k, v);
                logToSuite(suiteLogger, "  " + k + " -> " + v);
            });

            // Post statuses to Xray
            RestAPIHelper api = new RestAPIHelper(suiteLogger);
            new XrayIntegration(api).updateTestExecutionStatus(executionKey, testStatuses);
            log.info("[Xray] [{}] Statuses posted.", browserCapitalized);

            // Upload HTML report to Jira
            File report = findLatestReport(reportPath, browserCapitalized);
            if (report != null) {
                new UploadExcelReportToJira(api).uploadReportFileToJira(executionKey, report);
                log.info("[Xray] [{}] Report '{}' uploaded.", browserCapitalized, report.getName());
            } else {
                log.warn("[Xray] [{}] No report file found to upload.", browserCapitalized);
            }

            // Mark suite logger pass/fail based on individual test results
            boolean hasFailures = testStatuses.containsValue("FAILED");
            if (suiteLogger != null) {
                if (hasFailures) {
                    long failCount = testStatuses.values().stream().filter("FAILED"::equals).count();
                    suiteLogger.fail(failCount + " test(s) FAILED out of " + testStatuses.size()
                            + " for " + browserCapitalized);
                } else {
                    suiteLogger.pass("All " + testStatuses.size() + " test(s) PASSED for " + browserCapitalized);
                }
            }

        } catch (Throwable e) {
            xrayError = e.getMessage();
            log.error("[Xray] [{}] Failed: {}", browserCapitalized, e.getMessage(), e);
            logToSuite(suiteLogger, "ERROR: " + e.getMessage());
            if (suiteLogger != null) suiteLogger.fail("Xray execution failed: " + e.getMessage());
        } finally {
            logSummaryToReport(browserCapitalized, executionKey, testStatuses, xrayError);
        }
    }

    // ---- helpers ----

    /** Logs to the ExtentTest node only when non-null — avoids repetitive null checks. */
    private static void logToSuite(ExtentTest logger, String message) {
        if (logger != null) logger.info(message);
    }

    private File findLatestReport(String reportPath, String browserCapitalized) {
        File folder = new File(reportPath);
        String prefix = "Web Automation - " + browserCapitalized;
        File[] files = folder.listFiles((d, n) -> n.startsWith(prefix) && n.endsWith(".html"));
        if (files == null || files.length == 0) return null;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        return files[0];
    }

    private void logSummaryToReport(String browserCapitalized, String executionKey,
                                     Map<String, String> testStatuses, String errorMessage) {
        try {
            long passed = testStatuses.values().stream().filter("PASSED"::equals).count();
            long failed = testStatuses.values().stream().filter("FAILED"::equals).count();
            String executionUrl = properties.readProperty("Jira_Url") + "/browse/" + executionKey;

            StringBuilder sb = new StringBuilder();
            if (errorMessage != null) {
                sb.append("<span style='color:red;font-weight:bold;'>❌ Xray Execution FAILED</span><br>")
                  .append("<b>Error:</b> ").append(errorMessage).append("<br><br>");
            } else {
                sb.append("<span style='color:green;font-weight:bold;'>✅ Xray Execution PASSED</span><br>");
            }
            sb.append("<b>Browser:</b> ").append(browserCapitalized).append("<br>")
              .append("<b>Execution Key:</b> <a href='").append(executionUrl).append("'>")
              .append(executionKey).append("</a><br>")
              .append("<b>Total:</b> ").append(testStatuses.size())
              .append(" | <b>Passed:</b> ").append(passed)
              .append(" | <b>Failed:</b> ").append(failed).append("<br>")
              .append("<b>Details:</b><br>");
            testStatuses.forEach((k, v) ->
                    sb.append("&nbsp;&nbsp;").append("PASSED".equals(v) ? "✅" : "❌")
                      .append(" ").append(k).append(" → ").append(v).append("<br>"));

            Hooks.flushXraySummaryToReport(sb.toString(), browserCapitalized);
            log.info("[Xray] [{}] Summary logged — Pass:{} Fail:{}", browserCapitalized, passed, failed);
        } catch (Exception e) {
            log.warn("[Xray] Could not log summary to report: {}", e.getMessage());
        }
    }

    private static String capitalize(String s) {
        return (s == null || s.isEmpty()) ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
