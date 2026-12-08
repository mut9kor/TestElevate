# Playwright Repository Agents Setup

This document records the setup performed to install **Playwright Test** and initialize the
**repository agents** (`npx playwright init-agents`) for use with **GitHub Copilot** in this
repository, as of **2026-09-29**.

## 1. What Was Done

### 1.1 Installed `@playwright/test`
The repository already had a `playwright.config.ts` and a `@playwright/mcp` server entry in
`mcp.json`, but the actual `@playwright/test` package (and its `playwright` dependency) were
**not installed** — `node_modules/@playwright` was present but empty.

Added to [package.json](./package.json):
```json
"devDependencies": {
  "@types/node": "^26.2.0",
  "@playwright/test": "^1.55.0"
}
```
Then ran:
```powershell
npm install
npx playwright install chromium
```

### 1.2 Fixed a broken `playwright.config.ts`
The `webServer` example block in [playwright.config.ts](./playwright.config.ts) contained a typo
(`/=/` instead of `//`) which made the file invalid TypeScript and caused Playwright's config
loader to throw a `BABEL_PARSE_ERROR`. This was corrected to a normal commented-out line before
`init-agents` could run successfully.

### 1.3 Ran `playwright init-agents`
Command used:
```powershell
npx playwright init-agents --loop copilot --prompts --config playwright.config.ts --project chromium
```

| Flag | Value | Reason |
|------|-------|--------|
| `--loop` | `copilot` | This repo is driven via GitHub Copilot chat (JetBrains IDE), not VS Code's built-in agent or Claude/Codex/opencode. |
| `--prompts` | *(included)* | Scaffolds reusable `.prompt.md` templates in addition to agent definitions. |
| `--config` | `playwright.config.ts` | Existing root Playwright config used as the source of truth. |
| `--project` | `chromium` | Used as the primary/seed project (the config also defines `firefox` and `webkit`, but Chromium is the default target for generated/seed tests). |

## 2. Files Generated

```
specs/README.md                                     # Directory for test plans
tests/seed.spec.ts                                   # Default environment seed test
.github/prompts/playwright-test-coverage.prompt.md   # Prompt: analyze coverage
.github/prompts/playwright-test-generate.prompt.md   # Prompt: generate new tests
.github/prompts/playwright-test-heal.prompt.md       # Prompt: heal broken tests
.github/prompts/playwright-test-plan.prompt.md       # Prompt: create a test plan
.github/agents/playwright-test-generator.agent.md    # Agent: generates Playwright tests
.github/agents/playwright-test-healer.agent.md       # Agent: heals failing Playwright tests
.github/agents/playwright-test-planner.agent.md      # Agent: plans test coverage
.vscode/mcp.json                                     # MCP config for the Playwright Test MCP server
.github/workflows/copilot-setup-steps.yml            # CI setup steps for the Copilot coding agent
```

### Notes / Manual Adjustments
- **`.github/workflows/copilot-setup-steps.yml`**: The scaffolded placeholder `Build application`
  step (`npx run build`) was removed since this project has no `build` npm script and the step
  would fail CI as-is. Re-add and customize it if a build step becomes necessary.
- **`.vscode/mcp.json`**: A new, separate MCP server entry (`playwright-test`) was added for the
  Playwright **Test** MCP server (used by the generator/healer/planner agents to run and inspect
  tests). This is distinct from the existing root-level [mcp.json](./mcp.json), which configures
  the general-purpose `@playwright/mcp` browser-automation server.
- **GitHub Copilot Coding Agent (cloud)**: If you use the GitHub-hosted Copilot coding agent (not
  just the IDE chat), register the following MCP server manually under
  **GitHub → Settings → Copilot → Coding agent → MCP configuration**:
  ```json
  {
    "mcpServers": {
      "playwright-test": {
        "type": "stdio",
        "command": "npx",
        "args": ["playwright", "run-test-mcp-server"],
        "tools": ["*"]
      }
    }
  }
  ```

## 3. How the Agents Work

| Agent | Prompt | Purpose |
|-------|--------|---------|
| `playwright-test-planner` | `playwright-test-plan.prompt.md` | Explores an app/page and produces a Markdown test plan under `specs/`. |
| `playwright-test-generator` | `playwright-test-generate.prompt.md` | Turns a test plan (or ad-hoc instructions) into runnable Playwright test files, using `tests/seed.spec.ts` as the base fixture/import style. |
| `playwright-test-healer` | `playwright-test-heal.prompt.md` | Runs failing tests via the Playwright Test MCP server and repairs broken locators/assertions. |
| — | `playwright-test-coverage.prompt.md` | Analyzes existing tests vs. the app to suggest additional coverage. |

All three agents rely on the `playwright-test` MCP server (`npx playwright run-test-mcp-server`)
to execute tests, inspect traces, and interact with the browser during generation/healing.

## 4. Re-running / Updating

To regenerate or update the agent scaffolding (e.g. after a Playwright upgrade), re-run:
```powershell
npx playwright init-agents --loop copilot --prompts --config playwright.config.ts --project chromium
```
This is safe to re-run; it will overwrite the generated files listed above with the latest
templates for the installed Playwright version.

## 5. Verifying the Setup

```powershell
# Confirm Playwright Test is installed
npx playwright --version

# Run the seed test to confirm the toolchain works end-to-end
npx playwright test tests/seed.spec.ts --project=chromium
```

## 6. Bosch Online Shop Workflow

A repository-specific workflow was layered on top of this scaffolding so the agents target the
existing Bosch suite and page-object architecture. See **[BOSCH_AGENT_WORKFLOW.md](./BOSCH_AGENT_WORKFLOW.md)**
for full details.

Added prompts:

| Prompt | Purpose |
|---|---|
| `/bosch-workflow` | Full plan → generate → heal loop |
| `/bosch-plan` | Test plan only |
| `/bosch-generate` | Generate specs from the plan |
| `/bosch-heal` | Heal failing tests |

> **Note:** `testDir` in `playwright.config.ts` was repointed from `./tests` to
> `./src/test/playwright/tests` so the healer agent can discover the Bosch specs.
> The seed file the agents use is now `src/test/playwright/tests/seed.spec.ts`.



