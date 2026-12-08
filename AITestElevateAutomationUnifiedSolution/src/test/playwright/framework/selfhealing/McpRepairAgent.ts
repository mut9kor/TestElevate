import { Page } from '@playwright/test';
import { Properties } from '../analysis/Properties';
import { SelectorSpec } from './SelectorSpec';
import { SelfHealingLocator } from './SelfHealingLocator';

/**
 * MCP Repair Agent - LAST RESORT healing, invoked only after the static
 * DOM-digest fallbacks fail. Playwright twin of
 * `com.bosch.automation.selfhealing.mcp.McpRepairAgent`.
 *
 * The server itself is started ONCE per run by
 * src/test/playwright/global-setup.ts and shared by every worker over HTTP
 * (`MCP_SERVER_URL`), so no browser is spawned per heal.
 *
 * Configuration (src/main/resources/test.properties):
 *   Enable_MCP_Repair=true|false
 *   MCP_Server_Url=http://localhost:3000
 *   MCP_Headless=true|false
 */
export class McpRepairAgent {

    private static sessionId: string | null = null;
    private static initialised = false;
    private static nextId = 1;

    static isEnabled(): boolean {
        return Properties.getBool('Enable_MCP_Repair', false);
    }

    /**
     * MCP_Attach_To_Test_Browser=true -> read the accessibility snapshot from the
     * test's own page in-process (`ariaSnapshot()` produces the same
     * `- role "name"` tree MCP's browser_snapshot does), so healing sees the same
     * window, cookies and login and no MCP server/browser is needed.
     */
    static attachMode(): boolean {
        return Properties.getBool('MCP_Attach_To_Test_Browser', true);
    }

    static serverUrl(): string {
        return (
            process.env.MCP_SERVER_URL ||
            Properties.get('MCP_Server_Url', 'http://localhost:3000')
        ).replace(/\/+$/, '');
    }

    /**
     * Asks the MCP server to analyse the failing page and suggest a locator,
     * then validates the suggestion against the REAL test page.
     */
    static async tryRepair(page: Page, spec: SelectorSpec): Promise<SelectorSpec | null> {

        if (!this.isEnabled()) return null;

        console.log(
            `  MCP Repair Agent invoked for: '${spec.elementName}'` +
            (this.attachMode() ? ' (attached: in-process snapshot)' : ' (standalone MCP browser)')
        );

        try {
            let snapshot: string;

            if (this.attachMode()) {
                /* Same page, same session - never navigates the test's page. */
                snapshot = await page.locator('body').ariaSnapshot({ timeout: 10_000 });
            } else {
                await this.initialise();

                const url = page.url();

                await this.call('browser_navigate', { url });

                snapshot = this.textOf(await this.call('browser_snapshot', {}));
            }

            const suggestions = this.suggestionsFrom(snapshot, spec);

            for (const suggestion of suggestions) {

                const healed = spec.withSelector(suggestion);

                if (healed.equalsSelector(spec)) continue;

                if (await SelfHealingLocator.isUniqueAndVisible(page, healed)) {
                    console.log(
                        `  MCP HEALED: ${spec.toSourceExpression()} -> ${healed.toSourceExpression()}`
                    );
                    SelfHealingLocator.cache(spec, healed);
                    return healed;
                }
            }

            console.log('  MCP returned no usable suggestion');
            return null;

        } catch (error) {
            console.warn(`  MCP repair error: ${(error as Error).message}`);
            return null;
        }
    }

    /* ------------------------------------------------------------------ */
    /* snapshot parsing                                                    */
    /* ------------------------------------------------------------------ */

    /**
     * MCP accessibility snapshots look like:
     *   - button "Accept all" [ref=e12]
     *   - textbox "Post Code" [ref=e41]
     * Every line whose accessible name relates to the wanted element becomes
     * a candidate spec; uniqueness is then proven against the live page.
     */
    private static suggestionsFrom(snapshot: string, spec: SelectorSpec): SelectorSpec[] {

        const wanted = spec.elementName.toLowerCase().trim();
        const suggestions: SelectorSpec[] = [];

        for (const rawLine of snapshot.split('\n')) {

            const line = rawLine.trim().replace(/^-\s*/, '');
            const match = line.match(/^([a-z]+)\s+"([^"]+)"/i);

            if (!match) continue;

            const [, role, name] = match;

            if (!name.toLowerCase().includes(wanted) && !wanted.includes(name.toLowerCase())) {
                continue;
            }

            suggestions.push(SelectorSpec.role(role.toLowerCase(), name).strict());
            suggestions.push(SelectorSpec.role(role.toLowerCase(), name).strict().first());
        }

        return suggestions;
    }

    /* ------------------------------------------------------------------ */
    /* minimal MCP (JSON-RPC over streamable HTTP) client                  */
    /* ------------------------------------------------------------------ */

    private static async initialise(): Promise<void> {

        if (this.initialised) return;

        const result = await this.rpc('initialize', {
            protocolVersion: '2024-11-05',
            capabilities: {},
            clientInfo: { name: 'driver-actions-healer', version: '1.0.0' },
        });

        console.log(
            `  MCP server: ${(result as any)?.serverInfo?.name ?? 'unknown'} ` +
            `${(result as any)?.serverInfo?.version ?? ''}`
        );

        await this.notify('notifications/initialized', {});
        this.initialised = true;
    }

    private static async call(name: string, args: Record<string, unknown>): Promise<unknown> {
        return this.rpc('tools/call', { name, arguments: args });
    }

    private static async rpc(method: string, params: Record<string, unknown>): Promise<unknown> {

        const response = await fetch(`${this.serverUrl()}/mcp`, {
            method: 'POST',
            headers: this.headers(),
            body: JSON.stringify({
                jsonrpc: '2.0',
                id: this.nextId++,
                method,
                params,
            }),
        });

        const session = response.headers.get('mcp-session-id');
        if (session) this.sessionId = session;

        if (!response.ok) {
            throw new Error(`MCP ${method} returned HTTP ${response.status}`);
        }

        const message = this.parseBody(await response.text());

        if (message?.error) {
            throw new Error(`MCP ${method}: ${message.error.message}`);
        }

        return message?.result;
    }

    private static async notify(method: string, params: Record<string, unknown>): Promise<void> {
        await fetch(`${this.serverUrl()}/mcp`, {
            method: 'POST',
            headers: this.headers(),
            body: JSON.stringify({ jsonrpc: '2.0', method, params }),
        }).catch(() => { /* notifications are fire-and-forget */ });
    }

    private static headers(): Record<string, string> {
        return {
            'content-type': 'application/json',
            accept: 'application/json, text/event-stream',
            ...(this.sessionId ? { 'mcp-session-id': this.sessionId } : {}),
        };
    }

    /** Handles both plain JSON and SSE (`event: message\ndata: {...}`) bodies. */
    private static parseBody(body: string): any {

        const text = body.trim();
        if (!text) return null;

        if (text.startsWith('{')) return JSON.parse(text);

        for (const line of text.split(/\r?\n/)) {
            if (line.startsWith('data:')) {
                const payload = line.slice(5).trim();
                if (payload && payload !== '[DONE]') return JSON.parse(payload);
            }
        }

        return null;
    }

    private static textOf(result: unknown): string {
        const content = (result as any)?.content;
        if (!Array.isArray(content)) return '';
        return content
            .filter((item: any) => item?.type === 'text')
            .map((item: any) => item.text)
            .join('\n');
    }
}

export default McpRepairAgent;




