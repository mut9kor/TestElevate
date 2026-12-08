package com.bosch.automation.utilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

/**
 * Orchestrates the complete Xray-to-automation workflow:
 * 
 * STEP 1: Import feature files from Xray Cloud (based on folder path in test.properties)
 * STEP 2: Generate step definitions for new steps found in feature files
 * STEP 3: Generate test data JSON entries for all @QTM-XXXX tags
 * 
 * HOW TO RUN:
 * -----------
 * Option 1 - From IntelliJ:
 *   Right-click this file → Run 'XrayWorkflowOrchestrator.main()'
 * 
 * Option 2 - From Maven:
 *   mvn exec:java -Dexec.mainClass="com.bosch.automation.utilities.XrayWorkflowOrchestrator"
 * 
 * Option 3 - From Command Line (after mvn package):
 *   java -cp target/classes;target/dependency/* com.bosch.automation.utilities.XrayWorkflowOrchestrator
 * 
 * CONFIGURATION:
 * --------------
 * Edit src/main/resources/test.properties:
 *   Xray_Project_Key = QTM
 *   Xray_Export_FolderPath = /UX overhaul/Home page and Widgets/Home page
 *   Xray_Export_FolderName = Home_page
 *   Xray_Client_Id = your_client_id
 *   Xray_Client_Secret = your_client_secret
 * 
 * OUTPUT:
 * -------
 * - Feature files: src/test/resources/features/web/Home_page.feature
 * - Step definitions: src/test/java/stepdefinitions/GeneratedSteps.java
 * - Test data: src/main/resources/TestData/TestEnvironment/testdata.json
 */
public class PullTestCasesBDDSeleniumWorkflowOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(PullTestCasesBDDSeleniumWorkflowOrchestrator.class);

    public static void main(String[] args) {
        try {
            PullTestCasesBDDSeleniumWorkflowOrchestrator orchestrator = new PullTestCasesBDDSeleniumWorkflowOrchestrator();
            orchestrator.executeFullWorkflow();
        } catch (Exception e) {
            log.error("❌ Workflow execution failed", e);
            System.err.println("\n❌ Workflow failed: " + e.getMessage());
            System.exit(1);
        }
    }

    public void executeFullWorkflow() throws Exception {
        log.info("════════════════════════════════════════════════════════════════");
        log.info("        XRAY AUTOMATION WORKFLOW - STARTING");
        log.info("════════════════════════════════════════════════════════════════");
        
        long startTime = System.currentTimeMillis();

        try {
            // ═══════════════════════════════════════════════════════════════════
            // STEP 1: Import Features from Xray
            // ═══════════════════════════════════════════════════════════════════
            log.info("\n┌─────────────────────────────────────────────────────────────┐");
            log.info("│ STEP 1/3: Importing Feature Files from Excel          │");
            log.info("└─────────────────────────────────────────────────────────────┘");

            ExcelFeatureImporter importer = new ExcelFeatureImporter();
            Path featureFile = importer.generateFeatures();

           // new XrayFeatureImporter().importFeatures();
          //  new ExcelFeatureImporter().generateFeatures();
            log.info("✅ Feature files imported successfully");

            // ═══════════════════════════════════════════════════════════════════
            // STEP 2: Generate Step Definitions
            // ═══════════════════════════════════════════════════════════════════
            log.info("\n┌─────────────────────────────────────────────────────────────┐");
            log.info("│ STEP 2/3: Generating Step Definitions                      │");
            log.info("└─────────────────────────────────────────────────────────────┘");
            
            new StepDefinitionGenerator().generate(featureFile);
            log.info("✅ Step definitions generated successfully");

            // ═══════════════════════════════════════════════════════════════════
            // STEP 3: Generate Test Data JSON
            // ═══════════════════════════════════════════════════════════════════
            log.info("\n┌─────────────────────────────────────────────────────────────┐");
            log.info("│ STEP 3/3: Generating Test Data JSON                        │");
            log.info("└─────────────────────────────────────────────────────────────┘");
            
            new JsonTestDataGenerator().generate(featureFile);
            log.info("✅ Test data JSON generated successfully");

        } catch (Exception e) {
            log.error("❌ Workflow step failed", e);
            throw e;
        }

        long duration = (System.currentTimeMillis() - startTime) / 1000;

        // ═══════════════════════════════════════════════════════════════════
        // WORKFLOW COMPLETE
        // ═══════════════════════════════════════════════════════════════════
        log.info("\n════════════════════════════════════════════════════════════════");
        log.info("        ✅ WORKFLOW COMPLETED SUCCESSFULLY!");
        log.info("════════════════════════════════════════════════════════════════");
        log.info("⏱️  Total time: {} seconds", duration);
        
        log.info("\n📋 NEXT STEPS:");
        log.info("─────────────────────────────────────────────────────────────────");
        log.info("1. Review generated feature files:");
        log.info("   📁 src/test/resources/features/web/");
        log.info("");
        log.info("2. Implement step definitions:");
        log.info("   📁 src/test/java/stepdefinitions/GeneratedSteps.java");
        log.info("   ⚠️  Replace TODO comments with actual test logic");
        log.info("");
        log.info("3. Fill in test data:");
        log.info("   📁 src/main/resources/TestData/TestEnvironment/testdata.json");
        log.info("   ⚠️  Add values for test case fields");
        log.info("");
        log.info("4. Run BDD tests:");
        log.info("   🚀 mvn test -DsuiteXmlFile=BDDWebSuite.xml");
        log.info("   🚀 Or right-click BDDWebSuite.xml → Run");
        log.info("─────────────────────────────────────────────────────────────────");
        
        System.out.println("\n✅ Workflow completed! Check logs above for details.");
    }
}
