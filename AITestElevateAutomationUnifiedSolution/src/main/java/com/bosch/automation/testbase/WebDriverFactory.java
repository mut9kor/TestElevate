package com.bosch.automation.testbase;

import io.github.bonigarcia.wdm.WebDriverManager;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.safari.SafariDriver;
import org.openqa.selenium.safari.SafariOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Creates and configures WebDriver instances for supported browsers.
 * Centralises all driver setup so Hooks stays free of Selenium imports.
 */
public class WebDriverFactory {

    private static final Logger log = LoggerFactory.getLogger(WebDriverFactory.class);

    private WebDriverFactory() {}

    /**
     * Creates a WebDriver for the given browser.
     *
     * @param browser    "chrome", "edge", or "safari" (case-insensitive)
     * @param isHeadless whether to run without a visible browser window
     * @return a ready-to-use WebDriver (not yet navigated to any URL)
     */
    public static WebDriver create(String browser, boolean isHeadless) {
        switch (browser.toLowerCase()) {
            case "chrome":
                return createChrome(isHeadless);
            case "safari":
                return createSafari();
            default:
                log.info("Browser '{}' not explicitly matched — defaulting to Edge.", browser);
                return createEdge(isHeadless);
        }
    }

    // ---- private factory methods ----

    private static WebDriver createChrome(boolean isHeadless) {
        WebDriverManager.chromedriver().setup();
        ChromeOptions opts = new ChromeOptions();
        if (isHeadless) {
            opts.addArguments("--headless=new", "--disable-gpu", "--no-sandbox",
                    "--disable-dev-shm-usage", "--window-size=1920,1080");
        } else {
            opts.addArguments("--force-device-scale-factor=1.2");
        }
        return new ChromeDriver(opts);
    }

    private static WebDriver createEdge(boolean isHeadless) {
        // Use the bundled msedgedriver from webresources
        System.setProperty("webdriver.edge.driver", "src/main/resources/webresources/msedgedriver.exe");
        EdgeOptions opts = new EdgeOptions();
        if (isHeadless) {
            opts.addArguments("--headless=new", "--disable-gpu", "--no-sandbox",
                    "--disable-dev-shm-usage", "--window-size=1920,1080");
        } else {
            opts.addArguments("--force-device-scale-factor=1.2");
        }
        return new EdgeDriver(opts);
    }

    private static WebDriver createSafari() {
        WebDriver driver = new SafariDriver(new SafariOptions());
        driver.manage().window().setSize(new org.openqa.selenium.Dimension(1920, 1080));
        return driver;
    }
}

