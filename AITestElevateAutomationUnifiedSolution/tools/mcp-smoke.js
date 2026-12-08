#!/usr/bin/env node
/**
 * tools/mcp-smoke.js
 *
 * Starts the Playwright MCP server exactly as configured in mcp.json and
 * performs initialize + browser_navigate + browser_evaluate, so proxy
 * problems are diagnosed without relying on the IDE's MCP client.
 *
 * Usage:
 *   node tools/mcp-smoke.js [url]
 */

const { spawn } = require('child_process');
const fs = require('fs');
const path = require('path');

const ROOT = process.cwd();
const config = JSON.parse(fs.readFileSync(path.join(ROOT, 'mcp.json'), 'utf-8'));
const server = config.servers.playwright;

const url = process.argv[2] || defaultUrl();

function defaultUrl() {

    try {
        const { listMetadataFiles } = require('./metadata');
        const [newest] = listMetadataFiles();

        if (newest) {
            const baseUrl = JSON.parse(fs.readFileSync(newest, 'utf-8')).baseUrl;
            if (baseUrl) return baseUrl;
        }
    } catch {
        /* fall through to the default below */
    }

    return 'https://www.bosch-home.in/';
}

console.log(`[mcp-smoke] command: ${server.command} ${server.args.join(' ')}`);
console.log(`[mcp-smoke] url    : ${url}`);

const child = spawn(server.command, server.args, {
    env: { ...process.env, ...(server.env || {}) },
    stdio: ['pipe', 'pipe', 'pipe'],
    cwd: ROOT,
});

let buffer = '';
const pending = new Map();
let nextId = 1;

child.stdout.on('data', (chunk) => {
    buffer += chunk.toString();
    let index;
    while ((index = buffer.indexOf('\n')) >= 0) {
        const line = buffer.slice(0, index).trim();
        buffer = buffer.slice(index + 1);
        if (!line) continue;
        let message;
        try {
            message = JSON.parse(line);
        } catch {
            continue;
        }
        if (message.id && pending.has(message.id)) {
            pending.get(message.id)(message);
            pending.delete(message.id);
        }
    }
});

child.stderr.on('data', (chunk) => process.stderr.write(`[mcp] ${chunk}`));

function send(method, params) {
    const id = nextId++;
    return new Promise((resolve, reject) => {
        const timer = setTimeout(() => reject(new Error(`timeout on ${method}`)), 120_000);
        pending.set(id, (message) => {
            clearTimeout(timer);
            if (message.error) reject(new Error(`${method}: ${message.error.message}`));
            else resolve(message.result);
        });
        child.stdin.write(JSON.stringify({ jsonrpc: '2.0', id, method, params }) + '\n');
    });
}

function notify(method, params) {
    child.stdin.write(JSON.stringify({ jsonrpc: '2.0', method, params }) + '\n');
}

function textOf(result) {
    return (result.content || [])
        .filter((c) => c.type === 'text')
        .map((c) => c.text)
        .join('\n');
}

function assertNoToolError(label, result) {
    const text = textOf(result);
    if (result.isError || /^###\s*Error/m.test(text)) {
        throw new Error(`${label} reported: ${text.split('\n').slice(0, 4).join(' ')}`);
    }
    return text;
}

(async () => {
    try {
        const init = await send('initialize', {
            protocolVersion: '2024-11-05',
            capabilities: {},
            clientInfo: { name: 'mcp-smoke', version: '1.0.0' },
        });
        console.log(`[mcp-smoke] server: ${init.serverInfo?.name} ${init.serverInfo?.version}`);

        notify('notifications/initialized', {});

        const nav = await send('tools/call', {
            name: 'browser_navigate',
            arguments: { url },
        });

        const text = assertNoToolError('browser_navigate', nav);

        console.log('[mcp-smoke] navigate OK');
        console.log(text.split('\n').slice(0, 12).join('\n'));

        const evaluated = await send('tools/call', {
            name: 'browser_evaluate',
            arguments: { function: '() => ({ title: document.title, url: location.href })' },
        });

        console.log('[mcp-smoke] evaluate OK');
        console.log(assertNoToolError('browser_evaluate', evaluated).slice(0, 400));

        console.log('[mcp-smoke] SUCCESS - proxied MCP server is usable');
        child.kill();
        process.exit(0);

    } catch (error) {
        console.error(`[mcp-smoke] FAILED: ${error.message}`);
        child.kill();
        process.exit(1);
    }
})();




