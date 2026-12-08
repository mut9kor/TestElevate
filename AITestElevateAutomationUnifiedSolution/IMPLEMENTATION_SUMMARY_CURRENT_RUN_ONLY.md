# Implementation Summary: Show Only Current Run's Auto-Correct Candidates

## Problem Statement
The self-healing failure analysis review dashboard was showing accumulated candidates from all previous test runs in `pending-locator-fixes.json`, making it difficult to identify which failures belong to the current test execution.

## Root Cause
1. **Missing `runId` tracking**: No unique identifier per test suite execution to distinguish entries from different runs
2. **Missing ScenarioContext methods**: `getRunId()`, `getCurrentScenarioName()`, `getCurrentFeatureName()`, `getLastScreenshotPath()` were called but not implemented
3. **`filterToLatestRun()` not working**: All healing log entries had empty `runId=""`, causing the filter to return everything unfiltered
4. **Accumulating pending fixes**: `FailureAnalyzer.analyze()` loaded old `pending-locator-fixes.json` and merged new candidates, showing historical data

## Solution Implemented

### 1. Added runId Tracking to ScenarioContext.java
**File**: `src/main/java/com/bosch/automation/testbase/ScenarioContext.java`

**Changes**:
- Added `ThreadLocal<String> runId` field
- Added `ThreadLocal<String> currentScenarioName` field
- Added `ThreadLocal<String> currentFeatureName` field
- Added `ThreadLocal<String> lastScreenshotPath` field
- Added getter/setter static methods for all new fields
- Updated `cleanup()` to remove all new ThreadLocals

**Purpose**: Store per-execution context that propagates through all healing events

---

### 2. Initialize runId at Suite Start in XrayResultReporter.java
**File**: `src/test/java/runners/XrayResultReporter.java`

**Changes**:
- Added `import java.util.UUID`
- In `onStart(ISuite suite)`: Generate `UUID.randomUUID().toString()` and call `ScenarioContext.setRunId(uuid)`
- Log the runId for debugging

**Purpose**: Each test suite execution gets a unique identifier that's stamped on every healing log entry

---

### 3. Set Scenario/Feature Context in Hooks.java
**File**: `src/test/java/stepdefinitions/Hooks.java`

**Changes**:
- In `@Before setUp()`: Call `ScenarioContext.setCurrentScenarioName(scenario.getName())`
- In `@Before setUp()`: Call `ScenarioContext.setCurrentFeatureName(extractFeatureName(scenario))`
- Added `extractFeatureName(Scenario scenario)` helper method to parse feature name from URI
- In `captureAndAttachScreenshot()`: Call `ScenarioContext.setLastScreenshotPath()` after saving screenshot

**Purpose**: Populate context fields so healing logs have full correlation data (runId + browser + scenario + feature + screenshot)

---

### 4. Generate Fresh Candidates Per Run in FailureAnalyzer.java
**File**: `src/main/java/com/bosch/automation/selfhealing/analysis/FailureAnalyzer.java`

**Changes**:
- Changed line 93 from `result.pendingFixes = PendingFixStore.load()` to `result.pendingFixes = new LinkedHashMap<>()`
- At end of `analyze()`: Load existing `pending-locator-fixes.json` (audit trail), merge current run's candidates into it, save back
- Merging logic: If candidate already exists in audit trail, bump occurrences, update lastSeen, **reset status to PENDING** (needs fresh review)

**Purpose**: 
- Review dashboard displays ONLY current run's candidates (from filtered healing logs)
- `pending-locator-fixes.json` serves as historical audit trail
- Statuses reset to PENDING if a locator breaks again (needs re-approval)

---

### 5. Update ReviewHttpServer to Maintain Audit Trail
**File**: `src/main/java/com/bosch/automation/selfhealing/analysis/ReviewHttpServer.java`

**Changes**:
- In `handleApprove()`: Load `pending-locator-fixes.json`, update fix status, save back (instead of saving in-memory map)
- In `handleReject()`: Load `pending-locator-fixes.json`, update fix status, save back

**Purpose**: Approval/rejection actions persist to the audit trail so historical tracking works across runs

---

### 6. Fix HealingLogger to Use Correct Method Signature
**File**: `src/main/java/com/bosch/automation/selfhealing/logger/HealingLogger.java`

**Changes**:
- Added `import com.bosch.automation.testbase.ScenarioContext`
- In `logHealing()`: Changed timestamp to `java.time.Instant.now().toString()` (ISO-8601 format)
- In `logHealing()`: Call `appendToJsonLog(HEALING_LOG_FILE, timestamp, ..., "LOCATOR_NOT_FOUND")` with 7 parameters
- Removed old incomplete `appendToJsonLog()` method that was commented out
- Kept the correct `appendToJsonLog()` that writes runId, browser, scenario, feature, screenshot fields

**Purpose**: Healing logs now have full context (runId + correlation data) so `filterToLatestRun()` can scope by runId

---

## How It Works Now

### Test Execution Flow
1. **Suite Start** (`XrayResultReporter.onStart()`):
   - Generate unique `runId` (UUID)
   - Set in `ScenarioContext.setRunId(uuid)`
   - Log: `"Suite started — runId: <uuid>"`

2. **Scenario Setup** (`Hooks.@Before`):
   - Set scenario name, feature name in ScenarioContext
   - These propagate to healing logs

3. **Self-Healing Event** (during test):
   - `HealingLogger.logHealing()` appends to `Reports/healing-log.json`
   - Entry includes: `runId`, `browser`, `scenario`, `feature`, `timestamp`, `element`, `failed`, `healed`, `page`, `healingReason`, `screenshot`

4. **Failure Analysis** (`FailureAnalysisRunner.run()` - manual or auto after suite):
   - `FailureAnalyzer.analyze()`:
     - Loads `healing-log.json` and `healing-failed-log.json`
     - **Filters to latest run** using `filterToLatestRun()` (finds entries matching latest runId)
     - Builds fresh `pendingFixes` map ONLY from filtered entries
     - Merges into audit trail (`pending-locator-fixes.json`) with status reset to PENDING
   - `ReviewReportGenerator.generate()`:
     - Renders HTML dashboard showing ONLY current run's candidates (from `result.pendingFixes`)
   - `ReviewHttpServer.start()`:
     - Serves Approve/Reject buttons
     - Approval/rejection updates audit trail

### Key Design Points
- **`healing-log.json`**: Append-only with runId — grows over time, filtered by runId for analysis
- **`pending-locator-fixes.json`**: Historical audit trail — never cleared, shows all approval/rejection history
- **Review Dashboard**: Current run only — clean slate each execution showing fresh failures
- **Status Inheritance**: If a previously APPROVED locator appears again, it resets to PENDING (needs re-approval since it still breaks)

## Testing the Changes

### 1. Verify runId is Set
Run a test suite and check the log output:
```
[INFO] [Xray] Suite started — runId: <some-uuid>
```

### 2. Check Healing Log Entries
After a test run with self-healing events, inspect `Reports/healing-log.json`:
```json
{"runId":"<uuid>","browser":"chrome","scenario":"Test Scenario","feature":"FeatureName","timestamp":"2026-08-12T...","element":"Button","failed":"By.xpath: ...","healed":"By.id: ...","page":"https://...","healingReason":"LOCATOR_NOT_FOUND","screenshot":"Reports/...png"}
```

Verify:
- `runId` is NOT empty
- `scenario`, `feature`, `browser` are populated
- `timestamp` is ISO-8601 format

### 3. Run Failure Analysis
```bash
run-failure-analysis.bat
```

### 4. Check Review Dashboard
- Open `Reports/healing-review-<timestamp>.html`
- **Expected**: Only candidates from the LATEST test run appear in "Auto-Fix Candidates" section
- **Verify**: Run tests twice — dashboard should show only 2nd run's failures

### 5. Check Audit Trail
- Inspect `Reports/pending-locator-fixes.json`
- **Expected**: Contains historical data (all runs)
- Approve a fix via dashboard, re-run tests (same failure) — status should reset to PENDING

## Before vs After

### Before
- ❌ `runId` always empty → filter never worked
- ❌ Dashboard showed ALL historical candidates
- ❌ Occurrences kept accumulating forever
- ❌ Couldn't tell which failures were from current run

### After
- ✅ Each run has unique `runId`
- ✅ `filterToLatestRun()` scopes healing logs correctly
- ✅ Dashboard shows ONLY current run's candidates
- ✅ `pending-locator-fixes.json` tracks historical audit trail
- ✅ Statuses reset to PENDING if issue reappears

## Troubleshooting

### Issue: runId is still empty
**Check**: `XrayResultReporter.onStart()` is being called
- Add debug log: `System.out.println("RunId set: " + ScenarioContext.getRunId());` in Hooks.@Before

### Issue: Dashboard still shows old candidates
**Check**: 
1. `FailureAnalyzer.analyze()` line 93 is `new LinkedHashMap<>()` not `PendingFixStore.load()`
2. Recompile: `mvn clean compile`
3. Clear old report files: Delete `Reports/healing-review-*.html`

### Issue: Healing log entries missing scenario/feature
**Check**: `Hooks.@Before` calls `setCurrentScenarioName()` and `setCurrentFeatureName()`

## Files Modified
1. `src/main/java/com/bosch/automation/testbase/ScenarioContext.java`
2. `src/test/java/runners/XrayResultReporter.java`
3. `src/test/java/stepdefinitions/Hooks.java`
4. `src/main/java/com/bosch/automation/selfhealing/analysis/FailureAnalyzer.java`
5. `src/main/java/com/bosch/automation/selfhealing/analysis/ReviewHttpServer.java`
6. `src/main/java/com/bosch/automation/selfhealing/logger/HealingLogger.java`

## Backward Compatibility
- **Legacy healing logs** (without runId): `filterToLatestRun()` falls back to timestamp-window matching (lines 189-201 in FailureAnalyzer.java)
- **Existing `pending-locator-fixes.json`**: Preserved — new candidates merge into existing audit trail

## Future Enhancements (Optional)
1. **Archive old healing logs**: Periodic cleanup to `Reports/archive/healing-log-<date>.json` for entries older than 30 days
2. **Audit trail report**: Separate dashboard view showing "All fixes I've approved/rejected historically"
3. **Per-browser runId**: Currently suite-level (one runId for all browsers) — could make it browser-specific if needed

