import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { test } from 'node:test';
import { catalog, snapshot } from '../lib/catalog.mjs';
import { readSample } from '../lib/issues.mjs';
import { buildSite, WikiError } from '../lib/site.mjs';
import { copyProject, folder } from './temp.mjs';

const root = path.resolve(import.meta.dirname, '../..'), place = folder('test');
const options = {
  root, ...readSample(path.join(root, 'wiki/sample/issues.json')), repository: 'Virtuouz/slop',
  url: 'https://example.org/slop/', date: '2026-12-29', commit: '123456789', issuesFrom: 'the sample',
  cache: path.join(root, 'build/wiki-pictures'), media: path.join(place, 'no-media'),
};

test('the same changed fact, issue and attack text feed both writers', () => {
  const from = path.join(place, 'copy'), out = path.join(place, 'site');
  copyProject(root, from);
  for (const dir of ['gradle', 'wiki/texts']) fs.cpSync(path.join(root, dir), path.join(from, dir), { recursive: true });
  const fact = path.join(from, 'wiki/facts/bosses.json'), json = JSON.parse(fs.readFileSync(fact));
  json.config.bosses.aveline.phase_health[0] = 0.61;
  fs.writeFileSync(fact, JSON.stringify(json));
  const text = path.join(from, 'wiki/texts/bosses/aveline.md');
  fs.writeFileSync(text, fs.readFileSync(text, 'utf8').replace(/## first: .*\n/, '$&watch: Wait for {bosses.aveline.health} health.\nresponse: Move aside.\nadvice: Keep moving.\n'));
  const issues = [{ number: 84, title: 'Changed test issue', labels: ['status:in-progress'], state: 'open' }];
  const input = { ...options, root: from, out, issues };
  const data = catalog(input);
  const result = snapshot(data, input);
  const boss = result.snapshot.records.find(r => r.key === 'boss:aveline');
  assert.equal(boss.state, 'work');
  assert.equal(boss.detail.phases[0].lower, 0.61);
  assert.ok(boss.detail.phases[2].attackIds.includes('pendulum'));
  assert.equal(boss.detail.phases[2].form, undefined);
  assert.equal(boss.detail.attacks[0].response, 'Move aside.');
  assert.match(boss.detail.attacks[0].watch, /Wait for \d+ health/);
  assert.equal(result.snapshot.issues[0].title, issues[0].title);
  assert.ok(data.warnings.some(w => w.includes('issue #162')));
  const written = buildSite(input);
  const html = fs.readFileSync(path.join(out, 'bosses/aveline/index.html'), 'utf8');
  for (const value of ['61%', issues[0].title, 'Move aside.', 'Keep moving.', boss.detail.attacks[0].watch]) assert.ok(html.includes(value), value);
  assert.equal(written.pages, Object.keys(result.inventory).length);
  for (const to of Object.keys(result.inventory)) assert.ok(fs.existsSync(path.join(out, to || 'index.html')), to);
});

test('one catalog pass reports unrelated text errors and an orphan clip', () => {
  const texts = path.join(place, 'bad'), clips = path.join(place, 'clips');
  fs.cpSync(path.join(root, 'wiki/texts'), texts, { recursive: true });
  fs.appendFileSync(path.join(texts, 'pages/start.md'), '\n{wrong_number}');
  fs.appendFileSync(path.join(texts, 'mobs/spider.md'), '\n## no_such_move\nTest.');
  fs.mkdirSync(clips);
  fs.writeFileSync(path.join(clips, 'orphan.json'), JSON.stringify({
    still: 'test.webp', width: 10, height: 10, filmed: 'today', from: [], fingerprint: '',
  }));
  assert.throws(() => catalog({ ...options, texts, clips }), e => {
    assert.ok(e instanceof WikiError);
    for (const file of ['pages/start.md', 'mobs/spider.md', 'clips/orphan.json']) assert.ok(e.problems.some(p => p.includes(file)));
    return true;
  });
});
