package com.bosch.automation.selfhealing.model;

public class LocatorInfo {

    private String cssSelector = "";
    private String xpath = "";
    private String id = "";
    private String dataTestId = "";
    private String ariaLabel = "";
    private String placeholder = "";
    private String text = "";

    public String getCssSelector() {
        return cssSelector;
    }

    public void setCssSelector(String cssSelector) {
        this.cssSelector = cssSelector;
    }

    public String getXpath() {
        return xpath;
    }

    public void setXpath(String xpath) {
        this.xpath = xpath;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDataTestId() {
        return dataTestId;
    }

    public void setDataTestId(String dataTestId) {
        this.dataTestId = dataTestId;
    }

    public String getAriaLabel() {
        return ariaLabel;
    }

    public void setAriaLabel(String ariaLabel) {
        this.ariaLabel = ariaLabel;
    }

    public String getPlaceholder() {
        return placeholder;
    }

    public void setPlaceholder(String placeholder) {
        this.placeholder = placeholder;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    @Override
    public String toString() {

        return "LocatorInfo{" +
                "id='" + id + '\'' +
                ", dataTestId='" + dataTestId + '\'' +
                ", ariaLabel='" + ariaLabel + '\'' +
                ", placeholder='" + placeholder + '\'' +
                ", text='" + text + '\'' +
                '}';
    }
}