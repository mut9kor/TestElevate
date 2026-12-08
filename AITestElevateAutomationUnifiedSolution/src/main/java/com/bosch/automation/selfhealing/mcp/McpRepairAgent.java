package com.bosch.automation.selfhealing.mcp;

import com.bosch.automation.selfhealing.analysis.AriaXPath;
import com.bosch.automation.selfhealing.analysis.PlaywrightLocatorConverter;
import com.bosch.automation.utilities.ApplicationProperties;
import org.json.JSONArray;
import org.json.JSONObject;
import org.openqa.selenium.By;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.HasCapabilities;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.WrapsDriver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * MCP Repair Agent - LAST RESORT healing for Selenium, invoked only after the static and
 * context-based fallbacks fail. Java twin of src/test/playwright/framework/selfhealing/McpRepairAgent.ts:
 * <pre>
 *   initialize -> (select Selenium's tab | browser_navigate) -> browser_snapshot
 *   -> "- role "name" [ref=eN]" lines matching the element name
 *   -> candidates: real id / data-testid / name read via browser_evaluate(ref)  (preferred)
 *                  role+name converted Playwright -> XPath                       (fallback)
 *   -> first candidate that finds exactly 1 displayed element in Selenium wins
 * </pre>
 *
 * <b>Attach mode</b> ({@code MCP_Attach_To_Test_Browser=true}, default): for local Chrome/Edge the
 * MCP server is started with {@code --cdp-endpoint} on the browser Selenium is driving
 * ({@code goog:chromeOptions.debuggerAddress}), so the snapshot comes from the same window, cookies
 * and login. The test page is never navigated, closed or clicked by MCP.
 * One MCP server per browser (free port each) - safe for parallel runs. Servers start lazily at
 * the first heal and are stopped via {@link #stopFor(WebDriver)} / {@link #stopAll()}.
 * <p>
 * <b>Standalone mode</b> (flag false, Safari/Firefox, remote Grid): one shared MCP browser started
 * from mcp.json (incl. proxy) that navigates to the current URL - no login state.
 * <p>
 * Configuration (test.properties): Enable_MCP_Repair, MCP_Attach_To_Test_Browser,
 * MCP_Server_Url (host / standalone port), MCP_Headless (standalone only).
 */
public class McpRepairAgent {

    private static final Logger log = LoggerFactory.getLogger(McpRepairAgent.class);

    private static final String DEFAULT_MCP_URL = "http://localhost:3000";
    private static final String STANDALONE_KEY = "standalone";
    private static final String PROTOCOL_VERSION = "2024-11-05";
    private static final Duration RPC_TIMEOUT = Duration.ofSeconds(60);
    private static final long STARTUP_TIMEOUT_MS = 30_000;

    /**
     * Node binds "localhost" to the IPv6 loopback (::1) only, while the JDK's HttpClient dials the
     * IPv4 loopback first - the handshake then dies with ConnectException and MCP healing is silently
     * skipped. Everything (server bind address, readiness probe and client URL) therefore uses the
     * explicit IPv4 loopback.
     */
    private static final String LOOPBACK = "127.0.0.1";

    /** mcp.json flags that must not reach an attached (CDP) server: flag -> takes a value. */
    private static final Map<String, Boolean> ATTACH_STRIPPED_FLAGS = new HashMap<>();

    static {
        ATTACH_STRIPPED_FLAGS.put("--browser", true);
        ATTACH_STRIPPED_FLAGS.put("--headless", false);
        ATTACH_STRIPPED_FLAGS.put("--viewport-size", true);   // would resize the test's window
        ATTACH_STRIPPED_FLAGS.put("--proxy-server", true);    // Selenium's Chrome already has its proxy
        ATTACH_STRIPPED_FLAGS.put("--proxy-bypass", true);
        ATTACH_STRIPPED_FLAGS.put("--save-session", false);
        ATTACH_STRIPPED_FLAGS.put("--user-data-dir", true);
        ATTACH_STRIPPED_FLAGS.put("--isolated", false);
        ATTACH_STRIPPED_FLAGS.put("--storage-state", true);
        ATTACH_STRIPPED_FLAGS.put("--device", true);
        ATTACH_STRIPPED_FLAGS.put("--port", true);
        ATTACH_STRIPPED_FLAGS.put("--cdp-endpoint", true);
    }

    private static final Pattern SNAPSHOT_LINE =
            Pattern.compile("^\\s*-\\s*([a-zA-Z]+)\\s+\"((?:[^\"\\\\]|\\\\.)*)\"(.*)$");
    private static final Pattern REF = Pattern.compile("\\[ref=([^\\]]+)\\]");
    private static final Pattern FLAT_JSON = Pattern.compile("\\{[^{}]*\\}");
    private static final Pattern TAB_LINE = Pattern.compile("^\\s*-\\s*(\\d+)\\s*:?(.*)$");

    private static final String READ_ATTRIBUTES_FN =
            "(element) => ({ id: element.id || '', testid: element.getAttribute('data-testid') || '', "
                    + "test: element.getAttribute('data-test') || '', name: element.getAttribute('name') || '', "
                    + "tag: (element.tagName || '').toLowerCase() })";

    private static final Map<String, McpServer> SERVERS = new ConcurrentHashMap<>();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .proxy(HttpClient.Builder.NO_PROXY)          // MCP is always on localhost
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(McpRepairAgent::stopAll, "McpServerShutdown"));
    }

    /* ================================================================== */
    /* per-browser server handle                                           */
    /* ================================================================== */

    /** One running MCP server and its JSON-RPC session. */
    public static final class McpServer {
        final String key;
        final boolean attached;
        String baseUrl;           // may be switched to the other loopback family once
        final int port;
        Process process;          // null when reusing an externally started server
        String sessionId;
        boolean initialised;
        boolean evaluateSupportsRef;
        String tabsTool;          // browser_tabs (new) | browser_tab_list (old) | null
        boolean loopbackRetried;
        final AtomicInteger nextId = new AtomicInteger(1);

        McpServer(String key, boolean attached, String host, int port) {
            this.key = key;
            this.attached = attached;
            this.port = port;
            this.baseUrl = "http://" + host + ":" + port;
        }

        /** Switches between 127.0.0.1 and [::1] once, for servers that bound the other family. */
        boolean switchLoopback() {
            if (loopbackRetried) return false;
            loopbackRetried = true;
            if (baseUrl.contains("//" + LOOPBACK + ":")) {
                baseUrl = "http://[::1]:" + port;
                return true;
            }
            if (baseUrl.contains("//[::1]:")) {
                baseUrl = "http://" + LOOPBACK + ":" + port;
                return true;
            }
            return false;
        }

        boolean alive() {
            return process == null ? isListening(port) : process.isAlive();
        }
    }

    /* ================================================================== */
    /* public API                                                          */
    /* ================================================================== */

    /**
     * Attempts to repair a failed locator using the Playwright MCP server.
     *
     * @return a healed By validated in Selenium (exactly 1 displayed element), or null
     */
    public static By tryMcpRepair(WebDriver driver, By failedLocator, String elementName,
                                  String a11ySnapshotJson) {
        try {
            log.info("  🤖 MCP Repair Agent invoked for: {} [{}]", elementName, failedLocator);

            McpServer server = ensureServer(driver);
            if (server == null) {
                log.info("  MCP server unavailable - skipping MCP repair");
                return null;
            }

            String currentUrl = driver.getCurrentUrl();
            if (server.attached) {
                selectSeleniumTab(server, currentUrl);
            } else {
                callTool(server, "browser_navigate", new JSONObject().put("url", currentUrl));
            }

            String snapshot = textOf(callTool(server, "browser_snapshot", new JSONObject()));
            List<Suggestion> suggestions = suggestionsFrom(snapshot, elementName);
            log.info("  MCP snapshot: {} candidate element(s) for '{}' ({} mode)",
                    suggestions.size(), elementName, server.attached ? "attached" : "standalone");

            Set<String> tried = new HashSet<>();
            for (Suggestion suggestion : suggestions) {
                for (By candidate : candidatesFor(server, suggestion)) {
                    String key = candidate.toString();
                    if (!tried.add(key) || key.equals(failedLocator.toString())) continue;
                    if (isUniqueAndDisplayed(driver, candidate)) {
                        log.info("  ✅ MCP HEALED: {} → {}", failedLocator, candidate);
                        return candidate;
                    }
                }
            }

            log.info("  MCP returned no usable suggestion");
            return null;

        } catch (Exception e) {
            log.warn("  MCP repair error: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Returns a ready MCP server for this driver: attached to its browser over CDP when possible,
     * otherwise the shared standalone server. Starts it on first use.
     */
    public static synchronized McpServer ensureServer(WebDriver driver) {
        String debuggerAddress = attachMode() ? debuggerAddressOf(driver) : null;
        String key = debuggerAddress != null ? debuggerAddress : STANDALONE_KEY;

        McpServer existing = SERVERS.get(key);
        if (existing != null && existing.alive()) return existing;
        if (existing != null) {
            SERVERS.remove(key);
            stop(existing);
        }

        McpServer server = debuggerAddress != null
                ? startAttached(debuggerAddress)
                : startStandalone();
        if (server == null) return null;

        try {
            initialise(server);
        } catch (Exception e) {
            log.warn("  MCP initialise failed on {}: {}", server.baseUrl, e.getMessage());
            stop(server);
            return null;
        }
        SERVERS.put(key, server);
        return server;
    }

    /** Stops the MCP server attached to this driver's browser (call before driver.quit()). */
    public static void stopFor(WebDriver driver) {
        if (driver == null || SERVERS.isEmpty()) return;
        String address;
        try {
            address = debuggerAddressOf(driver);
        } catch (Exception e) {
            return; // driver already gone
        }
        if (address == null) return;
        McpServer server = SERVERS.remove(address);
        if (server != null) stop(server);
    }

    /** Stops every MCP server this JVM started (suite end / shutdown hook). */
    public static void stopAll() {
        for (String key : new ArrayList<>(SERVERS.keySet())) {
            McpServer server = SERVERS.remove(key);
            if (server != null) stop(server);
        }
    }

    /* ---- backward-compatible wrappers for older callers ---- */

    /** Starts (or reuses) the standalone MCP server. */
    public static synchronized boolean startMcpServer() {
        McpServer existing = SERVERS.get(STANDALONE_KEY);
        if (existing != null && existing.alive()) return true;
        McpServer server = startStandalone();
        if (server == null) return false;
        SERVERS.put(STANDALONE_KEY, server);
        return true;
    }

    public static void stopMcpServer() {
        stopAll();
    }

    public static boolean isServerRunning() {
        for (McpServer server : SERVERS.values()) {
            if (server.alive()) return true;
        }
        return false;
    }

    public static boolean isServerAvailable() {
        return isServerRunning() || isListening(standalonePort());
    }

    /* ================================================================== */
    /* browser / capabilities                                              */
    /* ================================================================== */

    /**
     * CDP address ("localhost:PORT") of the Chrome/Edge that Selenium drives, or null
     * (Safari, Firefox, remote Grid - no local DevTools endpoint).
     */
    public static String debuggerAddressOf(WebDriver driver) {
        WebDriver d = driver;
        while (d instanceof WrapsDriver) {
            WebDriver inner = ((WrapsDriver) d).getWrappedDriver();
            if (inner == null || inner == d) break;
            d = inner;
        }
        if (!(d instanceof HasCapabilities)) return null;
        Capabilities caps = ((HasCapabilities) d).getCapabilities();
        for (String option : Arrays.asList("goog:chromeOptions", "ms:edgeOptions")) {
            Object value = caps.getCapability(option);
            if (value instanceof Map) {
                Object address = ((Map<?, ?>) value).get("debuggerAddress");
                if (address != null && !address.toString().isBlank()) {
                    String a = address.toString().trim();
                    // Only a local endpoint can be attached to from this machine.
                    if (a.startsWith("localhost:") || a.startsWith("127.0.0.1:") || a.startsWith("[::1]:")) {
                        return a;
                    }
                }
            }
        }
        return null;
    }

    /** Attach mode: make the tab showing Selenium's page current, without navigating anything. */
    private static void selectSeleniumTab(McpServer server, String url) {
        if (server.tabsTool == null) return;
        try {
            String listing = "browser_tabs".equals(server.tabsTool)
                    ? textOf(callTool(server, "browser_tabs", new JSONObject().put("action", "list")))
                    : textOf(callTool(server, "browser_tab_list", new JSONObject()));
            Integer index = null;
            for (String line : listing.split("\\r?\\n")) {
                Matcher m = TAB_LINE.matcher(line);
                if (m.find() && m.group(2).contains(url)) {
                    if (m.group(2).contains("(current)")) return; // already selected
                    index = Integer.parseInt(m.group(1));
                    break;
                }
            }
            if (index == null) {
                log.debug("  MCP tab list has no tab for {} - using current tab", url);
                return;
            }
            if ("browser_tabs".equals(server.tabsTool)) {
                callTool(server, "browser_tabs", new JSONObject().put("action", "select").put("index", index));
            } else {
                callTool(server, "browser_tab_select", new JSONObject().put("index", index));
            }
        } catch (Exception e) {
            log.debug("  MCP tab selection skipped: {}", e.getMessage());
        }
    }

    /* ================================================================== */
    /* snapshot -> candidates                                              */
    /* ================================================================== */

    static final class Suggestion {
        final String role;
        final String name;
        final String ref;

        Suggestion(String role, String name, String ref) {
            this.role = role;
            this.name = name;
            this.ref = ref;
        }
    }

    /** Same rule as McpRepairAgent.ts: lines whose accessible name relates to the wanted element. */
    static List<Suggestion> suggestionsFrom(String snapshot, String elementName) {
        List<Suggestion> out = new ArrayList<>();
        if (snapshot == null || elementName == null) return out;
        String wanted = elementName.toLowerCase().trim();
        String stripped = wanted.replaceAll("\\s*(button|icon|tab|link|input|field|page|dropdown)$", "").trim();

        for (String raw : snapshot.split("\\r?\\n")) {
            Matcher m = SNAPSHOT_LINE.matcher(raw);
            if (!m.find()) continue;
            String role = m.group(1).toLowerCase();
            String name = m.group(2).replace("\\\"", "\"").replace("\\\\", "\\");
            String lower = name.toLowerCase();
            if (lower.isBlank()) continue;
            boolean related = lower.contains(wanted) || wanted.contains(lower)
                    || (!stripped.isEmpty() && (lower.contains(stripped) || stripped.contains(lower)));
            if (!related) continue;
            Matcher ref = REF.matcher(m.group(3));
            out.add(new Suggestion(role, name, ref.find() ? ref.group(1) : null));
        }
        return out;
    }

    /** Real-attribute XPaths first (via browser_evaluate on the ref), then role+name XPaths. */
    private static List<By> candidatesFor(McpServer server, Suggestion s) {
        Set<By> candidates = new LinkedHashSet<>();

        if (server.evaluateSupportsRef && s.ref != null) {
            try {
                JSONObject args = new JSONObject()
                        .put("element", s.role + " \"" + s.name + "\"")
                        .put("ref", s.ref)
                        .put("function", READ_ATTRIBUTES_FN);
                JSONObject attrs = firstJsonObject(textOf(callTool(server, "browser_evaluate", args)));
                if (attrs != null) {
                    String id = attrs.optString("id", "");
                    String testid = attrs.optString("testid", "");
                    String test = attrs.optString("test", "");
                    String name = attrs.optString("name", "");
                    String tag = attrs.optString("tag", "");
                    if (!id.isEmpty() && !looksGenerated(id)) {
                        candidates.add(By.xpath("//*[@id=" + AriaXPath.literal(id) + "]"));
                    }
                    if (!testid.isEmpty()) {
                        candidates.add(By.xpath("//*[@data-testid=" + AriaXPath.literal(testid) + "]"));
                    }
                    if (!test.isEmpty()) {
                        candidates.add(By.xpath("//*[@data-test=" + AriaXPath.literal(test) + "]"));
                    }
                    if (!name.isEmpty() && tag.matches("[a-z][a-z0-9-]*")) {
                        candidates.add(By.xpath("//" + tag + "[@name=" + AriaXPath.literal(name) + "]"));
                    }
                }
            } catch (Exception e) {
                log.debug("  browser_evaluate(ref={}) failed: {}", s.ref, e.getMessage());
            }
        }

        try {
            candidates.add(By.xpath(PlaywrightLocatorConverter.Spec.role(s.role, s.name, true).toXPath()));
            candidates.add(By.xpath(PlaywrightLocatorConverter.Spec.role(s.role, s.name, true).first().toXPath()));
        } catch (Exception e) {
            log.debug("  role XPath conversion failed for {} '{}': {}", s.role, s.name, e.getMessage());
        }
        return new ArrayList<>(candidates);
    }

    /** Framework-generated ids (React/MUI/Ember/uuids/counters) change between builds. */
    static boolean looksGenerated(String id) {
        String v = id.trim();
        return v.contains(":")
                || v.matches("(?i)^(ember|react|mui|radix|headlessui|ext-|gwt|j_id|uid|id)[-_]?\\d+.*")
                || v.matches(".*\\d{4,}.*")
                || v.matches("(?i)^[0-9a-f]{8,}(-[0-9a-f]{4,})*$");
    }

    private static boolean isUniqueAndDisplayed(WebDriver driver, By candidate) {
        try {
            List<WebElement> found = driver.findElements(candidate);
            return found.size() == 1 && found.get(0).isDisplayed();
        } catch (Exception e) {
            return false;
        }
    }

    private static JSONObject firstJsonObject(String text) {
        if (text == null) return null;
        Matcher m = FLAT_JSON.matcher(text);
        while (m.find()) {
            try {
                return new JSONObject(m.group());
            } catch (Exception ignored) {
                // try the next {...}
            }
        }
        return null;
    }

    /* ================================================================== */
    /* server lifecycle                                                    */
    /* ================================================================== */

    private static McpServer startAttached(String debuggerAddress) {
        int port = freePort();
        List<String> args = new ArrayList<>();
        List<String> base = mcpJsonArgs();
        for (int i = 0; i < base.size(); i++) {
            String arg = base.get(i);
            String flag = arg.contains("=") ? arg.substring(0, arg.indexOf('=')) : arg;
            Boolean takesValue = ATTACH_STRIPPED_FLAGS.get(flag);
            if (takesValue != null) {
                if (takesValue && !arg.contains("=")) i++; // skip its value too
                continue;
            }
            args.add(arg);
        }
        args.add("--cdp-endpoint");
        args.add("http://" + debuggerAddress);
        args.add("--port");
        args.add(String.valueOf(port));
        applyBindHost(args, port);

        McpServer server = new McpServer(debuggerAddress, true, host(), port);
        return launch(server, args) ? server : null;
    }

    private static McpServer startStandalone() {
        int port = standalonePort();
        McpServer server = new McpServer(STANDALONE_KEY, false, host(), port);

        if (isListening(port)) {
            log.info("  Reusing MCP server already listening on {}", server.baseUrl);
            return server; // process == null -> not ours to stop
        }

        List<String> args = new ArrayList<>();
        List<String> base = mcpJsonArgs();
        for (int i = 0; i < base.size(); i++) {
            String arg = base.get(i);
            if (arg.equals("--port")) {
                i++;
                continue;
            }
            if (arg.startsWith("--port=") || arg.equals("--headless")) continue;
            args.add(arg);
        }
        if (readBool("MCP_Headless", true)) args.add("--headless");
        args.add("--port");
        args.add(String.valueOf(port));
        applyBindHost(args, port);

        return launch(server, args) ? server : null;
    }

    /**
     * Forces the server onto the IPv4 loopback: replaces a {@code --host localhost} coming from
     * mcp.json, or adds {@code --host 127.0.0.1} when no host was configured. Without this the server
     * listens on ::1 only and the Java client cannot reach it.
     * <p>
     * The server also rejects requests whose {@code Host} header is not in {@code --allowed-hosts}
     * (default: the bound host:port), so the loopback aliases are whitelisted explicitly.
     */
    private static void applyBindHost(List<String> args, int port) {
        boolean hostPresent = false;
        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            if (arg.equals("--host") && i + 1 < args.size()) {
                if ("localhost".equalsIgnoreCase(args.get(i + 1))) args.set(i + 1, LOOPBACK);
                hostPresent = true;
            } else if (arg.startsWith("--host=")) {
                if ("localhost".equalsIgnoreCase(arg.substring(7))) args.set(i, "--host=" + LOOPBACK);
                hostPresent = true;
            } else if (arg.equals("--allowed-hosts") || arg.startsWith("--allowed-hosts=")) {
                return; // caller configured the host check itself
            }
        }
        if (!hostPresent) {
            args.add("--host");
            args.add(LOOPBACK);
        }
        args.add("--allowed-hosts");
        args.add(LOOPBACK + ":" + port + ",localhost:" + port + ",[::1]:" + port);
    }

    private static boolean launch(McpServer server, List<String> args) {
        if (launchOnce(server, args)) return true;
        // Older @playwright/mcp builds do not know --allowed-hosts / --host: retry without them
        // rather than losing MCP healing completely.
        List<String> reduced = withoutFlags(args, "--allowed-hosts", "--host");
        if (reduced.size() == args.size()) return false;
        log.info("  Retrying MCP server start without --host/--allowed-hosts");
        return launchOnce(server, reduced);
    }

    private static List<String> withoutFlags(List<String> args, String... flags) {
        Set<String> drop = new HashSet<>(Arrays.asList(flags));
        List<String> out = new ArrayList<>();
        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            if (drop.contains(arg)) {
                i++; // skip its value
                continue;
            }
            int eq = arg.indexOf('=');
            if (eq > 0 && drop.contains(arg.substring(0, eq))) continue;
            out.add(arg);
        }
        return out;
    }

    private static boolean launchOnce(McpServer server, List<String> args) {
        try {
            Path root = projectRoot();
            if (!args.isEmpty() && !Files.isRegularFile(root.resolve(args.get(0)))) {
                log.warn("  MCP entry script '{}' not found under {} - run 'npm install' (@playwright/mcp). "
                        + "MCP healing will be skipped.", args.get(0), root);
                return false;
            }
            List<String> command = new ArrayList<>();
            command.add(nodeExecutable());
            command.addAll(args);

            Path logDir = root.resolve("Reports/mcp");
            Files.createDirectories(logDir);
            File logFile = logDir.resolve("mcp-server-" + server.port + ".log").toFile();

            ProcessBuilder pb = new ProcessBuilder(command)
                    .directory(root.toFile())
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.appendTo(logFile));
            pb.environment().putAll(mcpJsonEnv());

            log.info("  Starting MCP server ({}): {}",
                    server.attached ? "attached to " + server.key : "standalone", String.join(" ", command));
            server.process = pb.start();
            writePid(root, server);

            long deadline = System.currentTimeMillis() + STARTUP_TIMEOUT_MS;
            while (System.currentTimeMillis() < deadline) {
                if (!server.process.isAlive()) {
                    log.warn("  MCP server exited early (see {}){}", logFile, lastLogLines(logFile));
                    return false;
                }
                if (isListening(server.port)) {
                    log.info("  MCP server ready on {}", server.baseUrl);
                    return true;
                }
                Thread.sleep(250);
            }
            log.warn("  MCP server did not become ready within {} ms", STARTUP_TIMEOUT_MS);
            stop(server);
            return false;
        } catch (Exception e) {
            log.warn("  Failed to start MCP server: {}", e.getMessage());
            return false;
        }
    }

    /** Kills only the MCP process - in attach mode this just drops the CDP connection; Chrome stays open. */
    private static void stop(McpServer server) {
        if (server.process != null && server.process.isAlive()) {
            server.process.descendants().forEach(ProcessHandle::destroy);
            server.process.destroy();
            try {
                if (!server.process.waitFor(3, TimeUnit.SECONDS)) {
                    server.process.destroyForcibly();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            log.info("  MCP server on port {} stopped", server.port);
        }
        if (server.process != null) {
            try {
                Files.deleteIfExists(projectRoot().resolve("Reports/.mcp-server-" + server.port + ".pid"));
            } catch (Exception ignored) {
                // best effort
            }
        }
    }

    /** Tail of the MCP server log, appended to the "exited early" warning so the cause is visible. */
    private static String lastLogLines(File logFile) {
        try {
            List<String> lines = Files.readAllLines(logFile.toPath(), StandardCharsets.UTF_8);
            List<String> tail = lines.subList(Math.max(0, lines.size() - 5), lines.size());
            return tail.isEmpty() ? "" : System.lineSeparator() + "  " + String.join(System.lineSeparator() + "  ", tail);
        } catch (Exception e) {
            return "";
        }
    }

    private static void writePid(Path root, McpServer server) {        try {
            Files.write(root.resolve("Reports/.mcp-server-" + server.port + ".pid"),
                    String.valueOf(server.process.pid()).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ignored) {
            // best effort
        }
    }

    /* ================================================================== */
    /* minimal MCP client (JSON-RPC over streamable HTTP)                  */
    /* ================================================================== */

    private static void initialise(McpServer server) throws Exception {
        if (server.initialised) return;
        JSONObject result = rpc(server, "initialize", new JSONObject()
                .put("protocolVersion", PROTOCOL_VERSION)
                .put("capabilities", new JSONObject())
                .put("clientInfo", new JSONObject().put("name", "selenium-self-healing").put("version", "1.0.0")));
        JSONObject info = result == null ? null : result.optJSONObject("serverInfo");
        log.info("  MCP server: {} {}", info == null ? "unknown" : info.optString("name"),
                info == null ? "" : info.optString("version"));
        notify(server, "notifications/initialized");
        server.initialised = true;

        // Capability probe: tab tools + whether browser_evaluate accepts an element ref.
        try {
            JSONObject tools = rpc(server, "tools/list", new JSONObject());
            JSONArray list = tools == null ? null : tools.optJSONArray("tools");
            Set<String> names = new HashSet<>();
            for (int i = 0; list != null && i < list.length(); i++) {
                JSONObject tool = list.getJSONObject(i);
                names.add(tool.optString("name"));
                if ("browser_evaluate".equals(tool.optString("name"))) {
                    JSONObject schema = tool.optJSONObject("inputSchema");
                    JSONObject props = schema == null ? null : schema.optJSONObject("properties");
                    server.evaluateSupportsRef = props != null && props.has("ref");
                }
            }
            server.tabsTool = names.contains("browser_tabs") ? "browser_tabs"
                    : names.contains("browser_tab_list") ? "browser_tab_list" : null;
            log.debug("  MCP capabilities: evaluate(ref)={}, tabs={}", server.evaluateSupportsRef, server.tabsTool);
        } catch (Exception e) {
            log.debug("  MCP tools/list failed: {}", e.getMessage());
        }
    }

    private static JSONObject callTool(McpServer server, String name, JSONObject arguments) throws Exception {
        return rpc(server, "tools/call", new JSONObject().put("name", name).put("arguments", arguments));
    }

    private static JSONObject rpc(McpServer server, String method, JSONObject params) throws Exception {
        JSONObject body = new JSONObject()
                .put("jsonrpc", "2.0")
                .put("id", server.nextId.getAndIncrement())
                .put("method", method)
                .put("params", params);

        HttpResponse<String> response;
        synchronized (server) {
            try {
                response = HTTP.send(request(server, body), HttpResponse.BodyHandlers.ofString());
            } catch (java.net.ConnectException e) {
                // Server bound the other loopback family (node binds "localhost" to ::1 only).
                if (!server.switchLoopback()) throw e;
                log.info("  MCP connect refused - retrying on {}", server.baseUrl);
                response = HTTP.send(request(server, body), HttpResponse.BodyHandlers.ofString());
            }
            response.headers().firstValue("mcp-session-id").ifPresent(id -> server.sessionId = id);
        }
        if (response.statusCode() >= 400) {
            throw new IllegalStateException("MCP " + method + " returned HTTP " + response.statusCode());
        }
        JSONObject message = parseBody(response.body());
        if (message == null) return null;
        if (message.has("error")) {
            throw new IllegalStateException("MCP " + method + ": "
                    + message.getJSONObject("error").optString("message"));
        }
        JSONObject result = message.optJSONObject("result");
        if (result != null && result.optBoolean("isError", false)) {
            throw new IllegalStateException("MCP " + method + " tool error: " + textOf(result));
        }
        return result;
    }

    private static void notify(McpServer server, String method) {
        try {
            JSONObject body = new JSONObject()
                    .put("jsonrpc", "2.0").put("method", method).put("params", new JSONObject());
            HTTP.send(request(server, body), HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
            // notifications are fire-and-forget
        }
    }

    private static HttpRequest request(McpServer server, JSONObject body) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(server.baseUrl + "/mcp"))
                .timeout(RPC_TIMEOUT)
                .header("content-type", "application/json")
                .header("accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8));
        if (server.sessionId != null) builder.header("mcp-session-id", server.sessionId);
        return builder.build();
    }

    /** Handles both plain JSON and SSE ("event: message\ndata: {...}") bodies. */
    static JSONObject parseBody(String body) {
        if (body == null) return null;
        String text = body.trim();
        if (text.isEmpty()) return null;
        if (text.startsWith("{")) return new JSONObject(text);
        for (String line : text.split("\\r?\\n")) {
            if (line.startsWith("data:")) {
                String payload = line.substring(5).trim();
                if (!payload.isEmpty() && !"[DONE]".equals(payload)) {
                    JSONObject message = new JSONObject(payload);
                    if (message.has("result") || message.has("error")) return message;
                }
            }
        }
        return null;
    }

    static String textOf(JSONObject result) {
        if (result == null) return "";
        JSONArray content = result.optJSONArray("content");
        if (content == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < content.length(); i++) {
            JSONObject item = content.optJSONObject(i);
            if (item != null && "text".equals(item.optString("type"))) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(item.optString("text", ""));
            }
        }
        return sb.toString();
    }

    /* ================================================================== */
    /* configuration / environment                                         */
    /* ================================================================== */

    private static boolean attachMode() {
        return readBool("MCP_Attach_To_Test_Browser", true);
    }

    private static String serverUrl() {
        String url = readProperty("MCP_Server_Url");
        return (url == null ? DEFAULT_MCP_URL : url).replaceAll("/+$", "");
    }

    private static String host() {
        try {
            String h = URI.create(serverUrl()).getHost();
            // "localhost" is ambiguous (::1 vs 127.0.0.1) - always talk to the IPv4 loopback.
            return h == null || "localhost".equalsIgnoreCase(h) ? LOOPBACK : h;
        } catch (Exception e) {
            return LOOPBACK;
        }
    }

    private static int standalonePort() {
        try {
            int p = URI.create(serverUrl()).getPort();
            return p > 0 ? p : 3000;
        } catch (Exception e) {
            return 3000;
        }
    }

    private static String readProperty(String key) {
        try {
            String v = new ApplicationProperties().readProperty(key);
            return v == null || v.isBlank() || "Key not found".equals(v) ? null : v.trim();
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean readBool(String key, boolean fallback) {
        String v = readProperty(key);
        return v == null ? fallback : "true".equalsIgnoreCase(v);
    }

    private static List<String> mcpJsonArgs() {
        JSONObject server = mcpJsonServer();
        List<String> args = new ArrayList<>();
        JSONArray array = server == null ? null : server.optJSONArray("args");
        if (array != null) {
            for (int i = 0; i < array.length(); i++) args.add(array.getString(i));
        }
        args = normaliseScriptArg(args);
        if (args.isEmpty()) {
            args.addAll(Arrays.asList(mcpCliPath(), "--browser", "chrome"));
        }
        return args;
    }

    /**
     * The server is always launched with the local {@code node} binary, so the first argument must be a
     * JavaScript file. mcp.json is often written for an MCP <i>client</i> (VS Code / Copilot) in the
     * {@code npx @playwright/mcp@latest} style - passing that package spec to node fails with
     * MODULE_NOT_FOUND and silently disables MCP healing. Rewrite such specs (and drop npx-only flags)
     * to the locally installed cli.js.
     */
    private static List<String> normaliseScriptArg(List<String> args) {
        List<String> out = new ArrayList<>();
        boolean scriptResolved = false;
        for (String arg : args) {
            if (!scriptResolved) {
                if (arg.equals("-y") || arg.equals("--yes") || arg.equals("--package")) {
                    continue; // npx-only noise
                }
                if (arg.startsWith("-")) {
                    out.add(arg);
                    continue;
                }
                // first non-flag token = the thing to execute
                scriptResolved = true;
                Path asFile = projectRoot().resolve(arg);
                if (arg.endsWith(".js") || arg.endsWith(".cjs") || arg.endsWith(".mjs")
                        || Files.isRegularFile(asFile)) {
                    out.add(arg);
                } else {
                    log.info("  mcp.json declares package spec '{}' - using local {} instead", arg, mcpCliPath());
                    out.add(mcpCliPath());
                }
                continue;
            }
            out.add(arg);
        }
        return out;
    }

    /** Path (relative to the project root) of the locally installed Playwright MCP CLI. */
    private static String mcpCliPath() {
        return "node_modules/@playwright/mcp/cli.js";
    }

    private static Map<String, String> mcpJsonEnv() {
        JSONObject server = mcpJsonServer();
        JSONObject env = server == null ? null : server.optJSONObject("env");
        if (env == null) return Collections.emptyMap();
        Map<String, String> out = new HashMap<>();
        for (String k : env.keySet()) out.put(k, env.optString(k, ""));
        return out;
    }

    private static JSONObject mcpJsonServer() {
        try {
            Path file = projectRoot().resolve("mcp.json");
            if (!Files.exists(file)) return null;
            JSONObject json = new JSONObject(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            JSONObject servers = json.optJSONObject("servers");
            return servers == null ? null : servers.optJSONObject("playwright");
        } catch (Exception e) {
            log.debug("  Could not read mcp.json: {}", e.getMessage());
            return null;
        }
    }

    private static String nodeExecutable() {
        String path = System.getenv("PATH");
        if (path != null) {
            for (String dir : path.split(File.pathSeparator)) {
                if (dir.isBlank()) continue;
                for (String exe : new String[]{"node.exe", "node"}) {
                    Path candidate = Paths.get(dir.trim(), exe);
                    if (Files.isRegularFile(candidate)) return candidate.toString();
                }
            }
        }
        Path programFiles = Paths.get("C:\\Program Files\\nodejs\\node.exe");
        return Files.exists(programFiles) ? programFiles.toString() : "node";
    }

    private static Path projectRoot() {
        Path dir = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        for (Path p = dir; p != null; p = p.getParent()) {
            if (Files.exists(p.resolve("pom.xml")) && Files.exists(p.resolve("package.json"))) return p;
        }
        return dir;
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        } catch (Exception e) {
            return 3100 + (int) (Math.random() * 800);
        }
    }

    private static boolean isListening(int port) {
        // The server may bind either loopback family - accept whichever answers.
        for (String address : new String[]{LOOPBACK, "::1"}) {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(address, port), 300);
                return true;
            } catch (Exception ignored) {
                // try the next address
            }
        }
        return false;
    }
}

















