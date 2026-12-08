import { test } from '@playwright/test';
import { BoschOnlineShopPage } from '../pages/BoschOnlineShopPage';
import TestData from '../Config/TestData';

test('TC_0001 - Verify Outlet locations', async ({ page }) => {

    // Base URL comes from test.properties through playwright.config.ts
    await page.goto('/');

    const boschOnlineShopPage = new BoschOnlineShopPage(page);

    await boschOnlineShopPage.clickAcceptAll();

    await boschOnlineShopPage.verifyHomeAppliancesPageIsDisplayed();

    await boschOnlineShopPage.clickExperienceBosch();
    await boschOnlineShopPage.clickOutlets();

    await boschOnlineShopPage.verifyOutletsPageIsDisplayed();

    await boschOnlineShopPage.clickContinueToCart();

    await boschOnlineShopPage.verifyYourLocationPageIsDisplayed();
});

test('TC_0002 - Search for desired product and verify location page', async ({ page }) => {

    // Base URL comes from test.properties through playwright.config.ts
    await page.goto('/');

    const boschOnlineShopPage = new BoschOnlineShopPage(page);

    await boschOnlineShopPage.clickAcceptAll();

    await boschOnlineShopPage.verifyHomeAppliancesPageIsDisplayed();

    await boschOnlineShopPage.clickSearch();
    await boschOnlineShopPage.searchForProduct('Series 6 washing machine');
    await boschOnlineShopPage.addProductToCart('Series 6 washing machine, front loader 9 kg 1200 rpm');

    await boschOnlineShopPage.verifyUpgradeYourProductPageIsDisplayed();

    await boschOnlineShopPage.clickContinueToCart();

    await boschOnlineShopPage.verifyYourLocationPageIsDisplayed();
});

test('TC_0003 - Search for desired product and verify shipping information page', async ({ page }) => {

    // Base URL comes from test.properties through playwright.config.ts
    await page.goto('/');

    const boschOnlineShopPage = new BoschOnlineShopPage(page);

    const postCode =
        TestData.get('TC_0003', 'postCode');

    await boschOnlineShopPage.clickAcceptAll();

    await boschOnlineShopPage.verifyHomeAppliancesPageIsDisplayed();

    await boschOnlineShopPage.clickSearch();
    await boschOnlineShopPage.searchForProduct('Series 6 washing machine');
    await boschOnlineShopPage.addProductToCart('Series 6 washing machine, front loader 9 kg 1200 rpm');

    await boschOnlineShopPage.verifyUpgradeYourProductPageIsDisplayed();

    await boschOnlineShopPage.clickContinueToCart();

    await boschOnlineShopPage.verifyYourLocationPageIsDisplayed();

    await boschOnlineShopPage.enterPostCode(postCode);
    await boschOnlineShopPage.clickApplyPinCode();
    await boschOnlineShopPage.clickContinueToCheckout();

    await boschOnlineShopPage.verifyShippingInformationPageIsDisplayed();
});

test('TC_0004 - Search for desired product, select and add to cart enter shipping details and verify Delivery Infiormation Page', async ({ page }) => {

    // Base URL comes from test.properties through playwright.config.ts
    await page.goto('/');

    const boschOnlineShopPage = new BoschOnlineShopPage(page);

    const postCode =
        TestData.get('TC_0004', 'postCode');
    const title =
        TestData.get('TC_0004', 'title');
    const firstName =
        TestData.get('TC_0004', 'firstName');
    const lastName =
        TestData.get('TC_0004', 'lastName');
    const houseNumber =
        TestData.get('TC_0004', 'houseNumber');
    const building =
        TestData.get('TC_0004', 'building');
    const streetName =
        TestData.get('TC_0004', 'streetName');
    const selectIfCommercialLiftIsAvailable =
        TestData.get('TC_0004', 'selectIfCommercialLiftIsAvailable');
    const pleaseSelectYourStateOrRegion =
        TestData.get('TC_0004', 'pleaseSelectYourStateOrRegion');
    const floorNumber =
        TestData.get('TC_0004', 'floorNumber');
    const city =
        TestData.get('TC_0004', 'city');
    const mobileNumber =
        TestData.get('TC_0004', 'mobileNumber');
    const email =
        TestData.get('TC_0004', 'email');

    await boschOnlineShopPage.clickAcceptAll();

    await boschOnlineShopPage.verifyHomeAppliancesPageIsDisplayed();

    await boschOnlineShopPage.clickSearch();
    await boschOnlineShopPage.searchForProduct('Series 6 washing machine');
    await boschOnlineShopPage.addProductToCart('Series 6 washing machine, front loader 9 kg 1200 rpm');

    await boschOnlineShopPage.verifyUpgradeYourProductPageIsDisplayed();

    await boschOnlineShopPage.clickContinueToCart();

    await boschOnlineShopPage.verifyYourLocationPageIsDisplayed();

    await boschOnlineShopPage.enterPostCode(postCode);
    await boschOnlineShopPage.clickApplyPinCode();
    await boschOnlineShopPage.clickContinueToCheckout();

    await boschOnlineShopPage.verifyShippingInformationPageIsDisplayed();

    await boschOnlineShopPage.selectTitle(title);
    await boschOnlineShopPage.enterFirstName(firstName);
    await boschOnlineShopPage.enterLastName(lastName);
    await boschOnlineShopPage.enterHouseNumber(houseNumber);
    await boschOnlineShopPage.enterBuilding(building);
    await boschOnlineShopPage.enterStreetName(streetName);
    await boschOnlineShopPage.selectSelectIfCommercialLiftIsAvailable(selectIfCommercialLiftIsAvailable);
    await boschOnlineShopPage.selectPleaseSelectYourStateOrRegion(pleaseSelectYourStateOrRegion);
    await boschOnlineShopPage.enterFloorNumber(floorNumber);
    await boschOnlineShopPage.enterCity(city);
    await boschOnlineShopPage.enterMobileNumber(mobileNumber);
    await boschOnlineShopPage.enterEmail(email);
    await boschOnlineShopPage.clickSave();

    await boschOnlineShopPage.verifyDeliveryInformationPageIsDisplayed();
});

test('TC_0005 - Search for desired product, select and add to cart enter shipping details and verify payment page', async ({ page }) => {

    // Base URL comes from test.properties through playwright.config.ts
    await page.goto('/');

    const boschOnlineShopPage = new BoschOnlineShopPage(page);

    const postCode =
        TestData.get('TC_0005', 'postCode');
    const title =
        TestData.get('TC_0005', 'title');
    const firstName =
        TestData.get('TC_0005', 'firstName');
    const lastName =
        TestData.get('TC_0005', 'lastName');
    const houseNumber =
        TestData.get('TC_0005', 'houseNumber');
    const building =
        TestData.get('TC_0005', 'building');
    const streetName =
        TestData.get('TC_0005', 'streetName');
    const selectIfCommercialLiftIsAvailable =
        TestData.get('TC_0005', 'selectIfCommercialLiftIsAvailable');
    const pleaseSelectYourStateOrRegion =
        TestData.get('TC_0005', 'pleaseSelectYourStateOrRegion');
    const floorNumber =
        TestData.get('TC_0005', 'floorNumber');
    const city =
        TestData.get('TC_0005', 'city');
    const mobileNumber =
        TestData.get('TC_0005', 'mobileNumber');
    const email =
        TestData.get('TC_0005', 'email');

    await boschOnlineShopPage.clickAcceptAll();

    await boschOnlineShopPage.verifyHomeAppliancesPageIsDisplayed();

    await boschOnlineShopPage.clickSearch();
    await boschOnlineShopPage.searchForProduct('Series 6 washing machine');
    await boschOnlineShopPage.addProductToCart('Series 6 washing machine, front loader 9 kg 1200 rpm');

    await boschOnlineShopPage.verifyUpgradeYourProductPageIsDisplayed();

    await boschOnlineShopPage.clickContinueToCart();

    await boschOnlineShopPage.verifyYourLocationPageIsDisplayed();

    await boschOnlineShopPage.enterPostCode(postCode);
    await boschOnlineShopPage.clickApplyPinCode();
    await boschOnlineShopPage.clickContinueToCheckout();

    await boschOnlineShopPage.verifyShippingInformationPageIsDisplayed();

    await boschOnlineShopPage.selectTitle(title);
    await boschOnlineShopPage.enterFirstName(firstName);
    await boschOnlineShopPage.enterLastName(lastName);
    await boschOnlineShopPage.enterHouseNumber(houseNumber);
    await boschOnlineShopPage.enterBuilding(building);
    await boschOnlineShopPage.enterStreetName(streetName);
    await boschOnlineShopPage.selectSelectIfCommercialLiftIsAvailable(selectIfCommercialLiftIsAvailable);
    await boschOnlineShopPage.selectPleaseSelectYourStateOrRegion(pleaseSelectYourStateOrRegion);
    await boschOnlineShopPage.enterFloorNumber(floorNumber);
    await boschOnlineShopPage.enterCity(city);
    await boschOnlineShopPage.enterMobileNumber(mobileNumber);
    await boschOnlineShopPage.enterEmail(email);
    await boschOnlineShopPage.clickSave();

    await boschOnlineShopPage.verifyDeliveryInformationPageIsDisplayed();

    await boschOnlineShopPage.clickContinue();

    await boschOnlineShopPage.verifyPleaseEnterYourPaymentInformationPageIsDisplayed();
});

test('TC_0006 - Search for desired product, verify product not avaiable', async ({ page }) => {

    // Base URL comes from test.properties through playwright.config.ts
    await page.goto('/');

    const boschOnlineShopPage = new BoschOnlineShopPage(page);

    await boschOnlineShopPage.clickAcceptAll();

    await boschOnlineShopPage.verifyHomeAppliancesPageIsDisplayed();

    await boschOnlineShopPage.clickSearch();
    await boschOnlineShopPage.searchForProduct('Series 6 washing machine');

    await boschOnlineShopPage.verifyProductNotAvailablePageIsDisplayed();
});

test('TC_0007 - Search for mixer grinder, select and add to cart enter shipping details and verify Delivery Infiormation Page', async ({ page }) => {

    // Base URL comes from test.properties through playwright.config.ts
    await page.goto('/');

    const boschOnlineShopPage = new BoschOnlineShopPage(page);

    const postCode =
        TestData.get('TC_0007', 'postCode');
    const title =
        TestData.get('TC_0007', 'title');
    const firstName =
        TestData.get('TC_0007', 'firstName');
    const lastName =
        TestData.get('TC_0007', 'lastName');
    const houseNumber =
        TestData.get('TC_0007', 'houseNumber');
    const building =
        TestData.get('TC_0007', 'building');
    const streetName =
        TestData.get('TC_0007', 'streetName');
    const selectIfCommercialLiftIsAvailable =
        TestData.get('TC_0007', 'selectIfCommercialLiftIsAvailable');
    const pleaseSelectYourStateOrRegion =
        TestData.get('TC_0007', 'pleaseSelectYourStateOrRegion');
    const floorNumber =
        TestData.get('TC_0007', 'floorNumber');
    const city =
        TestData.get('TC_0007', 'city');
    const mobileNumber =
        TestData.get('TC_0007', 'mobileNumber');
    const email =
        TestData.get('TC_0007', 'email');

    await boschOnlineShopPage.clickAcceptAll();

    await boschOnlineShopPage.verifyHomeAppliancesPageIsDisplayed();
    await boschOnlineShopPage.clickSearch();
    await boschOnlineShopPage.searchForProduct('Mixer Grinder TrueMixx');
    await boschOnlineShopPage.addProductToCart('Mixer Grinder TrueMixx Pro 1000 W Dark grey metallic');

    await boschOnlineShopPage.verifyUpgradeYourProductPageIsDisplayed();

    await boschOnlineShopPage.clickContinueToCart();

    await boschOnlineShopPage.verifyYourLocationPageIsDisplayed();

    await boschOnlineShopPage.enterPostCode(postCode);
    await boschOnlineShopPage.clickApplyPinCode();
    await boschOnlineShopPage.clickContinueToCheckout();

    await boschOnlineShopPage.verifyShippingInformationPageIsDisplayed();

    await boschOnlineShopPage.selectTitle(title);
    await boschOnlineShopPage.enterFirstName(firstName);
    await boschOnlineShopPage.enterLastName(lastName);
    await boschOnlineShopPage.enterHouseNumber(houseNumber);
    await boschOnlineShopPage.enterBuilding(building);
    await boschOnlineShopPage.enterStreetName(streetName);
    await boschOnlineShopPage.selectSelectIfCommercialLiftIsAvailable(selectIfCommercialLiftIsAvailable);
    await boschOnlineShopPage.selectPleaseSelectYourStateOrRegion(pleaseSelectYourStateOrRegion);
    await boschOnlineShopPage.enterFloorNumber(floorNumber);
    await boschOnlineShopPage.enterCity(city);
    await boschOnlineShopPage.enterMobileNumber(mobileNumber);
    await boschOnlineShopPage.enterEmail(email);
    await boschOnlineShopPage.clickSave();

    await boschOnlineShopPage.verifyDeliveryInformationPageIsDisplayed();

    await boschOnlineShopPage.clickContinue();

    await boschOnlineShopPage.verifyPleaseEnterYourPaymentInformationPageIsDisplayed();
});

test('TC_0008 - Verify Outlet locations', async ({ page }) => {

    // Base URL comes from test.properties through playwright.config.ts
    await page.goto('/');

    const boschOnlineShopPage = new BoschOnlineShopPage(page);

    await boschOnlineShopPage.clickAcceptAll();

    await boschOnlineShopPage.verifyHomeAppliancesPageIsDisplayed();

    await boschOnlineShopPage.clickExperienceBosch();
    await boschOnlineShopPage.clickOutlets();

    await boschOnlineShopPage.verifyOutletsPageIsDisplayed();
    await boschOnlineShopPage.verifyLocationsPageIsDisplayed();
});

