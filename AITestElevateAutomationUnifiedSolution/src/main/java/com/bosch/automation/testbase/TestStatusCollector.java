package com.bosch.automation.testbase;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks test pass/fail status for Xray reporting.
 *
 * Design:
 *   - Each scenario thread holds a {@code TestStatusCollector} instance via a ThreadLocal in
 *     {@link ScenarioContext}. Calling {@code addTestStatus} on that instance both stores the
 *     status locally and forwards it to the static {@link SharedTestStatusCollector#INSTANCE},
 *     which is the single source of truth read by the suite listener (XrayResultReporter).
 */
public class TestStatusCollector {

    private final Map<String, String> localStatuses = new ConcurrentHashMap<>();

    public void addTestStatus(String testKey, String status) {
        localStatuses.put(testKey, status);
        SharedTestStatusCollector.INSTANCE.addTestStatus(testKey, status);
    }

    public void addTestStatus(String testKey, String status, String browser) {
        localStatuses.put(testKey, status);
        SharedTestStatusCollector.INSTANCE.addTestStatus(testKey, status, browser);
    }

    public Map<String, String> getTestStatuses() {
        return Collections.unmodifiableMap(localStatuses);
    }

    // -------------------------------------------------------------------------

    /**
     * Static singleton visible to all threads — read by the suite listener after all scenarios finish.
     * Supports per-browser bucketing for cross-browser parallel runs.
     */
    public static class SharedTestStatusCollector {

        public static final SharedTestStatusCollector INSTANCE = new SharedTestStatusCollector();

        /** Flat map of all statuses across all browsers. */
        private final Map<String, String> statuses = new ConcurrentHashMap<>();

        /** Per-browser buckets: browser → (testKey → status). */
        private final Map<String, Map<String, String>> browserStatuses = new ConcurrentHashMap<>();

        public void addTestStatus(String key, String status) {
            statuses.put(key, status);
        }

        public void addTestStatus(String key, String status, String browser) {
            statuses.put(key, status);
            if (browser != null && !browser.isEmpty()) {
                browserStatuses
                        .computeIfAbsent(browser.toLowerCase(), b -> new ConcurrentHashMap<>())
                        .put(key, status);
            }
        }

        public Map<String, String> getTestStatuses() {
            return statuses;
        }

        /** Returns all per-browser status maps (browser → testKey → status). */
        public Map<String, Map<String, String>> getAllBrowserStatuses() {
            return browserStatuses;
        }
    }
}
