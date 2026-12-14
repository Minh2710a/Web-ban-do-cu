// Reproducible regression run against a real Java server and an isolated JSON store.
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { mkdir, mkdtemp, open, readFile } from 'node:fs/promises';
import { setTimeout as delay } from 'node:timers/promises';
import { createServer } from 'node:net';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const base = 'http://127.0.0.1:8081';
const windows = process.platform === 'win32';
let server;

async function run(command, args) {
  const child = spawn(command, args, { cwd: root, env: { ...process.env, TEST_URL: base }, stdio: 'inherit', windowsHide: true });
  const [code] = await once(child, 'exit');
  assert.equal(code, 0, `${command} ${args.join(' ')} failed`);
}

// Refuse to send test writes to an already running application.
const probe = createServer();
probe.listen(8081, '127.0.0.1');
await once(probe, 'listening');
await new Promise(resolve => probe.close(resolve));

const mavenArgs = ['-q', '-f', 'backend/pom.xml', 'package'];
await run(windows ? 'cmd.exe' : 'mvn', windows ? ['/d', '/c', 'mvn', ...mavenArgs] : mavenArgs);
await mkdir(join(root, 'backend', 'target', 'test-runs'), { recursive: true });
const dataDir = await mkdtemp(join(root, 'backend', 'target', 'test-runs', 'spring-boot-'));
const env = { ...process.env, STORE: 'json', VONGMOI_DATA: dataDir, DEMO_MODE: 'true',
  HOST: '127.0.0.1', PORT: '8081', SMTP_HOST: '', SMTP_FROM: '', COOKIE_SECURE: 'false', TEST_URL: base };

async function start() {
  const logPath = join(dataDir, 'server.log');
  const log = await open(logPath, 'w');
  let failure;
  try {
    // Run outside the source directory to verify frontend assets are inside the JAR.
    server = spawn('java', ['-Dfile.encoding=UTF-8', '-jar', join(root, 'backend', 'target', 'vong-moi.jar')],
      { cwd: dataDir, env, stdio: ['ignore', log.fd, log.fd], windowsHide: true });
    server.once('error', error => { failure = error; });
  } finally {
    await log.close();
  }
  for (let attempt = 0; attempt < 300; attempt++) {
    if (failure) throw failure;
    const output = await readFile(logPath, 'utf8');
    if (server.exitCode !== null) throw new Error(`Java server failed: ${output}`);
    if (output.includes('http://localhost:8081')) return;
    await delay(100);
  }
  throw new Error(`Java server did not start within 30 seconds; see ${logPath}`);
}

async function stop() {
  if (server?.pid && server.exitCode === null && server.signalCode === null) {
    const exited = once(server, 'exit');
    server.kill();
    await exited;
  }
}

try {
  console.log(`Testing Spring Boot executable JAR with JSON storage: ${dataDir}`);
  await start();
  // Each suite has its own clients and runs sequentially against the same data.
  await run(process.execPath, ['--test', '--test-isolation=none', 'tests/api.test.mjs']);
  await run(process.execPath, ['--test', '--test-isolation=none', 'tests/demo-chat.test.mjs']);
  await stop();
  await start();
  await run(process.execPath, ['tests/persistence-check.mjs']);
  console.log('PASS: monolith regression suites and persistence after restart.');
} finally {
  await stop();
  console.log(`Test data retained for inspection: ${dataDir}`);
}
