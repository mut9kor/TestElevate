package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import org.openqa.selenium.*;
import org.testng.Assert;
import org.testng.ITestContext;


public class LandingPage extends DriverActions{

    ITestContext context;

    public LandingPage(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver, logger);
        this.context = context;
        columnNames = new ColumnNames();
    }

    // <editor-fold desc="Declarations">
    By bySignInRegisterButton = By.xpath("//*[text()='Sign in / Register']");
    By byCSSAcceptAllShadow= By.cssSelector("#usercentrics-root");
    By byCSSAcceptAllButton = By.cssSelector("button[data-testid='uc-accept-all-button']");
    By byTitleLocator = By.id("title-login");
    By byMtuLogoLocator = By.xpath("//div[@class='mtu-logo']/img");
    By byMicrosoftLocator = By.xpath("//div[@class='microsoft-title']");
    // </editor-fold>

    // <editor-fold desc="CommonMethods">

    public void clickSinInRegisterButtonAndAcceptAllSettings(){
        clickShadowElementWithWait(byCSSAcceptAllShadow,byCSSAcceptAllButton,"AcceptAll",5000);
        click(bySignInRegisterButton,"SignInRegisterButton",30);
    }

    public void clickSinInRegisterButton(){
        click(bySignInRegisterButton,"SignInRegisterButton",5);
    }

    public void validateSignInRegisterButtonEnabled(){
        boolean isPresent = findElementPresenceReturnBool(bySignInRegisterButton, 30,"SignInRegisterButton");
        verifyResult(isPresent,"The 'Sign in / Register' button is present.");
    }

    public void validateKeyClockPageContentAndLogo(String expectedText, int expectedLogoCount) {
        waitForElementToBeVisible(byTitleLocator,10,"TitleLocator");
        //String actualText = waitForElementToBeVisibleReturnElement(byTitleLocator,10,"TitleLocator").getText().trim();
        verifyResult(findElementGetText(byTitleLocator).trim().equals(expectedText),"KeyClock Welcome Page Header Validated, Header : "+ findElementGetText(byTitleLocator).trim());
        waitForElementToBeVisible(byMtuLogoLocator,10,"MtuLogo");
        int actualLogoCount = findAndReturnElementsCount(byMtuLogoLocator);
        verifyResult(actualLogoCount == expectedLogoCount,"KeyClock Welcome Page logo count validated!, Count : "+actualLogoCount);
    }

    public void validateKeyClockPageSignInOptions(String expectedMicrosoftText, String expectedGoogleText, String expectedGoText){
        String actualMicrosoftText = findElementReturnElement(byMicrosoftLocator,10,"MicrosoftLocator").getText().trim();
        verifyResult(actualMicrosoftText.equals(expectedMicrosoftText),"Microsoft Login Text Validated : " + actualMicrosoftText);
        String actualGoogleText = getPseudoElementContent(".idp-container-title.google","::before");
//        JavascriptExecutor js = (JavascriptExecutor) driver;
//        String actualGoogleText = (String) js.executeScript(
//                "return window.getComputedStyle(document.querySelector('.idp-container-title.google'), '::before').getPropertyValue('content');"
//        );
        actualGoogleText = actualGoogleText.replaceAll("^\"|\"$", "").replaceAll("^'|'$", "");
        verifyResult(actualGoogleText.equals(expectedGoogleText),"Google Login Text Validated : "+actualGoogleText);

        String actualGoText = getPseudoElementContent(".idp-container-title.mtu-go","::before");
//        String actualGoText = (String) js.executeScript(
//                "return window.getComputedStyle(document.querySelector('.idp-container-title.mtu-go'), '::before').getPropertyValue('content');"
//        );
        actualGoText = actualGoText.replaceAll("^\"|\"$", "").replaceAll("^'|'$", "");
        verifyResult(actualGoText.equals(expectedGoText),"Go Login Text Validated : "+actualGoText);
    }


// </editor-fold>
}
