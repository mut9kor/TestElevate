package com.bosch.automation.selfhealing.analysis;

import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Review-dashboard "Approve" for Playwright heals.
 * <p>
 * Instead of a Selenium By/XPath rewrite, this:
 * <ol>
 *   <li>finds the {@code this.<field> = SelectorSpec...;} initializer in
 *       src/test/playwright/pages/*.ts whose selector equals the failed locator,</li>
 *   <li>replaces it with the proposed locator in SelectorSpec builder form, keeping the
 *       original {@code .as(P, field, name, ...)} identity, behind {@code // HEALED-OLD:} /
 *       {@code // HEALED:} markers (single-line, so revert stays trivial),</li>
 *   <li>records the heal as an approved entry in the Playwright-only
 *       src/test/playwright/locators/locator-overrides.json (never the Selenium file),</li>
 *   <li>re-reads the file and re-parses the new initializer as a lightweight syntax check,
 *       reverting both writes if it does not round-trip.</li>
 * </ol>
 */
public class PlaywrightFixApplier {

    private static final Logger log = LoggerFactory.getLogger(PlaywrightFixApplier.class);

    static final String PAGES_DIR = "src/test/playwright/pages";
    static final String OVERRIDES_FILE = "src/test/playwright/locators/locator-overrides.json";

    private static final Pattern ASSIGNMENT = Pattern.compile("(?m)^([ \\t]*)this\\.(\\w+)\\s*=\\s*");
    private static final Pattern PAGE_CONST = Pattern.compile("PAGE\\s*=\\s*['\"]([^'\"]+)['\"]");

    private final Path projectRoot;

    public PlaywrightFixApplier(Path projectRoot) {
        this.projectRoot = projectRoot;
    }

    /** One {@code this.<field> = SelectorSpec...;} initializer found in a page object. */
    private static final class Declaration {
        Path file;
        String field;
        String indent;
        int lineStart;      // start of the line holding "this.<field>"
        int stmtEnd;        // index just after ';'
        String statement;   // "this.x = ...;" as written
        String expression;  // right-hand side, trimmed, without ';'
        PlaywrightLocatorConverter.BuilderExpression parsed;
    }

    public void applyAndValidate(PendingFix fix) {
        PlaywrightLocatorConverter.Spec failed;
        PlaywrightLocatorConverter.Spec proposed;
        try {
            failed = PlaywrightLocatorConverter.fromSource(fix.failedLocator);
            proposed = PlaywrightLocatorConverter.fromSource(fix.proposedLocator);
        } catch (Exception e) {
            log.warn("Approve (Playwright): cannot convert locators for fix {}: {}", fix.id, e.getMessage());
            fix.status = "REVERT_NEEDED";
            return;
        }

        List<Declaration> declarations = scanPageObjects();

        Declaration target = null;
        Declaration alreadyHealed = null;
        for (Declaration d : declarations) {
            if (d.parsed.spec.sameSelector(failed)) {
                if (target == null || matchesElement(d, fix)) target = d;
            } else if (d.parsed.spec.sameSelector(proposed) && alreadyHealed == null && matchesElement(d, fix)) {
                alreadyHealed = d;
            }
        }

        if (target == null) {
            if (alreadyHealed != null) {
                // e.g. runtime auto-fix (Auto_Fix_Locator) already wrote the same heal
                log.info("Approve (Playwright): {} already declares the proposed locator.", key(alreadyHealed));
                writeOverride(fix, alreadyHealed, proposed);
                fix.appliedField = key(alreadyHealed);
                fix.status = "VERIFIED";
                return;
            }
            log.warn("Approve (Playwright): no SelectorSpec field in {} matches {} (fix {}).",
                    PAGES_DIR, fix.failedLocator, fix.id);
            fix.status = "REVERT_NEEDED";
            return;
        }

        String newStatement;
        try {
            newStatement = rewrite(target, proposed);
        } catch (Exception e) {
            log.warn("Approve (Playwright): could not rewrite {}: {}", key(target), e.getMessage());
            fix.status = "REVERT_NEEDED";
            return;
        }

        fix.appliedFilePath = target.file.toString();
        fix.appliedField = key(target);
        JSONObject previousOverride = writeOverride(fix, target, proposed);

        if (validate(target.file, newStatement, proposed)) {
            log.info("Approve (Playwright): {} -> {}", fix.appliedField, proposed.toBuilder());
            fix.status = "VERIFIED";
        } else {
            log.warn("Approve (Playwright): validation failed for {} - reverting.", fix.appliedField);
            revert(fix);
            restoreOverride(fix.appliedField, previousOverride);
            fix.status = "REVERT_NEEDED";
        }
    }

    /** Restores the HEALED-OLD statement for this fix's field and drops its approved override. */
    public void revert(PendingFix fix) {
        String field = fieldOf(fix.appliedField);
        if (fix.appliedFilePath != null && !fix.appliedFilePath.isBlank() && field != null) {
            try {
                Path p = Paths.get(fix.appliedFilePath);
                if (Files.exists(p)) {
                    String content = read(p);
                    String[] lines = content.split("\n", -1);
                    String marker = "// HEALED-OLD: this." + field + " ";
                    String marker2 = "// HEALED-OLD: this." + field + "=";
                    StringBuilder out = new StringBuilder();
                    boolean restored = false;
                    for (int i = 0; i < lines.length; i++) {
                        String line = lines[i];
                        String trimmed = line.trim();
                        if (!restored && (trimmed.startsWith(marker) || trimmed.startsWith(marker2))) {
                            String indent = line.substring(0, line.length() - line.stripLeading().length());
                            out.append(indent).append(trimmed.substring("// HEALED-OLD: ".length()));
                            if (line.endsWith("\r")) out.append('\r');
                            int j = i + 1;
                            if (j < lines.length && lines[j].trim().startsWith("// HEALED:")) j++;
                            // skip the healed statement (may span lines if hand-edited)
                            while (j < lines.length && !stripCr(lines[j]).trim().endsWith(";")) j++;
                            i = j;
                            restored = true;
                            if (i < lines.length - 1) out.append("\n");
                            continue;
                        }
                        out.append(line);
                        if (i < lines.length - 1) out.append("\n");
                    }
                    if (restored) {
                        Files.write(p, out.toString().getBytes(StandardCharsets.UTF_8));
                        log.info("Reverted Playwright fix {} in {}", fix.appliedField, p);
                    }
                }
            } catch (Exception e) {
                log.warn("Revert failed for {}: {}", fix.appliedFilePath, e.getMessage());
            }
        }
        removeOverride(fix);
    }

    /* ------------------------------------------------------------------ */
    /* page-object scan / rewrite                                          */
    /* ------------------------------------------------------------------ */

    private List<Declaration> scanPageObjects() {
        List<Declaration> result = new ArrayList<>();
        Path dir = projectRoot.resolve(PAGES_DIR);
        if (!Files.isDirectory(dir)) return result;
        List<Path> files;
        try (Stream<Path> stream = Files.walk(dir)) {
            files = stream.filter(p -> p.toString().endsWith(".ts")).sorted().collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("Could not walk {}: {}", dir, e.getMessage());
            return result;
        }
        for (Path file : files) {
            try {
                String content = read(file);
                Matcher m = ASSIGNMENT.matcher(content);
                while (m.find()) {
                    int end = PlaywrightLocatorConverter.statementEnd(content, m.end());
                    if (end < 0) continue;
                    String expression = content.substring(m.end(), end).trim();
                    if (!expression.startsWith("SelectorSpec")) continue;
                    Declaration d = new Declaration();
                    try {
                        d.parsed = PlaywrightLocatorConverter.fromBuilder(expression);
                    } catch (Exception parseError) {
                        continue; // not a spec we can reason about
                    }
                    d.file = file;
                    d.field = m.group(2);
                    d.indent = m.group(1);
                    d.lineStart = m.start();
                    d.stmtEnd = end + 1;
                    d.statement = content.substring(m.start() + m.group(1).length(), end + 1);
                    d.expression = expression;
                    result.add(d);
                }
            } catch (Exception e) {
                log.warn("Could not scan {}: {}", file, e.getMessage());
            }
        }
        return result;
    }

    /** Writes the healed initializer; returns the new single-line statement. */
    private String rewrite(Declaration d, PlaywrightLocatorConverter.Spec proposed) throws Exception {
        String content = read(d.file);
        // Re-locate in case the file changed since the scan.
        int at = content.indexOf(d.statement);
        if (at < 0) throw new IllegalStateException("declaration moved or changed on disk");
        int lineStart = content.lastIndexOf('\n', at) + 1;
        int stmtEnd = at + d.statement.length();

        String identity = d.parsed.asStart >= 0 ? collapse(d.expression.substring(d.parsed.asStart)) : "";
        String newStatement = "this." + d.field + " = " + proposed.toBuilder() + identity + ";";
        String oldCollapsed = collapse(d.statement);

        String nl = content.contains("\r\n") ? "\r\n" : "\n";
        String replacement = d.indent + "// HEALED-OLD: " + oldCollapsed + nl
                + d.indent + "// HEALED: applied via review dashboard on " + new Date() + nl
                + d.indent + newStatement;

        String updated = content.substring(0, lineStart) + replacement + content.substring(stmtEnd);
        Files.write(d.file, updated.getBytes(StandardCharsets.UTF_8));
        return newStatement;
    }

    /** Lightweight syntax check: the written initializer must re-parse to the proposed selector. */
    private boolean validate(Path file, String newStatement, PlaywrightLocatorConverter.Spec proposed) {
        try {
            String content = read(file);
            if (!content.contains(newStatement)) return false;
            String rhs = newStatement.substring(newStatement.indexOf('=') + 1, newStatement.length() - 1).trim();
            PlaywrightLocatorConverter.BuilderExpression reparsed = PlaywrightLocatorConverter.fromBuilder(rhs);
            return reparsed.spec.sameSelector(proposed) && reparsed.asArgs != null;
        } catch (Exception e) {
            log.warn("Validation error: {}", e.getMessage());
            return false;
        }
    }

    /** Prefer the field whose element name / field name matches the fix when several share a selector. */
    private boolean matchesElement(Declaration d, PendingFix fix) {
        if (fix.element == null || fix.element.isBlank()) return true;
        String element = fix.element.trim();
        String elementName = asString(d.parsed.asArgs, 2);
        return element.equalsIgnoreCase(elementName) || element.equalsIgnoreCase(d.field);
    }

    /* ------------------------------------------------------------------ */
    /* locator-overrides.json (Playwright only)                            */
    /* ------------------------------------------------------------------ */

    /** Adds/updates the approved override; returns the previous entry (or null) for rollback. */
    private JSONObject writeOverride(PendingFix fix, Declaration d, PlaywrightLocatorConverter.Spec proposed) {
        try {
            Path file = projectRoot.resolve(OVERRIDES_FILE);
            JSONObject store = readOverrides(file);

            String pageObject = pageObjectOf(d);
            String field = nonBlank(asString(d.parsed.asArgs, 1), d.field);
            String elementName = nonBlank(asString(d.parsed.asArgs, 2), fix.element);
            boolean pageVerification = pageVerificationOf(d.parsed.asArgs);
            String key = pageObject + "." + field;

            JSONObject previous = store.optJSONObject(key);

            JSONObject healed = proposed.toJson();
            if (elementName != null) healed.put("elementName", elementName);
            healed.put("fieldName", field);
            healed.put("pageObject", pageObject);
            if (pageVerification) healed.put("pageVerification", true);

            JSONObject entry = new JSONObject();
            entry.put("original", fix.failedLocator == null ? "" : fix.failedLocator.trim());
            entry.put("healed", healed);
            entry.put("healedAt", Instant.now().toString());
            entry.put("healCount", (previous == null ? 0 : previous.optInt("healCount", 0)) + 1);
            entry.put("page", fix.page == null ? "" : fix.page);
            entry.put("elementName", elementName == null ? "" : elementName);
            entry.put("pageObject", pageObject);
            entry.put("field", field);
            entry.put("status", "approved");

            store.put(key, entry);
            writeOverrides(file, store);
            fix.appliedField = key;
            log.info("Approve (Playwright): override written to {} [{}]", OVERRIDES_FILE, key);
            return previous == null ? null : new JSONObject(previous.toString());
        } catch (Exception e) {
            log.warn("Could not update {}: {}", OVERRIDES_FILE, e.getMessage());
            return null;
        }
    }

    private void restoreOverride(String key, JSONObject previous) {
        if (key == null) return;
        try {
            Path file = projectRoot.resolve(OVERRIDES_FILE);
            JSONObject store = readOverrides(file);
            if (previous == null) store.remove(key);
            else store.put(key, previous);
            writeOverrides(file, store);
        } catch (Exception e) {
            log.warn("Could not roll back {}: {}", OVERRIDES_FILE, e.getMessage());
        }
    }

    private void removeOverride(PendingFix fix) {
        if (fix.appliedField == null || fix.appliedField.isBlank()) return;
        try {
            Path file = projectRoot.resolve(OVERRIDES_FILE);
            if (!Files.exists(file)) return;
            JSONObject store = readOverrides(file);
            JSONObject entry = store.optJSONObject(fix.appliedField);
            if (entry != null && "approved".equals(entry.optString("status"))
                    && entry.optString("original").equals(fix.failedLocator == null ? "" : fix.failedLocator.trim())) {
                store.remove(fix.appliedField);
                writeOverrides(file, store);
                log.info("Removed approved override {}", fix.appliedField);
            }
        } catch (Exception e) {
            log.warn("Could not remove override {}: {}", fix.appliedField, e.getMessage());
        }
    }

    private static JSONObject readOverrides(Path file) throws Exception {
        if (!Files.exists(file)) return new JSONObject();
        String content = read(file).trim();
        return content.isEmpty() ? new JSONObject() : new JSONObject(content);
    }

    private static void writeOverrides(Path file, JSONObject store) throws Exception {
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        Files.write(file, (store.toString(2) + "\n").getBytes(StandardCharsets.UTF_8));
    }

    /* ------------------------------------------------------------------ */
    /* small helpers                                                       */
    /* ------------------------------------------------------------------ */

    private String pageObjectOf(Declaration d) {
        String literal = asString(d.parsed.asArgs, 0);
        if (literal != null) return literal;
        try {
            Matcher m = PAGE_CONST.matcher(read(d.file));
            if (m.find()) return m.group(1);
        } catch (Exception ignored) {
        }
        String name = d.file.getFileName().toString();
        return name.endsWith(".ts") ? name.substring(0, name.length() - 3) : name;
    }

    private String key(Declaration d) {
        return pageObjectOf(d) + "." + nonBlank(asString(d.parsed.asArgs, 1), d.field);
    }

    private static String fieldOf(String appliedField) {
        if (appliedField == null || appliedField.isBlank()) return null;
        int dot = appliedField.lastIndexOf('.');
        return dot < 0 ? appliedField : appliedField.substring(dot + 1);
    }

    private static String asString(List<Object> args, int i) {
        return args != null && args.size() > i && args.get(i) instanceof String ? (String) args.get(i) : null;
    }

    private static boolean pageVerificationOf(List<Object> args) {
        if (args == null || args.size() < 4 || !(args.get(3) instanceof Map)) return false;
        return Boolean.TRUE.equals(((Map<?, ?>) args.get(3)).get("pageVerification"));
    }

    private static String nonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a : b;
    }

    /** Joins a multi-line statement onto one line (line breaks + indentation -> single space). */
    private static String collapse(String s) {
        return s.replaceAll("\\s*\\R\\s*", " ").trim();
    }

    private static String stripCr(String s) {
        return s.endsWith("\r") ? s.substring(0, s.length() - 1) : s;
    }

    private static String read(Path p) throws Exception {
        return new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
    }
}



