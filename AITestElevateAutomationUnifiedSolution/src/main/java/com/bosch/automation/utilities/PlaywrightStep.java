package com.bosch.automation.utilities;

/**
 * One parsed Excel step.
 *
 * testDataRef:
 *
 *   true  -> the Excel cell contained an example marker such as
 *            &lt;Post Code&gt;, so the value must be resolved at runtime
 *            through TestData.get(testCaseId, 'postCode')
 *
 *   false -> the Excel cell contained a literal value which is
 *            inlined directly into the generated TypeScript
 */
public class PlaywrightStep {

    private String action;
    private String field;
    private String value;

    /**
     * True when the Excel value was written as &lt;Example&gt;.
     */
    private boolean testDataRef;

    public PlaywrightStep(
            String action,
            String field,
            String value) {

        this(action, field, value, false);
    }

    public PlaywrightStep(
            String action,
            String field,
            String value,
            boolean testDataRef) {

        this.action = action;
        this.field = field;
        this.value = value;
        this.testDataRef = testDataRef;
    }

    public String getAction() {
        return action;
    }

    public String getField() {
        return field;
    }

    public String getValue() {
        return value;
    }

    public boolean isTestDataRef() {
        return testDataRef;
    }

    public void setTestDataRef(boolean testDataRef) {
        this.testDataRef = testDataRef;
    }

    @Override
    public String toString() {

        return "PlaywrightStep{" +
                "action='" + action + '\'' +
                ", field='" + field + '\'' +
                ", value='" + value + '\'' +
                ", testDataRef=" + testDataRef +
                '}';
    }
}