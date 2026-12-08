package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.testng.ITestContext;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class FleetView extends DriverActions {

    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public FleetView(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }


    By byTableHeaderContainer = By.cssSelector("tr.dx-header-row");
    By byTableHeaderColumnLocator = By.cssSelector("tr.dx-header-row div.dx-datagrid-text-content");
    By byFleetViewTableContainer = By.xpath("(//div[@class='dx-scrollable-scroll-content'])[7]");
    By byTimeStampToggleLocator = By.xpath("//span[contains(@class,'css-rehya9-MuiSwitch-root')]/span[1]");
    By byGridExpandedChildLocators = By.xpath("//tr[@aria-expanded='true']/following-sibling::tr[@aria-level='2']");

    public void validateTableColumnHeaders(String expectedValues){
        List<String> expectedColumnHeaders = Arrays.stream(expectedValues.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        HomePage homePage = new HomePage(driver, logger, context);
        hardWait(2000);
        scrollElementIntoViewWeb(byTableHeaderContainer,30,"Fleet View table header");
        hardWait(5000);
        homePage.validateValues(expectedColumnHeaders,byTableHeaderContainer,byTableHeaderColumnLocator,"Header");
    }

    public void validateTableColumnValues(String columnName,String tableValues){
        List<String> expectedValues = Arrays.stream(tableValues.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        int columnIndex = commonValidationsWeb.getColumnIndex(columnName);
        By byCells = By.xpath("//div[@class='dx-datagrid-content']//tr/td[" + columnIndex + "]");
        List<WebElement> columnCells = waitForElementsToBePresent(byCells,30,"cells");
        List<String> actualValues = new ArrayList<>();
        for (WebElement cell : columnCells) {
            String text = cell.getText().trim();
            if (text.isEmpty()) {
                text = cell.getAttribute("innerText").trim();
            }
            if (!text.isEmpty()) {
                actualValues.add(text);
            }
        }
        List<String> sortedValues = getSortedList(actualValues, "ascending");
        List<String> sortedExpectedValues = getSortedList(expectedValues, "ascending");
        log("Sorted list : "+ sortedValues);
        log("Sorted Expected list : "+ sortedExpectedValues);
        commonValidationsWeb.validateSetElementTexts(actualValues,sortedExpectedValues,"Column "+columnName+" values are validated!");
    }


    public void verifyTimeStampToggleChecked(){
        String className = findElementGetAttribute(byTimeStampToggleLocator,"class");
        verifyResult(className != null && className.contains("Mui-checked"),"Show timestamps toggle is checked!");
    }


    public void clickOnAdminAssetExpand(String assetName){
        hardWait(2000);
        By assetLocator = By.xpath("//td[@aria-expanded='false']/*[text()='" + assetName + "']/preceding-sibling::div");
        scrollElementIntoViewWeb(assetLocator,30,assetName);
        click(assetLocator,50);
        hardWait(5000);
    }

    public void validateAdminAssetChildCount(String assetName, int noOfChild){
        verifyResult(findAndReturnElementsCount(byGridExpandedChildLocators)==noOfChild,findAndReturnElementsCount(byGridExpandedChildLocators)+" Childs are displaying in the grid for "+assetName);
    }

    public void clickOnAdminAssetCollapse(String assetName){
        hardWait(2000);
        By assetLocator = By.xpath("//td[@aria-expanded='true']/*[text()='" + assetName + "']/preceding-sibling::div");
        click(assetLocator,50);
        hardWait(2000);
    }









}
