package com.bosch.automation.selfhealing.model;

import org.openqa.selenium.By;

public class RepairRequest {

    private By failedLocator;
    private String elementName;
    private String currentUrl;
    private String pageTitle;
    private String browser;
    private String framework;
    private String domSnapshot;

    public RepairRequest() {
    }

    public By getFailedLocator() {
        return failedLocator;
    }

    public void setFailedLocator(By failedLocator) {
        this.failedLocator = failedLocator;
    }

    public String getElementName() {
        return elementName;
    }

    public void setElementName(String elementName) {
        this.elementName = elementName;
    }

    public String getCurrentUrl() {
        return currentUrl;
    }

    public void setCurrentUrl(String currentUrl) {
        this.currentUrl = currentUrl;
    }

    public String getPageTitle() {
        return pageTitle;
    }

    public void setPageTitle(String pageTitle) {
        this.pageTitle = pageTitle;
    }

    public String getBrowser() {
        return browser;
    }

    public void setBrowser(String browser) {
        this.browser = browser;
    }

    public String getFramework() {
        return framework;
    }

    public void setFramework(String framework) {
        this.framework = framework;
    }

    public String getDomSnapshot() {
        return domSnapshot;
    }

    public void setDomSnapshot(String domSnapshot) {
        this.domSnapshot = domSnapshot;
    }
}