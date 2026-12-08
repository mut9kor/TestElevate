# Skill Guide: Step Definition & Test Data Creation
## Project: RRPS_FirstAIHybridProject

---

## 📁 Files Involved

| Purpose          | File Path                                                                 |
|------------------|---------------------------------------------------------------------------|
| Feature file     | `src/test/resources/features/web/*.feature`                               |
| Step definitions | `src/test/java/stepdefinitions/<FeatureName>Steps.java`                   |
| Page objects     | `src/test/java/pageobjects/pagesweb/*.java`                              |
| Test data        | `src/main/resources/TestData/TestEnvironment/testdata.json`               |

---

## 🔁 Step-by-Step Workflow

### STEP 1 — Feature File

```gherkin
@Web
Feature: Feature Name

  Background:
    Given mtu Go app is launched
    Then user clicks on sign in/register
    And user click on "Use an email and password" static text
    When user logs in with username "mtuGo_Username" and password "mtuGo_Password"
    Then user should be in "Home" tab

  @QTM-XXXX
  Scenario: Scenario Description
    And verify user able to see "Edit" button in right side corner of home page
    When user clicks on "Edit" button
    Then verify user should be in "Home page" in "Edit mode"
```

**Rules:**
- Each scenario MUST have a unique `@QTM-XXXX` tag
- Values inside `"..."` fall into TWO categories:
  - **UI controls** (buttons, tabs, pages, modes, links, sections) → passed directly to page object methods
  - **Test data** (usernames, passwords, companies, expected messages) → looked up from `testdata.json`
- Feature tag `@Web` triggers browser launch via Hooks
- Background contains shared login steps (written once, applies to all scenarios)

---

### STEP 2 — Step Definition (Page Object Model)

```java
// Page object instantiation
private HomePage homePage() {
    return new HomePage(ScenarioContext.getDriver(), ScenarioContext.getLogger(), null);
}

// Step for UI CONTROL — parameter is a control name, NOT test data
@When("user clicks on {string} button")
public void userClicksOnButton(String buttonName) {
    // buttonName is "Edit", "Save", "Cancel" etc — a UI control
    // Pass directly to page object (which builds By locator from it)
    By buttonLocator = By.xpath("//button[text()='" + buttonName + "']");
    homePage().click(buttonLocator, buttonName, 30);
}

// Step for TEST DATA — parameter is a key that maps to testdata.json
@When("user logs in with username {string} and password {string}")
public void userLogsIn(String username, String password) {
    // These are test data keys — fetch actual values from JSON
    username = ScenarioContext.getTestData().get(username);
    password = ScenarioContext.getTestData().get(password);
    signInPage().loginGo(username, password);
}
```

**Rules:**
- **UI controls** (button, tab, page, mode, link, dropdown, section, panel, menu, item):
  - Do NOT call `ScenarioContext.getTestData().get()` 
  - Build `By` locator dynamically using the parameter value
  - Use page object methods: `homePage().click(locator, name, timeout)`
- **Test data** (usernames, passwords, companies, expected text, URLs):
  - Always reassign: `param = ScenarioContext.getTestData().get(param)`
  - The JSON key = exact value inside `""` in feature
- Page objects extend `DriverActions` which provides: `click()`, `enterText()`, `waitForElementToBeVisible()`, `findElementGetText()`, `verifyResult()`, etc.

---

### STEP 3 — Page Object (follows existing pattern)

```java
public class HomePage extends DriverActions {
    WebDriver driver;
    ExtentTest logger;
    ITestContext context;

    public HomePage(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver, logger);
        this.driver = driver;
        this.logger = logger;
        this.context = context;
    }

    // Static locators for known elements
    By byEditButton = By.xpath("//button[text()='Edit']");
    By bySaveButton = By.xpath("//button[text()='Save']");
    
    // Dynamic locator method for generic buttons
    public void clickButton(String buttonName) {
        By locator = By.xpath("//button[text()='" + buttonName + "']");
        click(locator, buttonName, 30);
    }

    // Action methods
    public void navigateToTab(String tabName) {
        By byTabLocator = By.xpath("//section[text()='" + tabName + "']");
        click(byTabLocator, tabName, 50);
    }
}
```

---

### STEP 4 — testdata.json

```json
{
  "QTM-XXXX": {
    "TC_ID": "QTM-XXXX",
    "Description": "Your scenario description",
    "App": "Web",
    "WebApp": "GoUI",
    "mtuGo_Username": "bvt_test_preprod_user@byom.de",
    "mtuGo_Password": "Asdfghjkl@12345"
  }
}
```

**Rules:**
- `"App": "Web"` → browser is launched
- `"WebApp": "GoUI"` → navigates to GoUI URL
- JSON keys are ONLY for test data (usernames, passwords, expected text)
- Do NOT add entries for UI control names (button names, tab names, modes)
- No trailing comma after the last entry

---

## ⚡ Quick Reference: UI Control vs Test Data

| Feature Step                              | Type       | In Step Def                                    |
|-------------------------------------------|------------|------------------------------------------------|
| `user clicks on "Edit" button`            | UI Control | Pass "Edit" to `homePage().clickButton("Edit")` |
| `verify user should be in "Home page" in "Edit mode"` | UI Control | Use directly for assertions/locators |
| `user logs in with username "mtuGo_Username"` | Test Data  | `ScenarioContext.getTestData().get("mtuGo_Username")` |
| `the company chip should display "demo1"` | Test Data  | `ScenarioContext.getTestData().get("demo1")` |

**Heuristic:** If the step text contains keywords like `button`, `tab`, `page`, `mode`, `link`, `section`, `panel`, `menu` near the `{string}`, it's a UI control. Otherwise it's test data.

---

## 🚫 Common Mistakes to Avoid

| ❌ Wrong                                      | ✅ Correct                                         |
|----------------------------------------------|----------------------------------------------------|
| `ScenarioContext.getTestData().get("Edit")`  | Pass "Edit" directly to page object method         |
| Hardcoded locator for every button value     | Dynamic locator: `By.xpath("//button[text()='" + name + "']")` |
| Creating test data entries for "Save", "Cancel" | Only create test data for actual data values    |
| Not using page object pattern                | Always use page objects extending DriverActions    |
| Duplicate methods for same Cucumber pattern  | One method per unique `{string}` pattern           |

---

## 🔢 Scenario Outline `<placeholder>` Parameters — Special Case

When a feature step uses **Scenario Outline** with angle-bracket placeholders instead of quoted strings, Cucumber substitutes the real value from the `Examples` table into the step text **before** it reaches the step definition. This means the parameter received by the method **already IS the real data** — do **NOT** look it up again via `ScenarioContext.getTestData()`.

### STEP 1 — Feature File (Scenario Outline)

```gherkin
Scenario Outline: Fill shipping information
  When user selects <Title>
  And user enters <First Name>
  And user enters <Last Name>
  And user enters <House Number>

  Examples:
    | Title | First Name | Last Name | House Number |
    | Mr    | John       | Doe       | 221B         |
```

### STEP 2 — Generated Pattern & Step Definition

The Cucumber pattern is generated with `<placeholder>` replaced by a capture group `(.+)` (NOT `{string}`):

```java
// Convert angle-bracket Scenario Outline placeholders to a regex capture group
String cucumberPattern = stepText
        .replaceAll("\"[^\"]*\"", "{string}")
        .replaceAll("<[^>]+>", "(.+)");
```

The generated step method must **use the parameter as-is** — no `ScenarioContext.getTestData()` lookup:

```java
@When("user enters (.+)")
public void userEntersValue(String value) {
    // Value comes directly from the Scenario Outline Examples table - use as-is, no lookup needed
    if (value.startsWith("\"") && value.endsWith("\"")) {
        value = value.substring(1, value.length() - 1);
    }

    enterStepCounter++;
    log.info("user enters (step " + enterStepCounter + "): " + value);

    switch (enterStepCounter) {
        case 1: // First Name
            homePage().enterText(byFirstNameInput, value, 30, "First Name Input");
            break;
        case 2: // Last Name
            homePage().enterText(byLastNameInput, value, 30, "Last Name Input");
            break;
        // ... one case per sequential outline field ...
    }
}

@When("user selects (.+)")
public void userSelectsValue(String Title) {
    // Value comes directly from the Scenario Outline Examples table - use as-is, no lookup needed
    if (Title.startsWith("\"") && Title.endsWith("\"")) {
        Title = Title.substring(1, Title.length() - 1);
    }
    log.info("user selects: " + Title);
    selectCustomDropdownOption(byTitleDropDownButton, Title);
}
```

**Rules:**
- `<placeholder>` params → generate a `(.+)` capture group, never `{string}`.
- Because Cucumber already resolves `<placeholder>` to the real Examples value before invoking the method, **never** add:
  ```java
  if (ScenarioContext.getTestData() != null && ScenarioContext.getTestData().containsKey(value)) {
      value = ScenarioContext.getTestData().get(value);
  }
  ```
  This block is dead code for outline params — the auto-derived param name never matches a real `testdata.json`/testdata-map key, so `containsKey` is always `false`. It only adds confusion.
- When multiple steps share the same pattern (e.g. several `user enters (.+)` calls in sequence for First Name, Last Name, House Number, etc.), use an **instance counter field** (`enterStepCounter`, `selectStepCounter`) incremented on every call, and route via `switch` to the correct locator/action — since the step text itself can't distinguish which field is being filled.
- Reset/scope counters per scenario if steps run across multiple scenarios in the same class instance (Cucumber creates a new step-def instance per scenario by default, so this is usually safe).

### Quick Reference: `{string}` vs `<placeholder>` (.+) 

| Feature Step                          | Param Source        | Cucumber Pattern | Value Handling                          |
|----------------------------------------|----------------------|------------------|------------------------------------------|
| `user clicks on "Edit" button`        | Literal quoted string | `{string}`       | UI control → pass directly to locator    |
| `user logs in with username "mtuGo_Username"` | Literal quoted string | `{string}`       | Test data key → `getTestData().get(...)` |
| `user enters <First Name>`            | Scenario Outline Examples | `(.+)`      | Real value already substituted → use as-is, NO lookup |
| `user selects <Title>`                | Scenario Outline Examples | `(.+)`      | Real value already substituted → use as-is, NO lookup |

---

## ⭐ PREFERRED PATTERN — Field-Identified Scenario Outline Steps

The counter-based approach above (`enterStepCounter`, `selectStepCounter`) has a fragility problem: if the Scenario Outline step *order* in the feature file ever changes, or a step is added/removed, the counter routes to the WRONG field silently (no compile error, just wrong data entered). The counter has no idea *which* field it's actually filling — it only knows *how many times* the pattern has fired so far.

**The fix:** put a **quoted literal field-name identifier** in the step text *alongside* the `<placeholder>` value. Cucumber resolves the quoted literal as a normal `{string}` and the `<placeholder>` as `(.+)` — giving the step method BOTH the field name AND the value in one call, so it can `switch` on the field name directly instead of guessing from call order.

### STEP 1 — Feature File (field name + Outline value combined)

```gherkin
Scenario Outline: Fill shipping information
  When user enters text in "First Name" as <First Name>
  When user enters text in "Last Name" as <Last Name>
  When user enters text in "House Number" as <House Number>
  When user selects dropdown "Title" as <Title>
  When user selects dropdown "Select if commercial lift is available" as <Select if commercial lift is available>

  Examples:
    | First Name | Last Name | House Number | Title | Select if commercial lift is available |
    | John       | Doe       | 221B         | Mr    | Yes                                     |
```

Note the shape: `... "LiteralFieldName" as <ExamplesColumnValue>` — the quoted part is a stable, human-readable field identifier; the `<...>` part is the Scenario Outline value substituted by Cucumber.

### STEP 2 — Generated Pattern & Step Definition

The generator (or manual authoring) should emit a **regex annotation** combining a `{string}`-style capture for the quoted field name with a `(.+)` capture for the placeholder value:

```java
@When("^user enters text in \"([^\"]*)\" as (.+)$")
public void userEntersValue(String fieldName, String value) {
    // 'value' comes directly from the Examples table - use as-is, no lookup needed
    if (value.startsWith("\"") && value.endsWith("\"")) {
        value = value.substring(1, value.length() - 1);
    }

    switch (fieldName) {
        case "First Name":
            homePage().waitForElementToBeVisible(byFirstNameInput, 30, "First Name Input");
            homePage().enterText(byFirstNameInput, value, 30, "First Name Input");
            break;
        case "Last Name":
            homePage().enterText(byLastNameInput, value, 30, "Last Name Input");
            break;
        case "House Number":
            homePage().enterText(byHouseNumberInput, value, 30, "House Number Input");
            break;
        // ... one case per named field — order-independent, no counters ...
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
        case "Select if commercial lift is available":
            selectCustomDropdownOption(byCommercialLiftDropDownButton, value);
            break;
        case "Please select your state or region":
            selectCustomDropdownOption(byRegionDropDownButton, value);
            break;
        default:
            log.warn("Extra unexpected select field: " + dropdown);
            break;
    }
}
```

**Rules for this pattern:**
- **Prefer field-identified steps over bare counters** whenever a Scenario Outline step repeats the same verb (`enters`, `selects`, etc.) for multiple different fields. The quoted field name makes the step **self-describing** and **order-independent** — reordering, inserting, or removing Examples columns/steps no longer breaks routing.
- Annotation MUST be a **regex-style Cucumber expression** (`^...$` with capture groups), not the simplified `{string}` DSL, because it mixes a literal quoted segment with an outline `(.+)` segment in the same step: `@When("^user enters text in \"([^\"]*)\" as (.+)$")`.
- `switch (fieldName)` (or `dropdown`) routes to the correct locator/action — **no instance counter fields needed** (`enterStepCounter`/`selectStepCounter` can be removed once all steps are migrated to this pattern).
- Still include a **generic `default` fallback** that builds a locator dynamically from the field name string (e.g. `contains(@placeholder, fieldName)` / `contains(@name, fieldName)`), so a new/unmapped Examples column doesn't hard-fail — it attempts a best-effort dynamic locator first.
- The `value` parameter follows the same "no `ScenarioContext.getTestData()` lookup" rule as plain `<placeholder>` steps — it's already resolved by Cucumber from the Examples table.
- The `fieldName`/`dropdown` parameter is a **UI/field identifier** (like a UI control), so it is also NOT looked up via `ScenarioContext.getTestData()` — it's used directly to select the `switch` case and/or build a fallback locator.

### When to use which pattern

| Situation                                                                 | Use                                      |
|----------------------------------------------------------------------------|-------------------------------------------|
| Multiple different Scenario Outline steps reusing the same verb (`enters`, `selects`) for different named fields | ⭐ **Field-identified pattern** (`"FieldName" as <Value>`) — preferred |
| A single step appears exactly once per scenario for one specific field   | Plain `<placeholder>` → `(.+)`, no counter/switch needed |
| Legacy code still using position counters                                | Migrate to field-identified pattern when touched; don't introduce new counters |


