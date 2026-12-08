package com.bosch.automation.selfhealing.analysis;

/**
 * Builds Selenium-compatible XPath 1.0 predicates that approximate Playwright's
 * getByRole / getByLabel / getByPlaceholder / getByText / getByTestId semantics.
 * <p>
 * Every method returns a boolean predicate for the context node, so the caller
 * composes them as {@code //*[PREDICATE]} and can AND them freely without unions.
 * <ul>
 *   <li>exact = true  -&gt; whitespace-normalised equality (Playwright exact: true)</li>
 *   <li>exact = false -&gt; case-insensitive substring (Playwright default)</li>
 * </ul>
 */
public final class AriaXPath {

    private static final String UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijklmnopqrstuvwxyz";

    private AriaXPath() {
    }

    /* ------------------------------------------------------------------ */
    /* roles                                                               */
    /* ------------------------------------------------------------------ */

    /** Predicate matching elements that expose the given ARIA role (explicit or implicit). */
    public static String role(String role) {
        String r = role == null ? "" : role.trim().toLowerCase();
        String explicit = "@role=" + literal(r);
        String implicit;
        switch (r) {
            case "button":
                implicit = "self::button or (self::input and (@type='button' or @type='submit' or @type='reset' or @type='image'))";
                break;
            case "link":
                implicit = "(self::a or self::area) and @href";
                break;
            case "textbox":
                implicit = "self::textarea or (self::input and (not(@type) or @type='text' or @type='email' or @type='tel' or @type='url' or @type='password'))";
                break;
            case "searchbox":
                implicit = "self::input and @type='search'";
                break;
            case "spinbutton":
                implicit = "self::input and @type='number'";
                break;
            case "slider":
                implicit = "self::input and @type='range'";
                break;
            case "checkbox":
                implicit = "self::input and @type='checkbox'";
                break;
            case "radio":
                implicit = "self::input and @type='radio'";
                break;
            case "combobox":
                implicit = "(self::select and not(@multiple) and not(@size > 1)) or (self::input and @list)";
                break;
            case "listbox":
                implicit = "self::select and (@multiple or @size > 1)";
                break;
            case "option":
                implicit = "self::option";
                break;
            case "heading":
                implicit = "self::h1 or self::h2 or self::h3 or self::h4 or self::h5 or self::h6";
                break;
            case "img":
            case "image":
                implicit = "self::img and not(@alt='')";
                break;
            case "list":
                implicit = "self::ul or self::ol";
                break;
            case "listitem":
                implicit = "self::li";
                break;
            case "table":
                implicit = "self::table";
                break;
            case "row":
                implicit = "self::tr";
                break;
            case "cell":
                implicit = "self::td";
                break;
            case "columnheader":
                implicit = "self::th";
                break;
            case "banner":
                implicit = "self::header and not(ancestor::article or ancestor::aside or ancestor::main or ancestor::nav or ancestor::section)";
                break;
            case "contentinfo":
                implicit = "self::footer and not(ancestor::article or ancestor::aside or ancestor::main or ancestor::nav or ancestor::section)";
                break;
            case "navigation":
                implicit = "self::nav";
                break;
            case "main":
                implicit = "self::main";
                break;
            case "form":
                implicit = "self::form";
                break;
            case "dialog":
                implicit = "self::dialog";
                break;
            case "article":
                implicit = "self::article";
                break;
            case "region":
                implicit = "self::section and (@aria-label or @aria-labelledby)";
                break;
            case "paragraph":
                implicit = "self::p";
                break;
            default:
                return explicit;
        }
        return "(" + explicit + " or (" + implicit + "))";
    }

    /* ------------------------------------------------------------------ */
    /* accessible name / label / text                                      */
    /* ------------------------------------------------------------------ */

    /** Accessible-name predicate: text, aria-label, title, value, placeholder, alt, or &lt;label&gt;. */
    public static String accessibleName(String name, boolean exact) {
        String[] sources = {
                "normalize-space(.)",
                "normalize-space(@aria-label)",
                "normalize-space(@title)",
                "normalize-space(@value)",
                "normalize-space(@placeholder)",
                "normalize-space(@alt)",
        };
        StringBuilder sb = new StringBuilder("(");
        for (int i = 0; i < sources.length; i++) {
            if (i > 0) sb.append(" or ");
            sb.append(match(sources[i], name, exact));
        }
        sb.append(" or ").append(labelFor(name, exact));
        sb.append(")");
        return sb.toString();
    }

    /** Form control associated with a &lt;label&gt; (for= or wrapping) or aria-label. */
    public static String label(String text, boolean exact) {
        return "(((self::input or self::select or self::textarea) and " + labelFor(text, exact) + ")"
                + " or " + match("normalize-space(@aria-label)", text, exact) + ")";
    }

    public static String placeholder(String text, boolean exact) {
        return match("normalize-space(@placeholder)", text, exact);
    }

    /** Innermost element whose text matches (mirrors getByText picking the smallest element). */
    public static String text(String text, boolean exact) {
        String self = match("normalize-space(.)", text, exact);
        return "(" + self + " and not(*[" + self + "]))";
    }

    public static String testId(String id) {
        return "@data-testid=" + literal(id);
    }

    private static String labelFor(String text, boolean exact) {
        String labelMatch = match("normalize-space(.)", text, exact);
        return "(@id=//label[" + labelMatch + "]/@for or ancestor::label[" + labelMatch + "])";
    }

    /* ------------------------------------------------------------------ */
    /* primitives                                                          */
    /* ------------------------------------------------------------------ */

    /** exact -&gt; expr = 'x'; otherwise case-insensitive contains. */
    static String match(String expr, String value, boolean exact) {
        String v = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        if (exact) {
            return expr + "=" + literal(v);
        }
        return "contains(translate(" + expr + ", '" + UPPER + "', '" + LOWER + "'), "
                + literal(v.toLowerCase()) + ")";
    }

    /** Quote-safe XPath 1.0 string literal (uses concat() when both quote kinds occur). */
    public static String literal(String s) {
        if (s == null) s = "";
        if (!s.contains("'")) return "'" + s + "'";
        if (!s.contains("\"")) return "\"" + s + "\"";
        StringBuilder sb = new StringBuilder("concat(");
        String[] parts = s.split("'", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(", \"'\", ");
            sb.append("'").append(parts[i]).append("'");
        }
        return sb.append(")").toString();
    }
}

