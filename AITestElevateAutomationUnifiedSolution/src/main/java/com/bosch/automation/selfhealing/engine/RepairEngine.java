package com.bosch.automation.selfhealing.engine;

import com.bosch.automation.selfhealing.HealIntent;
import com.bosch.automation.selfhealing.model.DomElement;
import com.bosch.automation.selfhealing.model.LocatorInfo;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

import java.util.List;

public interface RepairEngine {

    By repair(
            WebDriver driver,
            LocatorInfo locatorInfo,
            String elementName,
            List<DomElement> snapshot);

    /**
     * Intent-aware repair. Engines that understand the attempted interaction can
     * reject structurally impossible candidates (e.g. proposing a read-only
     * product-code label for a step that must type into a post-code input).
     */
    default By repair(
            WebDriver driver,
            LocatorInfo locatorInfo,
            String elementName,
            List<DomElement> snapshot,
            HealIntent intent) {

        return repair(driver, locatorInfo, elementName, snapshot);
    }
}