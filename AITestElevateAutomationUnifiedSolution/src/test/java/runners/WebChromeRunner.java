package runners;

import io.cucumber.testng.AbstractTestNGCucumberTests;
import io.cucumber.testng.CucumberOptions;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Optional;
import org.testng.annotations.Parameters;

/**
 * Runs @AdminPortal web scenarios in Chrome.
 * Browser is injected from CrossBrowserSuite.xml via @Parameters("browser").
 */
@CucumberOptions(
        features = "src/test/resources/features/web",
        glue     = {"stepdefinitions"},
        plugin   = {
                "pretty",
                "html:target/cucumber-reports/web-chrome.html",
                "json:target/cucumber-reports/web-chrome.json",
                "com.aventstack.extentreports.cucumber.adapter.ExtentCucumberAdapter:"
        },
        tags = "@Bosch"
)
public class WebChromeRunner extends AbstractTestNGCucumberTests {


    @BeforeClass
    @Parameters({"browser"})
    public void setBrowser(@Optional("chrome") String browser) {
        RunnerContext.BROWSER.set(browser);
    }

    @Override
    @DataProvider(parallel = true)
    public Object[][] scenarios() {
        return super.scenarios();
    }
}
