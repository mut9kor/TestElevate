package com.bosch.automation.utilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Orchestrates the Excel -> Playwright automation workflow.
 *
 * INPUT:
 *   src/main/resources/TestCasesPlaywright/TestCases.xlsx
 *
 * CONFIGURATION:
 *   Playwright_Output_Dir=src/test/playwright
 *   Imported_Excel_FileName=BoschOnlineShop
 *   Environment=QA
 *
 * OUTPUT:
 *
 *   QA:
 *   src/main/resources/TestDataPlaywright/TestEnvironment/testdata.json
 *
 *   PreProd:
 *   src/main/resources/TestDataPlaywright/PreProdEnvironment/testdata.json
 *
 *   src/test/playwright/pages/BoschOnlineShopPage.ts
 *   src/test/playwright/tests/BoschOnlineShop.spec.ts
 *   src/test/playwright/generation-metadata/BoschOnlineShopPage.json
 *
 * TEST DATA RULE:
 *
 *   Excel headers are converted to camelCase JSON keys:
 *
 *   | Post Code | Title | First Name |
 *   | 500008    | Mr    | Test       |
 *
 *   becomes:
 *
 *   {
 *     "TC_0001": {
 *       "postCode": "500008",
 *       "title": "Mr",
 *       "firstName": "Test"
 *     }
 *   }
 *
 * STEP VALUE RULE:
 *
 *   &lt;First Name&gt;
 *       -> const firstName = TestData.get('TC_0001', 'firstName');
 *
 *   Mr
 *       -> 'Mr'   (literal, inlined)
 *
 * METHOD NAMING RULE:
 *
 *   Method names describe the expected behaviour of the step so the
 *   implementation can be auto generated later:
 *
 *   click "Accept all"                 -> clickAcceptAll()
 *   enters text in "Post Code"         -> enterPostCode(value)
 *   selects dropdown "Title"           -> selectTitle(value)
 *   searches "washing machine"         -> searchForProduct(value)
 *   adds to cart "washing machine"     -> addProductToCart(value)
 *   is able to see "Home Appliances"   -> verifyHomeAppliancesPageIsDisplayed()
 *
 * IMPORTANT:
 *   Locators are generated as best-effort placeholders and are refined
 *   later by the MD/MCP workflow using generation-metadata.json.
 */
public class PullTestCasesEnglishPlaywrightWorkflowOrchestrator {

    private static final Logger log =
            LoggerFactory.getLogger(
                    PullTestCasesEnglishPlaywrightWorkflowOrchestrator.class);

    /*
     * Excel location is intentionally fixed.
     */
    private static final String EXCEL =
            "src/main/resources/TestCasesPlaywright/TestCases.xlsx";

    /*
     * Default output directory.
     */
    private static final String DEFAULT_OUTPUT_DIR =
            "src/test/playwright";

    /*
     * Default imported file name.
     */
    private static final String DEFAULT_FILE_NAME =
            "BoschOnlineShop";

    /*
     * Test data root. Folder names must match TestData.ts.
     */
    private static final String TEST_DATA_ROOT =
            "src/main/resources/TestDataPlaywright";

    public static void main(String[] args) {

        try {

            PullTestCasesEnglishPlaywrightWorkflowOrchestrator orchestrator =
                    new PullTestCasesEnglishPlaywrightWorkflowOrchestrator();

            orchestrator.execute();

        } catch (Exception e) {

            log.error(
                    "❌ Playwright workflow failed",
                    e);

            System.err.println(
                    "\n❌ Playwright workflow failed: "
                            + e.getMessage());

            System.exit(1);
        }
    }

    /**
     * Executes the complete static workflow.
     */
    public void execute() throws Exception {

        long startTime =
                System.currentTimeMillis();

        log.info(
                "============================================================");

        log.info(
                "        PLAYWRIGHT EXCEL WORKFLOW - STARTING");

        log.info(
                "============================================================");

        /*
         * ---------------------------------------------------------
         * Configuration
         * ---------------------------------------------------------
         */

        ApplicationProperties properties =
                new ApplicationProperties();

        String environment =
                getProperty(
                        properties,
                        "Environment",
                        "QA");

        String outputDir =
                getProperty(
                        properties,
                        "Playwright_Output_Dir",
                        DEFAULT_OUTPUT_DIR);

        String importedFileName =
                getProperty(
                        properties,
                        "Imported_Excel_FileName",
                        DEFAULT_FILE_NAME);

        /*
         * Application under test. Mirrors playwright.config.ts baseURL
         * and is handed to the MCP locator workflow.
         */
        String baseUrl =
                getProperty(
                        properties,
                        environment.equalsIgnoreCase("QA")
                                ? "webUrlTest"
                                : "webUrlPreProd",
                        "https://www.bosch-home.in/");

        log.info(
                "Environment           : {}",
                environment);

        log.info(
                "Playwright output dir : {}",
                outputDir);

        log.info(
                "Imported file name    : {}",
                importedFileName);

        log.info(
                "Excel                 : {}",
                EXCEL);

        /*
         * ---------------------------------------------------------
         * Validate Excel
         * ---------------------------------------------------------
         */

        Path excelPath =
                Paths.get(EXCEL);

        if (!Files.exists(excelPath)) {

            throw new IOException(
                    "Excel file not found: "
                            + excelPath.toAbsolutePath());
        }

        /*
         * ---------------------------------------------------------
         * STEP 1 - Read Excel
         * ---------------------------------------------------------
         */

        log.info("");

        log.info(
                "------------------------------------------------------------");

        log.info(
                "STEP 1/5: Reading Excel test cases");

        log.info(
                "------------------------------------------------------------");

        ExcelPlaywrightTestReader reader =
                new ExcelPlaywrightTestReader();

        List<?> testCases =
                reader.read();

        if (testCases == null
                || testCases.isEmpty()) {

            throw new IllegalStateException(
                    "No Playwright test cases found in: "
                            + EXCEL);
        }

        log.info(
                "✅ {} test case(s) read from Excel",
                testCases.size());

        /*
         * ---------------------------------------------------------
         * STEP 2 - Plan Page Object methods
         *
         * The plan is shared by the Page Object, the spec and the
         * metadata file so all three always stay in sync.
         * ---------------------------------------------------------
         */

        log.info("");

        log.info(
                "------------------------------------------------------------");

        log.info(
                "STEP 2/5: Planning Page Object methods");

        log.info(
                "------------------------------------------------------------");

        Map<String, MethodDefinition> methodPlan =
                planMethods(testCases);

        log.info(
                "✅ {} unique method(s) planned",
                methodPlan.size());

        /*
         * ---------------------------------------------------------
         * STEP 3 - Generate Test Data JSON
         * ---------------------------------------------------------
         */

        log.info("");

        log.info(
                "------------------------------------------------------------");

        log.info(
                "STEP 3/5: Generating Playwright testdata.json");

        log.info(
                "------------------------------------------------------------");

        String testDataPath =
                generateTestData(
                        environment,
                        testCases);

        log.info(
                "✅ Test data generated: {}",
                testDataPath);

        /*
         * ---------------------------------------------------------
         * STEP 4 - Generate Page Object
         * ---------------------------------------------------------
         */

        log.info("");

        log.info(
                "------------------------------------------------------------");

        log.info(
                "STEP 4/5: Generating Playwright Page Object");

        log.info(
                "------------------------------------------------------------");

        Path pagePath =
                generatePageObject(
                        outputDir,
                        importedFileName,
                        methodPlan);

        log.info(
                "✅ Page Object generated: {}",
                pagePath);

        /*
         * ---------------------------------------------------------
         * STEP 5 - Generate Test + metadata
         * ---------------------------------------------------------
         */

        log.info("");

        log.info(
                "------------------------------------------------------------");

        log.info(
                "STEP 5/5: Generating Playwright Test");

        log.info(
                "------------------------------------------------------------");

        Path testPath =
                generateTestFile(
                        outputDir,
                        importedFileName,
                        testCases,
                        methodPlan);

        log.info(
                "✅ Playwright test generated: {}",
                testPath);

        Path metadataPath =
                generateMetadata(
                        outputDir,
                        importedFileName,
                        baseUrl,
                        methodPlan);

        log.info(
                "✅ Generation metadata: {}",
                metadataPath);

        /*
         * ---------------------------------------------------------
         * COMPLETE
         * ---------------------------------------------------------
         */

        long duration =
                (System.currentTimeMillis()
                        - startTime) / 1000;

        log.info("");

        log.info(
                "============================================================");

        log.info(
                "        ✅ PLAYWRIGHT WORKFLOW COMPLETED");

        log.info(
                "============================================================");

        log.info(
                "⏱ Total time: {} seconds",
                duration);

        log.info("");

        log.info(
                "Generated files:");

        log.info(
                "------------------------------------------------------------");

        log.info(
                "Test Data : {}",
                testDataPath);

        log.info(
                "Page      : {}",
                pagePath);

        log.info(
                "Test      : {}",
                testPath);

        log.info(
                "Metadata  : {}",
                metadataPath);

        log.info(
                "------------------------------------------------------------");

        System.out.println(
                "\n✅ Playwright workflow completed successfully.");
    }

    /**
     * Reads a property.
     *
     * System property takes precedence over test.properties.
     */
    private String getProperty(
            ApplicationProperties properties,
            String key,
            String defaultValue) {

        String systemValue =
                System.getProperty(key);

        if (systemValue != null
                && !systemValue.trim().isEmpty()) {

            return systemValue.trim();
        }

        String propertyValue =
                properties.readProperty(key);

        if (propertyValue != null
                && !propertyValue.trim().isEmpty()) {

            return propertyValue.trim();
        }

        return defaultValue;
    }

    /*
     * ================================================================
     * TEST DATA
     * ================================================================
     */

    /**
     * Generates environment-specific testdata.json.
     *
     * QA:
     *   TestDataPlaywright/TestEnvironment/testdata.json
     *
     * PreProd:
     *   TestDataPlaywright/PreProdEnvironment/testdata.json
     */
    private String generateTestData(
            String environment,
            List<?> testCases)
            throws IOException {

        String testDataDir =
                environment.equalsIgnoreCase("QA")
                        ? TEST_DATA_ROOT + "/TestEnvironment/"
                        : TEST_DATA_ROOT + "/PreProdEnvironment/";

        Files.createDirectories(
                Paths.get(testDataDir));

        String jsonFilePath =
                testDataDir + "testdata.json";

        Files.writeString(
                Paths.get(jsonFilePath),
                buildTestDataJson(testCases),
                StandardCharsets.UTF_8);

        return jsonFilePath;
    }

    /**
     * Builds the testdata.json content using camelCase keys.
     *
     * {
     *   "TC_0001": {
     *      "postCode": "500008",
     *      "title": "Mr",
     *      "firstName": "Test"
     *   }
     * }
     */
    private String buildTestDataJson(
            List<?> testCases) {

        StringBuilder json =
                new StringBuilder();

        json.append("{\n");

        for (int i = 0;
             i < testCases.size();
             i++) {

            PlaywrightTestModel model =
                    asModel(
                            testCases.get(i));

            json.append("  \"")
                    .append(
                            escapeJson(
                                    model.getTestCaseId()))
                    .append("\": {\n");

            Map<String, String> data =
                    model.getTestData();

            if (data == null) {

                data =
                        new LinkedHashMap<>();
            }

            /*
             * Excel header -> camelCase JSON key.
             */
            Map<String, String> normalized =
                    new LinkedHashMap<>();

            for (Map.Entry<String, String> entry
                    : data.entrySet()) {

                normalized.put(
                        toVariableName(
                                entry.getKey()),
                        entry.getValue());
            }

            int fieldIndex = 0;

            for (Map.Entry<String, String> entry
                    : normalized.entrySet()) {

                json.append("    \"")
                        .append(
                                escapeJson(
                                        entry.getKey()))
                        .append("\": \"")
                        .append(
                                escapeJson(
                                        entry.getValue()))
                        .append("\"");

                if (fieldIndex
                        < normalized.size() - 1) {

                    json.append(",");
                }

                json.append("\n");

                fieldIndex++;
            }

            json.append("  }");

            if (i < testCases.size() - 1) {

                json.append(",");
            }

            json.append("\n");
        }

        json.append("}\n");

        return json.toString();
    }

    /*
     * ================================================================
     * METHOD PLANNING
     * ================================================================
     */

    /**
     * Builds the unique list of Page Object methods.
     *
     * Steps that describe the same behaviour (same action on the same
     * element) are mapped to one single method.
     */
    private Map<String, MethodDefinition> planMethods(
            List<?> testCases) {

        Map<String, MethodDefinition> plan =
                new LinkedHashMap<>();

        Set<String> usedMethodNames =
                new LinkedHashSet<>();

        Set<String> usedLocatorNames =
                new LinkedHashSet<>();

        for (Object object : testCases) {

            PlaywrightTestModel model =
                    asModel(object);

            for (PlaywrightStep step
                    : scenarioSteps(model)) {

                register(
                        plan,
                        usedMethodNames,
                        usedLocatorNames,
                        step);
            }
        }

        return plan;
    }

    /**
     * Returns the scenario flow in Excel row order.
     *
     * Each row contributes its ACTUAL steps followed immediately by
     * its EXPECTED steps, so a verification is generated right after
     * the action it belongs to instead of at the end of the test.
     *
     * Falls back to actual + expected for models produced by older
     * readers that did not populate the flow.
     */
    private List<PlaywrightStep> scenarioSteps(
            PlaywrightTestModel model) {

        List<PlaywrightStep> steps =
                model.getSteps();

        if (steps != null
                && !steps.isEmpty()) {

            return steps;
        }

        List<PlaywrightStep> fallback =
                new ArrayList<>();

        if (model.getActualSteps() != null) {

            fallback.addAll(
                    model.getActualSteps());
        }

        if (model.getExpectedSteps() != null) {

            fallback.addAll(
                    model.getExpectedSteps());
        }

        return fallback;
    }

    private void register(
            Map<String, MethodDefinition> plan,
            Set<String> usedMethodNames,
            Set<String> usedLocatorNames,
            PlaywrightStep step) {

        String key =
                stepKey(step);

        if (plan.containsKey(key)) {

            return;
        }

        String methodName =
                unique(
                        createMethodName(step),
                        usedMethodNames);

        String locatorName =
                unique(
                        createLocatorName(step),
                        usedLocatorNames);

        plan.put(
                key,
                new MethodDefinition(
                        methodName,
                        locatorName,
                        elementName(step),
                        step));
    }

    /**
     * Identity of a step.
     *
     * Steps without a field (search / addToCart) are grouped per action
     * so one reusable method serves every product.
     */
    private String stepKey(
            PlaywrightStep step) {

        String action =
                step.getAction() == null
                        ? "perform"
                        : step.getAction().trim().toLowerCase();

        String field =
                step.getField() == null
                        ? ""
                        : step.getField().trim().toLowerCase();

        return action + "::" + field;
    }

    private String unique(
            String candidate,
            Set<String> used) {

        String name =
                candidate;

        int counter = 2;

        while (used.contains(name)) {

            name =
                    candidate + counter;

            counter++;
        }

        used.add(name);

        return name;
    }

    /**
     * Creates behaviour-driven TypeScript method names.
     *
     * click + Accept all                 -> clickAcceptAll()
     * enterText + Post Code              -> enterPostCode(value)
     * selectDropdown + Title             -> selectTitle(value)
     * search (no field)                  -> searchForProduct(value)
     * addToCart (no field)               -> addProductToCart(value)
     * verifyPage + Home Appliances       -> verifyHomeAppliancesPageIsDisplayed()
     */
    private String createMethodName(
            PlaywrightStep step) {

        String field =
                step.getField();

        boolean hasField =
                field != null
                        && !field.trim().isEmpty();

        String pascal =
                hasField
                        ? toPascalCase(field)
                        : "";

        String action =
                step.getAction() == null
                        ? ""
                        : step.getAction().trim();

        switch (action) {

            case "click":

                return hasField
                        ? "click" + pascal
                        : "clickElement";

            case "enterText":

                return hasField
                        ? "enter" + pascal
                        : "enterValue";

            case "selectDropdown":

                return hasField
                        ? "select" + pascal
                        : "selectOption";

            case "search":

                return hasField
                        ? "searchFor" + pascal
                        : "searchForProduct";

            case "addToCart":

                return hasField
                        ? "add" + pascal + "ToCart"
                        : "addProductToCart";

            case "verifyPage":

                return "verify"
                        + stripPageSuffix(pascal)
                        + "PageIsDisplayed";

            case "scrollIntoView":

                return "scrollTo" + pascal;

            default:

                if (action.isEmpty()) {

                    return hasField
                            ? "perform" + pascal
                            : "performStep";
                }

                return toVariableName(action)
                        + (hasField
                        ? pascal
                        : "Element");
        }
    }

    /**
     * Creates the Page Object locator field name.
     *
     * click + Accept all           -> acceptAllButton
     * enterText + Post Code        -> postCodeInput
     * selectDropdown + Title       -> titleDropdown
     * search                       -> searchInput
     * addToCart                    -> addToCartButton
     * verifyPage + Home Appliances -> homeAppliancesPageHeading
     */
    private String createLocatorName(
            PlaywrightStep step) {

        String field =
                step.getField();

        boolean hasField =
                field != null
                        && !field.trim().isEmpty();

        String base =
                hasField
                        ? toVariableName(field)
                        : "";

        String action =
                step.getAction() == null
                        ? ""
                        : step.getAction().trim();

        switch (action) {

            case "click":

                return (hasField
                        ? base
                        : "element")
                        + "Button";

            case "enterText":

                return (hasField
                        ? base
                        : "value")
                        + "Input";

            case "selectDropdown":

                return (hasField
                        ? base
                        : "option")
                        + "Dropdown";

            case "search":

                return (hasField
                        ? base
                        : "search")
                        + "Input";

            case "addToCart":

                return (hasField
                        ? base + "AddToCartButton"
                        : "addToCartButton");

            case "verifyPage":

                return toVariableName(
                        stripPageSuffix(
                                hasField
                                        ? toPascalCase(field)
                                        : "Target"))
                        + "PageHeading";

            case "scrollIntoView":

                return (hasField ? base : "target") + "Locator";

            default:

                return (hasField
                        ? base
                        : "element")
                        + "Locator";
        }
    }

    /**
     * Human readable element name used for logging and self-healing.
     */
    private String elementName(
            PlaywrightStep step) {

        String field =
                step.getField();

        if (field != null
                && !field.trim().isEmpty()) {

            return field.trim();
        }

        String action =
                step.getAction() == null
                        ? ""
                        : step.getAction().trim();

        switch (action) {

            case "search":

                return "Search";

            case "addToCart":

                return "Add to cart";

            default:

                return "Element";
        }
    }

    /*
     * ================================================================
     * PAGE OBJECT
     * ================================================================
     */

    /**
     * Generates:
     *
     * src/test/playwright/pages/BoschOnlineShopPage.ts
     */
    private Path generatePageObject(
            String outputDir,
            String fileName,
            Map<String, MethodDefinition> methodPlan)
            throws IOException {

        Path pagesDir =
                Paths.get(
                        outputDir,
                        "pages");

        Files.createDirectories(
                pagesDir);

        String className =
                sanitizeClassName(fileName)
                        + "Page";

        Path pageFile =
                pagesDir.resolve(
                        className + ".ts");

        StringBuilder ts =
                new StringBuilder();

        ts.append(
                "import { Page } from '@playwright/test';\n");

        ts.append(
                "import { DriverActions } from '../framework/DriverActions';\n");

        ts.append(
                "import { SelectorSpec } from '../framework/selfhealing/SelectorSpec';\n\n");

        ts.append("/**\n");

        ts.append(
                " * Page Object generated from Excel.\n");

        ts.append(" *\n");

        ts.append(
                " * Locators below are best-effort placeholders declared as\n");

        ts.append(
                " * SelectorSpec objects, so DriverActions can self-heal them,\n");

        ts.append(
                " * persist the fix and write it back into this file.\n");

        ts.append(
                " * They are refined later by the Playwright/MCP workflow\n");

        ts.append(
                " * using generation-metadata/<Page>.json.\n");

        ts.append(" */\n");

        ts.append("export class ")
                .append(className)
                .append(" {\n\n");

        ts.append(
                        "    private static readonly PAGE = '")
                .append(className)
                .append("';\n\n");

        ts.append(
                "    private readonly page: Page;\n\n");

        /*
         * Locator declarations.
         */
        for (MethodDefinition method
                : methodPlan.values()) {

            ts.append(
                            "    private readonly ")
                    .append(method.locatorName)
                    .append(": SelectorSpec;\n");
        }

        ts.append("\n");

        /*
         * Constructor with placeholder locators.
         */
        ts.append(
                "    constructor(page: Page) {\n\n");

        ts.append(
                "        this.page = page;\n\n");

        ts.append("        const P = ")
                .append(className)
                .append(".PAGE;\n\n");

        for (MethodDefinition method
                : methodPlan.values()) {

            ts.append(
                            "        // TODO: MCP locator - ")
                    .append(
                            escapeTypeScript(
                                    method.elementName))
                    .append(" (")
                    .append(
                            escapeTypeScript(
                                    method.step.getAction()))
                    .append(")\n");

            ts.append(
                            "        this.")
                    .append(method.locatorName)
                    .append(" =\n            ")
                    .append(
                            defaultLocator(method))
                    .append(";\n\n");
        }

        ts.append("    }\n\n");

        /*
         * Methods.
         */
        for (MethodDefinition method
                : methodPlan.values()) {

            ts.append(
                    generatePageMethod(method));
        }

        ts.append("}\n");

        Files.writeString(
                pageFile,
                ts.toString(),
                StandardCharsets.UTF_8);

        return pageFile;
    }

    /**
     * Best-effort Playwright locator for a step, emitted as a SelectorSpec
     * so DriverActions can heal / persist / auto-fix it.
     */
    private String defaultLocator(
            MethodDefinition method) {

        String name =
                escapeTypeScript(
                        method.elementName);

        String action =
                method.step.getAction() == null
                        ? ""
                        : method.step.getAction().trim();

        String selector;
        boolean pageVerification = false;

        switch (action) {

            case "click":

                selector = "SelectorSpec.role('button', '"
                        + name
                        + "')";
                break;

            case "enterText":
            case "selectDropdown":

                selector = "SelectorSpec.label('"
                        + name
                        + "')";
                break;

            case "search":

                selector = "SelectorSpec.role('searchbox').first()";
                break;

            case "addToCart":

                selector = "SelectorSpec.role('button', 'Add to cart').first()";
                break;

            case "verifyPage":

                selector = "SelectorSpec.role('heading', '"
                        + name
                        + "').first()";
                pageVerification = true;
                break;

            case "scrollIntoView":

                selector = "SelectorSpec.text('"
                        + name
                        + "').first()";
                break;

            default:

                selector = "SelectorSpec.text('"
                        + name
                        + "').first()";
                break;
        }

        return selector
                + ".as(P, '"
                + method.locatorName
                + "', '"
                + name
                + "'"
                + (pageVerification ? ", { pageVerification: true }" : "")
                + ")";
    }

    /**
     * Generates one Page Object method.
     *
     * Verification steps use expect, actions use DriverActions so
     * self-healing stays available.
     */
    private String generatePageMethod(
            MethodDefinition definition) {

        PlaywrightStep step =
                definition.step;

        String action =
                step.getAction() == null
                        ? ""
                        : step.getAction().trim();

        String name =
                escapeTypeScript(
                        definition.elementName);

        StringBuilder ts =
                new StringBuilder();

        ts.append("    /**\n");

        ts.append(
                        "     * ")
                .append(
                        describe(definition))
                .append("\n");

        ts.append("     */\n");

        ts.append(
                        "    async ")
                .append(definition.methodName);

        if (requiresArgument(step)) {

            ts.append("(value: string): Promise<void> {\n\n");

        } else {

            ts.append("(): Promise<void> {\n\n");
        }

        switch (action) {

            case "click":

                ts.append(
                                "        await DriverActions.click(\n")
                        .append("            this.page,\n")
                        .append("            this.")
                        .append(definition.locatorName)
                        .append(",\n            '")
                        .append(name)
                        .append("'\n        );\n");

                break;

            case "enterText":

                ts.append(
                                "        await DriverActions.fill(\n")
                        .append("            this.page,\n")
                        .append("            this.")
                        .append(definition.locatorName)
                        .append(",\n            value,\n            '")
                        .append(name)
                        .append("'\n        );\n");

                break;

            case "selectDropdown":

                ts.append(
                                "        await DriverActions.selectOption(\n")
                        .append("            this.page,\n")
                        .append("            this.")
                        .append(definition.locatorName)
                        .append(",\n            value,\n            '")
                        .append(name)
                        .append("'\n        );\n");

                break;

            case "search":

                ts.append(
                                "        await DriverActions.fill(\n")
                        .append("            this.page,\n")
                        .append("            this.")
                        .append(definition.locatorName)
                        .append(",\n            value,\n            '")
                        .append(name)
                        .append("'\n        );\n\n");

                ts.append(
                                "        await DriverActions.press(\n")
                        .append("            this.page,\n")
                        .append("            this.")
                        .append(definition.locatorName)
                        .append(",\n            'Enter',\n            '")
                        .append(name)
                        .append("'\n        );\n");

                break;

            case "addToCart":

                ts.append(
                                "        await DriverActions.click(\n")
                        .append("            this.page,\n")
                        .append("            this.")
                        .append(definition.locatorName)
                        .append(",\n            value\n        );\n");

                break;

            case "verifyPage":

                /*
                 * Routed through DriverActions so page headings get the same
                 * self-healing + page-mismatch triage as the Selenium stack.
                 */
                ts.append(
                                "        await DriverActions.expectVisible(\n")
                        .append("            this.page,\n")
                        .append("            this.")
                        .append(definition.locatorName)
                        .append(",\n            '")
                        .append(name)
                        .append(" page'\n        );\n");

                break;

            case "scrollIntoView":

                ts.append(
                                "        await DriverActions.scrollIntoView(\n")
                        .append("            this.page,\n")
                        .append("            this.")
                        .append(definition.locatorName)
                        .append(",\n            '")
                        .append(name)
                        .append("'\n        );\n");

                break;

            default:

                ts.append(
                        "        // TODO: Generate implementation using MCP.\n");

                break;
        }

        ts.append("    }\n\n");

        return ts.toString();
    }

    /**
     * Readable documentation for a generated method.
     */
    private String describe(
            MethodDefinition definition) {

        String action =
                definition.step.getAction() == null
                        ? "perform"
                        : definition.step.getAction();

        return escapeTypeScript(
                "Excel step: "
                        + action
                        + " -> "
                        + definition.elementName);
    }

    /*
     * ================================================================
     * SPEC
     * ================================================================
     */

    /**
     * Generates:
     *
     * src/test/playwright/tests/BoschOnlineShop.spec.ts
     *
     * Rules:
     *
     * 1. &lt;Example&gt; values are hoisted into consts backed by TestData.
     * 2. Literal values are inlined.
     * 3. Expected steps are appended as verification calls.
     */
    private Path generateTestFile(
            String outputDir,
            String fileName,
            List<?> testCases,
            Map<String, MethodDefinition> methodPlan)
            throws IOException {

        Path testsDir =
                Paths.get(
                        outputDir,
                        "tests");

        Files.createDirectories(
                testsDir);

        String baseName =
                sanitizeClassName(fileName);

        String className =
                baseName + "Page";

        Path testFile =
                testsDir.resolve(
                        baseName + ".spec.ts");

        StringBuilder ts =
                new StringBuilder();

        ts.append(
                "import { test } from '@playwright/test';\n");

        ts.append("import { ")
                .append(className)
                .append(" } from '../pages/")
                .append(className)
                .append("';\n");

        ts.append(
                "import TestData from '../Config/TestData';\n\n");

        String pageVariable =
                toVariableName(className);

        for (Object object : testCases) {

            PlaywrightTestModel model =
                    asModel(object);

            String testCaseId =
                    model.getTestCaseId();

            ts.append(
                            "test('")
                    .append(
                            escapeTypeScript(
                                    testCaseId
                                            + " - "
                                            + model.getDescription()))
                    .append(
                            "', async ({ page }) => {\n\n");

            ts.append(
                    "    // Base URL comes from test.properties through playwright.config.ts\n");

            ts.append(
                    "    await page.goto('/');\n\n");

            ts.append(
                            "    const ")
                    .append(pageVariable)
                    .append(" = new ")
                    .append(className)
                    .append("(page);\n\n");

            /*
             * -----------------------------------------------------
             * Hoisted test data constants
             * -----------------------------------------------------
             */

            List<PlaywrightStep> steps =
                    scenarioSteps(model);

            Set<String> declared =
                    new LinkedHashSet<>();

            for (PlaywrightStep step : steps) {

                if (!step.isTestDataRef()) {

                    continue;
                }

                String key =
                        toVariableName(
                                step.getValue());

                if (key.isEmpty()
                        || !declared.add(key)) {

                    continue;
                }

                ts.append(
                                "    const ")
                        .append(key)
                        .append(" =\n        TestData.get('")
                        .append(
                                escapeTypeScript(testCaseId))
                        .append("', '")
                        .append(
                                escapeTypeScript(key))
                        .append("');\n");
            }

            if (!declared.isEmpty()) {

                ts.append("\n");
            }

            /*
             * -----------------------------------------------------
             * Steps in Excel row order.
             *
             * A verification is emitted right after the action it
             * belongs to, because verifying only at the end would
             * fail once the flow has moved on to the next page.
             * -----------------------------------------------------
             */

            boolean previousWasVerification = false;

            for (PlaywrightStep step : steps) {

                boolean verification =
                        isVerification(step);

                /*
                 * Keep a blank line around verification blocks so the
                 * generated test stays readable.
                 */
                if (verification != previousWasVerification) {

                    ts.append("\n");
                }

                ts.append(
                        buildCall(
                                pageVariable,
                                methodPlan,
                                step));

                previousWasVerification = verification;
            }

            ts.append("});\n\n");
        }

        Files.writeString(
                testFile,
                ts.toString(),
                StandardCharsets.UTF_8);

        return testFile;
    }

    /**
     * Builds one generated call line.
     */
    private String buildCall(
            String pageVariable,
            Map<String, MethodDefinition> methodPlan,
            PlaywrightStep step) {

        MethodDefinition definition =
                methodPlan.get(
                        stepKey(step));

        if (definition == null) {

            log.warn(
                    "No planned method for step: {}",
                    step);

            return "";
        }

        StringBuilder ts =
                new StringBuilder();

        ts.append(
                        "    await ")
                .append(pageVariable)
                .append(".")
                .append(definition.methodName)
                .append("(");

        if (requiresArgument(step)) {

            ts.append(
                    resolveTestValue(step));
        }

        ts.append(");\n");

        return ts.toString();
    }

    /**
     * Resolves a step value.
     *
     * &lt;First Name&gt; -> firstName   (hoisted TestData const)
     * Mr              -> 'Mr'        (literal)
     */
    private String resolveTestValue(
            PlaywrightStep step) {

        String value =
                step.getValue() == null
                        ? ""
                        : step.getValue().trim();

        if (step.isTestDataRef()) {

            return toVariableName(value);
        }

        return "'"
                + escapeTypeScript(value)
                + "'";
    }

    /*
     * ================================================================
     * METADATA
     * ================================================================
     */

    /**
     * Writes generation-metadata.json so the MCP locator workflow can
     * bind each generated method to its element deterministically.
     *
     * Consumed by tools/resolve-locators.js and tools/inject-locators.js.
     */
    private Path generateMetadata(
            String outputDir,
            String fileName,
            String baseUrl,
            Map<String, MethodDefinition> methodPlan)
            throws IOException {

        Path metadataFile =
                Paths.get(
                        outputDir,
                        "generation-metadata.json");

        String className =
                sanitizeClassName(fileName)
                        + "Page";

        StringBuilder json =
                new StringBuilder();

        json.append("{\n");

        json.append("  \"page\": \"")
                .append(
                        escapeJson(className))
                .append("\",\n");

        json.append("  \"baseUrl\": \"")
                .append(
                        escapeJson(baseUrl))
                .append("\",\n");

        json.append("  \"generatedAt\": \"")
                .append(
                        java.time.OffsetDateTime.now()
                                .toString())
                .append("\",\n");

        json.append("  \"methods\": [\n");

        int index = 0;

        int total =
                methodPlan.size();

        for (MethodDefinition method
                : methodPlan.values()) {

            json.append("    {\n");

            json.append("      \"order\": ")
                    .append(index + 1)
                    .append(",\n");

            json.append("      \"method\": \"")
                    .append(
                            escapeJson(
                                    method.methodName))
                    .append("\",\n");

            json.append("      \"action\": \"")
                    .append(
                            escapeJson(
                                    method.step.getAction()))
                    .append("\",\n");

            json.append("      \"elementName\": \"")
                    .append(
                            escapeJson(
                                    method.elementName))
                    .append("\",\n");

            json.append("      \"locator\": \"")
                    .append(
                            escapeJson(
                                    method.locatorName))
                    .append("\",\n");

            json.append("      \"role\": \"")
                    .append(
                            escapeJson(
                                    expectedRole(
                                            method.step)))
                    .append("\",\n");

            json.append("      \"requiresValue\": ")
                    .append(
                            requiresArgument(method.step))
                    .append("\n");

            json.append("    }");

            if (index < total - 1) {

                json.append(",");
            }

            json.append("\n");

            index++;
        }

        json.append("  ]\n");

        json.append("}\n");

        Files.writeString(
                metadataFile,
                json.toString(),
                StandardCharsets.UTF_8);

        return metadataFile;
    }

    /**
     * ARIA role the locator resolver should look for first.
     */
    private String expectedRole(
            PlaywrightStep step) {

        String action =
                step.getAction() == null
                        ? ""
                        : step.getAction().trim();

        switch (action) {

            case "click":
            case "addToCart":

                return "button";

            case "enterText":

                return "textbox";

            case "selectDropdown":

                return "combobox";

            case "search":

                return "searchbox";

            case "verifyPage":

                return "heading";

            default:

                return "";
        }
    }

    /*
     * ================================================================
     * UTILITIES
     * ================================================================
     */

    private PlaywrightTestModel asModel(
            Object object) {

        if (!(object instanceof PlaywrightTestModel)) {

            throw new IllegalStateException(
                    "ExcelPlaywrightTestReader must return "
                            + "PlaywrightTestModel objects. Found: "
                            + (object == null
                            ? "null"
                            : object.getClass().getName()));
        }

        return (PlaywrightTestModel) object;
    }

    /**
     * A generated method needs a value argument when the Excel step
     * carries a value.
     */
    private boolean requiresArgument(
            PlaywrightStep step) {

        String value =
                step.getValue();

        return value != null
                && !value.trim().isEmpty();
    }

    /**
     * True for EXPECTED steps, which become expect based methods.
     */
    private boolean isVerification(
            PlaywrightStep step) {

        String action =
                step.getAction();

        return action != null
                && action.trim().startsWith("verify");
    }

    /**
     * "Home AppliancesPage" -> "Home Appliances"
     */
    private String stripPageSuffix(
            String value) {

        if (value != null
                && value.endsWith("Page")) {

            return value.substring(
                    0,
                    value.length() - 4);
        }

        return value == null
                ? ""
                : value;
    }

    /**
     * Converts:
     *
     * "Post Code" -> postCode
     */
    private String toVariableName(
            String value) {

        if (value == null
                || value.trim().isEmpty()) {

            return "value";
        }

        String pascal =
                toPascalCase(value);

        return Character.toLowerCase(
                pascal.charAt(0))
                + pascal.substring(1);
    }

    /**
     * Converts text into PascalCase.
     */
    private String toPascalCase(
            String value) {

        if (value == null
                || value.trim().isEmpty()) {

            return "Element";
        }

        String[] parts =
                value.trim()
                        .replaceAll(
                                "[^a-zA-Z0-9]+",
                                " ")
                        .split("\\s+");

        StringBuilder result =
                new StringBuilder();

        for (String part : parts) {

            if (part.isEmpty()) {

                continue;
            }

            result.append(
                    Character.toUpperCase(
                            part.charAt(0)));

            if (part.length() > 1) {

                result.append(
                        part.substring(1));
            }
        }

        if (result.length() == 0) {

            return "Element";
        }

        return result.toString();
    }

    /**
     * Makes a valid TypeScript class name base.
     */
    private String sanitizeClassName(
            String value) {

        String result =
                toPascalCase(value);

        if (result.endsWith("Page")) {

            result =
                    result.substring(
                            0,
                            result.length() - 4);
        }

        return result;
    }

    /**
     * Escape JSON string.
     */
    private String escapeJson(
            String value) {

        if (value == null) {

            return "";
        }

        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t");
    }

    /**
     * Escape TypeScript single quoted string.
     */
    private String escapeTypeScript(
            String value) {

        if (value == null) {

            return "";
        }

        return value
                .replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
    }

    /**
     * Internal representation of a generated Page Object method.
     */
    private static class MethodDefinition {

        private final String methodName;

        private final String locatorName;

        private final String elementName;

        private final PlaywrightStep step;

        private MethodDefinition(
                String methodName,
                String locatorName,
                String elementName,
                PlaywrightStep step) {

            this.methodName = methodName;
            this.locatorName = locatorName;
            this.elementName = elementName;
            this.step = step;
        }
    }
}















