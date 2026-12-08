# Plan: Convert TDD TestNG to Hybrid BDD (Cucumber + TestNG) Framework — v2

> **Status: IMPLEMENTED** — All core files created. Compilation succeeds for main sources and new BDD test sources. Legacy test source compilation errors are pre-existing (dependency resolution issues with Azure DevOps feed placeholder URLs).

Migrate to Cucumber BDD with TestNG runner. **No PicoContainer needed** — retain the existing custom `ThreadLocal` pattern since page objects take raw `(WebDriver, ExtentTest, ITestContext)` in constructors and don't use DI. Feature files are fetched automatically from a Jira/Xray folder via API before test execution. JSON test data is auto-generated per scenario tag.

## Steps

### 1. Update pom.xml dependencies

Add `cucumber-java` (7.x), `cucumber-testng`, `com.aventstack:extentreports-cucumber7-adapter`. Remove `xray-testng-extensions` (tags replace `@XrayTest` annotations). Keep all other deps as-is.

### 2. Create Xray Feature File Importer

Create `src/main/java/com/bosch/automation/utilities/XrayFeatureImporter.java`. This calls the Xray Cloud REST API endpoint (`GET /export/cucumber?keys=<folder-or-test-plan-key>`) to bulk-export all Cucumber feature files from a specified Jira folder/test plan. Uses existing `RestAPIHelper` + `XrayIntegration.authenticate()` for JWT auth. Downloads a ZIP, extracts `.feature` files into `src/test/resources/features/` preserving Jira folder structure (e.g., `features/web/`, `features/api/`, `features/mobile/`). **Triggered automatically** as a Maven `generate-test-resources` phase plugin execution (exec-maven-plugin calling this utility's `main()` method), so every `mvn test` run fetches fresh features. Alternatively callable standalone via `mvn exec:java`.

### 3. Create JSON Test Data Generator

Create `src/main/java/com/bosch/automation/utilities/JsonTestDataGenerator.java`. Scans all `.feature` files under `src/test/resources/features/`, extracts Xray tags (e.g., `@QTM-1033`), and generates `src/main/resources/TestData/{Environment}/testdata.json` with structure: `{ "QTM-1033": { "field1": "", "field2": "" }, ... }`. Skips IDs that already exist in the JSON (preserves user-filled data). Also create `JsonTestDataReader.java` replacing `TestDataReader` — reads JSON by test case ID, returns `Map<String, String>`. Run alongside the feature importer in the same Maven phase.

### 4. Create thread-safe ScenarioContext class

Create `src/main/java/com/bosch/automation/testbase/ScenarioContext.java`. This is a plain class (no PicoContainer) using the **same `ThreadLocal` pattern** as current `BaseClass` — holds `ThreadLocal<WebDriver>`, `ThreadLocal<ExtentTest>`, `ThreadLocal<Map<String,String>>` testData, `ThreadLocal<Scenario>` (Cucumber scenario for context). Step definitions instantiate page objects the same way as today: `new SignInPage(context.getDriver(), context.getLogger(), context.getTestContext())`. No constructor injection, no DI container.

### 5. Create Cucumber Hooks

Create `src/test/java/stepdefinitions/Hooks.java`.

- `@Before`: Extract Xray tag from scenario tags → load JSON test data via `JsonTestDataReader` → init driver (browser from runner parameter or tag) → create ExtentReport test node → store all in `ScenarioContext` ThreadLocals.
- `@After`: Capture result/screenshot → collect pass/fail status per Xray key into `TestStatusCollector` → quit driver → flush report.
- `@AfterAll` (or TestNG `@AfterSuite` in runner): Post collected statuses to Xray via `XrayIntegration.updateTestExecutionStatus()` and upload report via `UploadExcelReportToJira`.

### 6. Create Runner classes and update suite XMLs

- `src/test/java/runners/WebChromeRunner.java` — extends `AbstractTestNGCucumberTests`, `@CucumberOptions(features="src/test/resources/features/web", glue="stepdefinitions", tags="...")`, override `scenarios()` with `@DataProvider(parallel=true)`. Set browser param via `@Parameters("browser")` from testng.xml.
- Similarly `WebEdgeRunner.java`, `APIRunner.java`, `MobileRunner.java`.
- Update `WebSuite.xml` to reference runner classes: `<test name="Web Automation Chrome"><parameter name="browser" value="chrome"/><classes><class name="runners.WebChromeRunner"/></classes></test>`. Keep `parallel="tests"`.
- Step definition classes under `src/test/java/stepdefinitions/web/`, `stepdefinitions/api/` — each gets `ScenarioContext` via static ThreadLocal access and delegates to existing page objects unchanged.

## Further Considerations

1. **Xray folder key vs. Test Plan key for export?** The importer needs either a Jira folder key or a Test Plan key to know which tests to export — recommend configuring this in `test.properties` (e.g., `Xray_Export_Keys=QTM-PLAN-123` or comma-separated folder IDs).
2. **`ITestContext` in page object constructors** — Cucumber doesn't provide TestNG's `ITestContext` natively. The `ScenarioContext` can hold a lightweight wrapper or the actual `ITestContext` obtained from the runner's `@BeforeSuite`; alternatively, if page objects only use `ITestContext` for `getAttribute`/`setAttribute`, replace with a simple `Map<String, Object>` context bag.
3. **Scenario-level vs. feature-level parallelism** — With `@DataProvider(parallel=true)` on the runner + `parallel="tests"` in XML, scenarios within a `<test>` run in parallel threads, and separate `<test>` blocks (Chrome vs Edge) also run in parallel — same behavior as current framework.

