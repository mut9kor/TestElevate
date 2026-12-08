/**
 * Proxy diagnostics for the Playwright stack.
 *
 *   npm run proxy:check
 *
 * Verifies, in order:
 *   1. which proxy playwright.config.ts will actually use
 *   2. TCP reachability of that proxy
 *   3. a real HTTPS CONNECT tunnel through it to the site under test
 *
 * Dependency-free, so it works before `npm install` has succeeded.
 */
const net = require('net');
const http = require('http');
const { URL } = require('url');

const DISABLED = process.env.NO_PROXY_MODE === '1';
const PROXY =
  process.env.PLAYWRIGHT_PROXY ||
  process.env.HTTPS_PROXY ||
  process.env.HTTP_PROXY ||
  'http://rb-proxy-in.bosch.com:8080';
const TARGET = process.env.BASE_URL || 'https://www.bosch-home.in/';

const TIMEOUT = 8000;

function tcpCheck(host, port) {
  return new Promise((resolve) => {
    const socket = net.createConnection({ host, port });
    const done = (ok, detail) => {
      socket.destroy();
      resolve({ ok, detail });
    };
    socket.setTimeout(TIMEOUT);
    socket.on('connect', () => done(true, `${host}:${port}`));
    socket.on('timeout', () => done(false, `timed out after ${TIMEOUT}ms`));
    socket.on('error', (e) => done(false, e.message));
  });
}

function connectTunnel(proxyUrl, targetUrl) {
  return new Promise((resolve) => {
    const p = new URL(proxyUrl);
    const t = new URL(targetUrl);
    const port = t.port || (t.protocol === 'https:' ? 443 : 80);
    const authority = `${t.hostname}:${port}`;

    const req = http.request({
      host: p.hostname,
      port: p.port || 80,
      method: 'CONNECT',
      path: authority,
      timeout: TIMEOUT,
      /**
       * The Bosch proxy is a Fortinet appliance that returns 403 on a bare
       * CONNECT. Node does not add a Host header for CONNECT, browsers do -
       * without it the tunnel is refused. Do not remove.
       */
      headers: {
        Host: authority,
        'Proxy-Connection': 'keep-alive',
        'User-Agent':
          'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36',
      },
    });

    req.on('connect', (res, socket) => {
      socket.destroy();
      resolve({
        ok: res.statusCode === 200,
        detail: `HTTP ${res.statusCode} ${res.statusMessage || ''}`.trim(),
      });
    });
    req.on('timeout', () => {
      req.destroy();
      resolve({ ok: false, detail: `timed out after ${TIMEOUT}ms` });
    });
    req.on('error', (e) => resolve({ ok: false, detail: e.message }));
    req.end();
  });
}

(async () => {
  const line = (label, ok, detail) =>
    console.log(`  ${ok ? 'PASS' : 'FAIL'}  ${label.padEnd(34)} ${detail}`);

  console.log('\nPlaywright proxy diagnostics');
  console.log('-'.repeat(70));
  console.log(`  target        : ${TARGET}`);

  if (DISABLED) {
    console.log('  proxy         : DISABLED (NO_PROXY_MODE=1)');
    console.log('-'.repeat(70));
    const t = new URL(TARGET);
    const direct = await tcpCheck(
      t.hostname,
      t.port || (t.protocol === 'https:' ? 443 : 80),
    );
    line('direct connection to target', direct.ok, direct.detail);
    process.exit(direct.ok ? 0 : 1);
  }

  console.log(`  proxy         : ${PROXY}`);
  console.log('-'.repeat(70));

  const p = new URL(PROXY);
  const reach = await tcpCheck(p.hostname, Number(p.port || 80));
  line('proxy TCP reachable', reach.ok, reach.detail);

  if (!reach.ok) {
    console.log(
      '\n  The proxy host is unreachable. Check VPN, or re-read the PAC\n' +
        '  script in case it now resolves to a different host.\n',
    );
    process.exit(1);
  }

  const tunnel = await connectTunnel(PROXY, TARGET);
  line('CONNECT tunnel to target', tunnel.ok, tunnel.detail);

  if (!tunnel.ok) {
    console.log(
      '\n  Proxy is up but refused the tunnel. HTTP 407 means it wants\n' +
        '  credentials - add them to PLAYWRIGHT_PROXY as\n' +
        '  http://user:pass@rb-proxy-in.bosch.com:8080\n',
    );
    process.exit(1);
  }

  console.log('\n  Proxy path is healthy. Run:  npm run test:bosch\n');
})();


