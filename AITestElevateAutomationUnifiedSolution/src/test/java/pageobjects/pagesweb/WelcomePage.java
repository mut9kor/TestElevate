package pageobjects.pagesweb;


import com.aventstack.extentreports.ExtentTest;
import com.bosch.automation.testbase.DriverActions;
import com.bosch.automation.testdataproperties.ColumnNames;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.testng.ITestContext;

public class WelcomePage extends DriverActions {
    ITestContext context;

    public WelcomePage(WebDriver driver, ExtentTest logger, ITestContext context) {
        super(driver, logger);
        this.context = context;
        columnNames = new ColumnNames();
    }

    // <editor-fold desc="Declarations">
    By byGoUseEmailAndPassword = By.xpath("//*[@id='zocial-mtu-go']");
// </editor-fold>

    // <editor-fold desc="CommonMethods">

    public void clickGoUseEmailAndPassword(){
        click(byGoUseEmailAndPassword,"GoUseEmailAndPassword",30);
    }
// </editor-fold>
}
