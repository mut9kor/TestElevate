# Auto-Shutdown Feature - Verification Test Guide

## Quick Test Procedure

### Test 1: Manual Shutdown (Quick Exit)
**Time**: ~1 minute

```bash
run-failure-analysis.bat
```

**Expected Behavior**:
1. ✅ Report HTML opens in default browser
2. ✅ Console shows: `[INFO] Review server started on port 9099 (auto-shutdown in 300 seconds...`
3. ✅ Console shows: `[DEBUG] Auto-shutdown timer started: 300 seconds`
4. ✅ Dashboard displays with "Auto-Fix Candidates" section
5. ✅ At bottom of page: "Shutdown review server" link is visible
6. **[ACTION]** Click the "Shutdown review server" link
7. ✅ Page shows: "Review server shutting down. The report file remains viewable statically."
8. ✅ Console shows: `[INFO] Stopped via /shutdown.`
9. ✅ Batch window closes automatically
10. **Result**: Script completes in < 1 minute ✅

### Test 2: Auto-Timeout (Hands Off)
**Time**: 5 minutes + some review time

```bash
run-failure-analysis.bat
```

**Expected Behavior**:
1. ✅ Report HTML opens in default browser
2. ✅ Console shows: `[INFO] Review server started on port 9099 (auto-shutdown in 300 seconds...`
3. ✅ Dashboard displays
4. **[ACTION]** Do not click "Shutdown review server"
5. **[ACTION]** Wait approximately 5 minutes (or check console)
6. ✅ Console after ~5 minutes shows: `[INFO] Auto-shutdown timeout reached, stopping server...`
7. ✅ Console shows: `[INFO] Shutting down...` then `[INFO] Stopped.`
8. ✅ Batch window closes automatically
9. **Result**: Script auto-exits after 5 minutes ✅

### Test 3: Force Termination (Ctrl+C)
**Time**: < 1 minute

```bash
run-failure-analysis.bat
```

**Expected Behavior**:
1. ✅ Report HTML opens in default browser
2. ✅ Console shows: `[INFO] Review server started on port 9099...`
3. **[ACTION]** Press `Ctrl+C` in the batch window
4. ✅ Console shows: `[INFO] JVM shutting down, stopping server...`
5. ✅ Console shows: `[INFO] Shutting down...` then `[INFO] Stopped.`
6. ✅ Batch window closes
7. **Result**: Server shuts down gracefully ✅

### Test 4: Approve/Reject Still Works
**Time**: 2 minutes

```bash
run-failure-analysis.bat
```

**Expected Behavior**:
1. ✅ Report HTML opens
2. ✅ Dashboard shows "Auto-Fix Candidates" with approval buttons
3. **[ACTION]** Click "Approve" on one of the candidates
4. ✅ Page shows: "Fix [id] -> APPROVED"
5. ✅ Console shows approval was logged
6. **[ACTION]** Go back, click "Reject" on another candidate
7. ✅ Page shows: "Fix [id] -> REJECTED"
8. ✅ Console shows rejection was logged
9. **[ACTION]** Click "Shutdown review server"
10. ✅ Server stops and script exits
11. **Verify** `Reports/pending-locator-fixes.json` has been updated with APPROVED/REJECTED status
12. **Result**: Approval/Reject workflow works correctly ✅

---

## Console Output Checklist

When you run the script, verify these log lines appear:

### Server Startup (Always)
```
[INFO] [FailureAnalysisRunner] Classified X failures, Y pending fix candidates.
[INFO] [FailureAnalysisRunner] Review report generated: Reports/healing-review-12_08_2026_HH_MM_SS.html
[INFO] [FailureAnalysisRunner] Review server started on port 9099 (auto-shutdown in 300 seconds or click 'Shutdown review server' link).
[DEBUG] [FailureAnalysisRunner] Auto-shutdown timer started: 300 seconds
```

### Manual Shutdown Via Link
```
[INFO] [ReviewHttpServer] Stopped via /shutdown.
[DEBUG] [FailureAnalysisRunner] Auto-shutdown timer interrupted (manual shutdown)
```

### Auto-Timeout Shutdown
```
[INFO] [FailureAnalysisRunner] Auto-shutdown timeout reached, stopping server...
[INFO] [ReviewHttpServer] Shutting down...
[INFO] [ReviewHttpServer] Stopped.
```

### JVM Shutdown (Ctrl+C)
```
[INFO] [FailureAnalysisRunner] JVM shutting down, stopping server...
[INFO] [ReviewHttpServer] Shutting down...
[INFO] [ReviewHttpServer] Stopped.
```

---

## Success Criteria

✅ **PASS if ALL of these are true**:
- [ ] Script starts without errors
- [ ] Report HTML opens in browser within 10 seconds
- [ ] Server is accessible on http://localhost:9099
- [ ] Dashboard displays with candidates visible
- [ ] "Shutdown review server" link is clickable
- [ ] Clicking shutdown exits immediately (< 5 seconds)
- [ ] If no action taken, exits after ~5 minutes
- [ ] Server logs graceful shutdown in console
- [ ] Batch window closes automatically (no manual close needed)
- [ ] Approve/Reject buttons update pending-locator-fixes.json
- [ ] Ctrl+C triggers graceful shutdown (not abrupt kill)

❌ **FAIL if ANY of these occur**:
- [ ] Script hangs indefinitely
- [ ] Server doesn't shut down after 5 minutes
- [ ] Batch window doesn't close after shutdown
- [ ] Approve/Reject buttons don't update audit trail
- [ ] Console shows errors or exceptions
- [ ] Report doesn't open in browser

---

## Troubleshooting

### Issue: Script still hangs
**Check**:
1. Verify compilation succeeded: `mvn clean compile -DskipTests`
2. Check pom.xml has `failure-analysis` execution configured
3. Review console for exceptions

**Solution**: Recompile and try again

### Issue: Server doesn't auto-shutdown after 5 minutes
**Check**:
1. Look for "Auto-shutdown timer started" in console
2. Verify `AUTO_SHUTDOWN_TIMEOUT_SECONDS = 300` in FailureAnalysisRunner.java
3. Check for exceptions in logs

**Solution**: Manually click "Shutdown review server" link for now

### Issue: Approve/Reject doesn't work
**Check**:
1. Verify ReviewHttpServer has `stopServer()` method
2. Check console for exceptions during approve/reject
3. Verify `pending-locator-fixes.json` is writable

**Solution**: Check file permissions and retry

---

## Configuration (Advanced)

To change the 5-minute timeout, edit:
```
src/main/java/com/bosch/automation/selfhealing/analysis/FailureAnalysisRunner.java
Line 26: private static final int AUTO_SHUTDOWN_TIMEOUT_SECONDS = 300;
```

Change 300 to:
- 60 = 1 minute
- 120 = 2 minutes
- 180 = 3 minutes
- 900 = 15 minutes

Then recompile:
```bash
mvn clean compile -DskipTests
```

---

## Post-Verification Checklist

After all tests pass:

- [ ] Run full test suite: `mvn test -DsuiteXmlFile=BDDWebSuite.xml`
- [ ] Run failure analysis: `run-failure-analysis.bat`
- [ ] Verify old locators are NOT shown (only current run)
- [ ] Verify runId is populated in healing-log.json
- [ ] Verify audit trail in pending-locator-fixes.json is maintained

✅ **Feature Ready for Production**

