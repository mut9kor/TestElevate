package com.bosch.automation.selfhealing.engine;

import com.bosch.automation.selfhealing.HealCandidateValidator;
import com.bosch.automation.selfhealing.HealIntent;
import com.bosch.automation.selfhealing.model.DomElement;
import com.bosch.automation.selfhealing.model.LocatorInfo;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class LocalRepairEngine implements RepairEngine {

    private static final Logger log =
            LoggerFactory.getLogger(LocalRepairEngine.class);

    /** Minimum score before a candidate is even considered. */
    private static final int MIN_CONFIDENCE = 40;

    /** Noise words that must never be the *only* reason a candidate matched. */
    private static final Set<String> STOP_WORDS = Set.of(
            "the", "and", "for", "with", "box", "txt", "value", "text",
            "element", "control", "section", "page", "edit", "enter", "select");

    @Override
    public By repair(WebDriver driver,
                     LocatorInfo locatorInfo,
                     String elementName,
                     List<DomElement> snapshot) {

        return repair(driver, locatorInfo, elementName, snapshot, HealIntent.FIND);
    }

    @Override
    public By repair(WebDriver driver,
                     LocatorInfo locatorInfo,
                     String elementName,
                     List<DomElement> snapshot,
                     HealIntent intent) {

        if (snapshot == null || snapshot.isEmpty())
            return null;

        if (elementName == null || elementName.isBlank())
            return null;

        HealIntent effectiveIntent = intent == null ? HealIntent.FIND : intent;

        String searchTerm = elementName
                .replaceAll("(?i)(button|icon|tab|link|field|input)$", "")
                .trim()
                .toLowerCase();



        List<String> tokens =
                Arrays.stream(searchTerm.split("[\\s_\\-]+"))
                        .map(String::trim)
                        .filter(s -> s.length() > 2)
                        .filter(s -> !STOP_WORDS.contains(s))
                        .distinct()
                        .collect(Collectors.toList());

        if (tokens.isEmpty()) {
            log.info("No significant tokens in element name '{}'. Skipping repair.", elementName);
            return null;
        }

        String lowerName = elementName.toLowerCase();

        boolean expectButton = lowerName.contains("button");

        // The intent is authoritative: if the step is typing text, the replacement
        // MUST be an editable field — regardless of how the element is named.
        boolean expectInput =
                effectiveIntent.requiresEditable()
                        || lowerName.contains("input")
                        || lowerName.contains("field")
                        || lowerName.contains("textbox")
                        || looksLikeInputLocator(locatorInfo);

        boolean expectLink = lowerName.contains("link");

        boolean expectIcon = lowerName.contains("icon");

        // When the element name has several significant tokens ("Post Code"), a
        // candidate matching only one of them ("entry-product-code") is almost
        // always a different control. Demand full coverage in that case.
        int requiredTokenCoverage = tokens.size() > 1 ? tokens.size() : 1;

        DomElement bestMatch = null;
        int bestScore = 0;
        int bestCoverage = 0;

        for (DomElement el : snapshot) {

            //------------------------------------------
            // Visibility
            //------------------------------------------

            if (!el.isVisible())
                continue;

            //------------------------------------------
            // Ignore junk tags
            //------------------------------------------

            String tag = safe(el.getTag());

            if (tag.equals("script")
                    || tag.equals("style")
                    || tag.equals("meta")
                    || tag.equals("link"))
                continue;

            //------------------------------------------
            // Element type filtering
            //------------------------------------------

            if (expectButton) {

                boolean isButton =
                        tag.equals("button")
                                || safe(el.getRole()).equals("button")
                                || ("input".equals(tag)
                                && ("button".equals(safe(el.getType()))
                                || "submit".equals(safe(el.getType()))));

                if (!isButton)
                    continue;
            }

            if (expectInput && !isTypableCandidate(el, effectiveIntent)) {
                continue;
            }

            if (expectLink) {

                boolean isLink =
                        tag.equals("a")
                                || safe(el.getRole()).equals("link");

                if (!isLink)
                    continue;
            }

            //------------------------------------------
            // Begin scoring (and track WHICH tokens matched)
            //------------------------------------------

            int score = 0;
            Set<String> matchedTokens = new LinkedHashSet<>();

            for (String token : tokens) {

                int tokenScore = 0;

                if (safe(el.getText()).contains(token))
                    tokenScore += 25;

                if (safe(el.getAria()).contains(token))
                    tokenScore += 35;

                if (safe(el.getTestId()).contains(token))
                    tokenScore += 40;

                if (safe(el.getPlaceholder()).contains(token))
                    tokenScore += 20;

                if (safe(el.getName()).contains(token))
                    tokenScore += 15;

                if (safe(el.getId()).contains(token))
                    tokenScore += 20;

                if (safe(el.getClasses()).contains(token))
                    tokenScore += 10;

                if (tokenScore > 0) {
                    matchedTokens.add(token);
                    score += tokenScore;
                }
            }

            //------------------------------------------
            // Token-coverage gate — this is what prevents
            // "Post Code" -> [data-testid='entry-product-code']
            //------------------------------------------

            if (matchedTokens.size() < requiredTokenCoverage) {
                log.debug("  Skipping candidate (tag={}, testId={}) — matched only {}/{} name tokens {}.",
                        tag, el.getTestId(), matchedTokens.size(), requiredTokenCoverage, matchedTokens);
                continue;
            }

            //------------------------------------------
            // Exact matches
            //------------------------------------------

            if (safe(el.getText()).equals(searchTerm))
                score += 40;

            if (safe(el.getAria()).equals(searchTerm))
                score += 50;

            if (safe(el.getPlaceholder()).equals(searchTerm))
                score += 40;

            //------------------------------------------
            // Stable attribute bonus
            //------------------------------------------

            if (score > 0) {

                if (!safe(el.getTestId()).isBlank())
                    score += 5;

                if (!safe(el.getId()).isBlank())
                    score += 3;

                if (!safe(el.getAria()).isBlank())
                    score += 3;
            }

            //------------------------------------------
            // Preferred control bonus
            //------------------------------------------

            if (expectButton &&
                    ("button".equals(tag)
                            || "button".equals(safe(el.getRole()))))
                score += 10;

            if (expectInput &&
                    ("input".equals(tag)
                            || "textarea".equals(tag)
                            || "select".equals(tag)))
                score += 10;

            if (expectLink &&
                    ("a".equals(tag)
                            || "link".equals(safe(el.getRole()))))
                score += 10;

            if (expectIcon &&
                    safe(el.getClasses()).contains("icon"))
                score += 10;

            //------------------------------------------
            // Debug
            //------------------------------------------

            log.info(
                    "Score={} Coverage={}/{} Tag={} Text={} TestId={} Aria={}",
                    score,
                    matchedTokens.size(),
                    tokens.size(),
                    tag,
                    el.getText(),
                    el.getTestId(),
                    el.getAria());

            //------------------------------------------
            // Winner — prefer better token coverage first, then score
            //------------------------------------------

            if (matchedTokens.size() > bestCoverage
                    || (matchedTokens.size() == bestCoverage && score > bestScore)) {

                bestScore = score;
                bestCoverage = matchedTokens.size();
                bestMatch = el;
            }
        }

        if (bestMatch == null) {

            log.info("No repair candidate found that covers all name tokens {} for '{}'.",
                    tokens, elementName);
            return null;
        }

        log.info(
                "Best Match -> score={} coverage={}/{} tag={} text={} testId={}",
                bestScore,
                bestCoverage,
                tokens.size(),
                bestMatch.getTag(),
                bestMatch.getText(),
                bestMatch.getTestId());

        if (bestScore < MIN_CONFIDENCE) {

            log.info("Confidence too low ({} < {}). Skipping repair.", bestScore, MIN_CONFIDENCE);
            return null;
        }

        //------------------------------------------
        // Build locator (try every stable strategy, not just the first one)
        //------------------------------------------

        List<By> candidates = createStableLocators(bestMatch);

        if (candidates.isEmpty()) {
            log.info("Could not build a stable locator for the best match. Skipping repair.");
            return null;
        }

        //------------------------------------------
        // Validate locator — it must resolve to exactly ONE visible element that
        // actually supports the attempted interaction. A candidate that cannot be
        // used is NOT a repair; returning it only produces a bogus "HEALED" log
        // followed by 'element not interactable' and a failed step.
        //------------------------------------------

        for (By candidate : candidates) {
            try {
                WebElement usable =
                        HealCandidateValidator.resolveUsableElement(driver, candidate, effectiveIntent);

                if (usable == null) {
                    continue;
                }

                log.info("Repair successful using {}", candidate);
                return candidate;

            } catch (Exception ex) {
                log.warn("Locator validation failed for {}: {}", candidate, ex.getMessage());
            }
        }

        log.info("All generated candidates were rejected by validation for '{}' (intent={}).",
                elementName, effectiveIntent);
        return null;
    }

    /**
     * True when the ORIGINAL failed locator was clearly targeting a form field —
     * e.g. {@code //input[contains(@placeholder,'postal code')...]}. The healed
     * element must then also be a form field.
     */
    private boolean looksLikeInputLocator(LocatorInfo info) {
        if (info == null) return false;

        String xpath = safe(info.getXpath());
        String css = safe(info.getCssSelector());

        if (!safe(info.getPlaceholder()).isBlank()) return true;

        return xpath.contains("//input")
                || xpath.contains("//textarea")
                || xpath.contains("@placeholder")
                || css.startsWith("input")
                || css.startsWith("textarea")
                || css.contains("[placeholder");
    }

    /** Structural check on the snapshot element: can text actually be typed into it? */
    private boolean isTypableCandidate(DomElement el, HealIntent intent) {

        String tag = safe(el.getTag());
        String type = safe(el.getType());
        String role = safe(el.getRole());

        boolean fieldTag =
                tag.equals("input")
                        || tag.equals("textarea")
                        || tag.equals("select");

        boolean textRole = role.equals("textbox") || role.equals("searchbox");

        if (!fieldTag && !textRole) return false;

        if (intent != null && intent.requiresEditable()) {
            // select / hidden / button-like inputs cannot accept sendKeys text
            if (tag.equals("select")) return false;
            if (tag.equals("input")) {
                return !(type.equals("hidden")
                        || type.equals("submit")
                        || type.equals("button")
                        || type.equals("reset")
                        || type.equals("image")
                        || type.equals("checkbox")
                        || type.equals("radio")
                        || type.equals("file"));
            }
        }

        return true;
    }

    private List<By> createStableLocators(DomElement el) {

        List<By> locators = new ArrayList<>();

        if (!safe(el.getTestId()).isBlank())
            locators.add(By.cssSelector("[data-testid='" + el.getTestId() + "']"));

        if (!safe(el.getId()).isBlank())
            locators.add(By.id(el.getId()));

        if (!safe(el.getAria()).isBlank())
            locators.add(By.cssSelector("[aria-label='" + el.getAria() + "']"));

        if (!safe(el.getPlaceholder()).isBlank())
            locators.add(By.cssSelector("[placeholder='" + el.getPlaceholder() + "']"));

        if (!safe(el.getName()).isBlank())
            locators.add(By.name(el.getName()));

        if (!safe(el.getText()).isBlank()
                && el.getText().length() < 40)
            locators.add(By.xpath("//"
                    + el.getTag()
                    + "[normalize-space(.)='"
                    + el.getText()
                    + "']"));

        return locators;
    }

    private String safe(String value) {

        return value == null
                ? ""
                : value.toLowerCase().trim();
    }
}