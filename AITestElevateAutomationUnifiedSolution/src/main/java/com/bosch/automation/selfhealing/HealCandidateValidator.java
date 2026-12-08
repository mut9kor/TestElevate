package com.bosch.automation.selfhealing;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Validates a healed candidate locator <b>before</b> it is accepted, logged,
 * cached or written back to source.
 *
 * <p>Previously a candidate was accepted purely because {@code findElements()}
 * returned it. That allowed non-interactable elements (labels, hidden inputs,
 * disabled controls) to be reported as "HEALED" even though the subsequent
 * action always blew up with {@code element not interactable} — leaving the
 * test to fail against the original locator.</p>
 */
public final class HealCandidateValidator {

    private static final Logger log =
            LoggerFactory.getLogger(HealCandidateValidator.class);

    /** Input types that can never receive free text via sendKeys. */
    private static final List<String> NON_TEXT_INPUT_TYPES = List.of(
            "hidden", "submit", "button", "reset", "image",
            "checkbox", "radio", "file", "range", "color");

    private HealCandidateValidator() {
    }

    /**
     * @return the single usable element behind {@code candidate} for the given
     *         intent, or {@code null} if the candidate must be rejected.
     */
    public static WebElement resolveUsableElement(WebDriver driver, By candidate, HealIntent intent) {
        if (driver == null || candidate == null) return null;

        List<WebElement> found;
        try {
            found = driver.findElements(candidate);
        } catch (Exception e) {
            log.debug("  ✗ Candidate {} rejected — invalid locator: {}", candidate, e.getMessage());
            return null;
        }

        if (found.isEmpty()) {
            log.debug("  ✗ Candidate {} rejected — matched 0 elements.", candidate);
            return null;
        }

        List<WebElement> visible = found.stream()
                .filter(HealCandidateValidator::isDisplayedQuietly)
                .collect(Collectors.toList());

        if (visible.isEmpty()) {
            log.info("  ✗ Candidate {} rejected — matched {} element(s) but none are visible.",
                    candidate, found.size());
            return null;
        }
        if (visible.size() > 1) {
            log.info("  ✗ Candidate {} rejected — ambiguous ({} visible matches).",
                    candidate, visible.size());
            return null;
        }

        WebElement element = visible.get(0);

        if (!isEnabledQuietly(element)) {
            log.info("  ✗ Candidate {} rejected — element is disabled.", candidate);
            return null;
        }

        HealIntent effective = intent == null ? HealIntent.FIND : intent;

        if (effective.requiresEditable() && !isEditable(driver, element)) {
            log.info("  ✗ Candidate {} rejected — not a typable field (tag={}, type={}). "
                            + "Healing a text input to a non-editable element would fail with "
                            + "'element not interactable'.",
                    candidate, tagOf(element), attr(element, "type"));
            return null;
        }

        if (effective.requiresClickable() && !isInteractable(driver, element)) {
            log.info("  ✗ Candidate {} rejected — element is not interactable (zero-size/covered/pointer-events:none).",
                    candidate);
            return null;
        }

        return element;
    }

    /** Convenience boolean form. */
    public static boolean isUsable(WebDriver driver, By candidate, HealIntent intent) {
        return resolveUsableElement(driver, candidate, intent) != null;
    }

    /** True if text can actually be typed into this element. */
    public static boolean isEditable(WebDriver driver, WebElement element) {
        String tag = tagOf(element);

        if ("textarea".equals(tag)) return !isReadOnly(element);

        if ("input".equals(tag)) {
            String type = attr(element, "type");
            if (type == null || type.isBlank()) type = "text"; // HTML default
            if (NON_TEXT_INPUT_TYPES.contains(type.toLowerCase())) return false;
            return !isReadOnly(element);
        }

        // contenteditable hosts (rich text editors, some design-system inputs)
        String contentEditable = attr(element, "contenteditable");
        if (contentEditable != null && !"false".equalsIgnoreCase(contentEditable)) return true;

        String role = attr(element, "role");
        if (role != null && ("textbox".equalsIgnoreCase(role) || "searchbox".equalsIgnoreCase(role))) {
            return !isReadOnly(element);
        }

        return false;
    }

    private static boolean isReadOnly(WebElement element) {
        String readOnly = attr(element, "readonly");
        if (readOnly != null && !"false".equalsIgnoreCase(readOnly)) return true;
        String ariaReadOnly = attr(element, "aria-readonly");
        return ariaReadOnly != null && "true".equalsIgnoreCase(ariaReadOnly);
    }

    /** Geometry/CSS level interactability check — catches zero-size and pointer-events:none nodes. */
    private static boolean isInteractable(WebDriver driver, WebElement element) {
        try {
            if (!(driver instanceof JavascriptExecutor)) return true;
            Object result = ((JavascriptExecutor) driver).executeScript(
                    "const el = arguments[0];"
                            + "const r = el.getBoundingClientRect();"
                            + "if (r.width === 0 || r.height === 0) return false;"
                            + "const s = window.getComputedStyle(el);"
                            + "if (s.visibility === 'hidden' || s.display === 'none') return false;"
                            + "if (s.pointerEvents === 'none') return false;"
                            + "return true;",
                    element);
            return !(Boolean.FALSE.equals(result));
        } catch (Exception e) {
            return true; // can't determine — don't reject on a technicality
        }
    }

    private static boolean isDisplayedQuietly(WebElement element) {
        try {
            return element.isDisplayed();
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isEnabledQuietly(WebElement element) {
        try {
            if (!element.isEnabled()) return false;
            String ariaDisabled = attr(element, "aria-disabled");
            return ariaDisabled == null || !"true".equalsIgnoreCase(ariaDisabled);
        } catch (Exception e) {
            return false;
        }
    }

    public static String tagOf(WebElement element) {
        try {
            String tag = element.getTagName();
            return tag == null ? "" : tag.toLowerCase().trim();
        } catch (Exception e) {
            return "";
        }
    }

    private static String attr(WebElement element, String name) {
        try {
            return element.getAttribute(name);
        } catch (Exception e) {
            return null;
        }
    }
}

