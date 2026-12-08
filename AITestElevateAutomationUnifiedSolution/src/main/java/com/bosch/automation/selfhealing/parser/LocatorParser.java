package com.bosch.automation.selfhealing.parser;

import com.bosch.automation.selfhealing.model.LocatorInfo;
import org.openqa.selenium.By;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class LocatorParser {
    public LocatorInfo parse(By locator) {

        LocatorInfo info = new LocatorInfo();

        String str = locator.toString();

        // By.cssSelector
        if (str.startsWith("By.cssSelector:")) {

            info.setCssSelector(str.substring("By.cssSelector:".length()).trim());

            info.setDataTestId(extractAttribute(info.getCssSelector(), "data-testid"));
            info.setId(extractAttribute(info.getCssSelector(), "id"));
            info.setAriaLabel(extractAttribute(info.getCssSelector(), "aria-label"));
        }

        // By.xpath
        else if (str.startsWith("By.xpath:")) {

            info.setXpath(str.substring("By.xpath:".length()).trim());

            info.setId(extractXpathAttribute(info.getXpath(), "id"));
            info.setDataTestId(extractXpathAttribute(info.getXpath(), "data-testid"));
            info.setAriaLabel(extractXpathAttribute(info.getXpath(), "aria-label"));
            info.setPlaceholder(extractXpathAttribute(info.getXpath(), "placeholder"));
            info.setText(extractXpathText(info.getXpath()));
        }

        // By.id
        else if (str.startsWith("By.id:")) {

            info.setId(str.substring("By.id:".length()).trim());
        }

        return info;
    }

private static String cssToXpathSimple(String css) {
    // Convert simple CSS like [data-testid='x'] to //*[@data-testid='x']
    Pattern p = Pattern.compile("\\[([\\w-]+)=['\"]([^'\"]+)['\"]\\]");
    Matcher m = p.matcher(css);
    if (m.find()) {
        return "//*[@" + m.group(1) + "='" + m.group(2) + "']";
    }
    return null;
}
    private static String extractAttribute(String css, String attrName) {
        Pattern p = Pattern.compile(attrName + "=['\"]([^'\"]+)['\"]");
        Matcher m = p.matcher(css);
        return m.find() ? m.group(1) : "";
    }
    private static String extractXpathAttribute(String xpath, String attrName) {
        Pattern p = Pattern.compile("@" + attrName + "=['\"]([^'\"]+)['\"]");
        Matcher m = p.matcher(xpath);
        return m.find() ? m.group(1) : "";
    }
    private static String extractXpathText(String xpath) {
        // Match text()='...' or contains(text(),'...')
        Pattern p = Pattern.compile("text\\(\\)\\s*[,=]\\s*['\"]([^'\"]+)['\"]");
        Matcher m = p.matcher(xpath);
        return m.find() ? m.group(1) : "";
    }
    /**
     * Parses a By locator into its components for analysis.
     */
    public static LocatorInfo parseLocator(By locator) {
        LocatorInfo info = new LocatorInfo();
        String str = locator.toString();

        // By.cssSelector: [data-testid='homepage-edit-btn']
        if (str.startsWith("By.cssSelector:")) {
            info.setCssSelector(str.substring("By.cssSelector:".length()).trim());
            info.setDataTestId(extractAttribute(info.getCssSelector(), "data-testid"));
            info.setId(extractAttribute(info.getCssSelector(), "id"));
            info.setAriaLabel(extractAttribute(info.getCssSelector(), "aria-label"));
        }
        // By.xpath: //button[@id='kc-login']
        else if (str.startsWith("By.xpath:")) {
            info.setXpath(str.substring("By.xpath:".length()).trim());
            info.setId(extractXpathAttribute(info.getXpath(), "id"));
            info.setDataTestId(extractXpathAttribute(info.getXpath(), "data-testid"));
            info.setAriaLabel(extractXpathAttribute(info.getXpath(), "aria-label"));
            info.setPlaceholder(extractXpathAttribute(info.getXpath(), "placeholder"));
            info.setText(extractXpathText(info.getXpath()));
        }
        // By.id: someId
        else if (str.startsWith("By.id:")) {
            info.setId(str.substring("By.id:".length()).trim());
        }

        return info;
    }

}