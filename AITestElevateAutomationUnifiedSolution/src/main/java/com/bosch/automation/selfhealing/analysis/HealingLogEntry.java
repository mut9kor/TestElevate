package com.bosch.automation.selfhealing.analysis;

import org.json.JSONObject;

/**
 * A single parsed line from healing-log.json or healing-failed-log.json.
 */
public class HealingLogEntry {
    public String runId;
    public String browser;
    public String scenario;
    public String feature;
    public String timestamp;
    public String element;
    public String failed;
    public String healed;
    public String page;
    public String healingReason;
    public String screenshot;
    public boolean isFailedHeal; // true if sourced from healing-failed-log.json

    public static HealingLogEntry fromJson(JSONObject o, boolean isFailedHeal) {
        HealingLogEntry e = new HealingLogEntry();
        e.runId = o.optString("runId", null);
        e.browser = o.optString("browser", null);
        e.scenario = o.optString("scenario", null);
        e.feature = o.optString("feature", null);
        e.timestamp = o.optString("timestamp", null);
        e.element = o.optString("element", null);
        e.failed = o.optString("failed", null);
        e.healed = o.optString("healed", null);
        e.page = o.optString("page", null);
        e.healingReason = o.optString("healingReason", null);
        e.screenshot = o.optString("screenshot", null);
        e.isFailedHeal = isFailedHeal;
        return e;
    }

    /** True if this entry has enough structured context to skip timestamp-window matching. */
    public boolean hasRunId() {
        return runId != null && !runId.isEmpty();
    }
}
