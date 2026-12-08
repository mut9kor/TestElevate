@echo off
REM ========================================================================
REM  Self-Healing Failure Analysis / Review Dashboard - Windows Batch Script
REM ========================================================================
REM  Run this AFTER a test execution (mvn test) has completed, so that
REM  target\cucumber-reports\web-{browser}.json already exists.
REM
REM  This script:
REM   1. Parses target\cucumber-reports\web-{browser}.json for ALL failures
REM      (env issues, bugs, unhealed AND healed locators)
REM   2. Cross-references Reports\healing-log.json / healing-failed-log.json
REM   3. Classifies each failure: HEALED_TRANSIENT, HEALING_FAILED,
REM      PAGE_MISMATCH, UNHANDLED_FAILURE
REM   4. Writes/merges Reports\pending-locator-fixes.json
REM   5. Generates Reports\healing-review-<timestamp>.html and opens it
REM   6. Starts the local review server (Approve/Reject/Shutdown links)
REM
REM  Browsers analyzed + server port are controlled via test.properties:
REM   Failure_Analysis_Browsers=chrome,edge
REM   Review_Server_Port=9099
REM ========================================================================

echo.
echo ========================================================================
echo           SELF-HEALING FAILURE ANALYSIS / REVIEW DASHBOARD
echo ========================================================================
echo.

REM Check if Maven is installed
where mvn >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo ERROR: Maven is not installed or not in PATH
    echo Please install Maven from https://maven.apache.org/download.cgi
    pause
    exit /b 1
)

echo [INFO] Analyzing latest test results and building the review dashboard...
echo.

REM Run the failure-analysis execution (mainClass configured in pom.xml)
mvn exec:java@failure-analysis

if %ERRORLEVEL% EQU 0 (
    echo.
    echo ========================================================================
    echo   SUCCESS! Review dashboard generated
    echo ========================================================================
    echo.
    echo   Report:  Reports\healing-review-*.html  ^(opened automatically^)
    echo   Server:  http://localhost:9099  ^(Approve / Reject / Shutdown^)
    echo.
    echo   The review server keeps running until you click "Shutdown review
    echo   server" in the report, or close this window.
    echo.
) else (
    echo.
    echo ========================================================================
    echo   ERROR! Failure analysis failed
    echo ========================================================================
    echo Check logs above for error details. Common causes:
    echo   - mvn test hasn't been run yet ^(no target\cucumber-reports\*.json^)
    echo   - Review_Server_Port already in use by a previous run
    echo.
)

pause

