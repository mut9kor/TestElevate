package pageobjects.pagesweb;


import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.ITestContext;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;

public class SignInPage extends DriverActions {
    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public SignInPage(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }

    // <editor-fold desc="Declarations">
    By byEmailInput = By.xpath("//input[@id='username']");
    By byPasswordInput = By.xpath("//input[@id='password']");
    By bySignInButton = By.xpath("//button[@id='kc-login']");
    By byEventsTab = By.xpath("//li//*[text()='Events']");
    By bySignOutArrowDownIcon = By.xpath("//span[@class='css-1vl55s4']//*[name()='svg']");
    By bySignOutButton = By.xpath("//button[text()='Sign Out' or text()='Sign out']");
    By byLogOutButton = By.xpath("//button[contains(text(),'Log out')]");
    By byMicrosoftLocator = By.xpath("//div[@class='idp-container oidc']");
    By byMicrosoftEmailInput = By.cssSelector(".input");
    By byNextButton = By.id("idSIButton9");
    By byBackToSign = By.id("back-to-login-non-mtu-go");
    By byForgotPassword = By.id("reset-password");
    By byNewUser = By.id("create-account");
    By byNeedHelpButton = By.id("QSIFeedbackButton-btn");
    By bySelfRegister =By.id("create-account");
    By byTitleLocator = By.cssSelector(".title");
    By byRegisterEmailInput= By.xpath("//input[@id='email']");
    By byConfirmPasswordInput = By.xpath("//input[@id='password-confirm']");
    By byFirstnameInput = By.xpath("//input[@id='firstName']");
    By byLastnameInput = By.xpath("//input[@id='lastName']");
    By byTermConditionsCheckBox = By.xpath("//input[@type='checkbox']");
    By byCreateAccountButton = By.cssSelector(".register-button");
    By byRegisterUserInstructionsLocator = By.id("regEmail");
    By byByomSearchEmail = By.id("main-search");
    By byByomSearchEmailButton = By.id("main-search-button");
    By byByomRefreshButton = By.id("refresh");
    By byByomMailLocator = By.xpath("//td[contains(text(),'mtu Go account')]");
    By byVerifyEmailLinkLocator =By.linkText("Verify my email");
    By byWelcomeContinueButton = By.xpath("//button[contains(text(),'Continue')]");
    By byWelcomeNextButton = By.xpath("//button[contains(text(),'Next')]");
    By byFinishButtonLocator = By.xpath("//button[contains(text(),'Finish')]");
    By bySkipButtonLocator = By.xpath("//button[contains(text(),'Skip')]");
    By byGuidedTourPopupLocator = By.xpath("//div[@class='__floater__body']");
    By alertDialog = By.cssSelector(".MuiDialog-paperScrollPaper");
    By alertButton = By.xpath("//div//button[contains(text(),'Reload now')]");
    By byVersionPopupTitleLocator = By.xpath("//div[@id='update-dialog-title']/p");
    By byAdminProfileLocator= By.xpath("//section[@class='css-42cyd4']");
    By byAdminSignInButtonLocator = By.xpath("//button[text()='Sign in']");
    By byNavigationTreeNodeLocator =By.xpath("//tr[@class='dx-row dx-data-row dx-column-lines']");
    By byAdminCompaniesGridLocator =By.xpath("//tr[@class='dx-row dx-data-row'] | //tr[@class='dx-row dx-data-row dx-row-alt']");
    By byAdminVerifyEmailLinkLocator=By.linkText("» Click here to proceed");
    By byAdminBackToApplicationLinkLocator=By.linkText("« Back to Application");
    By byAdminNewPasswordLocator=By.xpath("//input[@id='password-new']");
    By byAdminPortalVerifyEmailLocator=By.xpath("//a[contains(text(),'Register for ')]");
// </editor-fold>

    // <editor-fold desc="CommonMethods">

    public void loginGo()
    {
        LandingPage landingPage = new LandingPage(driver,logger,context);
        landingPage.clickSinInRegisterButtonAndAcceptAllSettings();
        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        welcomePage.clickGoUseEmailAndPassword();
        enterText(byEmailInput,getProperty(propertyNames.GoUI_UserName_Admin),10,"EmailInput");
        enterTextPassword(byPasswordInput,getProperty(propertyNames.GoUI_Password_Admin),1,"PasswordInput");
        click(bySignInButton,"SignInButton");
        hardWait(4000);
        verifyResult(!findAndReturnElements(byNavigationTreeNodeLocator,120,"Navigation Tree").isEmpty(),"Navigation Tree loaded!");
    }

    public void loginGo(String userName, String password)
    {
        LandingPage landingPage = new LandingPage(driver,logger,context);
        landingPage.clickSinInRegisterButtonAndAcceptAllSettings();
        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        welcomePage.clickGoUseEmailAndPassword();
        enterText(byEmailInput,userName,10,"EmailInput");
        enterTextPassword(byPasswordInput,password,1,"PasswordInput");
        click(bySignInButton,"SignInButton");
        hardWait(4000);
        verifyResult(!findAndReturnElements(byNavigationTreeNodeLocator,120,"Navigation Tree").isEmpty(),"Navigation Tree loaded!");
    }

    public void loginGoWithOutCookies(String userName,String password)
    {
        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        LandingPage landingPage = new LandingPage(driver,logger,context);
        landingPage.clickSinInRegisterButton();
        welcomePage.clickGoUseEmailAndPassword();
        enterText(byEmailInput,userName,10,"EmailInput");
        enterTextPassword(byPasswordInput,password,1,"PasswordInput");
        click(bySignInButton,"SignInButton");
        hardWait(4000);
    }

    public void loginGoWithOutCookies()
    {
        LandingPage landingPage = new LandingPage(driver,logger,context);
        landingPage.clickSinInRegisterButton();
        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        welcomePage.clickGoUseEmailAndPassword();
        enterText(byEmailInput,getProperty(propertyNames.GoUI_UserName_Admin),10,"EmailInput");
        enterTextPassword(byPasswordInput,getProperty(propertyNames.GoUI_Password_Admin),1,"PasswordInput");
        click(bySignInButton,"SignInButton");
        hardWait(4000);
        verifyResult(!findAndReturnElements(byNavigationTreeNodeLocator,120,"Navigation Tree").isEmpty(),"Navigation Tree loaded!");
    }

    public void logoutGo(){
        click(bySignOutArrowDownIcon,"User Profile Dropdown",10);
        hardWait(3000);
        click(bySignOutButton,"SignOutButton",30);
        log("Logged out successfully!");
    }

    public void loginGoKeyClockWithExternalUser() {
        LandingPage landingPage = new LandingPage(driver,logger,context);
        HomePage homepage = new HomePage(driver,logger,context);
        landingPage.clickSinInRegisterButtonAndAcceptAllSettings();
        landingPage.validateKeyClockPageContentAndLogo("Welcome to mtu Go",2);
        landingPage.validateKeyClockPageSignInOptions("Continue with Microsoft","Continue with Google","Use an email and password");
        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        welcomePage.clickGoUseEmailAndPassword();
        homepage.validateText(byBackToSign,"< back to sign-in","Back to SignIn");
        homepage.validateText(byForgotPassword,"Forgot password?","Forgot Password");
        homepage.validateText(byNewUser,"Register using an email and password","New User Register");
        click(byBackToSign,"back to sign-in",10);
        landingPage.validateKeyClockPageContentAndLogo("Welcome to mtu Go",2);
        landingPage.validateKeyClockPageSignInOptions("Continue with Microsoft","Continue with Google","Use an email and password");
        welcomePage.clickGoUseEmailAndPassword();
        enterText(byEmailInput,getProperty(propertyNames.User_Name),10,"EmailInput");
        enterTextPassword(byPasswordInput,getProperty(propertyNames.Password),10,"PasswordInput");
        click(bySignInButton,"SignInButton");
        hardWait(3000);
        verifyResult(!findAndReturnElements(byNavigationTreeNodeLocator,120,"Navigation Tree").isEmpty(),"Navigation Tree loaded!");
        verifyElementShownAndClickable(byEventsTab,30,"EventsTab");
        //homepage.validateElementEnabled(byNeedHelpButton, "Need Help");
    }

    public void loginWithUsernameAndPassword(String email){
        LandingPage landingPage = new LandingPage(driver,logger,context);
        landingPage.clickSinInRegisterButton();
        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        welcomePage.clickGoUseEmailAndPassword();
        enterText(byEmailInput,email,10,"EmailInput");
        enterTextPassword(byPasswordInput,getProperty(propertyNames.GoUI_Password_Admin),1,"PasswordInput");
        click(bySignInButton,"SignInButton");
    }

    public void loginWithUsernameAndPasswordByAcceptingCookies(String email){
        LandingPage landingPage = new LandingPage(driver,logger,context);
        landingPage.clickSinInRegisterButtonAndAcceptAllSettings();
//        landingPage.clickSinInRegisterButton();
        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        welcomePage.clickGoUseEmailAndPassword();
        enterText(byEmailInput,email,10,"EmailInput");
        enterTextPassword(byPasswordInput,getProperty(propertyNames.GoUI_Password_Admin),1,"PasswordInput");
        click(bySignInButton,"SignInButton");
    }

    public void welcomePage(){
        HomePage homepage = new HomePage(driver,logger,context);
        homepage.validateHeader("Welcome to mtu Go");
        click(byWelcomeContinueButton,"Continue");
        homepage.validateHeader("Language");
        click(byWelcomeNextButton,"Next");
        homepage.validateHeader("Date & time settings");
        click(byWelcomeNextButton,"Next");
        homepage.validateHeader("Get started with mtu Go");
        click(byFinishButtonLocator,"Finish");
    }

    public void skipWelcomeTour(){
        waitForElementToBeVisible(byGuidedTourPopupLocator,30,"GuidedTourPopupLocator");
        click(bySkipButtonLocator,"Skip welcome Tour");
        verifyElementShownAndClickable(byEventsTab,30,"EventsTab");
    }

    public void loginWithInternalUser(){
        click(byMicrosoftLocator,10);
        enterText(byMicrosoftEmailInput,getProperty(propertyNames.GoUI_Internal_UserName),10,"EmailInput");
        hardWait(3000);
        click(byNextButton,"NextButton");
        enterText(byMicrosoftEmailInput,getProperty(propertyNames.GoUI_Internal_Password),10,"PasswordInput");
        click(byNextButton,"SignInButton");
    }

    public void launchSelfRegistrationPage(){
        LandingPage landingPage = new LandingPage(driver,logger,context);
        HomePage homepage = new HomePage(driver,logger,context);
        landingPage.clickSinInRegisterButtonAndAcceptAllSettings();

        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        welcomePage.clickGoUseEmailAndPassword();
        click(bySelfRegister,"Self Registration Link");
        homepage.validateText(byTitleLocator,"Create an mtu Go account","Self Registration Page Title");

    }
    public String generateRandomUsername() {
        String uuid = UUID.randomUUID().toString().replaceAll("-", "").substring(0, 8);
        return "UIautomation_" + uuid + "@byom.de";
    }

    public String userRegistrationForm(){
        HomePage homepage = new HomePage(driver,logger,context);
        String userName = generateRandomUsername();
        enterText(byRegisterEmailInput,userName,10,"SelfRegisterEmailInput");
        enterTextPassword(byPasswordInput,getProperty(propertyNames.GoUI_Password_Admin),1,"PasswordInput");
        enterTextPassword(byConfirmPasswordInput,getProperty(propertyNames.GoUI_Password_Admin),1,"ConfirmPasswordInput");
        enterText(byFirstnameInput,"UIAutomation",10,"Firstname");
        enterText(byLastnameInput,"User",10,"Lastname");
        click(byTermConditionsCheckBox,"Terms and Conditions Checkbox",10);
        click(byCreateAccountButton,"Create my account",10);
        String expectedInstructionsText = "We have emailed you instructions on how to verify your email address to "+userName+".";
        homepage.validateText(byRegisterUserInstructionsLocator,expectedInstructionsText,"Instructions Text");
        return userName;
    }

    public void verifyEmail(String email){
        String originalWindow = driver.getWindowHandle();
        ((JavascriptExecutor) driver).executeScript("window.open()");
        switchToNewWindow(originalWindow);
        driver.get("https://www.byom.de/");
        hardWait(5000);
        enterText(byByomSearchEmail,email,30,"EmailToSearch");
        click(byByomSearchEmailButton,"Byom search button",30);
        clickWithRetries(byByomMailLocator,byByomRefreshButton,"To Open the verification mail",30,5);
        driver.switchTo().frame("mail-html-iframe");
        click(byVerifyEmailLinkLocator,"Click on Verify my email link",30);
        driver.switchTo().defaultContent();
        String secondTab = waitForNewWindow(originalWindow,2);
        driver.switchTo().window(secondTab);
        new WebDriverWait(driver, Duration.ofSeconds(120))
                .until(ExpectedConditions.titleIs("mtu Go"));
        click(byLogOutButton,"Log Out",120);
        closeAllTabsExcept(secondTab,driver.getTitle());
        driver.switchTo().window(secondTab);
    }

    public void switchToNewWindow(String excludeHandle) {
        Set<String> handles = driver.getWindowHandles();
        for (String handle : handles) {
            if (!handle.equals(excludeHandle)) {
                driver.switchTo().window(handle);
                break;
            }
        }
    }

    public String waitForNewWindow(String excludeHandle,int openedWindows) {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
        wait.until(d -> d.getWindowHandles().size() > openedWindows);
        Set<String> handles = driver.getWindowHandles();
        for (String handle : handles) {
            if (!handle.equals(excludeHandle) && !handle.equals(driver.getWindowHandle())) {
                return handle;
            }
        }
        throw new RuntimeException("Second new tab not found");
    }
    public void closeAllTabsExcept(String mainWindowHandle,String tabTitle) {
        Set<String> handles = driver.getWindowHandles();
        for (String handle : handles) {
            if (!handle.equals(mainWindowHandle)) {
                driver.switchTo().window(handle);
                driver.close();
            }
        }
        log("closed all the tabs except : "+tabTitle);
    }

    public void handlePostLoginPopupOrGoToEvents() {
        try {
            if (isElementVisible(alertDialog, 5,"alertPopup")) {
                String versionPopupTitle = findElementReturnElement(byVersionPopupTitleLocator,10,"VersionPopupTitle").getText();
                verifyResult(versionPopupTitle.equals("mtu Go new version"),"Text mismatched. Actual Text : " + versionPopupTitle + ", Expected Text : mtu Go new version");
                click(alertButton, 10);
                log("Popup detected. Clicked on the button Reload now ");
            } else {
                verifyElementShownAndClickable(byEventsTab, 30, "EventsTab");
                log("No popup found. Proceeded to validate Events tab.");
            }
        } catch (Exception e) {
            log("Error while handling popup or navigating to Events: " + e.getMessage());
        }
    }


    By byAppHeader = By.xpath("//h2");
    public void launchAdminSelfRegistrationPage(){
        CommonMethods commonMethods = new CommonMethods(driver, logger, context);
        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        HomePage homePage = new HomePage(driver,logger,context);
        waitForElementToBeVisible(byAppHeader,30);
        String appHeader = findElementGetText(byAppHeader,context);
        verifyResult(compareRemoveNewlineEqualsChromeSafari(appHeader,"mtu Go\n" +
                "\n" +
                "Administration Portal"),"Application Text Validated actual :"+ appHeader);
//        verifyResult(appHeader.equals("mtu Go\n" +
//                "\n" +
//                "Administration Portal"),"Application Text Validated "+ appHeader);
        commonMethods.clickButton(TestConstants.BTN_SIGN_IN.get());
        welcomePage.clickGoUseEmailAndPassword();
        click(bySelfRegister,"Self Registration Link",30);
        homePage.validateText(byTitleLocator,"Create an mtu Go account","Self Registration Page Title");
    }

    public void verifyAdminRegisteredEmail(String email){
        String originalWindow = driver.getWindowHandle();
        ((JavascriptExecutor) driver).executeScript("window.open()");
        switchToNewWindow(originalWindow);
        driver.get("https://www.byom.de/");
        hardWait(5000);
        enterText(byByomSearchEmail,email,30,"EmailToSearch");
        click(byByomSearchEmailButton,"Byom search button",30);
        clickWithRetries(byByomMailLocator,"To Open the verification mail",30,5);
        driver.switchTo().frame("mail-html-iframe");
        click(byVerifyEmailLinkLocator,"Click on Verify my email link",30);
        driver.switchTo().defaultContent();
        String secondTab = waitForNewWindow(originalWindow,2);
        driver.switchTo().window(secondTab);
        new WebDriverWait(driver, Duration.ofSeconds(10))
                .until(ExpectedConditions.titleIs("mtu Go Administration Portal"));
        //click(byLogOutButton,"Log Out",30);
        closeAllTabsExcept(secondTab,driver.getTitle());
        driver.switchTo().window(secondTab);
    }

    public void verifyAdminInvitedEmailRegistration(String email){
        CommonMethods commonMethods = new CommonMethods(driver,logger,context);
        String originalWindow = driver.getWindowHandle();
        ((JavascriptExecutor) driver).executeScript("window.open()");
        switchToNewWindow(originalWindow);
        driver.get("https://www.byom.de/");
        hardWait(5000);
        enterText(byByomSearchEmail,email,30,"EmailToSearch");
        click(byByomSearchEmailButton,"Byom search button",30);
        clickWithRetries(byByomMailLocator,"To Open the verification mail",30,5);
        driver.switchTo().frame("mail-html-iframe");
        click(byAdminPortalVerifyEmailLocator,"Click on Verify my email link",30);
        driver.switchTo().defaultContent();
        String secondTab = waitForNewWindow(originalWindow,2);
        driver.switchTo().window(secondTab);
        new WebDriverWait(driver, Duration.ofSeconds(30))
                .until(ExpectedConditions.titleIs("Sign in to Go!"));
        click(byAdminVerifyEmailLinkLocator,"Verify Email for Invited User",50);
        enterTextPassword(byAdminNewPasswordLocator,getProperty(propertyNames.GoUI_Password_Admin),10,"PasswordInput");
        enterTextPassword(byConfirmPasswordInput,getProperty(propertyNames.GoUI_Password_Admin),10,"ConfirmPasswordInput");
        commonMethods.clickButton(TestConstants.BTN_SUBMIT.get());
        enterText(byFirstnameInput,"UIAutomation",30,"Firstname");
        enterText(byLastnameInput,"User",30,"Lastname");
        click(byTermConditionsCheckBox,"Terms and Conditions Checkbox",30);
        click(byCreateAccountButton,"Create my account",30);
        click(byAdminBackToApplicationLinkLocator,"Back to Application",30);
        closeAllTabsExcept(secondTab,driver.getTitle());
        driver.switchTo().window(secondTab);
    }


    public void loginToAdminPortal(){
        CommonMethods commonMethods = new CommonMethods(driver, logger, context);
        waitForElementToBeVisible(byAppHeader,30);
        commonMethods.clickButton(TestConstants.BTN_SIGN_IN.get());
        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        welcomePage.clickGoUseEmailAndPassword();
        enterText(byEmailInput,getProperty(propertyNames.GoUI_UserName_Admin),10,"EmailInput");
        enterTextPassword(byPasswordInput,getProperty(propertyNames.GoUI_Password_Admin),1,"PasswordInput");
        click(bySignInButton,"SignInButton");
        hardWait(4000);
        new WebDriverWait(driver, Duration.ofSeconds(20))
                .until(ExpectedConditions.titleIs("mtu Go Administration Portal"));
        verifyResult(!findAndReturnElements(byAdminCompaniesGridLocator,120,"Navigation Tree").isEmpty(),"Navigation Tree loaded!");

    }

    public void loginToAdminPortal(String userName,String Password){
        CommonMethods commonMethods = new CommonMethods(driver, logger, context);
        waitForElementToBeVisible(byAppHeader,30);
        commonMethods.clickButton(TestConstants.BTN_SIGN_IN.get());
        WelcomePage welcomePage = new WelcomePage(driver,logger,context);
        welcomePage.clickGoUseEmailAndPassword();
        enterText(byEmailInput,userName,10,"EmailInput");
        enterTextPassword(byPasswordInput,Password,1,"PasswordInput");
        click(bySignInButton,"SignInButton");
        hardWait(4000);
        new WebDriverWait(driver, Duration.ofSeconds(10))
                .until(ExpectedConditions.titleIs("mtu Go Administration Portal"));
    }

    public void AdminLogout(){
        click(byAdminProfileLocator,30);
        hardWait(1000);
        click(bySignOutButton,"SignOutButton",30);
        hardWait(5000);
        log("Admin portal Logged out successfully!");
    }
    public void validateAdminSignInButtonEnabled(){
        boolean isPresent = findElementPresenceReturnBool(byAdminSignInButtonLocator, 30,"SignInButton");
        verifyResult(isPresent,"Admin 'Sign in' button is present.");
    }

    public String LaunchAdminPortal(){
        String originalWindow = driver.getWindowHandle();
        ((JavascriptExecutor) driver).executeScript("window.open()");
        switchToNewWindow(originalWindow);
        driver.get(properties.readProperty(propertyNames.webUrlAdminPortalTest));
        new WebDriverWait(driver, Duration.ofSeconds(10))
                .until(ExpectedConditions.titleIs("mtu Go Administration Portal"));
        return originalWindow;
    }

    public void returnToOriginalWindow(String originalWindowId) {
        String currentWindow = driver.getWindowHandle();
        if (!currentWindow.equals(originalWindowId)) {
            driver.close();
            driver.switchTo().window(originalWindowId);
        }
    }


    public String launchGoUIApplication(){
        String originalWindow = driver.getWindowHandle();
        ((JavascriptExecutor) driver).executeScript("window.open()");
        switchToNewWindow(originalWindow);
        driver.get(properties.readProperty(propertyNames.webUrlGoUITest));
        new WebDriverWait(driver, Duration.ofSeconds(10))
                .until(ExpectedConditions.titleIs("mtu Go"));
        return originalWindow;
    }







// </editor-fold>
}
