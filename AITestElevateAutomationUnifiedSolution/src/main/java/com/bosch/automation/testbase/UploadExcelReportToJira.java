package com.bosch.automation.testbase;

import com.bosch.automation.APIHelper.RestAPIHelper;
import com.bosch.automation.utilities.ApplicationProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.response.Response;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Creates Jira Test Execution issues and uploads HTML reports as attachments.
 */
public class UploadExcelReportToJira {

    private static final ApplicationProperties properties = new ApplicationProperties();
    private final RestAPIHelper restAPIHelper;

    public UploadExcelReportToJira(RestAPIHelper restAPIHelper) {
        this.restAPIHelper = restAPIHelper;
    }

    // ---- Jira issue creation ----

    /**
     * Creates a "Test Execution" issue in Jira and returns its key (e.g. "QTM-8856").
     *
     * @param app a label appended to the issue summary, e.g. "Web_Automation_Tests - Chrome"
     */
    public String createTestExecutionIssue(String app) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("project",     Map.of("key", properties.readProperty("Jira_Project_Key")));
        fields.put("summary",     "Test Execution for " + app + " " + currentTimestamp());
        fields.put("issuetype",   Map.of("name", "Test Execution"));
        fields.put("description", "Dynamically created Test Execution issue.");

        String payload;
        try {
            payload = new ObjectMapper().writeValueAsString(Map.of("fields", fields));
        } catch (Exception e) {
            throw new RuntimeException("Failed to build Jira issue payload: " + e.getMessage(), e);
        }

        Map<String, Object> headers = RestAPIHelper.createBasicAuthHeaders(
                properties.readProperty("Jira_Username"),
                properties.readProperty("Jira_Api_Token"));

        String url = properties.readProperty("Jira_Url") + properties.readProperty("Create_Issue_Url");
        Response response = restAPIHelper.getAPIResponse("POST", url, headers, payload);
        // Jira REST v2 returns 201 Created for new issues
        restAPIHelper.verifyResponseCode(response.getStatusCode(), 201);

        return extractIssueKey(response.getBody().asString());
    }

    // ---- Report upload ----

    /**
     * Uploads {@code reportFile} as an attachment to the given Jira issue.
     */
    public void uploadReportFileToJira(String issueKey, File reportFile) {
        if (reportFile == null || !reportFile.exists()) {
            restAPIHelper.log("No report file found — skipping upload.");
            return;
        }
        restAPIHelper.log("Uploading report: " + reportFile.getName());

        String url = properties.readProperty("Jira_Url") + "/rest/api/2/issue/" + issueKey + "/attachments";
        Map<String, Object> headers = RestAPIHelper.createBasicAuthHeaders(
                properties.readProperty("Jira_Username"),
                properties.readProperty("Jira_Api_Token"));
        headers.put("X-Atlassian-Token", "no-check");

        Response response = restAPIHelper.postMultipartFile(url, headers, reportFile);
        restAPIHelper.verifyResponseCode(response.getStatusCode(), 200);
        restAPIHelper.log("Report uploaded to Jira issue: " + issueKey);
    }

    // ---- Helpers ----

    private String extractIssueKey(String responseJson) {
        if (responseJson == null || !responseJson.contains("\"key\":\"")) {
            throw new IllegalStateException("Could not extract issue key from: " + responseJson);
        }
        return responseJson.split("\"key\":\"")[1].split("\"")[0];
    }

    private static String currentTimestamp() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
}
