# TestElevate Studio

TestElevate Studio is a local web UI for browsing the project's Selenium and Playwright manual test suites and generating automation artifacts through the existing Java workflows.

The UI displays workbook cases, descriptions, total counts, and expandable steps. Playwright is selected and loaded by default. Choose either suite to load all of its cases; no individual case selection is required. The matching Run button becomes available after the workbook loads.

Clicking **Run Selenium** or **Run Playwright** invokes the corresponding Java artifact-generation workflow from the project root. It does **not** execute Selenium or Playwright browser tests. The Automation Scripts panel displays the generation status and reported artifact paths; Maven/Java errors are surfaced when generation fails.

## Implementation and validation status

**Implemented**

- Loads `TestCasesSelenium/TestCases.xlsx` or `TestCasesPlaywright/TestCases.xlsx` according to the selected suite.
- Runs the full selected workbook through its existing orchestrator, without selected-ID filtering.
- Reports generated paths and status, or the Maven/Java failure details.

**Validated**

- The UI server launched from `testelevate-studio` at `http://localhost:3000`.
- Both workbook-list API routes returned all eight cases in the current workbooks.
- One Selenium generation request reached Maven and reported its dependency-resolution failure (HTTP 401; see Troubleshooting).
- The latest default-suite and spinner UI changes have only received static checks; browser interaction testing remains pending.

**Pending end-to-end validation**

- Successful artifact generation and output review for both orchestrators. Selenium generation is blocked by the Artifactory HTTP 401; Playwright generation was not retried. Browser verification of the latest UI changes is also pending.

## Project paths

Run commands from the project root unless the command says otherwise.

| Purpose | Path |
|---|---|
| TestElevate Studio UI and server | `testelevate-studio/` |
| Selenium workbook | `src/main/resources/TestCasesSelenium/TestCases.xlsx` |
| Playwright workbook | `src/main/resources/TestCasesPlaywright/TestCases.xlsx` |
| Selenium generated feature | `src/test/resources/features/web/<Imported_Excel_FileName>.feature` |
| Selenium generated step definitions | `src/test/java/stepdefinitions/GeneratedSteps.java` |
| Selenium generated test data | `src/main/resources/TestDataSelenium/TestEnvironment/testdata.json` |
| Playwright generated Page Object | `<Playwright_Output_Dir>/pages/<Imported_Excel_FileName>Page.ts` |
| Playwright generated spec | `<Playwright_Output_Dir>/tests/<Imported_Excel_FileName>.spec.ts` |
| Playwright generation metadata | `<Playwright_Output_Dir>/generation-metadata.json` |
| Playwright QA test data | `src/main/resources/TestDataPlaywright/TestEnvironment/testdata.json` |
| Playwright PreProd test data | `src/main/resources/TestDataPlaywright/PreProdEnvironment/testdata.json` |

The Playwright workflow defaults `Playwright_Output_Dir` to `src/test/playwright`, `Imported_Excel_FileName` to `BoschOnlineShop`, and `Environment` to `QA`. The Selenium feature name uses `Imported_Excel_FileName`.

## Existing Java workflows

The backend runs Maven from the project root using `compile` and `exec:java` with tests skipped. Each orchestrator reads its workbook directly:

- **Selenium:** `com.bosch.automation.utilities.PullTestCasesBDDSeleniumWorkflowOrchestrator` imports the Selenium feature, generates step definitions, and generates Selenium test data.
- **Playwright:** `com.bosch.automation.utilities.PullTestCasesEnglishPlaywrightWorkflowOrchestrator` generates Playwright test data, a Page Object, a spec, and generation metadata.

The Playwright workflow creates locator metadata for later resolution; generation does not resolve locators or run the generated spec.

## Workbook formats

The UI and Java workflows use the existing workbook files; do not rename or modify them for the demo.

**Selenium:** The first worksheet contains Gherkin text in column A, including `Feature`, `Background`, tagged `Scenario` / `Scenario Outline` entries, and steps. The UI uses `@Test-<ID>` tags as case IDs.

**Playwright:** The first worksheet uses these exact columns:

| Column | Purpose |
|---|---|
| `TestCaseID` | Case ID on the first step row |
| `Description` | Case description |
| `Actual` | Step action |
| `Expected` | Expected result |
| `data` | Test data |

Continuation step rows may leave the ID and description blank.

## Setup and launch

**Prerequisites:** Node.js (LTS), a JDK, and Maven on `PATH`. Maven dependency resolution also requires valid Bosch Artifactory authentication through the organization's approved process.

Install the Demo UI's declared Node dependencies once:

```powershell
cd <project root>\testelevate-studio
npm.cmd install
```

Start the server from the UI folder:

```powershell
cd <project root>\testelevate-studio
node server.js
```

Open **http://localhost:3000**. Keep the terminal open while using the UI; press **Ctrl+C** in that terminal to stop the server. Do not open `public/index.html` directly, because the UI needs the server APIs.

## Troubleshooting

| Problem | Suggested action |
|---|---|
| `Cannot find module 'express'` or `'xlsx'` | Run `npm.cmd install` from `<project root>\testelevate-studio`. |
| `EADDRINUSE :3000` | Another server already owns the port. Stop the old server from its terminal with **Ctrl+C**, then start `node server.js` from the renamed `testelevate-studio` folder. An old server instance may continue serving an earlier UI until it is stopped. |
| The page or workbook list appears stale | Stop the old server instance, confirm the terminal is in `<project root>\testelevate-studio`, and restart it. |
| `Failed to fetch` | Start `node server.js` and open `http://localhost:3000`; do not open the HTML file directly. |
| Workbook not found or cases do not load | Confirm the selected suite's workbook exists at the exact path in the table above. Playwright also requires the listed column names. |
| `mvn` is not recognized | Install/configure the project's existing JDK and Maven prerequisites, then reopen the terminal so `PATH` is refreshed. |
| Maven reports HTTP 401 from Bosch Artifactory | Dependency access is unauthorized or expired. Refresh authentication using the approved organizational process. Do not bypass authentication, change global Maven settings, or repeatedly retry dependency downloads. |
| Generation fails | Read the status and Maven/Java output shown in the Automation Scripts panel. A failed workflow is not reported as a successful generation. |

## Running generated tests

TestElevate Studio only generates artifacts. After successful generation and any required locator resolution, run tests separately using the project's existing test commands. For Playwright, the existing example is:

```powershell
npx.cmd playwright test src/test/playwright/tests/<generated-spec>.spec.ts --project=chromium --headed
```

The Demo UI does not install browsers or execute this command.

