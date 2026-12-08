package com.bosch.automation.selfhealing.repository;

import com.bosch.automation.utilities.ApplicationProperties;
import org.json.JSONObject;
import org.openqa.selenium.By;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Iterator;

/**
 * Locator Repository — persists healed locators so they're used in future runs.
 *
 * Two modes (configured via Self_Healing_Auto_Correct in test.properties):
 *   - "auto"     → healed locators are saved to locator-overrides.json immediately
 *   - "approval" → healed locators are saved to healing-suggestions.json for manual review
 *
 * On every findElement/click/waitForVisible call, DriverActions checks this repository
 * FIRST for an override before using the coded locator.
 *
 * File structure (locator-overrides.json):
 * {
 *   "Edit Button||By.cssSelector: [data-testid='homepage-edit-btn']": {
 *     "healed": "By.cssSelector: [data-testid='homepage-edit-button']",
 *     "healedAt": "2026-07-28 14:30:00",
 *     "healCount": 3,
 *     "page": "https://go-sandbox.on.mtu-go.com/homepage"
 *   }
 * }
 */
public class LocatorRepository {

    private static final Logger log = LoggerFactory.getLogger(LocatorRepository.class);
    private static final String OVERRIDES_FILE = "src/main/resources/locators/locator-overrides.json";
    private static final String SUGGESTIONS_FILE = "Reports/healing-suggestions.json";

    private static JSONObject overridesCache = null;
    private static boolean loaded = false;

    /**
     * Gets the override locator for a given element, if one exists.
     * Called BEFORE attempting the original locator.
     *
     * @param elementName    Human-readable element name
     * @param originalLocator The coded By locator
     * @return The healed By override, or null if no override exists
     */
    public static By getOverride(String elementName, By originalLocator) {
        if (!isAutoCorrectEnabled()) return null;

        loadOverrides();
        if (overridesCache == null || overridesCache.isEmpty()) return null;

        String key = buildKey(elementName, originalLocator);
        if (overridesCache.has(key)) {
            JSONObject entry = overridesCache.getJSONObject(key);
            String healedStr = entry.optString("healed", "");
            if (!healedStr.isEmpty()) {
                By healed = convertStringToBy(healedStr);
                if (healed != null) {
                    log.debug("Using override for '{}': {}", elementName, healedStr);
                    return healed;
                }
            }
        }
        return null;
    }

    /**
     * Saves a healed locator. Depending on mode:
     *   - "auto" → saves directly to locator-overrides.json (used next run)
     *   - "approval" → saves to healing-suggestions.json (for manual review)
     */
    public static void saveHealedLocator(String elementName, By originalLocator,
                                          By healedLocator, String pageUrl) {
        String mode = getAutoCorrectMode();
        if ("auto".equalsIgnoreCase(mode)) {
            saveToOverrides(elementName, originalLocator, healedLocator, pageUrl);
        } else if ("approval".equalsIgnoreCase(mode)) {
            saveToSuggestions(elementName, originalLocator, healedLocator, pageUrl);
        }
        // If mode is "off" or anything else, don't persist
    }

    /**
     * Accepts all pending suggestions — moves them from suggestions to overrides.
     * Call this manually or from a Maven exec goal.
     */
    public static int acceptAllSuggestions() {
        try {
            Path suggestionsPath = Paths.get(SUGGESTIONS_FILE);
            if (!Files.exists(suggestionsPath)) return 0;

            String content = new String(Files.readAllBytes(suggestionsPath));
            JSONObject suggestions = new JSONObject(content);

            loadOverrides();
            if (overridesCache == null) overridesCache = new JSONObject();

            int count = 0;
            Iterator<String> keys = suggestions.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                overridesCache.put(key, suggestions.getJSONObject(key));
                count++;
            }

            // Save overrides
            writeJsonFile(Paths.get(OVERRIDES_FILE), overridesCache);

            // Clear suggestions
            Files.delete(suggestionsPath);

            log.info("✅ Accepted {} healing suggestions into overrides", count);
            return count;
        } catch (Exception e) {
            log.error("Failed to accept suggestions: {}", e.getMessage());
            return 0;
        }
    }

    /**
     * Clears all overrides (reset to original coded locators).
     */
    public static void clearOverrides() {
        try {
            Path path = Paths.get(OVERRIDES_FILE);
            if (Files.exists(path)) {
                Files.delete(path);
            }
            overridesCache = null;
            loaded = false;
            log.info("Cleared all locator overrides");
        } catch (Exception e) {
            log.error("Failed to clear overrides: {}", e.getMessage());
        }
    }

    /**
     * Returns the number of active overrides.
     */
    public static int getOverrideCount() {
        loadOverrides();
        return overridesCache != null ? overridesCache.length() : 0;
    }

    /**
     * Returns the number of pending suggestions.
     */
    public static int getSuggestionCount() {
        try {
            Path path = Paths.get(SUGGESTIONS_FILE);
            if (!Files.exists(path)) return 0;
            JSONObject suggestions = new JSONObject(new String(Files.readAllBytes(path)));
            return suggestions.length();
        } catch (Exception e) {
            return 0;
        }
    }

    // ==================== Private Methods ====================

    private static void saveToOverrides(String elementName, By originalLocator,
                                         By healedLocator, String pageUrl) {
        try {
            loadOverrides();
            if (overridesCache == null) overridesCache = new JSONObject();

            String key = buildKey(elementName, originalLocator);
            JSONObject entry = new JSONObject();
            entry.put("healed", healedLocator.toString());
            entry.put("healedAt", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
            entry.put("page", pageUrl != null ? pageUrl : "");
            entry.put("original", originalLocator.toString());

            // Increment heal count
            if (overridesCache.has(key)) {
                int count = overridesCache.getJSONObject(key).optInt("healCount", 0);
                entry.put("healCount", count + 1);
            } else {
                entry.put("healCount", 1);
            }

            overridesCache.put(key, entry);
            writeJsonFile(Paths.get(OVERRIDES_FILE), overridesCache);

            log.info("💾 Auto-saved override: '{}' → {}", elementName, healedLocator);
        } catch (Exception e) {
            log.warn("Failed to save override: {}", e.getMessage());
        }
    }

    private static void saveToSuggestions(String elementName, By originalLocator,
                                           By healedLocator, String pageUrl) {
        try {
            Path path = Paths.get(SUGGESTIONS_FILE);
            Files.createDirectories(path.getParent());

            JSONObject suggestions;
            if (Files.exists(path)) {
                suggestions = new JSONObject(new String(Files.readAllBytes(path)));
            } else {
                suggestions = new JSONObject();
            }

            String key = buildKey(elementName, originalLocator);
            JSONObject entry = new JSONObject();
            entry.put("healed", healedLocator.toString());
            entry.put("original", originalLocator.toString());
            entry.put("elementName", elementName);
            entry.put("suggestedAt", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
            entry.put("page", pageUrl != null ? pageUrl : "");
            entry.put("status", "pending");

            suggestions.put(key, entry);
            writeJsonFile(path, suggestions);

            log.info("📋 Saved suggestion for approval: '{}' → {}", elementName, healedLocator);
        } catch (Exception e) {
            log.warn("Failed to save suggestion: {}", e.getMessage());
        }
    }

    private static void loadOverrides() {
        if (loaded) return;
        try {
            Path path = Paths.get(OVERRIDES_FILE);
            if (Files.exists(path)) {
                String content = new String(Files.readAllBytes(path));
                overridesCache = new JSONObject(content);
            } else {
                overridesCache = new JSONObject();
            }
            loaded = true;
        } catch (Exception e) {
            log.warn("Failed to load overrides: {}", e.getMessage());
            overridesCache = new JSONObject();
            loaded = true;
        }
    }

    private static void writeJsonFile(Path path, JSONObject json) throws IOException {
        Files.createDirectories(path.getParent());
        Files.write(path, json.toString(2).getBytes(),
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    private static String buildKey(String elementName, By locator) {
        return (elementName != null ? elementName : "unknown") + "||" + locator.toString();
    }

    private static boolean isAutoCorrectEnabled() {
        String mode = getAutoCorrectMode();
        return "auto".equalsIgnoreCase(mode) || "approval".equalsIgnoreCase(mode);
    }

    private static String getAutoCorrectMode() {
        try {
            ApplicationProperties props = new ApplicationProperties();
            return props.readProperty("Self_Healing_Auto_Correct");
        } catch (Exception e) {
            return "off";
        }
    }

    /**
     * Converts a By.toString() representation back to a By object.
     * e.g., "By.cssSelector: [data-testid='edit-btn']" → By.cssSelector("[data-testid='edit-btn']")
     */
    private static By convertStringToBy(String byString) {
        try {
            if (byString.startsWith("By.cssSelector:")) {
                return By.cssSelector(byString.substring("By.cssSelector:".length()).trim());
            } else if (byString.startsWith("By.xpath:")) {
                return By.xpath(byString.substring("By.xpath:".length()).trim());
            } else if (byString.startsWith("By.id:")) {
                return By.id(byString.substring("By.id:".length()).trim());
            } else if (byString.startsWith("By.name:")) {
                return By.name(byString.substring("By.name:".length()).trim());
            } else if (byString.startsWith("By.className:")) {
                return By.className(byString.substring("By.className:".length()).trim());
            }
        } catch (Exception e) {
            log.debug("Failed to convert '{}' to By: {}", byString, e.getMessage());
        }
        return null;
    }

    /**
     * Reloads overrides from disk (call if file was externally modified).
     */
    public static void reload() {
        loaded = false;
        overridesCache = null;
        loadOverrides();
    }
}

