package stepdefinitions;

import com.aventstack.extentreports.ExtentReports;
import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.MediaEntityBuilder;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.markuputils.ExtentColor;
import com.aventstack.extentreports.markuputils.MarkupHelper;
import com.bosch.automation.APIHelper.RestAPIHelper;
import com.bosch.automation.reporting.ExtentReportManager;
import com.bosch.automation.testbase.*;
import com.bosch.automation.testdataproperties.PropertyNames;
import com.bosch.automation.utilities.ApplicationProperties;
import com.bosch.automation.utilities.JsonTestDataReader;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import org.apache.commons.io.FileUtils;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cucumber lifecycle hooks for Web automation scenarios.
 * <p>
 * Driver creation is delegated to {@link WebDriverFactory}.
 * Report management is delegated to {@link ExtentReportManager}.
 */
public class Hooks {

    private static final Logger log = LoggerFactory.getLogger(Hooks.class);

    private static final ApplicationProperties properties = new ApplicationProperties();
    private static final PropertyNames propertyNames = new PropertyNames();
    private static final JsonTestDataReader jsonReader = new JsonTestDataReader();

    // Per-browser Xray execution keys created once per suite (e.g. "chrome" → "QTM-8856")
    private static final Map<String, String> xrayExecutionKeys = new ConcurrentHashMap<>();
    // Tracks browsers where Xray setup already failed — prevents retry on every scenario
    private static final Set<String> xraySetupFailed = ConcurrentHashMap.newKeySet();

    // =========================================================================
    // Public API — called by XrayResultReporter
    // =========================================================================

    public static void resetStaticState() {
        xrayExecutionKeys.clear();
        xraySetupFailed.clear();
        ExtentReportManager.reset();
    }

    public static Map<String, String> getXrayExecutionKeys() {
        return xrayExecutionKeys;
    }

    public static ExtentTest createSuiteLogger(String browserCapitalized, String executionKey) {
        return ExtentReportManager.createSuiteLogger(browserCapitalized, executionKey);
    }

    public static void flushXraySummaryToReport(String summaryHtml, String browserFilter) {
        ExtentReportManager.flushSummary(summaryHtml, browserFilter);
    }

    // =========================================================================
    // @Before — scenario setup
    // =========================================================================

    @Before(order = 0)
    public void setUp(Scenario scenario) {

        // 1. Resolve identifiers
        String xrayId  = extractXrayId(scenario);
        String browser = extractBrowser(scenario);
        ScenarioContext.setCurrentXrayId(xrayId);
        ScenarioContext.setCurrentBrowser(browser);
        ScenarioContext.setCurrentScenarioName(scenario.getName());
        ScenarioContext.setCurrentFeatureName(extractFeatureName(scenario));

        // 2. Load test data from JSON
        Map<String, String> testData = loadTestData(xrayId, scenario);
        ScenarioContext.setTestData(testData);

        // 3. Initialise ExtentReport and create a test node
        String reportGroup = determineReportGroup(browser);
        ExtentReports report = ExtentReportManager.getOrCreate(reportGroup);
        ScenarioContext.setExtentReport(report);

        String testName = (xrayId != null ? xrayId + " " : "") + scenario.getName();
        ExtentTest logger = report.createTest(testName)
                .assignAuthor(properties.readProperty("Author"))
                .assignCategory("Web Tests")
                .assignDevice("Web Automation");
        ScenarioContext.setLogger(logger);
        logger.info("Scenario started: " + scenario.getName());
        if (xrayId != null) logger.info("Xray Test ID: " + xrayId);
        if (testData.containsKey("_testDataError"))
            logger.warning("⚠️ Test data not found for " + xrayId + ": " + testData.get("_testDataError"));

        // 4. Create Xray execution per browser (once per suite)
        if (isXrayEnabled()) {
            createXrayExecutionIfAbsent(browser, logger);
        }

        // 5. Launch browser and navigate
        boolean isHeadless = "true".equals(properties.readProperty(propertyNames.IsHeadless));
        WebDriver driver = WebDriverFactory.create(browser, isHeadless);
        if (!isHeadless) driver.manage().window().maximize();
        ScenarioContext.setDriver(driver);
        ScenarioContext.setDriverActions(new DriverActions(driver, logger));
        navigateToAppUrl(testData);
        logger.info("Browser launched: " + ((RemoteWebDriver) driver).getCapabilities().getBrowserName());
    }

    // =========================================================================
    // @After — scenario teardown
    // =========================================================================

    @After(order = 0)
    public void tearDown(Scenario scenario) {
        ExtentTest logger = ScenarioContext.getLogger();
        String xrayId     = ScenarioContext.getCurrentXrayId();
        String browser    = ScenarioContext.getCurrentBrowser();

        try {
            // 1. Log pass/fail
            if (scenario.isFailed()) {
                logger.log(Status.FAIL, MarkupHelper.createLabel("Test case FAILED", ExtentColor.RED));
                captureAndAttachScreenshot(scenario, logger);
            } else {
                logger.log(Status.PASS, MarkupHelper.createLabel(scenario.getName() + " PASSED", ExtentColor.GREEN));
            }

            // 2. Collect Xray status
            if (isXrayEnabled() && xrayId != null) {
                String status = scenario.isFailed() ? "FAILED" : "PASSED";
                for (String tag : scenario.getSourceTagNames()) {
                    if (tag.matches("@QTM-\\d+")) {
                        String key = tag.substring(1);
                        ScenarioContext.getTestStatusCollector().addTestStatus(key, status, browser);
                        log.info("Xray status — {} = {} ({})", key, status, browser);
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error in @After hook", e);
        } finally {
            // 3. Quit driver
            WebDriver driver = ScenarioContext.getDriver();
            if (driver != null) {
                // Drop the MCP server attached to this browser over CDP (no-op if none was started)
                try { com.bosch.automation.selfhealing.mcp.McpRepairAgent.stopFor(driver); }
                catch (Exception e) { log.debug("MCP stop skipped: {}", e.getMessage()); }
                try { driver.quit(); } catch (Exception e) { log.warn("Driver quit failed", e); }
            }
            // 4. Flush report
            ExtentReports report = ScenarioContext.getExtentReport();
            if (report != null) report.flush();
            // 5. Free ThreadLocals
            ScenarioContext.cleanup();
        }
    }

    // =========================================================================
    // Private helpers
    // =========================================================================

    private boolean isXrayEnabled() {
        return "true".equals(properties.readProperty(propertyNames.Execute_Xray_Tests));
    }

    private String extractXrayId(Scenario scenario) {
        return scenario.getSourceTagNames().stream()
                .filter(t -> t.matches("@QTM-\\d+"))
                .map(t -> t.substring(1))
                .findFirst().orElse(null);
    }

    private String extractBrowser(Scenario scenario) {
        for (String tag : scenario.getSourceTagNames()) {
            switch (tag.toLowerCase()) {
                case "@chrome":  return "chrome";
                case "@edge":    return "edge";
                case "@safari":  return "safari";
            }
        }
        String runnerBrowser = runners.RunnerContext.BROWSER.get();
        return (runnerBrowser != null && !runnerBrowser.isEmpty())
                ? runnerBrowser
                : properties.readProperty("Browser");
    }

    private String extractFeatureName(Scenario scenario) {
        // Extract feature name from scenario URI (e.g., "file:///path/to/Feature.feature" -> "Feature")
        String uri = scenario.getUri().toString();
        int lastSlash = uri.lastIndexOf('/');
        int lastDot = uri.lastIndexOf('.');
        if (lastSlash >= 0 && lastDot > lastSlash) {
            return uri.substring(lastSlash + 1, lastDot);
        }
        return "UnknownFeature";
    }

    private String determineReportGroup(String browser) {
        String base = "Web Automation";
        if (browser != null && !browser.isEmpty()) {
            return base + " - " + Character.toUpperCase(browser.charAt(0)) + browser.substring(1);
        }
        return base;
    }

    private Map<String, String> loadTestData(String xrayId, Scenario scenario) {
        if (xrayId == null) {
            log.warn("No Xray ID for scenario: {}", scenario.getName());
            return new HashMap<>();
        }
        String env = System.getProperty("Environment") != null
                ? System.getProperty("Environment") : properties.readProperty("Environment");
        String jsonPath = (env.equalsIgnoreCase("QA")
                ? "src/main/resources/TestData/TestEnvironment/"
                : "src/main/resources/TestData/PreProdEnvironment/") + "testdata.json";
        try {
            Map<String, String> data = jsonReader.getTestData(xrayId, jsonPath);
            log.info("Test data loaded for {} ({})", scenario.getName(), xrayId);
            return data;
        } catch (Exception e) {
            log.warn("Test data not found for {}: {}", xrayId, e.getMessage());
            Map<String, String> fallback = new HashMap<>();
            fallback.put("TC_ID", xrayId);
            fallback.put("_testDataError", e.getMessage());
            return fallback;
        }
    }

    private void navigateToAppUrl(Map<String, String> testData) {
        String env = System.getProperty("Environment") != null
                ? System.getProperty("Environment") : properties.readProperty("Environment");
        boolean isQA = env.equalsIgnoreCase("QA");
        String url = "Admin".equals(testData.getOrDefault("WebApp", ""))
                ? properties.readProperty(isQA ? propertyNames.webUrlAdminPortalTest : propertyNames.webUrlAdminPortalPreProd)
                : properties.readProperty(isQA ? propertyNames.webUrlGoUITest        : propertyNames.webUrlGoUIPreProd);
        ScenarioContext.getDriver().get(url);
        ScenarioContext.getLogger().info("Navigated to: " + url);
    }

    private void createXrayExecutionIfAbsent(String browser, ExtentTest logger) {
        String key = browser != null ? browser.toLowerCase() : "default";

        if (xrayExecutionKeys.containsKey(key)) {
            ScenarioContext.setTestExecutionKey(xrayExecutionKeys.get(key));
            return;
        }
        if (xraySetupFailed.contains(key)) {
            return;
        }

        synchronized (Hooks.class) {
            if (xrayExecutionKeys.containsKey(key)) {
                ScenarioContext.setTestExecutionKey(xrayExecutionKeys.get(key));
                return;
            }
            if (xraySetupFailed.contains(key)) {
                return;
            }
            try {
                RestAPIHelper api = new RestAPIHelper(logger);
                UploadExcelReportToJira uploader = new UploadExcelReportToJira(api);
                String appName = properties.readProperty(propertyNames.Execute_Xray_Tests_ForAPP);
                String label = appName + " - " + Character.toUpperCase(key.charAt(0)) + key.substring(1);
                String execKey = uploader.createTestExecutionIssue(label);

                xrayExecutionKeys.put(key, execKey);
                ScenarioContext.setTestExecutionKey(execKey);
                ScenarioContext.setAttribute("ExecutionKey", execKey);
                logger.info("Jira Test Execution Key created for " + key + ": " + execKey);
            } catch (Throwable e) {
                xraySetupFailed.add(key);
                log.error("Xray execution setup failed for {}: {}", key, e.getMessage());
                logXraySetupFailure(key, e.getMessage());
            }
        }
    }

    private void logXraySetupFailure(String browserKey, String errorMessage) {
        String browserCapitalized = Character.toUpperCase(browserKey.charAt(0)) + browserKey.substring(1);
        ExtentReports report = ScenarioContext.getExtentReport();
        if (report != null) {
            ExtentTest xrayNode = report.createTest("Test Execution Details Xray - " + browserCapitalized)
                    .assignCategory("Setup");
            xrayNode.fail("Xray execution setup failed: " + errorMessage);
            report.flush();
        }
    }

    private void captureAndAttachScreenshot(Scenario scenario, ExtentTest logger) {
        try {
            String dateStr  = new SimpleDateFormat("dd_MM_yyyy_HH_mm_ss").format(new Date());
            String fileName = scenario.getName().replaceAll("[^a-zA-Z0-9]", "_") + "_" + dateStr + ".png";
            String reportDir = properties.readProperty("Html_Report_Path");
            File src = ((TakesScreenshot) ScenarioContext.getDriver()).getScreenshotAs(OutputType.FILE);
            FileUtils.copyFile(src, new File(reportDir + "/" + fileName));
            
            // Store screenshot path for self-healing correlation
            ScenarioContext.setLastScreenshotPath(reportDir + "/" + fileName);
            
            logger.fail("Failed Screenshot",
                    MediaEntityBuilder.createScreenCaptureFromPath("./" + fileName).build());
        } catch (Exception e) {
            log.warn("Screenshot capture failed: {}", e.getMessage());
        }
    }
}
