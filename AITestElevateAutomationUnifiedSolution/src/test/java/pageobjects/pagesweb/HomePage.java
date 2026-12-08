package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.ITestContext;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class HomePage extends DriverActions {

    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public HomePage(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }
//    By byBannerLocator = By.cssSelector(".MuiAlert-message");
    By byFavouritesDropdown = By.xpath("//input[@placeholder='Select a Favorites list']");
    By byFavouritesDropdownLocator = By.xpath("//div[@id='favouriteDropdown']");
//    By byChipsContainerLocator = By.xpath("//div[@class='css-np9o5a']");
//    By byChipLocator = By.xpath(".//div[@data-mui-internal-clone-element='true']//span");
//    By byChipCountLocator = By.id("chipCount");
    By bySearchInputLocator = By.id("treeSearchField");
//    By byStartDateInputLocator = By.cssSelector("input[date-range='start']");
//    By byEndDateInputLocator = By.cssSelector("input[date-range='end']");
    By byLoadPanel = By.xpath("//div[@class='dx-loadpanel-message']");
    By byDefaultGridText = By.xpath("//span[@class='dx-datagrid-nodata']");
    By byDataAnalysisDefaultGridText = By.xpath("//section[@class='css-1h10bxz']");
    By byAdministrationTab = By.xpath("//section[contains(text(),'Administration')]/i");
    By byHeaderLocator = By.xpath("//div//h5");
//    By byTimeEntryHeaderLocator = By.xpath("//h5[contains(text(),'Time entry report')]");
//    By byFleetHeader = By.xpath("//h5[contains(text(),'Fleets')]");
//    By byAssetEquipmentHeader = By.xpath("//h5[contains(text(),'Assets and Equipment')]");
    By bySignOutArrowDownIcon = By.xpath("//span[@id='headerArrow']");
    By byUserProfileHeaderLocator = By.xpath("//div[@class='css-zx6t0u']");
    By byTreeNodeLocator = By.cssSelector(".dx-row .title");
    By byLanguageInputField = By.id("language");
    By byLanguageDropdown = By.id("language-listbox");
    By byTimezoneInputField = By.id("timeZoneField");
    By byTimezoneDropdown = By.id("timeZoneField-listbox");
    By byDateTimeInputField = By.id("dateFormat");
    By byDateTimeDropdown = By.id("dateFormat-listbox");
    By byMessageElement = By.cssSelector(".MuiAlert-message");
    By byFooterTabHeader = By.xpath("//div[@class='h1']");
    By byAlertCloseButtonLocator = By.cssSelector(".MuiAlert-action button");
    By byChipsShowLess = By.xpath("//span[text()='See less']");
    By seeAllLocator = By.xpath("//span[contains(text(),'See all')]");
    By bySaveAsFavoritesButtonLocator = By.xpath("//button[text()='Save to favorites']");
    By guidedTourPopupTitleLocator = By.cssSelector(".__floater__body h1");
    By popupContentLocator = By.cssSelector(".__floater__body p");
    By popUpStepText = By.cssSelector(".__floater__body span");
    By byNavigationTreeLocator = By.xpath("//div[@id='assetTree']");
    By byScrollStartLocator = By.cssSelector(".dx-scrollable-container");
    By byChipToolTipLocator = By.cssSelector(".MuiTooltip-tooltip div");
    By byFavoritesNameContainerLocator = By.id("favourites-input");
    By byFavoritesEditButton = By.cssSelector(".css-1h8q69f-MuiButtonBase-root-MuiButton-root");
    By byFavoritePanelLocatorHeader = By.xpath("//p[text()='Edit favorite details']");
    By byFavoriteDeleteButtonLocator = By.xpath("(//button[text()='Delete'])[2]");
    By byAdministrationTabDropDownLocator = By.cssSelector(".dx-overlay-content");
    By byFleetsAndSites = By.xpath("//section[text()='Fleets and sites']");
    By byAssetAndEquipment = By.xpath("//section[text()='Assets and equipment']");
    By byDataAccess = By.xpath("//section[text()='Data access']");
    By byBodyLocator = By.tagName("body");
    By byProductSpecInfoHeaderLocator = By.xpath("//h1");
    By byAdminAccessDeniedTextLocator = By.xpath("//section/p");
    By byAdminProfileLocator= By.xpath("//section[@class='css-42cyd4']");
    By byAdminProfilePopupLocator = By.xpath("//section[@class='css-4zj683']");
    By byAdminUserIdLocator = By.xpath("//p/p");
    By byAdminHeaderLocator = By.xpath("//h5");
    By byPageSizeDropDownLocator=By.cssSelector(".dx-selectbox-container");
    By getByPageSizeDropDownValueLocator=By.xpath("//div[@aria-label='Dropdown']");
    By byAdminAssetsPageHeaderLocator=By.xpath("//section[@class='css-moyep2']/section[1]");

//    public void validateText(By locator,String expectedText, String elementName){
//        WebElement element = waitForElementToBeVisibleReturnElement(locator,30,elementName);
//        String actualText = findElementGetText(element,elementName);
//        Assert.assertEquals(actualText, expectedText, "Text mismatched. Actual Text : " + actualText + ", Expected Text : " + expectedText);
//        log( elementName+" Validated!");
//    }


//    public void validateBannerText(String expectedBannerText){
//        validateText(byBannerLocator,expectedBannerText,"Banner");
//    }

    public void validateDefaultText(String expectedDefaultText){
        validateText(byDefaultGridText,expectedDefaultText,"Default Text");
    }
    public void validateDataAnalysisDefaultText(String expectedDefaultText){
        validateText(byDataAnalysisDefaultGridText,expectedDefaultText,"Default Text");
    }

    public void validateUserProfileHeaderText(String expectedDefaultText){
        validateText(byUserProfileHeaderLocator,expectedDefaultText,"User Profile Header");
    }

    private By getTabLocatorByName(String tabName) {
        return By.xpath("//div[@class='dx-item-content dx-menu-item-content']/section[text()='"+tabName+"']");
    }
    public By getFavouriteOptionLocator(String favouriteName) {
        return By.xpath("//input[@role='combobox']//div[normalize-space(text()) = '" + favouriteName + "']");
    }

    public void verifyDefaultTabIsActive(String tabName, int timeToWaitInSeconds, String elementName) {
        By tabLocator = getTabLocatorByName(tabName);
        verifyElementShownAndClickable(tabLocator,timeToWaitInSeconds,elementName);
    }

    public void selectFavourite(String favouriteName) {
        click(byFavouritesDropdown,favouriteName, 10);
        By byDropdownValue = By.xpath("//li[contains(text(),'" + favouriteName + "')]");
        click(byDropdownValue,favouriteName,10);
    }


    public void validateValues(List<String> expectedValues, By Container,By Locator,String elementName) {
        try {
            waitForElementToBeVisible(Container,30,elementName);
            //WebElement mainContainer = waitForElementToBeVisibleReturnElement(Container, 30,elementName);
            List<String> actualValues = new ArrayList<>();
            hardWait(2000);
            List<WebElement> elements = findAndReturnElements(Locator,50,elementName);
            for (WebElement element : elements) {
                String text = element.getText().trim().replaceAll("\\s+", " ").replaceAll("\\n+","");
                if (text.isEmpty()) {
                    text = element.getAttribute("innerText").trim();
                }
                actualValues.add(text.isEmpty() ? "[BLANK]" : text);
            }
            log("actualValues : "+actualValues);
            log("expected values : "+expectedValues);
            // Validate values
            CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver,logger,context);
            commonValidationsWeb.validateSetElementTexts(actualValues,expectedValues,elementName+" Values validated");
        } catch (Exception e) {
            log("Error while validating values: " + e.getMessage());
            Assert.fail("Error while validating values: " + e.getMessage());
        }
    }

    public void searchAndSelectAsset(String assetsToAddRaw) {
        List<String> assetsToAdd = Arrays.stream(assetsToAddRaw.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        for (String asset : assetsToAdd) {
            highlightElement(bySearchInputLocator,30);
            enterText(bySearchInputLocator,asset,40,"SearchInputLocator");
            hardWait(3000);
            By byDropdownValue = By.xpath("//li[contains(text(),'" + asset + "')]");
            highlightElement(byDropdownValue,30);
            click(byDropdownValue,asset,50);
            hardWait(3000);
            log("Asset Selected : " +asset);
        }
    }

    public void validateLoadingPopupText(String expectedText, int waitTimeInSeconds) {
        waitForElementToBeVisible(byLoadPanel, waitTimeInSeconds,"LoadPanel");
        verifyResult(findElementGetText(byLoadPanel).equals(expectedText),"Popup text matched with expected.");
    }

    public void clickBreadcrumbLink(String linkText) {
        By byBreadcrumbLocator = By.xpath("//li/a[text()='" + linkText + "']");
        //scrollElementIntoViewWeb(byBreadcrumbLocator,20,linkText);
        click(byBreadcrumbLocator,linkText,50);
        log("Clicked on Breadcrumb : "+ linkText);
    }

    public void clickChipByValue(String chipTextToClick) {
        if (findElementPresenceReturnBoolean(seeAllLocator,3,"See All")) {
            log("Clicking on 'See all'");
            click(seeAllLocator,"See All",20);
        }
        By byChipLocator = By.xpath("//div[@id='chipsArea']//span[text()='" + chipTextToClick + "']");
        click(byChipLocator,chipTextToClick,30);
        if (findElementPresenceReturnBoolean(byChipsShowLess,3,"See Less")) {
            log("Clicking on 'See Less'");
            click(byChipsShowLess,"See Less",20);
        }
    }


    public void navigateToTab(String tabName){
        By byTabLocator = By.xpath("//section[text()='"+tabName+"']");
        hardWait(1000);
        if (tabName.equals(columnNames.FleetsAndSites) || tabName.equals(columnNames.AssetsAndEquipment) || tabName.equals(TestConstants.COLUMN_DATA_ACCESS.get())) {
            waitForElementToBeVisible(byAdministrationTab, 50,"AdministrationTab");
            //WebElement adminElement = waitForElementToBeVisibleReturnElement(byAdministrationTab, 50,"AdministrationTab");
            moveToElement(byAdministrationTab,"AdministrationTab"); // Hover
            log("Hovered on Administration for tab: " + tabName);
        }
        click(byTabLocator,tabName,50);
        hardWait(4000);
    }

    public void validateHeader(String expectedHeader){
        waitForElementToBeVisible(byHeaderLocator,80,"HeaderLocator");
        String headerText =findElementGetText(byHeaderLocator,context);
        verifyResult(headerText.equals(expectedHeader),"Header validated successfully. Actual : "+ headerText+" & Expected : "+ expectedHeader);
    }

    public void openUserProfilePages(String profileOption){
        WebElement dropdown = findElementReturnElement(bySignOutArrowDownIcon,50,"User Profile Dropdown");
        scrollElementIntoCenter(dropdown);
        clickElementUsingJs(dropdown,"User Profile Dropdown");
//        commonFindAndClick(bySignOutArrowDownIcon,50);
        //click(bySignOutArrowDownIcon,"User Profile Dropdown");
        hardWait(1000);
        By byProfileOption = By.xpath("//*[contains(text(),'" + profileOption + "')]");
        click(byProfileOption,profileOption,30);
    }

    public void validateElementEnabled(By locator, String elementName){
        if(findElementPresenceReturnBool(locator,10,elementName)){
            WebElement element = findElementReturnElement(locator,10,elementName);
            verifyResult(element.isEnabled(),"Button is enabled : "+ elementName);
        }else{
            Assert.fail("Element '" + elementName + "' is not present on the page.");
        }
    }


    public void openValidateAndCloseNewTab(String profileOption, String expectedNewTabTitle) {
        String originalWindow = driver.getWindowHandle();
        openUserProfilePages(profileOption);
        String newWindowHandle = switchToNewWindow(originalWindow, 30);
        hardWait(4000);
        new WebDriverWait(driver, Duration.ofSeconds(30))
                .until(d -> !d.getTitle().isEmpty());
        log("New tab title: " + driver.getTitle());
        Assert.assertEquals(driver.getTitle(), expectedNewTabTitle, "New tab title is not matched!");
        driver.close();
        log("Closed new tab");
        driver.switchTo().window(originalWindow);
        log("Switched back to original tab: " + driver.getTitle());
    }


    public void validateCompaniesInTree(String companyNames){
        List<String> expectedCompanyNames = Arrays.stream(companyNames.split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
        List<WebElement> CompanyNodes = waitForElementsToBeVisible(byTreeNodeLocator,30,"TreeNode");
        List<String> actualCompaniesName = CompanyNodes.stream()
                .map(e -> e.getText().trim())
                .collect(Collectors.toList());
        log("Expected : "+ expectedCompanyNames);
        log("Actual : "+ actualCompaniesName);
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        commonValidationsWeb.validateElementCount(actualCompaniesName.size(),expectedCompanyNames.size(),"Companies count Validated");
        for (int i = 0; i < expectedCompanyNames.size(); i++) {
            String expected = expectedCompanyNames.get(i).trim();
            String actual = actualCompaniesName.get(i).trim();
            if (!expected.equals(actual)) {
                throw new AssertionError("Mismatch at index " + i + ": Expected '" + expected + "' but found '" + actual + "'");
            }
        }
        log("Company Names are validated!");
    }

    public void validateCompanyPresentInTree(String companyName) {
        String expectedCompany = companyName.trim();
        List<WebElement> companyNodes = waitForElementsToBeVisible(byTreeNodeLocator, 30, "TreeNode");
        List<String> actualCompanies = companyNodes.stream()
                .map(e -> e.getText().trim())
                .collect(Collectors.toList());
        log("Expected company: " + expectedCompany);
        log("Actual companies: " + actualCompanies);
        verifyResult(actualCompanies.contains(expectedCompany),"Company '" + expectedCompany + "' is present in the list — validated!");
    }


    public void setPersonalizationSetting(String fieldName, String value) {
        By byDropdownValue = By.xpath("//li[text()='" + value + "']");
        log(fieldName.toLowerCase());
        switch (fieldName.toLowerCase()) {
            case "select default language":
            case "standardsprache auswählen":
                click(byLanguageInputField,"LanguageInputField",10);
                waitForElementToBeVisible(byLanguageDropdown,10,"LanguageDropdown");
                click(byDropdownValue,value,10);
                log("Language set to: " + value);
                break;

            case "select time zone":
            case "zeitzone auswählen":
                click(byTimezoneInputField,"TimezoneInputField",10);
                waitForElementToBeVisible(byTimezoneDropdown,10,"TimezoneDropdown");
                click(byDropdownValue,value,10);
                log("Timezone set to: " + value);
                break;

            case "select date-time format":
            case "datums- und zeitformat auswählen":
                click(byDateTimeInputField,"DateTimeInputField",10);
                waitForElementToBeVisible(byDateTimeDropdown,10,"DateTimeDropdown");
                click(byDropdownValue,value,10);
                log("Timezone set to: " + value);
                break;
        }
    }

    public void waitForAndValidateAlertMessage(String expectedText){
        waitForElementToBeVisible(byMessageElement,60,"AlertLocator");
        String actualText = findElementGetText(byMessageElement,context);
        verifyResult(actualText.equals(expectedText),"Alert text validated successfully: " + actualText+" expected :"+expectedText);
       // click(byAlertCloseButtonLocator,"Close Alert",60);
    }

    public void clickFooterLinkAndValidate(String linkText){
        SignInPage signInPage = new SignInPage(driver, logger, context);
        String originalWindow = driver.getWindowHandle();
        String OriginalTitle = driver.getTitle();
        By footerLinkLocator = By.xpath("//a[contains(text(),'" + linkText + "')]");
        click(footerLinkLocator,linkText,10);
        signInPage.waitForNewWindow(originalWindow,1);
        signInPage.switchToNewWindow(originalWindow);
        hardWait(5000);
        String actualTitle = driver.getTitle();
        verifyResult(actualTitle.toLowerCase().contains(linkText.toLowerCase()),"Page title contain expected text: " + linkText);
        String h1Text = findElementGetText(byFooterTabHeader,context);
        verifyResult(h1Text.toLowerCase().contains(linkText.toLowerCase()),"Header text matched expected text: " + linkText);
        signInPage.closeAllTabsExcept(originalWindow,OriginalTitle);
        driver.switchTo().window(originalWindow);
    }

    public void validatePopupTitle(String expectedTitle) {
        String actualTitle = findElementGetText(guidedTourPopupTitleLocator);
        verifyResult(actualTitle.equals(expectedTitle), "Popup title validated successfully.");
    }
    public void validatePopupContent(String expectedContent) {
        String actualContent = findElementGetText(popupContentLocator);
        verifyResult(actualContent.equals(expectedContent), "Popup content validated successfully.");
    }
    public void validatePopupStepText(String expectedText) {
        hardWait(5000);
        String actualContent = findElementGetText(popUpStepText,context);
        verifyResult(actualContent.equals(expectedText), "Popup content validated successfully.");
    }

    public void validateNavigationTreePresence() {
        boolean isPresent = findElementPresenceReturnBool(byNavigationTreeLocator, 10, "Navigation Tree");
        verifyResult(isPresent, "Navigation tree is displayed on the left side");
    }
    public void validateFavoritesDropdownPresence() {
        boolean isPresent = findElementPresenceReturnBool(byFavouritesDropdownLocator, 10, "Favorites Dropdown");
        verifyResult(isPresent, "Favorites dropdown is displayed above the navigation tree");
    }

    public void selectAssetFromNavigationTree(String companyName, String assetName){
        By companyNodeLocator = By.xpath("//div[@title='" + companyName + "']/ancestor::tr");
        scrollContainerDownUntilElementAppears(byScrollStartLocator,companyNodeLocator, 300,300);
        String companyRowIndex = findElementGetAttribute(companyNodeLocator,"aria-rowindex");
        log("Found company row index: " + companyRowIndex);

        //Expand all the company node
        By expandIconLocator = By.xpath("//tr[@aria-rowindex='" + companyRowIndex + "']//img");
        moveToElement(companyNodeLocator,companyName);
        click(expandIconLocator,"Expand Icon",30);
        hardWait(10000);
        log("Clicked to expand company: " + companyName);

        // Find asset node
        By assetNodeLocator = By.xpath("//div[@title='" + assetName + "']/ancestor::tr");
        scrollContainerDownUntilElementAppears(byScrollStartLocator,assetNodeLocator, 500,200);

        String assetRowIndex = findElementGetAttribute(assetNodeLocator,"aria-rowindex");
        log("Found child row index: " + assetRowIndex);

        //Click checkbox to select child
        By checkboxLocator = By.xpath("//tr[@aria-rowindex='" + assetRowIndex + "']//span[@class='dx-checkbox-icon']");
        moveToElement(assetNodeLocator,companyName);
        hardWait(1000);
        click(checkboxLocator,"Checkbox",30);
        hardWait(2000);
        log("Selected child node: " + assetName);
        CommonMethods commonMethods = new CommonMethods(driver, logger, context);
        commonMethods.validateButtonIsPresent("Apply");
        commonMethods.clickButton("Apply");
        scrollContainerToTop(byScrollStartLocator);
    }


    public void selectRadioButton(String radioButtonName){
       By byRadioButtonLocator = By.xpath("//label/*[text()='" + radioButtonName + "']");
        click(byRadioButtonLocator,radioButtonName,30);
    }

    public void validateButtonShouldNotPresent(String buttonName){
        By buttonLocator = By.xpath("//button[text()='" + buttonName + "']");
        verifyResult(validateElementShouldNotBePresent(buttonLocator,30,buttonName),"Button "+buttonName+ " is not present as Expected!");
    }

    public void validateTabShouldNotPresent(String tabName){
        By tabLocator = By.xpath("//section[text()='" + tabName + "']");
        verifyResult(validateElementShouldNotBePresent(tabLocator,5,tabName),"Tab "+tabName+ " is not present as Expected!");
    }

    public void validateTabIsPresent(String tabName){
        By byTabLocator = By.xpath("//section[text()='" + tabName + "']");
        verifyResult(findElementPresenceReturnBool(byTabLocator, 30,tabName),"The "+tabName+" tab is present.");
    }


    public void hoverOnChipAndValidateTooltip(String chipName,String toolTipText){
        By chipLocator = By.xpath("//span[text()='" + chipName + "']");
        if (findElementPresenceReturnBoolean(seeAllLocator,10,"See All")) {
            log("Clicking on 'See all'");
            click(seeAllLocator,"See All",20);
        }
        moveToElement(chipLocator,chipName);
        waitForElementToBeVisible(byChipToolTipLocator,30);
        verifyResult(compareRemoveNewlineEqualsChromeSafari(findElementGetText(byChipToolTipLocator,context),toolTipText),"Chip "+ chipName +" Tool Tip Text Validated! actual :"+findElementGetText(byChipToolTipLocator,context)+" expected :"+toolTipText);
        if (findElementPresenceReturnBoolean(byChipsShowLess,10,"See Less")) {
            log("Clicking on 'See Less'");
            click(byChipsShowLess,"See Less",20);
        }
    }

    public String enterFavoriteText(String text){
        String favoriteName = text+getRandomNumber(999999, 99999999);
        enterText(byFavoritesNameContainerLocator,favoriteName,30,"Favorite Name");
        return favoriteName;
    }

    public void clickFavoriteEditButton(){
        click(byFavoritesEditButton,"Favorite Edit Button",30);
        waitForElementToBeVisible(byFavoritePanelLocatorHeader,30,"Favorite Panel");
    }

    public void deleteFavorite(){
        CommonMethods commonMethods = new CommonMethods(driver, logger, context);
        commonMethods.clickButton(TestConstants.BTN_DELETE.get());
        click(byFavoriteDeleteButtonLocator,"Delete",30);
    }

    public void hoverAndVerifySubMenuItems(String tabName){
        By byTabLocator = By.xpath("//section[text()='" + tabName + "']");
        moveToElement(byTabLocator,tabName);
        hardWait(1000);
        waitForElementToBeVisible(byAdministrationTabDropDownLocator,50,"Administration Tab DropDown");
        verifyResult(findElementReturnElement(byFleetsAndSites,30,"Fleets and Sites").isDisplayed(),"Fleets and sites submenu is displayed");
        verifyResult(findElementReturnElement(byAssetAndEquipment,30,"Assets and equipment").isDisplayed(),"Assets and equipment submenu is displayed");
//        verifyResult(findElementReturnElement(byDataAccess,30,"Data access").isDisplayed(),"Data access submenu is displayed");
        click(byBodyLocator,20);
        hardWait(1000);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        wait.until(ExpectedConditions.invisibilityOfElementLocated(byAdministrationTabDropDownLocator));
    }

//    public void validateText(By textLocator, String expectedHeader,String elementName){
//        hardWait(3000);
//        verifyResult(compareRemoveNewlineEqualsChromeSafari(findElementGetText(textLocator,context),expectedHeader,context),elementName + " Text validated successfully. Actual : "+ findElementGetText(textLocator,context)+" & Expected : "+ expectedHeader);
//    }

    public void validateText(By textLocator, String expectedHeader,String elementName){
        hardWait(3000);
        verifyResult(compareRemoveNewlineEqualsChromeSafari(findElementGetText(textLocator),expectedHeader),elementName + " Text validated successfully. Actual : "+ findElementGetText(textLocator,context)+" & Expected : "+ expectedHeader);
    }

    public void verifyAdminAccessDeniedPage(){
        validateText(byProductSpecInfoHeaderLocator,"Access denied.","Body Header");
        validateText(byAdminAccessDeniedTextLocator,"Sorry. You do not have the required permissions to access this page.\n" +
                "Please reach out to your administrator for further assistance.","Body Text");
    }

    public void validateAdminUserDetails(String userName){
        click(byAdminProfileLocator,30);
        waitForElementToBeVisible(byAdminProfilePopupLocator,30);
        validateText(byAdminUserIdLocator,userName,"Admin Profile User ID");
        click(byBodyLocator,30);
        hardWait(2000);
    }

    public void validateAdminTabHeader(String expectedHeader){
        waitForElementToBeVisible(byAdminHeaderLocator,30,"HeaderLocator");
        verifyResult(findElementGetText(byAdminHeaderLocator).equals(expectedHeader),"Header validated successfully. Actual : "+ findElementGetText(byAdminHeaderLocator)+" & Expected : "+ expectedHeader);
    }

    public void navigateToTabInAdminPortal(String tabName){
        By byTabLocator = By.xpath("//section[text()='"+tabName+"']");
        hardWait(1000);
        click(byTabLocator,tabName,50);
        hardWait(4000);
    }

    public void setPageSize(int pageSize){
        click(byPageSizeDropDownLocator,50);
        waitForElementsToBeVisible(getByPageSizeDropDownValueLocator,30,"Page Size dropdown");
        By byPageSize = By.xpath("//div[text()='"+pageSize+"']");
        click(byPageSize,30);
        hardWait(3000);
    }

    public void validateAdminAssetTabPageHeader(String expectedHeader){
        waitForElementToBeVisible(byAdminAssetsPageHeaderLocator,30,"HeaderLocator");
        verifyResult(findElementGetText(byAdminAssetsPageHeaderLocator).equals(expectedHeader),"Header validated successfully. Actual : "+ findElementGetText(byAdminAssetsPageHeaderLocator)+" & Expected : "+ expectedHeader);
    }


}
