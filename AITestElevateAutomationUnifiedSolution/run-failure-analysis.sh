#!/bin/bash
########################################################################
#  Self-Healing Failure Analysis / Review Dashboard - Linux/Mac Shell Script
########################################################################
#  Run this AFTER a test execution (mvn test) has completed, so that
#  target/cucumber-reports/web-{browser}.json already exists.
#
#  This script:
#   1. Parses target/cucumber-reports/web-{browser}.json for ALL failures
#      (env issues, bugs, unhealed AND healed locators)
#   2. Cross-references Reports/healing-log.json / healing-failed-log.json
#   3. Classifies each failure: HEALED_TRANSIENT, HEALING_FAILED,
#      PAGE_MISMATCH, UNHANDLED_FAILURE
#   4. Writes/merges Reports/pending-locator-fixes.json
#   5. Generates Reports/healing-review-<timestamp>.html and opens it
#   6. Starts the local review server (Approve/Reject/Shutdown links)
#
#  Browsers analyzed + server port are controlled via test.properties:
#   Failure_Analysis_Browsers=chrome,edge
#   Review_Server_Port=9099
########################################################################

echo ""
echo "========================================================================"
echo "           SELF-HEALING FAILURE ANALYSIS / REVIEW DASHBOARD"
echo "========================================================================"
echo ""

# Check if Maven is installed
if ! command -v mvn &> /dev/null; then
    echo "ERROR: Maven is not installed or not in PATH"
    echo "Please install Maven from https://maven.apache.org/download.cgi"
    exit 1
fi

echo "[INFO] Analyzing latest test results and building the review dashboard..."
echo ""

# Run the failure-analysis execution (mainClass configured in pom.xml)
mvn exec:java@failure-analysis

if [ $? -eq 0 ]; then
    echo ""
    echo "========================================================================"
    echo "   SUCCESS! Review dashboard generated"
    echo "========================================================================"
    echo ""
    echo "   Report:  Reports/healing-review-*.html  (opened automatically)"
    echo "   Server:  http://localhost:9099  (Approve / Reject / Shutdown)"
    echo ""
    echo "   The review server keeps running until you click \"Shutdown review"
    echo "   server\" in the report, or stop this process."
    echo ""
else
    echo ""
    echo "========================================================================"
    echo "   ERROR! Failure analysis failed"
    echo "========================================================================"
    echo "Check logs above for error details. Common causes:"
    echo "  - mvn test hasn't been run yet (no target/cucumber-reports/*.json)"
    echo "  - Review_Server_Port already in use by a previous run"
    echo ""
    exit 1
fi
