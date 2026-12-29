import assert from 'node:assert/strict';
import fs from 'node:fs';
import { test } from 'node:test';
import { getSite } from '../../src/data/index.ts';
import { leaks } from '../../../wiki/lib/spoilers.mjs';

const read = name => JSON.parse(fs.readFileSync('.private/' + name + '.json'));
test('catalog covers all original page types including every weapon and armor set', () => {
  const inventory = read('inventory'), site = getSite(), p = site.project('complete');
  for (const key of Object.values(inventory)) assert.ok(p.get(key), key);
  for (const w of p.all('weapon')) assert.equal(inventory['gear/weapons/' + w.id + '/'], w.key);
  for (const s of p.all('set')) assert.equal(inventory['gear/sets/' + s.id.replaceAll('_','-') + '/'], s.key);
  for (const kind of ['home','index','boss','follower','family','tier','keyword','comparison','weapon','armor','gem','item','biome','place','event','mod','guide','maker','settings','command','progress','surprises','search','404']) {
    assert.ok(p.all(kind).length, kind);
  }
  assert.equal(new Set(p.records.map(r => r.share)).size, p.records.length);
  assert.equal(p.release.status, 'unknown');
  for (const level of ['blind','guided']) {
    const safe = site.project(level);
    assert.deepEqual(leaks(JSON.stringify(safe), read('secrets')), []);
    for (const doc of safe.search) if (doc.fragment) assert.ok(safe.get(doc.key)?.anchors.includes(doc.fragment), doc.title);
  }
  const boss = p.get('boss:aveline');
  assert.ok(boss.detail.phases.length);
  assert.deepEqual(boss.detail.loot.map(g => g.audience), ['party', 'player']);
  assert.ok(boss.detail.models[0].bounds[1][1] > 0);
  assert.equal(boss.detail.phases[0].form, undefined);
  assert.equal(p.all('tier').length, p.all('family').flatMap(f => f.detail.tiers).length);
});

test('the proof HTML and wiki reflect a changed threshold, advice and issue', async t => {
  const routes = read('routes');
  if (!routes.proof) return t.skip('The proof layout has been replaced');
  const { spawnSync } = await import('node:child_process');
  const { resolve, join } = await import('node:path');
  const { copyProject } = await import('../../../wiki/test/temp.mjs');
  const { catalog, snapshot } = await import('../../../wiki/lib/catalog.mjs');
  const { buildSite } = await import('../../../wiki/lib/site.mjs');
  const { url } = await import('../../scripts/prepare.mjs');
  const dir = resolve(fs.mkdtempSync('.private/changed-')), root = join(dir, 'project');
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  copyProject(resolve('..'), root);
  for (const folder of ['wiki/texts', 'gradle']) fs.cpSync(resolve('..', folder), join(root, folder), { recursive: true });
  const file = join(root, 'wiki/facts/bosses.json'), data = JSON.parse(fs.readFileSync(file));
  const boss = data.config.bosses.aveline;
  const share = boss.phase_health[0] === 0.61 ? 0.62 : 0.61;
  boss.phase_health[0] = share;
  fs.writeFileSync(file, JSON.stringify(data));
  const source = join(root, 'wiki/texts/bosses/aveline.md'), text = fs.readFileSync(source, 'utf8');
  const number = Number(/^issues: (\d+)/m.exec(text)[1]);
  fs.writeFileSync(source, text.replace(/^## first: .*$/m, '$&\nwatch: Test warning.\nresponse: Test response.'));
  const title = 'Changed fixture issue';
  const input = {
    root, url, cache: resolve('../build/wiki-pictures'), out: join(dir, 'wiki'), repository: 'Virtuouz/slop',
    date: '2026-12-29', saved: '2026-12-29', issuesFrom: 'test',
    issues: [{ number, title, labels: ['status:in-progress'], state: 'open' }],
  };
  buildSite(input);
  const changed = snapshot(catalog(input), input).snapshot;
  fs.writeFileSync(join(dir, 'catalog.json'), JSON.stringify(changed));
  const result = spawnSync(process.execPath, ['node_modules/astro/astro.js', 'build', '--outDir', join(dir, 'astro')], {
    env: { ...process.env, SLOP_TEST_CATALOG: join(dir, 'catalog.json') }, encoding: 'utf8',
  });
  assert.equal(result.status, 0, result.stderr);
  const { file: page } = routes.expected.find(r => r.key === 'boss:aveline');
  for (const path of ['wiki/bosses/aveline/index.html', 'astro/' + page]) {
    const html = fs.readFileSync(join(dir, path), 'utf8');
    for (const expected of [title, Math.round(share * 100) + '%', 'Test warning.', 'Test response.']) {
      assert.ok(html.includes(expected), path + ' missing ' + expected);
    }
  }
});
