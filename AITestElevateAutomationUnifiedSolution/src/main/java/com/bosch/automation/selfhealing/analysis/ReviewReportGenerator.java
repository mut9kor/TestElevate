package com.bosch.automation.selfhealing.analysis;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * Renders Reports/healing-review-&lt;timestamp&gt;.html — a dark, Extent-Spark-like themed dashboard
 * with four sections: Auto-Fix Candidates (interactive, Approve/Reject links), Page-Mismatch /
 * Navigation Bugs (read-only), Healing Failed - No Fallback Found (read-only), and Unhandled
 * Bugs/Env Failures (read-only). Screenshots are embedded directly from the healing-log
 * "screenshot" field when present.
 */
public class ReviewReportGenerator {

    public static String generate(FailureAnalyzer.AnalysisResult result, int serverPort) {
        String fileName = "Reports/healing-review-" + new SimpleDateFormat("dd_MM_yyyy_HH_mm_ss").format(new Date()) + ".html";
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html><head><meta charset='utf-8'><title>Self-Healing Review Dashboard</title>");
        html.append(style());
        html.append("</head><body>");
        html.append("<div class='topbar'><h1>⚡ Self-Healing Review Dashboard</h1>")
            .append("<form class='inline' method='post' action='http://127.0.0.1:").append(serverPort)
            .append("/shutdown'><button type='submit' class='shutdown-link'>Shutdown review server</button></form></div>");

        html.append("<h2>Auto-Fix Candidates</h2>");
        List<PendingFix> fixes = new java.util.ArrayList<>(result.pendingFixes.values());
        if (fixes.isEmpty()) {
            html.append("<p class='empty'>No auto-fix candidates.</p>");
        } else {
            for (PendingFix f : fixes) {
                html.append(renderFixCard(f, serverPort));
            }
        }

        html.append("<h2>Page-Mismatch / Navigation Bugs <span class='readonly-badge'>read-only</span></h2>");
        appendFailureSection(html, result, FailureCategory.PAGE_MISMATCH);

        html.append("<h2>Healing Failed — No Fallback Found <span class='readonly-badge'>read-only</span></h2>");
        appendHealingFailedSection(html, result);

        html.append("<h2>Unhandled Bugs / Env Failures <span class='readonly-badge'>read-only</span></h2>");
        appendFailureSection(html, result, FailureCategory.UNHANDLED_FAILURE);

        html.append("</body></html>");

        try {
            Path path = Paths.get(fileName);
            if (path.getParent() != null) Files.createDirectories(path.getParent());
            Files.write(path, html.toString().getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return fileName;
    }

    private static void appendFailureSection(StringBuilder html, FailureAnalyzer.AnalysisResult result, FailureCategory category) {
        boolean any = false;
        for (FailureAnalyzer.ClassifiedFailure cf : result.failures) {
            if (cf.category != category) continue;
            any = true;
            html.append("<div class='card readonly'>")
                .append("<div class='card-row'><b>Browser:</b> ").append(esc(cf.step.browser)).append("</div>")
                .append("<div class='card-row'><b>Feature:</b> ").append(esc(cf.step.feature)).append("</div>")
                .append("<div class='card-row'><b>Scenario:</b> ").append(esc(cf.step.scenario)).append("</div>")
                .append("<div class='card-row'><b>Step:</b> ").append(esc(cf.step.stepName)).append("</div>")
                .append("<div class='card-row'><b>Status:</b> ").append(esc(cf.step.status)).append("</div>");
            if (cf.step.errorMessage != null && !cf.step.errorMessage.isEmpty()) {
                html.append("<div class='card-row error'><b>Error:</b> <pre>").append(esc(cf.step.errorMessage)).append("</pre></div>");
            }
            if (cf.matchedHealing != null) {
                html.append("<div class='card-row'><b>Healing Reason:</b> ").append(esc(cf.matchedHealing.healingReason)).append("</div>");
            }
            if (cf.screenshot != null && !cf.screenshot.isEmpty()) {
                html.append("<div class='card-row'><img class='shot' src='../").append(esc(cf.screenshot)).append("'/></div>");
            }
            html.append("</div>");
        }
        if (!any) html.append("<p class='empty'>None.</p>");
    }

    /**
     * Renders FailureCategory.HEALING_FAILED entries — self-healing was attempted but no fallback
     * locator was ever found (healing-failed-log.json). Unlike appendFailureSection, this does NOT
     * assume cf.step is populated: entries added directly from the healing-failed-log iteration in
     * FailureAnalyzer (i.e. the underlying scenario ultimately passed via a later retry/fallback
     * and so never shows up as a Cucumber "failed" step) only have cf.matchedHealing/cf.screenshot
     * set. Read-only — there's no proposedLocator to approve since healing found nothing.
     */
    private static void appendHealingFailedSection(StringBuilder html, FailureAnalyzer.AnalysisResult result) {
        boolean any = false;
        for (FailureAnalyzer.ClassifiedFailure cf : result.failures) {
            if (cf.category != FailureCategory.HEALING_FAILED) continue;
            any = true;
            html.append("<div class='card readonly'>");
            if (cf.step != null) {
                html.append("<div class='card-row'><b>Browser:</b> ").append(esc(cf.step.browser)).append("</div>")
                    .append("<div class='card-row'><b>Feature:</b> ").append(esc(cf.step.feature)).append("</div>")
                    .append("<div class='card-row'><b>Scenario:</b> ").append(esc(cf.step.scenario)).append("</div>")
                    .append("<div class='card-row'><b>Step:</b> ").append(esc(cf.step.stepName)).append("</div>");
                if (cf.step.errorMessage != null && !cf.step.errorMessage.isEmpty()) {
                    html.append("<div class='card-row error'><b>Error:</b> <pre>").append(esc(cf.step.errorMessage)).append("</pre></div>");
                }
            }
            if (cf.matchedHealing != null) {
                html.append("<div class='card-row'><b>Element:</b> ").append(esc(cf.matchedHealing.element)).append("</div>")
                    .append("<div class='card-row'><b>Page:</b> ").append(esc(cf.matchedHealing.page)).append("</div>")
                    .append("<div class='card-row'><b>Failed Locator:</b> <code>").append(esc(cf.matchedHealing.failed)).append("</code></div>")
                    .append("<div class='card-row'><b>Healing Reason:</b> ").append(esc(cf.matchedHealing.healingReason)).append("</div>");
            }
            if (cf.screenshot != null && !cf.screenshot.isEmpty()) {
                html.append("<div class='card-row'><img class='shot' src='../").append(esc(cf.screenshot)).append("'/></div>");
            }
            html.append("</div>");
        }
        if (!any) html.append("<p class='empty'>None.</p>");
    }

    private static String renderFixCard(PendingFix f, int serverPort) {
        StringBuilder sb = new StringBuilder();
        String statusClass = "status-" + f.status.toLowerCase();
        sb.append("<div class='card fix ").append(statusClass).append("'>")
          .append("<div class='card-row'><b>Element:</b> ").append(esc(f.element)).append("</div>");
        if (f.browser != null && !f.browser.isEmpty()) {
            sb.append("<div class='card-row'><b>Browser:</b> ").append(esc(f.browser)).append("</div>");
        }
        if (f.feature != null && !f.feature.isEmpty()) {
            sb.append("<div class='card-row'><b>Feature:</b> ").append(esc(f.feature)).append("</div>");
        }
        if (f.scenario != null && !f.scenario.isEmpty()) {
            sb.append("<div class='card-row'><b>Scenario:</b> ").append(esc(f.scenario)).append("</div>");
        }
        sb.append("<div class='card-row'><b>Page:</b> ").append(esc(f.page)).append("</div>")
          .append("<div class='card-row'><b>Failed Locator:</b> <code>").append(esc(f.failedLocator)).append("</code></div>")
          .append("<div class='card-row'><b>Proposed Locator:</b> <code>").append(esc(f.proposedLocator)).append("</code></div>")
          .append("<div class='card-row'><b>Occurrences:</b> ").append(f.occurrences).append("</div>")
          .append("<div class='card-row'><b>Status:</b> <span class='badge ").append(statusClass).append("'>").append(f.status).append("</span></div>")
          .append("<div class='card-row'><b>First/Last Seen:</b> ").append(esc(f.firstSeen)).append(" / ").append(esc(f.lastSeen)).append("</div>");
        if (f.screenshot != null && !f.screenshot.isEmpty()) {
            sb.append("<div class='card-row'><img class='shot' src='../").append(esc(f.screenshot)).append("'/></div>");
        }
        sb.append("<div class='card-row actions'>")
          .append("<a class='btn approve' href='http://localhost:").append(serverPort).append("/approve?id=").append(f.id).append("'>Approve</a> ")
          .append("<a class='btn reject' href='http://localhost:").append(serverPort).append("/reject?id=").append(f.id).append("'>Reject</a>")
          .append("</div>");
        sb.append("</div>");
        return sb.toString();
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String style() {
        return "<style>" +
                "body{background:#1c1f27;color:#e8e8e8;font-family:Segoe UI,Arial,sans-serif;margin:0;padding:20px;}" +
                ".topbar{display:flex;justify-content:space-between;align-items:center;border-bottom:2px solid #333;padding-bottom:10px;margin-bottom:20px;}" +
                "h1{color:#FFA500;font-size:22px;margin:0;}" +
                "h2{color:#00b3a4;border-bottom:1px solid #333;padding-bottom:6px;margin-top:32px;}" +
                ".shutdown-link{color:#ff6666;text-decoration:none;font-weight:bold;border:1px solid #ff6666;padding:6px 12px;border-radius:4px;}" +
                ".shutdown-link:hover{background:#ff6666;color:#1c1f27;}" +
                ".readonly-badge{font-size:11px;background:#555;color:#ddd;padding:2px 8px;border-radius:10px;margin-left:8px;}" +
                ".card{background:#262b36;border:1px solid #333;border-radius:6px;padding:14px;margin-bottom:12px;}" +
                ".card.readonly{border-left:4px solid #888;}" +
                ".card.fix{border-left:4px solid #FFA500;}" +
                ".card.fix.status-verified{border-left-color:#4CAF50;}" +
                ".card.fix.status-revert_needed{border-left-color:#DC143C;}" +
                ".card.fix.status-approved{border-left-color:#3aa0ff;}" +
                ".card.fix.status-rejected{border-left-color:#777;opacity:0.6;}" +
                ".card-row{margin:4px 0;font-size:13px;}" +
                ".card-row.error pre{white-space:pre-wrap;color:#ff8080;background:#1a1a1a;padding:8px;border-radius:4px;}" +
                "code{background:#1a1a1a;padding:2px 4px;border-radius:3px;color:#9cdcfe;}" +
                ".badge{padding:2px 8px;border-radius:10px;font-size:11px;font-weight:bold;}" +
                ".badge.status-pending{background:#555;}" +
                ".badge.status-approved{background:#3aa0ff;color:#000;}" +
                ".badge.status-verified{background:#4CAF50;color:#000;}" +
                ".badge.status-revert_needed{background:#DC143C;}" +
                ".badge.status-rejected{background:#777;}" +
                ".btn{display:inline-block;padding:6px 14px;border-radius:4px;text-decoration:none;font-weight:bold;margin-right:8px;}" +
                ".btn.approve{background:#4CAF50;color:#000;}" +
                ".btn.reject{background:#DC143C;color:#fff;}" +
                ".shot{max-width:320px;border:1px solid #444;border-radius:4px;margin-top:6px;}" +
                ".empty{color:#888;font-style:italic;}" +
                "</style>";
    }
}





