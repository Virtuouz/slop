// The pages about weapons, gems and armor. Builds the real site with small changes, like wiki.test.mjs.
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { after, before, test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { readGear } from '../lib/gearfacts.mjs';
import { readSample } from '../lib/issues.mjs';
import { readJson } from '../lib/models.mjs';
import { readPng } from '../lib/png.mjs';
import { buildSite } from '../lib/site.mjs';
import { compose, forge } from '../site/weapon.js';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '../..');
const { issues } = readSample(path.join(root, 'wiki/sample/issues.json'));
const place = fs.mkdtempSync(path.join(os.tmpdir(), 'wiki-gear-'));
after(() => fs.rmSync(place, { recursive: true, force: true }));

let count = 0;
/** @param data changes a copy of the project's data, `change` one of the texts */
function build({ data, change, ...options } = {}) {
  const at = path.join(place, String(count++)), texts = path.join(at, 'texts');
  let from = root;
  fs.cpSync(path.join(root, 'wiki/texts'), texts, { recursive: true });
  if (data) {
    from = path.join(at, 'project');
    for (const mod of ['core', 'testbed', ...fs.readdirSync(path.join(root, 'mods')).map(m => `mods/${m}`)]) {
      for (const part of ['src', 'sample-config.json', 'build.gradle', 'gradle.properties']) if (fs.existsSync(path.join(root, mod, part))) fs.cpSync(path.join(root, mod, part), path.join(from, mod, part), { recursive: true });
    }
    for (const part of ['facts', 'site', 'spoilers.json']) fs.cpSync(path.join(root, 'wiki', part), path.join(from, 'wiki', part), { recursive: true });
    data(from);
  }
  if (change) change(texts);
  const out = path.join(at, 'site');
  const result = buildSite({ root: from, texts, out, url: 'https://example.org/slop/', repository: 'some/where', issues, issuesFrom: 'today', date: 'today', cache: path.join(root, 'build/wiki-pictures'), ...options });
  return { ...result, out, read: file => fs.readFileSync(path.join(out, file), 'utf8') };
}
const DATA = 'mods/weapons/src/main/resources/data/slop_weapons', LANG = 'mods/weapons/src/main/resources/assets/slop_weapons/lang/en_us.json';
const change = (at, file, how) => { const whole = path.join(at, file), json = readJson(whole); fs.writeFileSync(whole, JSON.stringify(how(json) ?? json)); };
const add = (texts, file, text) => fs.appendFileSync(path.join(texts, file), `\n${text}\n`);
/** Copies a data file under a new name. */
function another(at, kind, old, id, title) {
  fs.copyFileSync(path.join(at, DATA, `slop_weapons/${kind}/${old}.json`), path.join(at, DATA, `slop_weapons/${kind}/${id}.json`));
  change(at, LANG, l => { l[`${title}.slop_weapons.${id}`] = `New ${id}`; });
}
const tagged = (at, type, slot, id) => {
  const of = readJson(path.join(at, DATA, `slop_weapons/weapon_type/${type}.json`))[slot].replace('#slop_weapons:', '');
  change(at, `${DATA}/tags/slop_weapons/part/${of}.json`, t => { t.values.push(`slop_weapons:${id}`); });
};

let site, gear;
before(() => { site = build(); gear = readGear(root, { add: (where, what) => assert.fail(`${where}: ${what}`) }); });

test('every kind of weapon has a page with one 3D view', () => {
  for (const id of gear.types.keys()) {
    const page = site.read(`gear/weapons/${id}/index.html`);
    assert.equal(page.split('data-viewer').length, 2, id);
    for (const p of [...gear.types.get(id).blades, ...gear.types.get(id).handles]) assert.ok(page.includes(`id="${p}"`), p);
  }
  for (const f of ['', 'weapons/', 'gems/', 'armor/', 'finding/']) assert.ok(!site.read(`gear/${f}index.html`).includes('data-viewer'), f);
});

test('no page tells a tier or a score of gear', () => {
  const plain = html => html.replace(/<script[^]*?<\/script>/g, ' ').replace(/<a [^>]*href="[^"]*\/tiers\/"[^>]*>[^]*?<\/a>/g, ' ').replace(/<[^>]*>/g, ' ').replace(/\s+/g, ' ');
  const pages = fs.readdirSync(site.out, { recursive: true }).filter(f => f.endsWith('.html'));
  assert.ok(pages.length > 50, `only ${pages.length} pages`);
  for (const file of pages) {
    const text = plain(site.read(file));
    // Mobs have tiers too, but theirs have names.
    assert.doesNotMatch(text, /\btiers? (I{1,3}|IV|V|[1-5])\b/i, file);
    // Pages about gear only name those of mobs, as links.
    if (/^(gear|mods\/(weapons|armor))\//.test(file)) assert.doesNotMatch(text, /.{40}\b(tiers?|scores?)\b/i, file);
  }
});

test('a weapon put together here is the one in the item texture', () => {
  for (const { id, kit, blades, handles, data } of gear.types.values()) {
    const file = path.join(root, `mods/weapons/src/main/resources/assets/slop_weapons/textures/item/${data.item.split(':')[1]}.png`), real = readPng(fs.readFileSync(file), file);
    const { colors, size } = compose(kit, { blade: blades[0], handle: handles[0], material: 'iron', form: 1 });
    assert.equal(real.width, size[0] ?? size);
    let shape = 0, all = 0;
    for (let i = 3; i < colors.length; i += 4) if (colors[i] || real.data[i]) { all++; if (!!colors[i] !== real.data[i] >= 128) shape++; }
    assert.ok(all > 50 && shape === 0, `${id}: ${shape} of ${all} pixels are elsewhere`);
  }
});

test('the Coulter keeps all fifteen large drawings and the moveset bonus', () => {
  const { kit, moves, data } = gear.types.get('ultra_greatsword');
  assert.equal(kit.size, 64);
  const seen = new Set();
  for (const material of ['iron', 'bone', 'lapis']) {
    for (const form of [1, 2, 3, 4, 5]) {
      const { colors, size } = compose(kit, { blade: 'coulter', handle: 'long_handle', material, form });
      seen.add(String(colors));
      // Project the painted corners onto the shaft, in blocks on a standing player.
      const along = [];
      for (let i = 0; i < size * size; i++) if (colors[4 * i + 3]) along.push(i % size - Math.floor(i / size));
      const length = (Math.max(...along) - Math.min(...along) + 2) / Math.SQRT2 / size * data.held_size * 0.85 * 0.9375;
      assert.ok(Math.abs(length - 2.6) < 0.03, `${material} ${form}: ${length}`);
    }
  }
  assert.equal(seen.size, 15);
  assert.ok(site.read('gear/weapons/ultra_greatsword/index.html').includes(`${moves.full_combo.seconds} seconds`));
});

test('each rarity shows its own form, and a pack may say which', () => {
  assert.deepEqual([...gear.rarities.values()].map(r => [r.id, r.form]), [['common', 1], ['uncommon', 2], ['rare', 3], ['epic', 4], ['legendary', 5]]);
  const { kit, blades, handles } = gear.types.get('sword');
  for (const material of ['iron', 'bone', 'lapis']) {
    const seen = [1, 2, 3, 4, 5].map(form => String(compose(kit, { blade: blades[0], handle: handles[0], material, form }).colors));
    assert.equal(new Set(seen).size, 5, material);
  }
  const s = build({ data: at => change(at, `${DATA}/slop_weapons/rarity/common.json`, r => { r.form = 5; }) });
  assert.match(s.read('gear/weapons/sword/index.html'), /<option value="5"[^>]*>[^<]*Common/);
});

test('every choice in the 3D view can be put together', () => {
  for (const { kit, blades, handles } of gear.types.values()) {
    for (const blade of blades) for (const handle of handles) for (const material of gear.materials.keys()) for (const form of [1, 5]) assert.ok(forge(kit, { blade, handle, material, form }).model);
  }
});

test('a new gem, part or effect asks for its text and then shows up', () => {
  const data = at => {
    another(at, 'gem', 'blood_debt', 'new_gem', 'gem');
    another(at, 'effect', 'vitality', 'new_effect', 'effect');
    another(at, 'part', 'long_grip', 'new_grip', 'part');
    tagged(at, 'sword', 'handles', 'new_grip');
    change(at, 'wiki/facts/weapons.json', f => { f.effects.new_effect = f.effects.vitality; });
  };
  assert.throws(() => build({ data }), e => {
    for (const s of [/gear\/gems\.md: .*new_gem/i, /gear\/weapon_effects\.md: .*new_effect/i, /gear\/parts\.md: .*new_grip/i]) assert.match(e.message, s);
    return true;
  });
  const s = build({ data, change: t => {
    add(t, 'gear/gems.md', '## new_gem\nWithin {seconds} s.');
    add(t, 'gear/weapon_effects.md', '## new_effect\nFrom {low}.');
    add(t, 'gear/parts.md', '## new_grip\nA grip.');
  } });
  assert.match(s.read('gear/gems/index.html'), /id="new_gem"/);
  assert.match(s.read('gear/weapons/index.html'), /id="new_effect"/);
  assert.match(s.read('gear/weapons/sword/index.html'), /<option value="new_grip">New new_grip/);
});

test('dozens of parts, kinds and materials still make readable pages', () => {
  const kinds = Array.from({ length: 24 }, (_, i) => `kind_${i}`), parts = Array.from({ length: 30 }, (_, i) => `part_${i}`);
  const s = build({
    data: at => {
      for (const p of parts) { another(at, 'part', 'straight_blade', p, 'part'); tagged(at, 'sword', 'blades', p); }
      for (let i = 0; i < 12; i++) another(at, 'material', 'iron', `material_${i}`, 'material');
      for (const k of kinds) fs.copyFileSync(path.join(at, DATA, 'slop_weapons/weapon_type/sword.json'), path.join(at, DATA, `slop_weapons/weapon_type/${k}.json`));
      change(at, 'wiki/facts/weapons.json', f => {
        for (const k of kinds) { f.damage[k] = f.damage.sword; f.held[k] = f.held.sword; for (const e of Object.values(f.effects)) e[k] = e.sword; }
      });
    },
    change: t => {
      for (const p of parts) add(t, 'gear/parts.md', `## ${p}\nA blade.`);
      for (const k of kinds) fs.copyFileSync(path.join(t, 'weapons/sword.md'), path.join(t, `weapons/${k}.md`));
    },
  });
  const page = s.read('gear/weapons/kind_3/index.html');
  assert.equal(page.split('data-viewer').length, 2);
  assert.match(page, /class="entries many"/);
  assert.match(s.read('gear/weapons/index.html'), /<th[^>]*>Damage per hit/);
  // One result for a part, however many kinds share it.
  assert.equal(s.read('search.json').split('New part_7"').length, 2);
  if (process.env.WIKI_KEEP) fs.cpSync(s.out, process.env.WIKI_KEEP, { recursive: true });
});

test('chances are those of the settings', () => {
  const s = build({ data: at => change(at, 'wiki/facts/weapons.json', f => { f.config.other_weapons.fishing_chance = 0.37; f.config.reroll_levels = 77; }) });
  assert.match(s.read('gear/finding/index.html'), /Fishing<\/t[hd]>\s*<td>37%/);
  assert.match(s.read('gear/finding/index.html'), /<td>77</);
});

test('what is planned links to its issue and goes when the issue is closed', () => {
  assert.match(site.read('gear/weapons/index.html'), /issues\/135"/);
  const s = build({ issues: issues.map(i => (i.number === 135 ? { ...i, state: 'closed' } : i)) });
  assert.ok(!s.read('gear/weapons/index.html').includes('Bows, crossbows and tridents'));
});

test('trims show the numbers of their files, and are gone when switched off', () => {
  const page = site.read('gear/armor/index.html');
  assert.match(page, /id="trim-ward"/);
  const s = build({ data: at => {
    change(at, 'mods/armor/src/main/resources/data/slop_armor/slop_armor/trim_pattern/coast.json', f => { f.rule.blocks[3] = 13.5; });
    change(at, 'mods/armor/src/main/resources/data/slop_armor/slop_armor/trim_material/lapis.json', f => { f.when.least = 41; });
  } });
  assert.match(s.read('gear/armor/index.html'), />13\.5 blocks</);
  assert.match(s.read('gear/armor/index.html'), /With 41 levels/);
  const off = build({ data: at => change(at, 'wiki/facts/armor.json', f => { f.config.trims.enabled = false; }) });
  assert.ok(!off.read('gear/armor/index.html').includes('id="trim-ward"'));
});

test('a material that is gone and a planned text without a page are named', () => {
  assert.throws(() => build({ change: t => {
    for (const [f, a, b] of [['gear/weapons.md', /material: \w+/, 'material: cheese'], ['gear/planned.md', 'page: weapons', 'page: nowhere']]) fs.writeFileSync(path.join(t, f), fs.readFileSync(path.join(t, f), 'utf8').replace(a, b));
  } }), /needs "page:"[\s\S]*gear\/weapons\.md: needs "material:"/);
});

test('a material says what it gives and takes, and arcane only once there are spells', () => {
  const row = (s, name) => s.read('gear/weapons/index.html').match(new RegExp(`<tr>\\s*<t[hd][^>]*>${name}</t[hd]>[\\s\\S]*?</tr>`))[0];
  const bone = at => change(at, 'mods/weapons/src/main/resources/data/slop_core/slop_weapons/material_family/bone.json', f => { f.damage = 0.83; f.armor = 3; });
  const now = build({ data: bone });
  // The damage of a plain sword: 6 for bone's level, of which its family leaves 83%.
  assert.match(row(now, 'Bone'), /<td>4\.98<\/td>[\s\S]*\+3/);
  assert.match(now.read('gear/weapons/index.html'), /does 17% less damage/);
  assert.match(row(now, 'Lapis Lazuli'), /<td>5\.28<\/td>/);
  assert.doesNotMatch(row(build({ data: at => change(at, 'wiki/facts/weapons.json', f => { f.spells = false; }) }), 'Lapis Lazuli'), /<td>5\.28<\/td>/);
});

test('lesser spells take their numbers from the spell files', () => {
  const site = build({ data: at => change(at, `${DATA}/slop_weapons/spell/late_fire.json`, f => { f.actions[0].radius = 3.5; }) });
  const page = site.read('gear/weapons/index.html');
  assert.match(page, /id="spell-echo"/);
  assert.match(page, /id="spell-gathering_light"/);
  assert.match(page, /id="spell-late_fire"[\s\S]*within 3\.5 blocks/);
});
