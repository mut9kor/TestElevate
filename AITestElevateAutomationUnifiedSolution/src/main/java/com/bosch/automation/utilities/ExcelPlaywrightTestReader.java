package com.bosch.automation.utilities;

import org.apache.poi.ss.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads Playwright test cases from Excel.
 *
 * Excel structure:
 *
 * A = TestCaseID
 * B = Description
 * C = Actual
 * D = Expected
 * E = data
 *
 * Supports ACTUAL actions:
 *
 * user clicks on "Accept all"
 * user searches "Series 6 washing machine" product
 * user adds to cart "Series 6 washing machine, front loader 9 kg 1200 rpm " product
 * user enters text in "Post Code" as <Post Code>
 * user selects dropdown "Title" as <Title>
 *
 * Supports EXPECTED:
 *
 * user is able to see "Home Appliances" page
 */
public class ExcelPlaywrightTestReader {

    private static final Logger log =
            LoggerFactory.getLogger(ExcelPlaywrightTestReader.class);

    private static final String EXCEL_PATH =
            "src/main/resources/TestCasesPlaywright/TestCases.xlsx";

    /*
     * ================================================================
     * ACTION PATTERNS
     * ================================================================
     *
     * Important:
     *
     * These patterns intentionally use a non-greedy value capture
     * so that one action does not consume the next action.
     */

    private static final Pattern CLICK =
            Pattern.compile(
                    "(?i)^user\\s+clicks\\s+on\\s+\"([^\"]+)\"\\s*$");

    private static final Pattern SEARCH =
            Pattern.compile(
                    "(?i)^user\\s+searches\\s+\"([^\"]+)\"(?:\\s+product)?\\s*$");

    private static final Pattern ADD_TO_CART =
            Pattern.compile(
                    "(?i)^user\\s+adds\\s+to\\s+cart\\s+\"([^\"]+)\"(?:\\s+product)?\\s*$");

    private static final Pattern ENTER_TEXT =
            Pattern.compile(
                    "(?i)^user\\s+enters\\s+text\\s+in\\s+\"([^\"]+)\"\\s+as\\s+(.+?)\\s*$");

    private static final Pattern DROPDOWN =
            Pattern.compile(
                    "(?i)^user\\s+selects\\s+dropdown\\s+\"([^\"]+)\"\\s+as\\s+(.+?)\\s*$");

    private static final Pattern VERIFY_PAGE =
            Pattern.compile(
                    "(?i)^user\\s+is\\s+able\\s+to\\s+see\\s+\"([^\"]+)\"\\s+page\\s*$");

    private static final Pattern SCROLL_TO_SECTION =
            Pattern.compile(
                    "(?i)^user\\s+scrolls?\\s+down\\s+to\\s+verify\\s+(.+?)\\s*$");


    /**
     * Main entry point.
     */
    public List<PlaywrightTestModel> read() throws Exception {

        Path path = Paths.get(EXCEL_PATH);

        if (!Files.exists(path)) {
            throw new IllegalStateException(
                    "Excel file not found: "
                            + path.toAbsolutePath());
        }

        log.info(
                "Reading Playwright test cases from: {}",
                path.toAbsolutePath());

        try (InputStream inputStream =
                     Files.newInputStream(path);
             Workbook workbook =
                     WorkbookFactory.create(inputStream)) {

            Sheet sheet = workbook.getSheetAt(0);

            return readSheet(sheet);
        }
    }


    /**
     * Reads the complete Excel sheet.
     */
    private List<PlaywrightTestModel> readSheet(
            Sheet sheet) {

        Map<String, PlaywrightTestModel> testCaseMap =
                new LinkedHashMap<>();

        String currentTestCaseId = null;

        /*
         * Data headers belong to the current test case.
         *
         * First data row:
         *
         * | Post Code | Title | First Name |
         *
         * Second data row:
         *
         * | 500008 | Mr | Test |
         */
        List<String> dataHeaders = null;

        /*
         * Excel columns:
         *
         * A = TestCaseID
         * B = Description
         * C = Actual
         * D = Expected
         * E = data
         */
        for (int rowIndex = 1;
             rowIndex <= sheet.getLastRowNum();
             rowIndex++) {

            Row row = sheet.getRow(rowIndex);

            if (row == null) {
                continue;
            }

            String testCaseId =
                    getValue(row, 0);

            String description =
                    getValue(row, 1);

            String actual =
                    getValue(row, 2);

            String expected =
                    getValue(row, 3);

            String data =
                    getValue(row, 4);

            log.info(
                    "ROW {} -> ID=[{}], Actual=[{}], Expected=[{}], Data=[{}]",
                    rowIndex,
                    testCaseId,
                    actual,
                    expected,
                    data);


            // ==========================================================
            // TEST CASE ID
            // ==========================================================

            if (!isBlank(testCaseId)) {

                currentTestCaseId =
                        testCaseId.trim();

                PlaywrightTestModel model =
                        new PlaywrightTestModel();

                model.setTestCaseId(
                        currentTestCaseId);

                model.setDescription(
                        description);

                testCaseMap.put(
                        currentTestCaseId,
                        model);

                /*
                 * New test case = reset data headers.
                 */
                dataHeaders = null;
            }


            if (currentTestCaseId == null) {
                continue;
            }


            PlaywrightTestModel model =
                    testCaseMap.get(
                            currentTestCaseId);


            // ==========================================================
            // DATA
            // ==========================================================

            if (!isBlank(data)) {

                List<String> values =
                        parsePipeValues(data);

                /*
                 * First data row = headers.
                 */
                if (dataHeaders == null) {

                    dataHeaders = values;

                    log.info(
                            "DATA HEADERS: {}",
                            dataHeaders);
                }

                /*
                 * Second data row = values.
                 */
                else {

                    log.info(
                            "DATA VALUES: {}",
                            values);

                    addData(
                            model,
                            dataHeaders,
                            values);

                    /*
                     * Data consumed.
                     */
                    dataHeaders = null;
                }
            }


            // ==========================================================
            // ACTUAL
            // ==========================================================

            if (!isBlank(actual)) {

                log.info(
                        "Parsing ACTUAL: {}",
                        actual);

                List<PlaywrightStep> steps =
                        parseActual(actual);

                /*
                 * addActualStep also keeps the ordered scenario flow
                 * so EXPECTED steps of this row stay attached to it.
                 */
                for (PlaywrightStep step : steps) {

                    model.addActualStep(step);
                }
            }


            // ==========================================================
            // EXPECTED
            // ==========================================================

            if (!isBlank(expected)) {

                log.info(
                        "Parsing EXPECTED: {}",
                        expected);

                List<PlaywrightStep> steps =
                        parseExpected(expected);

                /*
                 * Verifications are appended directly after the ACTUAL
                 * steps of the same Excel row.
                 */
                for (PlaywrightStep step : steps) {

                    model.addExpectedStep(step);
                }
            }
        }

        return new ArrayList<>(
                testCaseMap.values());
    }


    // ================================================================
    // ACTUAL
    // ================================================================

    /**
     * Parses a complete ACTUAL cell.
     *
     * Example:
     *
     * user clicks on "Search" and user searches "washing machine"
     * product and user adds to cart "Series 6 washing machine"
     *
     * becomes:
     *
     * click
     * search
     * addToCart
     */
    private List<PlaywrightStep> parseActual(
            String actual) {

        List<PlaywrightStep> result =
                new ArrayList<>();

        /*
         * First normalize whitespace.
         */
        String normalized =
                actual
                        .replace("\r", " ")
                        .replace("\n", " ")
                        .replaceAll("\\s+", " ")
                        .trim();

        if (normalized.isEmpty()) {
            return result;
        }

        /*
         * Split chained actions.
         *
         * This handles:
         *
         * user clicks on "Search" and user searches "washing machine"
         *
         * and also:
         *
         * user enters text in "First Name" as <First Name>
         * user enters text in "Last Name" as <Last Name>
         *
         * Notice that we split before "user", not simply on "and".
         */
        List<String> steps =
                splitActions(normalized);

        for (String rawStep : steps) {

            String step =
                    rawStep.trim();

            if (step.isEmpty()) {
                continue;
            }

            PlaywrightStep parsed =
                    parseActualStep(step);

            if (parsed != null) {

                result.add(parsed);

                log.debug(
                        "Parsed ACTUAL step: {}",
                        parsed);
            }

            else {

                log.warn(
                        "Unable to parse ACTUAL step: {}",
                        step);
            }
        }

        return result;
    }


    /**
     * Splits a chained English action into individual actions.
     *
     * The split is done only when the next word is "user".
     *
     * Examples:
     *
     * user clicks on "Search" and user searches "washing machine"
     *
     * =>
     *
     * user clicks on "Search"
     *
     * user searches "washing machine"
     *
     * This also works when "and" is omitted:
     *
     * user enters text in "First Name" as <First Name>
     * user enters text in "Last Name" as <Last Name>
     */
    private List<String> splitActions(
            String actual) {

        List<String> result =
                new ArrayList<>();

        /*
         * Find every occurrence of:
         *
         * "user"
         *
         * which represents the beginning of a new action.
         *
         * We deliberately do NOT use a simple String.split()
         * because quoted values may contain spaces and "and".
         */
        Matcher matcher =
                Pattern.compile(
                                "(?i)(?:^|\\s+)(user\\s+(?:clicks|searches|adds|enters|selects)\\b)")
                        .matcher(actual);

        List<Integer> starts =
                new ArrayList<>();

        while (matcher.find()) {
            starts.add(matcher.start(1));
        }

        if (starts.isEmpty()) {
            result.add(actual);
            return result;
        }

        for (int i = 0;
             i < starts.size();
             i++) {

            int start =
                    starts.get(i);

            int end;

            if (i + 1 < starts.size()) {
                end =
                        starts.get(i + 1);
            } else {
                end =
                        actual.length();
            }

            String action =
                    actual.substring(
                                    start,
                                    end)
                            .trim();

            /*
             * Remove a trailing "and".
             */
            action =
                    action.replaceFirst(
                                    "(?i)\\s+and\\s*$",
                                    "")
                            .trim();

            if (!action.isEmpty()) {
                result.add(action);
            }
        }

        return result;
    }


    /**
     * Parses one ACTUAL action.
     */
    private PlaywrightStep parseActualStep(
            String step) {

        Matcher matcher;

        matcher = SCROLL_TO_SECTION.matcher(step);

        if (matcher.matches()) {
            return new PlaywrightStep(
                    "scrollIntoView",
                    matcher.group(1).trim(),
                    null);
        }


        // ------------------------------------------------------------
        // CLICK
        // ------------------------------------------------------------

        matcher =
                CLICK.matcher(step);

        if (matcher.matches()) {

            return new PlaywrightStep(
                    "click",
                    matcher.group(1).trim(),
                    null);
        }


        // ------------------------------------------------------------
        // SEARCH
        // ------------------------------------------------------------

        matcher =
                SEARCH.matcher(step);

        if (matcher.matches()) {

            return new PlaywrightStep(
                    "search",
                    null,
                    matcher.group(1).trim());
        }


        // ------------------------------------------------------------
        // ADD TO CART
        // ------------------------------------------------------------

        matcher =
                ADD_TO_CART.matcher(step);

        if (matcher.matches()) {

            return new PlaywrightStep(
                    "addToCart",
                    null,
                    matcher.group(1).trim());
        }


        // ------------------------------------------------------------
        // ENTER TEXT
        // ------------------------------------------------------------

        matcher =
                ENTER_TEXT.matcher(step);

        if (matcher.matches()) {

            String field =
                    matcher.group(1).trim();

            String value =
                    matcher.group(2).trim();

            return new PlaywrightStep(
                    "enterText",
                    field,
                    cleanValue(value),
                    isExampleValue(value));
        }


        // ------------------------------------------------------------
        // DROPDOWN
        // ------------------------------------------------------------

        matcher =
                DROPDOWN.matcher(step);

        if (matcher.matches()) {

            String field =
                    matcher.group(1).trim();

            String value =
                    matcher.group(2).trim();

            return new PlaywrightStep(
                    "selectDropdown",
                    field,
                    cleanValue(value),
                    isExampleValue(value));
        }


        return null;
    }


    // ================================================================
    // EXPECTED
    // ================================================================

    private List<PlaywrightStep> parseExpected(
            String expected) {

        List<PlaywrightStep> result =
                new ArrayList<>();

        String normalized =
                expected
                        .replace("\r", " ")
                        .replace("\n", " ")
                        .replaceAll("\\s+", " ")
                        .trim();

        if (normalized.isEmpty()) {
            return result;
        }

        /*
         * Expected actions can also be chained.
         */
        List<String> steps =
                splitExpectedActions(normalized);

        for (String rawStep : steps) {

            String step =
                    rawStep.trim();

            if (step.isEmpty()) {
                continue;
            }

            Matcher matcher =
                    VERIFY_PAGE.matcher(step);

            if (matcher.matches()) {

                result.add(
                        new PlaywrightStep(
                                "verifyPage",
                                matcher.group(1).trim(),
                                null));
            }

            else {

                log.warn(
                        "Unable to parse EXPECTED step: {}",
                        step);
            }
        }

        return result;
    }


    /**
     * Splits expected statements such as:
     *
     * user is able to see "Page A" page and
     * user is able to see "Page B" page
     */
    private List<String> splitExpectedActions(
            String expected) {

        List<String> result =
                new ArrayList<>();

        Matcher matcher =
                Pattern.compile(
                                "(?i)(?:^|\\s+)(user\\s+is\\s+able\\s+to\\s+see\\b)")
                        .matcher(expected);

        List<Integer> starts =
                new ArrayList<>();

        while (matcher.find()) {
            starts.add(matcher.start(1));
        }

        if (starts.isEmpty()) {
            result.add(expected);
            return result;
        }

        for (int i = 0;
             i < starts.size();
             i++) {

            int start =
                    starts.get(i);

            int end =
                    (i + 1 < starts.size())
                            ? starts.get(i + 1)
                            : expected.length();

            String action =
                    expected.substring(
                                    start,
                                    end)
                            .replaceFirst(
                                    "(?i)\\s+and\\s*$",
                                    "")
                            .trim();

            if (!action.isEmpty()) {
                result.add(action);
            }
        }

        return result;
    }


    // ================================================================
    // DATA
    // ================================================================

    /**
     * Parses:
     *
     * | Post Code | Title | First Name |
     *
     * into:
     *
     * [Post Code, Title, First Name]
     */
    private List<String> parsePipeValues(
            String value) {

        String cleaned =
                value == null
                        ? ""
                        : value.trim();

        if (cleaned.startsWith("|")) {
            cleaned =
                    cleaned.substring(1);
        }

        if (cleaned.endsWith("|")) {
            cleaned =
                    cleaned.substring(
                            0,
                            cleaned.length() - 1);
        }

        String[] values =
                cleaned.split(
                        "\\|",
                        -1);

        List<String> result =
                new ArrayList<>();

        for (String item : values) {

            result.add(
                    item.trim());
        }

        return result;
    }


    /**
     * Adds Excel data to the test model.
     */
    private void addData(
            PlaywrightTestModel model,
            List<String> headers,
            List<String> values) {

        int count =
                Math.min(
                        headers.size(),
                        values.size());

        for (int i = 0;
             i < count;
             i++) {

            String key =
                    headers.get(i)
                            .trim();

            String value =
                    values.get(i)
                            .trim();

            if (!key.isEmpty()) {

                model.getTestData()
                        .put(
                                key,
                                value);
            }
        }

        log.info(
                "TEST DATA: {}",
                model.getTestData());
    }


    // ================================================================
    // CELL VALUE
    // ================================================================

    private String getValue(
            Row row,
            int column) {

        Cell cell =
                row.getCell(
                        column,
                        Row.MissingCellPolicy
                                .RETURN_BLANK_AS_NULL);

        if (cell == null) {
            return "";
        }

        return new DataFormatter()
                .formatCellValue(cell)
                .trim();
    }


    // ================================================================
    // VALUE CLEANING
    // ================================================================

    /**
     * Converts:
     *
     * <Post Code>
     *
     * into:
     *
     * Post Code
     *
     * Also handles empty values.
     */
    private String cleanValue(
            String value) {

        if (value == null
                || value.isBlank()) {

            return null;
        }

        String cleaned =
                value.trim();

        /*
         * Remove only the BDD example markers.
         */
        if (cleaned.startsWith("<")
                && cleaned.endsWith(">")) {

            cleaned =
                    cleaned.substring(
                                    1,
                                    cleaned.length() - 1)
                            .trim();
        }

        return cleaned;
    }


    /**
     * Returns true when the Excel cell used the BDD example marker.
     *
     * &lt;Post Code&gt;  -> true  (resolved through TestData at runtime)
     * Mr             -> false (literal, inlined in the generated code)
     */
    private boolean isExampleValue(
            String value) {

        if (value == null
                || value.isBlank()) {

            return false;
        }

        String cleaned =
                value.trim();

        return cleaned.startsWith("<")
                && cleaned.endsWith(">");
    }


    // ================================================================
    // UTILITY
    // ================================================================

    private boolean isBlank(
            String value) {

        return value == null
                || value.trim().isEmpty();
    }
}