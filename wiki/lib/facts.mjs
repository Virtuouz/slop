// Everything the wiki knows from the project's own files: settings, names, loot, what exists.
import fs from 'node:fs';
import path from 'node:path';
import { readArmor } from './armor.mjs';
import { readJson } from './models.mjs';

export const TIERS = ['leather', 'gold', 'iron', 'diamond', 'netherite', 'nether_star'];
export const isBoss = tier => tier === 'netherite' || tier === 'nether_star';
// Settings of bosses whose group isn't named after the boss.
const OWNERS = {};
// What `<move>_damage` means: a share of the mob's melee hit, or points of damage. Points are seldom
// this small, so a small number has to be in one of the two lists.
const MELEE = new Set(['cleave', 'swipe', 'veil', 'rift_step', 'slash', 'snare_leap', 'ceiling_drop', 'lunge', 'headbutt', 'grave_slam']);
const POINTS = new Set(['silk_strand', 'rusted_halo', 'smoke_step', 'lantern_thread']);

export const words = id => id.replace(/^.*:/, '').split(/[_/]/).filter(Boolean).map(w => w[0].toUpperCase() + w.slice(1)).join(' ');
const capital = s => s[0].toUpperCase() + s.slice(1);
const title = name => capital(name.replace(/^the /, ''));

export function readFacts(root, problems) {
  const at = (...p) => path.join(root, ...p);
  const mob = p => at('mods/mob-affixes', p), boss = p => at('mods/bosses', p);
  const lang = {
    ...readJson(mob('src/main/resources/assets/slop_mob_affixes/lang/en_us.json')),
    ...readJson(boss('src/main/resources/assets/slop_bosses/lang/en_us.json')),
    ...readJson(at('mods/weapons/src/main/resources/assets/slop_weapons/lang/en_us.json')),
    ...readJson(at('mods/armor/src/main/resources/assets/slop_armor/lang/en_us.json')),
  };
  const name = key => {
    if (!lang[key]) problems.add('language file', `the name ${key} is missing`);
    return lang[key] || key;
  };
  const config = readJson(mob('sample-config.json'));
  const code = readJson(at('wiki/facts/mob-affixes.json'));
  const bosses = readJson(at('wiki/facts/bosses.json'));

  const keywords = new Map(code.keywords.map(k => [k.id, {
    ...k,
    name: k.kind === 'ability' ? k.text : name(`keyword.slop_mob_affixes.${k.id}`),
    values: config.keywords[k.id].values,
  }]));

  const tiers = TIERS.map(id => ({ id, name: words(id), ...config.tiers[id] }));

  const looks = mob('src/main/resources/assets/slop_mob_affixes/looks');
  const families = fs.readdirSync(looks).sort().map(id => {
    const own = [...keywords.values()].filter(k => k.mobs.includes(id));
    // Without a title there are no bosses of this mob.
    const head = own.find(k => k.moves) || null;
    return {
      id,
      title: head,
      keywords: own.filter(k => k.kind === 'prefix' || k.kind === 'suffix'),
      abilities: own.filter(k => k.kind === 'ability'),
      forms: TIERS.filter(t => fs.existsSync(path.join(looks, id, `${id}_${t}.json`)) && (head || !isBoss(t))).map(tier => ({
        tier,
        name: isBoss(tier)
          ? title(name(`keyword.slop_mob_affixes.${head.id}${tier === 'nether_star' ? '.nether_star' : ''}`))
          : name(`form.slop_mob_affixes.${id}.${tier}`),
        settings: readJson(path.join(looks, id, `${id}_${tier}.json`)),
        scale: config.sizes.mobs[`minecraft:${id}`]?.[tier]?.scale ?? 1,
      })),
    };
  });

  const own = new Map(Object.keys(bosses.bosses).map(id => [id, { id, name: name(`entity.slop_bosses.${id}`), looks: bosses.bosses[id].looks, followers: [], abilities: new Map() }]));
  for (const [id, f] of Object.entries(bosses.followers)) own.get(f.boss).followers.push({ id, name: name(`entity.slop_bosses.${id}`), looks: f.looks });
  for (const [group, settings] of Object.entries(bosses.config)) {
    if (['config_version', 'weapon_drop_percent', 'break_out', 'group', 'bosses', 'followers', 'bula'].includes(group)) continue; // `bula` is how he wanders, no attack
    const owner = own.get(OWNERS[group] || group);
    if (!owner) problems.add('wiki/lib/facts.mjs', `config/slop_bosses.json has a new group "${group}". Say in OWNERS which boss it belongs to`);
    else if (OWNERS[group]) owner.abilities.set(group, settings);
    else for (const [id, values] of Object.entries(settings)) owner.abilities.set(id, values);
  }
  // Bosses on the attack engine have their numbers in a file of their own. A weight of 0 isn't used yet.
  for (const b of own.values()) {
    const fight = boss(`src/main/resources/data/slop_bosses/boss_fight/${b.id}.json`);
    if (!fs.existsSync(fight)) continue;
    const { attacks, pairs = {}, phases, boss: numbers } = readJson(fight), paired = new Set(Object.values(pairs).flatMap(p => [p.first, p.then]));
    for (const [id, x] of Object.entries(attacks)) if (!x.off && (x.weight || x.first || x.at_latest_after || paired.has(id))) b.abilities.set(id, x.settings);
    b.rules = attacks;
    b.numbers = { ...numbers, phases };
  }
  for (const b of own.values()) {
    b.settings = bosses.config.bosses[b.id] || bosses.bosses[b.id].settings;
    b.party = drops(readJson(boss(`src/main/resources/data/slop_bosses/loot_table/entities/${b.id}.json`)));
    b.loot = b.party.map(describe);
    if (b.settings.weapon_score[1]) b.party.push(weapon(bosses.config.weapon_drop_percent / 100));
    // A boss that is still being made has none.
    const data = boss('src/main/resources/data/slop_bosses');
    b.personal = fs.existsSync(path.join(data, 'slop_loot_bag', `${b.id}.json`)) ? bagLoot(data, b.id) : [];
    b.bag = b.personal.map(describe);
    const gate = boss(`src/main/resources/data/slop_bosses/slop_gate/spawn/${b.id}.json`);
    if (fs.existsSync(gate)) b.gate = { ...readJson(gate).opens_when, hint: name(`gate.slop_bosses.${b.id}`) };
  }

  const named = at('mods/weapons/src/main/resources/data/slop_weapons/slop_weapons/named');
  const items = new Map();
  for (const f of families.filter(x => x.title)) {
    items.set(`trophy_${f.title.id}`, {
      kind: 'Trophy',
      name: name(`trophy.slop_mob_affixes.${f.title.id}`).replace('%s', name(`keyword.slop_mob_affixes.${f.title.id}`)),
      from: f.id,
    });
  }
  for (const file of fs.readdirSync(named).sort()) {
    const id = file.replace('.json', '');
    items.set(id, { kind: 'Named weapon', name: name(`named.slop_weapons.${id}`), quote: lang[`named.slop_weapons.${id}.lore`] });
  }

  // Every tier with a bag has one of its name.
  const personal = Object.fromEntries(['netherite', 'nether_star'].map(tier => [tier, bagLoot(at('mods/mob-affixes/src/main/resources/data/slop_mob_affixes'), tier)]));
  const bags = Object.fromEntries(Object.entries(personal).map(([id, entries]) => [id, entries.map(describe)]));
  items.set('sky_shard', { kind: 'Key', name: name('item.slop_bosses.sky_shard') });

  const mods = ['core', ...fs.readdirSync(at('mods')).filter(m => fs.existsSync(at('mods', m, 'build.gradle'))).sort()];
  return { lang, config, keywords, tiers, families, bosses: own, bossConfig: bosses.config, items, bags, personal, armor: readArmor(root, lang), mods };
}

/** Keep item counts and probabilities separate until the writer chooses a format. */
function drops(json) {
  return json.pools.flatMap(pool => {
    const drawn = (pool.conditions || []).find(c => c.condition === 'minecraft:random_chance')?.chance ?? 1;
    const all = pool.entries.reduce((sum, e) => sum + (e.weight ?? 1), 0);
    return pool.entries.filter(e => e.type !== 'minecraft:empty').map(e => {
      const does = name => (e.functions || []).find(f => f.function === `minecraft:${name}`);
      const count = does('set_count')?.count ?? 1, level = does('enchant_with_levels')?.levels;
      return { item: e.name, min: count.min ?? count, max: count.max ?? count, level, chance: drawn * (e.weight ?? 1) / all };
    });
  });
}
const weapon = chance => ({ item: 'weapon', requires: 'slop_weapons', min: 1, max: 1, chance });
function describe({ item, min, max, chance, level }) {
  if (item === 'weapon') return `A weapon, with Slop Weapons${often(chance)}`;
  const what = level ? `Enchanted Book, as from an enchanting table at level ${level}` : words(item);
  return `${min === max ? min : `${min} to ${max}`} ${what}${often(chance)}`;
}
export const lootTable = json => drops(json).map(describe);

/** What a loot bag holds: its loot table, and the gear that its kind asks for. */
function bagLoot(data, id) {
  const { gear } = readJson(path.join(data, 'slop_loot_bag', `${id}.json`));
  const extra = gear && weapon(gear.chance);
  return [...drops(readJson(path.join(data, 'loot_table/bags', `${id}.json`))), extra].filter(Boolean);
}
const often = chance => (chance < 1 ? `, ${+(chance * 100).toFixed(2)}% of the time` : '');

/**
 * The rewards of a tier as sentences.
 * @param hidden whether an item is a surprise
 */
export function rewards(facts, tier, title, hidden) {
  return (facts.config.rewards[tier] || []).map(r => {
    const chance = often(r.chance ?? 1);
    if (r.weapon) {
      const n = r.weapon.named;
      const special = n && title && n.boss === title.id && !hidden(n.id.replace(/^.*:/, '')) ? `. ${+(n.chance * 100).toFixed(2)}% of these are ${facts.lang[`named.slop_weapons.${n.id.replace(/^.*:/, '')}`]}` : '';
      return `A weapon, with Slop Weapons${chance}${special}`;
    }
    const count = r.min === r.max ? r.min : `${r.min} to ${r.max}`;
    return `${count} ${r.enchant_level ? `Enchanted Book, as from an enchanting table at level ${r.enchant_level}` : words(r.item)}${chance}`;
  });
}
export const bossWeapon = (s, percent) => (s.weapon_score[1] ? `A weapon, with Slop Weapons${often(percent / 100)}` : null);

/**
 * Finds a number for a text: `damage` under `cleave` is `cleave_damage`. Distances and warnings of
 * the two boss tiers come at the boss's size.
 */
export function numbersOf(keyword, tier, move) {
  const values = { ...keyword.values, ...(keyword.grown?.[tier] || {}) };
  return name => (move && `${move}_${name}` in values ? values[`${move}_${name}`] : values[name]);
}

/**
 * Numbers of a boss by path, such as `beat_seconds` or `pillar.damage`: of the ability, else those of
 * the boss itself in its file, else from the whole config.
 */
export function numbersOfBoss(facts, ability, own) {
  const walk = (o, name) => name.split('.').reduce((v, k) => (v == null ? undefined : v[k]), o);
  return name => (ability ? walk(ability, name) : undefined) ?? (own ? walk(own, name) : undefined) ?? walk(facts.bossConfig, name);
}

/** What to show beside an ability: `[label, value]`. */
export function abilityNumbers(facts, keyword, tier, move, problems) {
  const get = numbersOf(keyword, tier, move), out = [];
  const own = name => (`${move}_${name}` in keyword.values ? get(name) : undefined);
  const seconds = n => `${+n.toFixed(2)} s`;
  if (own('windup_seconds')) out.push(['Warning', seconds(own('windup_seconds'))]);
  if (own('cooldown_seconds')) out.push(['Cooldown', seconds(own('cooldown_seconds'))]);
  const damage = own('damage'), t = facts.config.tiers[tier];
  if (damage) {
    if (damage <= 2 && !MELEE.has(move) && !POINTS.has(move)) {
      problems.add('wiki/lib/facts.mjs', `is ${move}_damage (${damage}) a share of the melee hit or points of damage? Add "${move}" to MELEE or POINTS`);
    }
    if (!MELEE.has(move)) out.push(['Damage', `${+(damage * t.other_damage_multiplier).toFixed(1)}`]);
    else if (t.melee_damage) out.push(['Damage', `${+(damage * t.melee_damage).toFixed(1)}`]);
    else out.push(['Damage', damage === 1 ? 'as its normal hit' : `${damage} times its normal hit`]);
  }
  const range = own('range') ?? own('max_range');
  // How near a target has to be, not how far it reaches: a blast reaches farther.
  const blocks = n => +n.toFixed(1);
  if (range) out.push(['Used at', own('min_range') ? `${blocks(own('min_range'))} to ${blocks(range)} blocks` : `up to ${blocks(range)} blocks`]);
  if (own('radius')) out.push(['Radius', `${blocks(own('radius'))} blocks`]);
  return out;
}
