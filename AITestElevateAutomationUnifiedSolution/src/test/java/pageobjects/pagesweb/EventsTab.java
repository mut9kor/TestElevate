package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.*;
import org.testng.Assert;
import org.testng.ITestContext;
import java.util.*;
import java.util.stream.Collectors;

public class EventsTab extends DriverActions {

    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public EventsTab(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }


    By byTableHeaderLocator = By.xpath("//tr[@class='dx-row dx-header-row']/td");
    By byTableRowLocator = By.xpath("//tr[@class='dx-row dx-data-row' or @class='dx-row dx-data-row dx-row-alt' or @class='dx-row dx-data-row highlighted']");
    By byHeaderLocator = By.xpath("//section[@id='stickyTitle']//h5");
    By bySectionLocator = By.xpath("//section[@class='css-1ofqig9']");
    By bySectionHeaderLocator = By.xpath("//h6");
    By byEventsFocusPage = By.xpath("//Section[@class='css-x7ngyb']");
    By byEventsDashboardHeader= By.cssSelector("#dashboard-header h5");
    By byDefaultTabLocator = By.xpath("//div[@id='tabMenu']//div[@aria-selected='true']");
    By byDashboardSectionLocator = By.xpath("//div[@id='tabMenu']//div[@aria-selected='true']");
//    By byTabLocators = By.xpath("//div[@role='tab']");
    By byStartDateInput = By.xpath("//input[@date-range='start']");
    By byEndDateInput = By.xpath("//input[@date-range='end']");
//    By byDatePickerPanelLocator = By.xpath("//div[@class='ant-picker-panel-layout']");
//    By byDatePickerPanelOKButton = By.xpath(".//li[@class='ant-picker-ok']/button");
    By byTableHeaderContainer = By.cssSelector("tr.dx-header-row");
    By byTableHeaderColumnLocator = By.cssSelector("tr.dx-header-row div.dx-datagrid-text-content span:first-of-type");
//    By byColumnFilterIcon = By.xpath(".//span[contains(@class,'dx-header-filter')]");
//    By byFilterPopup = By.cssSelector(".dx-dropdowneditor-overlay");
//    By byColumnFilterPopup =By.xpath("//div[@aria-label='Filter options']");
//    By loadPanelLocator = By.cssSelector(".dx-loadpanel-content");
//    By byFilterPopupButtons = By.cssSelector(".dx-popup-bottom span");
//    By byColumnSortSubMenu = By.xpath("//div[contains(@class,'dx-submenu')]");
    By byColumnsChooser = By.cssSelector(".dx-datagrid-column-chooser-button");
    By byColumnChooserPopup = By.xpath("//div[contains(@class, 'dx-popup-draggable')]");
    By byColumnChooserClose = By.cssSelector("i.dx-icon-close");
//    By byCloseButtonLocator = By.cssSelector("#btnBack");
    By byTooltipLocator = By.cssSelector("div.MuiTooltip-tooltipPlacementBottom");
    By byOkButtonLocator = By.xpath("//span[text()='OK']");

    public void validateTableColumnValues(String columnName,String tableValues){
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        int columnIndex = commonValidationsWeb.getColumnIndex(columnName);
        commonValidationsWeb.validateColumnValueInRow(columnIndex,tableValues,30);
        log("All values in column '" + columnName + "' are within the expected values : " + tableValues);
    }

//    public void clickRow(int rowIndex) {
//        List<WebElement> rows = driver.findElements(byTableRowLocator);
//        if (rowIndex >= rows.size()) {
//            throw new RuntimeException("Row index " + rowIndex + " is out of bounds. Total rows: " + rows.size());
//        }
//        rows.get(rowIndex).click();
//    }

    public void clickRowWithText(String columnName, String expectedText) {
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        int columnIndex = commonValidationsWeb.getColumnIndex(columnName);
        By byRow = By.xpath("//td[" + columnIndex + "][text()='" + expectedText + "' or .//*[text()='" + expectedText + "']]");
        click(byRow,expectedText,40);
        waitForElementToBeVisible(byEventsFocusPage,40,"EventsFocusPage");
    }

    public void validateEventFocusPageHeader(String expectedHeaderText) {
        waitForElementToBeVisible(byHeaderLocator,30,"Focus Page Header");
        String actualHeaderText = findElementGetText(byHeaderLocator,context);
        verifyResult(actualHeaderText.equals(expectedHeaderText),"header Validated - Actual : "+actualHeaderText+ " & Expected : "+expectedHeaderText);
    }

    public void validateDashboardHeader(String expectedHeaderText) {
        waitForElementToBeVisible(byEventsDashboardHeader,30,"Dashboard Header");
        String actualHeaderText = findElementGetText(byEventsDashboardHeader,context);
        verifyResult(actualHeaderText.equals(expectedHeaderText), "Dashboard Header Validated!");
    }

    public void validateFocusPageDetails(String key, String expectedValue){
        validateDetails(bySectionLocator,key,expectedValue,40,"FocusPageSectionLocator");
    }

    public void validateDashboardDetails(String key, String expectedValue){
        validateDetails(byDashboardSectionLocator,key,expectedValue,30,"DashboardSectionLocator");
    }

    public void validateDetails(By bySectionLocator,String key,String expectedValue,int timeToWaitInSeconds,String elementName) {
        waitForElementToBeVisible(bySectionLocator,timeToWaitInSeconds,elementName);
            By byPropertyName = By.xpath("//section[contains(text(), '" + key + "')]/following-sibling::section");
            if(!findElementPresenceReturnBoolean(byPropertyName,30,key)){
                byPropertyName = By.xpath("//section[contains(text(), '" + key + "')]/following-sibling::div/*");
            }

//            try{
//                WebElement keyElement = waitForElementToBeVisibleReturnElement(byPropertyName,50,key);
//                WebElement valueElement;
//            try {
//                By bySiblingLocator = By.xpath("./following-sibling::section");
//                valueElement = findAndReturnElement(keyElement,bySiblingLocator);
//            } catch (NoSuchElementException e) {
//                By bySiblingLocator = By.xpath("./following-sibling::div/*");
//                valueElement = findAndReturnElement(keyElement,bySiblingLocator);
//            }
            String actualValue = findElementGetText(byPropertyName,context);
            verifyResult(actualValue.equals(expectedValue),"Matched key : " + key + " , with value : " + actualValue);
//            }catch (NoSuchElementException e){
//                log("key not found: "+key);
//                Assert.fail("Key not found: " + key);
//            }
        log("All details validated correctly.");
    }

    public void validateSectionIsPresent(String expectedHeader) {
        List<WebElement> headerElements = waitForElementsToBeVisible(bySectionHeaderLocator,50,"SectionHeader");
        boolean isPresent = headerElements.stream()
                .anyMatch(header -> header.getText().trim().equals(expectedHeader));
        verifyResult(isPresent,"Header Validated : "+expectedHeader);
    }

    public void validateDefaultSelectedTab(String expectedTabName) {
//            WebElement selectedTab = waitForElementToBeVisibleReturnElement(byDefaultTabLocator, 30,"DefaultTabLocator");
            String actualTabName = findElementGetText(byDefaultTabLocator,context);
            verifyResult(actualTabName.equals(expectedTabName),"Default tab '" + actualTabName + "' is selected as expected.");
    }

    public void clickOnTabByName(String tabName){
        By byTabTextLocator = By.xpath("//div[text()='" + tabName + "']");
        click(byTabTextLocator,tabName,40);
        log("Clicked on tab: " + tabName);
    }

    public void setStartAndEndDateWithTime(String startDate, String endDate) {
        hardWait(1000);
        click(byStartDateInput);
        enterText(byStartDateInput,startDate);
        hardWait(3000);
        click(byOkButtonLocator);
        hardWait(2000);
        enterText(byEndDateInput,endDate);
        hardWait(2000);
        pressEnter(Keys.ENTER);
        hardWait(3000);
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

//    public void validateTableDetails(String propertyName,String expectedValue){
////        By byPropertyLocator = By.xpath("//td[contains(text(), '" + propertyName + "')]");
////        WebElement propertyCell = findElementReturnElement(byPropertyLocator,30,propertyName);
//        By byValueLocator = By.xpath("//td[contains(text(), '" + propertyName + "')]/following-sibling::td");
//        waitForElementToBeVisible(byValueLocator,30,propertyName);
//        //WebElement valueCell = findElementReturnElement(byValueLocator,30,propertyName);
//        String actualValue = findElementGetText(byValueLocator,context);
//        verifyResult(actualValue.equals(expectedValue),"values matched Actual : "+actualValue +" & Expected : "+expectedValue);
//    }

    public void dragColumnFromChooserToTable(String columnName){
        WebElement columnChooser = findElementReturnElement(byColumnsChooser,30,"Column Chooser");
        scrollElementIntoCenter(columnChooser);
        click(byColumnsChooser,"Column Chooser",20);
        By bySourceColumn = By.xpath("//div[contains(@class, 'dx-popup-draggable')]//div[contains(text(), '" + columnName + "')]");
//        WebElement source = waitForElementToBeVisibleReturnElement(bySourceColumn,20,columnName);
//        WebElement target = waitForElementToBeVisibleReturnElement(byTableHeaderContainer,20,"TableHeaderContainer");
        performDragAndDrop(bySourceColumn,byTableHeaderContainer,10);
        hardWait(2000);
        click(byColumnChooserClose,"Column Chooser Close",30);
        log("Dragged column '" + columnName + "' from chooser list to table header.");
    }


    public void dragColumnFromTableToChooser(String columnName){
        click(byColumnsChooser,"Column Chooser",30);
        By bySourceColumn = By.xpath(String.format("//td[contains(@aria-label, 'Column %s')]", columnName));
//        WebElement source = waitForElementToBeVisibleReturnElement(bySourceColumn,20,columnName);
//        WebElement target = waitForElementToBeVisibleReturnElement(byColumnChooserPopup,20,"ColumnChooserPopup");
        performDragAndDrop(bySourceColumn,byColumnChooserPopup,500);
        click(byColumnChooserClose,"Column Chooser Close",10);
        hardWait(3000);
        log("Dragged column '" + columnName + "' from table header to chooser list.");

    }

    public void validateColumnPresenceInTable(String columnName, boolean shouldBePresent){
        boolean isPresent;
        hardWait(5000);
        By columnLocator = By.xpath("//table//span[contains(text(),'" + columnName + "')]");
        isPresent = findElementReturnBoolean(columnLocator,30,columnName);
        if (shouldBePresent && !isPresent) {
            Assert.fail("Expected column '" + columnName + "' is NOT present in the table headers.");
        } else if (!shouldBePresent && isPresent) {
            Assert.fail("Column '" + columnName + "' was NOT expected but is present in the table headers.");
        } else {
            log("Column '" + columnName + "' " + (shouldBePresent ? "is present as expected." : "is not present as expected."));
        }
    }

    public void hoverAndValidateColumnTooltip(String columnName, String expectedText) {
        By columnLocator = By.xpath(String.format("//td[contains(@aria-label, 'Column %s')]", columnName));
        //WebElement columnElement = waitForElementToBeVisibleReturnElement(columnLocator,30,columnName);
        moveToElement(columnLocator,columnName);
        waitForElementToBeVisible(byTooltipLocator,30,"TooltipLocator");
        //WebElement tooltipElement = waitForElementToBeVisibleReturnElement(byTooltipLocator,30,"TooltipLocator");
        String actualTooltip = findElementGetText(byTooltipLocator,context).replaceAll("\\s+", " ");
        verifyResult(actualTooltip.equals(expectedText),"Tooltip matches expected: " + expectedText);
    }


}
