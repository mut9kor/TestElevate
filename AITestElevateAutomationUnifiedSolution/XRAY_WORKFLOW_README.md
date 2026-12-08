# Xray BDD Automation Workflow

Automated workflow to pull tests from Xray Cloud, generate step definitions, and create test data.

---

##  What This Workflow Does

1. **Imports Feature Files** from Xray Cloud (based on folder path in `test.properties`)
2. **Generates Step Definitions** for all new steps found in feature files
3. **Creates Test Data JSON** entries for all `@QTM-XXXX` tagged scenarios

---

##  How to Run the Workflow

### **Option 1: Double-Click the Batch File (Windows - EASIEST)**
```
 Project Root → run-xray-workflow.bat
```
Just double-click the file and it will run the entire workflow!

---

### **Option 2: From Terminal/Command Prompt**

**Windows (PowerShell or CMD):**
```powershell
cd C:\AIProjects\RRPS_FirstAIHybridProject
.\run-xray-workflow.bat
```

**Linux/Mac:**
```bash
cd /path/to/RRPS_FirstAIHybridProject
chmod +x run-xray-workflow.sh
./run-xray-workflow.sh
```

---

### **Option 3: From IntelliJ IDEA**

1. Open the file: `src/main/java/com/bosch/automation/utilities/XrayWorkflowOrchestrator.java`
2. Right-click anywhere in the file
3. Select: **Run 'XrayWorkflowOrchestrator.main()'**

---

### **Option 4: Using Maven**
```powershell
mvn exec:java -Dexec.mainClass="com.bosch.automation.utilities.PullTestCasesBDDSeleniumWorkflowOrchestrator"
```

---

## ⚙️ Configuration

Before running, configure your Xray settings in `src/main/resources/test.properties`:

```properties
# Xray Cloud Configuration
Xray_Project_Key = QTM
Xray_Export_FolderPath = /UX overhaul/Home page and Widgets/Home page
Xray_Export_FolderName = Home_page
Xray_Client_Id = your_client_id_here
Xray_Client_Secret = your_client_secret_here
```

---

##  Where Files Are Created

After running the workflow, files will be created in these locations:

| Output | Location | Purpose |
|--------|----------|---------|
| **Feature Files** | `src/test/resources/features/web/` | Cucumber feature files from Xray |
| **Step Definitions** | `src/test/java/stepdefinitions/<FeatureName>Steps.java` | Auto-generated step definition skeletons (one file per feature) |
| **Test Data** | `src/main/resources/TestData/TestEnvironment/testdata.json` | Test data placeholders for each `@QTM-XXXX` |

**Example:** For `Home_page.feature`, step definitions are generated in `Home_pageSteps.java`

---

##  What to Do After Running

### **1. Review Feature Files**
```
 src/test/resources/features/web/Home_page.feature
```
- Check that scenarios were imported correctly from Xray
- Verify tags like `@QTM-8462` are present

### **2. Implement Step Definitions**
```
 src/test/java/stepdefinitions/Home_pageSteps.java
```
- Open the generated file (named after your feature file + "Steps")
- Replace `// TODO: Implement step logic` with actual code
- Example:

```java

@Given("mtu Go app is launched")
public void mtuGoAppIsLaunched() {
    log.info("Launching mtu Go app");
    driver.get(properties.readProperty("webUrlTest"));
}
```

**Note:** Each feature file gets its own step definition class:
- `Home_page.feature` → `Home_pageSteps.java`
- `Login.feature` → `LoginSteps.java`

### **3. Fill in Test Data**
```
 src/main/resources/TestData/TestEnvironment/testdata.json
```
- Open the JSON file
- Fill in empty fields for each test case:
```json
{
  "QTM-8462": {
    "TC_ID": "QTM-8462",
    "Description": "Validate Cancel button",
    "Button": "Cancel",
    "User": "mtuGo_Username",
    ...
  }
}
```

### **4. Run Your BDD Tests**
```powershell
mvn test -DsuiteXmlFile=BDDWebSuite.xml
```

Or right-click `BDDWebSuite.xml` in IntelliJ → **Run**

---

##  Running the Workflow Again

The workflow is **incremental** and **safe**:
- ✅ Only imports NEW tests from Xray
- ✅ Only generates step definitions for NEW steps
- ✅ Only adds NEW test case IDs to test data
- ✅ **Preserves** existing step definitions and test data

You can run it as many times as you want!

---

## ️ Workflow Components

| Component | Location | What It Does |
|-----------|----------|--------------|
| **Orchestrator** | `src/main/java/.../XrayWorkflowOrchestrator.java` | Runs all 3 steps in sequence |
| **Feature Importer** | `src/main/java/.../XrayFeatureImporter.java` | Pulls features from Xray Cloud |
| **Step Generator** | `src/main/java/.../StepDefinitionGenerator.java` | Creates step definition methods |
| **Test Data Generator** | `src/main/java/.../JsonTestDataGenerator.java` | Creates test data JSON entries |

---

##  Troubleshooting

### **Error: Maven not found**
Install Maven: https://maven.apache.org/download.cgi

### **Error: Authentication failed**
Check `Xray_Client_Id` and `Xray_Client_Secret` in `test.properties`

### **Error: No tests found in folder**
- Verify `Xray_Export_FolderPath` is correct
- Check that tests exist in that folder in Xray
- Run the importer and check the log for available folder paths

### **Feature file has syntax errors**
The importer cleans Jira comments, but you may need to manually fix some steps

---

##  Support

For questions or issues, contact the automation team.

---

**Last Updated:** May 18, 2026


