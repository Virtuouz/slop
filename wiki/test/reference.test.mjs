// The pages about settings, commands, examples and places. See wiki.test.mjs for the others.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { after, before, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { readSample } from '../lib/issues.mjs';
import { readJson } from '../lib/models.mjs';
import { readSettings } from '../lib/reference.mjs';
import { buildSite } from '../lib/site.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
const { issues } = readSample(path.join(root, 'wiki/sample/issues.json'));
const place = fs.mkdtempSync(path.join(os.tmpdir(), 'wiki-reference-'));
after(() => fs.rmSync(place, { recursive: true, force: true }));

let count = 0;
function build(change, shown = issues) {
  const at = path.join(place, String(count++)), texts = path.join(at, 'texts'), out = path.join(at, 'site');
  fs.cpSync(path.join(root, 'wiki/texts'), texts, { recursive: true });
  change?.((file, from, to) => {
    const whole = path.join(texts, file), text = fs.readFileSync(whole, 'utf8');
    assert.ok(text.includes(from), `the test changes ${file}, but doesn't find what`);
    fs.writeFileSync(whole, text.replace(from, () => to));
  }, texts);
  buildSite({ root, texts, out, url: 'https://example.org/slop/', repository: 'some/where', issues: shown, issuesFrom: 'today', date: 'today', cache: path.join(root, 'build/wiki-pictures') });
  return file => fs.readFileSync(path.join(out, file), 'utf8');
}
const fails = (change, ...says) => assert.throws(() => build(change), e => {
  for (const s of says) assert.match(e.message, s);
  return true;
});

let read;
before(() => { read = build(); });

test('every settings file has its page with the defaults of the project', () => {
  for (const name of Object.keys(readSettings(root))) read(`settings/${name.replace(/^slop_/, '').replaceAll('_', '-')}/index.html`);
  const { roll_cost: cost } = readSettings(root).slop_combat;
  assert.ok(read('settings/combat/index.html').includes(`<code>roll_cost</code> <span class="soft">${cost}</span>`));
});

test('a setting or command without a text fails the build, and so does a text without one', () => {
  fails(edit => {
    edit('settings/slop_combat.md', '- `roll_cost`', '- `roll_price`');
    edit('commands/slop.md', '- `slop reload`', '- `slop relode`');
  }, /slop_combat\.md: the text for the setting roll_cost is missing/, /there is no setting "roll_price"/, /slop\.md: the text for the command \/slop reload is missing/, /there is no command "\/slop relode"/);
  fails((_, texts) => {
    fs.rmSync(path.join(texts, 'settings/slop_core.md'));
    fs.rmSync(path.join(texts, 'commands/affix.md'));
  }, /the texts for config\/slop_core\.json are missing/, /the texts for the command \/affix are missing/);
});

test('commands say who may use them', () => {
  const page = read('commands/index.html'), level = key => new RegExp(`id="${key}">.*?<b class="who-may l(\\d)">`).exec(page)?.[1];
  assert.equal(level('slop-reload'), '2');
  assert.equal(level('affix-log'), '0');
  assert.equal(level('slop-bosses-reset-confirm'), '3');
  // What can be left out, and what can't.
  assert.ok(page.includes('<code>/slop facts set &lt;fact&gt; [count]</code>'));
  assert.ok(page.includes('<code>/slop_poi explain</code> <code>/slop_poi explain &lt;poi&gt; &lt;seed&gt;'));
});

test('a command that names a surprise is hidden from the page and the search', () => {
  const page = read('commands/index.html'), open = page.replace(/data-veil="[^"]*"/g, '');
  assert.doesNotMatch(open, /slop_bosses lives/);
  assert.doesNotMatch(read('search.json'), /slop_bosses lives/);
  assert.ok([...page.matchAll(/data-veil="([^"]*)"/g)].some(m => Buffer.from(m[1], 'base64').toString().includes('slop_bosses lives')));
});

test('settings of a hidden boss are hidden', () => {
  const s = readSettings(root).slop_bosses.bosses.ondine;
  assert.ok(s, 'the test needs a boss called ondine');
  assert.match(read('settings/bosses/index.html'), /Ondine/);
  const hidden = build((edit, texts) => {
    const file = path.join(texts, 'bosses/ondine.md');
    fs.writeFileSync(file, `spoiler:\n${fs.readFileSync(file, 'utf8')}`);
    edit('pages/order.md', '[Aveline](/bosses/aveline/) and [Ondine](/bosses/ondine/) wait', '[Aveline](/bosses/aveline/) waits');
    edit('gear/trims.md', '[Ondine](/bosses/ondine/)', 'Ondine');
  }, issues.filter(i => !i.title.includes('Ondine')));
  assert.doesNotMatch(hidden('settings/bosses/index.html').replace(/data-veil="[^"]*"/g, ''), /ondine/i);
});

test('an example is what the file says, and one that is gone fails the build', () => {
  const file = 'core/src/gametest/resources/data/slop_core_test/slop_gate/door.json';
  const shown = /<code>(\{[^<]*opens_when[^<]*)<\/code>/.exec(read('makers/facts/index.html'))[1].replaceAll('&quot;', '"').replaceAll('&#39;', "'").replaceAll('&amp;', '&');
  assert.deepEqual(JSON.parse(shown), readJson(path.join(root, file)));
  fails(edit => {
    edit('makers/facts.md', file, file.replace('door', 'gone'));
    edit('makers/jobs.md', 'Jobs.job("slop_core", "steps")', 'Jobs.job("slop_core", "no such job")');
    edit('makers/scenes.md', '{{example mods/', '{{example docs/');
  }, /the example \S+gone\.json doesn't exist/, /JobsGameTest\.java has no line with/, /comes out of a file that the project's tests load/);
});

test('the menu is short enough for a phone, and what isn\'t in it is linked', () => {
  const page = read('makers/index.html');
  assert.equal(/<nav[^>]*>(.*?)<\/nav>/.exec(page)[1].match(/<a /g).length, 6);
  for (const to of ['makers/', 'settings/', 'commands/']) assert.ok(/<footer>[^]*<\/footer>/.exec(page)[0].includes(`href="/slop/${to}"`), to);
  assert.ok(read('mods/index.html').includes('href="/slop/makers/" class="card'));
  assert.ok(read('mobs/index.html').includes('<a href="/slop/keywords/">keywords</a>'));
});

test('pictures of test places are labelled as examples', () => {
  const page = read('places/index.html');
  const places = readJson(path.join(root, 'wiki/facts/places.json'));
  assert.equal(page.match(/<b class="old">Example<\/b>/g).length, places.length);
  for (const p of places) for (const r of p.rooms) assert.ok(page.includes(`>${r.spot + 1}</text>`));
});

test('a wrong name for a diagram or place says which there are', () => {
  fails(edit => {
    edit('pages/combat.md', '{{diagram roll}}', '{{diagram role}}');
    edit('pages/places.md', '{{place keep}}', '{{place castle}}');
  }, /there is no diagram "role"\. Known: roll, /, /there is no place "castle"\. Known: /);
});
