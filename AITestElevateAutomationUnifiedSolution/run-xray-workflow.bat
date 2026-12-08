@echo off
REM ========================================================================
REM  Xray Automation Workflow - Windows Batch Script
REM ========================================================================
REM  This script runs the complete Xray-to-BDD workflow:
REM  1. Imports feature files from Xray Cloud
REM  2. Generates step definitions
REM  3. Generates test data JSON
REM ========================================================================

echo.
echo ========================================================================
echo           XRAY AUTOMATION WORKFLOW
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

echo [INFO] Starting Xray automation workflow...
echo.

REM Run the workflow orchestrator
mvn exec:java -Dexec.mainClass="com.bosch.automation.utilities.XrayWorkflowOrchestrator" -Dexec.cleanupDaemonThreads=false

if %ERRORLEVEL% EQU 0 (
    echo.
    echo ========================================================================
    echo   SUCCESS! Workflow completed successfully
    echo ========================================================================
    echo.
    echo Next steps:
    echo   1. Review feature files in: src\test\resources\features\web\
    echo   2. Implement step definitions in: src\test\java\stepdefinitions\GeneratedSteps.java
    echo   3. Fill test data in: src\main\resources\TestData\TestEnvironment\testdata.json
    echo   4. Run tests: mvn test -DsuiteXmlFile=BDDWebSuite.xml
    echo.
) else (
    echo.
    echo ========================================================================
    echo   ERROR! Workflow failed
    echo ========================================================================
    echo Check logs above for error details
    echo.
)

pause
