package com.bosch.automation.testbase;

import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.aventstack.extentreports.markuputils.ExtentColor;
import com.aventstack.extentreports.markuputils.MarkupHelper;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import com.bosch.automation.utilities.ApplicationProperties;
import io.appium.java_client.AppiumBy;
import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.remote.SupportsContextSwitching;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openqa.selenium.*;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.Point;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.interactions.Pause;
import org.openqa.selenium.interactions.PointerInput;
import org.openqa.selenium.interactions.Sequence;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testng.Assert;

import java.io.*;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.*;
import java.util.stream.Collectors;

//import static freemarker.template.utility.Collections12.singletonList;
import com.bosch.automation.selfhealing.HealCandidateValidator;
import com.bosch.automation.selfhealing.HealIntent;
import com.bosch.automation.selfhealing.SelfHealingLocator;
import com.bosch.automation.selfhealing.logger.HealingLogger;
import com.bosch.automation.selfhealing.repository.LocatorRepository;

import static com.bosch.automation.selfhealing.SelfHealingLocator.attemptAutoFix;
import static com.bosch.automation.selfhealing.SelfHealingLocator.healedLocatorCache;
import static java.time.Duration.ofMillis;
import static org.openqa.selenium.interactions.PointerInput.Kind.TOUCH;

/** Actions to interact with web pages **/
@Slf4j
public class DriverActions{
    //region initializations
    public WebDriver driver;
    public ExtentTest logger;
    public ColumnNames columnNames;
    public PropertyNames propertyNames;
    public static ApplicationProperties properties = new ApplicationProperties();
    public static final Logger loggerSLF = LoggerFactory.getLogger(DriverActions.class);
    //endregion
    public DriverActions(WebDriver driver, ExtentTest logger)
    {
        this.driver=driver;
        this.logger=logger;
        propertyNames = new PropertyNames();
        properties= new ApplicationProperties();
    }
//region Driver Actions
    /**
     * Checks if self-healing is enabled via test.properties.
     */
    private boolean isSelfHealingEnabled() {
        try {
            String enabled = properties.readProperty("Enable_Self_Healing");
            return "true".equalsIgnoreCase(enabled);
        } catch (Exception e) {
            return false;
        }
    }
    public void highlightElement(By by,int timeToWaitInSeconds)
    {
        WebElement element;
        WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
        element = wait.until(ExpectedConditions.elementToBeClickable(by));
        String originalStyle = element.getAttribute("style");
        JavascriptExecutor js = (JavascriptExecutor) driver;
        ((JavascriptExecutor)driver).executeScript("arguments[0].style.border='3px solid red'", element);
        hardWait(1000);
        js.executeScript("arguments[0].setAttribute('style', arguments[1]);", element, originalStyle);
    }
    public void highlightElement(WebElement element,int timeToWaitInSeconds)
    {
        WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
        wait.until(ExpectedConditions.elementToBeClickable(element));
        String originalStyle = element.getAttribute("style");
        JavascriptExecutor js = (JavascriptExecutor) driver;
        ((JavascriptExecutor)driver).executeScript("arguments[0].style.border='3px solid red'", element);
        hardWait(1000);
        js.executeScript("arguments[0].setAttribute('style', arguments[1]);", element, originalStyle);
    }


    public void click(WebElement element,String elementName){
        try{
            element.click();
            log("Clicked element : "+elementName);
        }catch (Exception e) {
            log("Element not found after wait time with Exception "+ e.getMessage());
            Assert.fail("Element not found "+e.getMessage());
        }
    }
    public void click(By elementToClick,String elementName, int timeToWaitInSeconds){
//        // Check for override from LocatorRepository first
//        By overrideLocator = LocatorRepository.getOverride(elementName, elementToClick);
//        By locatorToUse = overrideLocator != null ? overrideLocator : elementToClick;
        elementToClick = SelfHealingLocator.getResolvedLocator(elementToClick);
        WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
        try
        {
            List<WebElement> elements = driver.findElements(elementToClick);
            if(elements.size()>1) {
                var test= returnDisplayedLocatorFromMultiple(driver, elements);
                highlightElement(test,5);
                wait.until(ExpectedConditions.elementToBeClickable(test)).click();
                hardWait(1000);
            }
            else {
                highlightElement(elementToClick,5);
                wait.until(ExpectedConditions.elementToBeClickable(elementToClick)).click();
                hardWait(1000);
            }
            log("Clicked element : "+elementName + "xpath "+elementToClick);
            markPageInteractionSucceeded();
        }
        catch (Exception e)
        {
            // Page-mismatch guard: if the browser navigated away from the last verified page
            // (e.g. manual back-button, unexpected redirect), the element genuinely isn't here —
            // this is a navigation bug, not a broken locator. Skip the normal heal-attempt path
            // and log it distinctly so it's triaged under Page-Mismatch, not Healing-Failed.
            if (reportPageMismatchIfNavigatedAway(elementToClick, elementName, e, timeToWaitInSeconds)) {
                return;
            }
            // Self-healing: try to repair the locator before failing
            if (isSelfHealingEnabled()) {

                By originalLocator = elementToClick;
                By healed = SelfHealingLocator.tryHeal(driver, elementToClick, elementName, logger, HealIntent.CLICK);
                if (healed != null) {
                    // The healed locator must be USED — not just reported. Resolve it to a
                    // single, visible, clickable element first so we never "heal" onto an
                    // element that cannot be acted upon.
                    WebElement healedElement =
                            HealCandidateValidator.resolveUsableElement(driver, healed, HealIntent.CLICK);

                    if (healedElement == null) {
                        SelfHealingLocator.rejectHeal(originalLocator, elementName,
                                "candidate is not a clickable, uniquely-visible element", logger);
                    } else {
                        try {
                            clickResilient(healedElement, healed);
                            log("⚡ Clicked element (self-healed): " + elementName + " using " + healed);
                            commitHeal(originalLocator, healed, elementName);
                            hardWait(1000);
                            return;
                        } catch (Exception healEx) {
                            log("Healing exception: " + healEx.getMessage());
                            SelfHealingLocator.rejectHeal(originalLocator, elementName,
                                    "click failed: " + healEx.getMessage(), logger);
                        }
                    }
                }
                HealingLogger.logHealingFailed(logger, elementToClick, elementName);
            }
            log("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ e.getMessage());
            Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitInSeconds +"Exception "+e.getMessage());
        }
    }
    public WebElement findElementReturnElement( By elementToFind,int timeToWaitInSeconds,String elementName){
        WebElement element=null;
        //        // Check for override from LocatorRepository first
//        By overrideLocator = LocatorRepository.getOverride(elementName, elementToClick);
//        By locatorToUse = overrideLocator != null ? overrideLocator : elementToClick;
        elementToFind = SelfHealingLocator.getResolvedLocator(elementToFind);
        WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
        try {
            List<WebElement> elements = driver.findElements(elementToFind);
            if(elements.size()>1) {
                var test= returnDisplayedLocatorFromMultiple(driver, elements);
                highlightElement(test,5);
                hardWait(1000);
            }
            else {
                wait.until(ExpectedConditions.visibilityOfElementLocated(elementToFind));
                highlightElement(elementToFind,5);
                hardWait(1000);
            }
             log("Found element "+elementName+" xpath"+elementToFind);
             markPageInteractionSucceeded();
        } catch (Exception e) {
            // Page-mismatch guard: if the browser navigated away from the last verified page
            // (e.g. manual back-button, unexpected redirect), the element genuinely isn't here —
            // this is a navigation bug, not a broken locator. Skip the normal heal-attempt path
            // and log it distinctly so it's triaged under Page-Mismatch, not Healing-Failed.
            if (reportPageMismatchIfNavigatedAway(elementToFind, elementName, e, timeToWaitInSeconds)) {
                return null;
            }
            // Self-healing: try to repair the locator before failing
            if (isSelfHealingEnabled()) {
                By originalLocator = elementToFind;
                By healed = SelfHealingLocator.tryHeal(driver, elementToFind, elementName, logger, HealIntent.FIND);
                if (healed != null) {
                    WebElement healedElement =
                            HealCandidateValidator.resolveUsableElement(driver, healed, HealIntent.FIND);

                    if (healedElement == null) {
                        SelfHealingLocator.rejectHeal(originalLocator, elementName,
                                "candidate is not a uniquely-visible element", logger);
                    } else {
                        log("⚡ Found element (self-healed): " + elementName + " using " + healed);
                        commitHeal(originalLocator, healed, elementName);
                        return healedElement;
                    }
                }
                HealingLogger.logHealingFailed(logger, elementToFind, elementName);
            }
            log("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ e.getMessage());
            Assert.fail("Element not found with xpath "+elementToFind + "after wait time "+timeToWaitInSeconds +"Exception "+e.getMessage());
        }
        return element;
    }

    public void waitForElementToBeVisible( By elementToFind,int timeToWaitInSeconds,String elementName){
        //        // Check for override from LocatorRepository first
//        By overrideLocator = LocatorRepository.getOverride(elementName, elementToClick);
//        By locatorToUse = overrideLocator != null ? overrideLocator : elementToClick;
        elementToFind = SelfHealingLocator.getResolvedLocator(elementToFind);
        WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
        try {
            List<WebElement> elements = driver.findElements(elementToFind);
            if(elements.size()>1) {
               var test= returnDisplayedLocatorFromMultiple(driver, elements);
                highlightElement(test,5);
                hardWait(1000);
            }
            else {
                wait.until(ExpectedConditions.visibilityOfElementLocated(elementToFind));
                highlightElement(elementToFind,5);
                hardWait(1000);
            }
            log("Found element "+elementName);
            markPageInteractionSucceeded();
        } catch (Exception e) {
            // Page-mismatch guard: if the browser navigated away from the last verified page
            // (e.g. manual back-button, unexpected redirect), the element genuinely isn't here —
            // this is a navigation bug, not a broken locator. Skip the normal heal-attempt path
            // and log it distinctly so it's triaged under Page-Mismatch, not Healing-Failed.
            if (reportPageMismatchIfNavigatedAway(elementToFind, elementName, e, timeToWaitInSeconds)) {
                return;
            }
            // Self-healing: try to repair the locator before failing
            if (isSelfHealingEnabled()) {
                By originalLocator = elementToFind;
                By healed = SelfHealingLocator.tryHeal(driver, elementToFind, elementName, logger, HealIntent.FIND);

                if (healed != null) {
                    WebElement healedElement =
                            HealCandidateValidator.resolveUsableElement(driver, healed, HealIntent.FIND);

                    if (healedElement == null) {
                        SelfHealingLocator.rejectHeal(originalLocator, elementName,
                                "candidate is not a uniquely-visible element", logger);
                    } else {
                        log("⚡ Found element (self-healed): " + elementName + " using " + healed);
                        commitHeal(originalLocator, healed, elementName);
                        return;
                    }
                }
                HealingLogger.logHealingFailed(logger, elementToFind, elementName);
            }
            log("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ e);
            Assert.fail("Element not found "+elementName + "after wait time "+timeToWaitInSeconds);
        }
    }

    public void enterText(By byElement, Object text,int timeToWaitInSeconds,String elementName)
    {
        //        // Check for override from LocatorRepository first
//        By overrideLocator = LocatorRepository.getOverride(elementName, elementToClick);
//        By locatorToUse = overrideLocator != null ? overrideLocator : elementToClick;

        byElement = SelfHealingLocator.getResolvedLocator(byElement);
        WebElement element;
        WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));

        try {
            element = wait.until(ExpectedConditions.elementToBeClickable(byElement));
//            highlightElement(byElement,timeToWaitInSeconds);
//            hardWait(1000);
            //highlightElement(byElement,timeToWaitInSeconds);
            element.sendKeys(text.toString());
            log("Entered text " + text + " in text box with name " + elementName);
            markPageInteractionSucceeded();
        }
        catch (Exception e) {
            if (text == null) {
                log("Data error: null value provided for " + elementName);
                Assert.fail("Element found but text value was null for '" + elementName + "' — this is a test-data issue, not a locator/healing issue.");
                return;
            }

            // Page-mismatch guard: if the browser navigated away from the last verified page
            // (e.g. manual back-button, unexpected redirect), the element genuinely isn't here —
            // this is a navigation bug, not a broken locator. Skip the normal heal-attempt path
            // and log it distinctly so it's triaged under Page-Mismatch, not Healing-Failed.
            if (reportPageMismatchIfNavigatedAway(byElement, elementName, e, timeToWaitInSeconds)) {
                return;
            }

            // Self-healing: try to repair the locator before failing
            if (isSelfHealingEnabled()) {
                By originalLocator = byElement;
                By healed = SelfHealingLocator.tryHeal(driver, byElement, elementName, logger, HealIntent.TYPE);
                if (healed != null) {
                    // A heal is only real if we can actually TYPE into it. Resolving the
                    // element up-front stops non-editable matches (labels, read-only
                    // product-code fields, hidden inputs) from ever being accepted.
                    WebElement healedElement =
                            HealCandidateValidator.resolveUsableElement(driver, healed, HealIntent.TYPE);

                    if (healedElement == null) {
                        SelfHealingLocator.rejectHeal(originalLocator, elementName,
                                "candidate is not an editable field — cannot type into it", logger);
                    } else {
                        try {
                            typeResilient(healedElement, text.toString());
                            log("⚡ Entered text '" + text + "' in element (self-healed): " + elementName
                                    + " using " + healed);
                            commitHeal(originalLocator, healed, elementName);
                            return;
                        } catch (Exception healEx) {
                            log("Healing exception: " + healEx.getMessage());
                            SelfHealingLocator.rejectHeal(originalLocator, elementName,
                                    "sendKeys failed: " + healEx.getMessage(), logger);
                        }
                    }
                }
                HealingLogger.logHealingFailed(logger, byElement, elementName);
            }
            log("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ e.getMessage());
            Assert.fail("Element not found with xpath "+byElement + "after wait time "+timeToWaitInSeconds +"Exception "+e.getMessage());
        }
    }

    private WebElement  returnDisplayedLocatorFromMultiple(WebDriver driver,  List<WebElement> elements) {
        List<WebElement> visible = elements.stream()
                .filter(WebElement::isDisplayed)
                .collect(Collectors.toList());
    return visible.get(0);
}
    /**
     * Compares two URLs by path (ignoring query strings/fragments) to detect page navigation.
     * A simple heuristic: different path segments (e.g. /checkout/cart vs /checkout/step/shipping)
     * indicate the browser moved to a different logical page/step.
     */
    private boolean isSamePageContext(String expectedUrl, String actualUrl) {
        if (expectedUrl == null || actualUrl == null) return true; // can't determine — don't false-positive
        try {
            java.net.URI expected = java.net.URI.create(expectedUrl);
            java.net.URI actual = java.net.URI.create(actualUrl);
            return expected.getPath().equals(actual.getPath());
        } catch (Exception e) {
            return true; // malformed URL — don't false-positive
        }
    }

    /**
     * Records that the current page is "good" — an element on it was just located or acted on
     * successfully. This is the baseline that page-mismatch detection compares against.
     *
     * <p>This call was missing entirely, which is why {@code getLastVerifiedPageUrl()} was always
     * {@code null}, the page-mismatch guard could never fire, and a deliberate browser-back was
     * reported as "Healing Failed" rather than "Page Mismatch".</p>
     */
    private void markPageInteractionSucceeded() {
        try {
            ScenarioContext.recordPageVisit(driver.getCurrentUrl());
        } catch (Exception e) {
            loggerSLF.debug("Could not record page context: {}", e.getMessage());
        }
    }

    /**
     * Central page-mismatch guard used by every self-healing action.
     *
     * <p>Reports a PAGE_MISMATCH (and fails the step) when the browser is no longer on the page
     * the scenario was last working on <b>and</b> it moved backwards to a page already visited —
     * the signature of a manual back-button or an unexpected return/redirect. Forward navigation
     * to a brand-new page is deliberately NOT treated as a mismatch, so genuinely broken locators
     * on the next page still go through self-healing.</p>
     *
     * @return {@code true} if this was a page mismatch and the caller must stop immediately.
     */
    private boolean reportPageMismatchIfNavigatedAway(By locator, String elementName,
                                                      Exception cause, int timeToWaitInSeconds) {
        String expectedPage = ScenarioContext.getLastVerifiedPageUrl();
        if (expectedPage == null) return false;

        String actualPage;
        try {
            actualPage = driver.getCurrentUrl();
        } catch (Exception e) {
            return false; // can't determine — fall through to normal healing
        }

        if (isSamePageContext(expectedPage, actualPage)) return false;

        boolean wentBack = ScenarioContext.isBackNavigationPending()
                || ScenarioContext.isBackNavigation(expectedPage, actualPage);

        if (!wentBack) {
            loggerSLF.info("Page changed from '{}' to '{}' for '{}', but '{}' is a page we have not "
                            + "visited before — treating as forward navigation, not a page mismatch.",
                    expectedPage, actualPage, elementName, actualPage);
            return false;
        }

        HealingLogger.logPageMismatch(logger, locator, elementName, expectedPage, actualPage);
        log("Page mismatch for '" + elementName + "': expected to be on " + expectedPage
                + " but the browser is on " + actualPage
                + ". Element not found after wait time :" + timeToWaitInSeconds + " Exception " + cause);
        Assert.fail("Page mismatch — '" + elementName + "' was not found because the browser navigated "
                + "back to " + actualPage + " (expected " + expectedPage + "). "
                + "This is a navigation issue, not a broken locator.");
        return true;
    }
    /**
     * Persists a heal ONLY after the healed locator has actually been used
     * successfully for the attempted action.
     *
     * <p>Previously the cache/repository write happened regardless of whether the
     * interaction worked, so an unusable candidate stayed registered and every
     * later call to {@code getResolvedLocator()} silently resolved to the wrong
     * element.</p>
     */
    private void commitHeal(By originalLocator, By healed, String elementName) {
        markPageInteractionSucceeded(); // the action worked, so this page is a valid baseline
        if (originalLocator == null || healed == null) return;
        if (healed.toString().equals(originalLocator.toString())) return; // no-op heal

        healedLocatorCache.put(originalLocator, healed);
        try {
            LocatorRepository.saveHealedLocator(elementName, originalLocator, healed, driver.getCurrentUrl());
        } catch (Exception e) {
            loggerSLF.warn("Could not persist healed locator for '{}': {}", elementName, e.getMessage());
        }
    }

    /**
     * Clicks a resolved element, scrolling it into view first and falling back to a
     * JavaScript click when the native click is intercepted/not interactable.
     */
    private void clickResilient(WebElement element, By healed) {
        scrollIntoView(element);
        try {
            new WebDriverWait(driver, Duration.ofSeconds(5))
                    .until(ExpectedConditions.elementToBeClickable(element))
                    .click();
        } catch (ElementNotInteractableException e) {
            loggerSLF.info("Native click on {} failed ({}), retrying via JavaScript.", healed, e.getMessage());
            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", element);
        }
    }

    /**
     * Types into a resolved element, scrolling/focusing first so a healed field that
     * is merely off-screen is not mistaken for a bad heal.
     */
    private void typeResilient(WebElement element, String text) {
        scrollIntoView(element);
        try {
            element.clear();
        } catch (Exception ignored) {
            // some controls don't support clear() — not fatal
        }
        try {
            element.sendKeys(text);
        } catch (ElementNotInteractableException e) {
            loggerSLF.info("sendKeys failed ({}), focusing element via JavaScript and retrying.", e.getMessage());
            ((JavascriptExecutor) driver).executeScript("arguments[0].focus();", element);
            element.sendKeys(text); // if this still throws, the heal is genuinely bad and gets rejected
        }
    }

    private void scrollIntoView(WebElement element) {
        try {
            ((JavascriptExecutor) driver).executeScript(
                    "arguments[0].scrollIntoView({block:'center', inline:'center'});", element);
        } catch (Exception ignored) {
            // best effort only
        }
    }






// Non self healing methods
    // Non self healing methods
    // Non self healing methods
    // Non self healing methods
    // Non self healing methods
    // Non self healing methods
// Non self healing methods
// Non self healing methods
    public void click(By elementToClick,String elementName, int timeToWaitInSeconds,int timeToHardWaitInMilli){
        WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
        try
        {
            wait.until(ExpectedConditions.elementToBeClickable(elementToClick)).click();
            hardWait(timeToHardWaitInMilli);
            log("Clicked element : "+elementName);
        }
        catch (Exception e)
        {
            log("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ e.getMessage());
            Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitInSeconds +"Exception "+e.getMessage());
        }
    }
    public void click(By elementToClick, int timeToWaitInSeconds){
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToClick));
            if(element!=null){
                element.click();
                log("Clicked element : "+elementToClick);}
            else
            {
                Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitInSeconds);
            }
        } catch (TimeoutException var8) {
            logger.fail("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ var8);
            Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitInSeconds);
        }
    }

    public void clickWithRetries(By locator, String elementName, int waitTimeInSeconds, int maxRetries) {
        int attempts = 0;
        boolean clicked = false;
        while (attempts < maxRetries) {
            try {
                WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(waitTimeInSeconds));
                wait.until(ExpectedConditions.elementToBeClickable(locator)).click();
                log("Clicked element: " + elementName + " on attempt " + (attempts + 1));
                clicked = true;
                break;
            } catch (Exception e) {
                log("Attempt " + (attempts + 1) + " failed to click: " + elementName + ". Retrying...");

                try {
                    WebDriverWait alertWait = new WebDriverWait(driver, Duration.ofSeconds(10));
                    if (isAlertPresent(alertWait)) {
                        Alert alert = driver.switchTo().alert();
                        log("Alert found with text: " + alert.getText());
                        alert.accept();
                        log("Alert accepted.");
                    }
                } catch (Exception ex) {
                    log("No alert found after refresh.");
                }
            }
            attempts++;
        }
        if (!clicked) {
            Assert.fail("Unable to click element: " + elementName + " after " + maxRetries + " attempts.");
        }
    }

    public void clickWithRetries(By locator,By byRefresh, String elementName, int waitTimeInSeconds, int maxRetries) {
        int attempts = 0;
        boolean clicked = false;
        while (attempts < maxRetries) {
            try {
                WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(waitTimeInSeconds));
                wait.until(ExpectedConditions.elementToBeClickable(locator)).click();
                log("Clicked element: " + elementName + " on attempt " + (attempts + 1));
                clicked = true;
                break;
            } catch (Exception e) {
                log("Attempt " + (attempts + 1) + " failed to click: " + elementName + ". Retrying...");
                click(byRefresh,5);
                try {
                    WebDriverWait alertWait = new WebDriverWait(driver, Duration.ofSeconds(10));
                    if (isAlertPresent(alertWait)) {
                        Alert alert = driver.switchTo().alert();
                        log("Alert found with text: " + alert.getText());
                        alert.accept();
                        log("Alert accepted.");
                    }
                } catch (Exception ex) {
                    log("No alert found after refresh.");
                }
            }
            attempts++;
        }
        if (!clicked) {
            Assert.fail("Unable to click element: " + elementName + " after " + maxRetries + " attempts.");
        }
    }

    private boolean isAlertPresent(WebDriverWait wait) {
        try {
            wait.until(ExpectedConditions.alertIsPresent());
            return true;
        } catch (TimeoutException e) {
            return false;
        }
    }


    public void commonFindAndClick( By elementToClick,int timeToWaitInSeconds){
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToClick));
            if(element!=null){
                driver.findElement(elementToClick).click();
                log("Clicked element : "+elementToClick);}
            else
            {
                Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitInSeconds);
            }
        } catch (TimeoutException var8) {
            logger.fail("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ var8);
            Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitInSeconds);
        }
    }
    public void commonFindAndClick( By elementToClick,int timeToWaitInSeconds,String elementName){
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToClick));
            if(element!=null){
                driver.findElement(elementToClick).click();
                log("Clicked element : "+elementName);}
            else
            {
                Assert.fail("Element not found with xpath "+elementName + "after wait time "+timeToWaitInSeconds);
            }
        } catch (TimeoutException var8) {
            logger.fail("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ var8);
            Assert.fail("Element not found with xpath "+elementName + "after wait time "+timeToWaitInSeconds);
        }
    }

    public Boolean verifyElementShownAndClickable(By elementToFind, int timeToWaitInSeconds){
        WebElement element=null;
        try{
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToFind));
            log("Element was shown and is clikcable");

        } catch (Exception e) {
            log("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ e);
            Assert.fail("Element not found with xpath "+elementToFind + "after wait time "+timeToWaitInSeconds);
        }
        return element.isDisplayed();
    }

    public void verifyElementShownAndClickable(By elementToFind, int timeToWaitInSeconds,String elementName){
        try{
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            wait.until(ExpectedConditions.elementToBeClickable(elementToFind));
            log("Element was shown and is clickable"+elementName);

        } catch (Exception e) {
            log("Element not found with element name "+elementName + "after wait time "+timeToWaitInSeconds+"Exception "+ e);
            Assert.fail("Element not found with element name "+elementName + "after wait time "+timeToWaitInSeconds);
        }
    }

    public Boolean findElementPresenceReturnBool( By elementToFind,int timeToWaitInSeconds){

        boolean result=false;
        try{
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            wait.until(ExpectedConditions.presenceOfElementLocated(elementToFind));
            log("Element found "+elementToFind);
            result=true;
        } catch (Exception e) {
            log("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ e);
            Assert.fail("Element not found with xpath "+elementToFind + "after wait time "+timeToWaitInSeconds);
        }
        return result;
    }
    public Boolean findElementPresenceReturnBool( By elementToFind,int timeToWaitInSeconds,String elementName){

        boolean result=false;
        try{
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            wait.until(ExpectedConditions.presenceOfElementLocated(elementToFind));
            log("Element found "+elementName);
            result=true;

        } catch (Exception e) {
            log("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ e);
            Assert.fail("Element not found with xpath "+elementName + "after wait time "+timeToWaitInSeconds);
        }
        return result;
    }
    public Boolean findElementPresenceReturnBoolean( By elementToFind,int timeToWaitInSeconds,String elementName){
        try{
            elementToFind = SelfHealingLocator.getResolvedLocator(elementToFind);

            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            wait.until(ExpectedConditions.presenceOfElementLocated(elementToFind));
            log("Element found "+elementName);
            return true;
        } catch (Exception e) {
            log("Element not found "+ elementToFind);
            return false;
        }
    }

    public Boolean findElementReturnBoolean( By elementToFind,int timeToWaitInSeconds,String elementName){
        try{
            WebElement element =    new WebDriverWait(driver, Duration.ofSeconds(timeToWaitInSeconds))
                    .until(driver -> driver.findElement(elementToFind));
                          log("Element found "+elementName);
            return element != null;
        } catch (Exception e) {
            log("Element not found "+ elementToFind);
            return false;
        }
    }

    public Boolean validateElementShouldNotBePresent(By elementToFind, int timeToWaitInSeconds, String elementName) {
        try {
            WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeToWaitInSeconds));
            wait.until(ExpectedConditions.presenceOfElementLocated(elementToFind));
            log("Element found unexpectedly*: " + elementName);
            return false;
        } catch (Exception e) {
            log("Element is correctly not present as expected*: " + elementName);
            return true;
        }
    }




    public WebElement findAndReturnElement(WebElement sourceElement,By targetXpath){
        WebElement element=null;
        try{
            element=sourceElement.findElement(targetXpath);
        }catch (Exception e) {
            log("Element not found after wait time, Exception "+ e);
            Assert.fail("Element not found ");
        }
        return element;
    }


    public void scrollElementIntoViewWeb(By element,int waitTime){
        try {
            ((JavascriptExecutor)driver).executeScript("arguments[0].scrollIntoView();", findElementReturnElement(element,waitTime,""));
        } catch (Exception e) {
            log("Unable to scroll to element :"+element+"  Exception "+ e.getMessage());
            Assert.fail("Unable to scroll to element :"+element+"  Exception "+ e.getMessage());
        }
    }

    public void scrollElementIntoViewWeb(By locator, int waitTimeInSeconds,String elementName) {
        try {
            WebElement element = findElementReturnElement(locator, waitTimeInSeconds, "Scrolling to element: " + elementName);
            ((JavascriptExecutor) driver).executeScript(
                    "arguments[0].scrollIntoView({behavior: 'auto', block: 'center', inline: 'center'});",
                    element
            );
            log("Successfully scrolled element into view: " + elementName);
        } catch (Exception e) {
            log("Unable to scroll to element: " + elementName + " Exception: " + e.getMessage());
            Assert.fail("Unable to scroll to element: " + elementName + " Exception: " + e.getMessage());
        }
    }


    public void scrollElementIntoCenter(WebElement element) {
        try {
            String script = "arguments[0].scrollIntoView({behavior: 'auto', block: 'center', inline: 'center'});";
            ((JavascriptExecutor) driver).executeScript(script, element);
            log("Scrolled to center");
        }catch(Exception e) {
            log("Unable to scroll to element :"+element+"  Exception "+ e.getMessage());
            Assert.fail("Unable to scroll to element :"+element+"  Exception "+ e.getMessage());
        }
    }

    public void clickElementUsingJs(WebElement elementToClick, String elementName) {
        try {
            ((JavascriptExecutor) driver).executeScript("arguments[0].click();", elementToClick);
            log("Clicked on element: " + elementName);
        } catch (Exception e) {
            log("Failed to click on element: " + elementName + ". Exception: " + e.getMessage());
            Assert.fail("Could not click element: " + elementName);
        }
    }

    public void triggerRightClickUsingJs(By element) {
        try {
            String script = "const evt = new MouseEvent('contextmenu', {bubbles: true, cancelable: true, view: window}); arguments[0].dispatchEvent(evt);";
            ((JavascriptExecutor) driver).executeScript(script, findElementReturnElement(element,30,"Right Clicked"));
            log("Successfully triggered right-click (context menu) on the element.");
        } catch (Exception e) {
            log("Failed to trigger right-click. Exception: " + e.getMessage());
            Assert.fail("Could not trigger right-click on the element.");
        }
    }

    public boolean findElementReturnBoolLogWarning( By elementToFind,int timeToWaitInSeconds){
        WebElement element=null;
        boolean result=false;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            result = wait.until(ExpectedConditions.elementToBeClickable(elementToFind)).isDisplayed();
        } catch (Exception e) {
            logWarning("Element not found   :" +elementToFind+"after wait time "+timeToWaitInSeconds+" Exception ");
        }
        return result;
    }

    public boolean findElementReturnBoolWarn( By elementToFind,int timeToWaitInSeconds){
        WebElement element=null;
        boolean result;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            wait.until(ExpectedConditions.elementToBeClickable(elementToFind));
            result=true;

        } catch (Exception e) {
            logWarning("Element not found after wait time  :"+elementToFind);
            result=false;
        }
        return result;
    }

    public boolean findElementWebReturnBoolWarn( By elementToFind,int timeToWaitInSeconds){
        WebElement element=null;
        setAppContextWeb();
        boolean result;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            wait.until(ExpectedConditions.elementToBeClickable(elementToFind));
            result=true;

        } catch (Exception e) {
            log("Element not found after wait time  :"+elementToFind);
            result=false;
        }
        return result;
    }
    public void waitForElementToBeVisible( By elementToFind,int timeToWaitInSeconds){

        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            wait.until(ExpectedConditions.visibilityOfElementLocated(elementToFind));
            log("Found element with xpath "+elementToFind);

        } catch (TimeoutException var8) {
            log("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ var8);
            Assert.fail("Element not found with xpath "+elementToFind + "after wait time "+timeToWaitInSeconds);
        }
    }

    public WebElement waitForElementToBeVisibleReturnElement( By elementToFind,int timeToWaitInSeconds,String elementName){
        WebElement element=null;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.visibilityOfElementLocated(elementToFind));
            log("Found element "+elementName);

        } catch (TimeoutException e) {
            log("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ e);
            Assert.fail("Element not found "+elementName + "after wait time "+timeToWaitInSeconds);
        }
        return element;
    }

    public List<WebElement> waitForElementsToBeVisible(By elementToFind, int timeoutInSeconds,String elementName) {
        List<WebElement> elements = new ArrayList<>();
        try {
            WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeoutInSeconds));
            elements = wait.until(ExpectedConditions.visibilityOfAllElementsLocatedBy(elementToFind));
            log("Found elements with locator: " + elementName);
        }catch (TimeoutException e) {
            log("Elements not found after wait time: " + timeoutInSeconds + " seconds. Exception: " + e);
            Assert.fail("Elements not found with locator " + elementToFind + " after wait time " + timeoutInSeconds);
        }
        return elements;
    }

    public List<WebElement> waitForElementsToBePresent(By elementToFind, int timeoutInSeconds,String elementName) {
        List<WebElement> elements = new ArrayList<>();
        try {
            WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeoutInSeconds));
            elements = wait.until(ExpectedConditions.presenceOfAllElementsLocatedBy(elementToFind));
            log("Found elements with locator: " + elementName);
        }catch (TimeoutException e) {
            log("Elements not found after wait time: " + timeoutInSeconds + " seconds. Exception: " + e);
            Assert.fail("Elements not found with locator " + elementToFind + " after wait time " + timeoutInSeconds);
        }
        return elements;
    }

    public void commonClickNativeWeb( By elementToClickNative,By elementToClickWeb,int timeToWaitInSeconds, int timeToSleepInMilliSec){
        WebElement element;
        try {
            setAppContextNative();
            Thread.sleep(timeToSleepInMilliSec);
            if((driver.findElements(elementToClickNative).size()>0))
            {
                driver.findElement(elementToClickNative).click();
                log("Clicked element : "+elementToClickNative);}
            else
            {
                logWarning("Element not found with xpath "+elementToClickNative + "after wait time "+timeToWaitInSeconds);
                setAppContextWeb();
                WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
                element = wait.until(ExpectedConditions.elementToBeClickable(elementToClickWeb));
                if(element!=null){
                    element.click();
                    log("Clicked element : "+elementToClickWeb);}
                else
                {
                    logWarning("Element not found with xpath "+elementToClickWeb + "after wait time "+timeToWaitInSeconds);
                }
            }
        } catch (TimeoutException var8) {
            logWarning("Element not found with xpath "+elementToClickWeb + "after wait time "+timeToWaitInSeconds);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }



    public void commonClickNativeWeb( By elementToClickNative,By elementToClickWeb,int timeToWaitInSeconds){
        WebElement element;
        try {
            setAppContextNative();
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToClickNative));
            element.click();
            log("Clicked element : "+elementToClickNative);
        } catch (Exception var8) {
            log("Element not found with xpath "+elementToClickNative + "after wait time "+timeToWaitInSeconds);
            try {
                setAppContextWeb();
                WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeToWaitInSeconds));
                element = wait.until(ExpectedConditions.elementToBeClickable(elementToClickWeb));
                element.click();
                log("Clicked element : " + elementToClickWeb);
            }
            catch (NoSuchElementException e)
            {
                Assert.fail("Element not found with xpath "+elementToClickWeb + " and with xpath "+elementToClickNative +"after wait time "+timeToWaitInSeconds +e.fillInStackTrace());
            }
        }
    }

    public void commonClickNativeAndWeb( By elementToClickNative,By elementToClickWeb,int timeToWaitInSeconds){
        WebElement element;
        try {
            setAppContextNative();
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToClickNative));
            element.click();
            log("Clicked native element: "+elementToClickNative);
            hardWait(2000);
            setAppContextWeb();
            if(driver.findElements(elementToClickWeb).size()>0){
                setAppContextWeb();
                wait = new WebDriverWait(driver, Duration.ofSeconds(timeToWaitInSeconds));
                element = wait.until(ExpectedConditions.elementToBeClickable(elementToClickWeb));
                element.click();
                log("Clicked web element as native does not work : " + elementToClickWeb);
            }
        } catch (Exception var8) {
            log("Element not found with xpath "+elementToClickNative + "after wait time "+timeToWaitInSeconds);
            try {
                setAppContextWeb();
                WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeToWaitInSeconds));
                wait.until(ExpectedConditions.elementToBeClickable(elementToClickWeb)).click();
                //driver.findElement(elementToClickWeb).click();
                log("Clicked element : " + elementToClickWeb);
            }
            catch (NoSuchElementException e)
            {
                Assert.fail("Element not found with xpath "+elementToClickWeb + " and with xpath "+elementToClickNative +"after wait time "+timeToWaitInSeconds +e.fillInStackTrace());
            }
        }
    }


    public void commonClickNativeWebWithWait( By elementToClickNative,By elementToClickWeb,int timeToWaitInSeconds,int hardWait){
        WebElement element;
        try {
            Thread.sleep(hardWait);
            setAppContextNative();
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToClickNative));
            element.click();
            log("Clicked element : "+elementToClickNative);
        } catch (Exception var8) {
            logWarning("Element not found with xpath "+elementToClickNative + "after wait time "+timeToWaitInSeconds);
            try {
                setAppContextWeb();
                WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeToWaitInSeconds));
                element = wait.until(ExpectedConditions.elementToBeClickable(elementToClickWeb));
                element.click();
                log("Clicked element : " + elementToClickWeb);
            }
            catch (NoSuchElementException e)
            {
                Assert.fail("Element not found with xpath "+elementToClickWeb + " and with xpath "+elementToClickNative +"after wait time "+timeToWaitInSeconds +e.fillInStackTrace());
            }
        }
    }


    public void commonClickWebNative( By elementToClickNative,By elementToClickWeb,int timeToWaitInSeconds){
        WebElement element;
        try {
            setAppContextWeb();
            WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToClickWeb));
            element.click();
            log("Clicked element : " + elementToClickWeb);

        } catch (Exception var8) {
            logWarning("Element not found with xpath "+elementToClickWeb + "after wait time "+timeToWaitInSeconds);
            try {
                setAppContextNative();
                WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
                element = wait.until(ExpectedConditions.elementToBeClickable(elementToClickNative));
                element.click();
                log("Clicked element : "+elementToClickNative);
            }
            catch (NoSuchElementException e)
            {
                Assert.fail("Element not found with xpath "+elementToClickWeb + " and with xpath "+elementToClickNative +"after wait time "+timeToWaitInSeconds +e.fillInStackTrace());
            }
        }
    }


    public boolean commonClickWarn( By elementToClick,int timeToWaitInSeconds){
        WebElement element;
        boolean result=true;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToClick));
            if(element!=null){
                element.click();
                log("Clicked element : "+elementToClick);}
            else
            {
                logWarning("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitInSeconds);
                result=false;
            }
        } catch (TimeoutException var8) {
            logWarning("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitInSeconds);
            result=false;
        }
        return  result;
    }
    public void commonActionClick( By elementToClick,int timeToWaitInSeconds){
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToClick));
            Actions act  = new Actions(driver);
            if(element!=null){
                act.click(element).build().perform();

                log("Clicked element : "+elementToClick);}
            else
            {
                Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitInSeconds);
            }
        } catch (TimeoutException var8) {
            logger.fail("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ var8);
            Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitInSeconds);
        }
    }

    public void commonClickImplicitWait( By elementToClick,int timeToWaitElementToBeClickableInSeconds,int timeToWaitForPageLoad){
        WebElement element;
        try {
            Thread.sleep(timeToWaitForPageLoad);
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitElementToBeClickableInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementToClick));
            if(element!=null){
                element.click();
                log("Clicked element : "+elementToClick);}
            else
            {
                Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitElementToBeClickableInSeconds);
            }
        } catch (TimeoutException | InterruptedException var8) {
            logger.fail("Element not found after wait time  :"+timeToWaitElementToBeClickableInSeconds+" Exception "+ var8);
            Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitElementToBeClickableInSeconds);
        }
    }

/*    public void commonFluentClick( By elementToClick,int timeToWaitElementToBeClickableInSeconds,int poolingTimeInSec){
        WebElement element;
        try {
            element= fluentWait(timeToWaitElementToBeClickableInSeconds,poolingTimeInSec,elementToClick);
            if(element!=null){
                element.click();
                log("Clicked element : "+elementToClick);}
            else
            {
                Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitElementToBeClickableInSeconds);
            }
        } catch (NoSuchElementException var8) {
            logger.fail("Element not found after wait time  :"+timeToWaitElementToBeClickableInSeconds+" Exception "+ var8);
            Assert.fail("Element not found with xpath "+elementToClick + "after wait time "+timeToWaitElementToBeClickableInSeconds);
        }
    }*/

   /* public WebElement fluentWait(int timeoutInSec, int checkEveryInSec, By elementToClick )
    {
        Wait<WebDriver> wait = new FluentWait<WebDriver>(driver)
                .withTimeout(Duration.ofSeconds(timeoutInSec))
                .pollingEvery(Duration.ofSeconds(checkEveryInSec))
                .ignoring(NoSuchElementException.class);
        return  wait.until(ExpectedConditions.elementToBeClickable(elementToClick));
    }*/

    public int findAndReturnElementsCount(By byElementToFind )
    {
        log("No of element found are "+driver.findElements(byElementToFind).size());
            return driver.findElements(byElementToFind).size();
    }

    public List<WebElement> findAndReturnElements(By byElementToFind, int timeoutInSeconds,String elementName) {
        try {
            WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeoutInSeconds));
            List<WebElement> elements = wait.until(ExpectedConditions.presenceOfAllElementsLocatedBy(byElementToFind));
            log("No. of elements found: " + elements.size());
            return elements;
        } catch (TimeoutException e) {
            log("Timeout: No elements found for locator: "+elementName);
            return Collections.emptyList();
        }
    }

    public void log(String message)
    {
        logger.info(message);
        loggerSLF.info(message);
    }
    public void logWarning(String message)
    {
        logger.warning(message);
        loggerSLF.warn(message);
    }
    public boolean commonFindElementReturnBool( By elementTofind,int timeToWaitInSeconds){
        WebElement element = null;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(elementTofind));
            log("Found element : "+elementTofind);
        } catch (TimeoutException var8) {
            logger.fail("Element not found after wait time  :"+timeToWaitInSeconds+" Exception "+ var8);
            Assert.fail("Element not found with xpath "+elementTofind);
        }
        return element != null;
    }

    public boolean isElementVisible(By locator, int timeoutInSeconds,String elementName) {
        try {
            WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(timeoutInSeconds));
            wait.until(ExpectedConditions.visibilityOfElementLocated(locator));
            log("Element is visible: " + elementName);
            return true;
        } catch (TimeoutException e) {
            log("Element not visible after " + timeoutInSeconds + " seconds: " + elementName);
            return false;
        }
    }

    public boolean findElementPrintWarningIfNotFound(By elementTofind, int timeToWaitInSeconds){
        WebElement element = null;
        try {

            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.visibilityOfElementLocated(elementTofind));
            if(element.isDisplayed()) {
                log("Found element : " + elementTofind);
            }
            else
            {
                logWarning("Element not found"+elementTofind);
            }

        } catch (TimeoutException var8) {
            logWarning("Element not found"+elementTofind);
        }
        return element != null;
    }

    public boolean clickElementFindErrorPrintWarning(By elementToClick, By errorElementToFind, int timeToWaitInSeconds){
        WebElement element = null;
        try {
            hardWait(1000);
            click(elementToClick);
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.visibilityOfElementLocated(errorElementToFind));
            if(element.isDisplayed()) {
                log("Found element : " + errorElementToFind);
            }
            else
            {
                logWarning("Element not found"+errorElementToFind);
            }

        } catch (TimeoutException var8) {
            logWarning("Element not found"+errorElementToFind);
        }
        return element != null;
    }

    public boolean clickElementFindErrorPrintWarning(By elementToClick, By errorElementToFind, int timeToWaitInSeconds,boolean setAppContextNative){
        WebElement element = null;
        try {
            if(setAppContextNative)
            {
                setAppContextNative();
            }
            else
            {
                setAppContextWeb();
            }
            click(elementToClick);
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.visibilityOfElementLocated(errorElementToFind));
            if(element.isDisplayed()) {
                log("Found element : " + errorElementToFind);
            }
            else
            {
                logWarning("Element not found"+errorElementToFind);
            }

        } catch (TimeoutException var8) {
            logWarning("Element not found"+errorElementToFind);
        }
        return element != null;
    }

    public boolean clickElementEnterInvalidTextFindErrorPrintWarning(By elementToClick, String invalidText, By elementToFind, int timeToWaitInSeconds){
        WebElement element = null;
        try {
            enterTextAfterClick(elementToClick,invalidText,5);
            driver.findElement(elementToClick).sendKeys(Keys.TAB);
            click(elementToClick);
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.visibilityOfElementLocated(elementToFind));
            log("Found element : " + elementToFind);

        } catch (TimeoutException var8) {
            logWarning("Element not found"+elementToFind);
        }
        return element != null;
    }

    public void click(By elementToClick)
    {
        try {
            if(driver.findElements(elementToClick).size()>0) {
                driver.findElement(elementToClick).click();
                log("Clicked element : "+elementToClick);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+elementToClick, ExtentColor.RED));
                Assert.fail("Element not found with xpath "+elementToClick);
            }

        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+elementToClick+ e);
            throw e;
        }
    }
    public void click(By elementToClick,String elementName)
    {
        try {
            if(driver.findElements(elementToClick).size()>0) {
                driver.findElement(elementToClick).click();
                log("Clicked element : "+elementName);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+elementToClick, ExtentColor.RED));
                Assert.fail("Element not found with xpath "+elementName);
            }

        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+elementToClick+ e);
            throw e;
        }
    }
    public void commonClickTab(By elementToClick)
    {
        try {
            if(driver.findElements(elementToClick).size()>0) {
                driver.findElement(elementToClick).click();
                driver.findElement(elementToClick).sendKeys(Keys.TAB);
                log("Clicked element : "+elementToClick);

            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+elementToClick, ExtentColor.RED));
                Assert.fail("Element not found with xpath "+elementToClick);
            }

        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+elementToClick+ e);
            throw e;
        }
    }


    public void enterText(By byElement, Object text)
    {
        try {
            if(driver.findElements(byElement).size()>0) {
                driver.findElement(byElement).sendKeys(Keys.chord(Keys.CONTROL, "a"));
                driver.findElement(byElement).sendKeys(text.toString());
                log("Entered text " + text + " in text box with xpath " + byElement);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+byElement, ExtentColor.RED));
                Assert.fail ("Element not found with xpath "+byElement);
            }
        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }
    public void enterTextForPassword(By byElement, Object text)
    {
        try {
            if(driver.findElements(byElement).size()>0) {
                driver.findElement(byElement).sendKeys(text.toString());
                log("Entered text ******* in text box with xpath " + byElement);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+byElement, ExtentColor.RED));
                Assert.fail ("Element not found with xpath "+byElement);
            }
        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }

    public void keyboardAction(By byElement, Keys key)
    {
        try {
            if(driver.findElements(byElement).size()>0) {
                driver.findElement(byElement).sendKeys(key);
                log("Pressed key " + key + " in text box with xpath " + byElement);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+byElement, ExtentColor.RED));
                Assert.fail ("Element not found with xpath "+byElement);
            }
        } catch (Exception e) {
            logger.fail("Failed to find control with xpath "+byElement+ e);
            throw e;
        }
    }

    public Set<String> getContext()
    {
    Set<String> handles = ((SupportsContextSwitching) driver).getContextHandles();
        log("Switched to Native view");
        return handles;
    }

    public void setAppContextNative()
    {
        ((SupportsContextSwitching) driver).context("NATIVE_APP");
        log("Switched to Native view");

    }

    // this method is not working, use swipe down instead
    public void scrollWeb(String x, String y)
    {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript("window.scrollBy("+x,y+")", "");
    }
    public void scrollDownWeb()
    {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        js.executeScript("window.scrollBy(0,-250)", "");

    }

    public void swipeDown(By by)
    {
        if(verifyElementShownAndClickable(by,10)) {
            Point source = driver.findElement(by).getLocation();
            PointerInput finger = new PointerInput(TOUCH, "finger");
            Sequence sequence = new Sequence(finger, 1);
            sequence.addAction(finger.createPointerMove(ofMillis(0),
                    PointerInput.Origin.viewport(), source.x, source.y));
            sequence.addAction(finger.createPointerDown(PointerInput.MouseButton.FORWARD.asArg()));
            sequence.addAction(new Pause(finger, ofMillis(600)));
            sequence.addAction(finger.createPointerMove(ofMillis(600),
                    PointerInput.Origin.viewport(), source.x, source.y - 800));
            sequence.addAction(finger.createPointerUp(PointerInput.MouseButton.FORWARD.asArg()));
            ((AndroidDriver) driver).perform(List.of(sequence));
            log("swipe down");
        }
    }

    public void switchWifi()
    {
        ((AndroidDriver) driver).toggleWifi();
        log("Toggled WIFI");
    }

    public void switchWifi(int waitTimeMilliSec)
    {
        hardWait(waitTimeMilliSec);
        ((AndroidDriver) driver).toggleWifi();
        log("Toggled WIFI");
        hardWait(1000);
        if(findElementNativeContainsTextReturnBool("OK")) {
            clickElementWithTextNative("OK",5);
        }
    }

    public void changeDeviceLanguage(String languageCode) {
        try {
            String command = String.format("adb shell am broadcast -a android.intent.action.LOCALE_CHANGED --es lang %s", languageCode);
            Runtime.getRuntime().exec(command);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void swipeDown(By by,int value)
    {
        Point source = driver.findElement(by).getLocation();
        PointerInput finger = new PointerInput(TOUCH, "finger");
        Sequence sequence = new Sequence(finger, 1);
        sequence.addAction(finger.createPointerMove(ofMillis(0),
                PointerInput.Origin.viewport(), source.x, source.y));
        sequence.addAction(finger.createPointerDown(PointerInput.MouseButton.FORWARD.asArg()));
        sequence.addAction(new Pause(finger, ofMillis(600)));
        sequence.addAction(finger.createPointerMove(ofMillis(600),
                PointerInput.Origin.viewport(), source.x , source.y-value));
        sequence.addAction(finger.createPointerUp(PointerInput.MouseButton.FORWARD.asArg()));
        try {
            ((AndroidDriver) driver).perform(List.of(sequence));
            log("swipe down, element "+by+ " value points "+value);
        }
        catch (Exception e)
        {
            log("Error in swiping down, "+e.getMessage());
            Assert.fail();
        }
    }

/*    public void swipeDown(By startby, By endBy){
        WebElement start = driver.findElement(startby);
        WebElement end = driver.findElement(endBy);
        TouchAction action = new TouchAction((PerformsTouchActions) driver);
        action.press((PointOption) start).moveTo((PointOption) end).release().perform();
    }*/

    public void swipeDownUntilElementLocated(By byElementToView){
        String previousPageSource="";
        int count =0;
        while (driver.findElements(byElementToView).size()==0 && !previousPageSource.equals(driver.getPageSource())){
            previousPageSource=driver.getPageSource();
            swipeDown();
            count++;
            if(count>30){
                log("Swipe count exceeded 30");
                break;
            }
        }
        if(driver.findElements(byElementToView).size()>0){
        log("Element located "+byElementToView);}
        else if(previousPageSource.equals(driver.getPageSource())){
            log("Element not located and end of page is reached, element "+byElementToView);
        }
        else{
            log("Error in swipe");
        }
    }

    public void scrollContainerDownUntilElementAppears(By scrollContainerLocator, By targetElementLocator, int maxScrolls, int scrollStep) {
        try {
            int scrollCount = 0;
            boolean found = false;
            while (scrollCount < maxScrolls) {
                List<WebElement> targetElements = driver.findElements(targetElementLocator);
                if (!targetElements.isEmpty()) {
                    log("Target element found after " + scrollCount + " scrolls");
                    found = true;
                    break;
                }
                // Scroll by pixels
                ((JavascriptExecutor) driver).executeScript(
                        "arguments[0].scrollTop = arguments[0].scrollTop + arguments[1];",
                        findElementReturnElement(scrollContainerLocator,30,"Scroll Container"), scrollStep);
                Thread.sleep(500);
                scrollCount++;
            }
            if (!found) {
                Assert.fail("Target element not found after " + scrollCount + " scrolls");
            }

        } catch (Exception e) {
            log("Scrolling failed: " + e.getMessage());
            Assert.fail("Scrolling failed: " + e.getMessage());
        }
    }

    public void scrollContainerToTop(By scrollContainerLocator) {
        try {
            WebElement scrollContainer = findElementReturnElement(scrollContainerLocator, 30, "Scroll container to reset");
            ((JavascriptExecutor) driver).executeScript("arguments[0].scrollTop = 0;", scrollContainer);
            log("Successfully scrolled container to top.");
        } catch (Exception e) {
            log("Failed to scroll container to top. Exception: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public void scrollContainerToBottom(By scrollContainerLocator) {
        try {
            WebElement scrollContainer = findElementReturnElement(scrollContainerLocator, 30, "Scroll container to reset");
            ((JavascriptExecutor) driver).executeScript("arguments[0].scrollTop = arguments[0].scrollHeight;", scrollContainer);
            log("Successfully scrolled container to bottom.");
        } catch (Exception e) {
            log("Failed to scroll container to bottom. Exception: " + e.getMessage());
            e.printStackTrace();
        }
    }


    public void swipeCompleteDownUntilElementLocated(By byElementToView){
        String previousPageSource="";
        while (driver.findElements(byElementToView).size()==0 && !previousPageSource.equals(driver.getPageSource())){
            previousPageSource=driver.getPageSource();
            swipeCompleteDown();
        }
        if(driver.findElements(byElementToView).size()>0){
            log("Element located "+byElementToView);}
        else if(previousPageSource.equals(driver.getPageSource())){
            log("Element not located and end of page is reached, element "+byElementToView);
        }
        else{
            log("Error in swipe");
        }
    }

    public void swipeCompleteRightUntilElementLocated(By byElementToView){
        String previousPageSource="";
        while (driver.findElements(byElementToView).size()==0 && !previousPageSource.equals(driver.getPageSource())){
            previousPageSource=driver.getPageSource();
            swipeCompleteRight();
        }
        if(driver.findElements(byElementToView).size()>0){
            log("Element located "+byElementToView);}
        else if(previousPageSource.equals(driver.getPageSource())){
            log("Element not located and end of page is reached, element "+byElementToView);
        }
        else{
            log("Error in right swipe");
        }
    }

    public boolean swipeDownAfterClickUntilElementLocatedReturnBool(By byElementToView){
        String previousPageSource="";
        boolean result = true;
        while (driver.findElements(byElementToView).size()==0 && !previousPageSource.equals(driver.getPageSource())){
            previousPageSource=driver.getPageSource();
            swipeDownAfterClick();
        }
        if(driver.findElements(byElementToView).size()>0){
            log("Element located "+byElementToView);
        }
        else if(previousPageSource.equals(driver.getPageSource())){
            result=false;
            log("Element not located and end of page is reached, element "+byElementToView);
        }
        else{
            result=false;
            log("Error in swipe");
        }
        return  result;
    }
    public boolean swipeDownUntilElementLocatedReturnBool(By byElementToView){
        String previousPageSource="";
        boolean result = true;
        while (driver.findElements(byElementToView).size()==0 && !previousPageSource.equals(driver.getPageSource())){
            previousPageSource=driver.getPageSource();
            swipeDown();
        }
        if(driver.findElements(byElementToView).size()>0){
            log("Element located "+byElementToView);
        }
        else if(previousPageSource.equals(driver.getPageSource())){
            result=false;
            log("Element not located and end of page is reached, element "+byElementToView);
        }
        else{
            result=false;
            log("Error in swipe");
        }
        return  result;
    }
    public boolean swipeDownUntilElementLocatedReturnBool(By byElementToView,By byElementToStartScroll, int timeToWaitInSeconds)
    {
        String previousPageSource="";
        boolean result = true;
        WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
        WebElement element = wait.until(ExpectedConditions.visibilityOfElementLocated(byElementToStartScroll));
        element.click();
        if(element.isDisplayed()){
        while (driver.findElements(byElementToView).size()==0 && !previousPageSource.equals(driver.getPageSource()))
        {
            previousPageSource=driver.getPageSource();
            swipeDown();
        }
        if(driver.findElements(byElementToView).size()>0){
            swipeDownAfterView();
            log("Element located "+byElementToView);
        }
        else if(previousPageSource.equals(driver.getPageSource())){
            result=false;
            log("Element not located and end of page is reached, element "+byElementToView);
        }
        else{
            result=false;
            log("Error in swipe");
        }
        }
        else {
            result=false;
            log("Page load error, element not located"+byElementToStartScroll);
        }
        return  result;
    }
    public void swipeDown(){
        Dimension size = driver.manage().window().getSize();
        int startX=size.getWidth()/2;
        int startY=size.getHeight()/2;
        int endX=size.getWidth()/2;
        int endY=(int)(size.getHeight()*0.25);
        swipeDown(startX,startY,endX,endY);
    }


    public void swipeDownAfterClick(){
        Dimension size = driver.manage().window().getSize();
        int startX=size.getWidth()/2;
        int startY=size.getHeight()/2;
        int endX=size.getWidth()/2;
        int endY=(int)(size.getHeight()*0.25);
        Actions act = new Actions(driver);
        act.moveByOffset(startX,startY).click().build().perform();
        log("Click on coordinates "+startX+ " "+startY);
        swipeDown(startX,startY,endX,endY);
    }

    public void swipeDownAfterView(){
        Dimension size = driver.manage().window().getSize();
        int startX=size.getWidth()/2;
        int startY=size.getHeight()/2;
        int endX=size.getWidth()/2;
        int endY=(int)(size.getHeight()*0.1);
        swipeDown(startX,startY,endX,endY);
    }
    public void swipeCompleteDown(){
        Dimension size = driver.manage().window().getSize();
        int startX=size.getWidth()/2;
        int startY=size.getHeight()/2;
        int endX=size.getWidth()/2;
        int endY=size.getHeight();
        swipeDown(startX,startY,endX,endY);
    }

    public void swipeCompleteRight(){
        Dimension size = driver.manage().window().getSize();
        int startX=size.getWidth()/2;
        int startY=size.getHeight()/2;
        int endX=size.getWidth();
        int endY=size.getHeight()/2;
        swipeDown(startX,startY,endX,endY);
    }


    public void swipeDownSmartEx(){
        Dimension size = driver.manage().window().getSize();
        int startX=size.getWidth()/2;
        int startY=size.getHeight()/2;
        int endX=size.getWidth()/2;
        int endY=(int)(size.getHeight()*0.25);
        swipeDown(startX,startY,endX,endY);
    }
    public void swipeDown(int startX,int startY, int endX,int endY){

        PointerInput finger = new PointerInput(TOUCH, "finger");
        Sequence sequence = new Sequence(finger, 1);
        sequence.addAction(finger.createPointerMove(ofMillis(0), PointerInput.Origin.viewport(), startX, startY));
        sequence.addAction(finger.createPointerDown(PointerInput.MouseButton.MIDDLE.asArg()));
        sequence.addAction(finger.createPointerMove(ofMillis(600), PointerInput.Origin.viewport(),endX,endY));
        sequence.addAction(finger.createPointerUp(PointerInput.MouseButton.MIDDLE.asArg()));
        try {
            ((AndroidDriver) driver).perform(List.of(sequence));
            log("swipe down");
        }
        catch (Exception e)
        {
            log("Error in swiping down, "+e.getMessage());
            Assert.fail();
        }

    }
    public void hideKeyboard()
    {
        ((AndroidDriver)driver).hideKeyboard();
        log("Hide Keyboard");
    }

    public void scrollAndClick(By byElementToClick,By byElementToScroll)
    {
        int count =0;
        if(verifyElementShownAndClickable(byElementToScroll,10)) {
            while (findAndReturnElementsCount(byElementToClick) == 0 && count < 8) {
                swipeDown(byElementToScroll, 400);
                count++;
            }
            click(byElementToClick, 5);
        }
    }

    public void setAppContextWeb()
    {
        ((SupportsContextSwitching) driver).context("WEBVIEW_com.sap.csc.dcs.mobile");
        log("Switched to Web view");
    }

    public void setContext(String context)
    {
        ((SupportsContextSwitching) driver).context(context);
        log("Switched to"+context+"view");
    }



    public int getRandomNumber(int rangeMin,int rangeMax)
    {
        Random random = new Random();
        return random.nextInt(rangeMin) + rangeMax;
    }
    public String randomStringGen(int size) {
        int leftLimit = 97; // letter 'a'
        int rightLimit = 122; // letter 'z'
        Random random = new Random();
        StringBuilder buffer = new StringBuilder(size);
        for (int i = 0; i < size; i++) {
            int randomLimitedInt = leftLimit + (int)
                    (random.nextFloat() * (rightLimit - leftLimit + 1));
            buffer.append((char) randomLimitedInt);
        }
        return buffer.toString();
    }

    public void enterText(By byElement, Object text,int timeToWaitInSeconds)
    {
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(byElement));
            if(element!=null) {
                element.sendKeys(text.toString());
                log("Entered text " + text + " in text box with xpath " + byElement);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+byElement, ExtentColor.RED));
                Assert.fail ("Element not found with xpath "+byElement);
            }
        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }



    public void enterTextPassword(By byElement, Object text,int timeToWaitInSeconds,String elementName)
    {
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(byElement));
            element.sendKeys(text.toString());
            log("Entered text ******* in text box with name " + elementName);
        }
        catch (Exception e) {
            logger.fail("Failed to enter text in element "+elementName+ e);
            throw e;
        }
    }
    public void enterText(By byElement, Object text,int timeToWaitInSeconds,boolean clear)
    {
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(byElement));
            if(element!=null) {
                if(clear){
                element.clear();}
                element.sendKeys(text.toString());
                log("Entered text " + text + " in text box with xpath " + byElement);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+byElement, ExtentColor.RED));
                Assert.fail ("Element not found with xpath "+byElement);
            }
        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }


    public void enterTextAfterClick(By byElement, String text,int timeToWaitInSeconds)
    {
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(byElement));
            if(element!=null) {
                element.click();
                element.sendKeys(text);
                log("Entered text " + text + " in text box with xpath " + byElement);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+byElement, ExtentColor.RED));
                Assert.fail ("Element not found with xpath "+byElement);
            }
        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }

    public void enterTextAfterClickTab(By byElement, String text,int timeToWaitInSeconds)
    {
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(byElement));
            if(element!=null) {
                driver.findElement(byElement).click();
                driver.findElement(byElement).sendKeys(text);
                driver.findElement(byElement).sendKeys(Keys.TAB);
                log("Entered text " + text + " in text box with xpath " + byElement);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+byElement, ExtentColor.RED));
                Assert.fail ("Element not found with xpath "+byElement);
            }
        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }

    public void enterTextAfterClickTab(By byElement, String text,int timeToWaitInSeconds,Boolean clear)
    {
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(byElement));
            if(element!=null) {
                if(clear){
                    element.clear();
                }
                driver.findElement(byElement).click();
                driver.findElement(byElement).sendKeys(text);
                driver.findElement(byElement).sendKeys(Keys.TAB);
                log("Entered text " + text + " in text box with xpath " + byElement);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+byElement, ExtentColor.RED));
                Assert.fail ("Element not found with xpath "+byElement);
            }
        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }

    public void sendKeys(By byElement, Keys key,int timeToWaitInSeconds)
    {
        try{
                driver.findElement(byElement).sendKeys(key);
                log("sendkeys " + key);
        }
        catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }

    public void sendKeys(By byElement, CharSequence... keys) {
        try {
            //highlightElement(byElement,3);
            driver.findElement(byElement).sendKeys(keys);
            log("sendKeys " + Arrays.toString(keys));
        } catch (Exception e) {
            logger.fail("Failed to send keys to element with locator " + byElement + ": " + e);
            throw e;
        }
    }

    public void enterTextAfterClickWithWait(By byElement, String text,int timeToWaitInSeconds)
    {
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(byElement));
            if(element!=null) {
                element.click();
                wait.until(ExpectedConditions.elementToBeClickable(byElement)).sendKeys(text);
                log("Entered text " + text + " in text box with xpath " + byElement);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+byElement, ExtentColor.RED));
                Assert.fail ("Element not found with xpath "+byElement);
            }
        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }
    public void navigateBack(){
        driver.navigate().back();
        // Deliberate backwards navigation: any element failure that follows is a page/navigation
        // issue, not a broken locator, so flag it for the page-mismatch guard.
        ScenarioContext.markBackNavigation();
        log("Navigate Back to hide keyboard");
    }

    public void enterTextAfterClick(By byElement, String text,int timeToWaitInSeconds,boolean clear)
    {
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(byElement));
            if(element!=null) {
                if(clear)
                {
                    element.clear();
                }
                element.click();
                element.sendKeys(text);
                log("Entered text " + text + " in text box with xpath " + byElement);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+byElement, ExtentColor.RED));
                Assert.fail ("Element not found with xpath "+byElement);
            }
        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }



    public void enterTextAfterClick(By byElement, String text,String elementName,int timeToWaitInSeconds,boolean clear)
    {
        WebElement element;
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            element = wait.until(ExpectedConditions.elementToBeClickable(byElement));
                if(clear)
                {
                    element.clear();
                }
                element.click();
                element.sendKeys(text);
                log("Entered text " + text + " in text box with element name " + elementName);
        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+" Exception "+e.getMessage());
            Assert.fail ("Element not found  "+elementName);
        }
    }
    public void click(AppiumBy elementToClick)
    {
        try {
            if(driver.findElements(elementToClick).size()>0) {
                driver.findElement(elementToClick).click();
                log("Clicked element : "+ elementToClick);
            }
            else
            {
                logger.log(Status.FAIL, MarkupHelper.createLabel( "Element not found with xpath "+elementToClick, ExtentColor.RED));
                Assert.fail("Element not found with xpath "+elementToClick);
            }

        } catch (Exception e) {
            logger.fail("Failed to click control with xpath "+elementToClick+  e);
            throw e;
        }
    }

    public void clickElementWithText(String text,int waitTime){
            By by = By.xpath("(//*[text()='"+text+"'])[1]");
            click(by,waitTime);
    }

    public Boolean findTicketFieldRuleReturnBool(String fieldName,String display,String defaultValue){
        if(defaultValue==null){
            defaultValue="NO";
        }
        By by = By.xpath("//td/*[text()='"+fieldName+"']/parent::td/following-sibling::td/*[text()='"+display+"']/parent::td/following-sibling::td/*[text()='"+defaultValue+"']");
        int count = findAndReturnElementsCount(by);
        return findAndReturnElementsCount(by)>0;
    }

    public void clickElementWithTextActions(String text,int waitTime){
        By by = By.xpath("(//*[text()='"+text+"'])[1]");
        commonActionClick(by,waitTime);
    }
    public void clickElementWithContainsText(String text,int waitTime){
        commonFindAndClick(By.xpath("//*[contains(text(),'"+text+"')]"),waitTime);
    }
    public void clickElementWithContainsTextNative(String text,int waitTime){
        commonFindAndClick(By.xpath("//*[contains(@text,'"+text+"')]"),waitTime);
    }

    public void clickElementWithContainsTextNative(String text,String elementName,int waitTime){
        click(By.xpath("//*[contains(@text,'"+text+"')]"),elementName,waitTime);
    }
    public boolean verifyRulePresent(String areaChecked,String fieldName){
        if(fieldName.contains(" ")){
            fieldName=fieldName.replace(" ","");
        }
        if(fieldName.contains("  ")){
            fieldName=fieldName.replace("  ","");
        }
        if(fieldName.equals("AviationCallOutCharge")){
            fieldName="AviationCalloutCharge";
        }
        if(fieldName.equals("AviationOverWingServiceFee")){
            fieldName="AviationOverwingServiceFee";
        }
        return verifyElementShownAndClickable(By.xpath("//*[@aria-checked='"+areaChecked+"' and contains(@id,'tc"+fieldName+"')]"),5);
    }
    public boolean verifyRuleMessagePrompt(String fieldName){
        return verifyElementShownAndClickable(By.xpath("//*[text()='"+fieldName+" enabled by default for this ticket. Do you want to continue?']"),10);
    }
    public boolean verifyRuleNotPresent(String fieldName){
        if(fieldName.contains(" ")){
            fieldName=fieldName.replace(" ","");
        }
        if(fieldName.contains("  ")){
            fieldName=fieldName.replace("  ","");
        }
      return findAndReturnElementsCount(By.xpath("//*[contains(@id,'ticketCaptureDetails--tc"+fieldName+"Id')]"))==0;
    }
    public void actionClickElementWithContainsText(String text,int waitTime){
        commonActionClick(By.xpath("//*[contains(text(),'"+text+"')]"),waitTime);
    }
    public void clickElementWithContainsText(String xpath,String text,int waitTime){
        By by = By.xpath(xpath+"[contains(text(),'"+text+"')]");
        commonFindAndClick(by,waitTime);
    }

    public void clickElementWithContainsTextWithAnd(String xpath,String text,int waitTime){
        By by = By.xpath(xpath+"contains(text(),'"+text+"')]");
        scrollElementIntoViewWeb(by,5);
        commonFindAndClick(by,waitTime);
    }

    public void clickElementWithText(String xpath,String text,int waitTime){
        By by = By.xpath(xpath+"[text()='"+text+"']");
        commonFindAndClick(by,waitTime);
    }

    public void moveAndClickClickElementWithText(String xpath,String text,int waitTime){
        By by = By.xpath(xpath+"[text()='"+text+"']");
        scrollElementIntoViewWeb(by,5);
        hardWait(2000);
        click(by,5);
    }
    public void clickElementWithText(String text,int waitTime,String htmlIdentifier){

        By by = By.xpath("(//"+htmlIdentifier+"[text()='"+text+"'])[1]");
        click(by,waitTime);
    }

    public void clickElementWithTextNative(String text,int waitTime,String htmlIdentifier){
        By by = By.xpath("(//"+htmlIdentifier+"[@text='"+text+"'])[1]");
        click(by,waitTime);
    }

    public By returnByWithText(String text){
        return By.xpath("(//*[text()='"+text+"'])[1]");
    }

    public void clickElementWithTextNative(String text,int waitTime){
        By by = By.xpath("(//*[@text='"+text+"'])[1]");
        click(by,waitTime);
    }

    public void clickElementWithTextNativeAndWeb(String text,int waitTime)
    {
        By byNative = By.xpath("(//*[@text='"+text+"'])[1]");
        By byWeb = By.xpath("(//*[text()='"+text+"'])[1]");
        setAppContextNative();
        if(findAndReturnElementsCount(byNative)>0)
        {
        click(byNative,waitTime);
        }
        setAppContextWeb();
        if(findAndReturnElementsCount(byWeb)>0)
        {
            click(byWeb,waitTime);
        }
        setAppContextNative();
    }


    public boolean findElementWithTextReturnBool(String text,int waitTime){
        By by = By.xpath("//*[text()='"+text+"']");
        hardWait(waitTime);
        if(driver.findElements(by).size()>0)
        {
            log("Found Element with text: "+by);
        }
       return driver.findElements(by).size()>0;
    }
    public boolean findElementWithValueReturnBool(String text,int waitTime){
        By by = By.xpath("//*[@value='"+text+"']");
        if(driver.findElements(by).size()>0)
        {
            log("Found Element with text: "+by);
        }
        return driver.findElements(by).size()>0;
    }
    public boolean findElementWithTextReturnBool(String text){
        By by = By.xpath("(//*[text()='"+text+"'])[1]");
        if(driver.findElements(by).size()>0)
        {
            log("Element found with text "+text);
        }
        else
        {
            logger.warning("Element not found with text "+text);
        }
        return driver.findElements(by).size()>0;
    }

    public boolean verifyElementWithTextShown(String text){
        By by = By.xpath("(//*[@text='"+text+"'])[1]");
        if(driver.findElements(by).size()>0)
        {
            log("Element found with text "+text);
        }
        else
        {
            logger.warning("Element not found with text "+text);
        }
        return driver.findElements(by).size()>0;
    }

    public boolean findElementContainsTextReturnBool(String text){
        By by = By.xpath("//*[text()='"+text+"']");
        if(driver.findElements(by).size()>0)
        {
            log("Element found with text "+text);
        }
        else
        {
            logger.warning("Element not found which contains text "+text);
        }
        return driver.findElements(by).size()>0;
    }


    public boolean findElementNativeContainsTextReturnBool(String text){
        By by = By.xpath("//*[contains(@text,'"+text+"')]");
        if(driver.findElements(by).size()>0)
        {
            log("Element found with text "+text);
        }
        else
        {
            log("Element not found with text "+text);
        }
        return driver.findElements(by).size()>0;
    }

    public By findElementNativeContainsTextReturnElement(String text){
        return By.xpath("//*[contains(@text,'"+text+"')]");
    }

    public By findElementNativeTextReturnElement(String text){
        return By.xpath("//*[(@text='"+text+"')]");
    }

    public By findElementWebContainsTextReturnElement(String text){
        return By.xpath("//*[contains(text(),'"+text+"')]");
    }

    public boolean findElementNativeContainsTextReturnBoolWithoutWarn(String text){
        By by = By.xpath("//*[contains(@text,'"+text+"')]");
        if(driver.findElements(by).size()>0)
        {
            log("Element found with text "+text);
        }
        else
        {
            log("Element not found with text "+text);
        }
        return driver.findElements(by).size()>0;
    }



    public void hardWait(int millSec)
    {
        try {
            Thread.sleep(millSec);
            log("Hard wait in milli sec "+millSec);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    public String findElementGetAttribute(WebElement elementToFind,String attribute){
        if(elementToFind.isDisplayed()) {
            String value = elementToFind.getAttribute(attribute);
            log("Successfully retrieved attribute '" + attribute + "' with value: " + value);
            return value;
        }
        else {
            log("Element is not visible. Failed to retrieve attribute: " + attribute);
            Assert.fail("Failed to find the control or attribute: " + attribute);
            return null;
        }
    }

    public String findElementGetTextAttribute(By elementToFind){
        if(driver.findElements(elementToFind).size()>0)
        {
            log("Successfully retrieved attribute text with value: " + driver.findElement(elementToFind).getAttribute("text"));
            return driver.findElement(elementToFind).getAttribute("text");
        }
        else
        {
            log("Element is not visible. Failed to retrieve attribute text");
            Assert.fail("Failed to fimd the control with xpath"+elementToFind);
            return null;
        }
    }

    public String findElementGetAttribute(By elementToFind, String attribute){
        if(driver.findElements(elementToFind).size()>0)
        {
            log("Successfully retrieved attribute '" + attribute + "' with value: " + driver.findElement(elementToFind).getAttribute(attribute));
            return driver.findElement(elementToFind).getAttribute(attribute);
        }
        else
        {
            log("Element is not visible. Failed to retrieve attribute: " + attribute);
            Assert.fail("Failed to find the control with xpath"+elementToFind);
            return null;
        }
    }

    public void findElementGetText(String text, String message){
        verifyResult(findElementContainsTextReturnBool(text),message);
    }

    public String findElementGetText(By elementToFind){
        if(driver.findElements(elementToFind).size()>0)
        {
            String text = driver.findElement(elementToFind).getText();
            String browser = ScenarioContext.getCurrentBrowser();
            if (browser != null && browser.equalsIgnoreCase("safari"))
            {
                text = normalizeText(text);
            }
            log("Found the element with text: '" + text + "'");
            return text;
        }
        else
        {
            log("Element not visible. Failed to find the text: ");
            Assert.fail("Failed to find the control with xpath"+elementToFind);
            return null;
        }
    }

    public static String  normalizeText(String text) {
        text=  text.replace(". ",".");
        text= text.replaceAll("\"", "").trim();
        return text.replaceAll("\\s+", " ").trim();
    }

    public boolean compareRemoveNewlineEqualsChromeSafari(String actual, String expected)
    {
        expected = normalizeNewLine(expected);
        actual = normalizeNewLine(actual);
        actual=normalizeText(actual);
        expected=normalizeText(expected);
        log("expected text"+expected);

        return actual.equals(expected);
    }

    public static String normalizeNewLine(String text) {
        return text.replaceAll("\\n+", " ").trim();
    }

    public String findElementGetText(By elementToFind, Object context){

        if(driver.findElements(elementToFind).size()>0)
        {
            String text = driver.findElement(elementToFind).getText();
            String browser = ScenarioContext.getCurrentBrowser();
            if (browser != null && browser.equalsIgnoreCase("safari"))
            {
                text = normalizeText(text);
            }
            log("Found the element with text: '" + text + "'");
            return text;
        }
        else
        {
            log("Element not visible. Failed to find the text: ");
            Assert.fail("Failed to find the control with xpath"+elementToFind);
            return null;
        }
    }


    public String findElementGetText(WebElement elementToFind,String elementName){
        if(elementToFind.isDisplayed()) {
            String text = elementToFind.getText().trim();
            log("Successfully found the control: '" + elementName + "' with text: '" + text + "'");
            return text;
        } else {
            log("Element not visible. Failed to find the control: " + elementName);
            Assert.fail("Failed to find the control: " + elementName);
            return null;
        }

    }


    public String getTimeInFormatAndRemove(String format,String timezone, String separator){
        String time = getCurrentDateTimeAsString(format,timezone);
        return time.replace(separator,"");
    }

    public String getDateInFormatAndRemove(String format,String timezone, String separator){
        String time = getCurrentDateTimeAsString(format,timezone);
        return time.replace(separator,"");
    }

    public String getTimeInFormatAndRemove(String format,String timezone, String separator,int addTimeInMins){
        String time = getCurrentDateTimeAsString(format,timezone,addTimeInMins);
        return time.replace(separator,"");
    }





    public void clickElementWithAttributeWhichContainsText(String attribute,String text){
        try {
            By byClickElement = By.xpath("//*[contains(@"+attribute+",'"+text+"')]");
            click(byClickElement);
        } catch (Exception e) {
            Assert.fail("Exception in login {}",e);
            throw e;
        }
    }

    public boolean findElementWithTextInListWithIndex(String xpathExpression,String text,int index){
            By byText = By.xpath(xpathExpression+index+"')]//*[contains(text(),'"+text+"')])[1]");
            verifyResult(driver.findElements(byText).size()>0,"Element verified with text"+text);
            return driver.findElements(byText).size()>0;
    }

    public void findTicketNumberVerifyShown(String ticketNumber){
        setAppContextNative();
      By byXpath=By.xpath("//android.widget.TextView[@text='"+ticketNumber+"' and contains(@resource-id,'Table')]");
      verifyResult(driver.findElements(byXpath).size()>0,"Ticket number is shown "+ticketNumber);
    }

    public void findTicketNumberVerifyShown(String ticketNumber,String resourceId){
        setAppContextNative();
        By byXpath=By.xpath("//android.widget.TextView[@text='"+ticketNumber+"' and contains(@resource-id,"+resourceId+")]");
        verifyResult(driver.findElements(byXpath).size()>0,"Ticket number is shown "+ticketNumber);
        click(byXpath);
    }
    public void findTicketNumberVerifyShownClick(String ticketNumber){
        By byXpath=By.xpath("//android.widget.TextView[@text='"+ticketNumber+"' and contains(@resource-id,'allTickets--ticketsTable-0')]");
        verifyResult(driver.findElements(byXpath).size()>0,"Ticket number is shown "+ticketNumber);
        driver.findElement(byXpath).click();
    }

    public void findTicketNumberVerifyNotShown(String ticketNumber){
        By byXpath=By.xpath("//android.widget.TextView[@text='"+ticketNumber+"' and contains(@resource-id,'allTickets--ticketsTable-0')]");
        verifyResult(driver.findElements(byXpath).size()==0,"Ticket number is not shown "+ticketNumber);
    }




    public boolean findElementWithTextInTableWithIndex(String xpathExpression,String text,int index){
        By byText = By.xpath(xpathExpression+index+"]/td[2]//*[contains(text(),'"+text+"')]");
        verifyResult(driver.findElements(byText).size()>0,"Element verified with text"+text);
        return driver.findElements(byText).size()>0;
    }

    public void verifyResult(Boolean condition, String message)
    {
        if(condition)log(message);
        else Assert.fail("Condition not satisfied for message  -: "+message);
    }

    public void verifyConditionPrintMessageWarning(Boolean condition,String message)
    {
        if(condition) log(message);
        else logWarning("Condition not satisfied for message "+message);
    }


    public String getCurrentDateTimeAsString(String format,String timeZone) {
        DateFormat dateFormat = new SimpleDateFormat(format);
        dateFormat.setTimeZone(TimeZone.getTimeZone(timeZone));
        Date date = new Date();
        return dateFormat.format(date);
    }
    public String getCurrentDateTimeAsString(String format,String timeZone,int addTimeMinutes) {
        DateFormat dateFormat = new SimpleDateFormat(format);
        dateFormat.setTimeZone(TimeZone.getTimeZone(timeZone));
        Date date = new Date();
        Calendar timeObject = Calendar.getInstance();
        timeObject.add(Calendar.MINUTE, addTimeMinutes);
        return dateFormat.format(timeObject.getTime());
    }

    public String getPastFutureDateTimeAsString(String format,String timeZone,int addTimeMonths) {
        DateFormat dateFormat = new SimpleDateFormat(format);
        dateFormat.setTimeZone(TimeZone.getTimeZone(timeZone));
        Date date = new Date();
        Calendar timeObject = Calendar.getInstance();
        timeObject.add(Calendar.MONTH, addTimeMonths);
        return dateFormat.format(timeObject.getTime());
    }

    public String getPastFutureDateTimeAsStringDay(String format,String timeZone,int addDays) {
        DateFormat dateFormat = new SimpleDateFormat(format);
        dateFormat.setTimeZone(TimeZone.getTimeZone(timeZone));
        Date date = new Date();
        Calendar timeObject = Calendar.getInstance();
        timeObject.add(Calendar.DATE, addDays);
        return dateFormat.format(timeObject.getTime());
    }


    public String getCurrentDateTimeAsStringAddDays(String format,String timeZone,int addDays) {
        DateFormat dateFormat = new SimpleDateFormat(format);
        dateFormat.setTimeZone(TimeZone.getTimeZone(timeZone));
        Calendar timeObject = Calendar.getInstance();
        timeObject.add(Calendar.DATE, addDays);
        return dateFormat.format(timeObject.getTime());
    }

    public FileInputStream getFileInputStreamFromDownloadPathAs(String downloadPath, String fileName)
    {
        hardWait(7000);
        FileInputStream input;
        File dir = new File(downloadPath);
        //Change to Agent User id while commit
        FilenameFilter txtFileFilter = (dir1, name) -> name.startsWith(fileName);
        File[] files = dir.listFiles(txtFileFilter);
        Assert.assertNotNull(files);
        if (files.length > 0) {
            logger.info("File Downloaded successfully");
        } else {
            logger.fail("File not downloaded successfully :");

        }
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        try {
             input = new FileInputStream(downloadPath + "//" + files[0].getName());
        } catch (FileNotFoundException e) {
            throw new RuntimeException(e);
        }
        return input;
    }

    public void switchToFrame(By iframeLocator, String frameName) {
        try {
            WebElement iframe = driver.findElement(iframeLocator);
            driver.switchTo().frame(iframe);
            log("Successfully switched to iframe: " + frameName);
        } catch (Exception e) {
            log("Failed to switch to iframe: " + frameName + " - " + e.getMessage());
        }
    }

    public void enterTextWithSelectAll(By byElement, Object text,int timeToWaitInSeconds)
    {
        try {
            WebDriverWait wait = new WebDriverWait(driver,Duration.ofSeconds(timeToWaitInSeconds));
            WebElement element = wait.until(ExpectedConditions.elementToBeClickable(byElement));

            JavascriptExecutor js = (JavascriptExecutor) driver;
            js.executeScript("arguments[0].value = arguments[1]; arguments[0].dispatchEvent(new Event('input', { bubbles: true }));", element, text);
//            element.sendKeys(Keys.chord(Keys.CONTROL, "a"));
//            //hardWait(1000);
//            element.sendKeys(text.toString());
            log("Entered text " + text + " in text box with xpath " + byElement);
        }
        catch (Exception e) {
            logger.fail("Failed to click control with xpath "+byElement+ e);
            throw e;
        }
    }
    public void moveAndClickElement(By by, int waitTime){
        scrollElementIntoViewWeb(by,waitTime);
        hardWait(1000);
        click(by,5);
    }

    public void moveAndClickElement(By by, String elementName, int waitTime){
        scrollElementIntoViewWeb(by,waitTime,elementName);
        hardWait(1000);
        click(by,elementName,5);
    }

    public void switchToDefaultContent() {
        try {
            driver.switchTo().defaultContent();
            log("Switched back to default content.");
        } catch (Exception e) {
            log("Failed to switch back to default content: " + e.getMessage());
        }
    }


    public Map<String,String> getDownloadedExcelDataForUniqueID(FileInputStream input,String uniqueId, String sheetName,int rowNumberColumnNames,int uniqueColumnNumber,String[] sequenceColumns) throws IOException {

        Map<String, String> rowMap = new HashMap<>();
        String[] columnNames = null;
        boolean result=false;
        int count = 0;
        int columnNameCounter=0;

        XSSFWorkbook wb = new XSSFWorkbook(input);
        Sheet excelSheet = wb.getSheet(sheetName);

        for (Row row : excelSheet)
        {if (count == rowNumberColumnNames) {
                int columnCount = row.getLastCellNum() - row.getFirstCellNum();
                columnNames = new String[columnCount];
                for (Cell cell : row) {
                    columnNames[columnNameCounter] = cell.toString();
                    columnNameCounter++;
                }
                verifyResult(Arrays.equals(columnNames, sequenceColumns),"Column sequence matched actual "+ Arrays.toString(columnNames) +" expected "+ Arrays.toString(sequenceColumns));
                count++;
            }
            else if(count>rowNumberColumnNames)
            {for (Cell cell : row)
                {
                    if(uniqueId.equals(row.getCell(uniqueColumnNumber).getStringCellValue()))
                    {
                        if(cell.getCellType()!= CellType.BLANK){
                            if(cell.getCellType()==CellType.STRING) {
                                assert columnNames != null;
                                rowMap.put(columnNames[cell.getColumnIndex()], cell.toString());
                            }
                            else if(cell.getCellType()==CellType.NUMERIC) {
                                assert columnNames != null;
                                rowMap.put(columnNames[cell.getColumnIndex()], Integer.toString((int) cell.getNumericCellValue()));
                            }
                            else
                                Assert.fail("Data provided in excel is not in correct format");
                        }
                        else
                        {
                            assert columnNames != null;
                            rowMap.put(columnNames[cell.getColumnIndex()], "");
                        }
                        result = true;
                        //cellCount++;
                    }
                }
            }
            if(result)
                break;
            count++;
        }
        Assert.assertTrue(result,"Unique Id :"+ uniqueId + " not found in excel sheet ");


        return rowMap;
    }
/*    public Map<String,String> getDownloadedExcelDataForUniqueID(FileInputStream input,String uniqueId, String sheetName,int rowNumberColumnNames,int uniqueColumnNumber) throws IOException {

        Map<String, String> rowMap = new HashMap<>();
        String[] columnNames = null;
        boolean result=false;
        int count = 0;
        int columnNameCounter=0;

        XSSFWorkbook wb = new XSSFWorkbook(input);
        Sheet excelSheet = wb.getSheet(sheetName);

        for (Row row : excelSheet)
        {if (count == rowNumberColumnNames) {
            int columnCount = row.getLastCellNum() - row.getFirstCellNum();
            columnNames = new String[columnCount];
            for (Cell cell : row) {
                columnNames[columnNameCounter] = cell.toString();
                columnNameCounter++;
            }
            count++;
        }
        else if(count>rowNumberColumnNames)
        {for (Cell cell : row)
        {
            if(uniqueId.equals(row.getCell(uniqueColumnNumber).getStringCellValue()))
            {
                if(cell.getCellType()!= CellType.BLANK){
                    if(cell.getCellType()==CellType.STRING) {
                        assert columnNames != null;
                        rowMap.put(columnNames[cell.getColumnIndex()], cell.toString());
                    }
                    else if(cell.getCellType()==CellType.NUMERIC) {
                        assert columnNames != null;
                        rowMap.put(columnNames[cell.getColumnIndex()], Integer.toString((int) cell.getNumericCellValue()));
                    }
                    else
                        Assert.fail("Data provided in excel is not in correct format");
                }
                else
                {
                    assert columnNames != null;
                    rowMap.put(columnNames[cell.getColumnIndex()], "");
                }
                result = true;
                //cellCount++;
            }

        }
        }
            if(result)
                break;
            count++;
        }
        Assert.assertTrue(result,"Unique Id :"+ uniqueId + " not found in excel sheet ");


        return rowMap;
    }*/
   /* public Boolean verifyDownloadedExcelColumnSequence(FileInputStream input,String[] sequence, String sheetName,int rowNumberColumnNames) throws IOException {
        Map<String, String> rowMap = new HashMap<>();
        String[] columnNames = null;
        boolean result = false;
        int count = 0;
        int columnNameCounter = 0;

        XSSFWorkbook wb = new XSSFWorkbook(input);
        Sheet excelSheet = wb.getSheet(sheetName);
        for (Row row : excelSheet) {
            if (count == rowNumberColumnNames) {
                int columnCount = row.getLastCellNum() - row.getFirstCellNum();
                columnNames = new String[columnCount];
                for (Cell cell : row) {
                   verifyConditionPrintMessage(Objects.equals(sequence[columnNameCounter], cell.toString()),"Column sequence matched actual "+ cell +" Expected "+sequence[columnNameCounter]);
                    columnNameCounter++;
                }
                break;
            }
            Assert.assertTrue(result, "Sequence not correct Expected :" + sequence + " Actual :" + columnNames);
        }
        return result;
    }*/
    public String getProperty(String propertyName) {
        return properties.readProperty(propertyName);
    }

    public void clickShadowElement(By cssShadowElement,By cssElementToClick, String elementName){
        // Locate the shadow host element
        WebElement shadowHost = driver.findElement(cssShadowElement);
        SearchContext shadowRoot = shadowHost.getShadowRoot();
        // 3. Now find elements inside the shadow root
        WebElement acceptButton = shadowRoot.findElement(cssElementToClick);
        // Click the button
        acceptButton.click();
        log("Clicked shadow element with name "+elementName);
    }

    public void validateButtonIsDisabled(By buttonLocator, String buttonName) {
        String disabledAttr = findElementGetAttribute(buttonLocator,"disabled");
        if (disabledAttr != null) {
            log(buttonName + " button is present and disabled as expected.");
        } else {
            Assert.fail(buttonName + " button is enabled but expected to be disabled.");
        }
    }

    public void clickShadowElementWithWait(By cssShadowElement,By cssElementToClick, String elementName,int hardWaitInMilliSec){
        List<WebElement> shadowHost;
        int count =0;
        do {
            // Locate the shadow host element
             shadowHost = driver.findElements(cssShadowElement);
             hardWait(hardWaitInMilliSec);
             count++;
        }while( shadowHost.size()==0 && count <=15);
        SearchContext shadowRoot = shadowHost.get(0).getShadowRoot();
        WebElement acceptButton = shadowRoot.findElement(cssElementToClick);
        acceptButton.click();
        log("Clicked shadow element with name "+elementName);
    }

   public void performDragAndDrop(By source, By target, int pauseWaitInMillis) {
       try {
           new Actions(driver)
                   .clickAndHold(findElementReturnElement(source,30,"Source Element"))
                   .pause(Duration.ofMillis(pauseWaitInMillis))
                   .moveToElement(findElementReturnElement(target,30,"Source Element"))
                   .pause(Duration.ofMillis(pauseWaitInMillis))
                   .release()
                   .build()
                   .perform();
           log("Drag and drop successful.");
       } catch (Exception e) {
           log("Drag and drop failed: " + e.getMessage());
           Assert.fail("Drag and drop failed.");
       }
   }

    // public void performDragAndDrop(By source, By target, int pauseWaitInMillis)
    // {
    //     try {
    //         JavascriptExecutor js = (JavascriptExecutor) driver;
    //         String script =
    //                 "function sleep(ms) { return new Promise(resolve => setTimeout(resolve, ms)); }" +
    //                         "async function triggerDragAndDrop(dragElem, dropElem, delay) {" +
    //                         "  const dataTransfer = new DataTransfer();" +
    //                         "  dragElem.dispatchEvent(new DragEvent('dragstart', { dataTransfer }));" +
    //                         "  dragElem.dispatchEvent(new DragEvent('drag', { dataTransfer }));" +
    //                         "  await sleep(delay);" +  // 🕒 pause before drop
    //                         "  dropElem.dispatchEvent(new DragEvent('dragenter', { dataTransfer }));" +
    //                         "  dropElem.dispatchEvent(new DragEvent('dragover', { dataTransfer }));" +
    //                         "  await sleep(delay);" +  // 🕒 optional extra pause
    //                         "  dropElem.dispatchEvent(new DragEvent('drop', { dataTransfer }));" +
    //                         "  dragElem.dispatchEvent(new DragEvent('dragend', { dataTransfer }));" +
    //                         "}" +
    //                         "triggerDragAndDrop(arguments[0], arguments[1], arguments[2]);";

    //         js.executeScript(script,findElementReturnElement(source,5,"source"), findElementReturnElement(target,5,"target"), pauseWaitInMillis);
    //         log("Drag and drop successful.");
    //     } catch (Exception e) {
    //         log("Drag and drop failed: " + e.getMessage());
    //         Assert.fail("Drag and drop failed.");
    //     }
    // }


//    public List<String> getSortedList(List<String> originalList, String sortOrder) {
//        List<String> sortedList = new ArrayList<>(originalList);
//        if ("ascending".equalsIgnoreCase(sortOrder)) {
//            sortedList.sort(Comparator.naturalOrder());
//        } else if ("descending".equalsIgnoreCase(sortOrder)) {
//            sortedList.sort(Comparator.reverseOrder());
//        } else {
//            throw new IllegalArgumentException("Invalid sort order: " + sortOrder);
//        }
//        return sortedList;
//    }

    public List<String> getSortedList(List<String> originalList, String sortOrder) {
        List<String> sortedList = new ArrayList<>(originalList);
        Comparator<String> comparator = (a, b) -> {
            boolean aIsNumber = a.matches("-?\\d+(\\.\\d+)?"); // handles int & decimal
            boolean bIsNumber = b.matches("-?\\d+(\\.\\d+)?");
            if (aIsNumber && bIsNumber) {
                // Compare as numbers
                Double numA = Double.parseDouble(a);
                Double numB = Double.parseDouble(b);
                return numA.compareTo(numB);
            } else if (!aIsNumber && !bIsNumber) {
                // Compare as text
                return a.compareToIgnoreCase(b);
            } else {
                // Mixed values → numbers come first
                return aIsNumber ? -1 : 1;
            }
        };
        if ("ascending".equalsIgnoreCase(sortOrder)) {
            sortedList.sort(comparator);
        } else if ("descending".equalsIgnoreCase(sortOrder)) {
            sortedList.sort(comparator.reversed());
        } else {
            throw new IllegalArgumentException("Invalid sort order: " + sortOrder);
        }
        return sortedList;
    }

    public void moveToElement(WebElement element, String elementName) {
        try {
            new Actions(driver).moveToElement(element).perform();
            log("Moved to element: " + elementName);
        } catch (Exception e) {
            log("Failed to move to element: " + elementName + ". Exception: " + e.getMessage());
            Assert.fail("Failed to move to element: " + elementName);
        }
    }

    public void moveToElement(By elementToFind, String elementName) {
        // try {
        //     WebElement element = findElementReturnElement(elementToFind, 2, elementName);
        //     // Scroll element into view centered
        //     ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block: 'center'});", element);
        //     // Dispatch focus + mouse events with coordinates
        //     String script =
        //             "var elem = arguments[0];" +
        //                     "elem.focus();" +
        //                     "var rect = elem.getBoundingClientRect();" +
        //                     "['mouseenter', 'mouseover', 'mousemove'].forEach(function(eventType) {" +
        //                     "  var event = new MouseEvent(eventType, {" +
        //                     "    view: window," +
        //                     "    bubbles: true," +
        //                     "    cancelable: true," +
        //                     "    clientX: rect.left + 5," +  // +5 offset inside element
        //                     "    clientY: rect.top + 5" +
        //                     "  });" +
        //                     "  elem.dispatchEvent(event);" +
        //                     "});";
        //     ((JavascriptExecutor) driver).executeScript(script, element);
        //     log("Hovered on element using JS: " + elementName);
        //     // Small wait to allow dropdown to appear
        //     Thread.sleep(500);
        // } catch (Exception e) {
        //     log("Failed to move to element: " + elementName + ". Exception: " + e.getMessage());
        //     Assert.fail("Failed to move to element: " + elementName);
        // }






       try {
           new Actions(driver).moveToElement(findElementReturnElement(elementToFind,2,elementName)).build().perform();
           log("Moved to element: " + elementName);
       } catch (Exception e) {
           log("Failed to move to element: " + elementName + ". Exception: " + e.getMessage());
           Assert.fail("Failed to move to element: " + elementName);
       }
    }

    public String switchToNewWindow(String originalWindowHandle, int timeoutInSeconds) {
        new WebDriverWait(driver, Duration.ofSeconds(timeoutInSeconds))
                .until(d -> d.getWindowHandles().size() > 1);
        for (String handle : driver.getWindowHandles()) {
            if (!handle.equals(originalWindowHandle)) {
                driver.switchTo().window(handle);
                log("Switched to new window/tab: " + driver.getTitle());
                return handle;
            }
        }
        throw new RuntimeException("New window not found after waiting for " + timeoutInSeconds + " seconds.");
    }

    public String getPseudoElementContent(String cssSelector, String pseudoElement) {
        JavascriptExecutor js = (JavascriptExecutor) driver;
        String script = "return window.getComputedStyle("
                + "document.querySelector('" + cssSelector + "'), '" + pseudoElement + "')"
                + ".getPropertyValue('content');";
        return (String) js.executeScript(script);
    }

    public void pressEnter(Keys key) {
        try {
            Actions actions = new Actions(driver);
            actions.sendKeys(key).perform();
            log("Pressed Keyboard Enter key successfully.");
        } catch (Exception e) {
            log("Failed to press Keyboard Enter key: " + e.getMessage());
        }
    }

    public void waitForPageLoadComplete() {
        new WebDriverWait(driver, Duration.ofSeconds(20)).until(
                webDriver -> ((JavascriptExecutor) webDriver)
                        .executeScript("return document.readyState").equals("complete")
        );
    }


    //endregion

}

