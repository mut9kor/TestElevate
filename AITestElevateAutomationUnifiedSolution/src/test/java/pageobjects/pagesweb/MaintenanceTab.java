package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.testng.ITestContext;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class MaintenanceTab extends DriverActions {
    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public MaintenanceTab(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }

    By byExpertViewToggleLocator = By.xpath("//span[contains(@class,'css-rehya9-MuiSwitch-root')]/span[1]");
    By byHeaderLocator = By.xpath("(//div//h5)[3]");
    By byTableHeaderContainer = By.xpath("(//tr[contains(@class, 'dx-header-row')])[2]");
    By byTableHeaderColumnLocator = By.xpath("(//tr[contains(@class, 'dx-header-row')])[2]//div[contains(@class,'dx-datagrid-text-content')]");
    By byCheckHistoryTableLocator = By.xpath("(//table[@class='dx-datagrid-table dx-datagrid-table-fixed'])[4]");
    By byCheckHistoryTableRowsLocator = By.xpath("(//table[@class='dx-datagrid-table dx-datagrid-table-fixed'])[2]//tr");


    public void verifyExpertViewToggleChecked(){
        String className = findElementGetAttribute(byExpertViewToggleLocator,"class");
        verifyResult(className != null && className.contains("Mui-checked"),"Show timestamps toggle is checked!");
    }

    public void verifyExpertViewToggleNotChecked() {
        String className = findElementGetAttribute(byExpertViewToggleLocator, "class");
        verifyResult(className != null && !className.contains("Mui-checked"), "Show timestamps toggle is NOT checked!");
    }

    public void checkExpertViewToggle(){
        click(byExpertViewToggleLocator,"Expert View",30);
    }

    public void validateMaintenanceFocusPageHeader(String expectedHeader){
        waitForElementToBeVisible(byHeaderLocator,30,"HeaderLocator");
        verifyResult(findElementGetText(byHeaderLocator).equals(expectedHeader),"Header validated successfully. Actual : "+ findElementGetText(byHeaderLocator)+" & Expected : "+ expectedHeader);
    }

    public void validateTextFieldPresence(String fieldName){
        By ByFieldLocators = By.xpath("//div/label[text()='"+fieldName+"']");
        boolean isPresent = findElementPresenceReturnBool(ByFieldLocators, 30,"SignInRegisterButton");
        verifyResult(isPresent,fieldName+ " Field is present.");
    }

    public void validateHistoryGridColumnHeaders(String expectedValues){
        List<String> expectedColumnHeaders = Arrays.stream(expectedValues.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        HomePage homePage = new HomePage(driver, logger, context);
        hardWait(2000);
        homePage.validateValues(expectedColumnHeaders,byTableHeaderContainer,byTableHeaderColumnLocator,"Task History Grid Header");
    }

    public void validateCheckHistoryGridIsLoadedWithData() {
        waitForElementToBeVisible(byCheckHistoryTableLocator, 30, "Table: " + "Grid");
        List<WebElement> rows = waitForElementsToBePresent(byCheckHistoryTableRowsLocator,30,"Grid Rows");
        verifyResult(rows.size()>1,"Table has data loaded successfully.");
    }



}
