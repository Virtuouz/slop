import assert from 'node:assert/strict';
import fs from 'node:fs';
import { test } from 'node:test';
import { saveIssues } from '../../scripts/prepare.mjs';
import { WikiError } from '../../../wiki/lib/problems.mjs';
import { checkOutput } from '../../scripts/check-output.mjs';

test('trusted fetch sanitizes the response and never falls back on failure', async t => {
  const dir = fs.mkdtempSync('.private/issues-'), file = dir + '/live.json';
  t.after(() => fs.rmSync(dir, { recursive: true }));
  const token = 'test-credential';
  t.mock.method(globalThis, 'fetch', async (_, init) => {
    assert.equal(init.headers.authorization, 'Bearer ' + token);
    return Response.json([{ number: 2, title: 'Example', state: 'closed', labels: ['area:wiki'],
      body: token, user: { login: token }, closed_at: '2026-01-01' }]);
  });
  await saveIssues(file, token);
  assert.equal(fs.readFileSync(file, 'utf8').includes(token), false);
  assert.equal(JSON.parse(fs.readFileSync(file)).issues[0].closed, '2026-01-01');
  globalThis.fetch.mock.mockImplementation(async () => new Response(null, { status: 503 }));
  await assert.rejects(saveIssues(file, token), /503/);
  await assert.rejects(saveIssues(file, ''), /token/);
});
test('duplicate route, bad anchor, missing media and leak are reported together', t => {
  const dist = fs.mkdtempSync('.private/fault-');
  t.after(() => fs.rmSync(dist, { recursive: true }));
  fs.writeFileSync(dist + '/index.html', '<a href="#wrong">Text</a><img src="/slop/missing.png">');
  fs.writeFileSync(dist + '/INDEX.html', 'duplicate');
  fs.writeFileSync(dist + '/search.json', '["protected phrase"]');
  assert.throws(() => checkOutput({ dist, base: '/slop/', secrets: ['protected phrase'] }), e => {
    assert.ok(e instanceof WikiError);
    for (const pattern of [/duplicate path/, /index.html: missing anchor/, /missing.png/, /search.json: gives away/]) assert.match(e.message, pattern);
    return true;
  });
});

test('an untrusted selection exits nonzero', () => {
  const { spawnSync } = process.getBuiltinModule('node:child_process');
  const run = spawnSync(process.execPath, ['scripts/select-target.mjs'], {
    env: { ...process.env, GITHUB_EVENT_NAME: 'pull_request' }, encoding: 'utf8',
  });
  assert.equal(run.status, 1);
  assert.match(run.stderr, /trusted main|verified.json/);
});
