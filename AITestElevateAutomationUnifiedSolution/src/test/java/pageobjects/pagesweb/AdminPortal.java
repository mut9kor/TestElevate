package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.testng.ITestContext;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public class AdminPortal extends DriverActions {
    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public AdminPortal(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }

    By byActionsDropdownListLocator=By.xpath("//ul[@role='listbox']");
    By byActionsDropdownListValueLocator=By.xpath("//ul[@role='listbox']/li");


    public void searchAndSelectThePropertyValue(String propertyName,String valueToSelect){
        By byPropertyLocator = By.xpath("//div/label[text()='" + propertyName + "']/following-sibling::div//input");
        sendKeys(byPropertyLocator,valueToSelect);
        By byValueLocator = By.xpath("//li[@role='option' and text()='" + valueToSelect + "']");
        click(byValueLocator,valueToSelect,50);
        hardWait(3000);
    }

    public void selectPropertyValue(String propertyName,String valueToSelect){
        By byPropertyLocator = By.xpath("//div/label[text()='" + propertyName + "']/following-sibling::div//input");
        click(byPropertyLocator,propertyName,30);
        By byValueLocator = By.xpath("//li[@role='option' and text()='" + valueToSelect + "']");
        click(byValueLocator,valueToSelect,50);
        hardWait(3000);
    }

    public void selectAdminPermissions(String propertyName,String valueToSelect){
        By byPropertyLocator = By.xpath("//td[text()='" + propertyName + "']/following-sibling::td//input");
        scrollElementIntoViewWeb(byPropertyLocator,30);
        click(byPropertyLocator,30);
//        enterTextWithSelectAll(byPropertyLocator,valueToSelect,30);
        By byValueLocator = By.xpath("//li[@role='option' and text()='" + valueToSelect + "']");
        click(byValueLocator,valueToSelect,50);
        hardWait(3000);
    }

    public void enterPropertyValue(String propertyName,String value){
        By byPropertyLocator = By.xpath("//div/label[text()='" + propertyName + "']/following-sibling::div//*[self::input or self::textarea]");
        sendKeys(byPropertyLocator,value);
        hardWait(2000);
    }

    public String generateRandomAssetName() {
        String uuid = UUID.randomUUID().toString().replaceAll("-", "").substring(0, 8);
        return "UIAutomationAsset_" + uuid;
    }

    public String generateRandomSerialNumber() {
        String uuid = UUID.randomUUID().toString().replaceAll("-", "").substring(0, 15);
        return uuid;
    }

    public String enterAssetName(){
        String assetName = generateRandomAssetName();
        enterPropertyValue(TestConstants.COLUMN_NAME.get(),assetName);
        return assetName;
    }

    public void enterAssetSerialNumber(){
        enterPropertyValue(TestConstants.FIELD_SERIAL_NUMBER.get(),generateRandomSerialNumber());
    }

    public String enterEmailAddress(){
        SignInPage signInPage = new SignInPage(driver,logger,context);
        String emailAddress = signInPage.generateRandomUsername();
        enterPropertyValue(TestConstants.PROPERTY_ENTER_EMAIL_ADDRESS.get(),emailAddress);
        pressEnter(Keys.ENTER);
        return emailAddress;
    }

    public void clickOnActionsDropDownValue(String columnName,String expectedValue,String dropdownValue){
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        int columnIndex = commonValidationsWeb.getColumnIndex(columnName);
        By actionsLocator = By.xpath("//td[" + columnIndex + "][text()='" + expectedValue + "' or .//*[text()='" + expectedValue + "']]/following-sibling::td[contains(@class,'actions-id')]//input | //td[" + columnIndex + "][text()='" + expectedValue + "' or .//*[text()='" + expectedValue + "']]/preceding-sibling::td[contains(@class,'actions-id')]//input");
        click(actionsLocator,"Actions dropdown of "+expectedValue,50);
        waitForElementToBeVisible(byActionsDropdownListLocator,50,"Actions dropdown list");
        By dropdownValueLocator = By.xpath("//ul/*[text()='" + dropdownValue + "']");
        click(dropdownValueLocator,dropdownValue,50);
    }

    public void validateActionsDropDownValues(String expectedValues){
        List<String> expectedActionsDropDownValues = Arrays.stream(expectedValues.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        By actionsLocator = By.xpath("(//td[contains(@class,'actions-id')]//input)[1]");
        hardWait(5000);
        click(actionsLocator,"Actions dropdown ",50);
        hardWait(3000);
        HomePage homePage = new HomePage(driver, logger, context);
        homePage.validateValues(expectedActionsDropDownValues,byActionsDropdownListLocator,byActionsDropdownListValueLocator,"Actions dropdown values");
        click(actionsLocator,"Actions dropdown close",30);
        hardWait(3000);
    }








}
