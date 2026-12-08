#!/bin/bash
########################################################################
#  Xray Automation Workflow - Linux/Mac Shell Script
########################################################################
#  This script runs the complete Xray-to-BDD workflow:
#  1. Imports feature files from Xray Cloud
#  2. Generates step definitions
#  3. Generates test data JSON
########################################################################

echo ""
echo "========================================================================"
echo "           XRAY AUTOMATION WORKFLOW"
echo "========================================================================"
echo ""

# Check if Maven is installed
if ! command -v mvn &> /dev/null; then
    echo "ERROR: Maven is not installed or not in PATH"
    echo "Please install Maven from https://maven.apache.org/download.cgi"
    exit 1
fi

echo "[INFO] Starting Xray automation workflow..."
echo ""

# Run the workflow orchestrator
mvn exec:java -Dexec.mainClass="com.bosch.automation.utilities.XrayWorkflowOrchestrator" -Dexec.cleanupDaemonThreads=false

if [ $? -eq 0 ]; then
    echo ""
    echo "========================================================================"
    echo "   SUCCESS! Workflow completed successfully"
    echo "========================================================================"
    echo ""
    echo "Next steps:"
    echo "  1. Review feature files in: src/test/resources/features/web/"
    echo "  2. Implement step definitions in: src/test/java/stepdefinitions/GeneratedSteps.java"
    echo "  3. Fill test data in: src/main/resources/TestData/TestEnvironment/testdata.json"
    echo "  4. Run tests: mvn test -DsuiteXmlFile=BDDWebSuite.xml"
    echo ""
else
    echo ""
    echo "========================================================================"
    echo "   ERROR! Workflow failed"
    echo "========================================================================"
    echo "Check logs above for error details"
    echo ""
    exit 1
fi
