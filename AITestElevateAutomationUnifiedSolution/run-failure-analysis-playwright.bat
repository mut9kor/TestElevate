@echo off
REM ========================================================================
REM  Self-Healing Failure Analysis / Review Dashboard - PLAYWRIGHT
REM ========================================================================
REM  Run this AFTER a Playwright execution (npx playwright test) has
REM  completed, so that Reports\playwright-results.json already exists.
REM
REM  This script:
REM   1. Parses Reports\playwright-results.json for ALL failed tests
REM   2. Cross-references Reports\healing-log.json / healing-failed-log.json
REM      (written by DriverActions.ts in the same schema as Selenium)
REM   3. Classifies each failure: HEALED_TRANSIENT, HEALING_FAILED,
REM      PAGE_MISMATCH, UNHANDLED_FAILURE
REM   4. Writes/merges Reports\pending-locator-fixes.json
REM   5. Generates Reports\healing-review-<timestamp>.html and opens it
REM   6. Starts the local review server (Approve/Reject/Shutdown links)
REM      Approve on a Playwright fix rewrites the SelectorSpec in
REM      src\test\playwright\pages\*.ts and updates
REM      src\test\playwright\locators\locator-overrides.json
REM
REM  Optional: override the report path with
REM   set PW_REPORT=path\to\results.json
REM ========================================================================

echo.
echo ========================================================================
echo      PLAYWRIGHT SELF-HEALING FAILURE ANALYSIS / REVIEW DASHBOARD
echo ========================================================================
echo.

setlocal EnableDelayedExpansion
cd /d "%~dp0"

REM ---- Locate Maven: PATH -> MAVEN_HOME -> M2_HOME -> IntelliJ bundled ----
set "MVN="
for /f "delims=" %%M in ('where mvn.cmd 2^>nul') do if not defined MVN set "MVN=%%M"
if not defined MVN if defined MAVEN_HOME if exist "%MAVEN_HOME%\bin\mvn.cmd" set "MVN=%MAVEN_HOME%\bin\mvn.cmd"
if not defined MVN if defined M2_HOME if exist "%M2_HOME%\bin\mvn.cmd" set "MVN=%M2_HOME%\bin\mvn.cmd"
if not defined MVN (
    for /d %%I in ("%ProgramFiles%\JetBrains\IntelliJ IDEA*") do (
        if exist "%%I\plugins\maven-plugin\lib\maven3\bin\mvn.cmd" set "MVN=%%I\plugins\maven-plugin\lib\maven3\bin\mvn.cmd"
        if exist "%%I\plugins\maven\lib\maven3\bin\mvn.cmd" set "MVN=%%I\plugins\maven\lib\maven3\bin\mvn.cmd"
    )
)
if not defined MVN (
    echo ERROR: Maven not found ^(PATH, MAVEN_HOME, M2_HOME or IntelliJ bundled Maven^).
    echo Install Maven from https://maven.apache.org/download.cgi or set MAVEN_HOME.
    pause
    exit /b 1
)
echo [INFO] Using Maven: !MVN!

REM ---- Maven needs JAVA_HOME; derive it from javac on PATH if missing ----
if not defined JAVA_HOME (
    for /f "delims=" %%J in ('where javac 2^>nul') do if not defined JAVA_HOME set "JAVA_HOME=%%~dpJ.."
)
if not defined JAVA_HOME (
    echo ERROR: JAVA_HOME is not set and no JDK was found on PATH.
    pause
    exit /b 1
)
echo [INFO] Using JAVA_HOME: %JAVA_HOME%

if "%PW_REPORT%"=="" set PW_REPORT=Reports\playwright-results.json

if not exist "%PW_REPORT%" (
    echo [WARN] %PW_REPORT% not found - run "npx playwright test" first.
    echo [WARN] Continuing with healing logs only.
    echo.
)

echo [INFO] Analyzing Playwright results and building the review dashboard...
echo.

REM compile first so the latest analysis classes are used; "call" so control returns here
call "!MVN!" compile exec:java@failure-analysis-playwright "-Dplaywright.report=%PW_REPORT%"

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
    echo   - Playwright tests haven't been run ^(no Reports\playwright-results.json^)
    echo   - Review_Server_Port already in use by a previous run
    echo.
)

pause




