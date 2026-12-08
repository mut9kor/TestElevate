package com.bosch.automation.utilities;

import io.restassured.response.Response;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;


import static io.restassured.RestAssured.given;

/**
 * Imports Cucumber feature files from Xray Cloud for a given Jira project/folder.
 *
 * Behaviour:
 *  - Authenticates with Xray Cloud using client credentials from test.properties
 *  - Uses folder path and name from test.properties
 *  - Exports all tests from that folder
 *  - Merges ALL exported scenarios into ONE single .feature file
 *  - Feature file is named after the configured folder name
 *  - Output: src/test/resources/features/web/<FolderName>.feature
 *
 * Configure in test.properties:
 *   Xray_Project_Key       = QTM
 *   Xray_Export_FolderPath = /QTM/Login         (required - full folder path)
 *   Xray_Export_FolderName = Login              (optional - used for output file name)
 *
 * Step 1: Authenticate → JWT token
 * Step 2: Read folder path and name from properties
 * Step 3: GraphQL getTests(folder: {path}) → get list of test keys [QTM-1336, QTM-1033, ...]
 * Step 4: Export URL = ?keys=QTM-1336;QTM-1033;...  ← correct format Xray expects
 * Step 5: Download ZIP → extract scenarios → merge into one feature file
 */
public class XrayFeatureImporter {

    private static final Logger log = LoggerFactory.getLogger(XrayFeatureImporter.class);
    private static final String FEATURES_DIR = "src/test/resources/features/web";
    private static final String XRAY_BASE_URL = "https://xray.cloud.getxray.app";

    public static void main(String[] args) {
        try {
            new XrayFeatureImporter().importFeatures();
        } catch (Exception e) {
            log.error("Feature import failed", e);
            throw new RuntimeException("Feature import failed", e);
        }
    }

    public void importFeatures() throws Exception {
        ApplicationProperties properties = new ApplicationProperties();

        // ── Step 1: Authenticate ───────────────────────────────────────────────────
        String clientId     = properties.readProperty("Xray_Client_Id").trim();
        String clientSecret = properties.readProperty("Xray_Client_Secret").trim();
        String authUrl      = properties.readProperty("Xray_Auth_Url").trim();

        Response authResponse = given()
                .header("Content-Type", "application/json")
                .body(String.format("{\"client_id\":\"%s\",\"client_secret\":\"%s\"}", clientId, clientSecret))
                .baseUri(authUrl)
                .when().post().thenReturn();

        if (authResponse.getStatusCode() != 200)
            throw new RuntimeException("Xray authentication failed: HTTP " + authResponse.getStatusCode());

        String jwtToken = authResponse.getBody().asString().replace("\"", "");
        log.info("Xray authentication successful.");

        // ── Step 2: Read folder path and name from properties ──────────────────────
        String projectKey  = properties.readProperty("Xray_Project_Key").trim();
        String folderPath  = properties.readProperty("Xray_Export_FolderPath").trim();
        String folderName  = properties.readProperty("Imported_Excel_FileName").trim();

        // Validate required folder properties
        if (folderPath.isEmpty()) {
            throw new RuntimeException("Xray_Export_FolderPath is required in test.properties. " +
                    "Example: Xray_Export_FolderPath = /QTM/Web Tests/Login");
        }
        if (folderName.isEmpty()) {
            // Extract folder name from path if not provided
            folderName = folderPath.contains("/") 
                    ? folderPath.substring(folderPath.lastIndexOf("/") + 1) 
                    : folderPath;
        }
        log.info("Using folder path: '{}', folder name: '{}'", folderPath, folderName);

        // Get all test issue keys from this folder via GraphQL
        List<String> testKeys = fetchTestKeysFromFolder(jwtToken, projectKey, folderPath);
        if (testKeys.isEmpty()) {
            log.warn("No test keys found in folder '{}'. Aborting.", folderName);
            return;
        }
        log.info("Found {} test(s) in folder: {}", testKeys.size(), testKeys);

        // ── Step 3: Export cucumber feature files using test keys ──────────
        // Xray Cloud export API: GET /api/v2/export/cucumber?keys=KEY1;KEY2;KEY3
        String exportUrl = properties.readProperty("Xray_Export_Url").trim();
        String keysValue = String.join(";", testKeys);
        
        log.info("Exporting tests with keys: {}", keysValue);
        
        // Use RestAssured properly - baseUri for base URL, queryParam for parameters
        Response exportResponse = given()
                .header("Authorization", "Bearer " + jwtToken)
                .queryParam("keys", keysValue)
                .baseUri(exportUrl)
                .when().get().thenReturn();

        log.info("Export response HTTP status: {}", exportResponse.getStatusCode());
        log.info("Export response Content-Type: {}", exportResponse.getContentType());

        byte[] zipBytes = exportResponse.asByteArray();

        if (zipBytes == null || zipBytes.length == 0) {
            log.warn("No feature files returned. Check Xray_Export_FolderId and Xray_Project_Key.");
            return;
        }

        // If small response — likely an error message, log as text and stop
        if (zipBytes.length < 200) {
            log.warn("Response too small to be a valid ZIP ({} bytes). Raw response: {}",
                    zipBytes.length, new String(zipBytes));
            return;
        }

        // ── Step 5: Parse each .feature in ZIP ───────────────────────────────────
        log.info("ZIP size: {} bytes", zipBytes.length);
        List<ParsedScenario> parsedScenarios = new ArrayList<>();

        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String entryName = entry.getName();
                if (!entry.isDirectory() && entryName.endsWith(".feature")) {
                    String content = new String(zis.readAllBytes());
                    log.info("  Processing: {} ({} chars)", entryName, content.length());
                    List<ParsedScenario> parsed = parseFeatureContent(content);
                    parsedScenarios.addAll(parsed);
                    log.info("  ✅ Parsed {} scenario(s) from: {}", parsed.size(), entryName);
                }
                zis.closeEntry();
            }
        }

        if (parsedScenarios.isEmpty()) {
            log.warn("No scenario blocks found in the exported ZIP.");
            return;
        }

        // ── Step 6: Write ONE merged feature file ─────────────────────────────────
        // Standard login Background steps (written once, stripped from each scenario)
        List<String> loginBackground = Arrays.asList(
                "Given mtu Go app is launched",
                "Then user clicks on sign in/register",
                "And user click on \"Use an email and password\" static text",
                "When user logs in with username \"mtuGo_Username\" and password \"mtuGo_Password\"",
                "Then user should be in \"Home\" tab"
        );

        boolean hasLoginBackground = parsedScenarios.stream().anyMatch(ps ->
                ps.backgroundLines.stream().anyMatch(s -> s.trim().equals("Given mtu Go app is launched"))
                || ps.scenarioLines.stream().anyMatch(s -> s.trim().equals("Given mtu Go app is launched"))
        );

        Path featuresPath = Paths.get(FEATURES_DIR);
        Files.createDirectories(featuresPath);

        String safeFileName = folderName.replaceAll("[^a-zA-Z0-9_\\-]", "_") + ".feature";
        Path outputFile = featuresPath.resolve(safeFileName);
        Files.deleteIfExists(outputFile);

        StringBuilder merged = new StringBuilder();
        merged.append("@Web\n");
        merged.append("Feature: ").append(folderName).append("\n\n");

        // Write Background once
        if (hasLoginBackground) {
            merged.append("  Background:\n");
            for (String step : loginBackground) {
                merged.append("    ").append(step).append("\n");
            }
            merged.append("\n");
        }

        // Write each scenario — skipping login steps already in Background
        for (ParsedScenario ps : parsedScenarios) {
            if (!ps.tag.isEmpty()) merged.append("  ").append(ps.tag).append("\n");

            // Use Scenario Outline if Examples table present
            boolean hasExamples = ps.scenarioLines.stream()
                    .anyMatch(s -> s.trim().startsWith("Examples:") || s.trim().startsWith("| ") || s.trim().startsWith("|"));
            String scenarioKeyword = hasExamples ? "Scenario Outline" : "Scenario";
            merged.append("  ").append(scenarioKeyword).append(": ").append(ps.title).append("\n");

            List<String> allSteps = new ArrayList<>(ps.backgroundLines);
            allSteps.addAll(ps.scenarioLines);

            for (String step : allSteps) {
                String t = cleanStep(step.trim());
                if (hasLoginBackground && isLoginStep(t, loginBackground)) continue;
                merged.append("    ").append(t).append("\n");
            }
            merged.append("\n");
        }

        Files.writeString(outputFile, merged.toString());
        log.info("✅ Feature file created: {}", outputFile.toAbsolutePath());
        log.info("   Background: {}, Scenarios: {}", hasLoginBackground ? "Yes" : "No", parsedScenarios.size());
    }

    /**
     * Uses Xray GraphQL to get all test issue keys inside a folder.
     * Queries all tests with folder info, then filters by the specified folder path or name.
     * You can specify either:
     *   - Full path: /UX overhaul/Home page and Widgets/Home page
     *   - Just folder name: Home page (will match any folder with that name)
     */
    private List<String> fetchTestKeysFromFolder(String jwtToken, String projectKey, String folderPath) {
        List<String> keys = new ArrayList<>();
        try {
            String graphqlUrl = XRAY_BASE_URL + "/api/v2/graphql";
            
            // First, try direct folder path query (this is more reliable if folder exists)
            if (folderPath.startsWith("/")) {
                keys = tryDirectFolderQuery(jwtToken, projectKey, folderPath);
                if (!keys.isEmpty()) {
                    return keys;
                }
                log.info("Direct folder query returned no results, trying broader search...");
            }
            
            // Fallback: Query all tests and filter locally
            // Use start parameter to paginate and get more results
            Set<String> availablePaths = new TreeSet<>();
            int start = 0;
            int pageSize = 100;
            int totalFound = 0;
            
            while (start < 1000) { // Max 1000 tests to scan
                String query = "{ getTests(projectId: \\\"" + projectKey + "\\\", limit: " + pageSize + ", start: " + start + ") { total results { issueId folder { name path } jira(fields: [\\\"key\\\"]) } } }";
                String body = "{\"query\": \"" + query + "\"}";

                Response response = given()
                        .header("Authorization", "Bearer " + jwtToken)
                        .header("Content-Type", "application/json")
                        .body(body)
                        .baseUri(graphqlUrl)
                        .when().post().thenReturn();

                String responseBody = response.getBody().asString();
                
                if (response.getStatusCode() != 200) {
                    log.error("GraphQL API error: {}", responseBody);
                    break;
                }

                JSONObject json = new JSONObject(responseBody);
                if (!json.has("data") || json.isNull("data")) break;
                
                JSONObject data = json.getJSONObject("data");
                if (!data.has("getTests") || data.isNull("getTests")) break;
                
                JSONObject getTests = data.getJSONObject("getTests");
                int total = getTests.optInt("total", 0);
                if (start == 0) {
                    log.info("Total tests in project: {}", total);
                }
                
                org.json.JSONArray results = getTests.optJSONArray("results");
                if (results == null || results.isEmpty()) break;
                
                for (int i = 0; i < results.length(); i++) {
                    JSONObject test = results.getJSONObject(i);
                    String testFolderPath = "";
                    String testFolderName = "";
                    if (test.has("folder") && !test.isNull("folder")) {
                        testFolderPath = test.getJSONObject("folder").optString("path", "");
                        testFolderName = test.getJSONObject("folder").optString("name", "");
                        availablePaths.add(testFolderPath + "  [folder name: " + testFolderName + "]");
                    }
                    
                    // Match by full path OR by folder name (if folderPath doesn't start with /)
                    boolean matchByPath = testFolderPath.equals(folderPath) || testFolderPath.startsWith(folderPath + "/");
                    boolean matchByName = !folderPath.startsWith("/") && testFolderName.equalsIgnoreCase(folderPath);
                    
                    if (matchByPath || matchByName) {
                        if (test.has("jira") && !test.isNull("jira")) {
                            String key = test.getJSONObject("jira").optString("key", "");
                            if (!key.isEmpty() && !keys.contains(key)) {
                                keys.add(key);
                                log.info("  Found test {} in folder '{}' (path: {})", key, testFolderName, testFolderPath);
                            }
                        }
                    }
                }
                
                totalFound += results.length();
                if (totalFound >= total) break; // Got all tests
                start += pageSize;
            }
            
            // Always log all available paths to help with configuration
            log.info("=== All available folder paths found ({} unique) ===", availablePaths.size());
            availablePaths.forEach(p -> log.info("  {}", p));
            
            if (keys.isEmpty()) {
                log.warn("No tests found matching folder '{}'. Check the paths listed above.", folderPath);
            }
            
        } catch (Exception e) {
            log.error("Failed to fetch test keys from folder: {}", e.getMessage(), e);
        }
        return keys;
    }
    
    /**
     * Try to query tests directly using folder path filter in Xray GraphQL.
     */
    private List<String> tryDirectFolderQuery(String jwtToken, String projectKey, String folderPath) {
        List<String> keys = new ArrayList<>();
        try {
            String graphqlUrl = XRAY_BASE_URL + "/api/v2/graphql";
            
            // Try the direct folder path query
            String query = "{ getTests(projectId: \\\"" + projectKey + "\\\", folder: { path: \\\"" + folderPath + "\\\" }, limit: 100) { total results { issueId jira(fields: [\\\"key\\\"]) } } }";
            String body = "{\"query\": \"" + query + "\"}";

            Response response = given()
                    .header("Authorization", "Bearer " + jwtToken)
                    .header("Content-Type", "application/json")
                    .body(body)
                    .baseUri(graphqlUrl)
                    .when().post().thenReturn();

            String responseBody = response.getBody().asString();
            log.info("Direct folder query response: {}", responseBody.length() > 500 ? responseBody.substring(0, 500) : responseBody);

            if (response.getStatusCode() == 200) {
                JSONObject json = new JSONObject(responseBody);
                // Check for errors in response
                if (json.has("errors")) {
                    log.warn("Direct folder query returned errors - folder may not exist or path format is wrong");
                    return keys;
                }
                
                if (json.has("data") && !json.isNull("data")) {
                    JSONObject data = json.getJSONObject("data");
                    if (data.has("getTests") && !data.isNull("getTests")) {
                        JSONObject getTests = data.getJSONObject("getTests");
                        log.info("Direct query found {} tests in folder", getTests.optInt("total", 0));
                        
                        org.json.JSONArray results = getTests.optJSONArray("results");
                        if (results != null) {
                            for (int i = 0; i < results.length(); i++) {
                                JSONObject test = results.getJSONObject(i);
                                if (test.has("jira") && !test.isNull("jira")) {
                                    String key = test.getJSONObject("jira").optString("key", "");
                                    if (!key.isEmpty()) {
                                        keys.add(key);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Direct folder query failed: {}", e.getMessage());
        }
        return keys;
    }
    
    // ── Inner class to hold parsed scenario data ──────────────────────────────
    private static class ParsedScenario {
        String tag = "";
        String title = "";
        List<String> backgroundLines = new ArrayList<>();
        List<String> scenarioLines = new ArrayList<>();
    }

    /**
     * Checks if a step is part of the shared login Background
     */
    private boolean isLoginStep(String step, List<String> loginBackground) {
        for (String loginStep : loginBackground) {
            if (step.equals(loginStep)) return true;
        }
        // Also check common variations
        return step.equals("And verify \"homepage\" should load with existing widgets")
                || step.equals("And verify \"homepage\" should load with in 2sec")
                || step.startsWith("When user logs in with username")
                || step.equals("Then user clicks on sign in/register")
                || step.equals("And user click on \"Use an email and password\" static text")
                || step.equals("Then user should be in \"Home\" tab");
    }

    /**
     * Parses an Xray-exported .feature file into MULTIPLE ParsedScenarios.
     * Xray exports all tests into ONE combined feature file, so we split by @QTM tag.
     * Each @QTM-XXXX tag signals the start of a new test case.
     */
    private List<ParsedScenario> parseFeatureContent(String content) {
        List<ParsedScenario> scenarios = new ArrayList<>();
        String[] lines = content.split("\n");

        // First pass: extract the Background (lines between Feature: and first @QTM tag)
        List<String> sharedBackgroundLines = new ArrayList<>();
        boolean inBackground = false;
        boolean backgroundDone = false;

        for (String line : lines) {
            String t = line.trim();
            if (t.startsWith("Feature:")) continue;
            if (t.startsWith("#") || t.isEmpty()) continue;
            if (!backgroundDone && t.startsWith("@")) {
                backgroundDone = true; // First tag = end of background zone
            }
            if (!backgroundDone) {
                if (t.equals("Background:")) { inBackground = true; continue; }
                if (inBackground && isGherkinStep(t)) sharedBackgroundLines.add(t);
            }
        }

        // Second pass: split into individual ParsedScenarios by @QTM tag
        ParsedScenario current = null;
        boolean inScenario = false;

        for (String line : lines) {
            String t = line.trim();
            if (t.startsWith("Feature:") || t.startsWith("#") || t.isEmpty()) continue;

            // Check for @QTM tag → start new scenario
            java.util.regex.Matcher tagMatcher = java.util.regex.Pattern
                    .compile("@(?:TEST_)?(QTM-\\d+)").matcher(t);
            if (t.startsWith("@") && tagMatcher.find()) {
                // Save previous scenario
                if (current != null && (!current.title.isEmpty() || !current.scenarioLines.isEmpty())) {
                    scenarios.add(current);
                }
                current = new ParsedScenario();
                current.tag = "@" + tagMatcher.group(1);
                current.backgroundLines.addAll(sharedBackgroundLines);
                inScenario = false;
                continue;
            }

            // Skip other @tags
            if (t.startsWith("@")) continue;

            // Background: skip in second pass (already extracted)
            if (t.equals("Background:")) continue;

            // Scenario keyword → capture title
            if (t.startsWith("Scenario Outline:") || t.startsWith("Scenario:")) {
                if (current != null && !inScenario) {
                    current.title = t.replaceFirst("Scenario(?: Outline)?:\\s*", "").trim();
                    inScenario = true;
                }
                // Skip additional nested Scenario: blocks (don't reset title)
                continue;
            }

            // Gherkin steps and tables
            if (current != null && inScenario && (isGherkinStep(t) || t.startsWith("Examples:") || t.startsWith("|"))) {
                current.scenarioLines.add(t);
            }
        }

        // Add last scenario
        if (current != null && (!current.title.isEmpty() || !current.scenarioLines.isEmpty())) {
            scenarios.add(current);
        }

        return scenarios;
    }

    private boolean isGherkinStep(String t) {
        if (!t.startsWith("Given ") && !t.startsWith("When ") && !t.startsWith("Then ")
                && !t.startsWith("And ") && !t.startsWith("But ") && !t.startsWith("* ")) {
            return false;
        }
        // Fix: count quotes - if odd number, step has unclosed quote → strip trailing quote
        // This is handled during write, not here
        return true;
    }

    /**
     * Cleans a step line - fixes unclosed quotes and other Xray export artifacts.
     */
    private String cleanStep(String step) {
        // Fix unclosed quotes: if step ends with `as "` or just `"` alone, remove the trailing quote
        if (step.endsWith(" \"") || step.matches(".*\\s+as\\s+\"$") || step.matches(".*popup as \"$")) {
            step = step.replaceAll("\\s+\"$", "").replaceAll("\\s+as\\s*\"$", "");
        }
        // Count quotes - if odd, remove last one
        long quoteCount = step.chars().filter(c -> c == '"').count();
        if (quoteCount % 2 != 0) {
            int lastQuote = step.lastIndexOf('"');
            step = step.substring(0, lastQuote) + step.substring(lastQuote + 1);
        }
        return step.trim();
    }
}
