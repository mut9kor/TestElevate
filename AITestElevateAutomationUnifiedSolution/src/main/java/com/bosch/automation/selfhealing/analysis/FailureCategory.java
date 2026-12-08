package com.bosch.automation.selfhealing.analysis;

/**
 * Classification assigned to each failed Cucumber step by {@link FailureAnalyzer}.
 */
public enum FailureCategory {
    /** Step failed but was healed and ultimately passed — no action needed. */
    HEALED_TRANSIENT,
    /** Healing was attempted (matching healing-failed-log.json) but no fallback locator was found. */
    HEALING_FAILED,
    /** Heal occurred/was attempted while the page-context check failed — navigation bug, not a locator bug. */
    PAGE_MISMATCH,
    /** No healing attempt correlates with this failure at all — genuine bug or environment issue. */
    UNHANDLED_FAILURE
}
