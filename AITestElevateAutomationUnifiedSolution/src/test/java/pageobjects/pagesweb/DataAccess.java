package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.testng.ITestContext;

public class DataAccess extends DriverActions {
    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public DataAccess(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }

    By byLicenseAgreementCheckboxLocator = By.cssSelector(".MuiCheckbox-root");
    By byAgreementPopupHeader = By.xpath("//div[@id='Are you sure?-dialog']/p");
    By byContractSettingsPageHeaderLocator= By.xpath("//section[@class='css-bx0te8']");
    By byDataAgreementLocator=By.id("dataAgreement");
    By byDataLicenseHeaderLocator =By.xpath("//h5[text()='Data licence  agreement']");
    By byDataAccessHeaderLocator =By.xpath("//h5[text()='Data access agreement']");
    By byMessageElement= By.xpath("//section[@class='css-sxmpqw']//span");
    By byAlertCloseButtonLocator = By.xpath("//section[@class='css-sxmpqw']//div/button");
    By byNotesTextAreaLocator= By.xpath("//textarea[@placeholder='Add details like contract ID, signed by & date etc. ']");
    By byNotesLimitsLocator= By.xpath("//p[text()='0/400']");


    public void selectCheckbox(){
        waitForPageLoadComplete();
        //scrollElementIntoViewWeb(byLicenseAgreementCheckboxLocator,50);
        click(byLicenseAgreementCheckboxLocator,"License Agreement checkbox",30);
    }

    public void verifyCheckBoxChecked(){
        waitForPageLoadComplete();
        String className = findElementGetAttribute(byLicenseAgreementCheckboxLocator,"class");
        verifyResult(className != null && className.contains("Mui-checked"),"Check box is checked!");
    }

    public void verifyCheckBoxIsNotChecked(){
        waitForPageLoadComplete();
        hardWait(2000);
        String className = findElementGetAttribute(byLicenseAgreementCheckboxLocator,"class");
        verifyResult(className == null || !className.contains("Mui-checked"),"Checkbox is Not checked!");
    }

    public void validateHeader(String expectedHeader){
        waitForElementToBeVisible(byAgreementPopupHeader,50,"HeaderLocator");
        verifyResult(findElementGetText(byAgreementPopupHeader).equals(expectedHeader),"Header validated successfully. Actual : "+ findElementGetText(byAgreementPopupHeader)+" & Expected : "+ expectedHeader);
    }

    public void validateContractSettingsPageHeader(String expectedHeader){
        waitForElementToBeVisible(byContractSettingsPageHeaderLocator,50,"HeaderLocator");
        verifyResult(findElementGetText(byContractSettingsPageHeaderLocator).equals(expectedHeader),"Header validated successfully. Actual : "+ findElementGetText(byContractSettingsPageHeaderLocator)+" & Expected : "+ expectedHeader);
    }


    public void validateDataLicenseAgreementValues(String propertyName, String value){
        hardWait(5000);
        By byValueLocator = By.xpath("//div[text()='Data license agreement']/parent::section/following-sibling::section/span[text()='"+propertyName+"']/following-sibling::* | //div[text()='Data license agreement']/parent::section/following-sibling::section/span[text()='"+propertyName+"']/following-sibling::*/*");
        waitForElementToBeVisible(byValueLocator,30);
        scrollElementIntoViewWeb(byValueLocator,30);
        verifyResult(findElementGetText(byValueLocator).equals(value),"Property value validated successfully. Actual : "+ findElementGetText(byValueLocator)+" & Expected : "+ value);
        hardWait(2000);
    }

    public void validateDataAccessAgreementValues(String propertyName, String value){
        By byValueLocator = By.xpath("//div[text()='Data access agreement']/parent::section/following-sibling::section/span[text()='"+propertyName+"']/following-sibling::* | //div[text()='Data access agreement']/parent::section/following-sibling::section/span[text()='"+propertyName+"']/following-sibling::*/*");
        waitForElementToBeVisible(byValueLocator,30);
        scrollElementIntoViewWeb(byValueLocator,30);
        verifyResult(findElementGetText(byValueLocator).equals(value),"Property value validated successfully. Actual : "+ findElementGetText(byValueLocator)+" & Expected : "+ value);
    }


    public String getDateInFormat(String format, String timezone) {
        return getCurrentDateTimeAsString(format, timezone);
    }

    public void validateDataLicenseHeader(String expectedHeader){
        waitForPageLoadComplete();
        waitForElementToBeVisible(byDataAgreementLocator,100,"HeaderLocator");
        verifyResult(findElementPresenceReturnBool(byDataLicenseHeaderLocator,50),"Header validated successfully - "+ expectedHeader);
    }

    public void validateDataAccessHeader(String expectedHeader){
        waitForPageLoadComplete();
        waitForElementToBeVisible(byDataAgreementLocator,100,"HeaderLocator");
        verifyResult(findElementPresenceReturnBool(byDataAccessHeaderLocator,50),"Header validated successfully - "+ expectedHeader);
    }

    public void validatePageHeader(String expectedHeader){
        By byHeaderLocator = By.xpath("//section[text()='"+expectedHeader+"']");
        verifyResult(findElementReturnBoolean(byHeaderLocator,30,expectedHeader),"Header validated successfully "+ expectedHeader);
    }

    public void validateContentInPage(String expectedContent){
        By byTextLocator = By.xpath("//div[@class='MuiAlert-message css-zioonp-MuiAlert-message']/div");
        verifyResult(findElementGetText(byTextLocator,context).equals(expectedContent),"Page content validated! expected "+expectedContent);
    }

    public void validateValueAutoFilledForProperty(String propertyName){
        By byPropertyLocator = By.xpath("//label[text()='"+propertyName+"']/following-sibling::div//input");
        verifyResult(!findElementGetAttribute(byPropertyLocator,"value").isEmpty(),"value auto-filled for property "+propertyName);
    }

    public void clickCopyIconForProperty(String propertyName){
        By byPropertyLocator = By.xpath("//label[text()='"+propertyName+"']/following-sibling::div//button");
        click(byPropertyLocator,"Copy icon for "+propertyName,30);
    }


    public void waitForAndValidateAlertMessage(String expectedText){
        waitForElementToBeVisible(byMessageElement,60,"AlertLocator");
        String actualText = findElementGetText(byMessageElement);
        verifyResult(actualText.equals(expectedText),"Alert text validated successfully: " + actualText);
        click(byAlertCloseButtonLocator,"Close Alert",60);
    }
    public void gettext(){
        log(findElementGetText(byMessageElement));

    }

    public void validateAlertMessage(String expectedText){
        waitForElementToBeVisible(byMessageElement,60,"AlertLocator");
        String actualText = findElementGetText(byMessageElement,context);
         if(context.getCurrentXmlTest().getParameter("browser").equalsIgnoreCase("safari")){
            expectedText=normalizeNewLine(expectedText);
            expectedText=normalizeText(expectedText);
        }
        verifyResult(actualText.equals(expectedText),"Alert text validated successfully, actual :" + actualText+" expected :"+expectedText);
    }

    public void validateLinksOnPage(String linkText){
        By byHyperLinkLocator=By.xpath("//a[text()='"+linkText+"']");
        verifyResult(findElementPresenceReturnBoolean(byHyperLinkLocator,30,linkText),"Hyperlink present and validated on the page : "+linkText);
    }

    public void validateDCSHeader(String headerText){
        By headerLocator = By.xpath("//section[text()='"+headerText+"']");
        verifyResult(findElementPresenceReturnBoolean(headerLocator,30,headerText),"Header validated!");
    }


    public void validateDCSValues(String propertyName, String value){
        hardWait(5000);
        By byValueLocator = By.xpath("//span[text()='"+propertyName+"']/parent::section[text()='"+value+"']");
        verifyResult(findElementPresenceReturnBoolean(byValueLocator,50,propertyName), "Property value validated successfully.");
        hardWait(2000);
    }

    public void enterNotesInTextArea(String text){
        enterText(byNotesTextAreaLocator,text,30,"Notes Text Area");
    }

    public void validateNotesLimit(){
        verifyResult(findElementPresenceReturnBoolean(byNotesLimitsLocator,30,"Notes Limits"),"Notes limit validated successfully.");
    }


    public void validateAssetPropertyValues(String propertyName,String value){
        By byAssetPropertyLocator = By.xpath("//span[text()='"+propertyName+"']/following-sibling::span[text()='"+value+"'] | //span[text()='"+propertyName+"']/following-sibling::span/section[text()='"+value+"']");
        verifyResult(findElementPresenceReturnBoolean(byAssetPropertyLocator,30,"Asset Property Values"),"Value validated for Asset Property "+propertyName);
    }

    public void validateRadioButtonIsPresent(String radioButtonName){
        By byRadioButtonLocator = By.xpath("//label/span[text()='"+radioButtonName+"']/preceding-sibling::span");
        verifyResult(findElementPresenceReturnBoolean(byRadioButtonLocator,30,radioButtonName),"Radio button is present: "+radioButtonName);
    }









}
