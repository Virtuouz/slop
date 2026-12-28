// The removal of the tests' folders, tried in a folder of its own.
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { after, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { folder, sweep } from './temp.mjs';

const here = path.dirname(fileURLToPath(import.meta.url));
const sandbox = folder('test');
after(() => fs.rmSync(sandbox, { recursive: true, force: true }));

test('only old folders of the tests are swept away', () => {
  const tmp = path.join(sandbox, 'sweep');
  const make = (name, days) => {
    const at = path.join(tmp, name);
    fs.mkdirSync(path.join(at, 'inside'), { recursive: true });
    const then = new Date(Date.now() - days * 24 * 60 * 60 * 1000);
    fs.utimesSync(at, then, then);
  };
  const gone = ['wiki-gear-AbC123', 'wiki-reference-000000', 'wiki-test-zZzZzZ'];
  const stay = ['wiki-test-new111', 'wiki-other-AbC123', 'wiki-test-AbC1234', 'wiki-test', 'my-wiki-test-AbC123', 'elsewhere'];
  for (const name of gone) make(name, 2);
  for (const name of stay) make(name, name === 'wiki-test-new111' ? 0.5 : 2);
  // Neither a file of such a name, nor a link, nor what it points to.
  fs.writeFileSync(path.join(tmp, 'wiki-test-file11'), 'x');
  fs.symlinkSync(path.join(tmp, 'elsewhere'), path.join(tmp, 'wiki-test-link11'));
  sweep(tmp, Date.now() + 1000);
  assert.deepEqual(fs.readdirSync(tmp).sort(), [...stay, 'wiki-test-file11', 'wiki-test-link11'].sort());
  assert.ok(fs.existsSync(path.join(tmp, 'elsewhere/inside')));
});

/** The names in a folder, once it is empty or five seconds have passed: the watcher takes a moment. */
async function names(at) {
  for (let i = 0; i < 100 && fs.readdirSync(at).length; i++) await new Promise(done => setTimeout(done, 50));
  return fs.readdirSync(at);
}

/** Runs a script that makes a folder in a temporary folder of its own, and says what is left of it. */
async function left(name, then, signal) {
  const tmp = path.join(sandbox, name);
  fs.mkdirSync(tmp);
  const script = `import { folder } from ${JSON.stringify(path.join(here, 'temp.mjs'))}; folder('test'); console.log('made'); ${then}`;
  const child = spawn(process.execPath, ['--input-type=module', '-e', script], { env: { ...process.env, TMPDIR: tmp }, stdio: ['ignore', 'pipe', 'inherit'] });
  let made = false;
  child.stdout.on('data', () => {
    made = true;
    if (signal) child.kill(signal);
  });
  const [code, by] = await new Promise(done => child.on('close', (...how) => done(how)));
  assert.ok(made, 'the folder was never made');
  return { folders: await names(tmp), code, by };
}

// Busy without a break, like a test that builds the site.
const busy = 'const end = Date.now() + 30000; while (Date.now() < end);';
for (const signal of ['SIGINT', 'SIGTERM', 'SIGKILL']) {
  test(`a run stopped by ${signal} leaves no folder`, { skip: os.platform() === 'win32' }, async () => {
    const after = await left(signal, busy, signal);
    assert.deepEqual(after.folders, []);
    assert.equal(after.by, signal);
  });
}

test('a run that ends or fails leaves no folder', async () => {
  assert.deepEqual((await left('ends', '')).folders, []);
  const failed = await left('fails', 'process.exitCode = 1; throw new Error("on purpose, for a test");');
  assert.deepEqual(failed.folders, []);
  assert.equal(failed.code, 1);
});
