# Auto-Shutdown Feature Implementation - Complete

## Problem
The `run-failure-analysis.bat` script was hanging indefinitely after generating the review dashboard because the Maven process never terminated. The ReviewHttpServer would start and wait for a manual shutdown signal via the /shutdown endpoint.

## Solution Implemented

### 1. Updated FailureAnalysisRunner.java
**Changes**:
- Added `currentServer` static field to keep reference to active server
- Added `AUTO_SHUTDOWN_TIMEOUT_SECONDS = 300` (5 minutes) constant
- Modified `main()` method to call `addShutdownHook()` after `run()`
- Added `startAutoShutdownTimer()` method that:
  - Starts a background daemon thread
  - Waits for 5 minutes (300 seconds)
  - Automatically calls `server.stopServer()` if no manual shutdown occurs
- Added `addShutdownHook()` method that:
  - Registers a JVM shutdown hook
  - Ensures graceful server cleanup when process terminates
  - Logs the shutdown event

**Flow**:
```
main() → run() → server.start() → startAutoShutdownTimer()
                                 → openInBrowser()
                                 
[Background timer waits 5 minutes or manual /shutdown is clicked]
                                 
5 min timeout OR /shutdown clicked → server.stopServer() → JVM exits
```

### 2. Updated ReviewHttpServer.java
**Changes**:
- Added public `stopServer()` method that:
  - Safely checks if server exists
  - Calls `server.stop(0)` to gracefully shutdown
  - Logs the shutdown event

**Method Signature**:
```java
public void stopServer() {
    if (server != null && server.getAddress() != null) {
        log.info("[ReviewHttpServer] Shutting down...");
        server.stop(0);
        log.info("[ReviewHttpServer] Stopped.");
    }
}
```

## Behavior Changes

### Before (Bug)
```
run-failure-analysis.bat
→ Maven runs exec:java
→ Server starts, report opens
→ [HANGS FOREVER - awaiting manual shutdown]
→ Must Ctrl+C to exit
```

### After (Fixed)
```
run-failure-analysis.bat
→ Maven runs exec:java
→ Server starts on http://localhost:9099
→ Report opens automatically
→ [Option 1] Click "Shutdown review server" link in dashboard → immediate exit
→ [Option 2] Wait 5 minutes → automatic shutdown
→ Batch script completes successfully
```

## Usage Scenarios

### Scenario 1: Quick Review & Approve
1. Run: `run-failure-analysis.bat`
2. Report opens automatically
3. Review candidates and click "Approve" or "Reject"
4. Click "Shutdown review server" button
5. Script exits → Ready for next command

**Time**: ~30 seconds (user controlled)

### Scenario 2: Auto-Timeout
1. Run: `run-failure-analysis.bat`
2. Report opens automatically
3. User forgets to click shutdown (or steps away)
4. After 5 minutes → server auto-shutdown
5. Script exits automatically

**Time**: 5 minutes (automatic)

### Scenario 3: Batch/CI Pipeline
1. Pipeline runs: `run-failure-analysis.bat` (in background or as step)
2. Report is generated
3. Server starts but exits after 5 minutes (or manual shutdown)
4. Pipeline continues to next step
5. No hanging or manual intervention needed

**Time**: ~5 minutes (guaranteed exit)

## Configuration

To customize the auto-shutdown timeout, edit `FailureAnalysisRunner.java`:

```java
private static final int AUTO_SHUTDOWN_TIMEOUT_SECONDS = 300; // 5 minutes
```

Change `300` to desired seconds. Examples:
- `60` = 1 minute
- `180` = 3 minutes  
- `600` = 10 minutes

## Log Output

When you run failure analysis, you'll see:

```
[INFO] [FailureAnalysisRunner] Review server started on port 9099 (auto-shutdown in 300 seconds or click 'Shutdown review server' link).
[DEBUG] [FailureAnalysisRunner] Auto-shutdown timer started: 300 seconds
```

If timer expires:
```
[INFO] [FailureAnalysisRunner] Auto-shutdown timeout reached, stopping server...
[INFO] [ReviewHttpServer] Shutting down...
[INFO] [ReviewHttpServer] Stopped.
```

If manual shutdown via link:
```
[INFO] [ReviewHttpServer] Stopped via /shutdown.
[DEBUG] [FailureAnalysisRunner] Auto-shutdown timer interrupted (manual shutdown)
```

If JVM shutdown (Ctrl+C or pipeline termination):
```
[INFO] [FailureAnalysisRunner] JVM shutting down, stopping server...
[INFO] [ReviewHttpServer] Shutting down...
[INFO] [ReviewHttpServer] Stopped.
```

## Files Modified
1. `src/main/java/com/bosch/automation/selfhealing/analysis/FailureAnalysisRunner.java`
   - Added auto-shutdown timer logic
   - Added shutdown hook
   - Keeps reference to current server

2. `src/main/java/com/bosch/automation/selfhealing/analysis/ReviewHttpServer.java`
   - Added public `stopServer()` method

## Compilation Status
✅ **BUILD SUCCESS** (6.222 seconds)

## Testing

After deployment, test the feature:

### Test 1: Manual Shutdown
```bash
run-failure-analysis.bat
# [Report opens]
# [Click "Shutdown review server" link]
# [Observe: Script exits immediately]
```

### Test 2: Auto-Timeout
```bash
run-failure-analysis.bat
# [Report opens]
# [Walk away, do nothing]
# [After 5 minutes: Script exits automatically]
```

### Test 3: Force Exit (Ctrl+C)
```bash
run-failure-analysis.bat
# [Report opens]
# [Press Ctrl+C]
# [Observe: Server logs graceful shutdown]
# [Script exits]
```

## Benefits

✅ **No More Hangs**: Script always exits within 5 minutes maximum
✅ **User Control**: Manual shutdown link still available for quick exit
✅ **CI/CD Friendly**: Batch scripts and pipelines no longer block
✅ **Graceful**: Server shuts down cleanly in all scenarios
✅ **Logged**: All shutdown events are logged for debugging
✅ **Non-Breaking**: Existing manual shutdown link still works
✅ **No Configuration**: Works out-of-the-box with sensible defaults

## Backward Compatibility

- ✅ Existing reports still open automatically
- ✅ Approve/Reject buttons still work
- ✅ Manual "/shutdown" link still works (and now faster)
- ✅ No changes required to test.properties
- ✅ No changes required to existing workflows

