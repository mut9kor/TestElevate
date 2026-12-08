# ✅ Xray Workflow - Complete Implementation Summary

##  What Was Created

A complete automated workflow that follows your project's skill guide for creating BDD tests from Xray.

---

##  Files Created/Updated

### **1. Orchestrator** (NEW)
```
 src/main/java/.../utilities/XrayWorkflowOrchestrator.java
```
- Runs all 3 steps in sequence
- Main entry point for the workflow

### **2. Feature Importer** (UPDATED)
```
 src/main/java/.../utilities/XrayFeatureImporter.java
```
- ✅ Extracts Background sections
- ✅ Merges duplicate Scenario blocks
- ✅ Creates clean feature files with @QTM-XXXX tags

### **3. Step Definition Generator** (NEW)
```
 src/main/java/.../utilities/StepDefinitionGenerator.java
```
- ✅ Follows SKILL_StepDef_TestData_Guide.md
- ✅ Generates code with `ScenarioContext.getTestData()`
- ✅ Parameter names = JSON keys
- ✅ One file per feature: `Home_pageSteps.java`

### **4. Test Data Generator** (UPDATED)
```
 src/main/java/.../utilities/JsonTestDataGenerator.java
```
- ✅ Adds `TC_ID`, `Description`, `App: "Web"`, `WebApp: ""`
- ✅ Creates entries for all @QTM-XXXX tags

### **5. Execution Scripts** (NEW)
```
 run-xray-workflow.bat     (Windows)
 run-xray-workflow.sh      (Linux/Mac)
```
- Double-click to run complete workflow

### **6. Documentation** (NEW)
```
 WORKFLOW_QUICK_START.md
 XRAY_WORKFLOW_README.md
```

---

##  How to Execute

### **Easiest: Double-Click**
```
run-xray-workflow.bat
```

### **From IntelliJ:**
```
Right-click: XrayWorkflowOrchestrator.java → Run main()
```

### **From Command Line:**
```powershell
mvn exec:java -Dexec.mainClass="com.bosch.automation.utilities.PullTestCasesBDDSeleniumWorkflowOrchestrator"
```

---

##  Example: What Gets Generated

### **Input: Xray Folder**
```
Folder: /UX overhaul/Home page and Widgets/Home page
Tests: QTM-8462, QTM-8461, QTM-8460
```

### **Output 1: Feature File**
```gherkin
@Web
Feature: Home_page
  All scenarios imported from Xray folder: Home_page

Background:
  Given mtu Go app is launched
  Then user clicks on sign in/register

@QTM-8462
Scenario: Validate the Cancel button
  When user clicks on "editButton" button
  Then verify user should see "cancelButton" button
```

### **Output 2: Step Definitions**
```java
package stepdefinitions;

import com.bosch.automation.testbase.ScenarioContext;

public class Home_pageSteps {
    
    @When("user clicks on {string} button")
    public void userClicksOnButton(String editButton) {
        editButton = ScenarioContext.getTestData().get(editButton);
        
        log.info("TODO: Implement step");
        // TODO: Add implementation
        // Example:
        // homePage().someAction(editButton);
    }
    
    @Then("verify user should see {string} button")
    public void verifyUserShouldSeeButton(String cancelButton) {
        cancelButton = ScenarioContext.getTestData().get(cancelButton);
        
        log.info("TODO: Implement step");
        // TODO: Add implementation
    }
}
```

### **Output 3: Test Data JSON**
```json
{
  "QTM-8462": {
    "TC_ID": "QTM-8462",
    "Description": "",
    "App": "Web",
    "WebApp": "",
    "editButton": "",
    "cancelButton": "",
    "TabName": "",
    ...
  }
}
```

---

## ✅ Follows Your Skill Guide

| Skill Guide Rule | Implementation |
|------------------|----------------|
| Parameter name = JSON key | ✅ `editButton` used in both |
| Use `ScenarioContext.getTestData()` | ✅ Generated in every step |
| Reassign parameters immediately | ✅ `param = ScenarioContext.getTestData().get(param)` |
| One file per feature | ✅ `Home_pageSteps.java` |
| Add Background once | ✅ Extracted and placed at top |
| Merge duplicate Scenarios | ✅ Single Scenario per test |
| Default `App: "Web"` | ✅ Added automatically |

---

##  Workflow Flow

```
1. XrayFeatureImporter
   ↓ Pulls from Xray Cloud
   ↓ Outputs: Home_page.feature (with Background + Scenarios)
   
2. StepDefinitionGenerator
   ↓ Scans feature files
   ↓ Outputs: Home_pageSteps.java (with ScenarioContext pattern)
   
3. JsonTestDataGenerator
   ↓ Extracts @QTM-XXXX tags
   ↓ Outputs: testdata.json (with App="Web" template)
```

---

##  Next Steps After Running

1. **Fill WebApp field** in testdata.json:
   ```json
   "WebApp": "GoUI"    // or "Admin"
   ```

2. **Implement step logic** in `Home_pageSteps.java`:
   ```java
   editButton = ScenarioContext.getTestData().get(editButton);
   homePage().clickButton(editButton);
   ```

3. **Fill field values** in testdata.json:
   ```json
   "editButton": "Edit",
   "cancelButton": "Cancel"
   ```

4. **Run tests**:
   ```powershell
   mvn test -DsuiteXmlFile=BDDWebSuite.xml
   ```

---

##  Benefits

✅ **Fully automated** - No manual file creation  
✅ **Skill guide compliant** - Follows your standards  
✅ **Background extraction** - Clean feature structure  
✅ **Smart parameter naming** - Converts quotes to camelCase  
✅ **Incremental** - Only adds new tests/steps  
✅ **Safe** - Preserves existing implementations  

---

**Ready to use!** Just run `run-xray-workflow.bat` 
