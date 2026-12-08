package com.bosch.automation.manager;

import com.bosch.automation.selfhealing.HealIntent;
import com.bosch.automation.selfhealing.engine.LocalRepairEngine;
import com.bosch.automation.selfhealing.engine.RepairEngine;
import com.bosch.automation.selfhealing.model.DomElement;
import com.bosch.automation.selfhealing.model.LocatorInfo;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;

import java.util.List;

public class RepairManager {

    private final RepairEngine localRepairEngine =
            new LocalRepairEngine();

    public By repair(
            WebDriver driver,
            LocatorInfo locatorInfo,
            String elementName,
            List<DomElement> snapshot) {

        return repair(driver, locatorInfo, elementName, snapshot, HealIntent.FIND);
    }

    public By repair(
            WebDriver driver,
            LocatorInfo locatorInfo,
            String elementName,
            List<DomElement> snapshot,
            HealIntent intent) {

        return localRepairEngine.repair(
                driver,
                locatorInfo,
                elementName,
                snapshot,
                intent);
    }

}