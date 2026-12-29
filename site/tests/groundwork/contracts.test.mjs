import assert from 'node:assert/strict';
import fs from 'node:fs';
import { test } from 'node:test';
import { fixture, mock, protectedRecord, props, sample } from '../../src/contracts/fixtures.ts';
import { kinds } from '../../src/contracts/data.ts';
import { defaults, motion, parse, read } from '../../src/contracts/preferences.ts';
import { project } from '../../src/data/project.ts';
import { register } from '../../src/registry.ts';

test('fixtures cover every kind and projections fail closed', () => {
  assert.deepEqual([...new Set(fixture.records.map(r => r.kind))], kinds);
  assert.equal(sample.input, props.stage);
  for (const level of [undefined, 'bad', 'blind', 'guided']) {
    const p = project(fixture, level);
    const bytes = JSON.stringify(p);
    assert.doesNotMatch(bytes, /Private event|event:secret|Secret move|Protected answer|clips\/a.mp4/);
    assert.ok(p.get('veil:' + protectedRecord.share));
    assert.equal(p.level, level === 'guided' ? level : 'blind');
    assert.equal(p.search.some(s => s.title === 'Dash'), level === 'guided');
    assert.throws(() => { p.records[0].title = 'edited'; }, TypeError);
  }
  const full = project(fixture, 'complete');
  assert.equal(full.get(protectedRecord.key).title, 'Private event');
  assert.ok(full.search.some(d => d.title === 'Secret move'));
});
test('corrupt storage fails closed and system motion preference wins', () => {
  for (const value of [null, '{}', 'invalid', '{"level":"complete"}']) assert.deepEqual(parse(value), defaults);
  assert.deepEqual(read(), defaults);
  assert.equal(motion(defaults, true), false);
  assert.equal(motion({ ...defaults, fieldGuide: true }, false), false);
  assert.equal(motion(defaults, false), true);
});
test('specific overrides replace the default, duplicates and missing references fail', () => {
  const entries = { 'stage/entry.ts': mock };
  const r = register(entries, fixture.records);
  assert.equal(r.select('stage', props.stage.record)[0].client, 'clients/stage/launch.js');
  assert.equal(r.select('stage', props.stage.record)[0].instance, props.stage.record.share);
  assert.throws(() => register({ ...entries, 'other/entry.ts': { ...mock, issue: 8 } }, fixture.records), /duplicate provider/);
  assert.throws(() => register(entries, []), /missing boss:demo/);
  assert.throws(() => register(entries, fixture.records, true), /before release/);
});

const forbidden = /(?:node:|['"](?:fs|path|child_process)(?:\/|['"])|(?:from\s*|import\s*\(?|require\s*\()\s*['"][^'"]*(?:wiki\/|mods\/|core\/|\.private|\.json|\.md['"]|\?raw|scripts\/prepare)|import\.meta\.(?:glob|env\b)|Astro\.glob|github\.com\/repos|api\.github|fetch\s*\(\s*['"][^'"]*(?:wiki|github|mods|core)\/|process\.env|GITHUB_TOKEN|readFile|astro:content)/;
test('content enters through preparation, never through a view or browser module', () => {
  for (const path of fs.globSync('src/**/*.{astro,js,jsx,mjs,ts,tsx}')) {
    if (['src/data/index.ts', 'src/data/links.ts', 'src/registry.ts'].includes(path)) continue;
    const source = fs.readFileSync(path, 'utf8');
    if (path === 'src/scripts/renderer-adapter.ts') {
      for (const line of source.trim().split('\n')) assert.match(line, /^export \{[\w, ]+\} from '\.\.\/\.\.\/\.\.\/wiki\/site\/(model|weapon)\.js';$/);
      continue;
    }
    assert.doesNotMatch(source, forbidden, path);
    if (/^src\/(scripts|features)\/.*\.[jt]sx?$/.test(path) && !path.endsWith('/entry.ts')) {
      assert.doesNotMatch(source, /getSite\b|data\/index\b/, path);
    }
  }
  for (const bad of ["import { readFile } from 'node:fs'", "import x from '../../wiki/facts/a.json'", 'import.meta.glob("*")', 'fetch("https://api.github.com")']) assert.match(bad, forbidden);
});

test('route fragments are distinct from owning pages and proof URLs never escape the base', async () => {
  const { destination, href } = await import('../../src/data/links.ts');
  assert.deepEqual(destination('part:demo', () => 'armory/weapons/#demo'), { page: 'armory/weapons/', fragment: 'demo' });
  assert.equal(href('boss:demo', 'swing'), '/proof/boss/demo/#swing');
  assert.throws(() => destination('item:demo', () => '../private/'), /invalid path/);
});

test('every slot has a public invocation and the sample client releases its lease', async () => {
  const { slots } = await import('../../src/contracts/features.ts');
  const { slotProps, useViewer, lease } = await import('../../src/contracts/fixtures.ts');
  assert.deepEqual(Object.keys(slotProps).sort(), [...slots].sort());
  assert.doesNotMatch(JSON.stringify(slotProps), /Private event|Secret move|Protected answer/);
  let releases = 0;
  const api = { acquire: async () => ({ ...lease, release() { releases++; } }) };
  await useViewer(api, {}, new AbortController().signal);
  await useViewer(api, {}, AbortSignal.abort());
  assert.equal(releases, 2);
});
