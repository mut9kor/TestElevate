package com.bosch.automation.selfhealing.analysis;

/**
 * A single failed/undefined/ambiguous step parsed out of a Cucumber JSON report
 * (target/cucumber-reports/web-{browser}.json).
 */
public class FailedStep {
    public String browser;
    public String feature;
    public String scenario;
    public String stepName;
    public String status;
    public String errorMessage;
    public String startTimestamp; // scenario-level start_timestamp, ISO-8601 if present

    @Override
    public String toString() {
        return "FailedStep{" + browser + "/" + feature + "/" + scenario + " :: " + stepName + " -> " + status + "}";
    }
}
