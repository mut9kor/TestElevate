package com.bosch.automation.selfhealing.analysis;

import org.json.JSONArray;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Loads/merges/saves Reports/pending-locator-fixes.json.
 * Entries are keyed by element+page+failedLocator+proposedLocator so repeat occurrences across
 * analysis runs are merged (occurrence count bumped, lastSeen updated) instead of duplicated.
 * Approved/rejected/verified entries are never silently reset by a later run.
 */
public class PendingFixStore {

    private static final Logger log = LoggerFactory.getLogger(PendingFixStore.class);
    public static final String PENDING_FIX_FILE = "Reports/pending-locator-fixes.json";

    public static Map<String, PendingFix> load() {
        Map<String, PendingFix> byId = new LinkedHashMap<>();
        Path path = Paths.get(PENDING_FIX_FILE);
        if (!Files.exists(path)) return byId;
        try {
            String content = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
            if (content.isBlank()) return byId;
            JSONArray arr = new JSONArray(content);
            for (int i = 0; i < arr.length(); i++) {
                PendingFix f = PendingFix.fromJson(arr.getJSONObject(i));
                byId.put(f.id, f);
            }
        } catch (Exception e) {
            log.warn("Could not load {}: {}", PENDING_FIX_FILE, e.getMessage());
        }
        return byId;
    }

    public static void save(Map<String, PendingFix> byId) {
        try {
            Path path = Paths.get(PENDING_FIX_FILE);
            if (path.getParent() != null) Files.createDirectories(path.getParent());
            JSONArray arr = new JSONArray();
            byId.values().forEach(f -> arr.put(f.toJson()));
            Files.write(path, arr.toString(2).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            log.warn("Could not save {}: {}", PENDING_FIX_FILE, e.getMessage());
        }
    }

    /**
     * Merges a newly-detected candidate into the store: bumps occurrences/lastSeen if the key
     * already exists (preserving its current status — APPROVED/VERIFIED/REJECTED/REVERT_NEEDED
     * are never reset), otherwise inserts a new PENDING entry.
     */
    public static void merge(Map<String, PendingFix> byId, String element, String page,
                              String failedLocator, String proposedLocator, String healingReason,
                              String timestamp, String screenshot, String browser, String scenario,
                              String feature, String errorMessage) {
        String id = PendingFix.buildKey(element, page, failedLocator, proposedLocator);
        PendingFix existing = byId.get(id);
        if (existing != null) {
            existing.occurrences++;
            existing.lastSeen = timestamp;
            if ((existing.screenshot == null || existing.screenshot.isEmpty()) && screenshot != null) {
                existing.screenshot = screenshot;
            }
            if ((existing.errorMessage == null || existing.errorMessage.isEmpty()) && errorMessage != null) {
                existing.errorMessage = errorMessage;
            }
            if (existing.scenario == null && scenario != null) existing.scenario = scenario;
            if (existing.feature == null && feature != null) existing.feature = feature;
            if (existing.browser == null && browser != null) existing.browser = browser;
            return;
        }
        PendingFix f = new PendingFix();
        f.id = id;
        f.element = element;
        f.page = page;
        f.failedLocator = failedLocator;
        f.proposedLocator = proposedLocator;
        f.healingReason = healingReason;
        f.status = "PENDING";
        f.occurrences = 1;
        f.firstSeen = timestamp;
        f.lastSeen = timestamp;
        f.screenshot = screenshot;
        f.browser = browser;
        f.scenario = scenario;
        f.feature = feature;
        f.errorMessage = errorMessage;
        f.framework = PendingFix.detectFramework(failedLocator, proposedLocator, feature);
        byId.put(id, f);
    }
}

