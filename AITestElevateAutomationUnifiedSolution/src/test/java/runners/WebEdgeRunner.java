package runners;

import io.cucumber.testng.AbstractTestNGCucumberTests;
import io.cucumber.testng.CucumberOptions;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Optional;
import org.testng.annotations.Parameters;

/**
 * Runs @AdminPortal web scenarios in Edge.
 * Browser is injected from CrossBrowserSuite.xml via @Parameters("browser").
 */
@CucumberOptions(
        features = "src/test/resources/features/web",
        glue     = {"stepdefinitions"},
        plugin   = {
                "pretty",
                "html:target/cucumber-reports/web-edge.html",
                "json:target/cucumber-reports/web-edge.json",
                "com.aventstack.extentreports.cucumber.adapter.ExtentCucumberAdapter:"
        },
        tags = "@AdminPortal"
)
public class WebEdgeRunner extends AbstractTestNGCucumberTests {


    @BeforeClass
    @Parameters({"browser"})
    public void setBrowser(@Optional("edge") String browser) {
        RunnerContext.BROWSER.set(browser);
    }

    @Override
    @DataProvider(parallel = true)
    public Object[][] scenarios() {
        return super.scenarios();
    }
}
