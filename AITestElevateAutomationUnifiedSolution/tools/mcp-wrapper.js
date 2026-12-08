#!/usr/bin/env node
/**
 * Diagnostic wrapper for @playwright/mcp.
 *
 * Logs the exact spawn context (argv, cwd, env, node version) to
 * Reports/mcp-wrapper.log, then delegates to the real cli.js in-process so
 * stdin/stdout JSON-RPC passes straight through untouched.
 *
 * IMPORTANT: never write to stdout here - it would corrupt the MCP stream.
 */
const fs = require('fs');
const path = require('path');

const ROOT = 'C:/Projects/AIHybridAutomationFrameworkDemo/AITestAutomationUnifiedSolution';
const LOG = path.join(ROOT, 'Reports', 'mcp-wrapper.log');
const CLI = path.join(ROOT, 'node_modules', '@playwright', 'mcp', 'cli.js');

function log(msg) {
  try {
    fs.mkdirSync(path.dirname(LOG), { recursive: true });
    fs.appendFileSync(LOG, `[${new Date().toISOString()}] ${msg}\n`);
  } catch {
    /* logging must never break the server */
  }
}

log('================ SPAWN ================');
log('execPath : ' + process.execPath);
log('version  : ' + process.version);
log('cwd      : ' + process.cwd());
log('argv     : ' + JSON.stringify(process.argv));
log('PATH     : ' + (process.env.PATH || process.env.Path || '<none>'));
log('NODE_OPTIONS: ' + (process.env.NODE_OPTIONS || '<none>'));
log('NODE_PATH   : ' + (process.env.NODE_PATH || '<none>'));
log('HTTP_PROXY  : ' + (process.env.HTTP_PROXY || process.env.http_proxy || '<none>'));
log('cli exists  : ' + fs.existsSync(CLI));

process.on('exit', code => log('>>> EXIT code=' + code));
process.on('uncaughtException', err => {
  log('>>> UNCAUGHT: ' + (err && err.stack ? err.stack : String(err)));
  process.exit(1);
});
process.on('unhandledRejection', err => {
  log('>>> UNHANDLED REJECTION: ' + (err && err.stack ? err.stack : String(err)));
});

// Hand process.argv to the real CLI as if it were invoked directly.
process.argv = [process.argv[0], CLI, ...process.argv.slice(2)];
log('delegating argv: ' + JSON.stringify(process.argv));

try {
  require(CLI);
  log('cli.js required OK');
} catch (err) {
  log('>>> REQUIRE FAILED: ' + (err && err.stack ? err.stack : String(err)));
  process.exit(1);
}

