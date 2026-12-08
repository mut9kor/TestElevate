import fs from 'fs';
import path from 'path';

/**
 * Stops the shared Playwright MCP server started by global-setup.ts.
 *
 * The PID is read from Reports/.mcp-server.pid so teardown works even when
 * Playwright runs it in a different module instance than the setup.
 */

const MCP_PID_FILE = 'Reports/.mcp-server.pid';
const AUTOFIX_LOCK = 'Reports/.autofix.lock';

async function globalTeardown(): Promise<void> {

    /* Never leave a stale auto-fix lock behind for the next run. */
    fs.rmSync(path.resolve(process.cwd(), AUTOFIX_LOCK), { force: true });

    const pidFile = path.resolve(process.cwd(), MCP_PID_FILE);

    if (!fs.existsSync(pidFile)) return;

    try {
        const pid = Number(fs.readFileSync(pidFile, 'utf-8').trim());

        if (Number.isFinite(pid) && pid > 0) {
            process.kill(pid);
            console.log(`[global-teardown] MCP server stopped (pid ${pid})`);
        }
    } catch (error) {
        console.warn(`[global-teardown] Could not stop MCP server: ${(error as Error).message}`);
    } finally {
        fs.rmSync(pidFile, { force: true });
    }
}

export default globalTeardown;

