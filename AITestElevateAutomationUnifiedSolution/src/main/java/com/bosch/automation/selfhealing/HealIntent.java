package com.bosch.automation.selfhealing;

/**
 * Describes what the test was actually trying to do with the element when its
 * locator failed.
 *
 * <p>Without this hint the repair engine can only guess from the element name,
 * which is how a "Post Code" <b>text input</b> ended up being "healed" to a
 * read-only product-code label ({@code [data-testid='entry-product-code']}):
 * the candidate matched the token "code" and nothing rejected it because the
 * engine never knew the element had to be typable. The resulting
 * {@code sendKeys()} then failed with {@code element not interactable} — a heal
 * that was logged as successful but could never be used.</p>
 */
public enum HealIntent {

    /** The element will be clicked. Candidate must be visible, enabled and clickable. */
    CLICK,

    /** Text will be typed into the element. Candidate must be an editable field. */
    TYPE,

    /** The element is only located/asserted on. Candidate must be present & visible. */
    FIND;

    public boolean requiresEditable() {
        return this == TYPE;
    }

    public boolean requiresClickable() {
        return this == CLICK;
    }
}

