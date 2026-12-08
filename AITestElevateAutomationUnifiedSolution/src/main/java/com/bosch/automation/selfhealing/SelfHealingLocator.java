package com.bosch.automation.selfhealing;

import com.aventstack.extentreports.ExtentTest;
import com.aventstack.extentreports.Status;
import com.bosch.automation.manager.RepairManager;
import com.bosch.automation.selfhealing.engine.LocalRepairEngine;
import com.bosch.automation.selfhealing.engine.RepairEngine;
import com.bosch.automation.selfhealing.logger.HealingLogger;
import com.bosch.automation.selfhealing.mcp.McpRepairAgent;
import com.bosch.automation.selfhealing.model.DomElement;
import com.bosch.automation.selfhealing.model.LocatorInfo;
import com.bosch.automation.selfhealing.parser.LocatorParser;
import com.bosch.automation.selfhealing.snapshot.DomSnapshotService;
import com.bosch.automation.utilities.ApplicationProperties;import org.openqa.selenium.*;
import org.slf4j.Logger;import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;import java.util.regex.Pattern;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.charset.StandardCharsets;
import java.io.IOException;

import static com.bosch.automation.selfhealing.parser.LocatorParser.parseLocator;

/**

 Self-Healing Locator Repair Agent.



 When a locator fails, this agent:



 Extracts identifiable attributes from the failed locator (data-testid, id, aria-label, text)



 Captures a focused accessibility snapshot from the live DOM (selected DOM, not full page)



 Generates fallback locators in priority order



 Validates each fallback finds exactly 1 element



 Returns the healed locator or null if healing fails



 Architecture:

 Test → DriverActions → Locator fails → SelfHealingLocator.tryHeal() → healed By → retry*/
public class SelfHealingLocator {

    private static final Logger log =
            LoggerFactory.getLogger(SelfHealingLocator.class);

    private static final LocatorParser locatorParser =
            new LocatorParser();

    private static final DomSnapshotService snapshotService =
            new DomSnapshotService();

    private static final RepairManager repairManager =
            new RepairManager();

    public static final Map<By, By> healedLocatorCache =
            new ConcurrentHashMap<>();

    // Priority order for fallback strategies
    private static final String[] LOCATOR_STRATEGIES = {
            "data-testid", "id", "aria-label", "role+name", "text", "placeholder", "name"
    };

    /**
     * Attempts to heal a failed locator by analyzing the live DOM.
     *
     * @param driver       The WebDriver instance (authenticated, on the failed page)
     * @param failedLocator The By locator that failed
     * @param elementName  Human-readable description of the element
     * @return A healed By locator, or null if healing failed
     */
    public static By tryHeal(WebDriver driver, By failedLocator, String elementName, ExtentTest logger) {
        return tryHeal(driver, failedLocator, elementName, logger, HealIntent.FIND);
    }

    /**
     * Intent-aware healing.
     *
     * <p>A candidate is only accepted — logged, cached and auto-fixed into source —
     * once it has been proven usable for the attempted interaction. Accepting a
     * candidate that merely <i>exists</i> is what produced heals like
     * {@code Post Code -> [data-testid='entry-product-code']}: reported as
     * "✅ HEALED", then immediately unusable ({@code element not interactable}),
     * leaving the step to fail against the original locator.</p>
     */
    public static By tryHeal(WebDriver driver, By failedLocator, String elementName, ExtentTest logger, HealIntent intent) {
        final HealIntent effectiveIntent = intent == null ? HealIntent.FIND : intent;
        try {
            logger.info("⚡ Self-healing triggered for: element name "+ elementName +" failed locator"+failedLocator);
            log.info("⚡ Self-healing triggered for: {} [{}] intent={}", elementName, failedLocator, effectiveIntent);
            // NEW: For page/header verification steps (elementName ends with "page"),
            // a failure is much more often caused by a slow/incomplete navigation than
            // a genuinely broken locator. Give the real navigation a brief extra chance
            // before healing — this avoids ever healing against the wrong page at all.
            if (isPageVerificationElement(elementName)) {
                if (waitForLikelyPageMatch(driver, elementName, 5)) {
                    // Page caught up — retry original locator once; if it now succeeds,
                    // there's nothing to heal (caller's own visibility check will pass next time).
                    if (!driver.findElements(failedLocator).isEmpty()) {
                        log.info("  ℹ Page matched keyword for '{}' after short wait — skipping healing, likely a transient timing issue.", elementName);
                        return null;
                    }
                }
            }
            // Step 1: Parse the failed locator to understand what we're looking for
            LocatorInfo failedInfo = locatorParser.parse(failedLocator);

            log.info("  Parsed failed locator: {}", failedInfo);

            log.info("Before snapshot capture");

            // Step 2: Capture focused accessibility snapshot from the live DOM
            List<DomElement> snapshot =
                    snapshotService.capture(driver);
            log.info("  Captured {} accessible elements from DOM", snapshot.size());
            log.info("After snapshot capture");
           log.info("Captured {} accessible elements from DOM", snapshot.size());

            // Step 3: Generate fallback locators based on element name + failed locator context
            List<By> fallbacks = generateFallbacks(failedInfo, elementName);
            log.info("  Generated {} fallback locators", fallbacks.size());

            // Step 4: Try each fallback — it must resolve to exactly one element that
            // is genuinely usable for the attempted interaction, not merely present.
            for (By fallback : fallbacks) {
                try {
                    if (!HealCandidateValidator.isUsable(driver, fallback, effectiveIntent)) {
                        continue;
                    }
                    // Skip no-op "heals" where the fallback is identical to the locator that
                    // was passed in (e.g. a previously-healed locator failed transiently and
                    // re-discovered itself). Logging this as a fix candidate is misleading —
                    // there's nothing to actually change.
                    if (fallback.toString().equals(failedLocator.toString())) {
                        log.info("  ℹ Fallback matches original locator {} — transient failure, not a real heal. Skipping log.", failedLocator);
                        return fallback;
                    }
                    healedLocatorCache.put(failedLocator, fallback);
                    log.info("  ✅ HEALED: {} → {}", failedLocator, fallback);
                    // If auto-fix is enabled, attempt to apply the healed locator back to source
                    HealingLogger.logHealing(logger, failedLocator, fallback, elementName, driver.getCurrentUrl());
                    attemptAutoFix(failedLocator, fallback,elementName,logger);
                    return fallback;
                } catch (Exception e) {
                    // This fallback didn't work, try next
                }
            }

            // Step 5: Try AI-based repair using DOM context matching
            By healed =
                    repairManager.repair(
                            driver,
                            failedInfo,
                            elementName,
                            snapshot,
                            effectiveIntent);
            if (healed != null) {
                if (healed.toString().equals(failedLocator.toString())) {
                    log.info("  ℹ Context-based repair matches original locator {} — transient failure, not a real heal. Skipping log.", failedLocator);
                    return healed;
                }
                if (!HealCandidateValidator.isUsable(driver, healed, effectiveIntent)) {
                    log.warn("  ✗ Rejecting context-based candidate {} for '{}' — it is not usable for intent {}. "
                                    + "Not logging or persisting it as a heal.",
                            healed, elementName, effectiveIntent);
                    healed = null;
                } else {
                    healedLocatorCache.put(failedLocator, healed);
                    log.info("  ✅ HEALED (context-based): {} → {}", failedLocator, healed);
                    HealingLogger.logHealing(logger, failedLocator, healed, elementName, driver.getCurrentUrl());
                    // If auto-fix is enabled, attempt to apply the healed locator back to source
                    attemptAutoFix(failedLocator, healed,elementName,logger);
                    return healed;
                }
            }
            // Step 6: Try MCP Repair Agent as last resort (if enabled in properties)
            if (isMcpEnabled()) {
                log.info("  Attempting MCP repair (last resort)...");
                // The MCP agent takes its own a11y snapshot (from the attached browser), so the
                // extra full-DOM JSON capture previously done here was pure overhead.
                By mcpHealed = McpRepairAgent.tryMcpRepair(driver, failedLocator, elementName, null);
                if (mcpHealed != null) {
                    if (mcpHealed.toString().equals(failedLocator.toString())) {
                        log.info("  ℹ MCP repair matches original locator {} — transient failure, not a real heal. Skipping log.", failedLocator);
                        return mcpHealed;
                    }
                    if (!HealCandidateValidator.isUsable(driver, mcpHealed, effectiveIntent)) {
                        log.warn("  ✗ Rejecting MCP candidate {} for '{}' — it is not usable for intent {}.",
                                mcpHealed, elementName, effectiveIntent);
                    } else {
                        healedLocatorCache.put(failedLocator, mcpHealed);
                        log.info("  ✅ HEALED (MCP): {} → {}", failedLocator, mcpHealed);
                        HealingLogger.logHealing(logger, failedLocator, mcpHealed, elementName, driver.getCurrentUrl());
                        attemptAutoFix(failedLocator, mcpHealed, elementName, logger);
                        return mcpHealed;
                    }
                }
            }

            log.warn("  ❌ Self-healing FAILED for: {} [{}]", elementName, failedLocator);
            return null;

        } catch (Exception e) {
            log.error("  Self-healing error: {}", e.getMessage());
            return null;
        }
    }

    public static By getResolvedLocator(By locator) {

        return healedLocatorCache.getOrDefault(locator, locator);

    }

    /**
     * Rolls back a heal that could not actually be used (e.g. the retry threw
     * {@code element not interactable}).
     *
     * <p>Without this, a bad candidate stays in {@link #healedLocatorCache} and
     * {@link #getResolvedLocator(By)} keeps handing it back for the rest of the
     * run, so every later call silently targets the wrong element.</p>
     *
     * @return the rejected locator, or {@code null} if nothing was cached.
     */
    public static By rejectHeal(By failedLocator, String elementName, String reason, ExtentTest logger) {
        if (failedLocator == null) return null;

        By rejected = healedLocatorCache.remove(failedLocator);
        if (rejected == null) return null;

        log.warn("  ↩ HEAL REJECTED for '{}': {} → {} could not be used ({}). "
                        + "Removed from the healed-locator cache; original locator restored.",
                elementName, failedLocator, rejected, reason);

        if (logger != null) {
            try {
                logger.log(Status.WARNING,
                        "<span style='color:#C62828;font-weight:bold;'>↩ HEAL REJECTED</span><br/>"
                                + "<b>Element:</b> " + elementName + "<br/>"
                                + "<b>Proposed:</b> <code>" + rejected + "</code><br/>"
                                + "<b>Reason:</b> " + reason);
            } catch (Exception ignored) {
                // reporting must never break the test flow
            }
        }
        return rejected;
    }

    private static boolean isMcpEnabled() {
        try {
            ApplicationProperties props = new ApplicationProperties();
            String enabled = props.readProperty("Enable_MCP_Repair");
            return "true".equalsIgnoreCase(enabled);
        } catch (Exception e) {
            return false;
        }
    }



    /**
     * Generates fallback By locators based on the failed locator's parsed attributes
     * and the human-readable element name.
     */
    private static List<By> generateFallbacks(LocatorInfo info, String elementName) {
        List<By> fallbacks = new ArrayList<>();

        // Strategy 1: data-testid (most stable)
        if (!info.getDataTestId().isEmpty()) {
            fallbacks.add(By.cssSelector("[data-testid='" + info.getDataTestId() + "']"));
            fallbacks.add(By.xpath("//*[@data-testid='" + info.getDataTestId() + "']"));
        }

        // Strategy 2: id
        if (!info.getId().isEmpty()) {
            fallbacks.add(By.id(info.getId()));
            fallbacks.add(By.cssSelector("#" + info.getId()));
        }

        // Strategy 3: aria-label
        if (!info.getAriaLabel().isEmpty()) {
            fallbacks.add(By.cssSelector("[aria-label='" + info.getAriaLabel() + "']"));
            fallbacks.add(By.xpath("//*[@aria-label='" + info.getAriaLabel() + "']"));
        }

        // Strategy 4: Text-based (from element name)
        if (elementName != null && !elementName.isEmpty()) {
            String cleanName = elementName.replaceAll("\\s*(Button|Icon|Tab|Link|Input|Field)$", "").trim();
            if (!cleanName.isEmpty()) {
                // Quote-safe XPath literal: names like "Men's" used to produce invalid XPath
                String lit = com.bosch.automation.selfhealing.analysis.AriaXPath.literal(cleanName);
                // Exact text match
                fallbacks.add(By.xpath("//*[normalize-space(text())=" + lit + "]"));
                // Contains text
                fallbacks.add(By.xpath("//*[contains(normalize-space(text())," + lit + ")]"));
                // Button with text
                fallbacks.add(By.xpath("//button[normalize-space(.)=" + lit + "]"));
                // Role button with name
                fallbacks.add(By.xpath("//*[@role='button'][contains(.," + lit + ")]"));
                // aria-label from element name (CSS-escaped quotes)
                String cssName = cleanName.replace("\\", "\\\\").replace("'", "\\'");
                fallbacks.add(By.cssSelector("[aria-label='" + cssName + "']"));
                fallbacks.add(By.cssSelector("[aria-label*='" + cssName + "']"));
            }
        }

        // Strategy 5: placeholder
        if (!info.getPlaceholder().isEmpty()) {
            fallbacks.add(By.cssSelector("[placeholder='" + info.getPlaceholder() + "']"));
            fallbacks.add(By.xpath("//input[@placeholder='" + info.getPlaceholder() + "']"));
        }

        // Strategy 6: If CSS selector, try xpath equivalent and vice versa
        if (!info.getCssSelector().isEmpty()) {
            // Try converting simple CSS to xpath
            String xpathEquiv = cssToXpathSimple(info.getCssSelector());
            if (xpathEquiv != null) {
                fallbacks.add(By.xpath(xpathEquiv));
            }
        }

        // Strategy 7: contains-based variations of data-testid
        if (!info.getDataTestId().isEmpty()) {
            fallbacks.add(By.cssSelector("[data-testid*='" + info.getDataTestId() + "']"));
            // Try partial match on key part of testid
            String[] parts = info.getDataTestId().split("-");
            if (parts.length > 1) {
                String keyPart = parts[parts.length - 1]; // e.g., "btn" from "homepage-edit-btn"
                String secondPart = parts.length > 2 ? parts[parts.length - 2] : parts[0];
                fallbacks.add(By.cssSelector("[data-testid*='" + secondPart + "-" + keyPart + "']"));
            }
        }

        return fallbacks;
    }

    /**
     * Generates the most stable By locator for a DOM element, preferring stable attributes.
     */
    private static By generateLocatorForElement(DomElement el) {
        if (!el.getTestId().isEmpty()) {
            return By.cssSelector("[data-testid='" + el.getTestId() + "']");
        }
        if (!el.getId().isEmpty()) {
            return By.id(el.getId());
        }
        if (!el.getAria().isEmpty()) {
            return By.cssSelector("[aria-label='" + el.getAria() + "']");
        }
        if (!el.getText().isEmpty() && el.getText().length() < 40) {
            return By.xpath("//" + el.getTag() + "[normalize-space(text())='" + el.getText() + "']");
        }
        if (!el.getPlaceholder().isEmpty()) {
            return By.cssSelector("[placeholder='" + el.getPlaceholder() + "']");
        }
        return null;
    }

// ==================== MCP Integration ====================

    /**
     * Checks if LLM repair is enabled via test.properties (Enable_LLM_Repair=true).
     */
    private static boolean isLlmEnabled() {
        try {
            ApplicationProperties props = new ApplicationProperties();
            String enabled = props.readProperty("Enable_LLM_Repair");
            return "true".equalsIgnoreCase(enabled);
        } catch (Exception e) {
            return false;
        }
    }



// ==================== Locator Parsing ====================




    private static final Pattern CSS_ATTR = Pattern.compile("\\[([\\w-]+)=['\"]([^'\"]+)['\"]\\]");

    private static String cssToXpathSimple(String css) {
        // Convert simple CSS like [data-testid='x'] to //*[@data-testid='x']
        Matcher m = CSS_ATTR.matcher(css);
        if (m.find()) {
            return "//*[@" + m.group(1) + "='" + m.group(2) + "']";
        }
        return null;
    }

    // ==================== AUTO-FIX (write healed locator back to source) ====================
    public static void attemptAutoFix(By failedLocator, By healedLocator,String elementName,ExtentTest logger) {
        try {
            ApplicationProperties props = new ApplicationProperties();
            String enabled = props.readProperty("Auto_Fix_Locator");
            if (!"true".equalsIgnoreCase(enabled)) {
                log.debug("Auto_Fix_Locator not enabled (value='{}') — skipping auto-fix.", enabled);
                return;
            }
            if (isPageVerificationElement(elementName)) {
                log.warn("  ⚠ Skipping permanent auto-fix for page-verification element '{}' — heal is session-only (too risky to persist; likely navigation-timing related, not a stable locator change).", elementName);
                if (logger != null) {
                    logger.log(Status.WARNING, "⚡ AUTO-FIX SKIPPED (page-verification, session-only): " + elementName);
                }
                return;
            }
            String failedInner = extractInnerLocator(failedLocator.toString());
            if (failedInner == null || failedInner.isBlank()) {
                log.warn("Auto-fix skipped: could not extract inner expression from failed locator '{}'.", failedLocator);
                return;
            }

            // Resolve against the actual project root, not the JVM's current working
            // directory (which can differ, e.g. when Maven Surefire forks a subprocess),
            // so relative "src/..." paths always point at the real project files.
            Path projectRoot = resolveProjectRoot();

            // Restrict auto-fix to project page objects only for safety.
            // Page objects in this project live under src/test/java (verified),
            // but src/main/java is also checked in case of a different project layout.
            List<Path> searchRoots = Arrays.asList(
                    projectRoot.resolve("src/test/java/stepdefinitions")
                    //projectRoot.resolve("src/test/java/pageobjects/pagesweb")
                    //change to below path in pagesweb instead of defination
//                    projectRoot.resolve("src/test/java/pageobjects/pagesweb")
                   // projectRoot.resolve("src/main/java/pageobjects/pagesweb")
            );

            boolean[] applied = {false};

            for (Path root : searchRoots) {
                if (applied[0]) break;
                if (!Files.exists(root)) {
                    log.debug("Auto-fix search root does not exist, skipping: {}", root);
                    continue;
                }
                try (var pathStream = Files.walk(root)) {
                    pathStream
                            .filter(p -> p.toString().endsWith(".java"))
                            .forEach(p -> {
                                if (applied[0]) return; // already applied elsewhere, don't touch more files
                                try {
                                    String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                                    if (!content.contains(failedInner)) return;

                                    int idx = content.indexOf(failedInner);
                                    int lineStart = content.lastIndexOf('\n', idx) + 1;
                                    int lineEnd = content.indexOf('\n', idx);
                                    if (lineEnd == -1) lineEnd = content.length();
                                    String line = content.substring(lineStart, lineEnd);

                                    if (!line.contains("By.")) return;

                                    // Skip lines that are already commented out or already a HEALED marker
                                    String trimmedLine = line.trim();
                                    if (trimmedLine.startsWith("//")) return;

                                    int byPos = line.indexOf("By.");
                                    int semicolonPos = line.indexOf(';', byPos);
                                    if (semicolonPos == -1) semicolonPos = line.length();

                                    String prefix = line.substring(0, byPos);
                                    String suffix = line.substring(semicolonPos); // include semicolon and any trailing comment

                                    String healedByExpr = toJavaByExpression(healedLocator);
                                    String newLine = prefix + healedByExpr + suffix;

                                    String indent = leadingWhitespace(line);
                                    String commentedOld = indent + "// HEALED-OLD: " + line.trim();
                                    // Use only the line's leading whitespace for the marker comment's
                                    // indentation — NOT the full field-declaration prefix (which
                                    // includes "= " and would otherwise produce invalid Java like
                                    // "private final By x = // comment" with no assignment/semicolon).
                                    String healedComment = indent + "// HEALED: auto-replaced by SelfHealingLocator on " + new Date();

                                    String newContent = content.substring(0, lineStart)
                                            + commentedOld + "\n"
                                            + healedComment + "\n"
                                            + newLine + content.substring(lineEnd);

                                    Files.write(p, newContent.getBytes(StandardCharsets.UTF_8));
                                    applied[0] = true;
                                    log.info("   AUTO-FIX applied — updated locator in file: {}", p);
                                    String html = String.format(
                                            "<span style='color:#FF8C00;font-weight:bold;'>⚡ AUTO-FIX applied</span><br/>"
                                                    + "<b>Failed:</b> <code>%s</code><br/>" +
                                                    "<b>Healed:</b> <code>%s</code><br/>" +
                                                    "<b>Page:</b> %s",
                                             failedLocator.toString(), healedLocator.toString(), p
                                    );
                                  //logger.info("AUTO-FIX applied — updated locator in file: {}"+ p+"Actual locator"+failedLocator+" Updated loacator"+ healedLocator);
                                    logger.log(Status.WARNING,html);
                                } catch (Exception e) {
                                    log.warn("Auto-fix could not update file {}: {}", p, e.getMessage());
                                    logger.info("Auto-fix could not update file {}: {}"+ p+"Exception"+ e.getMessage());
                                }
                            });
                } catch (IOException e) {
                    log.warn("Auto-fix could not walk directory {}: {}", root, e.getMessage());
                    logger.info("Auto-fix could not walk directory {}: {}"+ root+"Exception"+ e.getMessage());
                }
            }

            if (!applied[0]) {
                log.warn("  ⚠ Auto-fix enabled but no matching locator declaration was found under: {}", searchRoots);
                logger.info("Auto-fix enabled but no matching locator declaration was found under: {}"+ searchRoots);
            }
        } catch (Exception e) {
            log.warn("Auto-fix failed", e);
        }
    }

    /**
     * Resolves the project root directory so relative "src/..." paths used by
     * auto-fix are correct regardless of the JVM's current working directory.
     * Walks up from user.dir looking for a pom.xml; falls back to user.dir itself.
     */
    private static Path resolveProjectRoot() {
        Path dir = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        Path candidate = dir;
        for (int i = 0; i < 5 && candidate != null; i++) {
            if (Files.exists(candidate.resolve("pom.xml"))) {
                return candidate;
            }
            candidate = candidate.getParent();
        }
        return dir;
    }

    private static String extractInnerLocator(String byToString) {
        if (byToString == null) return "";
        if (byToString.startsWith("By.xpath:")) return byToString.substring("By.xpath:".length()).trim();
        if (byToString.startsWith("By.cssSelector:")) return byToString.substring("By.cssSelector:".length()).trim();
        if (byToString.startsWith("By.id:")) return byToString.substring("By.id:".length()).trim();
        if (byToString.startsWith("By.name:")) return byToString.substring("By.name:".length()).trim();
        return byToString;
    }

    /**
     * Returns the leading whitespace (indentation) of a line, used to keep
     * inserted comment lines aligned with the original code's indentation
     * without accidentally reusing part of the Java statement itself.
     */
    private static String leadingWhitespace(String line) {
        int i = 0;
        while (i < line.length() && Character.isWhitespace(line.charAt(i))) {
            i++;
        }
        return line.substring(0, i);
    }

    private static String toJavaByExpression(By locator) {
        String s = locator.toString();
        if (s.startsWith("By.xpath:")) {
            String xpath = s.substring("By.xpath:".length()).trim();
            String esc = xpath.replace("\\", "\\\\").replace("\"", "\\\"");
            return "By.xpath(\"" + esc + "\")";
        }
        if (s.startsWith("By.cssSelector:")) {
            String sel = s.substring("By.cssSelector:".length()).trim();
            String esc = sel.replace("\\", "\\\\").replace("\"", "\\\"");
            return "By.cssSelector(\"" + esc + "\")";
        }
        if (s.startsWith("By.id:")) {
            String id = s.substring("By.id:".length()).trim();
            String esc = id.replace("\\", "\\\\").replace("\"", "\\\"");
            return "By.id(\"" + esc + "\")";
        }
        if (s.startsWith("By.name:")) {
            String name = s.substring("By.name:".length()).trim();
            String esc = name.replace("\\", "\\\\").replace("\"", "\\\"");
            return "By.name(\"" + esc + "\")";
        }
        // fallback: use xpath with entire string
        String esc = s.replace("\\", "\\\\").replace("\"", "\\\"");
        return "By.xpath(\"" + esc + "\")";
    }

    /** True if this elementName represents a page/header-level verification (e.g. "Shipping Information page"). */
    private static boolean isPageVerificationElement(String elementName) {
        return elementName != null && elementName.toLowerCase().trim().endsWith("page");
    }

    /**
     * Best-effort check that the current URL plausibly matches the page being verified,
     * derived from the elementName's significant keyword(s) (e.g. "shipping", "payment").
     * Used to detect "healed on the wrong page" scenarios like navigation not completing.
     */
    private static boolean waitForLikelyPageMatch(WebDriver driver, String elementName, int timeoutSeconds) {
        String keyword = elementName.toLowerCase()
                .replaceAll("(?i)\\binformation\\b", "")
                .replaceAll("(?i)\\bpage\\b", "")
                .trim()
                .split("\\s+")[0]; // e.g. "shipping", "payment", "delivery"
        if (keyword.isEmpty()) return false;

        long deadline = System.currentTimeMillis() + timeoutSeconds * 1000L;
        while (System.currentTimeMillis() < deadline) {
            String url = driver.getCurrentUrl();
            if (url != null && url.toLowerCase().contains(keyword)) {
                return true;
            }
            try { Thread.sleep(500); } catch (InterruptedException ignored) {}
        }
        return false;
    }

// ==================== DOM Parsing ====================



// ==================== Data Classes ====================

//    static class LocatorInfo {
//        String cssSelector = "";
//        String xpath = "";
//        String id = "";
//        String dataTestId = "";
//        String ariaLabel = "";
//        String placeholder = "";
//        String text = "";
//
//        @Override
//        public String toString() {
//            StringBuilder sb = new StringBuilder("{");
//            if (!id.isEmpty()) sb.append("id=").append(id).append(", ");
//            if (!dataTestId.isEmpty()) sb.append("testId=").append(dataTestId).append(", ");
//            if (!ariaLabel.isEmpty()) sb.append("aria=").append(ariaLabel).append(", ");
//            if (!text.isEmpty()) sb.append("text=").append(text).append(", ");
//            if (!placeholder.isEmpty()) sb.append("placeholder=").append(placeholder).append(", ");
//            sb.append("}");
//            return sb.toString();
//        }
//    }

//    static class DomElement {
//        String tag = "";
//        String id = "";
//        String testId = "";
//        String aria = "";
//        String role = "";
//        String text = "";
//        String placeholder = "";
//        String name = "";
//        String classes = "";
//        String type = "";
//        boolean visible = false;
//    }
    }