package com.bosch.automation.utilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.Collectors;

/**
 * Scans all .feature files and generates skeleton step definition methods.
 * - Extracts Given/When/Then/And/But steps
 * - Converts to Java method signatures
 * - De-duplicates by Cucumber pattern (not raw step text)
 * - Generates valid Java variable names
 * - Avoids duplicates with existing step definitions
 * - Outputs to stepdefinitions/<FeatureName>Steps.java
 */
public class StepDefinitionGenerator {

    private static final Logger log = LoggerFactory.getLogger(StepDefinitionGenerator.class);
    private static final String FEATURES_DIR = "src/test/resources/features";
    private static final String STEP_DEFS_DIR = "src/test/java/stepdefinitions";

    // Stores the first occurrence's quoted values for each pattern (for meaningful param names)
    private static final Map<String, List<String>> patternOriginalValues = new LinkedHashMap<>();

    // Stores all values seen for each parameter position of each pattern
    private static final Map<String, List<Set<String>>> patternParamValues = new LinkedHashMap<>();

    // Stores whether each parameter position came from a Scenario Outline placeholder
    private static final Map<String, List<Boolean>> patternParamIsFromPlaceholder = new LinkedHashMap<>();

    public static void main(String[] args) {
        try {
            new StepDefinitionGenerator().generate();
        } catch (Exception e) {
            log.error("Step definition generation failed", e);
            throw new RuntimeException(e);
        }
    }

    public void generate() throws Exception {
        // Clear static maps for fresh generation
        patternOriginalValues.clear();
        patternParamValues.clear();
        patternParamIsFromPlaceholder.clear();

        // 1. Extract unique Cucumber patterns from feature files, grouped by feature file
        Map<String, Set<String>> patternsByFeature = extractPatternsGroupedByFeature(Paths.get(FEATURES_DIR));
        log.info("Found {} feature files", patternsByFeature.size());

        // 2. Load existing step definitions to avoid duplicates
        Set<String> existingPatterns = extractExistingStepDefinitions(Paths.get(STEP_DEFS_DIR));
        log.info("Found {} existing step definitions", existingPatterns.size());

        // 3. Generate step definition file for each feature file
        int totalNewSteps = 0;
        for (Map.Entry<String, Set<String>> entry : patternsByFeature.entrySet()) {
            String featureFileName = entry.getKey();
            Set<String> patterns = entry.getValue();

            // Filter out patterns that already have definitions
            Set<String> newPatterns = new LinkedHashSet<>();
            for (String pattern : patterns) {
                if (!patternAlreadyExists(pattern, existingPatterns)) {
                    newPatterns.add(pattern);
                }
            }

            if (!newPatterns.isEmpty()) {
                String stepDefFileName = generateStepDefinitionFile(featureFileName, newPatterns, existingPatterns);
                log.info("✅ Generated {} new step definitions in: {}", newPatterns.size(), stepDefFileName);
                totalNewSteps += newPatterns.size();
            } else {
                log.info("ℹ️  No new steps for feature: {} (all steps already defined)", featureFileName);
            }
        }

        if (totalNewSteps == 0) {
            log.info("✅ No new step definitions needed. All steps are already defined.");
        } else {
            log.info("✅ Total: Generated {} new step definitions across {} feature files",
                    totalNewSteps, patternsByFeature.size());
        }
    }

    public void generate(Path path) throws Exception {
        // Clear static maps for fresh generation
        patternOriginalValues.clear();
        patternParamValues.clear();
        patternParamIsFromPlaceholder.clear();

        // 1. Extract unique Cucumber patterns from feature files, grouped by feature file
        Map<String, Set<String>> patternsByFeature = extractPatternsGroupedByFeature(Paths.get(FEATURES_DIR));
        log.info("Found {} feature files", patternsByFeature.size());

        // 2. Load existing step definitions to avoid duplicates
        Set<String> existingPatterns = extractExistingStepDefinitions(path);
        log.info("Found {} existing step definitions", existingPatterns.size());

        // 3. Generate step definition file for each feature file
        int totalNewSteps = 0;
        for (Map.Entry<String, Set<String>> entry : patternsByFeature.entrySet()) {
            String featureFileName = entry.getKey();
            Set<String> patterns = entry.getValue();

            // Filter out patterns that already have definitions
            Set<String> newPatterns = new LinkedHashSet<>();
            for (String pattern : patterns) {
                if (!patternAlreadyExists(pattern, existingPatterns)) {
                    newPatterns.add(pattern);
                }
            }

            if (!newPatterns.isEmpty()) {
                String stepDefFileName = generateStepDefinitionFile(featureFileName, newPatterns, existingPatterns);
                log.info("✅ Generated {} new step definitions in: {}", newPatterns.size(), stepDefFileName);
                totalNewSteps += newPatterns.size();
            } else {
                log.info("ℹ️  No new steps for feature: {} (all steps already defined)", featureFileName);
            }
        }

        if (totalNewSteps == 0) {
            log.info("✅ No new step definitions needed. All steps are already defined.");
        } else {
            log.info("✅ Total: Generated {} new step definitions across {} feature files",
                    totalNewSteps, patternsByFeature.size());
        }
    }

    /**
     * Extracts UNIQUE Cucumber patterns from feature files, grouped by feature file name.
     * Converts raw steps to their {string} pattern form so duplicates like
     * 'user clicks on "Edit" button' and 'user clicks on "Save" button'
     * both become 'user clicks on {string} button' — only one method generated.
     * Also stores the first occurrence's original quoted values for param naming.
     */
    private Map<String, Set<String>> extractPatternsGroupedByFeature(Path featuresDir) throws IOException {
        Map<String, Set<String>> patternsByFeature = new LinkedHashMap<>();
        if (!Files.exists(featuresDir)) {
            log.warn("Features directory does not exist: {}", featuresDir);
            return patternsByFeature;
        }

        Pattern stepPattern = Pattern.compile("^\\s*(Given|When|Then|And|But)\\s+(.+)$");
        Pattern quotedPattern = Pattern.compile("\"([^\"]*)\"");
        Pattern examplePattern = Pattern.compile("<([^>]+)>");
        
        Files.walk(featuresDir)
                .filter(p -> p.toString().endsWith(".feature"))
                .forEach(p -> {
                    try {
                        String fileName = p.getFileName().toString();
                        Set<String> patterns = new LinkedHashSet<>();

                        List<String> lines = Files.readAllLines(p);
                        for (String line : lines) {
                            Matcher m = stepPattern.matcher(line);
                            if (m.matches()) {
                                String stepText = m.group(2).trim();
                                // Skip malformed steps (dangling quotes, empty)
                                if (stepText.isEmpty() || stepText.endsWith("\"") && countChar(stepText, '"') % 2 != 0) {
                                    continue;
                                }
                                
                                // Collect parameter values and track which are from placeholders
                                List<String> paramValues = new ArrayList<>();
                                List<Boolean> paramIsPlaceholder = new ArrayList<>();

                                // Collect values inside quotes (these are NOT placeholders)
                                Matcher qm = quotedPattern.matcher(stepText);
                                while (qm.find()) {
                                    paramValues.add(qm.group(1));
                                    paramIsPlaceholder.add(false);
                                }

                                // Collect Scenario Outline placeholders (these ARE placeholders)
                                Matcher em = examplePattern.matcher(stepText);
                                while (em.find()) {
                                    paramValues.add(em.group(1));
                                    paramIsPlaceholder.add(true);
                                }
                                
                                // Convert to Cucumber pattern (replace quoted values with {string})
                                // and unquoted placeholders with (.+)
                                String cucumberPattern = stepText
                                        .replaceAll("\"[^\"]*\"", "{string}")
                                        .replaceAll("<[^>]+>", "(.+)");
                                patterns.add(cucumberPattern);

                                // Store parameter values and placeholder flags for this pattern
                                patternParamValues.computeIfAbsent(cucumberPattern, k -> new ArrayList<>());
                                patternParamIsFromPlaceholder.computeIfAbsent(cucumberPattern, k -> new ArrayList<>());
                                
                                List<Set<String>> paramValuesList = patternParamValues.get(cucumberPattern);
                                List<Boolean> paramPlaceholderList = patternParamIsFromPlaceholder.get(cucumberPattern);
                                
                                for (int i = 0; i < paramValues.size(); i++) {
                                    if (i >= paramValuesList.size()) {
                                        paramValuesList.add(new LinkedHashSet<>());
                                    }
                                    if (i >= paramPlaceholderList.size()) {
                                        paramPlaceholderList.add(false);
                                    }
                                    paramValuesList.get(i).add(paramValues.get(i));
                                    // If ANY occurrence is a placeholder, mark this param index as placeholder
                                    if (i < paramIsPlaceholder.size() && paramIsPlaceholder.get(i)) {
                                        paramPlaceholderList.set(i, true);
                                    }
                                }
                                
                                // Also store in the original values map for param naming
                                if (!patternOriginalValues.containsKey(cucumberPattern)) {
                                    patternOriginalValues.put(cucumberPattern, paramValues);
                                }
                            }
                        }

                        if (!patterns.isEmpty()) {
                            patternsByFeature.put(fileName, patterns);
                        }
                    } catch (IOException e) {
                        log.warn("Could not read feature file: {}", p, e);
                    }
                });
        return patternsByFeature;
    }

    /**
     * Extracts existing step definition patterns from Java files
     */
    private Set<String> extractExistingStepDefinitions(Path stepDefsDir) throws IOException {
        Set<String> patterns = new HashSet<>();
        if (!Files.exists(stepDefsDir)) {
            return patterns;
        }

        Pattern annotationPattern = Pattern.compile("@(?:Given|When|Then)\\(\"(.+?)\"\\)");

        Files.walk(stepDefsDir)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(p -> {
                    try {
                        String content = new String(Files.readAllBytes(p));
                        Matcher m = annotationPattern.matcher(content);
                        while (m.find()) {
                            patterns.add(m.group(1));
                        }
                    } catch (IOException e) {
                        log.warn("Could not read step def file: {}", p, e);
                    }
                });
        return patterns;
    }

    /**
     * Checks if a Cucumber pattern already exists in existing definitions
     */
    private boolean patternAlreadyExists(String pattern, Set<String> existingPatterns) {
        // Direct match
        if (existingPatterns.contains(pattern)) return true;
        // Also check with escaped backslashes for regex patterns like \\({string}\\)
        String escaped = pattern.replace("(", "\\(").replace(")", "\\)");
        if (existingPatterns.contains(escaped)) return true;
        // Check if (.+) version exists
        String withRegex = pattern.replace("{string}", "(.+)");
        if (existingPatterns.contains(withRegex)) return true;
        return false;
    }

    /**
     * Generates Java file with step definition methods for a specific feature file
     */
    private String generateStepDefinitionFile(String featureFileName, Set<String> patterns, Set<String> existingPatterns) throws IOException {
        Files.createDirectories(Paths.get(STEP_DEFS_DIR));

        String className = featureFileName.replace(".feature", "Steps");
        String outputFile = STEP_DEFS_DIR + "/" + className + ".java";

        // Track generated method names to avoid Java duplicates
        Set<String> usedMethodNames = new HashSet<>();

        StringBuilder sb = new StringBuilder();
        sb.append("package stepdefinitions;\n\n");
        sb.append("import io.cucumber.java.en.*;\n");
        sb.append("import org.slf4j.Logger;\n");
        sb.append("import org.slf4j.LoggerFactory;\n");
        sb.append("import com.bosch.automation.testbase.ScenarioContext;\n");
        sb.append("import pageobjects.pagesweb.HomePage;\n");
        sb.append("import pageobjects.pagesweb.SignInPage;\n");
        sb.append("import pageobjects.pagesweb.CommonMethods;\n\n");
        sb.append("/**\n");
        sb.append(" * Step Definitions for: ").append(featureFileName).append("\n");
        sb.append(" * AUTO-GENERATED by StepDefinitionGenerator\n");
        sb.append(" * Date: ").append(new Date()).append("\n");
        sb.append(" * \n");
        sb.append(" * Pattern:\n");
        sb.append(" * - UI control names (buttons, tabs, pages, modes) are passed directly to page object methods\n");
        sb.append(" * - Test data values (usernames, passwords, companies, expected text) use ScenarioContext.getTestData()\n");
        sb.append(" * - Page objects instantiated via: new HomePage(ScenarioContext.getDriver(), ScenarioContext.getLogger(), null)\n");
        sb.append(" * \n");
        sb.append(" * TODO: Implement step logic for each method below\n");
        sb.append(" */\n");
        sb.append("public class ").append(className).append(" {\n\n");
        sb.append("    private static final Logger log = LoggerFactory.getLogger(")
                .append(className).append(".class);\n\n");
        sb.append("    private HomePage homePage() {\n");
        sb.append("        return new HomePage(ScenarioContext.getDriver(), ScenarioContext.getLogger(), null);\n");
        sb.append("    }\n\n");
        sb.append("    private SignInPage signInPage() {\n");
        sb.append("        return new SignInPage(ScenarioContext.getDriver(), ScenarioContext.getLogger(), null);\n");
        sb.append("    }\n\n");

        for (String cucumberPattern : patterns) {
            boolean already = existingPatterns != null && existingPatterns.contains(cucumberPattern);
            sb.append(generateStepMethod(cucumberPattern, usedMethodNames, already));
            sb.append("\n");
        }

        sb.append("}\n");

        Files.write(Paths.get(outputFile), sb.toString().getBytes());
        return outputFile;
    }

    /**
     * Generates a single step method from a Cucumber PATTERN (has {string} and/or (.+) placeholders).
     * Distinguishes UI control params (buttons, tabs, pages, modes) from test data params.
     * UI controls get passed directly to page object methods; test data values use ScenarioContext.getTestData().get().
     */
    private String generateStepMethod(String cucumberPattern, Set<String> usedMethodNames, boolean alreadyExists) {
        // Determine annotation type
        String annotation = determineAnnotation(cucumberPattern);

        // Count parameters - both {string} (quoted) and (.+) (unquoted regex)
        int stringParamCount = countOccurrences(cucumberPattern, "{string}");
        int regexParamCount = countOccurrences(cucumberPattern, "(.+)");
        int paramCount = stringParamCount + regexParamCount;

        // Generate unique method name
        String methodName = toMethodName(cucumberPattern);
        String uniqueMethodName = methodName;
        int suffix = 2;
        while (usedMethodNames.contains(uniqueMethodName)) {
            uniqueMethodName = methodName + suffix++;
        }
        usedMethodNames.add(uniqueMethodName);

        // Generate parameter names from surrounding context in the step text
        // UI controls → "elementName", test data → meaningful name from context
        List<String> paramNames = new ArrayList<>();
        List<Boolean> paramIsUI = new ArrayList<>();
        // Split by both {string} and (.+) to get context parts
        String[] patternParts = cucumberPattern.split("(\\{string\\}|\\(\\.\\+\\))");

        // Heuristic: UI controls (button, tab, page, mode, link, dropdown, checkbox, radio, section, panel, menu, item, icon, overlay, field)
        Set<String> uiKeywords = new HashSet<>(Arrays.asList(
                "button", "tab", "page", "mode", "link", "dropdown", "checkbox", "radio",
                "section", "panel", "menu", "item", "icon", "overlay", "field", "corner",
                "setup page", "input field", "static text"
        ));

        // Action keywords: when the step IS a click/select action, the param is a UI element name
        Set<String> actionKeywords = new HashSet<>(Arrays.asList(
                "clicks on", "click on", "selects", "attempts to click", "clicks the"
        ));

        Set<String> usedParamNames = new HashSet<>();
        List<Boolean> paramPlaceholderFlags = patternParamIsFromPlaceholder.get(cucumberPattern);
        
        for (int i = 0; i < paramCount; i++) {
            String before = i < patternParts.length ? patternParts[i] : "";
            String after = (i + 1) < patternParts.length ? patternParts[i + 1] : "";
            String context = (before + after).toLowerCase();
            String beforeLower = before.toLowerCase().trim();

            // Check if this parameter came from a Scenario Outline placeholder
            boolean isFromPlaceholder = (paramPlaceholderFlags != null && i < paramPlaceholderFlags.size() && paramPlaceholderFlags.get(i));

            boolean isUI = false;
            // If this param is from a Scenario Outline placeholder (<Title>, <First Name>, etc.),
            // it's ALWAYS test data, never a UI element
            if (!isFromPlaceholder) {
                for (String keyword : uiKeywords) {
                    if (context.contains(keyword)) { isUI = true; break; }
                }
                if (!isUI) {
                    for (String action : actionKeywords) {
                        if (beforeLower.endsWith(action) || beforeLower.contains(action + " ")) { isUI = true; break; }
                    }
                }
            }

            paramIsUI.add(isUI);

            String name;
            if (isUI) {
                name = "elementName";
            } else {
                // Try to get a meaningful name from the parameter values
                List<Set<String>> paramValuesList = patternParamValues.get(cucumberPattern);
                Set<String> valuesForParam = (paramValuesList != null && i < paramValuesList.size()) ? paramValuesList.get(i) : Collections.emptySet();
                if (valuesForParam.size() == 1 && !valuesForParam.iterator().next().isEmpty()) {
                    name = toValidJavaIdentifier(valuesForParam.iterator().next());
                } else if (!valuesForParam.isEmpty()) {
                    // Use first non-empty value
                    String firstValue = valuesForParam.stream().filter(v -> !v.isEmpty()).findFirst().orElse("");
                    if (!firstValue.isEmpty()) {
                        name = toValidJavaIdentifier(firstValue);
                    } else {
                        name = deriveParamName(before, after);
                    }
                } else {
                    name = deriveParamName(before, after);
                }
            }
            // Ensure uniqueness
            String uniqueName = name;
            int nameSuffix = 2;
            while (usedParamNames.contains(uniqueName)) {
                uniqueName = name + nameSuffix++;
            }
            usedParamNames.add(uniqueName);
            paramNames.add(uniqueName);
        }

        // Build method parameters
        String methodParams = paramNames.stream()
                .map(p -> "String " + p)
                .collect(Collectors.joining(", "));

        // Escape pattern for annotation
        // - Literal parentheses in step text need escaping: ( -> \(, ) -> \)
        // - BUT regex capture groups (.+) should NOT be escaped
        String annotationPattern = cucumberPattern;
        // Temporarily replace (.+) with a placeholder
        annotationPattern = annotationPattern.replace("(.+)", "<<CAPTURE_GROUP>>");
        // Escape literal parentheses
        annotationPattern = annotationPattern.replace("(", "\\(").replace(")", "\\)");
        // Restore capture groups (unescaped)
        annotationPattern = annotationPattern.replace("<<CAPTURE_GROUP>>", "(.+)");

        // ⭐ PREFERRED PATTERN DETECTION: "field-identified" Scenario Outline step —
        // exactly 2 params where the FIRST is a literal quoted field/dropdown name
        // ({string}, not a placeholder) and the SECOND is a Scenario Outline
        // placeholder value ((.+), isFromPlaceholder=true). E.g.:
        //   user enters text in "First Name" as <First Name>
        //   user selects dropdown "Title" as <Title>
        // This is preferred over position-based counters because the quoted field
        // name makes the step self-describing and order-independent — we can
        // switch(fieldName) directly instead of guessing from call sequence.
        boolean isFieldIdentifiedPattern = paramCount == 2
                && stringParamCount == 1
                && regexParamCount == 1
                && cucumberPattern.indexOf("{string}") < cucumberPattern.indexOf("(.+)")
                && paramPlaceholderFlags != null
                && paramPlaceholderFlags.size() >= 2
                && !paramPlaceholderFlags.get(0)
                && paramPlaceholderFlags.get(1);

        StringBuilder method = new StringBuilder();
        if (alreadyExists) {
            // Generate a commented helper method suggesting a feature-specific name, but avoid duplicate annotations
            method.append("    // Pattern '" + annotationPattern + "' already defined elsewhere - feature-specific helper below (commented)\n");
            method.append("    // @").append(annotation).append("(\"").append(annotationPattern).append("\")\n");
            method.append("    // public void ").append(uniqueMethodName).append("(").append(methodParams).append(") {\n");
            for (int i = 0; i < paramNames.size(); i++) {
                if (!paramIsUI.get(i)) {
                    method.append("    //     // Test data: if needed, lookup from ScenarioContext.getTestData()\n");
                    method.append("    //     String ").append(paramNames.get(i)).append(" = null;\n");
                } else {
                    method.append("    //     // UI element name parameter: ").append(paramNames.get(i)).append("\n");
                }
            }
            method.append("    //     // TODO: Implement feature-specific action for this step\n");
            method.append("    // }\n");
        } else if (isFieldIdentifiedPattern) {
            method.append(generateFieldIdentifiedMethod(cucumberPattern, uniqueMethodName, paramNames, annotation));
        } else {
            method.append("    @").append(annotation).append("(\"").append(annotationPattern).append("\")\n");
            method.append("    public void ").append(uniqueMethodName).append("(").append(methodParams).append(") {\n");
            // For each param, generate the appropriate body line
            for (int i = 0; i < paramNames.size(); i++) {
                boolean isFromPlaceholder = (paramPlaceholderFlags != null && i < paramPlaceholderFlags.size() && paramPlaceholderFlags.get(i));
                if (isFromPlaceholder) {
                    // Scenario Outline <placeholder> value: Cucumber already substituted the real value
                    // from the Examples table before calling this method - use it as-is, no lookup needed.
                    method.append("        // '").append(paramNames.get(i)).append("' comes from the Examples table - use as-is\n");
                } else if (!paramIsUI.get(i)) {
                    // Test data: lookup from ScenarioContext if key exists, otherwise keep passed value
                    String pName = paramNames.get(i);
                    method.append("        if (ScenarioContext.getTestData() != null && ScenarioContext.getTestData().containsKey(\"")
                            .append(pName).append("\")) {\n");
                    method.append("            ").append(pName).append(" = ScenarioContext.getTestData().get(\"").append(pName).append("\");\n");

                    method.append("        }\n");
                } else {
                    // UI control: pass as-is to page object method
                    method.append("        // '").append(paramNames.get(i)).append("' is a UI element name — pass directly to page object\n");
                }
            }
            method.append("        log.info(\"TODO: Implement - ").append(cucumberPattern.replace("\"", "\\\"")).append("\");\n");
            method.append("    }\n");
        }

        return method.toString();
    }

    /**
     * ⭐ PREFERRED PATTERN: Generates a step method for "field-identified" Scenario
     * Outline steps — e.g. {@code user enters text in "First Name" as <First Name>}
     * or {@code user selects dropdown "Title" as <Title>}. Instead of relying on a
     * fragile position/call-order counter, this switches directly on the quoted
     * field-name literal (the FIRST param), which Cucumber resolves as a normal
     * {string}. The SECOND param is the Scenario Outline placeholder value — used
     * as-is, no ScenarioContext.getTestData() lookup (Cucumber already substituted
     * the real Examples value before invoking this method).
     *
     * Emits a regex-style annotation (^...$ with capture groups) since it mixes a
     * literal quoted segment with an outline (.+) segment in the same step.
     */
    private String generateFieldIdentifiedMethod(String cucumberPattern, String methodName, List<String> paramNames, String annotation) {
        String fieldParamName = paramNames.get(0);
        String valueParamName = paramNames.size() > 1 ? paramNames.get(1) : "value";

        // Build the regex annotation: replace the single {string} with a capture
        // group for the literal field name, and (.+) stays as the outline capture.
        String regexPattern = "^" + cucumberPattern
                .replace("{string}", "\"([^\"]*)\"")
                + "$";
        // Escape any literal parentheses that aren't part of our two capture groups
        // (rare in these steps, but keep consistent with the rest of the generator).

        // Collect known field-name values seen across all occurrences (for switch cases)
        List<Set<String>> paramValuesList = patternParamValues.get(cucumberPattern);
        Set<String> fieldNameValues = (paramValuesList != null && !paramValuesList.isEmpty())
                ? paramValuesList.get(0)
                : Collections.emptySet();

        StringBuilder method = new StringBuilder();
        method.append("    // ⭐ Field-identified pattern: quoted field name + Scenario Outline value — order-independent, no counters\n");
        method.append("    @").append(annotation).append("(\"").append(regexPattern.replace("\"", "\\\"")).append("\")\n");
        method.append("    public void ").append(methodName).append("(String ").append(fieldParamName)
                .append(", String ").append(valueParamName).append(") {\n");
        method.append("        // '").append(valueParamName).append("' comes from the Examples table - use as-is, no lookup needed\n");
        method.append("        if (").append(valueParamName).append(".startsWith(\"\\\"\") && ").append(valueParamName).append(".endsWith(\"\\\"\")) {\n");
        method.append("            ").append(valueParamName).append(" = ").append(valueParamName)
                .append(".substring(1, ").append(valueParamName).append(".length() - 1);\n");
        method.append("        }\n\n");
        method.append("        switch (").append(fieldParamName).append(") {\n");
        for (String fieldName : fieldNameValues) {
            if (fieldName == null || fieldName.isBlank()) continue;
            method.append("            case \"").append(fieldName.replace("\"", "\\\"")).append("\":\n");
            method.append("                // TODO: implement action for field '").append(fieldName).append("' using ").append(valueParamName).append("\n");
            method.append("                break;\n");
        }
        method.append("            default:\n");
        method.append("                // Generic fallback: build a locator dynamically from the field name itself\n");
        method.append("                org.openqa.selenium.By genericField = org.openqa.selenium.By.xpath(\n");
        method.append("                        \"//input[contains(@placeholder,'\" + ").append(fieldParamName).append(" + \"') \" +\n");
        method.append("                                \"or contains(@name,'\" + ").append(fieldParamName).append(" + \"')]\"\n");
        method.append("                );\n");
        method.append("                log.warn(\"Extra unexpected field: \" + ").append(fieldParamName).append(");\n");
        method.append("                break;\n");
        method.append("        }\n");
        method.append("    }\n");

        return method.toString();
    }

    private String determineAnnotation(String pattern) {
        String lower = pattern.toLowerCase();
        if (lower.contains("click") || lower.contains("enter") || lower.contains("select")
                || lower.contains("type") || lower.contains("search") || lower.contains("add to cart")
                || lower.startsWith("user logs") || lower.startsWith("user enters")
                || lower.startsWith("user selects") || lower.startsWith("the user clicks")
                || lower.startsWith("the user removes") || lower.startsWith("the user attempts")
                || lower.startsWith("the user types") || lower.startsWith("homepage loads")
                || lower.startsWith("the homepage loads") || lower.startsWith("the system loads")
                || lower.startsWith("the system performs") || lower.startsWith("the selected companies")) {
            return "When";
        } else if (lower.contains("verify") || lower.contains("should be") || lower.contains("should display")
                || lower.contains("should load") || lower.contains("should never")
                || lower.contains("should update") || lower.contains("should remain")
                || lower.contains("is able to see") || lower.contains("able to see")
                || lower.startsWith("the system displays") || lower.startsWith("the system opens")
                || lower.startsWith("the system detects") || lower.startsWith("the overlay should")
                || lower.startsWith("the company is") || lower.startsWith("the selection is")
                || lower.startsWith("search results") || lower.startsWith("matching company results")
                || lower.startsWith("no search results")) {
            return "Then";
        }
        return "Given";
    }

    /**
     * Converts a Cucumber pattern to a valid Java method name (no digits at start, no duplicates)
     */
    private String toMethodName(String pattern) {
        // Remove {string} and (.+) placeholders and special characters
        String cleaned = pattern.replace("{string}", "Value")
                .replace("(.+)", "Value")
                .replaceAll("[^a-zA-Z0-9\\s]", "")
                .trim();

        String[] words = cleaned.split("\\s+");
        StringBuilder methodName = new StringBuilder();
        for (int i = 0; i < words.length && i < 8; i++) {
            if (words[i].isEmpty()) continue;
            if (i == 0) {
                // Ensure first char is a letter
                String first = words[i].toLowerCase();
                if (Character.isDigit(first.charAt(0))) {
                    first = "step" + first;
                }
                methodName.append(first);
            } else {
                methodName.append(words[i].substring(0, 1).toUpperCase())
                        .append(words[i].substring(1).toLowerCase());
            }
        }

        return methodName.length() == 0 ? "generatedStep" : methodName.toString();
    }

    private int countOccurrences(String str, String sub) {
        int count = 0, idx = 0;
        while ((idx = str.indexOf(sub, idx)) != -1) {
            count++;
            idx += sub.length();
        }
        return count;
    }

    private int countChar(String str, char c) {
        int count = 0;
        for (int i = 0; i < str.length(); i++) {
            if (str.charAt(i) == c) count++;
        }
        return count;
    }

    /**
     * Derives a meaningful Java variable name from the text before/after a {string} placeholder.
     */
    private String deriveParamName(String before, String after) {
        // Try to get the word(s) immediately before {string}
        String[] beforeWords = before.replaceAll("[^a-zA-Z0-9\\s]", "").trim().split("\\s+");
        String[] afterWords = after.replaceAll("[^a-zA-Z0-9\\s]", "").trim().split("\\s+");

        // Last word before the placeholder (most descriptive)
        String lastBefore = beforeWords.length > 0 ? beforeWords[beforeWords.length - 1].toLowerCase() : "";
        // First word after the placeholder
        String firstAfter = afterWords.length > 0 ? afterWords[0].toLowerCase() : "";

        // Skip prepositions/articles/action-verbs
        Set<String> skipWords = new HashSet<>(Arrays.asList(
                "a", "an", "the", "on", "in", "to", "from", "with", "and", "or", "as",
                "is", "are", "of", "for", "by", "at", "that", "than", "into", "user",
                "enters", "enter", "selects", "select", "types", "type", "clicks", "click",
                "searches", "search", "adds", "add", ""
        ));

        // If last before word is meaningful, use it
        if (!skipWords.contains(lastBefore) && lastBefore.length() > 1) {
            return toCamelCaseVar(lastBefore);
        }

        // Try second-to-last before word
        if (beforeWords.length >= 2) {
            String secondLast = beforeWords[beforeWords.length - 2].toLowerCase();
            if (!skipWords.contains(secondLast) && secondLast.length() > 1) {
                return toCamelCaseVar(secondLast);
            }
        }

        // Use the first after word
        if (!skipWords.contains(firstAfter) && firstAfter.length() > 1) {
            return toCamelCaseVar(firstAfter);
        }

        // Fallback
        return "value";
    }

    /**
     * Converts a word to a valid camelCase Java variable name.
     */
    private String toCamelCaseVar(String word) {
        if (word == null || word.isEmpty()) return "value";
        word = word.replaceAll("[^a-zA-Z0-9]", "");
        if (word.isEmpty()) return "value";
        if (Character.isDigit(word.charAt(0))) {
            word = "param" + word;
        }
        return word.substring(0, 1).toLowerCase() + word.substring(1);
    }

    /**
     * Converts an original quoted value to a valid Java identifier.
     */
    private String toValidJavaIdentifier(String original) {
        if (original == null || original.isEmpty()) return "value";

        // If already a valid camelCase/snake_case identifier, use as-is
        if (original.matches("[a-zA-Z_][a-zA-Z0-9_]*")) {
            return original;
        }

        // Remove leading special chars
        original = original.replaceAll("^[^a-zA-Z0-9]+", "");
        if (original.isEmpty()) return "value";

        // Convert to camelCase
        String[] words = original.split("[\\s_\\-]+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < words.length; i++) {
            String w = words[i].replaceAll("[^a-zA-Z0-9]", "");
            if (w.isEmpty()) continue;
            if (sb.length() == 0) {
                sb.append(w.substring(0, 1).toLowerCase()).append(w.substring(1));
            } else {
                sb.append(w.substring(0, 1).toUpperCase()).append(w.substring(1));
            }
        }

        String result = sb.toString();
        if (result.isEmpty()) return "value";
        if (Character.isDigit(result.charAt(0))) {
            result = "param" + result;
        }
        return result;
    }
}
