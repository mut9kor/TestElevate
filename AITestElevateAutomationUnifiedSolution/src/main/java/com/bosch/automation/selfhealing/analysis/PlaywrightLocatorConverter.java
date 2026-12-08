package com.bosch.automation.selfhealing.analysis;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Converts between the two textual forms of a Playwright locator used by the TS self-healing
 * layer, so the review dashboard can approve Playwright heals without ever producing a Selenium
 * By/XPath expression:
 * <ul>
 *   <li><b>source form</b> - what DriverActions.ts logs as failed/healed
 *       (SelectorSpec.toSourceExpression), e.g.
 *       {@code page.getByRole('banner').getByText('Home', { exact: true }).first()}</li>
 *   <li><b>builder form</b> - what page objects declare (SelectorSpec.toSpecExpression), e.g.
 *       {@code SelectorSpec.text('Home').strict().first().in(SelectorSpec.role('banner'))}</li>
 * </ul>
 * Both are parsed into the same {@link Spec} model; output mirrors SelectorSpec.ts exactly
 * (toSpecExpression / toJSON) - keep the two in sync.
 */
public final class PlaywrightLocatorConverter {

    private PlaywrightLocatorConverter() {
    }

    /* ================================================================== */
    /* model                                                               */
    /* ================================================================== */

    /** Mirrors SelectorSpec.ts (selector part only - identity is handled separately). */
    public static final class Spec {
        public String kind;      // testid | role | label | placeholder | text | css
        public String value;
        public String name;      // role accessible name
        public Boolean exact;    // null = not specified
        public boolean first;
        public Spec within;

        Spec(String kind, String value) {
            this.kind = kind;
            this.value = value;
        }

        /** Playwright getByRole(role, { name, exact: true }) equivalent. */
        public static Spec role(String role, String name, boolean exact) {
            Spec s = new Spec("role", role);
            s.name = name;
            if (exact) s.exact = Boolean.TRUE;
            return s;
        }

        public Spec first() {
            this.first = true;
            return this;
        }

        /**
         * Selenium XPath 1.0 equivalent of this Playwright locator (see {@link AriaXPath}).
         *
         * @throws IllegalArgumentException for css specs (use {@link #toSeleniumByString()})
         */
        public String toXPath() {
            String step;
            boolean isExact = Boolean.TRUE.equals(exact);
            switch (kind) {
                case "testid":
                    step = "*[" + AriaXPath.testId(value) + "]";
                    break;
                case "role":
                    step = name == null
                            ? "*[" + AriaXPath.role(value) + "]"
                            : "*[" + AriaXPath.role(value) + " and " + AriaXPath.accessibleName(name, isExact) + "]";
                    break;
                case "label":
                    step = "*[" + AriaXPath.label(value, isExact) + "]";
                    break;
                case "placeholder":
                    step = "*[" + AriaXPath.placeholder(value, isExact) + "]";
                    break;
                case "text":
                    step = "*[" + AriaXPath.text(value, isExact) + "]";
                    break;
                default:
                    throw new IllegalArgumentException("CSS locator '" + value + "' has no XPath form");
            }
            String path = within == null ? "//" + step : within.toXPath() + "//" + step;
            return first ? "(" + path + ")[1]" : path;
        }

        /**
         * Selenium By.toString() form ("By.xpath: ..." / "By.cssSelector: ...") - the format the
         * Java healing log, PendingFix and LocatorFixApplier already understand.
         */
        public String toSeleniumByString() {
            if ("css".equals(kind) && within == null) {
                return "By.cssSelector: " + value;
            }
            return "By.xpath: " + toXPath();
        }

        /** Same selector, ignoring identity. exact:false is treated like "unspecified". */
        public boolean sameSelector(Spec o) {
            if (o == null) return false;
            return Objects.equals(kind, o.kind)
                    && Objects.equals(value, o.value)
                    && Objects.equals(name, o.name)
                    && Boolean.TRUE.equals(exact) == Boolean.TRUE.equals(o.exact)
                    && first == o.first
                    && (within == null ? o.within == null : within.sameSelector(o.within));
        }

        /** Same output as SelectorSpec.toSpecExpression(). */
        public String toBuilder() {
            String expr;
            switch (kind) {
                case "testid":
                    expr = "SelectorSpec.testId(" + q(value) + ")";
                    break;
                case "role":
                    expr = name == null
                            ? "SelectorSpec.role(" + q(value) + ")"
                            : "SelectorSpec.role(" + q(value) + ", " + q(name) + ")";
                    break;
                case "label":
                    expr = "SelectorSpec.label(" + q(value) + ")";
                    break;
                case "placeholder":
                    expr = "SelectorSpec.placeholder(" + q(value) + ")";
                    break;
                case "text":
                    expr = "SelectorSpec.text(" + q(value) + ")";
                    break;
                case "css":
                default:
                    expr = "SelectorSpec.css(" + q(value) + ")";
                    break;
            }
            if (Boolean.TRUE.equals(exact)) expr += ".strict()";
            if (first) expr += ".first()";
            if (within != null) expr += ".in(" + within.toBuilder() + ")";
            return expr;
        }

        /** Same shape as SelectorSpec.toJSON() (selector fields only). */
        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            o.put("kind", kind);
            o.put("value", value);
            if (name != null) o.put("name", name);
            if (exact != null) o.put("exact", exact.booleanValue());
            if (first) o.put("firstMatch", true);
            if (within != null) o.put("within", within.toJson());
            return o;
        }

        @Override
        public String toString() {
            return toBuilder();
        }
    }

    /** A page-object initializer: selector + the raw ".as(...)" identity call. */
    public static final class BuilderExpression {
        public Spec spec;
        /** Parsed arguments of .as(...): String literals, identifiers (as Ident), Maps ... */
        public List<Object> asArgs;
        /** Offset of the ".as" dot inside the parsed text, -1 if absent. */
        public int asStart = -1;
    }

    /** Bare identifier argument such as the {@code P} page constant. */
    public static final class Ident {
        public final String name;

        Ident(String name) {
            this.name = name;
        }
    }

    /* ================================================================== */
    /* public API                                                          */
    /* ================================================================== */

    /** Parses DriverActions.ts log form: page.getByX(...)[.getByY(...)][.first()]. */
    public static Spec fromSource(String source) {
        if (source == null || source.isBlank()) throw new IllegalArgumentException("empty locator");
        Chain chain = new Parser(source.trim()).parseFullChain();

        int idx = 0;
        List<Call> calls = chain.calls;
        if ("this".equals(chain.root)) {
            if (calls.isEmpty() || !"page".equals(calls.get(0).name) || calls.get(0).args != null) {
                throw new IllegalArgumentException("expected this.page.* : " + source);
            }
            idx = 1;
        } else if (!"page".equals(chain.root)) {
            throw new IllegalArgumentException("not a Playwright page expression: " + source);
        }

        Spec current = null;
        for (; idx < calls.size(); idx++) {
            Call c = calls.get(idx);
            if (c.args == null) throw new IllegalArgumentException("unsupported property ." + c.name);
            Spec next;
            switch (c.name) {
                case "getByTestId":
                    next = new Spec("testid", str(c, 0));
                    break;
                case "getByRole":
                    next = new Spec("role", str(c, 0));
                    Map<String, Object> ro = opts(c, 1);
                    if (ro.containsKey("name")) {
                        Object n = ro.get("name");
                        if (!(n instanceof String)) throw new IllegalArgumentException("regex/non-string role name unsupported");
                        next.name = (String) n;
                    }
                    next.exact = bool(ro.get("exact"));
                    break;
                case "getByLabel":
                    next = new Spec("label", str(c, 0));
                    next.exact = bool(opts(c, 1).get("exact"));
                    break;
                case "getByPlaceholder":
                    next = new Spec("placeholder", str(c, 0));
                    next.exact = bool(opts(c, 1).get("exact"));
                    break;
                case "getByText":
                    next = new Spec("text", str(c, 0));
                    next.exact = bool(opts(c, 1).get("exact"));
                    break;
                case "locator":
                    next = new Spec("css", str(c, 0));
                    break;
                case "first":
                    if (current == null) throw new IllegalArgumentException(".first() without locator");
                    current.first = true;
                    continue;
                default:
                    throw new IllegalArgumentException("unsupported Playwright call ." + c.name + "()");
            }
            next.within = current;
            current = next;
        }
        if (current == null) throw new IllegalArgumentException("no locator call in: " + source);
        return current;
    }

    /** Parses page-object builder form: SelectorSpec.x(...)[.strict()][.first()][.in(...)][.as(...)]. */
    public static BuilderExpression fromBuilder(String builder) {
        if (builder == null || builder.isBlank()) throw new IllegalArgumentException("empty builder");
        Chain chain = new Parser(builder.trim()).parseFullChain();
        return fromBuilderChain(chain);
    }

    /** Convenience: source form -> builder form, e.g. for display in the review report. */
    public static String sourceToBuilder(String source) {
        return fromSource(source).toBuilder();
    }

    /* ================================================================== */
    /* builder chain -> Spec                                               */
    /* ================================================================== */

    private static BuilderExpression fromBuilderChain(Chain chain) {
        if (!"SelectorSpec".equals(chain.root) || chain.calls.isEmpty()) {
            throw new IllegalArgumentException("not a SelectorSpec expression");
        }
        Call factory = chain.calls.get(0);
        if (factory.args == null) throw new IllegalArgumentException("SelectorSpec factory expected");

        Spec spec;
        switch (factory.name) {
            case "testId":
                spec = new Spec("testid", str(factory, 0));
                break;
            case "role":
                spec = new Spec("role", str(factory, 0));
                if (factory.args.size() > 1 && factory.args.get(1) != null) spec.name = str(factory, 1);
                break;
            case "label":
                spec = new Spec("label", str(factory, 0));
                break;
            case "placeholder":
                spec = new Spec("placeholder", str(factory, 0));
                break;
            case "text":
                spec = new Spec("text", str(factory, 0));
                break;
            case "css":
                spec = new Spec("css", str(factory, 0));
                break;
            default:
                throw new IllegalArgumentException("unknown SelectorSpec factory ." + factory.name);
        }

        BuilderExpression result = new BuilderExpression();
        result.spec = spec;

        for (int i = 1; i < chain.calls.size(); i++) {
            Call c = chain.calls.get(i);
            switch (c.name) {
                case "strict":
                    spec.exact = Boolean.TRUE;
                    break;
                case "first":
                    spec.first = true;
                    break;
                case "in":
                    if (c.args == null || c.args.isEmpty() || !(c.args.get(0) instanceof Chain)) {
                        throw new IllegalArgumentException(".in() expects a SelectorSpec");
                    }
                    spec.within = fromBuilderChain((Chain) c.args.get(0)).spec;
                    break;
                case "as":
                    result.asArgs = c.args;
                    result.asStart = c.start;
                    return result; // identity is always last
                default:
                    throw new IllegalArgumentException("unsupported SelectorSpec call ." + c.name);
            }
        }
        return result;
    }

    /* ================================================================== */
    /* helpers                                                             */
    /* ================================================================== */

    private static String str(Call c, int i) {
        if (c.args == null || c.args.size() <= i || !(c.args.get(i) instanceof String)) {
            throw new IllegalArgumentException("." + c.name + "() argument " + i + " must be a string literal");
        }
        return (String) c.args.get(i);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> opts(Call c, int i) {
        if (c.args == null || c.args.size() <= i || c.args.get(i) == null) return new LinkedHashMap<>();
        if (!(c.args.get(i) instanceof Map)) throw new IllegalArgumentException("." + c.name + "() options must be an object");
        return (Map<String, Object>) c.args.get(i);
    }

    private static Boolean bool(Object o) {
        return o instanceof Boolean ? (Boolean) o : null;
    }

    /** Same quoting as SelectorSpec.ts q(): single quotes, escape \ and '. */
    static String q(String value) {
        return "'" + value.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }

    /* ================================================================== */
    /* tiny JS expression parser (call chains, literals, objects)          */
    /* ================================================================== */

    static final class Chain {
        String root;
        List<Call> calls = new ArrayList<>();
    }

    static final class Call {
        String name;
        List<Object> args; // null = property access
        int start;         // offset of the leading '.'
    }

    static final class Parser {
        private final String s;
        private int i;

        Parser(String s) {
            this.s = s;
        }

        Chain parseFullChain() {
            Chain c = parseChain();
            skipWs();
            if (i < s.length() && s.charAt(i) == ';') i++;
            skipWs();
            if (i != s.length()) throw new IllegalArgumentException("unexpected trailing text at " + i + ": " + s.substring(i));
            return c;
        }

        private Chain parseChain() {
            skipWs();
            Chain chain = new Chain();
            chain.root = ident();
            while (true) {
                int save = i;
                skipWs();
                if (i < s.length() && s.charAt(i) == '.') {
                    Call call = new Call();
                    call.start = i;
                    i++;
                    skipWs();
                    call.name = ident();
                    skipWs();
                    if (i < s.length() && s.charAt(i) == '(') {
                        call.args = args();
                    }
                    chain.calls.add(call);
                } else {
                    i = save;
                    return chain;
                }
            }
        }

        private List<Object> args() {
            expect('(');
            List<Object> list = new ArrayList<>();
            skipWs();
            if (peek() == ')') {
                i++;
                return list;
            }
            while (true) {
                list.add(value());
                skipWs();
                char c = peek();
                if (c == ',') {
                    i++;
                    skipWs();
                    if (peek() == ')') { i++; return list; }
                    continue;
                }
                if (c == ')') {
                    i++;
                    return list;
                }
                throw new IllegalArgumentException("expected , or ) at " + i);
            }
        }

        private Object value() {
            skipWs();
            char c = peek();
            if (c == '\'' || c == '"' || c == '`') return string();
            if (c == '{') return object();
            if (c == '/') throw new IllegalArgumentException("regex literals are not supported");
            if (c == '-' || Character.isDigit(c)) return number();
            int save = i;
            String id = ident();
            switch (id) {
                case "true": return Boolean.TRUE;
                case "false": return Boolean.FALSE;
                case "null":
                case "undefined": return null;
                default:
                    i = save;
                    Chain chain = parseChain();
                    return chain.calls.isEmpty() ? new Ident(chain.root) : chain;
            }
        }

        private Map<String, Object> object() {
            expect('{');
            Map<String, Object> map = new LinkedHashMap<>();
            while (true) {
                skipWs();
                if (peek() == '}') {
                    i++;
                    return map;
                }
                char c = peek();
                String key = (c == '\'' || c == '"') ? string() : ident();
                skipWs();
                expect(':');
                map.put(key, value());
                skipWs();
                if (peek() == ',') i++;
            }
        }

        private Double number() {
            int start = i;
            if (peek() == '-') i++;
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
            return Double.valueOf(s.substring(start, i));
        }

        private String string() {
            char quote = s.charAt(i++);
            StringBuilder sb = new StringBuilder();
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == quote) return sb.toString();
                if (quote == '`' && c == '$' && peek() == '{') {
                    throw new IllegalArgumentException("template interpolation is not supported");
                }
                if (c == '\\' && i < s.length()) {
                    char e = s.charAt(i++);
                    switch (e) {
                        case 'n': sb.append('\n'); break;
                        case 't': sb.append('\t'); break;
                        case 'r': sb.append('\r'); break;
                        case 'u':
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default: sb.append(e);
                    }
                    continue;
                }
                sb.append(c);
            }
            throw new IllegalArgumentException("unterminated string");
        }

        private String ident() {
            skipWs();
            int start = i;
            while (i < s.length() && (Character.isJavaIdentifierPart(s.charAt(i)))) i++;
            if (start == i) throw new IllegalArgumentException("identifier expected at " + i + " in: " + s);
            return s.substring(start, i);
        }

        private void expect(char c) {
            skipWs();
            if (peek() != c) throw new IllegalArgumentException("expected '" + c + "' at " + i + " in: " + s);
            i++;
        }

        private char peek() {
            return i < s.length() ? s.charAt(i) : '\0';
        }

        private void skipWs() {
            while (i < s.length()) {
                char c = s.charAt(i);
                if (Character.isWhitespace(c)) {
                    i++;
                } else if (c == '/' && i + 1 < s.length() && s.charAt(i + 1) == '/') {
                    while (i < s.length() && s.charAt(i) != '\n') i++;
                } else if (c == '/' && i + 1 < s.length() && s.charAt(i + 1) == '*') {
                    int end = s.indexOf("*/", i + 2);
                    i = end < 0 ? s.length() : end + 2;
                } else {
                    return;
                }
            }
        }
    }

    /**
     * Index of the ';' ending the JS statement that starts at {@code from}, skipping strings,
     * comments and nested brackets. Returns -1 if none found.
     */
    static int statementEnd(String s, int from) {
        int depth = 0;
        for (int i = from; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\'' || c == '"' || c == '`') {
                char quote = c;
                for (i++; i < s.length(); i++) {
                    char d = s.charAt(i);
                    if (d == '\\') { i++; continue; }
                    if (d == quote) break;
                }
            } else if (c == '/' && i + 1 < s.length() && s.charAt(i + 1) == '/') {
                int nl = s.indexOf('\n', i);
                if (nl < 0) return -1;
                i = nl;
            } else if (c == '/' && i + 1 < s.length() && s.charAt(i + 1) == '*') {
                int end = s.indexOf("*/", i + 2);
                if (end < 0) return -1;
                i = end + 1;
            } else if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
                if (depth < 0) return -1;
            } else if (c == ';' && depth == 0) {
                return i;
            }
        }
        return -1;
    }
}


