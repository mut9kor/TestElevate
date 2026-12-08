package com.bosch.automation.testbase;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.APIHelper.RestAPIHelper;
import com.bosch.automation.testdataproperties.PropertyNames;
import com.bosch.automation.utilities.ApplicationProperties;
import org.openqa.selenium.WebDriver;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Thread-safe scenario context for Cucumber BDD.
 * Uses ThreadLocal to hold per-scenario state — same pattern as the original BaseClass.
 * Step definitions access this via static methods; no DI container needed.
 */
public class ScenarioContext {

    // ThreadLocal holders — one value per parallel thread/scenario
    private static final ThreadLocal<WebDriver> driver = new ThreadLocal<>();
    private static final ThreadLocal<ExtentTest> logger = new ThreadLocal<>();
    private static final ThreadLocal<ExtentReports> extentReport = new ThreadLocal<>();
    private static final ThreadLocal<Map<String, String>> testData = new ThreadLocal<>();
    private static final ThreadLocal<DriverActions> driverActions = new ThreadLocal<>();
    private static final ThreadLocal<RestAPIHelper> restAPIHelper = new ThreadLocal<>();
    private static final ThreadLocal<String> currentXrayId = new ThreadLocal<>();
    private static final ThreadLocal<String> currentBrowser = new ThreadLocal<>();
   // private static final ThreadLocal<String> runId = new ThreadLocal<>();
   private static volatile String runId;
    private static final ThreadLocal<String> currentScenarioName = new ThreadLocal<>();
    private static final ThreadLocal<String> currentFeatureName = new ThreadLocal<>();
    private static final ThreadLocal<String> lastScreenshotPath = new ThreadLocal<>();
    private static final ThreadLocal<TestStatusCollector> testStatusCollector = ThreadLocal.withInitial(TestStatusCollector::new);
    private static final ThreadLocal<XrayIntegration> xrayIntegration = new ThreadLocal<>();
    private static final ThreadLocal<UploadExcelReportToJira> uploadReporter = new ThreadLocal<>();
    private static final ThreadLocal<String> testExecutionKey = new ThreadLocal<>();
    private static final ThreadLocal<Map<String, Object>> contextAttributes = ThreadLocal.withInitial(HashMap::new);
    private static final ThreadLocal<String> lastVerifiedPageUrl = new ThreadLocal<>();
    /** Ordered list of page paths the scenario has successfully interacted with (de-duplicated consecutively). */
    private static final ThreadLocal<List<String>> pageHistory = ThreadLocal.withInitial(ArrayList::new);
    /** Set when the browser is deliberately sent backwards; cleared on the next successful interaction. */
    private static final ThreadLocal<Boolean> backNavigationPending = ThreadLocal.withInitial(() -> false);
    // Shared across threads (read-only after init)
    private static final ApplicationProperties properties = new ApplicationProperties();
    private static final PropertyNames propertyNames = new PropertyNames();

    // --- Driver ---
    public static void setDriver(WebDriver d) { driver.set(d); }
    public static WebDriver getDriver() { return driver.get(); }

    // --- ExtentTest logger ---
    public static void setLogger(ExtentTest l) { logger.set(l); }
    public static ExtentTest getLogger() { return logger.get(); }

    // --- ExtentReports ---
    public static void setExtentReport(ExtentReports r) { extentReport.set(r); }
    public static ExtentReports getExtentReport() { return extentReport.get(); }

    // --- Last Verified Page URL (for page-mismatch detection during self-healing) ---
    public static void setLastVerifiedPageUrl(String url) { lastVerifiedPageUrl.set(url); }
    public static String getLastVerifiedPageUrl() { return lastVerifiedPageUrl.get(); }

    /**
     * Records that the scenario successfully interacted with (or verified) the given page,
     * and makes it the baseline for page-mismatch detection.
     *
     * <p>This is the missing half of the page-mismatch feature: without it
     * {@link #getLastVerifiedPageUrl()} always returned {@code null}, the guard in
     * {@code DriverActions} could never fire, and a manual back-button was reported as
     * "Healing Failed" instead of "Page Mismatch".</p>
     */
    public static void recordPageVisit(String url) {
        if (url == null || url.isBlank()) return;

        String path = pagePathOf(url);
        List<String> history = pageHistory.get();
        if (history.isEmpty() || !history.get(history.size() - 1).equals(path)) {
            history.add(path);
        }
        lastVerifiedPageUrl.set(url);
        backNavigationPending.set(false); // we are working successfully on this page again
    }

    /**
     * Flags that the browser was sent backwards (e.g. {@code DriverActions.navigateBack()}).
     * The next element failure is then reported as a page mismatch rather than a healing failure,
     * without having to infer it from history.
     */
    public static void markBackNavigation() { backNavigationPending.set(true); }

    public static boolean isBackNavigationPending() { return Boolean.TRUE.equals(backNavigationPending.get()); }

    /** Page paths this scenario has already worked on, oldest first. */
    public static List<String> getPageHistory() {
        return new ArrayList<>(pageHistory.get());
    }

    /**
     * True when {@code actualUrl} is a page the scenario already left behind — i.e. the browser
     * moved <b>backwards</b> (manual back-button / unexpected return) relative to
     * {@code expectedUrl}.
     *
     * <p>Only backwards moves are reported as page mismatches. A move to a brand-new, never
     * visited page is normal forward navigation and must still go through self-healing,
     * otherwise genuinely broken locators on the next page would be mis-reported.</p>
     */
    public static boolean isBackNavigation(String expectedUrl, String actualUrl) {
        if (expectedUrl == null || actualUrl == null) return false;

        String expectedPath = pagePathOf(expectedUrl);
        String actualPath = pagePathOf(actualUrl);
        if (expectedPath.equals(actualPath)) return false;

        List<String> history = pageHistory.get();
        int expectedIndex = history.lastIndexOf(expectedPath);
        int actualIndex = history.lastIndexOf(actualPath);

        // The current page was visited before the page we were last working on → we went back.
        return actualIndex >= 0 && (expectedIndex < 0 || actualIndex < expectedIndex);
    }

    /** Normalises a URL to its path so query strings/fragments don't look like different pages. */
    public static String pagePathOf(String url) {
        if (url == null) return "";
        try {
            String path = java.net.URI.create(url).getPath();
            return path == null ? url : path;
        } catch (Exception e) {
            return url;
        }
    }

    // --- Test Data ---
    public static void setTestData(Map<String, String> data) { testData.set(data); }
    public static Map<String, String> getTestData() { return testData.get(); }

    // --- DriverActions ---
    public static void setDriverActions(DriverActions da) { driverActions.set(da); }
    public static DriverActions getDriverActions() { return driverActions.get(); }



    // --- Current Xray ID ---
    public static void setCurrentXrayId(String id) { currentXrayId.set(id); }
    public static String getCurrentXrayId() { return currentXrayId.get(); }

    // --- Browser ---
    public static void setCurrentBrowser(String browser) { currentBrowser.set(browser); }
    public static String getCurrentBrowser() { return currentBrowser.get(); }

    // --- Run ID (unique identifier per test suite execution) ---
    public static void setRunId(String id) { runId=id; }
    public static String getRunId() { return runId; }

    // --- Current Scenario/Feature Names (for self-healing correlation) ---
    public static void setCurrentScenarioName(String name) { currentScenarioName.set(name); }
    public static String getCurrentScenarioName() { return currentScenarioName.get(); }

    public static void setCurrentFeatureName(String name) { currentFeatureName.set(name); }
    public static String getCurrentFeatureName() { return currentFeatureName.get(); }

    // --- Last Screenshot Path (for self-healing evidence) ---
    public static void setLastScreenshotPath(String path) { lastScreenshotPath.set(path); }
    public static String getLastScreenshotPath() { return lastScreenshotPath.get(); }

    // --- TestStatusCollector ---
    public static TestStatusCollector getTestStatusCollector() { return testStatusCollector.get(); }

    // --- XrayIntegration ---
    public static void setXrayIntegration(XrayIntegration x) { xrayIntegration.set(x); }
    public static XrayIntegration getXrayIntegration() { return xrayIntegration.get(); }

    // --- UploadReporter ---
    public static void setUploadReporter(UploadExcelReportToJira u) { uploadReporter.set(u); }
    public static UploadExcelReportToJira getUploadReporter() { return uploadReporter.get(); }

    // --- Test Execution Key ---
    public static void setTestExecutionKey(String key) { testExecutionKey.set(key); }
    public static String getTestExecutionKey() { return testExecutionKey.get(); }

    // --- Context Attributes (replaces ITestContext.setAttribute/getAttribute) ---
    public static void setAttribute(String key, Object value) { contextAttributes.get().put(key, value); }
    public static Object getAttribute(String key) { return contextAttributes.get().get(key); }

    // --- Shared read-only ---
    public static ApplicationProperties getProperties() { return properties; }
    public static PropertyNames getPropertyNames() { return propertyNames; }

    /**
     * Clean up all ThreadLocals for the current thread to prevent memory leaks.
     */
    public static void cleanup() {
        driver.remove();
        logger.remove();
        extentReport.remove();
        testData.remove();
        driverActions.remove();
        restAPIHelper.remove();
        currentXrayId.remove();
        currentBrowser.remove();

        currentScenarioName.remove();
        currentFeatureName.remove();
        lastScreenshotPath.remove();
        testStatusCollector.remove();
        xrayIntegration.remove();
        uploadReporter.remove();
        testExecutionKey.remove();
        contextAttributes.remove();
        lastVerifiedPageUrl.remove();
        pageHistory.remove();
        backNavigationPending.remove();
    }
}

