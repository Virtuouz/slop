import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';
import { test } from 'node:test';
import { select, target } from '../../scripts/select-target.mjs';
import { judge } from '../../../wiki/check-pr.mjs';

test('only a current, verified main revision can switch, fail safely and revert', t => {
  const root = fs.mkdtempSync('.private/switch-'), sha = 'a'.repeat(40);
  t.after(() => fs.rmSync(root, { recursive: true }));
  const run = { root, event: 'issues', ref: 'refs/heads/main', sha, main: sha, wiki: 'success', astro: 'failure' };
  const file = root + '/site/publish-target.txt';
  assert.throws(() => select(run), /Missing artifact/);
  for (const dir of ['build/wiki','site/dist']) {
    fs.mkdirSync(root + '/' + dir, { recursive: true });
    for (const page of ['index.html','404.html']) fs.writeFileSync(path.join(root, dir, page), 'ok');
  }
  assert.equal(select(run), 'build/wiki');
  for (const bad of ['','wiki','astro ','astro\nastro','astro\n\n']) {
    fs.writeFileSync(file, bad);
    assert.throws(() => target(root), /only astro/);
  }
  fs.writeFileSync(file, 'astro\n');
  assert.throws(() => select(run), /verification/);
  run.astro = 'success';
  assert.throws(() => select({ ...run, verified: { sha, release: false } }), /verification/);
  run.verified = { sha, release: true };
  assert.equal(select(run), 'site/dist');
  assert.throws(() => select({ ...run, main: 'b'.repeat(40) }), /Stale/);
  assert.throws(() => select({ ...run, event: 'pull_request' }), /trusted/);
  fs.unlinkSync(file);
  assert.equal(select(run), 'build/wiki');
});

test('an edited PR still needs texts or a reason when gameplay changes', t => {
  const root = fs.mkdtempSync('.private/pr-');
  t.after(() => fs.rmSync(root, { recursive: true }));
  function git(...args) {
    const r = spawnSync('git', args, { cwd: root, encoding: 'utf8' });
    assert.equal(r.status, 0, r.stderr);
    return r.stdout.trim();
  }
  git('init', '-q');
  git('config','user.name','Test');
  git('config','user.email','test@example.invalid');
  git('config','commit.gpgSign','false');
  git('commit','--allow-empty','-qm','Base');
  const base = git('rev-parse','HEAD');
  const check = (PR_BODY = '', BASE_SHA = base) => spawnSync(process.execPath, [path.resolve('../wiki/check-pr.mjs')],
    { cwd: root, stdio: ['pipe','inherit','inherit'], env: { ...process.env, PR_BODY, BASE_SHA } }).status;
  const commit = file => {
    fs.mkdirSync(path.dirname(path.join(root, file)), { recursive: true });
    fs.writeFileSync(path.join(root, file), 'changed');
    git('add','.');
    git('commit','-qm','Change');
  };
  commit('mods/example/src/main/java/Change.java');
  commit('wiki/facts/example.json');
  assert.equal(check(), 1);
  commit('site/src/styles/shell.css');
  assert.equal(check(), 1);
  assert.equal(check('Wiki: nothing to change, because only logging changed'), 0);
  assert.equal(check('Wiki: nothing to change, because ...'), 1);
  assert.equal(check('', 'invalid'), 1);
  commit('wiki/texts/pages/start.md');
  assert.equal(check(), 0);
  assert.ok(judge(['core/src/test/java/Test.java','mods/a/src/main/resources/textures/a.png'], '').ok);
  assert.match(fs.readFileSync('../.github/workflows/wiki-note.yml', 'utf8'), /opened, edited, synchronize, reopened/);
});

test('workflow separates read-only fetch, verification, selection and Pages permissions', () => {
  const source = fs.readFileSync('../.github/workflows/wiki.yml', 'utf8');
  const jobs = Object.fromEntries([...source.matchAll(/^  (\w+):\n([\s\S]*?)(?=^  \w+:\n|$(?![\s\S]))/gm)]
    .map(([, key, text]) => [key, text]));
  assert.match(jobs.input, /--issues build\/input\/issues.json/);
  assert.equal(source.match(/GITHUB_TOKEN:/g).length, 1);
  for (const job of [jobs.build, jobs.astro]) {
    assert.doesNotMatch(job, /GITHUB_TOKEN:|pages: write|upload-pages-artifact/);
    assert.match(job, /WIKI_ISSUES=/);
  }
  assert.doesNotMatch(jobs.build, /npm/);
  assert.match(jobs.astro, /npm --prefix site run verify[\s\S]*upload-artifact/);
  assert.match(jobs.writers, /needs: \[build, astro\]/);
  assert.match(jobs.select, /github.event_name != 'pull_request'/);
  assert.match(jobs.select, /commits\/main[\s\S]*select-target.mjs[\s\S]*upload-pages-artifact/);
  assert.equal(source.match(/upload-pages-artifact/g).length, 1);
  assert.equal(source.match(/pages: write/g).length, 1);
  assert.match(jobs.deploy, /needs: select[\s\S]*pages: write/);
});
