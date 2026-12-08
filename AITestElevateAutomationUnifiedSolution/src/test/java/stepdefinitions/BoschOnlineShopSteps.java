package stepdefinitions;

import io.cucumber.java.en.*;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.bosch.automation.testbase.ScenarioContext;
import pageobjects.pagesweb.HomePage;
import pageobjects.pagesweb.SignInPage;
import pageobjects.pagesweb.CommonMethods;
import org.testng.Assert;

/**
 * Step Definitions for: BoschOnlineShop.feature
 * Locators verified against the live site (https://www.bosch-home.in/) using Playwright MCP in headless mode.
 *
 * Pattern:
 * - UI control names (buttons, links, headings) are resolved to locators via the dynamic builders below
 * - Scenario Outline values (<...>) come from the Examples table and are used as-is
 * - Page objects instantiated via: new HomePage(ScenarioContext.getDriver(), ScenarioContext.getLogger(), null)
 */
public class BoschOnlineShopSteps {

    private static final Logger log = LoggerFactory.getLogger(BoschOnlineShopSteps.class);
    private static final int TIMEOUT = 10;

    // Verified locators (headless DOM inspection)
    private static final By BY_SEARCH_ICON = By.xpath("//button[@data-testid='search-icon']");
    private static final By BY_SEARCH_INPUT = By.xpath("//input[@placeholder='Type to search...']");

    // HEALED-OLD: private static final By BY_POST_CODE = By.xpath("//input[contains(@placeholder,'postal code') or contains(@placeholder,'Pin Code') or contains(@id,'pincode') or contains(@name,'pincode')]");
    // HEALED: applied via review dashboard on Mon Oct 12 06:29:34 IST 2026
    private static final By BY_POST_CODE = By.id("location-drawer-postal-code-input");
    private static final By BY_HOME_APPLIANCES = By.xpath("//div[normalize-space()='Home Appliances']");

    private HomePage homePage() {
        return new HomePage(ScenarioContext.getDriver(), ScenarioContext.getLogger(), null);
    }

    private SignInPage signInPage() {
        return new SignInPage(ScenarioContext.getDriver(), ScenarioContext.getLogger(), null);
    }

    /** Clickable button or link by visible name. 'Search' is an icon button, so it uses its data-testid. */
    private By clickableByName(String name) {
        if ("Search".equals(name)) {
            return BY_SEARCH_ICON;
        }
        return By.xpath("//*[self::button or self::a][normalize-space()='" + name + "']");
    }

    /** Heading / text element by visible name (used for page and message verification). */
    private By textByName(String name) {
        return By.xpath("//*[self::h1 or self::h2 or self::h3 or self::p or self::div][normalize-space()='" + name + "']");
    }

    /** Text input for a field name used in the Scenario Outline steps. */
    private By inputByField(String field) {
        switch (field) {
            case "Post Code":      return BY_POST_CODE;
            case "First Name":     return By.xpath("//input[@id='deliveryAddress.firstName']");
            case "Last Name":      return By.xpath("//input[@id='deliveryAddress.lastName']");
            case "House Number":   return By.xpath("//input[@id='deliveryAddress.houseNumber']");
            case "Building":       return By.xpath("//input[@id='deliveryAddress.building']");
            case "Street Name":    return By.xpath("//input[@id='deliveryAddress.streetName']");
            case "Floor number":   return By.xpath("//input[@id='deliveryAddress.floor']");
            case "City":           return By.xpath("//input[@id='deliveryAddress.city']");
            case "Mobile number":  return By.xpath("//input[@id='deliveryAddress.phone']");
            // HEALED-OLD: case "Email":          return By.xpath("//input[@id='deliveryAddress.emai']");
            // HEALED: applied via review dashboard on Mon Oct 12 06:30:09 IST 2026
            case "Email":          return By.cssSelector("[data-testid='configurable-form-input-deliveryAddress-email']");
            default:
                log.warn("Unmapped text field, using generic locator: " + field);
                return By.xpath("//input[contains(@placeholder,'" + field + "') or contains(@name,'" + field + "')]");
        }
    }

    /** Dropdown (combobox) button for a field name used in the Scenario Outline steps. */
    private By dropdownByField(String field) {
        switch (field) {
            case "Title":                                       return By.xpath("//button[@name='deliveryAddress.title']");
            case "Select if commercial lift is available":      return By.xpath("//button[@name='deliveryAddress.elevatorAvailable']");
            case "Please select your state or region":          return By.xpath("//button[@name='deliveryAddress.region']");
            default:
                log.warn("Unmapped dropdown, using generic locator: " + field);
                return By.xpath("//button[@role='combobox'][normalize-space()='" + field + "']");
        }
    }

    @Given("Bosch Online Shop page is opened")
    public void boschOnlineShopPageIsOpened() {
        // Hooks.navigateToAppUrl opens webUrlTest (https://www.bosch-home.in/); wait for the header to confirm the page loaded
        homePage().waitForElementToBeVisible(BY_HOME_APPLIANCES, TIMEOUT, "Home Appliances");
    }

    @When("user clicks on {string}")
    public void userClicksOnValue(String elementName) {
        if ("Accept all".equals(elementName)) {
            // Cookie banner is not shown in every session; click only when present
            if (homePage().findElementPresenceReturnBoolean(clickableByName(elementName), 5, elementName)) {
                homePage().click(clickableByName(elementName), elementName, TIMEOUT);
            } else {
                log.info("Cookie banner not displayed, skipping 'Accept all'");
            }
            return;
        }
        homePage().click(clickableByName(elementName), elementName, TIMEOUT);
    }

    @Then("user is able to see {string} page")
    public void userIsAbleToSeeValuePage(String elementName) {
        homePage().waitForElementToBeVisible(textByName(elementName), TIMEOUT, elementName);
    }

    @Then("user is able to see {string} under Showroom")
    public void userIsAbleToSeeValueUnderShowroom(String city) {
        By cityLocator = By.xpath("//p[contains(normalize-space(),'" + city + "')]");
        homePage().waitForElementToBeVisible(cityLocator, TIMEOUT, city);
    }

    @When("user searches {string} product")
    public void userSearchesValueProduct(String productName) {
        homePage().enterText(BY_SEARCH_INPUT, productName, TIMEOUT, "Search box");
        ScenarioContext.getDriver().findElement(BY_SEARCH_INPUT).sendKeys(Keys.ENTER);
    }

    @Given("user adds to cart {string} product")
    public void userAddsToCartValueProduct(String productName) {
        // Matches the first enabled 'Add to cart' button whose aria-label is the product name (feature text keeps its trailing space)
        By addToCart = By.xpath("//button[@data-testid='add-to-cart-button' and @aria-label='Add to cart " + productName + "' and not(@disabled)]");
        homePage().click(addToCart, "Add to cart " + productName, TIMEOUT);
    }

    // Field-identified pattern: quoted field name + Scenario Outline value
    @When("^user enters text in \"([^\"]*)\" as (.+)$")
    public void userEntersTextInValueAsValue(String fieldName, String value) {
        // 'value' comes from the Examples table - use as-is, no lookup needed
        if (value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        homePage().enterText(inputByField(fieldName), value, TIMEOUT, fieldName);
    }

    // Field-identified pattern: quoted field name + Scenario Outline value
    @When("^user selects dropdown \"([^\"]*)\" as (.+)$")
    public void userSelectsDropdownValueAsValue(String fieldName, String value) {
        // 'value' comes from the Examples table - use as-is, no lookup needed
        if (value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        homePage().click(dropdownByField(fieldName), fieldName, TIMEOUT);
        homePage().click(By.xpath("//*[@role='option'][normalize-space()='" + value + "']"), value, TIMEOUT);
    }

    @Then("user is able to see {string} button is disabled")
    public void userIsAbleToSeeValueButtonIs(String elementName) {
        By disabledButton = By.xpath("//button[normalize-space()='" + elementName + "' and @disabled]");
        boolean disabled = homePage().findElementPresenceReturnBoolean(disabledButton, TIMEOUT, elementName);
        Assert.assertTrue(disabled, "Expected '" + elementName + "' button to be disabled");
    }

}

