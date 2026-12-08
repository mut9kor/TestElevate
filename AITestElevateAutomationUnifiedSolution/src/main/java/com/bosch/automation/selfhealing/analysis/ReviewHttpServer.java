package com.bosch.automation.selfhealing.analysis;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * Tiny local HTTP server (JDK built-in com.sun.net.httpserver, no new dependency) that serves
 * Approve/Reject actions for heal-eligible pending fixes, plus an explicit /shutdown endpoint.
 * Starts enabled by default whenever a review report is generated; only /shutdown stops it —
 * no idle-timeout auto-kill.
 */
public class ReviewHttpServer {

    private static final Logger log = LoggerFactory.getLogger(ReviewHttpServer.class);

    private final HttpServer server;
    private final Map<String, PendingFix> pendingFixes;
    private final LocatorFixApplier applier = new LocatorFixApplier();

    public ReviewHttpServer(int port, Map<String, PendingFix> pendingFixes) throws IOException {
        this.pendingFixes = pendingFixes;
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/approve", this::handleApprove);
        server.createContext("/reject", this::handleReject);
        server.createContext("/shutdown", this::handleShutdown);
        server.setExecutor(Executors.newCachedThreadPool());
    }

    public void start() {
        server.start();
        log.info("[ReviewHttpServer] Started on port {}", server.getAddress().getPort());
    }

    /**
     * Gracefully shuts down the server (used for auto-shutdown timeout).
     */
    public void stopServer() {
        if (server != null && server.getAddress() != null) {
            log.info("[ReviewHttpServer] Shutting down...");
            server.stop(0);
            log.info("[ReviewHttpServer] Stopped.");
        }
    }

    private void handleApprove(HttpExchange exchange) throws IOException {
        String id = queryParam(exchange.getRequestURI(), "id");
        PendingFix fix = id == null ? null : pendingFixes.get(id);
        String message;
        if (fix == null) {
            message = "Unknown fix id: " + id;
        } else {
            // State machine: PENDING/REJECTED/REVERT_NEEDED/VERIFIED -> APPROVED -> write -> validate -> VERIFIED|REVERT_NEEDED
            // Re-approval from any prior state is always allowed.
            fix.status = "APPROVED";
            applier.applyAndValidate(fix);
            
            // Update the historical audit trail (pending-locator-fixes.json) with the new status
            Map<String, PendingFix> auditTrail = PendingFixStore.load();
            auditTrail.put(fix.id, fix);
            PendingFixStore.save(auditTrail);
            
            message = "Fix " + id + " -> " + fix.status;
        }
        respondHtml(exchange, message);
    }

    private void handleReject(HttpExchange exchange) throws IOException {
        String id = queryParam(exchange.getRequestURI(), "id");
        PendingFix fix = id == null ? null : pendingFixes.get(id);
        String message;
        if (fix == null) {
            message = "Unknown fix id: " + id;
        } else {
            fix.status = "REJECTED";
            
            // Update the historical audit trail (pending-locator-fixes.json) with the new status
            Map<String, PendingFix> auditTrail = PendingFixStore.load();
            auditTrail.put(fix.id, fix);
            PendingFixStore.save(auditTrail);
            
            message = "Fix " + id + " -> REJECTED";
        }
        respondHtml(exchange, message);
    }

    private void handleShutdown(HttpExchange exchange) throws IOException {
        respondHtml(exchange, "Review server shutting down. The report file remains viewable statically.");
        // Stop after the response is flushed; do not touch pending-locator-fixes.json (per design: shutdown just stops the server).
        new Thread(() -> {
            try { Thread.sleep(300); } catch (InterruptedException ignored) {}
            server.stop(0);
            log.info("[ReviewHttpServer] Stopped via /shutdown.");
        }).start();
    }

    private void respondHtml(HttpExchange exchange, String message) throws IOException {
        String html = "<!DOCTYPE html><html><body style='background:#1c1f27;color:#e8e8e8;font-family:Segoe UI,Arial,sans-serif;padding:40px;'>"
                + "<h2>" + escape(message) + "</h2>"
                + "<p><a style='color:#3aa0ff;' href='javascript:history.back()'>Go back</a></p>"
                + "</body></html>";
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String queryParam(URI uri, String key) {
        String query = uri.getQuery();
        if (query == null) return null;
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq < 0) continue;
            if (pair.substring(0, eq).equals(key)) return pair.substring(eq + 1);
        }
        return null;
    }

    private static String escape(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
