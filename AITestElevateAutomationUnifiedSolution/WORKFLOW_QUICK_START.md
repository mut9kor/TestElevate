#  Xray Workflow - Quick Start Guide

## ✅ What You Need to Know

This workflow automatically:
1. **Pulls test cases** from Xray Cloud (based on folder path)
2. **Creates step definition files** (one per feature file)
3. **Generates test data JSON** (for all @QTM-XXXX tags)

---

##  How to Run (Choose One)

### **Easiest: Double-Click**
```
 run-xray-workflow.bat
```

### **Command Line:**
```powershell
.\run-xray-workflow.bat
```

### **IntelliJ:**
```
Right-click: XrayWorkflowOrchestrator.java → Run
```

---

## ⚙️ Configuration

Edit `src/main/resources/test.properties`:

```properties
Xray_Project_Key = QTM
Xray_Export_FolderPath = /UX overhaul/Home page and Widgets/Home page
Xray_Export_FolderName = Home_page
Xray_Client_Id = <your_id>
Xray_Client_Secret = <your_secret>
```

---

##  Output Files

| Input | Output |
|-------|--------|
| Xray folder → | `features/web/Home_page.feature` |
| Feature file → | `stepdefinitions/Home_pageSteps.java` |
| @QTM tags → | `TestData/*/testdata.json` |

**Naming:** `Home_page.feature` creates `Home_pageSteps.java`

---

##  After Running

1. **Review features**: `src/test/resources/features/web/`
2. **Implement steps**: `src/test/java/stepdefinitions/Home_pageSteps.java`
   - Parameters use `ScenarioContext.getTestData().get(paramName)`
   - Parameter names match values in testdata.json
3. **Fill test data**: `src/main/resources/TestData/TestEnvironment/testdata.json`
   - Set `"App": "Web"` and `"WebApp": "GoUI"` or `"Admin"`
4. **Run tests**: `mvn test -DsuiteXmlFile=BDDWebSuite.xml`

---

##  Follows Project Skill Guide

The generated code follows `SKILL_StepDef_TestData_Guide.md`:
- ✅ Parameter names = JSON keys
- ✅ Uses `ScenarioContext.getTestData()`
- ✅ Test data format with `App` and `WebApp` fields
- ✅ One step definition file per feature file

---

##  Pro Tips

- ✅ **Safe to re-run** - Only adds new tests/steps/data
- ✅ **Incremental** - Preserves existing implementations
- ✅ **One file per feature** - Better organization
- ✅ **Auto-detects parameters** - Quoted strings become method params

---

##  Need Help?

See full documentation: `XRAY_WORKFLOW_README.md`

