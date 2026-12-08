package com.bosch.automation.utilities;

import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testng.Assert;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

/**
 * Reads test data from JSON files keyed by Jira test case ID.
 * Uses org.json (already a project dependency) — no Jackson needed.
 * JSON structure: { "QTM-1033": { "App": "Web", "Description": "...", ... }, ... }
 */
public class JsonTestDataReader {

    private static final Logger log = LoggerFactory.getLogger(JsonTestDataReader.class);

    /**
     * Reads test data for a specific test case ID from the JSON file.
     *
     * @param testCaseId   e.g. "QTM-1033"
     * @param jsonFilePath path to testdata.json
     * @return Map of field name to value
     */
    public Map<String, String> getTestData(String testCaseId, String jsonFilePath) {
        Map<String, String> data = new LinkedHashMap<>();
        try {
            File file = new File(jsonFilePath);
            Assert.assertTrue(file.exists(), "Test data JSON file not found: " + jsonFilePath);

            String content = new String(Files.readAllBytes(file.toPath()));
            JSONObject root = new JSONObject(content);
            Assert.assertTrue(root.has(testCaseId), "Test case ID: " + testCaseId + " not found in JSON: " + jsonFilePath);

            JSONObject testNode = root.getJSONObject(testCaseId);
            for (String key : testNode.keySet()) {
                data.put(key, testNode.optString(key, ""));
            }
            log.info("Test data loaded for {} from {}", testCaseId, jsonFilePath);
        } catch (IOException e) {
            Assert.fail("Failed to read test data JSON: " + e.getMessage());
        }
        return data;
    }

    /**
     * Returns all test case IDs present in the JSON file.
     */
    public List<String> getAllTestCaseIds(String jsonFilePath) {
        List<String> ids = new ArrayList<>();
        try {
            String content = new String(Files.readAllBytes(Paths.get(jsonFilePath)));
            JSONObject root = new JSONObject(content);
            ids.addAll(root.keySet());
        } catch (IOException e) {
            log.error("Failed to read JSON file: {}", jsonFilePath, e);
        }
        return ids;
    }
}
