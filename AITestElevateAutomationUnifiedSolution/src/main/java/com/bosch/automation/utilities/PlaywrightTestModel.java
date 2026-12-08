package com.bosch.automation.utilities;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PlaywrightTestModel {

    private String testCaseId;
    private String description;

    private List<PlaywrightStep> actualSteps = new ArrayList<>();
    private List<PlaywrightStep> expectedSteps = new ArrayList<>();

    /**
     * Full scenario flow in Excel row order.
     *
     * For every row the ACTUAL steps are added first, immediately
     * followed by the EXPECTED steps of that same row, so generated
     * tests verify right where the Excel says they should.
     */
    private List<PlaywrightStep> steps = new ArrayList<>();

    private Map<String, String> testData = new LinkedHashMap<>();

    public PlaywrightTestModel() {
    }

    public PlaywrightTestModel(String testCaseId, String description) {
        this.testCaseId = testCaseId;
        this.description = description;
    }

    public String getTestCaseId() {
        return testCaseId;
    }

    public void setTestCaseId(String testCaseId) {
        this.testCaseId = testCaseId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<PlaywrightStep> getActualSteps() {
        return actualSteps;
    }

    public void setActualSteps(List<PlaywrightStep> actualSteps) {
        this.actualSteps = actualSteps;
    }

    public List<PlaywrightStep> getExpectedSteps() {
        return expectedSteps;
    }

    public void setExpectedSteps(List<PlaywrightStep> expectedSteps) {
        this.expectedSteps = expectedSteps;
    }

    /**
     * Scenario flow in Excel row order (actual + expected interleaved).
     */
    public List<PlaywrightStep> getSteps() {
        return steps;
    }

    public void setSteps(List<PlaywrightStep> steps) {
        this.steps = steps;
    }

    public Map<String, String> getTestData() {
        return testData;
    }

    public void setTestData(Map<String, String> testData) {
        this.testData = testData;
    }

    public void addActualStep(PlaywrightStep step) {
        if (step != null) {
            actualSteps.add(step);
            steps.add(step);
        }
    }

    public void addExpectedStep(PlaywrightStep step) {
        if (step != null) {
            expectedSteps.add(step);
            steps.add(step);
        }
    }

    public void addTestData(String key, String value) {
        testData.put(key, value);
    }

    @Override
    public String toString() {

        return "\n========================================" +
                "\nTest Case: " + testCaseId +
                "\nDescription: " + description +

                "\n\nTEST DATA:" +
                "\n" + formatTestData() +

                "\n\nACTUAL:" +
                "\n" + actualSteps +

                "\n\nEXPECTED:" +
                "\n" + expectedSteps +
                "\n";
    }

    private String formatTestData() {

        if (testData.isEmpty()) {
            return "No test data";
        }

        StringBuilder result = new StringBuilder();

        for (Map.Entry<String, String> entry : testData.entrySet()) {
            result.append(entry.getKey())
                    .append(" = ")
                    .append(entry.getValue())
                    .append("\n");
        }

        return result.toString().trim();
    }
}