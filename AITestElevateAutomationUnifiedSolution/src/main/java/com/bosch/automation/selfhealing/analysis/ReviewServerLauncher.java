package com.bosch.automation.selfhealing.analysis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/**
 * Standalone entry point for the review HTTP server, launched as a SEPARATE detached JVM process
 * by {@link FailureAnalysisRunner} (via ProcessBuilder).
 * <p>
 * Why a separate process: {@link com.sun.net.httpserver.HttpServer} creates its own internal
 * dispatcher thread that is NOT a daemon thread and has no public API to make it one. If the
 * server ran in-process with `mvn exec:java`, that non-daemon thread would keep the whole Maven
 * JVM alive forever — so `mvn exec:java@failure-analysis` (and the .bat/.sh wrapper calling it)
 * would never return, even after making the executor's threads daemon.
 * <p>
 * Running the server in its own process lets `mvn exec:java` (and the calling script) return
 * immediately after generating the report, while this separate process keeps serving
 * Approve/Reject/Shutdown requests until /shutdown is hit or the process is killed.
 */
public class ReviewServerLauncher {

    private static final Logger log = LoggerFactory.getLogger(ReviewServerLauncher.class);

    public static void main(String[] args) {
        int port = 9099;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException ignored) {
                // keep default
            }
        }
        Map<String, PendingFix> pendingFixes = PendingFixStore.load();
        try {
            ReviewHttpServer server = new ReviewHttpServer(port, pendingFixes);
            server.start();
            log.info("[ReviewServerLauncher] Review server running standalone on port {} (Ctrl+C or /shutdown to stop).", port);
        } catch (Exception e) {
            log.error("[ReviewServerLauncher] Could not start review server on port {}: {}", port, e.getMessage());
            System.exit(1);
        }
        // Keep this dedicated process alive; ReviewHttpServer.handleShutdown() calls server.stop(0)
        // and then this process should exit naturally since the HttpServer's threads are the only
        // thing keeping it running.
    }
}

