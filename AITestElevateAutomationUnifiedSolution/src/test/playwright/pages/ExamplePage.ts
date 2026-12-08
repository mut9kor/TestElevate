import { Page, Locator } from '@playwright/test';
import { DriverActions } from '../framework/DriverActions';

export class ExamplePage {

    private readonly page: Page;

    private readonly firstName: Locator;
    private readonly postCode: Locator;
    private readonly title: Locator;
    private readonly continueButton: Locator;

    constructor(page: Page) {

        this.page = page;

        this.firstName =
            page.getByLabel('First Name');

        this.postCode =
            page.getByLabel('Post Code');

        this.title =
            page.getByLabel('Title');

        this.continueButton =
            page.getByRole('button', {
                name: 'Continue'
            });
    }


    async enterFirstName(
        value: string
    ): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.firstName,
            value,
            'First Name'
        );
    }


    async enterPostCode(
        value: string
    ): Promise<void> {

        await DriverActions.fill(
            this.page,
            this.postCode,
            value,
            'Post Code'
        );
    }


    async selectTitle(
        value: string
    ): Promise<void> {

        await DriverActions.selectOption(
            this.page,
            this.title,
            value,
            'Title'
        );
    }

    async clickContinue(): Promise<void> {

        await DriverActions.click(
            this.page,
            this.continueButton,
            'Continue'
        );
    }
}