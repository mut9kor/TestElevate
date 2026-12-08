package pageobjects.pagesweb;

import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import com.bosch.automation.testdataproperties.PropertyNames;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.testng.Assert;
import org.testng.ITestContext;

import java.io.File;
import java.io.FilenameFilter;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class DataAnalysis extends DriverActions {

    ITestContext context;
    WebDriver driver;
    ExtentTest logger;

    public DataAnalysis(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver,logger);
        this.driver=driver;
        this.logger=logger;
        this.context = context;
        columnNames = new ColumnNames();
        propertyNames = new PropertyNames();
    }


    By bySensorDropdownLocator = By.id("sensors-autocomplete");
    By byListItemsLocator = By.xpath("//ul[@role='listbox']/li");
    By byChartLegendsLocator = By.cssSelector(".highcharts-legend");
    By byDataAnalysisChartLegendsLocator = By.cssSelector(".highcharts-legend-item");
    By byChartContextMenuLocator = By.xpath("//*[name()='title' and contains(text(),'Chart context menu')]/parent::*[name()='g']");
    By byChartMenuLocator = By.xpath("//ul[@class='highcharts-menu']");
    By settingsIconLocator = By.cssSelector("div.css-1wyl47h > svg");
    By chartScrollContainerLocator = By.cssSelector(".css-undi61");
    By byDrawChartButtonLocator = By.xpath("//button[text()='Draw chart']");


    public void validateChartLegendIsVisible() {
        hardWait(10000);
        //scrollContainerDownUntilElementAppears(chartScrollContainerLocator,byDataAnalysisChartLegendsLocator,2,200);
        verifyResult(findElementReturnBoolean(byDataAnalysisChartLegendsLocator,30,"Chart Legends"),"Legend for Chart Displayed");
    }

    public void validateSettingsIconVisible() {
        scrollElementIntoViewWeb(settingsIconLocator,30);
        WebElement icon = findElementReturnElement(settingsIconLocator,40,"Setting Icon");
        verifyResult(icon.isDisplayed(), "Settings icon is visible on the page.");
    }

    public void clickDrawChartButton(){
        hardWait(2000);
        var buttonState = findElementGetAttribute(byDrawChartButtonLocator,"disabled");
        if(buttonState==null){
            click(byDrawChartButtonLocator,"Draw chart",30);
        }else{
            Assert.fail("Button Draw chart is disabled");
        }
    }



}
