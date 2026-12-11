const express = require('express');
const fs = require('node:fs');
const path = require('node:path');
const { spawn } = require('node:child_process');
const XLSX = require('xlsx');

const app = express();
const port = 3000;
const projectRoot = path.resolve(__dirname, '..');
const workbookPaths = {
  selenium: path.join(__dirname, '..', 'src', 'main', 'resources', 'TestCasesSelenium', 'TestCases.xlsx'),
  playwright: path.join(__dirname, '..', 'src', 'main', 'resources', 'TestCasesPlaywright', 'TestCases.xlsx')
};
const orchestrators = {
  selenium: 'com.bosch.automation.utilities.PullTestCasesBDDSeleniumWorkflowOrchestrator',
  playwright: 'com.bosch.automation.utilities.PullTestCasesEnglishPlaywrightWorkflowOrchestrator'
};
const outputRoots = {
  selenium: [
    'src/test/resources/features/web',
    'src/test/java/stepdefinitions',
    'src/main/resources/TestDataSelenium'
  ],
  playwright: [
    'src/test/playwright',
    'src/main/resources/TestDataPlaywright'
  ]
};
const maxOutputLength = 100000;
let generationInProgress = false;

app.use(express.json());

function getWorkbookPath(framework) {
  const workbookPath = workbookPaths[framework];
  if (!fs.existsSync(workbookPath)) {
    throw new Error(`Could not find the ${framework} test workbook.`);
  }
  return workbookPath;
}

function parsePlaywrightCases(rows) {
  if (rows.length === 0) {
    throw new Error('The workbook contains no header row.');
  }
  const headers = (rows[0] ?? []).map((value) => String(value).trim());
  const column = (name) => headers.indexOf(name);
  const idColumn = column('TestCaseID');
  const titleColumn = column('Description');
  const actualColumn = column('Actual');
  const expectedColumn = column('Expected');
  const dataColumn = column('data');
  if ([idColumn, titleColumn, actualColumn, expectedColumn, dataColumn].some((index) => index < 0)) {
    throw new Error('The Playwright workbook must use the columns: TestCaseID, Description, Actual, Expected, data.');
  }

  const cases = new Map();
  let currentId = '';

  for (const row of rows.slice(1)) {
    const rowId = String(row[idColumn] ?? '').trim();
    const id = rowId || currentId;
    if (rowId) {
      currentId = rowId;
      if (!cases.has(rowId)) {
        cases.set(rowId, {
          id: rowId,
          title: String(row[titleColumn] ?? '').trim(),
          tags: '',
          steps: []
        });
      }
    }

    if (!id || !cases.has(id)) {
      continue;
    }

    const testCase = cases.get(id);
    const action = String(row[actualColumn] ?? '').trim();
    const expected = String(row[expectedColumn] ?? '').trim();
    if (action || expected) {
      testCase.steps.push({
        no: testCase.steps.length + 1,
        action,
        expected
      });
    }
  }

  return Array.from(cases.values());
}

function parseSeleniumCases(rows) {
  const cases = [];
  const backgroundSteps = [];
  const ids = new Set();
  let pendingId = '';
  let currentCase;
  let inBackground = false;

  for (const row of rows) {
    const line = String(row[0] ?? '').trim();
    if (!line) {
      continue;
    }

    const idMatch = line.match(/^@Test-(.+)$/i);
    if (idMatch) {
      pendingId = `Test-${idMatch[1]}`;
      continue;
    }

    if (/^Background\s*:/i.test(line)) {
      currentCase = undefined;
      inBackground = true;
      continue;
    }

    const scenarioMatch = line.match(/^Scenario(?:\s+Outline)?\s*:\s*(.+)$/i);
    if (scenarioMatch) {
      if (!pendingId || ids.has(pendingId)) {
        throw new Error('Each Selenium scenario must have a unique @Test-<ID> tag.');
      }
      currentCase = {
        id: pendingId,
        title: scenarioMatch[1].trim(),
        tags: '',
        steps: backgroundSteps.map((action, index) => ({ no: index + 1, action, expected: '' }))
      };
      cases.push(currentCase);
      ids.add(pendingId);
      pendingId = '';
      inBackground = false;
      continue;
    }

    const stepMatch = line.match(/^(Given|When|Then|And|But)\s+(.+)$/i);
    if (stepMatch) {
      const action = `${stepMatch[1]} ${stepMatch[2]}`;
      if (inBackground) {
        backgroundSteps.push(action);
      } else if (currentCase) {
        currentCase.steps.push({
          no: currentCase.steps.length + 1,
          action,
          expected: ''
        });
      }
    }
  }

  return cases;
}

function snapshotOutputFiles(framework) {
  const files = new Map();
  const visit = (target) => {
    if (!fs.existsSync(target)) {
      return;
    }

    const stats = fs.lstatSync(target);
    if (stats.isSymbolicLink()) {
      return;
    }
    if (stats.isFile()) {
      files.set(path.resolve(target), {
        modifiedAt: stats.mtimeMs,
        size: stats.size
      });
      return;
    }
    if (stats.isDirectory()) {
      for (const entry of fs.readdirSync(target, { withFileTypes: true })) {
        visit(path.join(target, entry.name));
      }
    }
  };

  for (const root of outputRoots[framework]) {
    visit(path.join(projectRoot, root));
  }
  return files;
}

function getChangedOutputPaths(framework, before) {
  const after = snapshotOutputFiles(framework);
  return Array.from(after, ([filePath, stats]) => {
    const previous = before.get(filePath);
    return !previous
      || previous.modifiedAt !== stats.modifiedAt
      || previous.size !== stats.size
      ? path.relative(projectRoot, filePath)
      : '';
  }).filter(Boolean);
}

function getReportedPlaywrightPaths(output) {
  const paths = [];
  for (const line of output.split(/\r?\n/)) {
    const match = line.match(/\b(?:Test Data|Page|Test|Metadata)[ \t]*:[ \t]*(.+)$/i);
    if (match && /^(?:\.?[\\/]|[A-Za-z]:[\\/]|src[\\/])/.test(match[1].trim())) {
      paths.push(match[1].trim());
    }
  }
  return paths;
}

function toProjectRelativePath(filePath) {
  const absolutePath = path.isAbsolute(filePath)
    ? filePath
    : path.resolve(projectRoot, filePath);
  const relativePath = path.relative(projectRoot, absolutePath);
  return relativePath.startsWith('..')
    ? filePath
    : relativePath.split(path.sep).join('/');
}

function appendOutput(current, chunk) {
  return `${current}${chunk.toString()}`.slice(-maxOutputLength);
}

function runOrchestrator(framework, response) {
  let before;
  try {
    before = snapshotOutputFiles(framework);
  } catch (error) {
    response.status(500).json({
      error: `Unable to inspect ${framework} output paths: ${error.message}`
    });
    return;
  }

  generationInProgress = true;
  const command = process.platform === 'win32' ? 'mvn.cmd' : 'mvn';
  const args = [
    '-q',
    '-DskipTests',
    'compile',
    'exec:java',
    `-Dexec.mainClass=${orchestrators[framework]}`
  ];

  let child;
  try {
    child = spawn(command, args, {
      cwd: projectRoot,
      shell: process.platform === 'win32',
      windowsHide: true
    });
  } catch (error) {
    generationInProgress = false;
    response.status(500).json({
      error: `Unable to start the ${framework} Maven workflow: ${error.message}`
    });
    return;
  }

  let stdout = '';
  let stderr = '';
  let timedOut = false;
  let finished = false;
  const timeout = setTimeout(() => {
    timedOut = true;
    child.kill();
  }, 10 * 60 * 1000);

  const finish = (status, result) => {
    if (finished) {
      return;
    }
    finished = true;
    clearTimeout(timeout);
    generationInProgress = false;
    response.status(status).json(result);
  };

  child.stdout.on('data', (chunk) => {
    stdout = appendOutput(stdout, chunk);
  });
  child.stderr.on('data', (chunk) => {
    stderr = appendOutput(stderr, chunk);
  });
  child.on('error', (error) => {
    finish(500, {
      error: `Unable to start the ${framework} Maven workflow: ${error.message}`,
      details: [stderr, stdout].filter(Boolean).join('\n')
    });
  });
  child.on('close', (code, signal) => {
    const details = [stderr, stdout].filter(Boolean).join('\n').trim();
    if (timedOut) {
      finish(504, {
        error: 'The Maven workflow exceeded the 10-minute time limit.',
        details
      });
      return;
    }
    if (code !== 0) {
      finish(500, {
        error: `The ${framework} Maven workflow failed (exit status ${code ?? signal ?? 'unknown'}).`,
        details
      });
      return;
    }

    const reportedPaths = framework === 'playwright'
      ? getReportedPlaywrightPaths(details)
      : [];
    const artifacts = Array.from(new Set([
      ...getChangedOutputPaths(framework, before).map(toProjectRelativePath),
      ...reportedPaths.map(toProjectRelativePath)
    ]));
    finish(200, {
      framework,
      status: 'Generation completed successfully.',
      artifacts
    });
  });
}

app.get('/api/manual', (request, response) => {
  const framework = request.query.framework;
  if (!Object.prototype.hasOwnProperty.call(workbookPaths, framework)) {
    response.status(400).json({ error: 'Framework must be selenium or playwright.' });
    return;
  }

  try {
    const workbook = XLSX.readFile(getWorkbookPath(framework));
    const firstSheet = workbook.Sheets[workbook.SheetNames[0]];
    if (!firstSheet) {
      throw new Error('The workbook does not contain a first worksheet.');
    }

    const rows = XLSX.utils.sheet_to_json(firstSheet, {
      header: 1,
      defval: ''
    });
    response.json(framework === 'selenium'
      ? parseSeleniumCases(rows)
      : parsePlaywrightCases(rows));
  } catch (error) {
    console.error('Unable to load manual test cases:', error);
    response.status(500).json({ error: error.message });
  }
});

app.post('/api/generate', (request, response) => {
  const { framework } = request.body ?? {};
  if (!Object.prototype.hasOwnProperty.call(orchestrators, framework)) {
    response.status(400).json({ error: 'Framework must be selenium or playwright.' });
    return;
  }
  if (generationInProgress) {
    response.status(409).json({ error: 'An automation generation workflow is already running.' });
    return;
  }

  runOrchestrator(framework, response);
});

app.use(express.static(path.join(__dirname, 'public')));

app.listen(port, () => {
  console.log(`Test Elevate demo available at http://localhost:${port}`);
});