# Playwright Self-Healing

TypeScript port of the Selenium self-healing stack
(`com.bosch.automation.selfhealing.*`). Same configuration keys, same log
files, same review dashboard - nothing new was added on the reporting side.

## Flow

```
Page object (SelectorSpec)
        |
DriverActions.<action>()
        |
  persisted override  ---------------------------> act
        |                                            |
        |                                       (failure)
        |                                            |
        |                             page-mismatch guard (PageContext)
        |                                            |
        |                               1. static heal  (DOM digest)
        |                               2. MCP heal     (last resort)
        |                                            |
        +------------------ retry -> persist + auto-fix + log
```

| Stage | Implementation |
| --- | --- |
| Locator descriptor | `framework/selfhealing/SelectorSpec.ts` |
| Static repair | `framework/selfhealing/SelfHealingLocator.ts` (uses `tools/dom-digest.js` + the scoring from `tools/resolve-locators.js`) |
| MCP repair | `framework/selfhealing/McpRepairAgent.ts` |
| Persistence | `framework/selfhealing/LocatorRepository.ts` |
| Source rewrite | `framework/selfhealing/PageObjectAutoFixer.ts` |
| Logging | `framework/selfhealing/HealingLogger.ts` |
| Page-mismatch baseline | `framework/PageContext.ts` |

## Why SelectorSpec instead of Locator

`locator.toString()` only yields Playwright's internal form
(`internal:role=button[name="Accept all"i]`), which cannot be written back
into a page object or used as a stable override key. A `SelectorSpec`
carries both the selector and its identity (page object, field, element
name), and can re-emit itself as:

* a live `Locator`                        - `toLocator(page)`
* raw Playwright source (logs/reports)    - `toSourceExpression()`
* its own builder source (auto-fix)       - `toSpecExpression()`

Hand-written/dynamic `Locator`s are still accepted by `DriverActions`;
they are logged but never healed.

## Configuration (src/main/resources/test.properties)

| Key | Effect |
| --- | --- |
| `Enable_Self_Healing` | Master switch for the healing chain |
| `Enable_MCP_Repair` | Enables the MCP last-resort stage and the shared server |
| `MCP_Server_Url` | Port/URL of the shared MCP server (`global-setup.ts`) |
| `MCP_Headless` | Headless MCP browser |
| `Self_Healing_Auto_Correct` | `auto` = write overrides, `approval` = suggestions, `off` = nothing |
| `Auto_Fix_Locator` | Rewrites the `.ts` page object with `// HEALED-OLD:` markers |
| `Failure_Analysis_Browsers` | First entry becomes the `browser` field in the healing log |

Every key can be overridden by an environment variable of the same name.

## MCP server lifecycle

`global-setup.ts` starts ONE MCP server (args taken from `mcp.json`, plus
`--port`) and publishes `MCP_SERVER_URL`; all workers share it.
`global-teardown.ts` stops it. If it fails to start, healing silently
falls back to the static strategy.

## Failure analysis - unchanged, Java owned

Heals are appended to the existing files, one JSON object per line, with
exactly the fields `FailureAnalyzer`/`HealingLogEntry` expect:

* `Reports/healing-log.json` - successful heals (`LOCATOR_NOT_FOUND`)
* `Reports/healing-failed-log.json` - `NO_FALLBACK_FOUND` / `PAGE_MISMATCH`
* `Reports/current-run-id.txt` - run marker stamped by `global-setup.ts`

After a Playwright run, build the dashboard from the Playwright JSON report
(`Reports/playwright-results.json`) - same categorisation as Selenium
(HEALED_TRANSIENT, PAGE_MISMATCH, HEALING_FAILED, UNHANDLED_FAILURE):

```powershell
npm run test:bosch
.\run-failure-analysis-playwright.bat   # or: npm run heal:analyze
```

(`mvn exec:java@failure-analysis-playwright` runs `FailureAnalysisRunner --source=playwright`;
`set PW_REPORT=...` overrides the report path.)

### Approve in the review dashboard (Playwright fixes)

Fixes whose locators are Playwright expressions (`page.getBy...`) are tagged
`framework: playwright` in `Reports/pending-locator-fixes.json`. **Approve** never
writes a Selenium `By`/XPath for them; `PlaywrightFixApplier` instead:

1. finds the `this.<field> = SelectorSpec...;` in `src/test/playwright/pages/*.ts`
   whose selector equals the failed locator,
2. rewrites it in `SelectorSpec` builder form, keeping `.as(P, field, name, ...)`:
   ```ts
   // HEALED-OLD: this.acceptAllButton = SelectorSpec.role('button', 'Accept all').as(P, 'acceptAllButton', 'Accept all');
   // HEALED: applied via review dashboard on ...
   this.acceptAllButton = SelectorSpec.testId('uc-accept-all-button').as(P, 'acceptAllButton', 'Accept all');
   ```
3. writes an `approved` entry to `src/test/playwright/locators/locator-overrides.json`
   (Playwright only - the Selenium `src/main/resources/locators/locator-overrides.json`
   is never touched). Approved entries apply even when `Self_Healing_Auto_Correct=off`,
4. validates with a lightweight re-parse; on failure both writes are rolled back
   and the fix becomes `REVERT_NEEDED`.

Playwright approval-mode suggestions live in `Reports/playwright-healing-suggestions.json`
(separate from Selenium's `Reports/healing-suggestions.json`).

## Useful scripts

```powershell
npm run test:bosch        # run with healing enabled
npm run test:nohealing    # run with healing + MCP disabled
npm run heal:accept       # approval mode: playwright suggestions -> locator-overrides.json
npm run heal:analyze      # Playwright review dashboard (run-failure-analysis-playwright.bat)
```

## Concurrency

Page-object rewrites are serialised through `Reports/.autofix.lock`
(atomic `wx` create, 30s stale-lock recovery), so raising `workers` above
1 in `playwright.config.ts` requires no further change.


