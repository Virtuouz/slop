import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { Creature } from '../site/model.js';
import { biomeColors, biomeFacts, readBiomes } from './biomes.mjs';
import { readClips } from './clips.mjs';
import { draw } from './draw.mjs';
import { abilityNumbers, isBoss, numbersOf, numbersOfBoss, readFacts, rewards, bossWeapon, words } from './facts.mjs';
import { stateOf, together } from './issues.mjs';
import { bossLook, readModel, tierLook } from './models.mjs';
import { readPng, writePng } from './png.mjs';
import { Problems } from './problems.mjs';
import { prepareGear } from './gear.mjs';
import { readSettings, reference } from './reference.mjs';
import { hiddenName, readSpoilers, leaks } from './spoilers.mjs';
import { checkFields, checkSections, fill, number, readFolder } from './texts.mjs';

const STATES = { done: 'Done', work: 'In work', planned: 'Planned', ready: 'Next', waiting: 'Waiting', dropped: 'Dropped' };
// The code that draws the pictures: when it changes, all are drawn again.
const DRAWING = ['draw.mjs', 'png.mjs', '../site/model.js', '../site/weapon.js'].map(f => fs.readFileSync(new URL(f, import.meta.url), 'utf8')).join();
// Looks of bosses that no player meets and that the wiki doesn't tell of either.
const KEPT = new Set(['bula pristine', 'celophane veil', 'celophane cosmos', 'celophane arm_veil', 'celophane arm_cosmos']);
const COMMON = ['state', 'issues', 'label', 'spoiler', 'color'];

// One pass over the whole project, independent of the routes a writer selects.
export function catalog(options) {
  const { root, issues } = options;
  const texts = options.texts || path.join(root, 'wiki/texts');
  const url = new URL(options.url || 'https://virtuouz.github.io/slop/'), base = url.pathname.replace(/\/*$/, '/');
  const problems = options.problems || new Problems(), warnings = [];
  const link = to => base + to;
  const facts = readFacts(root, problems);
  const spoilers = readSpoilers(options.spoilers || path.join(root, 'wiki/spoilers.json'));
  // Rare biomes are a find, so their names are kept like the words of spoilers.json, also in issues.
  const biomes = readBiomes(root, problems);
  spoilers.words.push(...biomes.filter(b => b.rare).map(b => b.name));
  const plants = path.join(root, 'mods/blocks/src/main/resources');
  const plantFile = file => JSON.parse(fs.readFileSync(path.join(plants, file), 'utf8'));
  const names = plantFile('assets/slop_blocks/lang/en_us.json');
  const flowers = plantFile('fabric.mod.json').custom['slop_blocks:blocks']
    .map(id => ({ id, name: names['block.slop_blocks.' + id], ...plantFile('slop_blocks/' + id + '.json') }))
    .filter(b => b.kind !== 'cube')
    .map(b => ({ ...b, dye: plantFile('data/slop_blocks/recipe/' + b.id + '.json').result.id }));
  spoilers.words.push(...flowers.map(b => b.name));
  const clips = readClips(root, options.clips || path.join(root, 'wiki/clips'), options.media, problems);
  const usedClips = new Set();
  const byLabel = new Map();
  for (const issue of issues) {
    if (issue.labels.includes('type:tracking')) continue;
    for (const label of issue.labels) {
      if (!byLabel.has(label)) byLabel.set(label, []);
      byLabel.get(label).push(issue);
    }
  }
  const byNumber = new Map(issues.map(i => [i.number, i]));
  const secrets = [...spoilers.words, ...issues.filter(i => spoilers.hides(i)).map(i => i.title)];
  const written = new Map(), creatures = new Map();
  const write = (file, bytes) => {
    if (written.has(file)) problems.add(file, 'duplicate asset, choose a distinct ID');
    written.set(file, true);
    options.asset?.(file, bytes);
  };
  /** The issues a text is about: those it names, and the open ones with its label. */
  function issuesOf(head, where) {
    const named = (head.issues || '').split(/[\s,]+/).filter(Boolean).map(n => {
      if (!/^\d+$/.test(n)) problems.add(where, `"issues" takes numbers, such as "issues: 12, 34", but has "${n}"`);
      else if (!byNumber.has(+n)) warnings.push(`${where}: issue #${n} isn't among the issues, or carries none of our labels`);
      return byNumber.get(+n);
    }).filter(Boolean);
    const labelled = byLabel.get(head.label) || [];
    return { named, open: [...new Set([...named, ...labelled])].filter(i => i.state === 'open') };
  }
  function stateFor(head, where) {
    if (head.state && !['done', 'work', 'planned'].includes(head.state)) problems.add(where, `"state" is done, work or planned, not "${head.state}"`);
    if (head.state) return STATES[head.state] ? head.state : 'planned';
    const { named } = issuesOf(head, where);
    if (!(head.issues || '').trim()) problems.add(where, 'needs "state: done", "state: work" or "state: planned", or "issues:" with the numbers that tell it');
    return together(named);
  }

  function use(ids) {
    const id = ids.find(i => clips.has(i));
    ids.forEach(i => usedClips.add(i));
    const c = id && clips.get(id);
    if (!c) return;
    if (c.video && !c.videoFile) warnings.push(`wiki/clips/${id}.json: ${c.video} wasn't found, so the page shows no clip. Get it with: node wiki/clips.mjs fetch`);
    if (!c.stillFile) {
      warnings.push(`wiki/clips/${id}.json: ${c.still} wasn't found, so the page says that the clip follows`);
    }
    return id;
  }

  function advice(s, lookup, file) {
    return Object.fromEntries(['watch', 'response', 'advice'].filter(k => s.fields[k])
      .map(k => [k, fill(s.fields[k], lookup, file, problems, true)]));
  }

  /** Drawing takes a moment, so a picture is kept until something it is made of changes. */
  function keep(seed, make) {
    if (!options.cache) return make();
    const hash = crypto.createHash('sha256');
    [...seed, DRAWING].forEach(x => hash.update(x));
    const kept = path.join(options.cache, `${hash.digest('hex').slice(0, 32)}.png`);
    if (!fs.existsSync(kept)) {
      fs.mkdirSync(options.cache, { recursive: true });
      fs.writeFileSync(kept, make());
    }
    return fs.readFileSync(kept);
  }

  // Creatures: their models, pictures and the viewer

  /**
   * @param files what it is read from, or the model already read, with its pictures as bytes
   * @param without names of animations that the page doesn't offer
   */
  function creature(id, assets, files, name, makeLook, { secret = false, without = [] } = {}) {
    const key = secret ? hiddenName(id) : id;
    if (creatures.has(key)) return creatures.get(key);
    const { model, bones, map, glow } = Array.isArray(files) ? readModel(assets, ...files) : files;
    const texturesByFile = new Map();
    const bytes = picture => {
      if (typeof picture !== 'string') return picture;
      if (!texturesByFile.has(picture)) texturesByFile.set(picture, fs.readFileSync(picture));
      return texturesByFile.get(picture);
    };
    const look = makeLook(bones);
    const file = `models/${!Array.isArray(files) ? key : secret ? hiddenName(files.join()) : [...new Set(files.map(f => f.replace(/^.*\//, '')))].join('-').replaceAll('_', '-')}`;
    if (!written.has(`${file}.json`)) {
      write(`${file}.json`, JSON.stringify(model));
      write(`${file}.png`, bytes(map));
      if (glow) write(`${file}_glow.png`, bytes(glow));
    }
    const c = new Creature(model, look), [lo, hi] = c.box();
    const names = c.names();
    look.names = names.filter(n => !without.includes(n.replace(/_drop$/, '')) && !without.includes(n));
    const made = {
      name, key, durations: Object.fromEntries(Object.entries(model.a).map(([id, track]) => [id, track.l])), bounds: [lo, hi], animations: new Set(names), tall: hi[1], low: lo[1], wide: hi[0] - lo[0],
      data: { name, file: link(file), glow: !!glow, look },
      picture: `pictures/${key}.png`, front: `pictures/${key}-front.png`,
    };
    const textures = [readPng(bytes(map), `${map}`), glow && readPng(bytes(glow), `${glow}`)];
    const seed = [JSON.stringify([model, look]), bytes(map), glow ? bytes(glow) : ''];
    const drawn = view => {
      return keep([...seed, JSON.stringify(view)], () => writePng(draw(c, ...textures, view)));
    };
    write(made.picture, drawn({ yaw: 0.5, lift: 6.3, size: 260 }));
    made.drawFront = () => {
      const unit = Math.max(made.tall - made.low, made.wide) / 420;
      if (!written.has(made.front)) write(made.front, drawn({ yaw: 0, frame: [Math.ceil(made.wide / unit), Math.ceil((made.tall - made.low) / unit), -hi[0], lo[1], unit] }));
      return made.front;
    };
    creatures.set(key, made);
    return made;
  }
  // Mobs

  const keywordTexts = readFolder(texts, '.', problems);
  const mobTexts = readFolder(texts, 'mobs', problems);
  for (const id of mobTexts.keys()) if (!facts.families.some(f => f.id === id)) problems.add(`wiki/texts/mobs/${id}.md`, `there is no mob "${id}" in the project. Known: ${facts.families.map(f => f.id).join(', ')}`);
  const families = [];
  const MOB_ASSETS = path.join(root, 'mods/mob-affixes/src/main/resources/assets/slop_mob_affixes');
  const tierOf = id => facts.tiers.find(t => t.id === id);
  for (const f of facts.families) {
    const text = mobTexts.get(f.id);
    if (!text) { problems.add(`wiki/texts/mobs/${f.id}.md`, `the texts for the mob "${f.id}" are missing. Copy another file of that folder and change it`); continue; }
    checkFields(text.head, ['name', ...COMMON], text.file, problems);
    for (const need of ['name', 'color']) if (!text.head[need]) problems.add(text.file, `the line "${need}: …" at the top is missing`);
    if (!text.intro) problems.add(text.file, 'the text about the whole family, above the first heading, is missing');
    const moves = f.title?.moves || [];
    checkSections(text, new Map([
      ...f.forms.map(x => [x.tier, `${x.name} (${tierOf(x.tier).name})`]),
      ...f.abilities.map(k => [k.id, `the ability ${k.id} (${tierOf(k.tier).name})`]),
      ...moves.map(m => [m, `the boss's move ${m}`]),
      ...(f.title ? [['enrage', 'what happens when the boss is low on health'], ['weak', 'the boss\'s weak state']] : []),
    ]), problems);
    // A half finished text would only cause more messages.
    if (!f.forms.every(x => text.sections.has(x.tier))) continue;
    const family = { ...f, text, name: text.head.name || words(f.id), color: text.head.color, to: `mobs/${f.id}/`, state: stateFor({ issues: '', state: 'done', ...text.head }, text.file), open: issuesOf(text.head, text.file).open };
    const others = new Set(facts.keywords.values().filter(k => k.kind === 'ability').map(k => k.id));
    for (const form of f.forms) {
      const file = `look/${f.id}/${f.id}_${form.tier}`;
      const mine = new Set([...f.abilities.filter(k => k.tier === form.tier).map(k => k.id), ...(isBoss(form.tier) ? moves : [])]);
      const hidden = [...text.sections.values()].filter(s => s.fields.spoiler != null).map(s => s.fields.animation || s.id);
      form.creature = creature(`${f.id}-${form.tier.replace('_', '-')}`, MOB_ASSETS, [file, file, file], form.name, bones => tierLook(form.settings, bones, form.scale), {
        // Some models know the moves of another tier too.
        without: [...[...others, ...moves].filter(m => !mine.has(m)), ...hidden],
      });
      form.to = `${family.to}${form.tier.replace('_', '-')}/`;
      form.mine = mine;
    }
    families.push(family);
  }

  function form(family, x) {
    const t = tierOf(x.tier), boss = isBoss(x.tier), { text, title } = family;
    const say = (id, keyword, move) => {
      const s = text.sections.get(id);
      return s ? fill(s.text, numbersOf(keyword, x.tier, move), `${text.file}, "${id}"`, problems, true) : '';
    };
    const shown = id => {
      const s = text.sections.get(id), wanted = s?.fields.animation || id;
      if (s?.fields.animation && !family.forms.some(o => o.creature.animations.has(wanted))) problems.add(`${text.file}, "${id}"`, `no model of this mob has an animation "${wanted}"`);
      return x.creature.animations.has(wanted) ? wanted : null;
    };
    const make = (id, name, keyword, chips) => {
      const s = text.sections.get(id);
      if (!s) return '';
      checkFields(s.fields, ['animation', 'spoiler', 'watch', 'response', 'advice'], `${text.file}, "${id}"`, problems);
      // Its name may be an everyday word, so it isn't searched for in the other texts.
      return { ...advice(s, numbersOf(keyword, x.tier, id), text.file), id, name: s.name || name, text: say(id, keyword, id), chips, clip: [`${family.id}/${x.tier}/${id}`, `${family.id}/${id}`], play: shown(id), teaser: s.fields.spoiler };
    };
    const v = title?.values;
    const abilities = boss
      ? [
        ...title.moves.map(m => make(m, words(m), title, abilityNumbers(facts, title, x.tier, m, problems))),
        make('enrage', 'Enraged', title, [['Below', `${number(v.enrage_health * 100)}% health`]]),
        make('weak', 'Weak state', title, [['Lasts', `about ${number(v.vulnerable_seconds)} s`]]),
      ]
      : family.abilities.filter(k => k.tier === x.tier).map(k => make(k.id, k.name, k, abilityNumbers(facts, k, x.tier, k.id, problems)));
    const loot = rewards(facts, x.tier, title, id => keywordTexts.get('items')?.sections.get(id)?.fields.spoiler != null);
    if (boss) loot.push(`Its trophy: ${facts.lang[`trophy.slop_mob_affixes.${title.id}`].replace('%s', facts.lang[`keyword.slop_mob_affixes.${title.id}${x.tier === 'nether_star' ? '.nether_star' : ''}`])}`);
    const from = { leather: 'The start', gold: 'The start', iron: 'The start' }[x.tier] || (x.tier === facts.config.unlocks.ender_dragon_killed ? 'The death of the Ender Dragon' : 'The first visit to the Nether');
    const own = say(x.tier, title || { values: {} });
    for (const a of abilities.filter(Boolean)) a.clipId = use(a.clip);
    Object.assign(x, { attacks: abilities.filter(Boolean), loot, from, own });
  }
  for (const f of families) for (const x of f.forms) form(f, x);

  function keywordName(k) {
    if (k.kind === 'suffix') return `of ${k.name}`;
    return k.name;
  }
  for (const id of keywordTexts.keys()) if (!['keywords', 'items'].includes(id)) problems.add(`wiki/texts/${id}.md`, 'belongs into one of the folders');
  const named = (id, wanted) => {
    const text = keywordTexts.get(id);
    if (!text) { problems.add(`wiki/texts/${id}.md`, 'the file is missing'); return null; }
    checkSections(text, wanted, problems);
    checkFields(text.head, [], text.file, problems);
    return text;
  };
  const listed = [...facts.keywords.values()].filter(k => k.kind !== 'ability' && !k.moves);
  const kt = named('keywords', new Map(listed.map(k => [k.id, `the keyword ${keywordName(k)}`])));
  for (const k of listed) {
    const s = kt?.sections.get(k.id);
    if (!s) continue;
    checkFields(s.fields, [], `${kt.file}, "${k.id}"`, problems);
    k.text = fill(s.text, numbersOf(k, 'iron'), `${kt.file}, "${k.id}"`, problems, true);
    k.title = keywordName(k);
    k.clipId = use([`keywords/${k.id}`]);
  }
  // Bosses

  const bossTexts = readFolder(texts, 'bosses', problems), bosses = [];
  for (const id of bossTexts.keys()) if (!facts.bosses.has(id)) problems.add(`wiki/texts/bosses/${id}.md`, `there is no boss "${id}" in the project. Known: ${[...facts.bosses.keys()].join(', ')}`);
  const BOSS_ASSETS = path.join(root, 'mods/bosses/src/main/resources/assets/slop_bosses');
  for (const b of facts.bosses.values()) {
    const text = bossTexts.get(b.id);
    if (!text) { problems.add(`wiki/texts/bosses/${b.id}.md`, `the texts for the boss "${b.id}" are missing. Copy another file of that folder and change it`); continue; }
    checkFields(text.head, ['met', 'forms', 'under', ...COMMON], text.file, problems);
    if (!text.head.color) problems.add(text.file, 'the line "color: …" at the top is missing');
    if (!text.intro) problems.add(text.file, 'the text about the boss, above the first heading, is missing');
    if (!['command', 'world'].includes(text.head.met)) problems.add(text.file, 'needs "met: world" if players meet this boss in a normal world, or "met: command"');
    // A model with the viewer's own skin can't be shown: the skin isn't ours.
    // Nor is one shown that is kept back for later.
    const looks = Object.entries(b.looks).filter(([n, l]) => !l.viewer_skin && !KEPT.has(`${b.id} ${n}`));
    checkSections(text, new Map([
      ...[...b.abilities.keys()].map(a => [a, `the ability ${a}`]),
      ...b.followers.map(f => [f.id, f.name]),
      ...looks.filter(([n]) => n).map(([n]) => [`look_${n}`, `the model "${n}"`]),
    ]), problems);
    const secret = text.head.spoiler != null;
    // Another boss may be known by the same first name.
    const first = b.name.split(',')[0];
    if (secret) secrets.push(b.name, ...[...facts.bosses.values()].some(x => x !== b && x.name.split(',')[0] === first && bossTexts.get(x.id)?.head.spoiler == null) ? [] : [first]);
    const hidden = [...text.sections.values()].filter(s => s.fields.spoiler != null).map(s => s.fields.animation || s.id);
    const make = (key, l, name) => creature(key, BOSS_ASSETS, [`entity/${l.model}`, `entity/${l.animations}`, l.texture], name, bones => bossLook(l, bones), { secret, without: hidden });
    const models = looks.map(([n, l]) => [n, make(n ? `${b.id}-${n}` : b.id, l, n ? text.sections.get(`look_${n}`)?.name || words(n) : b.name)]);
    const main = models.find(([n]) => !n)[1];
    const formsOf = list => list.split(',').map(s => s.trim());
    if (text.head.forms) main.data.forms = formsOf(text.head.forms);
    for (const [n, m] of models) {
      const fields = text.sections.get(`look_${n}`)?.fields || {};
      checkFields(fields, ['forms'], `${text.file}, "look_${n}"`, problems);
      if (fields.forms) m.data.forms = formsOf(fields.forms);
    }
    if (text.head.under && !b.looks[text.head.under]) problems.add(text.file, `"under" names a look of the boss, but there is no "${text.head.under}"`);
    bosses.push({
      ...b, text, secret, main, models, color: text.head.color, state: stateFor(text.head, text.file), open: issuesOf(text.head, text.file).open,
      to: secret ? `surprise/${hiddenName(b.id)}/` : `bosses/${b.id}/`,
      followers: b.followers.map(f => ({ ...f, creature: make(f.id.replaceAll('_', '-'), f.looks[''], f.name) })),
    });
  }
  for (const b of bosses) {
    const { text, settings: s } = b;
    const say = (id, values) => fill(text.sections.get(id)?.text || '', numbersOfBoss(facts, values, b.numbers), `${text.file}, "${id}"`, problems, true);
    const intro = fill(text.intro, numbersOfBoss(facts, null, b.numbers), text.file, problems, true);
    const abilities = [];
    const add = (id, name, values, creature, usual = id) => {
      const animations = creature.animations;
      const section = text.sections.get(id);
      if (!section) return;
      checkFields(section.fields, ['animation', 'spoiler', 'watch', 'response', 'advice'], `${text.file}, "${id}"`, problems);
      const play = section.fields.animation || usual, teaser = section.fields.spoiler;
      if (section.fields.animation && !animations.has(play)) problems.add(`${text.file}, "${id}"`, `the model has no animation "${play}"`);
      abilities.push({ ...advice(section, numbersOfBoss(facts, values, b.numbers), text.file), id, name: section.name || name, text: say(id, values), clip: [`${b.id}/${id}`], play: animations.has(play) ? play : null, model: all.indexOf(creature), teaser, secret: b.secret });
    };
    const more = b.models.filter(([n]) => n).map(([n, c]) => [n, c, text.sections.get(`look_${n}`)]);
    const under = b.text.head.under && b.models.find(([n]) => n === b.text.head.under)?.[1];
    const all = [b.main, ...more.map(([, c]) => c), ...b.followers.map(f => f.creature)];
    for (const [id, values] of b.abilities) add(id, words(id), values, b.main);
    for (const f of b.followers) add(f.id, f.name, facts.bossConfig.followers[f.id], f.creature, 'idle');
    for (const a of abilities) a.clipId = use(a.clip);
    Object.assign(b, { intro, attacks: abilities, more, under, all });
  }
  const it = named('items', new Map([...facts.items].map(([id, i]) => [id, `${i.kind.toLowerCase()} ${i.name}`])));
  for (const [id, item] of facts.items) {
    const s = it?.sections.get(id);
    if (!s) continue;
    checkFields(s.fields, ['spoiler'], `${it.file}, "${id}"`, problems);
    if (s.fields.spoiler != null) secrets.push(item.name);
    Object.assign(item, { text: s.text, secret: s.fields.spoiler != null });
  }
  const settings = readSettings(root);
  /** Settings by path, as `{tiers.iron.chance_percent}`, `{bosses.group.calm_seconds}` or `{slop_combat.roll_cost}`. */
  const anyNumber = name => (settings[name.split('.')[0]] ? name.split('.').reduce((v, k) => v?.[k], settings) : name.startsWith('bosses.') ? numbersOfBoss(facts)(name.slice(7)) : name.split('.').reduce((v, k) => v?.[k], facts.config));
  function free(folder, id, text, toOf) {
    checkFields(text.head, ['title', ...COMMON], text.file, problems);
    if (!text.head.title) problems.add(text.file, 'the line "title: …" at the top is missing');
    if (!text.intro) problems.add(text.file, 'the text is missing');
    if (text.sections.size) problems.add(text.file, 'use "### " for headings on such a page');
    const secret = text.head.spoiler != null, title = text.head.title || id;
    if (secret) secrets.push(title);
    const p = {
      title, secret, teaser: text.head.spoiler, to: secret ? `surprise/${hiddenName(`${folder}/${id}`)}/` : toOf(id),
      state: stateFor(text.head, text.file), text: fill(text.intro, anyNumber, text.file, problems), ...issuesOf(text.head, text.file),
    };
    return { ...p, id, source: text.file, head: text.head, color: text.head.color };
  }
  const biomeTexts = readFolder(texts, 'biomes', problems);
  for (const id of biomeTexts.keys()) if (!biomes.some(b => b.short === id)) problems.add(`wiki/texts/biomes/${id}.md`, `no mod has a biome "${id}" in its data`);
  const VIEWS = { middle: 'In its middle', border: 'At its border', above: 'From above', night: 'At night' };
  const biomePages = biomes.flatMap(b => {
    const text = biomeTexts.get(b.short);
    if (!text) { problems.add(`wiki/texts/biomes/${b.short}.md`, `the text about the biome ${b.id} is missing`); return []; }
    checkFields(text.head, COMMON, text.file, problems);
    if (!text.intro) problems.add(text.file, 'the text is missing');
    const secret = b.rare || text.head.spoiler != null;
    if (secret) secrets.push(b.name);
    const p = {
      title: b.name, secret, teaser: text.head.spoiler || 'A rare land', to: secret ? `surprise/${hiddenName(`biomes/${b.short}`)}/` : `biomes/${b.short}/`,
      state: stateFor({ state: 'done', ...text.head }, text.file), text: fill(text.intro, anyNumber, text.file, problems, true), ...issuesOf(text.head, text.file),
    };
    const photos = Object.keys(VIEWS).map(view => use([`biome/${b.short}/${view}`])).filter(Boolean);
    return [{ ...p, b, photos, source: text.file, head: text.head, color: text.head.color }];
  });
  const modTexts = readFolder(texts, 'mods', problems);
  for (const id of modTexts.keys()) if (!facts.mods.includes(id)) problems.add(`wiki/texts/mods/${id}.md`, `there is no folder mods/${id}. Known: ${facts.mods.join(', ')}`);
  const mods = facts.mods.flatMap(id => {
    if (!modTexts.has(id)) { problems.add(`wiki/texts/mods/${id}.md`, `the text about ${id === 'core' ? 'the core' : `the mod in mods/${id}`} is missing. Copy another file of that folder and change it`); return []; }
    return [free('mods', id, modTexts.get(id), x => `mods/${x}/`)];
  });
  const makers = [...readFolder(texts, 'makers', problems)].map(([id, t]) => free('makers', id, t, x => `makers/${x}/`));
  const pages = [...readFolder(texts, 'pages', problems)].map(([id, t]) => free('pages', id, t, x => `${x}/`));

  const gear = prepareGear({ root, texts, facts, problems, warnings, byNumber, bosses, use, creature, itemTexts: it });
  const referenceData = reference(root, settings, {
    problems, secretBosses: () => new Set(bosses.filter(b => b.secret).map(b => b.id)),
    modName: id => modTexts.get(id)?.head.title || words(id), repository: options.repository,
  });
  const files = referenceData.settingsPages(readFolder(texts, 'settings', problems));
  const commands = referenceData.commands(readFolder(texts, 'commands', problems));
  for (const p of [...mods, ...makers, ...pages, ...biomePages]) {
    for (const [, tag, arg] of p.text.matchAll(/^\{\{([a-z]+)(?: (.+?))?\}\}$/gm)) {
      if (tag === 'clip') use([(arg || '').split(' ')[0]]);
      else if (tag !== 'tiers' && tag !== 'biomes' && tag !== 'plants') referenceData.validate(tag, arg, p.source);
    }
  }
  for (const id of clips.keys()) if (!usedClips.has(id)) problems.add(`wiki/clips/${id}.json`, 'no ability belongs to this clip. Its path is <mob or boss>/<ability>.json, <mob>/<tier>/<ability>.json, biome/<biome>/<middle, border, above or night>.json, keywords/<keyword>.json, armor/<trim, lining or bonus of a set>.json or gem/<gem>.json');
  problems.stop();
  return {
    facts, issues, byNumber, byLabel, clips, spoilers, secrets, problems, warnings, creatures, keep, creature,
    families, bosses, tierOf, listed, kt, it, gear, mods, makers, pages, biomePages, flowers, VIEWS,
    files, commands, referenceData, settings,
  };
}

const documented = secret => secret ? 'complete' : 'blind';
const release = { status: 'unknown' };

function modelOf(c) {
  return {
    id: c.key, name: c.name, bounds: c.bounds, unit: 'blocks', forms: c.data.forms || [],
    animations: c.data.look.names.map(id => ({ id, seconds: c.durations[id] })),
    file: c.data.file, poster: c.picture, glow: c.data.glow, look: c.data.look,
  };
}

function fight(owner, models, stats, party, personal, settings = {}) {
  const thresholds = settings.phase_health || [];
  const phases = thresholds.length ? [1, ...thresholds].map((upper, i) => ({
    id: `phase-${i + 1}`, upper, lower: thresholds[i] ?? 0,
  })) : [];
  const attacks = owner.attacks.map(a => {
    const rule = owner.rules?.[a.id], model = models[a.model ?? 0];
    const first = rule?.from_phase === 'last' ? phases.length : rule?.from_phase ?? 1;
    const allowed = rule && phases.length && (rule.from_phase || rule.to_phase)
      ? phases.slice(Math.min(first, phases.length) - 1, rule.to_phase).map(p => p.id) : undefined;
    return {
      id: a.id, name: a.name, text: a.text, watch: a.watch, advice: a.advice, response: a.response,
      visibility: documented(a.teaser != null), animation: model.data.look.names.includes(a.play) ? a.play : undefined,
      model: model.key, clipId: a.clipId, phases: allowed, players: rule?.players, chips: a.chips || [],
    };
  });
  for (const phase of phases) {
    const ids = attacks.filter(a => a.phases?.includes(phase.id)).map(a => a.id);
    if (ids.length) phase.attackIds = ids;
  }
  const met = owner.text?.head.met;
  return {
    models: models.map(modelOf), followers: [], order: [], implementation: owner.state || 'unknown',
    natural: met === 'world' ? 'world' : met === 'command' ? 'unavailable' : 'unknown',
    test: met === 'command' ? 'command' : 'unknown', phases, attacks,
    stats: [...stats, ['height', models[0].tall - models[0].low, 'blocks']]
      .filter(([, value]) => typeof value === 'number').map(([id, value, unit]) => ({ id, value, unit })),
    loot: [{ audience: 'party', entries: party }, { audience: 'player', entries: personal }],
  };
}

function structure(text, examples) {
  return text.trim().split(/\n\s*\n|(?<=^### [^\n]+)\n/m).filter(Boolean).map(chunk => {
    const lines = chunk.split('\n');
    const ref = /^\{\{([a-z]+)(?: (.+))?\}\}$/.exec(chunk);
    if (ref) return { type: 'reference', tag: ref[1], argument: ref[2] || '', value: examples[ref[2]] };
    if (chunk.startsWith('### ')) return { type: 'heading', text: chunk.slice(4) };
    if (chunk.startsWith('- ')) return { type: 'list', items: chunk.slice(2).split('\n- ') };
    if (chunk.startsWith('|')) return { type: 'table', rows: lines.filter(l => !/^[|\s:-]+$/.test(l))
      .map(l => l.replace(/^\||\|\s*$/g, '').split('|').map(cell => cell.trim())) };
    return { type: 'text', text: lines.join(' ') };
  });
}

// The serializable contract. Old addresses are used only here, for editorial links and parity.
export function snapshot(c, options) {
  const { root, date, saved, repository } = options;
  const { facts, problems, gear: equipment, referenceData, secrets } = c;
  const { files, types, gear } = equipment;
  const records = [], addresses = new Map(), keys = new Map(), shares = new Set();
  const issues = c.issues.map(i => ({
    ...i, status: stateOf(i), url: `https://github.com/${repository}/issues/${i.number}`,
    visibility: documented(c.spoilers.hides(i) || leaks(i.title, secrets).length),
  }));
  const clips = [...c.clips].map(([id, clip]) => {
    const { videoFile, stillFile, from, ...meta } = clip;
    const put = (file, suffix) => {
      if (!file) return;
      const name = `clips/${hiddenName(id + suffix)}${path.extname(file)}`;
      options.mediaAsset?.(name, file);
      return name;
    };
    return { ...meta, id, still: put(stillFile, 'still'), video: stillFile && put(videoFile, 'video'),
      state: !stillFile ? 'missing' : videoFile ? 'video' : 'still' };
  });
  const clipIds = new Set(clips.map(clip => clip.id));
  function add(kind, id, title, source, text = '', data = {}) {
    const key = `${kind}:${id}`, share = 'v-' + hiddenName(key);
    const { to, secret, head = {}, open = [], detail = null, related = [], anchors = [], media = [], state, color } = data;
    if (keys.has(key) || shares.has(share)) problems.add(source, `duplicate key or share ID for ${key}, rename one`);
    if (to != null) {
      if (addresses.has(to)) problems.add(source, `two pages want the same address ${to}`);
      addresses.set(to, key);
    }
    const named = (head.issues || '').split(/[\s,]+/).filter(Boolean).map(Number);
    const r = {
      kind, key, id, share, title, source, visibility: documented(secret), state: state || head.state || 'unknown',
      summary: text.replace(/\{\{.*?\}\}/g, '').replace(/\[([^\]]+)\]\([^)]+\)/g, '$1').replace(/[*|`]/g, '').replace(/\s+/g, ' ').trim().slice(0, 200),
      blocks: structure(text, referenceData.examples), links: [], related, anchors, color: color || head.color,
      issues: [...new Set([...named, ...open.map(i => i.number)])], detail,
      clips: [...new Set([...media, ...Array.from(text.matchAll(/\{\{clip (\S+)/g), m => m[1])].filter(id => clipIds.has(id)))],
    };
    records.push(r);
    keys.set(key, r);
    shares.add(share);
    return r;
  }
  const index = (kind, id, title, to, anchors = []) => add(kind, id, title, 'wiki/lib/catalog.mjs', '', { to, anchors });
  index('home', 'home', 'Slop', '');
  for (const id of ['bestiary', 'horrors', 'world', 'guide', 'reference', 'development']) index('index', id, words(id));
  for (const id of ['mobs', 'bosses', 'keywords', 'items', 'biomes', 'mods', 'makers', 'settings', 'commands']) {
    index('index', id, words(id), id + '/', id === 'commands' ? c.commands.map(g => g.name) : []);
  }
  index('comparison', 'sizes', 'Size comparison');
  index('progress', 'progress', 'Progress', 'progress/');
  index('changelog', 'changelog', 'Changelog');
  index('search', 'search', 'Search', 'search/');
  index('surprises', 'surprises', 'Surprises', 'surprises/');
  index('404', '404', 'Page not found', '404.html');

  const target = fact => {
    const [prefix, id] = fact.split('/');
    if (prefix === 'slop_bosses:slain') return 'boss:' + id;
    if (prefix === 'slop_mob_affixes:slain_title') return 'family:' + c.families.find(f => f.title?.id === id)?.id;
  };
  function resolveGate(gate, order) {
    if (!gate) return;
    if (gate.fact) {
      const key = target(gate.fact);
      if (key) order.push(key);
      return { ...gate, target: key };
    }
    const branch = gate.all ? 'all' : gate.any ? 'any' : 'of';
    return { ...gate, [branch]: gate[branch].map(child => resolveGate(child, order)) };
  }
  const anchorsOf = d => ['overview', 'stats', 'model', 'fight', 'attacks', 'loot', 'progression', 'lore',
    ...d.phases.map(p => p.id), ...d.attacks.map(a => a.id)];
  for (const b of c.bosses) {
    const s = b.settings;
    const detail = fight(b, b.all, [
      ['health', s.health, 'health'], ['armor', s.armor, 'armor'], ['experience', s.xp, 'xp'],
      ['weak', s.weak_seconds, 'seconds'], ['weakDamage', s.weak_damage_multiplier, 'multiplier'],
    ], b.party, b.personal, s);
    if (b.under) detail.models[0].under = b.under.key;
    detail.gate = resolveGate(b.gate, detail.order);
    detail.followers = b.followers.map(f => `follower:${b.id}/${f.id}`);
    add('boss', b.id, b.name, b.text.file, b.intro, {
      ...b, head: b.text.head, detail, related: [...detail.order, ...detail.followers], anchors: anchorsOf(detail),
    });
    for (const f of b.followers) {
      const a = b.attacks.find(a => a.id === f.id);
      const child = fight({ state: b.state, attacks: [] }, [f.creature], [], [], []);
      child.boss = 'boss:' + b.id;
      add('follower', b.id + '/' + f.id, f.name, b.text.file, a?.text, {
        secret: b.secret || a?.teaser != null, detail: child, state: b.state, related: [child.boss], anchors: anchorsOf(child),
      });
    }
  }
  for (const f of c.families) {
    const tiers = f.forms.map(x => `tier:${f.id}/${x.tier}`);
    const family = add('family', f.id, f.name, f.text.file, f.text.intro,
      { ...f, head: f.text.head, related: tiers, detail: { tiers } });
    for (const x of f.forms) {
      const t = c.tierOf(x.tier);
      const party = (facts.config.rewards[t.id] || []).map(r => {
        const n = r.weapon?.named;
        return {
          item: r.weapon ? 'weapon' : r.item, min: r.min ?? 1, max: r.max ?? 1, chance: r.chance ?? 1,
          requires: r.weapon ? 'slop_weapons' : undefined, level: r.enchant_level,
          named: n && n.boss === f.title?.id ? { id: n.id, chance: n.chance } : undefined,
        };
      });
      if (isBoss(t.id)) party.push({ item: 'trophy_' + f.title.id, min: 1, max: 1, chance: 1 });
      const detail = fight({ ...x, state: f.state }, [x.creature], [
        ['health', t.health ?? t.health_multiplier, t.health ? 'health' : 'multiplier'],
        ['melee', t.melee_damage ?? t.damage_multiplier, t.melee_damage ? 'damage' : 'multiplier'],
        ['other', t.other_damage_multiplier, 'multiplier'], ['armor', t.armor, 'armor'],
        ['toughness', t.toughness, 'toughness'], ['experience', t.xp_multiplier, 'multiplier'],
        ['chance', t.chance_percent, 'percent'],
      ], party, facts.personal[t.id] || []);
      Object.assign(detail, { family: family.key, tier: t.id, access: x.from, natural: 'world' });
      add('tier', f.id + '/' + t.id, x.name, f.text.file, x.own, {
        to: x.to, head: f.text.head, open: f.open, state: f.state, detail, related: [family.key], anchors: anchorsOf(detail),
      });
    }
  }
  for (const k of c.listed) add('keyword', k.id, k.title, c.kt.file, k.text,
    { detail: { category: k.kind, mobs: k.mobs }, media: [k.clipId] });
  for (const [id, item] of facts.items) add('item', id, item.name, c.it.file, item.text, {
    secret: item.secret, detail: { category: item.kind, quote: item.quote, recipe: gear.named.get(id)?.data },
  });

  for (const id of ['gear', 'weapons', 'armor', 'gems', 'sets', 'finding']) {
    const t = files.get(id);
    const sections = id === 'gems' || id === 'sets' ? [] : [...t.sections.values()];
    const page = add('index', id, t.head.title, t.file, t.intro, {
      to: id === 'gear' ? 'gear/' : `gear/${id}/`, head: t.head,
      anchors: sections.map(s => s.id.replaceAll('_', '-')),
    });
    for (const s of sections) page.blocks.push({ type: 'heading', text: words(s.id) }, ...structure(s.text, {}));
    for (const plan of equipment.plans.filter(p => p.fields.page === id)) {
      page.issues.push(+plan.fields.issues);
      page.blocks.push({ type: 'heading', text: plan.name }, ...structure(plan.text, {}));
    }
  }
  for (const t of types) {
    const kit = `models/weapon-${t.id}.json`;
    const named = Object.fromEntries(Object.entries(t.kit.named).filter(([id]) => !equipment.secret(id)));
    options.asset?.(kit, JSON.stringify({ ...t.kit, named }));
    const sections = [...t.text.sections.values()];
    const r = add('weapon', t.id, t.name, t.text.file, t.text.intro, {
      to: t.to, state: equipment.weaponPage.head.state, head: t.text.head,
      related: [...t.blades, ...t.handles].map(id => 'part:' + id),
      anchors: ['forms', ...sections.map(s => s.id)], media: sections.map(s => t.id + '/' + s.id),
      detail: { data: t.data, blades: t.blades, handles: t.handles, moves: t.moves, kit,
        damage: t.damage.map(([m, d]) => [m.name, d]) },
    });
    for (const s of sections) r.blocks.push({ type: 'heading', text: s.name || words(s.id) }, ...structure(s.text, {}));
  }
  for (const [map, kind, file, prefix = ''] of [
    [gear.parts, 'part', 'parts'], [gear.gems, 'gem', 'gems'], [gear.spells, 'spell', 'spells'],
    [gear.effects, 'effect', 'weapon_effects', 'weapon/'], [gear.armorEffects, 'effect', 'armor_effects', 'armor/'],
    [gear.trims, 'trim', 'trims'], [gear.trimMaterials, 'material', 'trim_materials', 'trim/'],
    [gear.materials, 'material', 'weapons', 'weapon/'], [gear.rarities, 'rarity', 'weapons', 'weapon/'],
    [gear.armorRarities, 'rarity', 'armor', 'armor/'],
  ]) {
    const t = files.get(file);
    for (const [id, e] of map) {
      const s = t.sections.get(id);
      const secret = s?.fields.spoiler != null || (kind === 'trim' && c.bosses.some(b => b.secret && b.id === id));
      add(kind, prefix + id, s?.name || e.name || words(id), t.file, s?.text, {
        secret, state: t.head.state, media: kind === 'gem' ? ['gem/' + id] : kind === 'trim' ? ['armor/' + id] : [],
        detail: { data: { ...e.data, trade: e.trade, form: e.form }, slots: e.slots || e.data.slots },
      });
    }
  }
  const sets = equipment.setsPage;
  for (const s of [...facts.armor.shells, ...facts.armor.linings]) {
    const bonuses = ['two', 'four'].flatMap((name, i) => {
      const id = s.id + '_' + name, section = sets.sections.get(id);
      return section ? [{ pieces: i ? 4 : 2, text: section.text, clipId: clipIds.has('armor/' + id) ? 'armor/' + id : undefined }] : [];
    });
    const { models, ...data } = s;
    add(models ? 'set' : 'armor', s.id, s.name, sets.file, sets.sections.get(s.id).text, {
      to: models ? `gear/sets/${s.id.replaceAll('_', '-')}/` : undefined, head: sets.head,
      media: ['armor/' + s.id, ...bonuses.map(b => b.clipId)], detail: { models: models?.map(modelOf), data, bonuses },
    });
  }
  for (const p of c.biomePages) add('biome', p.b.short, p.title, p.source, p.text, {
    ...p, media: p.photos, detail: { rare: p.b.rare, facts: biomeFacts(p.b), colors: biomeColors(p.b) },
  });
  const versions = path.join(root, 'gradle/libs.versions.toml');
  const values = Object.fromEntries([...fs.readFileSync(versions, 'utf8').matchAll(/^([\w-]+)\s*=\s*"([^"]+)"/gm)].map(m => [m[1], m[2]]));
  if (!values.minecraft) problems.add('gradle/libs.versions.toml', 'set the minecraft version');
  for (const p of c.mods) {
    const dir = path.join(root, p.id === 'core' ? 'core' : 'mods/' + p.id);
    const config = fs.readFileSync(path.join(dir, 'gradle.properties'), 'utf8');
    const version = /^mod_version=(.*)$/m.exec(config)?.[1];
    const fabric = fs.readFileSync(path.join(dir, 'src/main/resources/fabric.mod.json'), 'utf8');
    const requires = JSON.parse(fabric.replace(/\$\{([\w-]+)\}/g, (m, k) => values[k === 'loader' ? 'fabric-loader' : k] || m)).depends || {};
    add('mod', p.id, p.title, p.source, p.text, { ...p, detail: { requires, version, release } });
  }
  for (const p of c.makers) add('maker', p.id, p.title, p.source, p.text, { ...p, detail: { topic: p.id } });
  for (const p of c.pages) {
    const kind = p.id === 'order' ? 'progression' : p.id === 'celophane-island' ? 'place'
      : ['night-watch', 'road-strangers', 'celophane-arrival', 'celophane-return'].includes(p.id) ? 'event' : 'guide';
    const detail = kind === 'guide' ? { topic: p.id } : kind === 'event' ? { sourceId: p.id }
      : kind === 'place' ? { example: false } : null;
    add(kind, p.id, p.title, p.source, p.text, { ...p, detail });
  }
  for (const plan of referenceData.places) add('place', plan.name, words(plan.name), 'wiki/facts/places.json',
    'Example from a test recipe.', { detail: { example: true, plan } });
  for (const f of c.files) add('settings', f.name, f.title, `wiki/texts/settings/${f.name}.md`, f.about, {
    to: f.to, anchors: f.entries.map(e => e.id),
    detail: { name: f.name, owner: f.whose.startsWith('Each') ? 'player' : 'server', entries: f.entries },
  });
  for (const g of c.commands) add('command', g.name, g.title, `wiki/texts/commands/${g.name}.md`, g.about, {
    anchors: g.entries.map(e => e.id), detail: { entries: g.entries },
  });

  // A link to an old list entry now addresses its record.
  for (const r of records) {
    if (['keyword', 'item', 'gem'].includes(r.kind)) {
      const prefix = r.kind === 'gem' ? 'gear/gems' : r.kind + 's';
      addresses.set(prefix + '/#' + r.id, r.key);
    }
    if (r.kind === 'command') {
      addresses.set('commands/#' + r.id, r.key);
      for (const e of r.detail.entries) addresses.set('commands/#' + e.id, r.key);
    }
  }
  for (const r of records) {
    const resolve = text => text.replace(/\[([^\]]+)\]\((\/[^)\s]*|https:\/\/[^)\s]+)\)/g, (_, label, url) => {
      if (url.startsWith('https:')) r.links.push({ label, external: url });
      else {
        const path = url.slice(1), [to, hash] = path.split('#');
        const key = addresses.get(path) || addresses.get(to), target = keys.get(key);
        const fragment = addresses.has(path) && target?.kind !== 'command' ? undefined : hash;
        if (!target || (fragment && fragment !== target.id && !target.anchors.includes(fragment))) {
          problems.add(r.source, `unknown destination ${url}, correct the path or anchor`);
        } else r.links.push({ label, key, fragment: fragment === target.id ? undefined : fragment });
      }
      return label;
    });
    for (const b of r.blocks) {
      if (b.text) b.text = resolve(b.text);
      if (b.items) b.items = b.items.map(resolve);
      if (b.rows) b.rows = b.rows.map(row => row.map(resolve));
    }
    for (const e of [...(r.detail?.entries || []), ...(r.detail?.attacks || [])]) {
      if (!e.secret && e.visibility !== 'complete') e.text = resolve(e.text);
    }
    r.related = [...new Set([...r.related, ...r.links.filter(l => l.key).map(l => l.key)])];
    for (const key of r.related) if (!keys.has(key)) problems.add(r.source, `missing ${key}, check the related ID`);
  }
  problems.stop();
  const inventory = Object.fromEntries([...addresses].filter(([to]) => !to.includes('#')));
  return { inventory, secrets, snapshot: { date, saved, repository, minecraft: values.minecraft,
    records, issues, clips, release, themes: {}, media: {} } };
}
