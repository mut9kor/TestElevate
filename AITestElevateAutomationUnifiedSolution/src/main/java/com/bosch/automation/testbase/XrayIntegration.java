package com.bosch.automation.testbase;

import com.bosch.automation.APIHelper.RestAPIHelper;
import com.bosch.automation.utilities.ApplicationProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.response.Response;

import java.util.HashMap;
import java.util.Map;

/**
 * Authenticates with Xray Cloud and posts test execution results.
 *
 * Note: {@code jwtToken} is per-instance and short-lived. If this class is ever
 * promoted to a long-lived singleton, add token-expiry handling.
 */
public class XrayIntegration {

    private static final ApplicationProperties properties = new ApplicationProperties();

    private final RestAPIHelper restAPIHelper;
    private String jwtToken;

    public XrayIntegration(RestAPIHelper restAPIHelper) {
        this.restAPIHelper = restAPIHelper;
    }

    /** Obtains a JWT from Xray Cloud using client_id / client_secret from test.properties. */
    public void authenticate() throws Exception {
        Map<String, String> credentials = new HashMap<>();
        credentials.put("client_id",     properties.readProperty("Xray_Client_Id").trim());
        credentials.put("client_secret", properties.readProperty("Xray_Client_Secret").trim());

        Map<String, Object> headers = Map.of("Content-Type", "application/json");
        Response response = restAPIHelper.getAPIResponseWithoutLogs(
                "POST", properties.readProperty("Xray_Auth_Url"),
                headers, new ObjectMapper().writeValueAsString(credentials));

        restAPIHelper.verifyResponseCode(response.getStatusCode(), 200);
        jwtToken = response.getBody().asString().replace("\"", "");
        restAPIHelper.log("Xray authentication successful.");
    }

    /**
     * Posts test pass/fail statuses to the given Xray test execution.
     * Authenticates lazily on first call.
     *
     * @throws IllegalStateException if Xray returns an error payload (e.g. unknown test key)
     */
    public void updateTestExecutionStatus(String testExecutionKey, Map<String, String> testStatuses)
            throws Exception {
        if (testStatuses == null || testStatuses.isEmpty()) {
            restAPIHelper.log("No test statuses to update — skipping.");
            return;
        }
        if (jwtToken == null) authenticate();

        var testsArray = testStatuses.entrySet().stream()
                .map(e -> Map.of("testKey", e.getKey(), "status", e.getValue()))
                .toArray();
        String payload = new ObjectMapper().writeValueAsString(
                Map.of("testExecutionKey", testExecutionKey, "tests", testsArray));

        Map<String, Object> headers = new HashMap<>();
        headers.put("Authorization", "Bearer " + jwtToken);
        headers.put("Content-Type", "application/json");

        Response response = restAPIHelper.getAPIResponse(
                "POST", properties.readProperty("Xray_Import_Url"), headers, payload);
        restAPIHelper.verifyResponseCode(response.getStatusCode(), 200);

        String body = response.getBody() != null ? response.getBody().asString() : "";
        if (body.contains("\"error\"") || body.contains("\"errors\"")) {
            throw new IllegalStateException("Xray import returned an error: " + body);
        }

        restAPIHelper.log("Test statuses posted to execution key: " + testExecutionKey);
    }
}