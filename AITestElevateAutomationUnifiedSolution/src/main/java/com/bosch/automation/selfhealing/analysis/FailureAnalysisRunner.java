package com.bosch.automation.selfhealing.analysis;

import com.bosch.automation.utilities.ApplicationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Desktop;
import java.io.File;

/**
 * Entry point for the Failure Analysis / Review Dashboard workflow.
 * <p>
 * Trigger mode is controlled by test.properties (Failure_Analysis_Trigger=manual|auto) — this
 * class implements the shared code path used both by:
 *  - manual: {@code mvn exec:java -Dexec.mainClass=com.bosch.automation.selfhealing.analysis.FailureAnalysisRunner}
 *  - auto: invoked from a Cucumber @AfterAll-style hook when Failure_Analysis_Trigger=auto
 * 
 * When run via Maven exec:java, server auto-shuts down after user closes the browser or after 5 minutes (whichever comes first).
 */
public class FailureAnalysisRunner {

    private static final Logger log = LoggerFactory.getLogger(FailureAnalysisRunner.class);
    private static final ApplicationProperties properties = new ApplicationProperties();
    private static ReviewHttpServer currentServer = null;
    private static final int AUTO_SHUTDOWN_TIMEOUT_SECONDS = 300; // 5 minutes

    public static void main(String[] args) {
        run(parseSource(args));
        // Keep the JVM alive for the server, but add shutdown hook
        addShutdownHook();
    }

    /** Runs analysis + report generation + review server startup. Safe to call repeatedly. */
    public static void run() {
        run(FailureAnalyzer.Source.CUCUMBER);
    }

    /** Same pipeline, reading failed steps from the given report source (Cucumber or Playwright). */
    public static void run(FailureAnalyzer.Source source) {
        log.info("[FailureAnalysisRunner] Analysing {} results.", source);

        FailureAnalyzer analyzer = new FailureAnalyzer(source);
        FailureAnalyzer.AnalysisResult result = analyzer.analyze();

        // Break down by category so "1 self-healed" isn't confused with "1 genuine failure" —
        // HEALED_TRANSIENT/PAGE_MISMATCH-via-heal entries mean the test PASSED but a locator
        // still needs a permanent code fix; only UNHANDLED_FAILURE/HEALING_FAILED are real bugs.
        long healedCount = result.failures.stream().filter(cf -> cf.category == FailureCategory.HEALED_TRANSIENT).count();
        long pageMismatchCount = result.failures.stream().filter(cf -> cf.category == FailureCategory.PAGE_MISMATCH).count();
        long healingFailedCount = result.failures.stream().filter(cf -> cf.category == FailureCategory.HEALING_FAILED).count();
        long unhandledCount = result.failures.stream().filter(cf -> cf.category == FailureCategory.UNHANDLED_FAILURE).count();

        log.info("[FailureAnalysisRunner] Analysis complete — {} self-healed (test passed, locator needs permanent fix), "
                        + "{} page-mismatch, {} healing-failed (no fallback), {} genuinely unhandled failures. "
                        + "{} pending fix candidate(s) awaiting review.",
                healedCount, pageMismatchCount, healingFailedCount, unhandledCount, result.pendingFixes.size());

        int port = parsePort();
        String reportPath;
        try {
            reportPath = ReviewReportGenerator.generate(result, port);
        } catch (Exception e) {
            log.error("[FailureAnalysisRunner] Report generation failed", e);
            return;
        }
        log.info("[FailureAnalysisRunner] Review report generated: {}", reportPath);

        try {
            ReviewHttpServer server = new ReviewHttpServer(port, result.pendingFixes);
            server.start();
            currentServer = server;
            log.info("[FailureAnalysisRunner] Review server started on port {} (auto-shutdown in {} seconds or click 'Shutdown review server' link).",
                    port, AUTO_SHUTDOWN_TIMEOUT_SECONDS);
            
            // Auto-shutdown after timeout
            startAutoShutdownTimer(server);
        } catch (Exception e) {
            log.warn("[FailureAnalysisRunner] Could not start review server on port {}: {}", port, e.getMessage());
        }

        openInBrowser(reportPath);
    }

    /** Called by Failure_Analysis_Trigger=auto path (e.g. a Cucumber @AfterAll hook) — a no-op if trigger is manual. */
    public static void runIfAutoTriggered() {
        String trigger = properties.readProperty("Failure_Analysis_Trigger");
        if ("auto".equalsIgnoreCase(trigger)) {
            run();
        } else {
            log.debug("[FailureAnalysisRunner] Failure_Analysis_Trigger='{}' — skipping automatic run (use the manual Maven goal instead).", trigger);
        }
    }

    /** Starts a timer that auto-shuts down the server after timeout (for Maven exec mode). */
    private static void startAutoShutdownTimer(ReviewHttpServer server) {
        new Thread(() -> {
            try {
                log.debug("[FailureAnalysisRunner] Auto-shutdown timer started: {} seconds", AUTO_SHUTDOWN_TIMEOUT_SECONDS);
                Thread.sleep(AUTO_SHUTDOWN_TIMEOUT_SECONDS * 1000L);
                log.info("[FailureAnalysisRunner] Auto-shutdown timeout reached, stopping server...");
                server.stopServer();
            } catch (InterruptedException ignored) {
                log.debug("[FailureAnalysisRunner] Auto-shutdown timer interrupted (manual shutdown)");
            }
        }, "AutoShutdownTimer").start();
    }

    /** Adds a JVM shutdown hook to gracefully stop the server. */
    private static void addShutdownHook() {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (currentServer != null) {
                log.info("[FailureAnalysisRunner] JVM shutting down, stopping server...");
                try {
                    currentServer.stopServer();
                } catch (Exception e) {
                    log.warn("[FailureAnalysisRunner] Error stopping server during shutdown: {}", e.getMessage());
                }
            }
        }, "ServerShutdownHook"));
    }

    /** Reads --source=playwright|cucumber (or -DfailureAnalysis.source=...). Defaults to Cucumber. */
    static FailureAnalyzer.Source parseSource(String[] args) {
        String value = System.getProperty("failureAnalysis.source");
        if (args != null) {
            for (String arg : args) {
                if (arg != null && arg.startsWith("--source=")) value = arg.substring("--source=".length());
            }
        }
        return "playwright".equalsIgnoreCase(value == null ? "" : value.trim())
                ? FailureAnalyzer.Source.PLAYWRIGHT
                : FailureAnalyzer.Source.CUCUMBER;
    }

    private static int parsePort() {
        try {
            return Integer.parseInt(properties.readProperty("Review_Server_Port"));
        } catch (Exception e) {
            return 9099;
        }
    }

    private static void openInBrowser(String reportPath) {
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(new File(reportPath).toURI());
            }
        } catch (Exception e) {
            log.debug("Could not auto-open report in browser: {}", e.getMessage());
        }
    }
}
