import { test, expect } from '@playwright/test';
import { ExamplePage } from '../pages/ExamplePage';
import TestData from "../Config/TestData";
test('Example test', async ({ page }) => {
    // URL comes from test.properties through playwright.config.ts
        await page.goto('/');

    const examplePage = new ExamplePage(page);
     const firstName =
            TestData.get('TC001', 'firstName');

        const postCode =
            TestData.get('TC001', 'postCode');

        const title =
            TestData.get('TC001', 'title');

    await examplePage.enterFirstName(firstName);
    await examplePage.enterPostCode(postCode);
    await examplePage.selectTitle(title);
    await examplePage.clickContinue();
});

