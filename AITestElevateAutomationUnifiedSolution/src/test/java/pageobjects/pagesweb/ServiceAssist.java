package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.*;
import org.testng.ITestContext;

public class ServiceAssist extends DriverActions {

    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public ServiceAssist(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }
    By byListBoxLocator = By.xpath("//ul[@role='listbox']");
    By byProductSpecInfoHeaderLocator = By.xpath("//h1");
    By byErrorPatternRightPaneHeaderLocator = By.xpath("(//h1)[2]");
    By byAlarmNumberLocator = By.xpath("//label[text()='Initially selected alarm']/following-sibling::div//input");
    By byDescriptionHeaderLocator = By.xpath("//section[@id='troubleshootPanel']//h3");
    By byDescriptionTextLocator = By.xpath("//section[@id='troubleshootPanel']//p");
    By byH5HeaderLocator = By.xpath("(//h5)[2]");
    By byFocusPageHomeButtonLocator = By.xpath("//button[@id='home-btn']");
    By byLeftPaneHeaderLocator = By.xpath("//h6");
    By byFeedbackQuestionLocator = By.xpath("//div[@class='QuestionText BorderColor']");
    By byFeedbackNextButtonLocator = By.xpath("//input[@id='NextButton']");
    By byFeedbackStarQuestionLocator = By.xpath("(//label[@class='QuestionText BorderColor'])[1]");
    By byStarRatingInputLocator = By.xpath("//input[@id='QID2~1~result']");
    By byStarRatingStarsLocator = By.xpath("//div[@id='QID2~1~track']");
    By byFeedbackFrameLocator = By.xpath("//iframe[@title='MSA Feedback']");
    By byAdditionalFeedbackLocator = By.xpath("(//label[@class='QuestionText BorderColor'])[2]");
    By byAdditionalFeedbackTextLocator = By.xpath("//textarea[@id='QR~QID3']");
    By byFeedbackThankYouLocator = By.xpath("//div[@id='EndOfSurvey']");
    By byFeedbackCloseButtonLocator = By.xpath("//button[@aria-label='Close']");
    By bySummaryPanelHeaderLocator = By.xpath("//section[@id='summary-header']/h5");
    By bySummaryPanelTitleLocator = By.xpath("//section[@class='css-s1cmap']/h5");
    By bySummaryPanelQuestionLocator = By.xpath("(//section[@class='css-s1cmap']/section)[last()]/p");
    By bySummaryPanelQuestionAndResponseLocator = By.xpath("(//section[@class='css-s1cmap']/section)[last()-1]/p");
    By bySummaryPanelCloseButtonLocator = By.xpath("(//button[@id='open-in-new-tab-btn'])[4]");
//    By byGridLocator = By.xpath("(//table)[2]");
    By byProductFilterCollapseIconLocator = By.id("collapse-icon");


    public void selectValueForProductFilter(String dropdownLabelText, String valueToSelect){
        By dropdownLocator = By.xpath("//div/*[text()='" + dropdownLabelText + "']/following-sibling::div");
        click(dropdownLocator,dropdownLabelText,30);
        waitForElementToBeVisible(byListBoxLocator,30,dropdownLabelText);
        By valueLocator = By.xpath("//ul/li[text()='" + valueToSelect + "'] | //ul/li//*[text()='" + valueToSelect + "']");
        click(valueLocator,valueToSelect,30);
        hardWait(2000);
    }
    public void selectCylinderVersion(String cylinderVersion){
        By byCylinderVersion = By.xpath("(//label)[5]/following-sibling::div");
        click(byCylinderVersion,"Cylinder Version",30);
        By valueLocator = By.xpath("//ul/li[text()='" + cylinderVersion + "']");
        hardWait(2000);
        click(valueLocator,cylinderVersion,30);
        hardWait(2000);
    }

    public void selectProductFilter(String signal,String project, String variant, String cylinderVersion){
        selectValueForProductFilter(columnNames.SignalSource,signal);
        selectValueForProductFilter(columnNames.ProjectType,project);
        selectValueForProductFilter(columnNames.VariantApplication,variant);
        selectCylinderVersion(cylinderVersion);
    }
    public void validateHeader(String expectedHeader){
        hardWait(3000);
        //String actualHeader = findElementGetText(byProductSpecInfoHeaderLocator);
        verifyResult(findElementGetText(byProductSpecInfoHeaderLocator,context).equals(expectedHeader),"Header validated successfully. Actual : "+ findElementGetText(byProductSpecInfoHeaderLocator,context)+" & Expected : "+ expectedHeader);
    }

    public void validateErrorPatternHeader(String expectedHeader){
        hardWait(3000);
        String actualHeader = findElementGetText(byErrorPatternRightPaneHeaderLocator,context);
        verifyResult(actualHeader.equals(expectedHeader),"Header validated successfully. Actual : "+ actualHeader+" & Expected : "+ expectedHeader);
    }


    public void validateLeftPaneHeader(String expectedHeader) {
        hardWait(1000);
        waitForElementToBeVisible(byLeftPaneHeaderLocator,30,"HeaderLocator");
        verifyResult(findElementGetText(byLeftPaneHeaderLocator,context).equals(expectedHeader),"Header validated successfully. Actual : "+ findElementGetText(byLeftPaneHeaderLocator,context)+" & Expected : "+ expectedHeader);
    }

    public void selectAlarmByID(String columnName, String expectedText) {
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        int columnIndex = commonValidationsWeb.getColumnIndex(columnName);
        By byRow = By.xpath("//td[" + columnIndex + "][text()='" + expectedText + "' or .//*[text()='" + expectedText + "']]");
        click(byRow,expectedText,40);
        hardWait(3000);
    }


    public void validateAlarmSelected(String alarmNumber){
        String selectedAlarmNumber = findElementGetAttribute(byAlarmNumberLocator,"value");
        verifyResult(selectedAlarmNumber.equals(alarmNumber),"Alarm number matched, Actual : "+selectedAlarmNumber+" , Expected : "+alarmNumber);
    }

    public void validateAlarmDescription(String descHeader, String descriptionText){
        scrollElementIntoViewWeb(byDescriptionHeaderLocator,30);
        String descHeaderText = findElementGetText(byDescriptionHeaderLocator,context);
        String descText = findElementGetText(byDescriptionTextLocator,context);

        verifyResult(descHeaderText.equals(descHeader),"Header Validated, Actual : "+descHeaderText+" Expected : "+descHeader);
        verifyResult(descText.equals(descriptionText),"Description Validated, Actual : "+descText+" Expected : "+descriptionText);

    }

    public void validateFocusPageHeader(String expectedHeader){
        hardWait(2000);
        waitForElementToBeVisible(byH5HeaderLocator,30,"HeaderLocator");
        verifyResult(findElementGetText(byH5HeaderLocator,context).equals(expectedHeader),"Header validated successfully. Actual : "+ findElementGetText(byH5HeaderLocator,context)+" & Expected : "+ expectedHeader);
    }

    public void clickFurtherLinksFromLeftPane(String linkText){
        By byLink = By.xpath("//a[text()='"+linkText+"']");
        click(byLink,linkText,30);
        hardWait(2000);
    }

    public void clickFocusPageHomeButton(){
        click(byFocusPageHomeButtonLocator,"Home Button",30);
    }

//    public void validateFeedbackInitialPageAndRespond(String questionText,String response){
//        hardWait(3000);
//        switchToFrame(byFeedbackFrameLocator,"MSA Feedback");
//        waitForElementToBeVisible(byFeedbackQuestionLocator,30,"Feedback initial page question");
//        verifyResult(findElementGetText(byFeedbackQuestionLocator,context).equals(questionText),"Feedback Initial Question Text validated!. Actual : "+ findElementGetText(byFeedbackQuestionLocator,context)+" & Expected : "+ questionText);
//        By byFeedbackResponse = By.xpath("//label/span[text()='"+response+"']");
//        click(byFeedbackResponse,response,30);
//        hardWait(1000);
//        click(byFeedbackNextButtonLocator,"Next Button",30);
//        switchToDefaultContent();
//    }

    public void validateFeedbackStarRatingAndRespond(String questionText,String starRating){
        switchToFrame(byFeedbackFrameLocator,"MSA Feedback");
        waitForElementToBeVisible(byFeedbackStarQuestionLocator,30,"Feedback star rating page question");
        verifyResult(findElementGetText(byFeedbackStarQuestionLocator,context).equals(questionText),"Feedback Star rating Question Text validated!. Actual : "+ findElementGetText(byFeedbackStarQuestionLocator,context)+" & Expected : "+ questionText);
        enterText(byStarRatingInputLocator,starRating,30,true);
        hardWait(3000);
        verifyResult(findElementGetAttribute(byStarRatingStarsLocator,"aria-valuenow").equals(starRating),"Stars selected for star rating : "+starRating);
        switchToDefaultContent();
    }

//    public void validateAdditionalFeedbackAndRespond(String questionText,String additionalFeedback){
//        switchToFrame(byFeedbackFrameLocator,"MSA Feedback");
//        waitForElementToBeVisible(byAdditionalFeedbackLocator,30,"Additional Feedback Text");
//        verifyResult(findElementGetText(byAdditionalFeedbackLocator,context).equals(questionText),"Additional Feedback Text validated!. Actual : "+ findElementGetText(byAdditionalFeedbackLocator,context)+" & Expected : "+ questionText);
//        enterText(byAdditionalFeedbackTextLocator,additionalFeedback,10,"Additional Feedback");
//        hardWait(1000);
//        click(byFeedbackNextButtonLocator,"Next Button",30);
//        switchToDefaultContent();
//    }
//
//    public void validateFeedbackThankYouMessageAndClose(String message){
//        switchToFrame(byFeedbackFrameLocator,"MSA Feedback");
//        waitForElementToBeVisible(byFeedbackThankYouLocator,30,"Feedback Thank you message");
//        verifyResult(findElementGetText(byFeedbackThankYouLocator,context).equals(message),"Feedback Thank you Text validated!. Actual : "+ findElementGetText(byFeedbackThankYouLocator,context)+" & Expected : "+ message);
//        switchToDefaultContent();
//        click(byFeedbackCloseButtonLocator,"Feedback popup close button",30);
//    }

    public void selectFurtherAlarm(String furtherAlarm){
        By byFurtherAlarmLocator = By.xpath("//span[text()='"+furtherAlarm+"']/span");
        click(byFurtherAlarmLocator,furtherAlarm,30);
    }

    public void validateSummaryPanelHeaderAndTitle(String header,String panelTitle){
        hardWait(2000);
        verifyResult(findElementGetText(bySummaryPanelHeaderLocator,context).equals(header),"Summary Panel Header Validated, Header : "+header);
        verifyResult(findElementGetText(bySummaryPanelTitleLocator,context).equals(panelTitle),"Summary Panel Title Validated, Header : "+panelTitle);
    }

    public void validateSummaryPanelQuestion(String summaryPanelLatestQuestion){
        hardWait(3000);
        waitForElementToBeVisible(bySummaryPanelQuestionLocator,30,"Summary panel question");
        String panelQuestion = findElementGetText(bySummaryPanelQuestionLocator,context);
        verifyResult(panelQuestion.equals(summaryPanelLatestQuestion),"Summary panel question along with response validated, Actual : "+panelQuestion);
    }

    public void validateSummaryPanelQuestionAndResponse(String summaryPanelLatestQuestion){
        hardWait(3000);
        waitForElementToBeVisible(bySummaryPanelQuestionAndResponseLocator,30,"Summary panel question with response");
        String panelQuestionWithResponse = findElementGetText(bySummaryPanelQuestionAndResponseLocator,context);
        verifyResult(panelQuestionWithResponse.equals(summaryPanelLatestQuestion),"Summary panel question along with response validated, Actual : "+panelQuestionWithResponse);
    }

    public void goToStepFromSummaryPanel(String step){
        By byStepLocator = By.xpath("//p[contains(normalize-space(.), '"+step+"')]/following-sibling::button");
        click(byStepLocator,"Go to Step",30);
    }

    public void closeSummaryPanel(){
        click(bySummaryPanelCloseButtonLocator,"Summary Panel close",30);
        hardWait(1000);
    }

    public void clickButton(String buttonName){
        By byButtonLocator = By.xpath("//button[text()='" + buttonName + "']");
        click(byButtonLocator,buttonName,30);
        hardWait(2000);
    }

    public void validateTableValues(int alarmNumber,String columnName, String value){
        CommonValidationsWeb commonValidationsWeb = new CommonValidationsWeb(driver, logger, context);
        int alarmColumnIndex = commonValidationsWeb.getColumnIndex("Alarm ID");
        int columnIndex = commonValidationsWeb.getColumnIndex(columnName);
        By byValueLocator=By.xpath("//td[" + alarmColumnIndex + "][text()='" + alarmNumber + "' or .//*[text()='" + alarmNumber + "']]/parent::tr/td[" + columnIndex + "]");
        verifyResult(findElementGetText(byValueLocator,context).equals(value),"Table value for column"+columnName+" is : "+findElementGetText(byValueLocator,context)+" as expected.");
    }

    public void clickFilterCollapseIcon(){
        click(byProductFilterCollapseIconLocator,"Filter collapse icon",30);
    }



}
