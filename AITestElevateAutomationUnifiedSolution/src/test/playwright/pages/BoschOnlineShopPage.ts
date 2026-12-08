import { Page } from '@playwright/test';
import { DriverActions } from '../framework/DriverActions';
import { SelectorSpec } from '../framework/selfhealing/SelectorSpec';

/**
 * Page Object generated from Excel.
 *
 * Locators below are best-effort placeholders declared as
 * SelectorSpec objects, so DriverActions can self-heal them,
 * persist the fix and write it back into this file.
 * They are refined later by the Playwright/MCP workflow
 * using generation-metadata/<Page>.json.
 */
export class BoschOnlineShopPage {

    private static readonly PAGE = 'BoschOnlineShopPage';

    private readonly page: Page;

    private readonly acceptAllButton: SelectorSpec;
    private readonly homeAppliancesPageHeading: SelectorSpec;
    private readonly experienceBoschButton: SelectorSpec;
    private readonly outletsButton: SelectorSpec;
    private readonly outletsPageHeading: SelectorSpec;
    private readonly continueToCartButton: SelectorSpec;
    private readonly yourLocationPageHeading: SelectorSpec;
    private readonly searchButton: SelectorSpec;
    private readonly searchInput: SelectorSpec;
    private readonly addToCartButton: SelectorSpec;
    private readonly upgradeYourProductPageHeading: SelectorSpec;
    private readonly postCodeInput: SelectorSpec;
    private readonly applyPinCodeButton: SelectorSpec;
    private readonly continueToCheckoutButton: SelectorSpec;
    private readonly shippingInformationPageHeading: SelectorSpec;
    private readonly titleDropdown: SelectorSpec;
    private readonly firstNameInput: SelectorSpec;
    private readonly lastNameInput: SelectorSpec;
    private readonly houseNumberInput: SelectorSpec;
    private readonly buildingInput: SelectorSpec;
    private readonly streetNameInput: SelectorSpec;
    private readonly selectIfCommercialLiftIsAvailableDropdown: SelectorSpec;
    private readonly pleaseSelectYourStateOrRegionDropdown: SelectorSpec;
    private readonly floorNumberInput: SelectorSpec;
    private readonly cityInput: SelectorSpec;
    private readonly mobileNumberInput: SelectorSpec;
    private readonly emailInput: SelectorSpec;
    private readonly saveButton: SelectorSpec;
    private readonly deliveryInformationPageHeading: SelectorSpec;
    private readonly continueButton: SelectorSpec;
    private readonly pleaseEnterYourPaymentInformationPageHeading: SelectorSpec;
    private readonly productNotAvailablePageHeading: SelectorSpec;
    private readonly locationsPageHeading: SelectorSpec;

    constructor(page: Page) {

        this.page = page;

        const P = BoschOnlineShopPage.PAGE;

        // Accept all (click) - role locator from 01-home.json
        this.acceptAllButton =
            SelectorSpec.role('button', 'Accept all').strict()
                .as(P, 'acceptAllButton', 'Accept all');

        // Home Appliances (verifyPage) - testid locator from 01-accept-all.json
        this.homeAppliancesPageHeading =
            SelectorSpec.testId('header-tagline')
                .as(P, 'homeAppliancesPageHeading', 'Home Appliances', { pageVerification: true });

        // Experience Bosch (click) - role locator from 01-accept-all.json
        // (testid 'prominent-link' is shared by every main-nav entry)
        this.experienceBoschButton =
            SelectorSpec.role('button', 'Experience').strict()
                .as(P, 'experienceBoschButton', 'Experience Bosch');

        // TODO: MCP locator - Outlets (click)
        // Not in any snapshot: the Experience Bosch flyout was never captured.
        this.outletsButton =
            SelectorSpec.role('link', 'Outlets').first()
                .as(P, 'outletsButton', 'Outlets');

        // TODO: MCP locator - Outlets (verifyPage)
        // Not in any snapshot: the Outlets page was never reached.
        this.outletsPageHeading =
            SelectorSpec.role('heading', 'Outlets').first()
                .as(P, 'outletsPageHeading', 'Outlets', { pageVerification: true });

        // Continue to cart (click) - testid locator from 06-upgrade-your-product.json
        // DEMO-CORRUPTED: real testid is
        // 'cart-drawer-add-to-cart-confirmation-goto-cart-page'.
        // Routed to MCP: the drawer sits on top of the full product grid, so
        // the static pass scores hundreds of cart-related candidates first.
        // MCP repairs it straight from the link's accessible name.
        this.continueToCartButton =
            SelectorSpec.testId('cart-drawer-goto-cart')
                .as(P, 'continueToCartButton', 'Continue to cart', { mcpOnly: true });

        // Your location (verifyPage) - role locator from 08-your-location.json
        this.yourLocationPageHeading =
            SelectorSpec.role('heading', 'Your location').strict()
                .as(P, 'yourLocationPageHeading', 'Your location', { pageVerification: true });

        // Search (click) - testid locator from 01-accept-all.json
        this.searchButton =
            SelectorSpec.testId('search-icon')
                .as(P, 'searchButton', 'Search');

        // Search (search) - placeholder locator from 04-search.json
        // The overlay input has no accessible name, only a placeholder.
        this.searchInput =
            SelectorSpec.placeholder('Type to search...').strict()
                .as(P, 'searchInput', 'Search');

        // Add to cart (addToCart) - testid locator from 05-add-to-cart.json
        // Every product card repeats this testid, so the product name is
        // applied per call in addProductToCart().
        this.addToCartButton =
            SelectorSpec.testId('add-to-cart-button').first()
                .as(P, 'addToCartButton', 'Add to cart');

        // Upgrade your product (verifyPage) - testid locator from 06-upgrade-your-product.json
        this.upgradeYourProductPageHeading =
            SelectorSpec.testId('cart-drawer-add-to-cart-confirmation-headline')
                .as(P, 'upgradeYourProductPageHeading', 'Upgrade your product', { pageVerification: true });

        // Post Code (enterText) - role locator from 08-your-location.json
        this.postCodeInput =
            SelectorSpec.role('textbox', 'Enter pin code').strict()
                .as(P, 'postCodeInput', 'Pin Code');

        // Apply pin code (click) - role locator from 08-your-location.json
        // DEMO-CORRUPTED: real accessible name is 'Apply pin code'.
        // Expected repair: STATIC - the button has no testid, but role
        // 'button' + name 'Apply pin code' is unique in the digest.
        this.applyPinCodeButton =
            SelectorSpec.role('button', 'Apply pincode now').strict()
                .as(P, 'applyPinCodeButton', 'Apply pin code');

        // Continue to Checkout (click) - testid locator from 08-your-location.json
        // DEMO-CORRUPTED: real testid is 'continue-button'.
        // Routed to MCP: 'continue-button' is reused on the cart, delivery and
        // payment steps, so a digest-unique testid is not guaranteed. MCP
        // repairs it from the button's accessible name instead.
        this.continueToCheckoutButton =
            SelectorSpec.testId('checkout-continue-btn')
                .as(P, 'continueToCheckoutButton', 'Continue to Checkout', { mcpOnly: true });

        // Shipping Information (verifyPage) - role locator from 12-shipping-information.json
        this.shippingInformationPageHeading =
            SelectorSpec.role('heading', 'Shipping Information').strict()
                .as(P, 'shippingInformationPageHeading', 'Shipping Information', { pageVerification: true });

        // Title (selectDropdown) - testid locator from 12-shipping-information.json
        // DEMO-CORRUPTED: real testid is
        // 'configurable-form-select-deliveryAddress-title'.
        // Routed to MCP: repaired from the combobox's accessible name.
        this.titleDropdown =
            SelectorSpec.testId('deliveryAddress-title-select')
                .as(P, 'titleDropdown', 'Title', { mcpOnly: true });

        // First Name (enterText) - testid locator from 12-shipping-information.json
        // DEMO-CORRUPTED: real testid is
        // 'configurable-form-input-deliveryAddress-firstName'.
        // Expected repair: STATIC - the label 'First Name*' scores against the
        // element name and the real testid is unique in the digest.
        this.firstNameInput =
            SelectorSpec.testId('configurable-form-input-firstName')
                .as(P, 'firstNameInput', 'First Name');

        // Last Name (enterText) - testid locator from 12-shipping-information.json
        this.lastNameInput =
            SelectorSpec.testId('configurable-form-input-deliveryAddress-lastName')
                .as(P, 'lastNameInput', 'Last Name');

        // House Number (enterText) - testid locator from 12-shipping-information.json
        this.houseNumberInput =
            SelectorSpec.testId('configurable-form-input-deliveryAddress-houseNumber')
                .as(P, 'houseNumberInput', 'House Number');

        // Building (enterText) - testid locator from 12-shipping-information.json
        this.buildingInput =
            SelectorSpec.testId('configurable-form-input-deliveryAddress-building')
                .as(P, 'buildingInput', 'Building');

        // Street Name (enterText) - testid locator from 12-shipping-information.json
        this.streetNameInput =
            SelectorSpec.testId('configurable-form-input-deliveryAddress-streetName')
                .as(P, 'streetNameInput', 'Street Name');

        // Select if commercial lift is available (selectDropdown) - testid locator from 12-shipping-information.json
        this.selectIfCommercialLiftIsAvailableDropdown =
            SelectorSpec.testId('configurable-form-select-deliveryAddress-elevatorAvailable')
                .as(P, 'selectIfCommercialLiftIsAvailableDropdown', 'Select if commercial lift is available');

        // Please select your state or region (selectDropdown) - testid locator from 12-shipping-information.json
        this.pleaseSelectYourStateOrRegionDropdown =
            SelectorSpec.testId('configurable-form-select-deliveryAddress-region')
                .as(P, 'pleaseSelectYourStateOrRegionDropdown', 'Please select your state or region');

        // Floor number (enterText) - testid locator from 12-shipping-information.json
        this.floorNumberInput =
            SelectorSpec.testId('configurable-form-input-deliveryAddress-floor')
                .as(P, 'floorNumberInput', 'Floor number');

        // City (enterText) - testid locator from 12-shipping-information.json
        // DEMO-CORRUPTED: real testid is
        // 'configurable-form-input-deliveryAddress-city'.
        // Expected repair: STATIC - label 'City*' matches, real testid unique.
        this.cityInput =
            SelectorSpec.testId('deliveryAddress-city-input')
                .as(P, 'cityInput', 'City');

        // Mobile number (enterText) - testid locator from 12-shipping-information.json
        this.mobileNumberInput =
            SelectorSpec.testId('configurable-form-input-deliveryAddress-phone')
                .as(P, 'mobileNumberInput', 'Mobile number');

        // Email (enterText) - testid locator from 12-shipping-information.json
        this.emailInput =
            SelectorSpec.testId('configurable-form-input-deliveryAddress-email')
                .as(P, 'emailInput', 'Email');

        // Save (click) - testid locator from 12-shipping-information.json
        // DEMO-CORRUPTED: real testid is 'form-submit-button'.
        // Expected repair: STATIC - the button's name 'Save' is an exact match
        // for the element name and the real testid is unique in the digest.
        this.saveButton =
            SelectorSpec.testId('form-save-button')
                .as(P, 'saveButton', 'Save');

        // Delivery Information (verifyPage) - role locator from 26-delivery-information.json
        this.deliveryInformationPageHeading =
            SelectorSpec.role('heading', 'Delivery Information').strict()
                .as(P, 'deliveryInformationPageHeading', 'Delivery Information', { pageVerification: true });

        // Continue (click) - testid locator from 26-delivery-information.json
        this.continueButton =
            SelectorSpec.testId('continue-button')
                .as(P, 'continueButton', 'Continue');

        // Please enter your payment information (verifyPage) - role locator from 28-payment-information.json
        this.pleaseEnterYourPaymentInformationPageHeading =
            SelectorSpec.role('heading', 'Please enter your payment information').strict()
                .as(P, 'pleaseEnterYourPaymentInformationPageHeading', 'Please enter your payment information', { pageVerification: true });

        // TODO: MCP locator - Product not available (verifyPage)
        // Not in any snapshot: shown only when the pin code is unserviceable.
        this.productNotAvailablePageHeading =
            SelectorSpec.text('Product not available').first()
                .as(P, 'productNotAvailablePageHeading', 'Product not available', { pageVerification: true });

        // TODO: MCP locator - Locations (verifyPage)
        // Not in any snapshot: the Outlets page was never reached.
        this.locationsPageHeading =
            SelectorSpec.role('heading', 'Locations').first()
                .as(P, 'locationsPageHeading', 'Locations', { pageVerification: true });

    }

    /**
     * Excel step: click -> Accept all
     */
    async clickAcceptAll(): Promise<void> {

        await DriverActions.click(
            this.page,
            this.acceptAllButton,
            'Accept all'
        );
    }

    /**
     * Excel step: verifyPage -> Home Appliances
     */
    async verifyHomeAppliancesPageIsDisplayed(): Promise<void> {

        await DriverActions.expectVisible(
            this.page,
            this.homeAppliancesPageHeading,
            'Home Appliances page'
        );
    }

    /**
     * Excel step: click -> Experience Bosch
     */
    async clickExperienceBosch(): Promise<void> {

        await DriverActions.click(
            this.page,
            this.experienceBoschButton,
            'Experience Bosch'
        );
    }

    /**
     * Excel step: click -> Outlets
     */
    async clickOutlets(): Promise<void> {

        await DriverActions.click(
            this.page,
            this.outletsButton,
            'Outlets'
        );
    }

    /**
     * Excel step: verifyPage -> Outlets
     */
    async verifyOutletsPageIsDisplayed(): Promise<void> {

        await DriverActions.expectVisible(
            this.page,
            this.outletsPageHeading,
            'Outlets page'
        );
    }

    /**
     * Excel step: click -> Continue to cart
     */
    async clickContinueToCart(): Promise<void> {

        await DriverActions.click(
            this.page,
            this.continueToCartButton,
            'Continue to cart'
        );
    }

    /**
     * Excel step: verifyPage -> Your location
     */
    async verifyYourLocationPageIsDisplayed(): Promise<void> {

        await DriverActions.expectVisible(
            this.page,
            this.yourLocationPageHeading,
            'Your location page'
        );
    }

    /**
     * Excel step: click -> Search
     */
    async clickSearch(): Promise<void> {

        await DriverActions.click(
            this.page,
            this.searchButton,
            'Search'
        );
    }

    /**
     * Excel step: search -> Search
     */
    async searchForProduct(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.searchInput,
            value,
            'Search'
        );

        await DriverActions.press(
            this.page,
            this.searchInput,
            'Enter',
            'Search'
        );
    }

    /**
     * Excel step: addToCart -> Add to cart
     *
     * Every product card exposes the same `add-to-cart-button` testid, so
     * the button is narrowed by the product name when one is supplied.
     */
    async addProductToCart(value: string): Promise<void> {

        const target =
            value
                ? this.page.getByRole('button', {
                    name: `Add to cart ${value}`
                }).first()
                : this.addToCartButton;

        await DriverActions.click(
            this.page,
            target,
            value || 'Add to cart'
        );
    }

    /**
     * Excel step: verifyPage -> Upgrade your product
     */
    async verifyUpgradeYourProductPageIsDisplayed(): Promise<void> {

        await DriverActions.expectVisible(
            this.page,
            this.upgradeYourProductPageHeading,
            'Upgrade your product page'
        );
    }

    /**
     * Excel step: enterText -> Post Code
     */
    async enterPostCode(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.postCodeInput,
            value,
            'Post Code'
        );
    }

    /**
     * Excel step: click -> Apply pin code
     */
    async clickApplyPinCode(): Promise<void> {

        await DriverActions.click(
            this.page,
            this.applyPinCodeButton,
            'Apply pin code'
        );
    }

    /**
     * Excel step: click -> Continue to Checkout
     */
    async clickContinueToCheckout(): Promise<void> {

        await DriverActions.click(
            this.page,
            this.continueToCheckoutButton,
            'Continue to Checkout'
        );
    }

    /**
     * Excel step: verifyPage -> Shipping Information
     */
    async verifyShippingInformationPageIsDisplayed(): Promise<void> {

        await DriverActions.expectVisible(
            this.page,
            this.shippingInformationPageHeading,
            'Shipping Information page'
        );
    }

    /**
     * Excel step: selectDropdown -> Title
     */
    async selectTitle(value: string): Promise<void> {

        await DriverActions.selectOption(
            this.page,
            this.titleDropdown,
            value,
            'Title'
        );
    }

    /**
     * Excel step: enterText -> First Name
     */
    async enterFirstName(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.firstNameInput,
            value,
            'First Name'
        );
    }

    /**
     * Excel step: enterText -> Last Name
     */
    async enterLastName(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.lastNameInput,
            value,
            'Last Name'
        );
    }

    /**
     * Excel step: enterText -> House Number
     */
    async enterHouseNumber(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.houseNumberInput,
            value,
            'House Number'
        );
    }

    /**
     * Excel step: enterText -> Building
     */
    async enterBuilding(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.buildingInput,
            value,
            'Building'
        );
    }

    /**
     * Excel step: enterText -> Street Name
     */
    async enterStreetName(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.streetNameInput,
            value,
            'Street Name'
        );
    }

    /**
     * Excel step: selectDropdown -> Select if commercial lift is available
     */
    async selectSelectIfCommercialLiftIsAvailable(value: string): Promise<void> {

        await DriverActions.selectOption(
            this.page,
            this.selectIfCommercialLiftIsAvailableDropdown,
            value,
            'Select if commercial lift is available'
        );
    }

    /**
     * Excel step: selectDropdown -> Please select your state or region
     */
    async selectPleaseSelectYourStateOrRegion(value: string): Promise<void> {

        await DriverActions.selectOption(
            this.page,
            this.pleaseSelectYourStateOrRegionDropdown,
            value,
            'Please select your state or region'
        );
    }

    /**
     * Excel step: enterText -> Floor number
     */
    async enterFloorNumber(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.floorNumberInput,
            value,
            'Floor number'
        );
    }

    /**
     * Excel step: enterText -> City
     */
    async enterCity(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.cityInput,
            value,
            'City'
        );
    }

    /**
     * Excel step: enterText -> Mobile number
     */
    async enterMobileNumber(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.mobileNumberInput,
            value,
            'Mobile number'
        );
    }

    /**
     * Excel step: enterText -> Email
     */
    async enterEmail(value: string): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.emailInput,
            value,
            'Email'
        );
    }

    /**
     * Excel step: click -> Save
     */
    async clickSave(): Promise<void> {

        await DriverActions.click(
            this.page,
            this.saveButton,
            'Save'
        );
    }

    /**
     * Excel step: verifyPage -> Delivery Information
     */
    async verifyDeliveryInformationPageIsDisplayed(): Promise<void> {

        await DriverActions.expectVisible(
            this.page,
            this.deliveryInformationPageHeading,
            'Delivery Information page'
        );
    }

    /**
     * Excel step: click -> Continue
     */
    async clickContinue(): Promise<void> {

        await DriverActions.click(
            this.page,
            this.continueButton,
            'Continue'
        );
    }

    /**
     * Excel step: verifyPage -> Please enter your payment information
     */
    async verifyPleaseEnterYourPaymentInformationPageIsDisplayed(): Promise<void> {

        await DriverActions.expectVisible(
            this.page,
            this.pleaseEnterYourPaymentInformationPageHeading,
            'Please enter your payment information page'
        );
    }

    /**
     * Excel step: verifyPage -> Product not available
     */
    async verifyProductNotAvailablePageIsDisplayed(): Promise<void> {

        await DriverActions.expectVisible(
            this.page,
            this.productNotAvailablePageHeading,
            'Product not available page'
        );
    }

    /**
     * Excel step: verifyPage -> Locations
     */
    async verifyLocationsPageIsDisplayed(): Promise<void> {

        await DriverActions.expectVisible(
            this.page,
            this.locationsPageHeading,
            'Locations page'
        );
    }

}
