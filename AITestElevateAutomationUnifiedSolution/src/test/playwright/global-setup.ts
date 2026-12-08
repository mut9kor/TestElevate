import { spawn } from 'child_process';
import fs from 'fs';
import path from 'path';
import { Properties } from './framework/analysis/Properties';

/**
 * Runs ONCE per `playwright test` invocation, before any worker starts.
 *
 *  1. Stamps Reports/current-run-id.txt - the marker the Java
 *     FailureAnalyzer uses to scope healing logs to "the current run"
 *     (same contract as XrayResultReporter.onStart()).
 *
 *  2. Starts a single Playwright MCP server in HTTP mode and publishes
 *     MCP_SERVER_URL, so every worker shares one browser instead of
 *     spawning one per heal. Args mirror mcp.json (proxy, viewport,
 *     timeouts) with `--port` added.
 *
 * MCP startup failure is never fatal: healing simply falls back to the
 * static DOM-digest strategy.
 */

const RUN_ID_MARKER = 'Reports/current-run-id.txt';
const MCP_PID_FILE = 'Reports/.mcp-server.pid';

function stampRunId(): string {

    const runId =
        process.env.RUN_ID ||
        `PW_${new Date().toISOString().replace(/[:.]/g, '_')}`;

    const marker = path.resolve(process.cwd(), RUN_ID_MARKER);
    fs.mkdirSync(path.dirname(marker), { recursive: true });
    fs.writeFileSync(marker, runId, 'utf-8');

    process.env.RUN_ID = runId;
    console.log(`[global-setup] runId=${runId}`);

    return runId;
}

function mcpArgs(port: string): string[] {

    let base: string[] = [];

    try {
        const config = JSON.parse(
            fs.readFileSync(path.resolve(process.cwd(), 'mcp.json'), 'utf-8')
        );
        base = [...(config?.servers?.playwright?.args ?? [])];
    } catch {
        base = ['node_modules/@playwright/mcp/cli.js', '--browser', 'chrome'];
    }

    /* Never inherit a port from mcp.json - this run owns the port. */
    for (let i = base.length - 1; i >= 0; i--) {
        if (base[i] === '--port') base.splice(i, 2);
    }

    if (Properties.getBool('MCP_Headless', true) && !base.includes('--headless')) {
        base.push('--headless');
    }

    return [...base, '--port', port];
}

function mcpEnv(): NodeJS.ProcessEnv {
    try {
        const config = JSON.parse(
            fs.readFileSync(path.resolve(process.cwd(), 'mcp.json'), 'utf-8')
        );
        return { ...process.env, ...(config?.servers?.playwright?.env ?? {}) };
    } catch {
        return process.env;
    }
}

async function waitForServer(url: string, timeoutMs = 30_000): Promise<boolean> {

    const deadline = Date.now() + timeoutMs;

    while (Date.now() < deadline) {
        try {
            const response = await fetch(url, { method: 'GET' });
            if (response.status < 500) return true;
        } catch {
            /* not up yet */
        }
        await new Promise((resolve) => setTimeout(resolve, 500));
    }

    return false;
}

async function startMcpServer(): Promise<void> {

    if (!Properties.getBool('Enable_MCP_Repair', false)) {
        console.log('[global-setup] MCP repair disabled (Enable_MCP_Repair=false)');
        return;
    }

    /* Attach mode heals from the test's own page (in-process aria snapshot) - no server. */
    if (Properties.getBool('MCP_Attach_To_Test_Browser', true)) {
        console.log('[global-setup] MCP_Attach_To_Test_Browser=true - using in-process snapshots, no MCP server started');
        return;
    }

    const serverUrl = Properties.get('MCP_Server_Url', 'http://localhost:3000').replace(/\/+$/, '');
    const port = (serverUrl.match(/:(\d+)/)?.[1]) ?? '3000';

    /* Already running (e.g. started manually)? Reuse it. */
    if (await waitForServer(serverUrl, 1_000)) {
        process.env.MCP_SERVER_URL = serverUrl;
        console.log(`[global-setup] Reusing MCP server already listening on ${serverUrl}`);
        return;
    }

    const args = mcpArgs(port);
    console.log(`[global-setup] Starting MCP server: node ${args.join(' ')}`);

    const child = spawn('node', args, {
        env: mcpEnv(),
        cwd: process.cwd(),
        stdio: 'ignore',
        detached: false,
        windowsHide: true,
    });

    child.unref();

    fs.mkdirSync(path.resolve(process.cwd(), 'Reports'), { recursive: true });
    fs.writeFileSync(path.resolve(process.cwd(), MCP_PID_FILE), String(child.pid), 'utf-8');

    if (await waitForServer(serverUrl)) {
        process.env.MCP_SERVER_URL = serverUrl;
        console.log(`[global-setup] MCP server ready on ${serverUrl} (pid ${child.pid})`);
    } else {
        console.warn(
            '[global-setup] MCP server did not become ready - healing will use static fallbacks only.'
        );
    }
}

async function globalSetup(): Promise<void> {
    stampRunId();
    await startMcpServer();
}

export default globalSetup;


