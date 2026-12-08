package com.bosch.automation.selfhealing;

import com.bosch.automation.utilities.ApplicationProperties;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.json.JSONArray;
import org.json.JSONObject;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * LLM Repair Agent — sends the DOM snapshot + element description to an LLM API
 * (OpenAI / Azure OpenAI / any OpenAI-compatible endpoint) and gets back a
 * suggested CSS selector or XPath.
 *
 * This is invoked as a LAST RESORT after static fallbacks and context-based repair fail.
 * No MCP server needed — just a direct HTTP call to an LLM.
 *
 * Configuration (test.properties):
 *   Enable_LLM_Repair=true|false       — master toggle
 *   LLM_Api_Url=https://api.openai.com/v1/chat/completions
 *   LLM_Api_Key=sk-...                 — your API key
 *   LLM_Model=gpt-4o-mini              — model to use (cheapest: gpt-4o-mini)
 *
 * Flow:
 *   1. Receives the a11y snapshot already captured by SelfHealingLocator
 *   2. Builds a prompt: "suggest a locator for element X given this DOM"
 *   3. Calls LLM API → gets back a selector string
 *   4. Validates the selector finds exactly 1 visible element in Selenium
 *   5. Returns the healed By or null
 *
 * Token usage: ~1,000–2,000 tokens per call (~$0.0003 with gpt-4o-mini)
 */
public class LlmRepairAgent {

    private static final Logger log = LoggerFactory.getLogger(LlmRepairAgent.class);

    private static final String DEFAULT_API_URL = "https://api.openai.com/v1/chat/completions";
    private static final String DEFAULT_MODEL = "gpt-4o-mini";
    private static final int MAX_SNAPSHOT_CHARS = 4000;
    private static final int TIMEOUT_SECONDS = 15;

    /**
     * Attempts to repair a failed locator by calling an LLM API.
     *
     * @param driver          Selenium WebDriver (on the failed page)
     * @param failedLocator   The locator that failed
     * @param elementName     Human-readable element description (e.g. "Edit Button")
     * @param a11ySnapshotJson The accessibility snapshot JSON from SelfHealingLocator
     * @return A healed By locator, or null if LLM repair failed
     */
    public static By tryLlmRepair(WebDriver driver, By failedLocator, String elementName,
                                   String a11ySnapshotJson) {
        try {
            log.info("  🤖 LLM Repair Agent invoked for: {} [{}]", elementName, failedLocator);

            ApplicationProperties props = new ApplicationProperties();
            String apiUrl = getProperty(props, "LLM_Api_Url", DEFAULT_API_URL);
            String apiKey = getProperty(props, "LLM_Api_Key", "");
            String model = getProperty(props, "LLM_Model", DEFAULT_MODEL);

            if (apiKey.isEmpty()) {
                log.warn("  LLM_Api_Key not configured in test.properties — skipping LLM repair");
                return null;
            }

            String currentUrl = driver.getCurrentUrl();
            String pageTitle = driver.getTitle();

            // Build the prompt
            String prompt = buildPrompt(failedLocator, elementName, currentUrl, pageTitle, a11ySnapshotJson);

            // Call LLM API
            String suggestedLocator = callLlmApi(apiUrl, apiKey, model, prompt);

            if (suggestedLocator == null || suggestedLocator.isEmpty()) {
                log.info("  LLM returned no suggestion");
                return null;
            }

            log.info("  LLM suggested: {}", suggestedLocator);

            // Convert to By
            By healedBy = convertToBy(suggestedLocator);
            if (healedBy == null) {
                log.info("  Could not convert LLM suggestion to By: {}", suggestedLocator);
                return null;
            }

            // Validate: must find exactly 1 visible element
            List<WebElement> found = driver.findElements(healedBy);
            if (found.size() == 1 && found.get(0).isDisplayed()) {
                log.info("  ✅ LLM HEALED: {} → {}", failedLocator, healedBy);
                return healedBy;
            } else {
                log.info("  LLM suggestion found {} elements (need exactly 1), discarding", found.size());
                return null;
            }

        } catch (Exception e) {
            log.warn("  LLM repair error: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Builds the system + user prompt for the LLM.
     */
    private static String buildPrompt(By failedLocator, String elementName,
                                       String pageUrl, String pageTitle,
                                       String a11ySnapshotJson) {
        String snapshot = truncate(a11ySnapshotJson, MAX_SNAPSHOT_CHARS);
        return String.format(
                "You are a Selenium locator repair agent. A test tried to find an element but the locator failed.\n\n" +
                "Element description: %s\n" +
                "Failed locator: %s\n" +
                "Page URL: %s\n" +
                "Page title: %s\n\n" +
                "Below is an accessibility snapshot of visible elements on the page (JSON array). " +
                "Each object has: tag, id, testId (data-testid), aria (aria-label), role, text, placeholder, name, classes.\n\n" +
                "%s\n\n" +
                "Based on this snapshot, suggest the single best CSS selector (preferred) or XPath that would " +
                "uniquely identify the element described as \"%s\".\n\n" +
                "Rules:\n" +
                "- Prefer data-testid, then id, then aria-label, then role+text\n" +
                "- The selector MUST match exactly 1 element\n" +
                "- Return ONLY the selector string, no explanation, no quotes, no markdown",
                elementName, failedLocator.toString(), pageUrl, pageTitle,
                snapshot, elementName
        );
    }

    /**
     * Calls the LLM API (OpenAI-compatible) and returns the suggested locator string.
     */
    private static String callLlmApi(String apiUrl, String apiKey, String model, String prompt) {
        try {
            JSONObject requestBody = new JSONObject();
            requestBody.put("model", model);
            requestBody.put("max_tokens", 100);
            requestBody.put("temperature", 0.0);

            JSONArray messages = new JSONArray();
            messages.put(new JSONObject()
                    .put("role", "system")
                    .put("content", "You are a CSS/XPath selector expert. Return only the selector, nothing else."));
            messages.put(new JSONObject()
                    .put("role", "user")
                    .put("content", prompt));
            requestBody.put("messages", messages);

            Response response = RestAssured.given()
                    .baseUri(extractBaseUri(apiUrl))
                    .basePath(extractPath(apiUrl))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .body(requestBody.toString())
                    .when()
                    .post();

            if (response.getStatusCode() != 200) {
                log.warn("  LLM API returned status {}: {}", response.getStatusCode(),
                        truncate(response.getBody().asString(), 200));
                return null;
            }

            // Parse response
            JSONObject json = new JSONObject(response.getBody().asString());
            JSONArray choices = json.optJSONArray("choices");
            if (choices != null && choices.length() > 0) {
                String content = choices.getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content")
                        .trim();

                // Clean up: remove markdown backticks if present
                content = content.replaceAll("^```[a-z]*\\s*", "").replaceAll("\\s*```$", "").trim();
                // Remove surrounding quotes
                if ((content.startsWith("\"") && content.endsWith("\"")) ||
                    (content.startsWith("'") && content.endsWith("'"))) {
                    content = content.substring(1, content.length() - 1);
                }

                log.debug("  LLM raw response: {}", content);
                return content;
            }

            return null;
        } catch (Exception e) {
            log.warn("  LLM API call failed: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Converts a locator string to a Selenium By object.
     */
    private static By convertToBy(String locatorStr) {
        try {
            locatorStr = locatorStr.trim();
            if (locatorStr.startsWith("//") || locatorStr.startsWith("(//")) {
                return By.xpath(locatorStr);
            } else if (locatorStr.startsWith("#") && !locatorStr.contains(" ") && !locatorStr.contains("[")) {
                return By.id(locatorStr.substring(1));
            } else if (locatorStr.contains("[") || locatorStr.contains(".") ||
                       locatorStr.contains(">") || locatorStr.contains("#")) {
                return By.cssSelector(locatorStr);
            } else {
                return By.cssSelector(locatorStr);
            }
        } catch (Exception e) {
            log.debug("Failed to convert '{}' to By: {}", locatorStr, e.getMessage());
            return null;
        }
    }

    // ==================== Utility ====================

    private static String getProperty(ApplicationProperties props, String key, String defaultValue) {
        try {
            String val = props.readProperty(key);
            return (val != null && !val.isEmpty()) ? val : defaultValue;
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) return "[]";
        if (s.length() <= maxLen) return s;
        return s.substring(0, maxLen) + "...truncated]";
    }

    /**
     * Extracts base URI from a full URL. e.g. "https://api.openai.com/v1/chat/completions" → "https://api.openai.com"
     */
    private static String extractBaseUri(String url) {
        try {
            java.net.URL u = new java.net.URL(url);
            return u.getProtocol() + "://" + u.getHost() + (u.getPort() > 0 ? ":" + u.getPort() : "");
        } catch (Exception e) {
            return url;
        }
    }

    /**
     * Extracts path from a full URL. e.g. "https://api.openai.com/v1/chat/completions" → "/v1/chat/completions"
     */
    private static String extractPath(String url) {
        try {
            return new java.net.URL(url).getPath();
        } catch (Exception e) {
            return "/v1/chat/completions";
        }
    }
}

