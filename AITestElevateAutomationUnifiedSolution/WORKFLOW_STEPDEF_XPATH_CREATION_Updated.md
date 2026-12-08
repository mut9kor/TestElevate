# Workflow: Step Definition Implementation with Live XPath Creation

## Objective

Implement the supplied feature using the existing automation framework.

Rules:

- Reuse existing code whenever possible.
- Generate only code required by the current step definition of the feature.
- Generate only stable locators.
- Do not generate boilerplate or future code.
- Stop once all feature steps are implemented.
- Do not change the  feature file or already present definition only generate missing code inside step definition by calling page objects and common methods

[//]: # (## Overview)

[//]: # (This workflow automates the creation of fully implemented step definition files with real XPaths captured from the live application. )

[//]: # (It follows the pattern established in `Home_pageSteps.java`.)

## How to Use

### Step 1: Provide the Feature File
Tell me: **"Create step definitions for [feature_file_name].feature"**

I will:
1. Read the feature file to extract all steps
2. Ask you for the application URL/page to inspect 

### Step 2: Live Application Inspection
I will:
1. Navigate to the relevant page in the application
2. Login if needed using credentials from `test.properties`.
3. Discover stable element attributes including data-testid, id, aria-label, name, role, visible text, and other reliable attributes. Prefer data-testid when available.
4. Inspect only the pages and controls referenced by the current feature.
5. Generate only the minimum stable locators required to execute and verify the feature.



#### Structure Pattern: java
### Output Requirements

Generate only:

- required By locators
- required step definitions
- required helper methods
- required page object calls

#### Locator Priority:
1. `data-testid` attribute (most stable) → `By.cssSelector("[data-testid='...']")`
2. `id` attribute → `By.id("...")`
3. `aria-label` attribute → `By.cssSelector("[aria-label='...']")`
4. Semantic XPath → `By.xpath("//button[text()='...']")`
4. name
5. role
6. stable CSS
7. semantic XPath

Avoid dynamic IDs, indexes, and absolute XPath.

#### Parameter Naming Convention:
- **UI control params** (buttons, tabs, icons): `elementName`
- **Test data params** (usernames, companies): Use original quoted value as identifier

#### Implementation Pattern:
- All `By` locators declared as **instance fields** at the top of the class (like page objects)
- Steps use `homePage().methodName(byLocator, ...)` pattern
- Test data retrieved via examples
- Assertions use `homePage().verifyResult(condition, message)`
- Waits use `homePage().waitForElementToBeVisible(byLocator, timeout, description)`

---

## Locator Discovery Rules

Generate locators only for elements referenced by the feature:

- buttons
- inputs
- dropdowns
- links
- tabs
- dialogs
- verification elements

Ignore everything else.

---

## Project Files

- Feature: src/test/resources/features/*.feature
- Step Definitions: src/test/java/stepdefinitions/
- Page Objects: src/test/java/pageobjects/pagesweb/
- Test Data: src/main/resources/test.properties
---
## Scope

Generate only code required to execute and verify the current feature.
Stop once every feature step is implemented.

Do not generate:

- unused locators
- unused helper methods
- unused page object methods
- locators for unrelated dialogs
- future scenario locators
- duplicate dynamic locator builders
- do not regenerate existing feature file and step definition glue

Keep the output concise.

## Reuse Existing Code

Before generating new locators or helper methods:
Reuse existing page object methods, helper methods, dynamic locator builders, and locators whenever possible.
Only create new code when no suitable implementation exists.
Stop generating code once all feature steps are fully implemented.
Do not add utility methods or locators that are not required by the current feature.

## Existing Code First

Search the existing project before generating code.

Reuse existing:

- page object methods
- helper methods
- locators
- dynamic locator builders

Create new code only when no suitable implementation exists.

## BDD Parameter Rules

Interpret feature parameters as follows:

### Quoted values: "..."

Values enclosed in double quotes are literal values from the feature.

Treat them exactly as written.

Examples:

"user clicks on "Search""
"user is able to see "Shipping Information" page"
"user searches "Series 6 washing machine" product"

These represent:
- UI control names
- page names
- button text
- labels
- product names
- literal verification text

Do not replace or resolve them from the Examples table.

---

### Scenario Outline values: <...>

Values enclosed in angle brackets are Scenario Outline placeholders.

Resolve them using the corresponding column from the Examples table.

Examples:

<Post Code>
<First Name>
<Email>
<City>

Treat these as test data.

Generate step definitions using Cucumber parameters.

Retrieve the runtime value from the Examples row.

Do not treat these as literal UI text.

---

### Rule

"..." = literal feature text

<...> = Scenario Outline example parameter

---

### ⭐ Field-Identified Scenario Outline Steps (Preferred Pattern)

When a step combines a **quoted literal field/dropdown name** with a **Scenario Outline placeholder value** in the same step, e.g.:

```
user enters text in "First Name" as <First Name>
user enters text in "House Number" as <House Number>
user selects dropdown "Title" as <Title>
user selects dropdown "Please select your state or region" as <Please select your state or region>
```

Generate the step definition using a **regex-style Cucumber annotation** combining a `{string}`-style capture for the quoted field name with a `(.+)` capture for the placeholder value, and route via `switch (fieldName)` — NOT position-based counters. This keeps routing order-independent and self-describing, since a quoted field name never changes meaning if the step order in the feature file changes.

```java
@When("^user enters text in \"([^\"]*)\" as (.+)$")
public void userEntersValue(String fieldName, String value) {
    // 'value' comes directly from the Examples table - use as-is, no lookup needed
    if (value.startsWith("\"") && value.endsWith("\"")) {
        value = value.substring(1, value.length() - 1);
    }

    switch (fieldName) {
        case "First Name":
            homePage().waitForElementToBeVisible(byFirstNameInput, 10, "First Name Input");
            homePage().enterText(byFirstNameInput, value, 10, "First Name Input");
            break;
        case "House Number":
            homePage().enterText(byHouseNumberInput, value, 10, "House Number Input");
            break;
        // ... one case per field referenced by the current feature ...
        default:
            // Generic fallback: build a locator dynamically from the field name itself
            By genericInput = By.xpath(
                    "//input[contains(@placeholder,'" + fieldName + "') " +
                            "or contains(@name,'" + fieldName + "') or contains(@placeholder,'" + fieldName.toLowerCase() + "')]"
            );
            homePage().enterText(genericInput, value, 10);
            log.warn("Extra unexpected enter step field: " + fieldName);
            break;
    }
}

@When("^user selects dropdown \"([^\"]*)\" as (.+)$")
public void userSelectsDropdown(String dropdown, String value) {
    // 'value' comes directly from the Examples table - use as-is, no lookup needed
    if (value.startsWith("\"") && value.endsWith("\"")) {
        value = value.substring(1, value.length() - 1);
    }

    switch (dropdown) {
        case "Title":
            selectCustomDropdownOption(byTitleDropDownButton, value);
            break;
        // ... one case per dropdown referenced by the current feature ...
        default:
            log.warn("Extra unexpected select field: " + dropdown);
            break;
    }
}
```

**Rules:**
- Prefer this pattern over position/counter-based routing (`enterStepCounter`, `selectStepCounter`) for any repeated verb (`enters`, `selects`) applied to multiple named fields.
- The `value` param is a Scenario Outline placeholder → use as-is, never call `ScenarioContext.getTestData()` on it.
- The `fieldName`/`dropdown` param is a literal UI/field identifier → used only to select the `switch` case (and to build the generic fallback locator); do not look it up in test data either.
- Always include a generic `default` case with a dynamically-built locator from the field name string, so an unmapped/new Examples column doesn't hard-fail.
- Only add `switch` cases for fields actually referenced by the current feature file — do not pre-generate cases for fields not yet present.


## Mandatory MCP Usage
Before generating any locator:
1. Use the Playwright MCP browser tools to open the application.
2. Navigate to the page required by the current feature.
3. Inspect the live DOM using Playwright MCP.
4. Generate locators only from the live DOM.
5. Do not infer or invent locators.
6. Do not generate placeholder locators.
7. If the page cannot be inspected, stop and report that live inspection could not be completed.

## Locator Source
The source of truth for all locators is the live application accessed through Playwright MCP.
Never generate locators from:
- feature text
- assumptions
- previous examples
- placeholder XPath

Every generated locator must be verified against the live DOM before being added to the step definition.

# Execution Rules

Execute the workflow sequentially.

Do not continue to the next step until the current step succeeds.

If any required step cannot be completed, stop immediately and explain why.

Never guess missing information.
Never continue with partial implementations.

# Stop Conditions

Stop immediately if any of the following occurs:

- the feature file cannot be read
- the application cannot be opened
- Playwright MCP cannot connect
- login fails
- the required page cannot be reached
- a required element cannot be located in the live DOM
- the requested step definition cannot be generated

Do not inspect unrelated pages.

Do not continue searching for alternatives.

Report the reason and stop.

# MCP Rules

Inspect only the page required by the current feature.

Locate only elements referenced by the current step.

After the locator is found,
stop inspecting the page.

Do not inspect unrelated dialogs.

Do not inspect additional tabs.

Do not browse the application looking for similar controls.

Do not navigate away from the current page unless required by the next feature step.

# Generation Rules

For each feature step:

1. Search existing step definitions.
2. If found, reuse it.
5. Otherwise inspect using Playwright MCP.
6. Generate only the code required for that step.
7. Continue to the next step.

When the last feature step has been implemented,
stop immediately.

Do not optimize.

Do not refactor.

Do not improve existing code.

Do not generate additional helper methods.

Do not generate future locators.

# One-Step Rule

Each feature step must result in exactly one of the following:

- reuse existing implementation
- generate a new implementation
- stop with an explanation

Never perform multiple exploratory attempts for the same step.
