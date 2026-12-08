# Playwright Locators & Code Generation

How a Playwright spec is generated from Excel, how its locators are
captured with Playwright MCP, and how they are injected into the Page
Object. The flow is **page-agnostic** — it works for any spec the Java
orchestrator produces.

```
Excel  ->  Java orchestrator  ->  MCP capture  ->  resolve  ->  inject  ->  run
```

---

## 1. Generate the spec (Java)

`PullTestCasesEnglishPlaywrightWorkflowOrchestrator` reads the Excel test case and writes:

| Output | Path |
|---|---|
| Spec | `src/test/playwright/tests/<Base>.spec.ts` |
| Page Object | `src/test/playwright/pages/<Page>.ts` |
| Test data | `src/main/resources/TestDataPlaywright/<Env>/testdata.json` |
| Metadata | `src/test/playwright/generation-metadata/<Page>.json` |

The Page Object is complete except for its locators: every field is
assigned a best-effort placeholder marked `// TODO: MCP locator`.

### Metadata contract

`generation-metadata/<Page>.json` is the single contract between Java and
the Node tooling:

```json
{
  "page": "BoschOnlineShopPage",
  "baseUrl": "https://www.bosch-home.in/",
  "methods": [
    {
      "order": 1,
      "method": "clickAcceptAll",
      "action": "click",
      "elementName": "Accept all",
      "locator": "acceptAllButton",
      "role": "button",
      "requiresValue": false
    }
  ]
}
```

One file per Page Object, so several generated specs never collide.

---

## 2. Capture snapshots (Playwright MCP)

Run the prompt `.github/prompts/playwright-locators.prompt.md`. The agent
walks the flow in `order`, and after each step stores a DOM digest in:

```
src/test/playwright/locators/snapshots/<Page>/<NN>-<slug>.json
```

The digest function is shared — print it with:

```powershell
npm run digest:function
```

### MCP server configuration

The server is declared in [mcp.json](mcp.json). Behind a corporate proxy
it needs both `--proxy-server` (page traffic) and `HTTPS_PROXY` (browser
and `npx` downloads). Verify with:

```powershell
node tools/mcp-smoke.js
```

Capture **headless** — that matches how the spec runs, so the DOM you
resolve against is the DOM the test will meet.

### Fallback

If the browser cannot be driven interactively:

```powershell
npm run capture:snapshot -- --name 01-home --page BoschOnlineShopPage
```

This only reaches pages available by plain navigation.

---

## 3. Resolve locators (offline)

```powershell
npm run resolve:locators -- --page BoschOnlineShopPage
```

Strategy priority, **never XPath**:

1. `data-testid`
2. role + accessible name
3. label / placeholder
4. CSS

A candidate is accepted only when it is **unique** within its snapshot.
Nothing is ever guessed — unmatched elements are reported.

Outputs:

- `src/test/playwright/locators/<Base>.locators.json`
- `src/test/playwright/locators/<Base>.locator-report.json`

---

## 4. Inject into the Page Object

```powershell
npm run inject:locators -- --page BoschOnlineShopPage
```

Only the constructor's locator assignments are rewritten. Method bodies
(`DriverActions`, `expect`) are never touched, so the operation is
idempotent and safe to repeat. Unresolved elements keep their
`// TODO: MCP locator` marker.

Both steps at once:

```powershell
npm run codegen:locators -- --page BoschOnlineShopPage
```

`--page` may be omitted when only one page is generated.

---

## 5. Run

```powershell
npm run test:bosch
# or any generated spec:
npx playwright test <Base> --project=chromium
```

---

## File map

| File | Role |
|---|---|
| [tools/metadata.js](tools/metadata.js) | Shared arg parsing + per-page path resolution |
| [tools/dom-digest.js](tools/dom-digest.js) | Digest function evaluated in the browser |
| [tools/capture-snapshot.js](tools/capture-snapshot.js) | Non-interactive snapshot fallback |
| [tools/resolve-locators.js](tools/resolve-locators.js) | Offline snapshot → locator resolution |
| [tools/inject-locators.js](tools/inject-locators.js) | Writes locators into the Page Object |
| [tools/codegen-locators.js](tools/codegen-locators.js) | resolve + inject with argument forwarding |
| [tools/mcp-smoke.js](tools/mcp-smoke.js) | Verifies the MCP server works through the proxy |

---

## Rules

- Never hand-write a locator into a Page Object — regenerate instead.
- Never hand-edit `<Base>.locators.json`.
- No XPath.
- Unresolved is better than wrong: a missing locator shows up in the
  report, a guessed one fails silently later.
- Self-healing is deliberately **not** part of this flow; it is planned
  separately, mirroring the Selenium side.

