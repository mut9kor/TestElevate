package com.bosch.automation.utilities;

import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

/**
 * Scans all .feature files under src/test/resources/features/, extracts @QTM-XXXX (or similar) tags
 * together with the Scenario/Scenario Outline's "Examples:" table, and generates/updates a testdata.json
 * file per environment. Each generated entry's fields come directly from the Examples table column
 * headers (mapped to the first data row's values) — NOT from a fixed set of default fields.
 * Preserves existing data — only adds new test case IDs.
 * Uses org.json (already a project dependency) — no Jackson needed.
 *
 * Run standalone: java -cp ... com.bosch.automation.utilities.JsonTestDataGenerator
 */
public class JsonTestDataGenerator {

    private static final Logger log = LoggerFactory.getLogger(JsonTestDataGenerator.class);
    private static final String FEATURES_DIR = "src/test/resources/features";

    public static void main(String[] args) {
        try {
            new JsonTestDataGenerator().generate();
        } catch (Exception e) {
            log.error("JSON test data generation failed", e);
            throw new RuntimeException(e);
        }
    }

    public void generate() throws Exception {
        generate(Paths.get(FEATURES_DIR));
    }

    public void generate(Path path) throws Exception {
        ApplicationProperties properties = new ApplicationProperties();
        String environment = System.getProperty("Environment") != null
                ? System.getProperty("Environment") : properties.readProperty("Environment");

        String testDataDir = environment.equalsIgnoreCase("QA")
                ? "src/main/resources/TestData/TestEnvironment/"
                : "src/main/resources/TestData/PreProdEnvironment/";

        // Ensure directory exists
        Files.createDirectories(Paths.get(testDataDir));

        String jsonFilePath = testDataDir + "testdata.json";

        // 1. Scan features for tags + their Examples table data
        Map<String, Map<String, String>> testDataByTag = extractTestDataFromFeatures(path);
        log.info("Found {} unique test IDs from feature files", testDataByTag.size());

        // 2. Load existing JSON (if any) to preserve user-filled data
        JSONObject root;
        File jsonFile = new File(jsonFilePath);
        if (jsonFile.exists()) {
            String content = new String(Files.readAllBytes(jsonFile.toPath()));
            root = new JSONObject(content);
        } else {
            root = new JSONObject();
        }

        // 3. Add new IDs using key-value pairs derived from the scenario's Examples table
        int newCount = 0;
        for (Map.Entry<String, Map<String, String>> entry : testDataByTag.entrySet()) {
            String id = entry.getKey();
            if (!root.has(id)) {
                JSONObject obj = new JSONObject();
                obj.put("TC_ID", id);
                for (Map.Entry<String, String> field : entry.getValue().entrySet()) {
                    obj.put(field.getKey(), field.getValue());
                }
                root.put(id, obj);
                newCount++;
            }
        }

        // 4. Write JSON with indentation
        try (FileWriter writer = new FileWriter(jsonFile)) {
            writer.write(root.toString(2));
        }
        log.info("Test data JSON written to {} ({} new entries added, {} total)", jsonFilePath, newCount, root.length());
    }

    /**
     * Scans .feature files and, for every tag (e.g. @QTM-1234) immediately preceding a
     * Scenario/Scenario Outline, builds a map of field-name -> value using:
     *  - "Description" = the scenario title
     *  - all Examples table header columns mapped to the FIRST data row's values (Scenario Outline only)
     * Scenarios without an Examples table simply get a "Description" field.
     */
    private Map<String, Map<String, String>> extractTestDataFromFeatures(Path featuresDir) throws IOException {
        Map<String, Map<String, String>> result = new LinkedHashMap<>();
        if (!Files.exists(featuresDir)) {
            log.warn("Features directory does not exist: {}", featuresDir);
            return result;
        }

        Pattern tagPattern = Pattern.compile("@([A-Za-z]+-\\d+)");
        List<Path> featureFiles = Files.walk(featuresDir)
                .filter(p -> p.toString().endsWith(".feature"))
                .collect(Collectors.toList());

        for (Path file : featureFiles) {
            List<String> lines;
            try {
                lines = Files.readAllLines(file);
            } catch (IOException e) {
                log.warn("Could not read feature file: {}", file, e);
                continue;
            }

            List<String> pendingTags = new ArrayList<>();
            int i = 0;
            while (i < lines.size()) {
                String line = lines.get(i).trim();

                if (line.startsWith("@")) {
                    Matcher m = tagPattern.matcher(line);
                    while (m.find()) {
                        pendingTags.add(m.group(1));
                    }
                    i++;
                    continue;
                }

                boolean isOutline = line.startsWith("Scenario Outline:");
                boolean isScenario = line.startsWith("Scenario:");
                if (isOutline || isScenario) {
                    String scenarioTitle = line.substring(line.indexOf(":") + 1).trim();
                    List<String> tagsForThisScenario = new ArrayList<>(pendingTags);
                    pendingTags.clear();

                    Map<String, String> fields = new LinkedHashMap<>();
                    fields.put("Description", scenarioTitle);

                    int next = i + 1;
                    if (isOutline) {
                        // Scan forward (within this scenario block) for the Examples table
                        List<String> tableRows = new ArrayList<>();
                        boolean inExamples = false;
                        while (next < lines.size()) {
                            String l2 = lines.get(next).trim();
                            if (l2.startsWith("@") || l2.startsWith("Scenario Outline:") || l2.startsWith("Scenario:")) {
                                break;
                            }
                            if (l2.startsWith("Examples")) {
                                inExamples = true;
                                next++;
                                continue;
                            }
                            if (inExamples && l2.startsWith("|")) {
                                tableRows.add(l2);
                            }
                            next++;
                        }
                        if (tableRows.size() >= 2) {
                            List<String> headers = splitTableRow(tableRows.get(0));
                            List<String> firstDataRow = splitTableRow(tableRows.get(1));
                            for (int k = 0; k < headers.size() && k < firstDataRow.size(); k++) {
                                fields.put(headers.get(k), firstDataRow.get(k));
                            }
                        }
                    } else {
                        // Plain Scenario: advance until next tag/scenario header
                        while (next < lines.size()) {
                            String l2 = lines.get(next).trim();
                            if (l2.startsWith("@") || l2.startsWith("Scenario Outline:") || l2.startsWith("Scenario:")) {
                                break;
                            }
                            next++;
                        }
                    }

                    for (String tag : tagsForThisScenario) {
                        result.put(tag, fields);
                    }
                    i = next;
                    continue;
                }

                i++;
            }
        }
        return result;
    }

    /**
     * Splits a Gherkin table row (e.g. "| Title | First Name |") into trimmed cell values.
     */
    private List<String> splitTableRow(String row) {
        String trimmed = row.trim();
        if (trimmed.startsWith("|")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.endsWith("|")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        String[] parts = trimmed.split("\\|", -1);
        List<String> cells = new ArrayList<>();
        for (String p : parts) {
            cells.add(p.trim());
        }
        return cells;
    }
}

