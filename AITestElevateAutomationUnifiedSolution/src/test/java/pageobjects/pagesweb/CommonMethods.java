package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.ITestContext;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class CommonMethods extends DriverActions {

    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public CommonMethods(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }


    By byChipsContainerLocator = By.xpath("//div[@class='css-np9o5a']");
    By byChipLocator = By.xpath("//div[@class='css-np9o5a']//div[@data-mui-internal-clone-element='true']//span");
    By byChipCountLocator = By.id("chipCount");
    By byChipsShowLess = By.xpath("//span[text()='See less']");
    By seeAllLocator = By.xpath("//span[contains(text(),'See all')]");
    By byStartDateInputLocator = By.cssSelector("input[date-range='start']");
    By byEndDateInputLocator = By.cssSelector("input[date-range='end']");
    By bySensorDropdownLocator = By.id("sensors-autocomplete");
    By byTableHeaderContainer = By.cssSelector("tr.dx-header-row");
    By byTableHeaderColumnLocator = By.cssSelector("tr.dx-header-row div.dx-datagrid-text-content span:first-of-type");
    By byAdminGridHeaderColumnLocator = By.cssSelector("tr.dx-header-row td");
    By bySearchBox = By.xpath("//input[@placeholder='Search in table' or @placeholder='Search...']");
    By byAdminTableHeaderColumnLocator = By.cssSelector("tr.dx-header-row div.dx-datagrid-text-content");
    By byColumnChooserCloseLocator = By.cssSelector(".dx-icon-close");
    By byColumnChooserList = By.xpath("//ul[@class='dx-treeview-node-container']");
    By byColumnChooserListValuesLocator = By.xpath("//ul[@class='dx-treeview-node-container']/*");
    By byColumnSortSubMenu = By.xpath("//div[contains(@class,'dx-submenu')]");
    By byColumnFilterIcon = By.xpath(".//span[contains(@class,'dx-header-filter')]");
    By byFilterPopup = By.cssSelector(".dx-dropdowneditor-overlay");
    By byAdminFilterPopup = By.cssSelector(".MuiPaper-root");
    By byColumnFilterPopup =By.xpath("//div[@aria-label='Filter options']");
    By byAdminPopupSearchContainer =By.xpath("//input[@aria-label='Search']");
    By byActionsDropdownListLocator=By.xpath("//ul[@role='listbox']");
    public Map<String, By> sortOptions = Map.of(
            "Ascending", By.xpath(".//span[contains(text(), 'Sort Ascending')]"),
            "Descending", By.xpath(".//span[contains(text(), 'Sort Descending')]"),
            "Clear Sorting", By.xpath(".//span[contains(text(), 'Clear Sorting')]")
    );
    By byAdminFleetsSitesTableHeaderLocator= By.xpath("//tr[@class='dx-row dx-header-row']");
    By byAdminFleetsSitesTableHeaderTextLocator=By.xpath("//tr[@class='dx-row dx-header-row']//div[1]");


    public void validateChipCount(String chipsString) {
        List<String> expectedChips = Arrays.asList(chipsString.split(";"));
        int expectedCount = expectedChips.size();
        waitForElementToBeVisible(byChipsContainerLocator,50,"Chips Container");
        //WebElement chipsContainer = waitForElementToBeVisibleReturnElement(byChipsContainerLocator, 30,"ChipsContainerLocator");
        if (expectedCount > 8) {
            String seeAllText = "See all (" + (expectedCount - 8) + ")";
            By seeAllLocator = By.xpath("//span[contains(text(), '" + seeAllText + "')]");
            click(seeAllLocator,"See all chips",30);
        }
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
        wait.until(driver -> {
            List<WebElement> chips = findAndReturnElements(byChipLocator,50,"Chips");
            return chips.size() == expectedCount;
        });
        List<WebElement> chips = findAndReturnElements(byChipLocator,50,"Chips");
        log("Actual chip count: "+chips.size() );
        log("Expected count : "+expectedCount);
        verifyResult(chips.size() == expectedCount,"Chip count validated");
        //WebElement chipsCountContainer = waitForElementToBeVisibleReturnElement(byChipCountLocator, 30,"ChipCountLocator");
        verifyResult(findElementContainsTextReturnBool("Showing data for " + expectedCount + " items"),"Chip count text matched!");
        if (findElementPresenceReturnBoolean(byChipsShowLess,10,"See Less")) {
            log("Clicking on 'See Less'");
            click(byChipsShowLess, "See Less", 20);
        }else {
            log("'See Less' button not present — skipping click.");
        }
    }

    public void validateChipValues(String expectedValuesString){
        HomePage homePage = new HomePage(driver, logger, context);
        List<String> expectedValues = Arrays.stream(expectedValuesString.split(";"))
                .map(String::trim)
                .collect(Collectors.toList());
        if (findElementPresenceReturnBoolean(seeAllLocator,10,"See All")) {
            log("Clicking on 'See all'");
            click(seeAllLocator,"See All",20);
        }
        homePage.validateValues(expectedValues,byChipsContainerLocator,byChipLocator,"Chips");
        if (findElementPresenceReturnBoolean(byChipsShowLess,10,"See Less")) {
            log("Clicking on 'See Less'");
            click(byChipsShowLess,"See Less",20);
        }
    }

    public void validateDateRange(int startDateOffset, int endDateOffset) {
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");
        String startDate = findElementGetAttribute(byStartDateInputLocator,"value").split(" ")[0];
        String endDate = findElementGetAttribute(byEndDateInputLocator,"value").split(" ")[0];
        // Expected dates
        String expectedEndDate = LocalDate.now().minusDays(endDateOffset).format(dateFormatter);
        String expectedStartDate = LocalDate.now().minusDays(startDateOffset + endDateOffset).format(dateFormatter);
        verifyResult(startDate.equals(expectedStartDate) && endDate.equals(expectedEndDate),"Date Range Validated "+ expectedStartDate + " to " + expectedEndDate);
    }

    public void validateButtonIsPresent(String buttonName){
        By byButtonLocator = By.xpath("//button[text()='" + buttonName + "'] | //span[text()='" + buttonName + "']");
        verifyResult(findElementPresenceReturnBool(byButtonLocator, 50,buttonName),"The "+buttonName+" button is present.");
    }


    public void selectDropdownSensors(String expectedSensors) {
        List<String> expectedSensorValues = Arrays.stream(expectedSensors.split(";"))
                .map(String::trim)
                .collect(Collectors.toList());
        click(bySensorDropdownLocator,"Sensor dropdown",30);
        for (String sensor : expectedSensorValues) {
            By itemLocator = By.xpath("//li[normalize-space(text())='" + sensor + "']");
            hardWait(1000);
            click(itemLocator,sensor,30);
            log("Selected sensor: " + sensor);
        }
    }

    public void validateTabSelected(String tabValue) {
        hardWait(5000);
        By tabLocator = By.xpath("//button[text()='" + tabValue + "' and @aria-pressed='true']");
        //waitForElementToBeVisible(tabLocator,30,tabValue);
        //String ariaPressed = findElementGetAttribute(waitForElementToBeVisibleReturnElement(tabLocator,30,tabValue),"aria-pressed");
        verifyResult("true".equalsIgnoreCase(findElementGetAttribute(waitForElementToBeVisibleReturnElement(tabLocator,30,tabValue),"aria-pressed")),"Tab '" + tabValue + "' is selected by default as expected.");
    }
    public void clickButton(String buttonName){
        hardWait(3000);
        By byButtonLocator = By.xpath("//button[text()='" + buttonName + "'] | //span[text()='" + buttonName + "']");
        click(byButtonLocator,buttonName,50);
        hardWait(4000);
        waitForPageLoadComplete();
    }

    public void validateTableColumnHeaders(String expectedValues){
        List<String> expectedColumnHeaders = Arrays.stream(expectedValues.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        HomePage homePage = new HomePage(driver, logger, context);
        hardWait(2000);
        homePage.validateValues(expectedColumnHeaders,byTableHeaderContainer,byTableHeaderColumnLocator,"Header");
    }

    public void validateButtonIsEnabled(String buttonName){
        HomePage homepage = new HomePage(driver,logger,context);
        By byButtonLocator = By.xpath("//button[text()='" + buttonName + "']");
        homepage.validateElementEnabled(byButtonLocator,buttonName);
    }

    public void validateButtonIsDisabledInPage(String buttonName){
        By byButtonLocator = By.xpath("//button[text()='" + buttonName + "']");
        validateButtonIsDisabled(byButtonLocator,buttonName);
    }

    public void searchForEvent(String keyword) {
        hardWait(2000);
        enterTextWithSelectAll(bySearchBox,keyword,50);
        hardWait(10000);
        log("Searched for an Event : "+keyword);
    }

    public void validateAdminTableColumnHeaders(String expectedValues){
        List<String> expectedColumnHeaders = Arrays.stream(expectedValues.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        HomePage homePage = new HomePage(driver, logger, context);
        hardWait(2000);
        homePage.validateValues(expectedColumnHeaders,byTableHeaderContainer,byAdminTableHeaderColumnLocator,"Header");
    }

    public void validateAdminGridColumnHeaders(String expectedValues){
        List<String> expectedColumnHeaders = Arrays.stream(expectedValues.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        HomePage homePage = new HomePage(driver, logger, context);
        hardWait(2000);
        homePage.validateValues(expectedColumnHeaders,byTableHeaderContainer,byAdminGridHeaderColumnLocator,"Header");
    }

    public void validateAdminFleetsSitesTableColumnHeaders(String expectedValues){
        List<String> expectedColumnHeaders = Arrays.stream(expectedValues.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        HomePage homePage = new HomePage(driver, logger, context);
        hardWait(2000);
        homePage.validateValues(expectedColumnHeaders,byAdminFleetsSitesTableHeaderLocator,byAdminFleetsSitesTableHeaderTextLocator,"Header");
    }

    public void validateColumnInColumnChooser(String expectedValues){
        List<String> expectedColumnInColumnChooser = Arrays.stream(expectedValues.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        clickButton(TestConstants.COLUMNS.get());
        hardWait(2000);
        HomePage homePage = new HomePage(driver, logger, context);
        homePage.validateValues(expectedColumnInColumnChooser,byColumnChooserList,byColumnChooserListValuesLocator,"Column chooser values");
        click(byColumnChooserCloseLocator,"Column chooser close",30);
    }


    public void sortTableColumnByRightClick(String columnName, String sortOrder){
        try {
            By columnHeaderLocator = By.xpath(String.format("//td[contains(@aria-label, 'Column %s')]", columnName));
            scrollElementIntoViewWeb(columnHeaderLocator,20);
//            WebElement header = waitForElementToBeVisibleReturnElement(columnHeaderLocator, 30,columnName);
//            scrollElementIntoCenter(header);
            triggerRightClickUsingJs(columnHeaderLocator);
            waitForElementToBeVisible(byColumnSortSubMenu,50,"Sort Popup");
            //WebElement popupMenu = waitForElementToBeVisibleReturnElement(byColumnSortSubMenu, 30,"ColumnSortSubMenu");
//            WebElement sortOption = popupMenu.findElement(sortOptions.get(sortOrder));
//            sortOption.click();
            click(sortOptions.get(sortOrder),sortOrder,30);
            hardWait(10000);
        } catch (Exception e) {
            throw new RuntimeException("Failed to sort column '" + columnName + "' by " + sortOrder, e);
        }
    }

    public void clickFilterIconByColumnName(String columnName){
        By columnHeaderLocator = By.xpath(String.format("//td[contains(@aria-label, 'Column %s')]//span[contains(@class,'dx-header-filter')]", columnName));
        scrollElementIntoViewWeb(columnHeaderLocator,10);
        //WebElement header = waitForElementToBeVisibleReturnElement(columnHeaderLocator, 30,columnName);
        clickElementUsingJs(findElementReturnElement(columnHeaderLocator,50,"Filter for Column"+columnName),"Filter of "+columnName+" Column");
        hardWait(3000);
    }

    public void selectCheckboxesInFilterPopup(String FilterOptions){
        List<String> optionsToSelect = Arrays.stream(FilterOptions.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        waitForElementToBeVisible(byColumnFilterPopup, 30,"ColumnFilterPopup");
        for (String option : optionsToSelect) {
            By byOptionLocator = By.xpath(".//div[contains(text(),'" + option + "')]/preceding-sibling::div//div[contains(@class, 'dx-checkbox-container')]");
            click(byOptionLocator,option,30);
            log("Selected checkbox for: " + option);
        }
    }

    public void selectAdminGridCheckboxesInFilterPopup(String FilterOptions){
        List<String> optionsToSelect = Arrays.stream(FilterOptions.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        waitForElementToBeVisible(byColumnFilterPopup, 30,"ColumnFilterPopup");
        for (String option : optionsToSelect) {
            hardWait(3000);
            By byOptionLocator = By.xpath(".//div[contains(text(),'" + option + "')]/preceding-sibling::div//div[contains(@class, 'dx-checkbox-container')]");
            click(byOptionLocator,option,30);
            log("Selected checkbox for: " + option);
        }
    }

    public void clickPopupButton(String buttonText){
        By byPopUpButton = By.xpath("//div[@role='dialog']//span[text()='" + buttonText + "'] | //div[@role='dialog']//button[text()='" + buttonText + "']");
        waitForElementToBeVisible(byFilterPopup, 30,"FilterPopup");
        click(byPopUpButton,buttonText,30);
        hardWait(3000);
    }
    public void clickPopupButtonInAdminPortal(String buttonText){
        By byPopUpButton = By.xpath("//div[@role='dialog']//span[text()='" + buttonText + "'] | //div[@role='dialog']//button[text()='" + buttonText + "']");
        waitForElementToBeVisible(byAdminFilterPopup, 30,"FilterPopup");
        click(byPopUpButton,buttonText,30);
        hardWait(3000);
    }

    public String getValueFromTable(String columnName,int inRow){
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        int columnIndex = commonValidationsWeb.getColumnIndex(columnName);
        By byTableValueLocator= By.xpath("//tr[@aria-rowindex='" + inRow + "']/td[" + columnIndex + "]");
        return findElementGetText(byTableValueLocator);
    }


    public void validateActionsDropDownValue(String columnName,String expectedValue,String dropdownValue){
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        int columnIndex = commonValidationsWeb.getColumnIndex(columnName);
        By actionsLocator = By.xpath("//td[" + columnIndex + "]/section[text()='" + expectedValue + "']/parent::td//following-sibling::td[contains(@class,'actions-id')]//input");
        click(actionsLocator,"Actions dropdown of "+expectedValue,50);
        waitForElementToBeVisible(byActionsDropdownListLocator,50,"Actions dropdown list");
        By dropdownValueLocator = By.xpath("//ul/*[text()='" + dropdownValue + "']");
        verifyResult(findElementReturnBoolean(dropdownValueLocator,30,dropdownValue),"DropDown Value validated "+dropdownValue);
        hardWait(3000);
        click(actionsLocator,"Actions dropdown to close",50);
    }







}
