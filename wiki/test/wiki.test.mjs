// Run with `node --test wiki/test/*.test.mjs`. Builds the real site into a folder of its own, with small changes.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { after, before, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import crypto from 'node:crypto';
import { changesWiki, judge, reason } from '../check-pr.mjs';
import { biomeFacts } from '../lib/biomes.mjs';
import { contentOf, fetchClips, fingerprint, readClips } from '../lib/clips.mjs';
import { blocks, escape } from '../lib/html.mjs';
import { pick, readSample, stateOf, together } from '../lib/issues.mjs';
import { bossLook, readJson, readModel, tierLook } from '../lib/models.mjs';
import { readPng, writePng } from '../lib/png.mjs';
import { buildSite } from '../lib/site.mjs';
import { leaks, readSpoilers } from '../lib/spoilers.mjs';
import { Creature } from '../site/model.js';
import { copyProject, folder, written } from './temp.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
const { issues } = readSample(path.join(root, 'wiki/sample/issues.json'));
const place = folder('test');
after(() => assert.deepEqual(written(), []));

let count = 0;
/** @param change gets a copy of the texts to change */
function build({ change, ...options } = {}) {
  const at = path.join(place, String(count++)), texts = path.join(at, 'texts');
  fs.cpSync(path.join(root, 'wiki/texts'), texts, { recursive: true });
  if (change) change(texts);
  const out = path.join(at, 'site');
  const result = buildSite({ root, texts, out, url: 'https://example.org/slop/', repository: 'some/where', issues, issuesFrom: 'today', date: 'today', cache: path.join(root, 'build/wiki-pictures'), ...options });
  return { ...result, out, read: file => fs.readFileSync(path.join(out, file), 'utf8') };
}
const edit = (texts, file, from, to) => {
  const whole = path.join(texts, file), text = fs.readFileSync(whole, 'utf8');
  assert.match(text, from, `the test changes ${file}, but doesn't find what`);
  fs.writeFileSync(whole, text.replace(from, to));
};
const fails = (change, ...says) => assert.throws(() => build({ change }), e => {
  for (const s of says) assert.match(e.message, s);
  return true;
});
const pagesOf = out => fs.readdirSync(out, { recursive: true }).map(String).filter(f => /\.(html|json|js|svg|css)$/.test(f) && !f.startsWith('models'));
const behindVeils = html => [...html.matchAll(/data-veil="([^"]*)"/g)].map(m => Buffer.from(m[1], 'base64').toString()).join('\n');

let site;
before(() => { site = build(); });

test('builds a page for every mob, form and boss', () => {
  for (const f of ['index.html', '404.html', 'mobs/creeper/index.html', 'mobs/zombie/nether-star/index.html', 'bosses/morwenna/index.html', 'progress/index.html', 'search/index.html']) site.read(f);
  assert.match(site.read('mobs/creeper/netherite/index.html'), /<h1>Bloodfire Behemoth<\/h1>/);
});

test('a mob without a text fails the build and says what to do', () => {
  fails(t => fs.rmSync(path.join(t, 'mobs/creeper.md')), /wiki\/texts\/mobs\/creeper\.md: the texts for the mob "creeper" are missing/, /Copy another file/);
  fails(t => fs.rmSync(path.join(t, 'bosses/ondine.md')), /the texts for the boss "ondine" are missing/);
  fails(t => fs.rmSync(path.join(t, 'mods/combat.md')), /the mod in mods\/combat is missing/);
});

test('a new mob fails the build until it has its texts', () => {
  const copy = path.join(place, 'project');
  // What the wiki reads, with a cow that looks like a zombie.
  copyProject(root, copy);
  const assets = path.join(copy, 'mods/mob-affixes/src/main/resources/assets/slop_mob_affixes');
  const lang = path.join(assets, 'lang/en_us.json'), names = readJson(lang);
  for (const dir of ['looks', 'geo/look', 'animations/look', 'textures/entity/look']) {
    fs.mkdirSync(path.join(assets, dir, 'cow'));
    for (const f of fs.readdirSync(path.join(assets, dir, 'zombie')).filter(f => /^zombie_(leather|gold)/.test(f))) fs.copyFileSync(path.join(assets, dir, 'zombie', f), path.join(assets, dir, 'cow', f.replace('zombie', 'cow')));
  }
  for (const t of ['leather', 'gold']) names[`form.slop_mob_affixes.cow.${t}`] = `Cow of ${t}`;
  fs.writeFileSync(lang, JSON.stringify(names));
  assert.throws(() => build({ root: copy }), /wiki\/texts\/mobs\/cow\.md: the texts for the mob "cow" are missing/);
  const cow = text => t => fs.writeFileSync(path.join(t, 'mobs/cow.md'), text);
  assert.throws(() => build({ root: copy, change: cow('name: Cows\ncolor: #333333\n\nCows.\n\n## leather\nA cow.\n') }), /cow\.md: the text for Cow of gold \(Gold\) is missing/);
  const s = build({ root: copy, change: cow('name: Cows\ncolor: #333333\n\nCows.\n\n## leather\nA cow.\n\n## gold\nA cow.\n') });
  assert.match(s.read('mobs/cow/gold/index.html'), /<h1>Cow of gold<\/h1>/);
});

function biomeProject(at) {
  const copy = path.join(place, at);
  copyProject(root, copy);
  return copy;
}

/** The project with the example biomes and a test biome as if the mod had them as its own. */
function withBiomes(at, boss) {
  const copy = biomeProject(at);
  const biomes = path.join(copy, 'mods/biomes/src/main'), tests = path.join(root, 'mods/biomes/src/gametest/resources/data/slop_biomes_test');
  fs.cpSync(path.join(biomes, 'resources/resourcepacks/example/data/slop_biomes_example'), path.join(biomes, 'resources/data/slop_biomes_example'), { recursive: true });
  // Blocks with their thickness, one of them twice.
  const grey = path.join(biomes, 'resources/data/slop_biomes_example/slop_biomes/ground/grey.json');
  fs.writeFileSync(grey, JSON.stringify({ ...JSON.parse(fs.readFileSync(grey, 'utf8')), cliff: [{ 'minecraft:tuff': 2, 'minecraft:stone': 1 }, { 'minecraft:tuff': 2 }] }));
  fs.cpSync(path.join(tests, 'slop_biomes/biome/ash.json'), path.join(biomes, 'resources/data/slop_biomes_example/slop_biomes/biome/ash.json'));
  const lang = path.join(biomes, 'resources/assets/slop_biomes_example/lang/en_us.json');
  fs.mkdirSync(path.dirname(lang), { recursive: true });
  fs.writeFileSync(lang, JSON.stringify({ 'biome.slop_biomes_example.grey_wood': 'Grey Wood', 'biome.slop_biomes_example.grey_moor': 'Sallow Moor', 'biome.slop_biomes_example.ash': 'Cinder Waste' }));
  const file = path.join(biomes, 'resources/data/slop_biomes_example/slop_biomes/biome/grey_wood.json');
  const life = readJson(path.join(tests, 'slop_biomes/life/residents.json'));
  if (boss) life.boss = boss;
  fs.writeFileSync(file, JSON.stringify({ ...readJson(file), life }));
  return copy;
}
const biomeTexts = t => {
  fs.mkdirSync(path.join(t, 'biomes'), { recursive: true });
  for (const [id, text] of [['grey_wood', 'Old trees under a grey sky.'], ['grey_moor', 'Bare and wet.'], ['ash', 'Nothing grows.']]) fs.writeFileSync(path.join(t, `biomes/${id}.md`), `${text}\n`);
};

test('only a rare Overworld land has a line about its shape', () => {
  const shape = (profile, spot = { every: 5000 }, dimension = 'minecraft:overworld', stretch) =>
    Object.fromEntries(biomeFacts({ location: { [dimension]: spot }, shape: { profile, stretch } }))['Shape in the normal Overworld'];
  const basin = [{ at: 0, height: -28 }, { at: 127, height: 0 }];
  assert.deepEqual(shape(basin), ['Up to 28 blocks lower than the land around', 'Up to 254 blocks across, smaller where there is little room']);
  assert.deepEqual(shape([{ at: 0, height: 9 }, { at: 30, height: 0 }], { every: 5000 }, 'minecraft:overworld', 3), ['Up to 9 blocks higher than the land around', 'Up to 60 blocks across and 180 long, smaller where there is little room']);
  assert.equal(shape([]), undefined);
  assert.equal(shape(basin, { share: 1 }), undefined);
  assert.equal(shape(basin, { every: 5000 }, 'minecraft:the_nether'), undefined);
});

test('a missing mob list has the life of its dimension and an empty one stays empty', () => {
  const facts = life => Object.fromEntries(biomeFacts({ location: {}, life }));
  assert.deepEqual(facts({}).Mobs, ['As in plains']);
  assert.deepEqual(facts({})['In the Nether'], ['As in Nether wastes']);
  assert.deepEqual(facts({})['In the End'], ['As in End highlands']);
  const rows = facts({ mobs: { 'minecraft:cow': { limit: 2 } }, day: {}, end: { 'minecraft:witch': { weight: 0 } } });
  assert.deepEqual(rows['By day'], ['None']);
  assert.match(rows['At night'][0], /Cow .*limit 2 per chunk/);
  assert.deepEqual(rows['In the End'], ['None']);
});

test('places show the chance, allowed kinds and style factors from the pack', () => {
  const { places } = readJson(path.join(root, 'testbed/src/gametest/places/data/slop_places_test/slop_biomes/biome/frost.json'));
  const rows = Object.fromEntries(biomeFacts({ location: {}, places }));
  assert.deepEqual(rows['Place chance'], ['80% of suitable starts']);
  assert.deepEqual(rows['Allowed places'], ['House (weight 1)']);
  assert.deepEqual(rows['Style weights'], ['Timber ×0']);
});

test('there is no page about biomes while the mods have none', () => {
  const copy = biomeProject('no-biomes');
  fs.rmSync(path.join(copy, 'mods/biomes/src/main/resources/data/slop_biomes/slop_biomes/biome'), { recursive: true });
  const empty = build({ root: copy, change: t => fs.rmSync(path.join(t, 'biomes'), { recursive: true }) });
  assert.ok(!fs.existsSync(path.join(empty.out, 'biomes')));
  assert.doesNotMatch(empty.read('mods/biomes/index.html'), /href="\/slop\/biomes\/"/);
});

test('the everyday lands have pages and pictures', () => {
  for (const [id, neighbors] of Object.entries({
    rustwood: /In place of Forest, Taiga/,
    sleepers_heath: /In place of Plains, Windswept Hills/,
    thawline: /In place of Snowy Plains, Taiga/,
    blackwater_fen: /In place of Swamp, Taiga/,
  })) {
    assert.ok(site.read('biomes/index.html').includes(`/biomes/${id}/`));
    const page = site.read(`biomes/${id}/index.html`);
    assert.match(page, /<h2>Pictures<\/h2>/);
    assert.match(page, neighbors);
    if (id === 'thawline') assert.match(page, /except 3% of Taiga/);
    if (id === 'blackwater_fen') assert.match(page, /except 14% of Taiga/);
  }
});

test('both Nether lands have pictures and say where they grow', () => {
  for (const id of ['red_steppe', 'lamplight_grove']) {
    assert.ok(site.read('biomes/index.html').includes(`/biomes/${id}/`));
    const page = site.read(`biomes/${id}/index.html`);
    assert.match(page, /<h2>Pictures<\/h2>/);
    assert.match(page, /In place of Nether Wastes, Crimson Forest/);
  }
  assert.doesNotMatch(site.read('biomes/lamplight_grove/index.html'), /\bGhast\b/);
});

test('a biome gets a page from its files, and a rare one only after a click', () => {
  const copy = withBiomes('biomes');
  assert.throws(() => build({ root: copy }), /the text about the biome slop_biomes_example:grey_wood is missing/);
  const s = build({ root: copy, change: biomeTexts });
  const wood = s.read('biomes/grey_wood/index.html');
  assert.match(wood, /<h1>Grey Wood<\/h1>/);
  assert.match(wood, /10% of the land it may take/);
  assert.match(wood, /In place of forest biomes, taiga biomes/);
  // From the shared file of its ground and its mood.
  assert.match(wood, /On top: Podzol/);
  assert.match(wood, /On cliffs: Tuff, Stone/);
  assert.match(wood, /background:#8f969c/);
  assert.match(wood, /By day.*Blaze .*weight 3/);
  assert.match(wood, /At night.*Cow .*limit 2 per chunk/);
  assert.match(wood, /Hoglin ×4/);
  assert.match(wood, /Preferred by.*Bula/);
  assert.match(s.read('mods/biomes/index.html'), /href="\/slop\/biomes\/"/);
  // The rare ones are in no address, list or search.
  for (const name of ['grey_moor', 'ash']) assert.ok(!fs.existsSync(path.join(s.out, 'biomes', name)));
  const open = pagesOf(s.out).map(f => s.read(f)).join('\n').replace(/data-veil="[^"]*"/g, '');
  assert.deepEqual(leaks(open, ['Sallow Moor', 'Cinder Waste']), []);
  const hidden = behindVeils(s.read('biomes/index.html'));
  assert.match(hidden, /Sallow Moor/);
  assert.match(hidden, /Cinder Waste/);
});

test('a rare biome may not be named in an open text', () => {
  const copy = withBiomes('biomes-slip');
  assert.throws(() => build({ root: copy, change: t => { biomeTexts(t); edit(t, 'biomes/grey_wood.md', /Old trees/, 'Near Sallow Moor, old trees'); } }), /gives a surprise away: "Sallow Moor"/);
});

test('all other mistakes in a text are named at once', () => {
  fails(t => {
    edit(t, 'mobs/creeper.md', /## fissure\n/, '## fisure\n');
    edit(t, 'keywords.md', /## swift\n.*\n/, '## swift\n');
    edit(t, 'mobs/zombie.md', /\{seal_seconds\}/, '{seal_second}');
    edit(t, 'mobs/spider.md', /A pale spider/, '3 pale spiders');
    edit(t, 'mobs/witch.md', /animation: idle/, 'animation: dance');
    edit(t, 'pages/start.md', /\/mods\/combat\//, '/mods/combat-new/');
    edit(t, 'bosses/aveline.md', /met: command\n/, 'mett: command\n');
    fs.writeFileSync(path.join(t, 'mobs/cow.md'), 'name: Cows\n');
  },
  /the text for the boss's move fissure is missing\. Add a heading "## fissure"/, /"fisure" isn't in the project/, /the text under "## swift" is empty/,
  /there is no number called \{seal_second\}/, /a number is typed by hand/, /no model of this mob has an animation "dance"/,
  /there is no field "mett"/, /needs "met: world"/, /there is no mob "cow"/);
  fails(t => edit(t, 'pages/start.md', /\/mods\/combat\//, '/mods/combat-new/'), /the link \/slop\/mods\/combat-new\/ leads nowhere/);
});

test('numbers in texts are those of the project, at the size of the boss', () => {
  const values = readJson(path.join(root, 'mods/mob-affixes/sample-config.json')).keywords;
  assert.ok(site.read('mobs/creeper/netherite/index.html').includes(`first ${values.walking_cataclysm.values.burnt_out_grace_seconds} s`));
  const grown = readJson(path.join(root, 'wiki/facts/mob-affixes.json')).keywords.find(k => k.id === 'walking_cataclysm').grown;
  assert.ok(site.read('mobs/creeper/netherite/index.html').includes(`<span>Warning</span> ${grown.netherite.cataclysm_windup_seconds} s`));
});

test('Bula and his fight are in the open, with only his worn model', () => {
  const page = site.read('bosses/bula/index.html');
  assert.match(site.read('bosses/index.html'), /href="\/slop\/bosses\/bula\/"/);
  assert.match(page, /<title>Bula · Slop wiki<\/title>/);
  assert.match(page, /fallen angel/);
  assert.match(page, /models\/bula-worn-bula/);
  assert.doesNotMatch(page, /data-veil|pristine/);
  assert.ok(!fs.existsSync(path.join(site.out, 'models/bula.json')));
  const search = new Set(JSON.parse(site.read('search.json')).map(e => e.u));
  assert.ok(search.has('bosses/bula/'));
  for (const [where, ids] of [
    ['bosses/bula/', ['gaze', 'vortex', 'severance', 'judgment', 'cavalcade', 'procession', 'garden', 'firmament', 'hand', 'binding', 'peel', 'possession']],
    ['commands/', ['possess', 'possess-alone', 'bula-peel', 'bula-wake', 'bula-sleep'].map(id => `slop-bosses-${id}`)],
    ['settings/bosses/', ['bula-hours-between', 'bula-nearest', 'bula-days-he-stays']],
    ['gear/armor/', ['trim-bula']],
    ['progress/', ['i229', 'i230', 'i231']],
  ]) {
    const html = site.read(`${where}index.html`);
    for (const id of ids) {
      assert.ok(html.includes(`id="${id}"`), id);
      assert.ok(search.has(`${where}#${id}`), id);
    }
  }
  for (const f of pagesOf(site.out).filter(f => f.endsWith('.html'))) {
    assert.doesNotMatch(behindVeils(site.read(f)), /bula|fallen angel|issues\/(229|230|231)"/i, f);
  }
});

test('plants are named only behind the veil', () => {
  const page = site.read('mods/blocks/index.html');
  const plants = ['Lidwort', 'Stillwing', 'Coiltongue', 'Hushpod', 'Mothshelf', 'Broodreed'];
  assert.deepEqual(leaks(page, plants), []);
  assert.deepEqual(leaks(site.read('search.json'), plants), []);
  assert.deepEqual(leaks(behindVeils(page), plants), plants);
});

test('nothing gives a surprise away', () => {
  const spoilers = readSpoilers(path.join(root, 'wiki/spoilers.json'));
  for (const word of ['celophane_veil', 'celophane_cosmos', 'arm_veil', 'arm_cosmos', 'Blood Moon', 'blood_moon']) assert.ok(spoilers.words.includes(word), word);
  // The saved sample predates the issues for her later forms.
  for (const number of [225, 390, 391, 392, 395, 402, 403, 404]) assert.ok(spoilers.hides({ number, title: 'Another form' }), number);
  for (const f of pagesOf(site.out)) {
    assert.deepEqual(leaks(site.read(f), spoilers.words), [], f);
    assert.deepEqual(leaks(f, spoilers.words), []);
  }
  const progress = site.read('progress/index.html');
  for (const n of [173, 174]) {
    assert.ok(behindVeils(progress).includes(`issues/${n}"`));
    assert.ok(!progress.includes(`issues/${n}"`), `#${n} can be seen`);
    assert.ok(!site.read('search.json').includes(`#${n}"`));
  }
  // It is there for those who ask.
  const veils = behindVeils(site.read('surprises/index.html'));
  assert.match(veils, /The sky of the End breaks/);
  assert.match(veils, /Calling Celophane back/);
  assert.match(veils, /Blood Moon/);
  assert.match(veils, /Strangers on the Road/);
  assert.match(behindVeils(site.read('settings/events/index.html')), /slop_events:blood_moon/);
  const biomes = site.read('biomes/index.html');
  assert.doesNotMatch(biomes, /Wingwood/i);
  assert.match(behindVeils(biomes), /The Wingwood/);
  checkHiddenPages(site, 8);
});

function checkHiddenPages(s, count) {
  const page = fs.readdirSync(path.join(s.out, 'surprise')).map(d => s.read(`surprise/${d}/index.html`));
  assert.equal(page.length, count);
  for (const p of page) {
    assert.match(p, /<title>A surprise · Slop wiki<\/title>/);
    assert.match(p, /property="og:title" content="A surprise"/);
    assert.match(p, /name="robots" content="noindex"/);
  }
}

test('a slip fails the build: a surprise named in an open text', () => {
  fails(t => edit(t, 'pages/start.md', /Slop is a set/, 'Meet celophane_veil. Slop is a set'), /start\/index\.html: gives a surprise away: "celophane_veil"/);
});

test('a boss, an ability and an item can be a surprise', () => {
  const s = build({ root: withBiomes('hidden-boss', 'slop_bosses:ondine'), clips: path.join(root, 'wiki/clips'), change: t => {
    biomeTexts(t);
    edit(t, 'bosses/ondine.md', /^/, 'spoiler:\n');
    edit(t, 'mobs/spider.md', /## ambush\n/, '## ambush\nspoiler: Something from above\n');
    edit(t, 'items.md', /## gravemaker\n/, '## gravemaker\nspoiler:\n');
    // Other texts name them and have to be changed too.
    edit(t, 'pages/order.md', /\[Aveline\]\(\/bosses\/aveline\/\) and \[Ondine\]\(\/bosses\/ondine\/\) wait/, '[Aveline](/bosses/aveline/) waits');
    edit(t, 'mods/weapons.md', /, such as \[Gravemaker\]\(\/items\/#gravemaker\)/, '');
    // Her trim hides with her. Only the link to her page has to go.
    edit(t, 'gear/trims.md', /\[Ondine\]\(\/bosses\/ondine\/\)/, 'Ondine');
  }, issues: issues.filter(i => !/Ondine|Gravemaker/.test(i.title)) });
  const wood = s.read('biomes/grey_wood/index.html');
  assert.match(wood, /Preferred by/);
  assert.doesNotMatch(wood, /Ondine/);
  assert.match(behindVeils(wood), /Ondine/);
  assert.match(behindVeils(s.read('surprises/index.html')), /Ondine/);
  checkHiddenPages(s, 11); // Eight hidden pages, two rare biomes and Ondine.
  for (const f of pagesOf(s.out)) assert.deepEqual(leaks(s.read(f), ['Ondine', 'Gravemaker']), [], f);
  assert.ok(!fs.readdirSync(path.join(s.out, 'models')).some(f => f.includes('ondine')));
  assert.ok(!fs.readdirSync(path.join(s.out, 'pictures')).some(f => f.includes('ondine')));
  const spider = s.read('mobs/spider/netherite/index.html');
  assert.match(spider, /Something from above/);
  assert.ok(!spider.includes('id="ambush"'));
  assert.ok(!/"names":\[[^\]]*ambush/.test(spider));
  assert.ok(!s.read('search.json').includes('Ambush'));
});

test('an issue cannot put anything into the page', () => {
  const title = `"><script>alert(1)</script><img src=x onerror='alert(2)'> {{tiers}} &amp; \u2028`;
  const s = build({ issues: pick([
    { number: 9001, title, state: 'open', labels: [{ name: 'mod:combat' }, { name: '"><script>' }], body: 'secret body', user: { login: 'someone' } },
    { number: 9002, title: 'A stranger’s issue', state: 'open', labels: [] },
    { number: 9003, title: 'A pull request', state: 'open', labels: [{ name: 'mod:combat' }], pull_request: {} },
    { number: 9004, title: 'About Celophane_Cosmos, by accident', state: 'open', labels: [{ name: 'mod:bosses' }] },
  ]) });
  const page = s.read('progress/index.html');
  assert.ok(page.includes(escape(title)));
  for (const f of pagesOf(s.out).filter(f => f.endsWith('.html'))) assert.ok(!/<script>|<img src=x/.test(s.read(f)), f);
  assert.ok(!/secret body|stranger|A pull request|someone/.test(page));
  assert.deepEqual(leaks(page, ['celophane_cosmos']), []);
  assert.match(behindVeils(page), /About Celophane_Cosmos, by accident/);
  assert.equal(JSON.parse(s.read('search.json')).find(e => e.t === title).u, 'progress/#i9001');
});

test('works at another address, also without a folder', () => {
  const s = build({ url: 'https://wiki.example.org/' });
  assert.match(s.read('index.html'), /href="\/mobs\/creeper\/"/);
  assert.ok(!s.read('index.html').includes('/slop/'));
  assert.match(s.read('mobs/creeper/index.html'), /rel="canonical" href="https:\/\/wiki\.example\.org\/mobs\/creeper\/"/);
  assert.match(site.read('index.html'), /href="\/slop\/mobs\/creeper\/"/);
  assert.match(site.read('bosses/morwenna/index.html'), /og:image" content="https:\/\/example\.org\/slop\/pictures\/morwenna\.png"/);
});

test('pages ask no other server for anything', () => {
  for (const f of pagesOf(site.out)) {
    const text = site.read(f);
    assert.ok(!/(?:src|poster|data-search)="(?:https?:)?\/\//.test(text), f);
    assert.ok(!/@import/.test(text), f);
    // Only the site's own fonts, and each of them is there.
    for (const m of text.matchAll(/url\(([^)]*)\)/g)) {
      assert.match(m[1], /^fonts\/[\w-]+\.woff2$/, f);
      assert.ok(fs.existsSync(path.join(site.out, m[1])), m[1]);
    }
    if (f.endsWith('.html')) for (const m of text.matchAll(/<(?:link|script)[^>]*(?:href|src)="([^"]*)"/g)) assert.match(m[1], /^\/slop\/|^https:\/\/example\.org\/slop\//, f);
  }
});

test('a clip is shown, marked when it is outdated, and its picture alone when it is missing', () => {
  const clips = path.join(place, 'clips'), from = ['mods/bosses/src/main/resources/assets/slop_bosses/animations/entity/morwenna.animation.json#animations/dance'];
  fs.mkdirSync(path.join(clips, 'morwenna'), { recursive: true });
  const describe = (name, print, more = {}) => fs.writeFileSync(path.join(clips, `morwenna/${name}.json`), JSON.stringify({ video: `${name}.mp4`, still: `${name}.jpg`, width: 640, height: 360, filmed: '2026-12-01', from, fingerprint: print, ...more }));
  describe('dance', fingerprint(root, from));
  describe('teleport', 'something else');
  describe('nun_ember', fingerprint(root, from));
  for (const n of ['dance', 'teleport']) for (const end of ['mp4', 'jpg']) fs.writeFileSync(path.join(clips, `morwenna/${n}.${end}`), 'x');
  const s = build({ clips }), page = s.read('bosses/morwenna/index.html');
  assert.match(page, /<video src="\/slop\/clips\/morwenna\/dance\.mp4"/);
  assert.equal(page.match(/<b class="old">Outdated<\/b>/g).length, 1);
  assert.match(page, /Clip follows/);
  assert.ok(s.warnings.some(w => w.includes('nun_ember.mp4 wasn\'t found')));
  assert.ok(s.warnings.some(w => w.includes('nun_ember.jpg wasn\'t found')));
  // Only a picture so far, or a video that couldn't be fetched.
  describe('nun_chain', fingerprint(root, from), { video: undefined });
  for (const n of ['nun_chain', 'nun_ember']) fs.writeFileSync(path.join(clips, `morwenna/${n}.jpg`), 'x');
  const alone = build({ clips }).read('bosses/morwenna/index.html');
  assert.equal(alone.match(/The clip follows\./g).length, 2);
  assert.match(alone, /<img src="\/slop\/clips\/morwenna\/nun_chain\.jpg"/);
  assert.doesNotMatch(alone, /<video src="[^"]*nun_/);
  fs.renameSync(path.join(clips, 'morwenna/dance.json'), path.join(clips, 'morwenna/danse.json'));
  assert.throws(() => build({ clips }), /wiki\/clips\/morwenna\/danse\.json: no ability belongs to this clip/);
  assert.notEqual(fingerprint(root, from), fingerprint(root, [from[0].replace('dance', 'idle')]));
  assert.throws(() => fingerprint(root, ['../secret']), /outside/);
});

test('a clip of a surprise says nothing before the click, not even by its address', () => {
  const clips = path.join(place, 'secret-clips');
  fs.mkdirSync(path.join(clips, 'spider'), { recursive: true });
  fs.writeFileSync(path.join(clips, 'spider/ambush.json'), JSON.stringify({ still: 'ambush.webp', width: 640, height: 360, filmed: '2026-12-01', from: [], fingerprint: fingerprint(root, []) }));
  fs.writeFileSync(path.join(clips, 'spider/ambush.webp'), 'x');
  const s = build({ clips, change: t => edit(t, 'mobs/spider.md', /## ambush\n/, '## ambush\nspoiler: Something from above\n') });
  const files = fs.readdirSync(path.join(s.out, 'clips'), { recursive: true }).map(String);
  assert.equal(files.length, 1);
  assert.match(files[0], /^[0-9a-f]{10}\.webp$/);
  assert.ok(!s.read('mobs/spider/netherite/index.html').includes(files[0]), 'its address is behind the veil too');
});

test('a keyword shows its picture if there is one', () => {
  const clips = path.join(place, 'keyword-clips');
  fs.mkdirSync(path.join(clips, 'keywords'), { recursive: true });
  fs.writeFileSync(path.join(clips, 'keywords/storm.json'), JSON.stringify({ still: 'storm.webp', width: 640, height: 360, filmed: '2026-12-01', from: [], fingerprint: fingerprint(root, []) }));
  fs.writeFileSync(path.join(clips, 'keywords/storm.webp'), 'x');
  assert.equal(build({ clips }).read('keywords/index.html').match(/<figure class="clip">/g).length, 1);
});

test('a clip can come from one class of a Java file', () => {
  const dir = path.join(place, 'code');
  fs.mkdirSync(dir, { recursive: true });
  const java = more => fs.writeFileSync(path.join(dir, 'A.java'), `/** class B { */ class A { static class B { char c = '}'; String s = "}\\""; /* } */ int x; } ${more} record C(int i) {} }`);
  java('int y;');
  const print = part => fingerprint(dir, [`A.java#${part}`]), [b, a] = [print('B'), print('A')];
  assert.equal(contentOf(dir, 'A.java#B'), `class B { char c = '}'; String s = "}\\""; /* } */ int x; }`);
  assert.equal(contentOf(dir, 'A.java#C'), 'record C(int i) {}');
  assert.equal(contentOf(dir, 'A.java#D'), undefined);
  java('int z;');
  assert.equal(print('B'), b);
  assert.notEqual(print('A'), a);
});

test('videos are fetched by name and checksum, and a missing one only gets a message', async () => {
  const clips = path.join(place, 'fetched'), media = path.join(place, 'media'), good = Buffer.from('video');
  const sha256 = crypto.createHash('sha256').update(good).digest('hex');
  fs.mkdirSync(path.join(clips, 'morwenna'), { recursive: true });
  const describe = (name, more) => fs.writeFileSync(path.join(clips, `morwenna/${name}.json`), JSON.stringify({ video: `${name}.mp4`, still: `${name}.webp`, width: 640, height: 360, filmed: '2026-12-01', from: [], fingerprint: '', asset: `${name}-1.mp4`, sha256, ...more }));
  ['dance', 'teleport', 'nuns'].forEach(n => describe(n));
  const read = () => { const problems = { list: [], add: (...p) => problems.list.push(p.join(': ')) }; return [readClips(root, clips, media, problems), problems.list]; };
  const asked = [], get = async url => { asked.push(url); return url.includes('nuns') ? new Response('', { status: 404 }) : new Response(url.includes('teleport') ? 'other' : good); };
  const first = await fetchClips(read()[0], media, 'https://example.org/r', get);
  assert.deepEqual([first.had, first.got, first.lost.length], [0, 1, 2]);
  assert.match(first.lost.join('\n'), /nuns-1\.mp4 for morwenna\/nuns: it isn't in the release/);
  assert.match(first.lost.join('\n'), /teleport-1\.mp4 for morwenna\/teleport: its checksum is/);
  assert.ok(!fs.existsSync(path.join(media, 'morwenna/teleport.mp4')));
  assert.ok(read()[0].get('morwenna/dance').videoFile);
  assert.ok(asked.includes('https://example.org/r/dance-1.mp4'));
  // What is there already isn't asked for again, unless it was changed.
  assert.equal((await fetchClips(read()[0], media, 'https://example.org/r', get)).had, 1);
  fs.writeFileSync(path.join(media, 'morwenna/dance.mp4'), 'broken');
  assert.equal((await fetchClips(read()[0], media, 'https://example.org/r', get)).got, 1);
  describe('dance', { sha256: 'abc' });
  assert.match(read()[1].join('\n'), /"sha256" its checksum/);
});

test('text marks: only safe links, everything else escaped', () => {
  const link = to => `/b/${to}`;
  assert.equal(blocks('[a](javascript:alert(1)) <b>', link), '<p>[a](javascript:alert(1)) &lt;b&gt;</p>');
  assert.equal(blocks('**x** `y` [z](/mobs/)', link), '<p><b>x</b> <code>y</code> <a href="/b/mobs/">z</a></p>');
  assert.equal(blocks('- a\n  b\n- c', link), '<ul><li>a b</li><li>c</li></ul>');
});

test('states come from the issues', () => {
  const i = (state, ...labels) => ({ state, labels });
  assert.equal(stateOf(i('done', 'status:in-progress')), 'done');
  assert.equal(together([i('done'), i('done')]), 'done');
  assert.equal(together([i('done'), i('open', 'status:blocked')]), 'work');
  assert.equal(together([i('open', 'status:blocked')]), 'planned');
  assert.equal(together([i('done'), i('dropped')]), 'done');
  assert.equal(together([]), 'planned');
});

test('models show what the game shows', () => {
  const assets = path.join(root, 'mods/mob-affixes/src/main/resources/assets/slop_mob_affixes'), id = 'zombie/zombie_netherite';
  const { model, bones } = readModel(assets, `look/${id}`, `look/${id}`, `look/${id}`);
  assert.ok(!JSON.stringify(model).includes('gravestone'), 'names of bones are not published');
  const c = new Creature(model, tierLook(readJson(path.join(assets, `looks/${id}.json`)), bones, 1));
  model.b.forEach((b, i) => assert.ok(b.p < i, 'a bone comes after its parent'));
  for (const name of c.names()) {
    c.pose(name, 0.4);
    assert.ok(c.matrices.flat().every(Number.isFinite), name);
  }
});

test('a model with worn states shows one of them at a time', () => {
  const { model, bones, glow } = readModel(path.join(root, 'mods/bosses/src/main/resources/assets/slop_bosses'), 'entity/bula_worn', 'entity/bula', 'bula_worn');
  assert.match(glow, /_light\.png$/);
  const c = new Creature(model, bossLook({ scale: 2, stages: [], dying: [] }, bones));
  const seen = [0, 1, 2].map(stage => {
    c.stage = stage;
    c.pose('idle', 0);
    return ['whole', 'asleep', 'awake', 'broken'].filter(form => [...bones].some(([name, i]) => name.startsWith(`worn_${form}_`) && c.visible[i]));
  });
  assert.deepEqual(seen, [['whole', 'asleep'], ['whole', 'awake'], ['broken']]);
});

test('png files survive a round trip', () => {
  const data = Uint8Array.from({ length: 5 * 3 * 4 }, (_, i) => (i * 37) % 256);
  const back = readPng(writePng({ width: 5, height: 3, data }));
  assert.deepEqual([back.width, back.height, [...back.data]], [5, 3, [...data]]);
});

test('a pull request that changes the game needs the wiki or a reason', () => {
  const code = ['mods/bosses/src/main/java/A.java'];
  assert.equal(judge(code, '').ok, false);
  assert.match(judge(code, '').say, /Wiki: nothing to change, because/);
  assert.equal(judge([...code, 'wiki/texts/bosses/morwenna.md'], '').ok, true);
  assert.equal(judge([...code, 'wiki/facts/bosses.json'], '').ok, false);
  assert.equal(judge(code, 'Text.\n\nWiki: nothing to change, because only the log is different.\n').ok, true);
  assert.equal(judge(code, '**Wiki:** nothing to change because it only tidies up code').ok, true);
  for (const empty of ['Wiki: nothing to change, because …', 'Wiki: nothing to change, because', '<!-- Wiki: nothing to change, because of a test -->', 'Wiki: nothing to change, because <...>']) assert.equal(reason(empty), null, empty);
  for (const free of ['docs/performance.md', 'art/x.bbmodel', 'mods/combat/src/test/java/A.java', 'mods/bosses/src/main/resources/assets/slop_bosses/textures/entity/a.png', 'mods/mob-affixes/art/a.mjs', '.github/workflows/wiki.yml', 'wiki/build.mjs', 'gradle.properties']) assert.equal(judge([free], '').ok, true, free);
  assert.equal(changesWiki(['wiki/facts/bosses.json']), false);
});
