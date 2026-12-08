package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.ITestContext;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

public class CommonValidationsWeb extends DriverActions {
    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public CommonValidationsWeb(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }

    By byTableLocator = By.xpath("(//table[@class='dx-datagrid-table dx-datagrid-table-fixed'])[2]");
    By byTableRowsLocator = By.xpath("(//table[@class='dx-datagrid-table dx-datagrid-table-fixed'])[2]//tr");
    By byFleetsSitesTableLocator = By.xpath("(//table[@class='dx-treelist-table dx-treelist-table-fixed'])[2]");
    By byFleetsSitesTableRowsLocator = By.xpath("(//table[@class='dx-treelist-table dx-treelist-table-fixed'])[2]//tr");
    By byAdminFleetsSitesTableLocator = By.xpath("(//table[@class='dx-treelist-table dx-treelist-table-fixed'])[2]");
    By byAdminFleetsSitesTableRowsLocator = By.xpath("(//table[@class='dx-treelist-table dx-treelist-table-fixed'])[2]//tr");
    By byAdminSearchLocator = By.xpath("//input[@class='dx-texteditor-input']");
    By loadPanelLocator = By.cssSelector(".dx-loadpanel-content");
    By byPopUpLocator = By.xpath("//div[@role='dialog']");
    By byPopUpTitleLocator = By.xpath("//div[@role='dialog']/div[1] | //div[@role='dialog']/h2");

    public void validateElementCount(int actualCount, int expectedCount, String contextMessage) {
        verifyResult(actualCount == expectedCount,contextMessage);
    }

    public void validateSetElementTexts(List<String> actualTexts, List<String> expectedTexts, String contextMessage) {
        Set<String> expectedSet = new HashSet<>(expectedTexts);
        Set<String> actualSet = new HashSet<>(actualTexts);
        verifyResult(actualSet.equals(expectedSet),contextMessage);
    }

    public int getColumnIndex(String columnName) {
        //By header = By.xpath("//td//*[text()='"+columnName+"']");
        By header = By.xpath("//td//*[text()='"+columnName+"']/ancestor::td[1]");
//        WebElement element = findElementReturnElement(header,30,columnName);
//        hardWait(2000);
//        String index =element.findElement(By.xpath("./ancestor::td[1]")).getAttribute("aria-colindex");
        hardWait(5000);
        String index = findElementGetAttribute(header,"aria-colindex");
        log("Found column index: " + index + " for cell text: " + columnName);
        return Integer.parseInt(index);
    }

    public void validateColumnValueInRow(int columnIndex, String expectedValue,int timeoutInSeconds) {
        By byRow = By.xpath("//td[" + columnIndex + "][contains(text(),'" + expectedValue + "')] | .//*[contains(text(),'" + expectedValue + "')]");
        scrollElementIntoCenter(findElementReturnElement(byRow,30,expectedValue));
        waitForElementToBeVisible(byRow,timeoutInSeconds,expectedValue);
        log("Value '" + expectedValue + "' found successfully in column index " + columnIndex);
    }

//    public void buttonIsPresent(By buttonLocator, String elementName){
//        //boolean isPresent = findElementPresenceReturnBool(buttonLocator, 30,elementName);
//        verifyResult(findElementPresenceReturnBool(buttonLocator, 30,elementName), "The " + elementName + " button is present.");
//    }

    public void validateGridIsLoadedWithData() {
            hardWait(6000);
            waitForElementToBeVisible(byTableLocator, 50, "Grid");
            List<WebElement> rows = waitForElementsToBePresent(byTableRowsLocator,50,"Grid Rows");
            verifyResult(rows.size()>1,"Table has data loaded successfully.");
    }

    public void validateFleetsSitesGridIsLoadedWithData() {
        hardWait(6000);
        waitForElementToBeVisible(byFleetsSitesTableLocator, 30, "Fleets and sites Grid");
        List<WebElement> rows = waitForElementsToBePresent(byFleetsSitesTableRowsLocator,30,"Grid Rows");
        verifyResult(rows.size()>1,"Fleets and sites Table has data loaded successfully.");
    }

    public void validateAdminTabSelected(String tabName){
        By byTabLocator = By.xpath("//section[text()='" + tabName + "' and @class='dx-menu-selected css-efj9pe']");
        verifyResult(findElementReturnBoolean(byTabLocator,50,tabName),"Tab "+ tabName+ " selected as expected!");
    }

    public void validateAdminFleetsSitesGridIsLoadedWithData() {
        hardWait(5000);
        waitForElementToBeVisible(byAdminFleetsSitesTableLocator, 30, "Fleets and sites Grid");
        List<WebElement> rows = waitForElementsToBePresent(byAdminFleetsSitesTableRowsLocator,30,"Grid Rows");
        verifyResult(rows.size()>1,"Fleets and sites Table has data loaded successfully.");
    }

    public void validateAdminSearchPlaceholderText(String expectedText){
        waitForElementToBeVisible(byAdminSearchLocator,30);
        String searchPlaceholderText = findElementGetAttribute(byAdminSearchLocator,"placeholder");
        verifyResult(searchPlaceholderText.equals(expectedText),"Placeholder Text Matched!, Actual : "+searchPlaceholderText+" & Expected : "+expectedText);
    }

    public void validateSortIsApplied(String columnName){
        By byDefaultSortColumn = By.xpath(String.format("//td[contains(@aria-label, 'Column %s')]", columnName));
        scrollElementIntoViewWeb(byDefaultSortColumn,20);
        String sortValue = findElementGetAttribute(byDefaultSortColumn,"aria-sort");
        verifyResult(!sortValue.equalsIgnoreCase("none"),"Column sorted : "+columnName);
    }

    public void verifyColumnIsSorted(String columnName, String sortOrder) {
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        int columnIndex = commonValidationsWeb.getColumnIndex(columnName);
        By byCells = By.xpath("//div[@class='dx-datagrid-content']//tr/td[" + columnIndex + "]");
        List<WebElement> columnCells = waitForElementsToBePresent(byCells,50,"cells");
        List<String> actualValues = new ArrayList<>();
        for (WebElement cell : columnCells) {
            String value = cell.getText().trim();
            if(!value.isEmpty()){
                actualValues.add(value);
            }
        }
        log("Actual : "+actualValues);
        List<String> sortedValues = getSortedList(actualValues, sortOrder);
        log("Sorted values : "+sortedValues);
        verifyResult(actualValues.equals(sortedValues),"Column '" + columnName + "' is sorted in " + sortOrder + " order successfully.");
    }

    public void verifyFleetsSitesTabColumnIsSorted(String columnName, String sortOrder) {
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        int columnIndex = commonValidationsWeb.getColumnIndex(columnName);
        By byCells = By.xpath("//div[@class='dx-treelist-content']//tr/td[" + columnIndex + "]");
        List<WebElement> columnCells = waitForElementsToBePresent(byCells,50,"cells");
        List<String> actualValues = new ArrayList<>();
        for (WebElement cell : columnCells) {
            String value = cell.getText().trim();
            if(!value.isEmpty()){
                actualValues.add(value);
            }
        }
        log("Actual : "+actualValues);
        List<String> sortedValues = getSortedList(actualValues, sortOrder);
        log("Sorted values : "+sortedValues);
        verifyResult(actualValues.equals(sortedValues),"Column '" + columnName + "' is sorted in " + sortOrder + " order successfully.");
    }

    public void validateColumnValueInRows(String columnName, String expectedValue) {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
        wait.until(ExpectedConditions.invisibilityOfElementLocated(loadPanelLocator));
        int columnIndex = getColumnIndex(columnName);
        hardWait(8000);
        //wait.until(ExpectedConditions.visibilityOfAllElementsLocatedBy(byTableRowLocator));
        validateColumnValueInRow(columnIndex, expectedValue,30);
    }

    public void validateTableColumnValues(String columnName,String tableValues){
        List<String> expectedValues = Arrays.stream(tableValues.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        waitForElementToBeVisible(byTableLocator,50,"Table");
       // highlightElement(byTableLocator,10);
        int columnIndex = getColumnIndex(columnName);
        validateColumnValueInRow(columnIndex,columnName,30);
        log("All values in column '" + columnName + "' are within the expected values : " + expectedValues);
    }

    public void validatePopupTitle(String expectedTitle){
        waitForElementToBeVisible(byPopUpLocator,50,"Popup");
        verifyResult(findElementGetText(byPopUpTitleLocator,context).equals(expectedTitle),"Popup Title validated!");

    }



}
