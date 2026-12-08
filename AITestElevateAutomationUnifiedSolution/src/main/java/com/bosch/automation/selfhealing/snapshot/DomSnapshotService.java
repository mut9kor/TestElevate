package com.bosch.automation.selfhealing.snapshot;

import com.bosch.automation.selfhealing.model.DomElement;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DomSnapshotService {
    private static final Logger log =
            LoggerFactory.getLogger(DomSnapshotService.class);


    private static final String SNAPSHOT_SCRIPT =
            "return JSON.stringify([...document.querySelectorAll(" +
                    "'button," +
                    "a[href]," +
                    "input," +
                    "textarea," +
                    "select," +
                    "[role=\"button\"]," +
                    "[role=\"link\"]," +
                    "[role=\"textbox\"]," +
                    "[role=\"checkbox\"]," +
                    "[role=\"radio\"]," +
                    "[role=\"tab\"]," +
                    "[data-testid]," +
                    "[id]," +
                    "[aria-label]," +
                    "[placeholder]," +
                    "[name]'" +
                    ")]" +
                    ".filter(el => el.offsetWidth > 0 && el.offsetHeight > 0)" +
                    ".slice(0,300)" +
                    ".map(el => {" +
                    "try {" +
                    "return {" +
                    "tag: String(el.tagName || '').toLowerCase()," +
                    "id: el.id || ''," +
                    "testId: el.getAttribute('data-testid') || ''," +
                    "aria: el.getAttribute('aria-label') || ''," +
                    "role: el.getAttribute('role') || ''," +
                    "text: String(el.textContent || '').trim().substring(0,50)," +
                    "placeholder: el.getAttribute('placeholder') || ''," +
                    "name: el.getAttribute('name') || ''," +
                    "classes: String(el.getAttribute('class') || '').substring(0,80)," +
                    "type: el.getAttribute('type') || ''," +
                    "href: el.getAttribute('href') || ''," +
                    "visible: true" +
                    "};" +
                    "} catch(e) {" +
                    "return null;" +
                    "}" +
                    "})" +
                    ".filter(el => el !== null)" +
                    ")";
    private static final String SNAPSHOT_JSON_SCRIPT =
            "return JSON.stringify([...document.querySelectorAll(" +
                    "'[data-testid],[id],[aria-label],[role],[placeholder],[name]," +
                    "button,input,a,h1,h2,h3,h4,h5,h6,label,select,textarea'" +
                    ")].filter(el => el.offsetWidth > 0 && el.offsetHeight > 0).slice(0,150).map(el => ({" +
                    "tag: el.tagName.toLowerCase()," +
                    "id: el.id || ''," +
                    "testId: el.getAttribute('data-testid') || ''," +
                    "aria: el.getAttribute('aria-label') || ''," +
                    "role: el.getAttribute('role') || ''," +
                    "text: (el.textContent || '').trim().substring(0,30)," +
                    "placeholder: el.getAttribute('placeholder') || ''" +
                    "})))";
    public String captureJson(WebDriver driver) {

        try {

            return (String) ((JavascriptExecutor) driver).executeScript(SNAPSHOT_JSON_SCRIPT);

        } catch (Exception e) {

            return "[]";
        }
    }

    public List<DomElement> capture(WebDriver driver) {
        try {
            String json = (String) ((JavascriptExecutor) driver)
                    .executeScript(SNAPSHOT_SCRIPT);
            System.out.println("DomSnapshotService Loaded From : "
                    + DomSnapshotService.class
                    .getProtectionDomain()
                    .getCodeSource()
                    .getLocation());
            log.info("Length : " + (json == null ? 0 : json.length()));

            List<DomElement> list = parseDomElements(json);

            System.out.println("List Size = " + list.size());

            if (!list.isEmpty()) {
                System.out.println("First Element = "
                        + list.get(0).getTag()
                        + " "
                        + list.get(0).getText());
            }

            return list;
        } catch (Exception e) {
            log.error("DomSnapshotService failed", e);
            e.printStackTrace();
            return Collections.emptyList();
        }
    }


    private static List<DomElement> parseDomElements(String json) {
        List<DomElement> elements = new ArrayList<>();
        if (json == null || json.isEmpty()) return elements;

        try {
            // Simple JSON array parsing without external library
            org.json.JSONArray arr = new org.json.JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject obj = arr.getJSONObject(i);
                DomElement el = new DomElement();
                el.setTag(obj.optString("tag", ""));
                el.setId(obj.optString("id", ""));
                el.setTestId(obj.optString("testId", ""));
                el.setAria(obj.optString("aria", ""));
                el.setRole(obj.optString("role", ""));
                el.setText(obj.optString("text", ""));
                el.setPlaceholder(obj.optString("placeholder", ""));
                el.setName(obj.optString("name", ""));
                el.setClasses(obj.optString("classes", ""));
                el.setType(obj.optString("type", ""));
                el.setVisible(obj.optBoolean("visible", false));
                elements.add(el);
            }
        } catch (Exception e) {
            e.printStackTrace();
            log.warn("Failed to parse DOM elements JSON: {}", e.getMessage());
        }
        return elements;
    }

}


