// Smoke test: launches the Playwright MCP server exactly like the IDE does
// (from a neutral cwd) and performs a JSON-RPC initialize handshake over stdio.
const { spawn } = require('child_process');

const CLI = 'C:/Projects/AIHybridAutomationFrameworkDemo/AITestAutomationUnifiedSolution/node_modules/@playwright/mcp/cli.js';
const args = [CLI, '--browser', 'chrome', '--headless'];

const child = spawn(process.execPath, args, {
  cwd: 'C:\\',                 // deliberately NOT the project dir
  stdio: ['pipe', 'pipe', 'pipe'],
});

let out = '';
let err = '';
child.stdout.on('data', d => {
  out += d.toString();
  if (out.includes('"result"')) {
    console.log('HANDSHAKE OK');
    console.log(out.trim().split('\n')[0].slice(0, 400));
    child.kill();
    process.exit(0);
  }
});
child.stderr.on('data', d => { err += d.toString(); });

child.on('error', e => {
  console.error('SPAWN FAILED:', e.message);
  process.exit(1);
});

child.stdin.write(JSON.stringify({
  jsonrpc: '2.0',
  id: 1,
  method: 'initialize',
  params: {
    protocolVersion: '2024-11-05',
    capabilities: {},
    clientInfo: { name: 'smoke-test', version: '1.0.0' },
  },
}) + '\n');

setTimeout(() => {
  console.error('TIMEOUT - no initialize response in 20s');
  if (err) console.error('stderr:\n' + err);
  child.kill();
  process.exit(1);
}, 20000);

