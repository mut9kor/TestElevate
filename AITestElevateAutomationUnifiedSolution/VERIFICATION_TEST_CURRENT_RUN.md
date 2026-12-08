# Quick Verification Test for Current Run Only Feature

## Step-by-Step Verification

### 1. Clear Old Data (Optional - for clean test)
```bash
# Optional: Clear old healing logs to start fresh
del Reports\healing-log.json
del Reports\healing-failed-log.json
del Reports\pending-locator-fixes.json
del Reports\healing-review-*.html
```

### 2. Run Your Test Suite
```bash
mvn test -DsuiteXmlFile=BDDWebSuite.xml
```

**Watch for** in console output:
```
[INFO] [Xray] Suite started — runId: xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx
```

### 3. Check Healing Log Has RunId
Open `Reports/healing-log.json` and verify entries look like:
```json
{
  "runId": "some-uuid-here-not-empty",
  "browser": "chrome",
  "scenario": "Your Scenario Name",
  "feature": "YourFeatureName",
  "timestamp": "2026-08-12T02:00:00.123456Z",
  "element": "Some Button",
  "failed": "By.xpath: ...",
  "healed": "By.id: ...",
  "page": "https://...",
  "healingReason": "LOCATOR_NOT_FOUND",
  "screenshot": ""
}
```

**❌ BAD** (old behavior):
```json
{
  "runId": "",  // <-- EMPTY STRING = PROBLEM
  ...
}
```

**✅ GOOD** (new behavior):
```json
{
  "runId": "a1b2c3d4-...",  // <-- HAS UUID = WORKING
  ...
}
```

### 4. Run Failure Analysis
```bash
run-failure-analysis.bat
```

This should:
- Generate `Reports/healing-review-<timestamp>.html`
- Open it automatically in your browser
- Start review server on http://localhost:9099

### 5. Verify Dashboard Shows Current Run ONLY
Open the review report:
- **Check**: "Auto-Fix Candidates" section
- **Expected**: Should show ONLY candidates from the most recent test run
- Count the entries and note them down

### 6. Run Tests Again (2nd Run)
```bash
mvn test -DsuiteXmlFile=BDDWebSuite.xml
```

Note: This will generate a NEW runId

### 7. Run Failure Analysis Again
```bash
run-failure-analysis.bat
```

### 8. Compare Dashboards
Open the NEW `healing-review-<timestamp>.html`:
- **Expected**: Shows ONLY 2nd run's candidates
- **NOT expected**: Should NOT show accumulated count from run 1 + run 2

**How to verify this is working**:
1. If 1st run had 3 candidates, dashboard shows 3
2. If 2nd run had 2 candidates (maybe different failures), dashboard shows 2
3. If 2nd run had the SAME 3 candidates, dashboard shows 3 (status reset to PENDING)

**Old behavior (bug)**:
- 1st run: 3 candidates
- 2nd run: Would show 3 + any new ones, with occurrence count = 2

**New behavior (fixed)**:
- 1st run: 3 candidates shown
- 2nd run: ONLY 2nd run's candidates shown (fresh list each time)

### 9. Check Audit Trail Still Accumulates
Open `Reports/pending-locator-fixes.json`:
- **Expected**: Contains entries from BOTH runs
- **Check**: `occurrences` field should increment
- **Check**: `status` should be "PENDING" even if previously APPROVED

Example:
```json
[
  {
    "id": "abc123",
    "element": "Button",
    "occurrences": 2,  // <-- Incremented across runs
    "firstSeen": "2026-08-12T01:00:00Z",
    "lastSeen": "2026-08-12T02:00:00Z",  // <-- Updated
    "status": "PENDING",  // <-- Reset if appeared again
    ...
  }
]
```

## Success Criteria

✅ **PASS**: 
- Each test run generates a unique runId (visible in logs)
- Healing log entries have non-empty runId
- Review dashboard shows ONLY current run's candidates
- Audit trail (`pending-locator-fixes.json`) accumulates history

❌ **FAIL**:
- runId is empty string in healing logs
- Dashboard shows accumulated candidates from multiple runs
- Occurrences keep growing but dashboard doesn't filter

## Quick Debugging

### If runId is empty:
1. Check `XrayResultReporter.onStart()` is executed:
   ```java
   // Add debug log
   System.out.println("DEBUG: RunId set in XrayResultReporter: " + runId);
   ```

2. Check it's being retrieved in HealingLogger:
   ```java
   // In HealingLogger.appendToJsonLog(), add:
   System.out.println("DEBUG: RunId retrieved: " + ScenarioContext.getRunId());
   ```

### If dashboard still shows old candidates:
1. Verify `FailureAnalyzer.java` line 93 is:
   ```java
   result.pendingFixes = new LinkedHashMap<>();  // NOT PendingFixStore.load()
   ```

2. Recompile:
   ```bash
   mvn clean compile -DskipTests
   ```

3. Clear old review HTML files and try again

## Expected Console Output

When running tests, you should see:
```
[INFO] [Xray] Suite started — runId: 12345678-90ab-cdef-1234-567890abcdef
...
[WARN] ⚡ SELF-HEALED [Some Button]: By.xpath: ... → By.id: ...
...
```

When running failure analysis:
```
[INFO] [FailureAnalyzer] Classified 5 failures, 3 pending fix candidates.
[INFO] [FailureAnalysisRunner] Review report generated: Reports/healing-review-12_08_2026_07_45_23.html
[INFO] [ReviewHttpServer] Started on port 9099
```

## Additional Validation

### Check filterToLatestRun() is working:
Add debug output in `FailureAnalyzer.java` `filterToLatestRun()` method:
```java
private List<HealingLogEntry> filterToLatestRun(List<HealingLogEntry> entries) {
    System.out.println("DEBUG: Total entries before filter: " + entries.size());
    // ...existing code...
    System.out.println("DEBUG: Latest runId found: " + latestRunId);
    System.out.println("DEBUG: Entries after filter: " + filtered.size());
    return filtered;
}
```

Expected output:
```
DEBUG: Total entries before filter: 10
DEBUG: Latest runId found: 12345678-90ab-cdef-1234-567890abcdef
DEBUG: Entries after filter: 3
```

If you see "Latest runId found: null" → problem with runId initialization
If you see same count before/after → entries don't have proper runId

