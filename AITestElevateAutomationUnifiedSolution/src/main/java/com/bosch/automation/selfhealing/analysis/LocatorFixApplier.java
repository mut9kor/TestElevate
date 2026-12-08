package com.bosch.automation.selfhealing.analysis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

/**
 * Applies an APPROVED PendingFix to source, runs a best-effort validation, and auto-reverts the
 * file change if validation fails - leaving the fix marked REVERT_NEEDED as a permanent audit
 * record rather than deleting it.
 */
public class LocatorFixApplier {

    private static final Logger log = LoggerFactory.getLogger(LocatorFixApplier.class);

    public void applyAndValidate(PendingFix fix) {
        Path projectRoot = resolveProjectRoot();

        // Playwright heals are applied as SelectorSpec page-object edits + Playwright overrides,
        // never as Selenium By/XPath expressions.
        if (fix.isPlaywright()) {
            new PlaywrightFixApplier(projectRoot).applyAndValidate(fix);
            return;
        }

        List<Path> searchRoots = Arrays.asList(projectRoot.resolve("src/test/java/stepdefinitions"));

        String failedInner = extractInner(fix.failedLocator);
        if (failedInner == null || failedInner.isBlank() || fix.proposedLocator == null || fix.proposedLocator.isBlank()) {
            log.warn("Cannot apply fix {} - could not extract inner locator expressions.", fix.id);
            fix.status = "REVERT_NEEDED";
            return;
        }

        boolean[] applied = {false};
        for (Path root : searchRoots) {
            if (applied[0] || !Files.exists(root)) continue;
            try (var stream = Files.walk(root)) {
                stream.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
                    if (applied[0]) return;
                    if (tryApplyToFile(p, failedInner, fix.proposedLocator)) {
                        applied[0] = true;
                        fix.appliedFilePath = p.toString();
                    }
                });
            } catch (Exception e) {
                log.warn("Could not walk {}: {}", root, e.getMessage());
            }
        }

        if (!applied[0]) {
            log.warn("Approve: no matching locator declaration found for fix {}", fix.id);
            fix.status = "REVERT_NEEDED";
            return;
        }

        boolean valid = validateSyntax(fix.proposedLocator);
        if (valid) {
            fix.status = "VERIFIED";
        } else {
            revert(fix);
            fix.status = "REVERT_NEEDED";
        }
    }

    public void revert(PendingFix fix) {
        if (fix.isPlaywright()) {
            new PlaywrightFixApplier(resolveProjectRoot()).revert(fix);
            return;
        }
        if (fix.appliedFilePath == null || fix.appliedFilePath.isBlank()) return;
        try {
            Path p = Paths.get(fix.appliedFilePath);
            if (!Files.exists(p)) return;
            String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
            String[] lines = content.split("\n", -1);
            StringBuilder rebuilt = new StringBuilder();
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i];
                if (line.trim().startsWith("// HEALED-OLD: ")) {
                    String restored = line.trim().substring("// HEALED-OLD: ".length());
                    String indent = line.substring(0, line.length() - line.stripLeading().length());
                    rebuilt.append(indent).append(restored).append("\n");
                    i += 2;
                    continue;
                }
                rebuilt.append(line);
                if (i < lines.length - 1) rebuilt.append("\n");
            }
            Files.write(p, rebuilt.toString().getBytes(StandardCharsets.UTF_8));
            log.info("Reverted fix in {}", p);
        } catch (Exception e) {
            log.warn("Revert failed for {}: {}", fix.appliedFilePath, e.getMessage());
        }
    }

    private boolean tryApplyToFile(Path p, String failedInner, String proposedLocatorRaw) {
        try {
            String content = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
            if (!content.contains(failedInner)) return false;
            int idx = content.indexOf(failedInner);
            int lineStart = content.lastIndexOf('\n', idx) + 1;
            int lineEnd = content.indexOf('\n', idx);
            if (lineEnd == -1) lineEnd = content.length();
            String line = content.substring(lineStart, lineEnd);
            if (!line.contains("By.") || line.trim().startsWith("//")) return false;

            int byPos = line.indexOf("By.");
            int semicolonPos = line.indexOf(';', byPos);
            if (semicolonPos == -1) semicolonPos = line.length();
            String prefix = line.substring(0, byPos);
            String suffix = line.substring(semicolonPos);
            String indent = line.substring(0, line.length() - line.stripLeading().length());

            String healedByExpr = toJavaByExpression(proposedLocatorRaw);
            String newLine = prefix + healedByExpr + suffix;
            String commentedOld = indent + "// HEALED-OLD: " + line.trim();
            String healedComment = indent + "// HEALED: applied via review dashboard on " + new Date();

            String newContent = content.substring(0, lineStart)
                    + commentedOld + "\n" + healedComment + "\n" + newLine + content.substring(lineEnd);
            Files.write(p, newContent.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Exception e) {
            log.warn("Could not apply fix to {}: {}", p, e.getMessage());
            return false;
        }
    }

    private boolean validateSyntax(String proposedLocatorRaw) {
        String inner = extractInner(proposedLocatorRaw);
        return inner != null && !inner.isBlank();
    }

    private String extractInner(String byToString) {
        if (byToString == null) return "";
        if (byToString.startsWith("By.xpath:")) return byToString.substring("By.xpath:".length()).trim();
        if (byToString.startsWith("By.cssSelector:")) return byToString.substring("By.cssSelector:".length()).trim();
        if (byToString.startsWith("By.id:")) return byToString.substring("By.id:".length()).trim();
        if (byToString.startsWith("By.name:")) return byToString.substring("By.name:".length()).trim();
        return byToString;
    }

    private String toJavaByExpression(String byToString) {
        String s = byToString.trim();
        // Playwright-style proposal (page.getByRole(...), MCP suggestion) on a Selenium fix:
        // convert to the equivalent Selenium XPath / CSS instead of wrapping it as a bogus XPath.
        if (s.startsWith("page.") || s.startsWith("this.page.")) {
            try {
                s = PlaywrightLocatorConverter.fromSource(s).toSeleniumByString();
            } catch (Exception e) {
                throw new IllegalArgumentException("Cannot convert Playwright locator to Selenium: " + e.getMessage(), e);
            }
        }
        String esc;
        if (s.startsWith("By.xpath:")) {
            esc = s.substring("By.xpath:".length()).trim().replace("\\", "\\\\").replace("\"", "\\\"");
            return "By.xpath(\"" + esc + "\")";
        }
        if (s.startsWith("By.cssSelector:")) {
            esc = s.substring("By.cssSelector:".length()).trim().replace("\\", "\\\\").replace("\"", "\\\"");
            return "By.cssSelector(\"" + esc + "\")";
        }
        if (s.startsWith("By.id:")) {
            esc = s.substring("By.id:".length()).trim().replace("\\", "\\\\").replace("\"", "\\\"");
            return "By.id(\"" + esc + "\")";
        }
        if (s.startsWith("By.name:")) {
            esc = s.substring("By.name:".length()).trim().replace("\\", "\\\\").replace("\"", "\\\"");
            return "By.name(\"" + esc + "\")";
        }
        esc = s.replace("\\", "\\\\").replace("\"", "\\\"");
        return "By.xpath(\"" + esc + "\")";
    }

    private Path resolveProjectRoot() {
        Path dir = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        Path candidate = dir;
        for (int i = 0; i < 5 && candidate != null; i++) {
            if (Files.exists(candidate.resolve("pom.xml"))) return candidate;
            candidate = candidate.getParent();
        }
        return dir;
    }
}
