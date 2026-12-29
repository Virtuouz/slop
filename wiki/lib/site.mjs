// Writes the pages. What is on them comes from facts.mjs, issues.mjs and the text files.
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { Creature } from '../site/model.js';
import { biomeColors, biomeFacts, readBiomes } from './biomes.mjs';
import { readClips } from './clips.mjs';
import { draw } from './draw.mjs';
import { abilityNumbers, isBoss, numbersOf, numbersOfBoss, readFacts, rewards, bossWeapon, words } from './facts.mjs';
import { gearPages } from './gear.mjs';
import { blocks, escape, inline, plain, table, unescape } from './html.mjs';
import { stateOf, together } from './issues.mjs';
import { bossLook, readModel, tierLook } from './models.mjs';
import { readPng, writePng } from './png.mjs';
import { Problems, WikiError } from './problems.mjs';
import { readSettings, reference } from './reference.mjs';
import { hiddenName, leaks, readSpoilers, veil } from './spoilers.mjs';
import { checkFields, checkSections, fill, number, readFolder } from './texts.mjs';

const STATES = { done: 'Done', work: 'In work', planned: 'Planned', ready: 'Next', waiting: 'Waiting', dropped: 'Dropped' };
// The code that draws the pictures: when it changes, all are drawn again.
const DRAWING = ['draw.mjs', 'png.mjs', '../site/model.js', '../site/weapon.js'].map(f => fs.readFileSync(new URL(f, import.meta.url), 'utf8')).join();
// Looks of bosses that no player meets and that the wiki doesn't tell of either.
const KEPT = new Set(['bula pristine', 'celophane veil', 'celophane cosmos', 'celophane arm_veil', 'celophane arm_cosmos']);
const COMMON = ['state', 'issues', 'label', 'spoiler', 'color'];

/**
 * Builds the whole site.
 * @param options `root` of the project, `texts` and `out` folders, `url` where it will be, `issues`,
 *   `issuesFrom` in words, `clips` folder and `media` folder of clips,
 *   `cache` folder for pictures
 * @returns {{pages: number, warnings: string[]}}
 */
export function buildSite(options) {
  const { root, out, issues } = options;
  const texts = options.texts || path.join(root, 'wiki/texts');
  const url = new URL(options.url), base = url.pathname.replace(/\/*$/, '/');
  const problems = new Problems(), warnings = [];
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
    .filter(b => b.kind !== 'cube');
  spoilers.words.push(...flowers.map(b => b.name));
  const clips = readClips(root, options.clips || path.join(root, 'wiki/clips'), options.media, problems);
  const usedClips = new Set();
  const byNumber = new Map(issues.map(i => [i.number, i]));
  const secrets = [...spoilers.words, ...issues.filter(i => spoilers.hides(i)).map(i => i.title)];
  const search = [], written = new Map(), creatures = new Map();

  fs.rmSync(out, { recursive: true, force: true });
  const write = (to, content) => {
    if (written.has(to)) problems.add(to, 'two pages want the same address');
    written.set(to, true);
    fs.mkdirSync(path.dirname(path.join(out, to)), { recursive: true });
    fs.writeFileSync(path.join(out, to), content);
  };

  // Small parts

  const badge = state => `<span class="state ${state}">${STATES[state]}</span>`;
  const list = pairs => `<dl class="facts">${pairs.filter(Boolean).map(([k, v]) => `<div><dt>${escape(k)}</dt><dd>${Array.isArray(v) ? `<ul>${v.map(x => `<li>${escape(x)}</li>`).join('')}</ul>` : v}</dd></div>`).join('')}</dl>`;
  const issueLine = (i, open = false) => (!open && spoilers.hides(i)
    ? veil(`<a href="https://github.com/${options.repository}/issues/${i.number}">#${i.number} ${escape(i.title)}</a>`, { tag: 'li', kind: 'issue' })
    : `<li class="issue" id="i${i.number}">${badge(stateOf(i))} <a href="https://github.com/${options.repository}/issues/${i.number}">${escape(i.title)}</a> <span class="soft">#${i.number}</span></li>`);

  /** The issues a text is about: those it names, and the open ones with its label. */
  function issuesOf(head, where) {
    const named = (head.issues || '').split(/[\s,]+/).filter(Boolean).map(n => {
      if (!/^\d+$/.test(n)) problems.add(where, `"issues" takes numbers, such as "issues: 12, 34", but has "${n}"`);
      else if (!byNumber.has(+n)) warnings.push(`${where}: issue #${n} isn't among the issues, or carries none of our labels`);
      return byNumber.get(+n);
    }).filter(Boolean);
    const labelled = head.label ? issues.filter(i => i.labels.includes(head.label) && !i.labels.includes('type:tracking')) : [];
    return { named, open: [...new Set([...named, ...labelled])].filter(i => i.state === 'open') };
  }
  function stateFor(head, where) {
    if (head.state && !['done', 'work', 'planned'].includes(head.state)) problems.add(where, `"state" is done, work or planned, not "${head.state}"`);
    if (head.state) return STATES[head.state] ? head.state : 'planned';
    const { named } = issuesOf(head, where);
    if (!(head.issues || '').trim()) problems.add(where, 'needs "state: done", "state: work" or "state: planned", or "issues:" with the numbers that tell it');
    return together(named);
  }
  /** @param told whether it is on a page that is hidden as a whole */
  const coming = (open, told = false) => (open.length ? `<section class="part"><h2>Still coming</h2><ul class="issues">${open.map(i => issueLine(i, told)).join('')}</ul></section>` : '');

  /** The clip of something that only some of its kind have. The others don't say that one follows. */
  const filmed = (id, name, secret = false) => (clips.has(id) ? clipBox([id], name, secret) : '');

  /** @param secret whether it is behind a veil, so that its address must not say what it shows */
  function clipBox(ids, name, secret = false, { still: alone = false } = {}) {
    const id = ids.find(i => clips.has(i));
    ids.forEach(i => usedClips.add(i));
    const c = id && clips.get(id);
    if (!c) return '<div class="clip none"><span>Clip follows</span></div>';
    if (c.video && !c.videoFile) warnings.push(`wiki/clips/${id}.json: ${c.video} wasn't found, so the page shows no clip. Get it with: node wiki/clips.mjs fetch`);
    if (!c.stillFile) {
      warnings.push(`wiki/clips/${id}.json: ${c.still} wasn't found, so the page says that the clip follows`);
      return '<div class="clip none"><span>Clip follows</span></div>';
    }
    const put = (from, file) => {
      const to = `clips/${secret ? hiddenName(id) + path.extname(file) : path.posix.join(path.posix.dirname(id), file)}`;
      if (!written.has(to)) write(to, fs.readFileSync(from));
      return link(to);
    };
    const still = put(c.stillFile, c.still), size = `width="${+c.width}" height="${+c.height}"`;
    const shown = c.videoFile
      ? `<video src="${put(c.videoFile, c.video)}" poster="${still}" ${size} muted loop playsinline controls preload="none" aria-label="${escape(name)}, filmed in the game"></video>`
      : `<a href="${still}"><img src="${still}" ${size} loading="lazy" alt="${escape(name)}, as it looks in the game"></a>`;
    const says = [c.outdated && `<b class="old">Outdated</b> Filmed on ${escape(c.filmed)}. It has changed since.`, !c.videoFile && !alone && 'The clip follows.'].filter(Boolean);
    return `<figure class="clip">${shown}${says.length ? `<figcaption>${says.join(' ')}</figcaption>` : ''}</figure>`;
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
    const bytes = picture => (typeof picture === 'string' ? fs.readFileSync(picture) : picture);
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
      name, key, animations: new Set(names), tall: hi[1], low: lo[1], wide: hi[0] - lo[0],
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
  const height = c => `${c.tall >= 10 ? Math.round(c.tall) : Math.round(c.tall * 2) / 2} blocks tall`;
  const picture = (c, extra = '') => `<img src="${link(c.picture)}" alt="" loading="lazy" width="260" height="260"${extra}>`;

  /** The 3D view. @param data what viewer.js needs, `controls` the choices below it */
  function stage({ heading, about, name, still, data, controls, level = 1 }) {
    return `<section class="stage" data-viewer aria-label="3D model">
  <canvas tabindex="0" aria-label="${escape(name)} in 3D. Drag to turn, or use the arrow keys, + and −."></canvas>
  <img src="${link(still)}" alt="" width="260" height="260" class="still">
  <div class="who"><h${level}>${escape(heading)}</h${level}><p>${about}</p></div>
  <p class="status" role="status"></p>
  <div class="zoom"><button type="button" data-do="closer" aria-label="Zoom in">+</button><button type="button" data-do="farther" aria-label="Zoom out">−</button><button type="button" data-do="reset">Reset view</button></div>
  <script type="application/json">${JSON.stringify(data).replace(/</g, '\\u003c')}</script>
</section>
<section class="controls" aria-label="Controls of the 3D model">
  ${controls}
</section>`;
  }
  /** @param models the creatures to choose from; `under` is drawn together with the first */
  const viewer = (heading, about, models, { under = null, level = 1 } = {}) => stage({
    heading, about, level, name: models[0].name, still: models[0].picture, data: { models: models.map(m => m.data), under: under && under.data },
    controls: `<button type="button" data-do="play" class="main">Pause</button>
  ${models.length > 1 ? `<label>Model <select data-set="model">${models.map((m, i) => `<option value="${i}">${escape(m.name)}</option>`).join('')}</select></label>` : ''}
  <label>Animation <select data-set="animation"></select></label>
  <label hidden>Form <select data-set="stage"></select></label>
  <label>Speed <select data-set="speed"><option value="0.25">Quarter</option><option value="0.5">Half</option><option value="1" selected>Normal</option></select></label>
  <label class="check"><input type="checkbox" data-set="turn"> Turn slowly</label>
  <label class="check"><input type="checkbox" data-set="person" checked> Player for scale</label>
  <label class="check"><input type="checkbox" data-set="night"> Night</label>`,
  });

  /**
   * One ability with its text, numbers and clip.
   * @param play the animation that shows it, if the model has it
   */
  function ability({ id, name, text, chips = [], clip, play, model = 0, teaser, secret = false }) {
    const html = `<article class="ability" id="${id}">
  <div class="say"><h3>${escape(name)}</h3>${chips.length ? `<ul class="chips">${chips.map(([k, v]) => `<li><span>${escape(k)}</span> ${escape(v)}</li>`).join('')}</ul>` : ''}
  ${blocks(text, link)}${play ? `<button type="button" class="see" data-play="${escape(play)}" data-model="${model}">Show in 3D</button>` : ''}</div>
  ${clipBox(clip, name, secret || teaser != null)}
</article>`;
    return teaser == null ? html : veil(html, { teaser: teaser || undefined });
  }

  // The frame round every page

  // Keywords and the pages for makers are a step further, as more doesn't fit on a phone.
  const NAV = [['mobs/', 'Mobs'], ['bosses/', 'Bosses'], ['gear/', 'Gear'], ['items/', 'Items'], ['mods/', 'Mods'], ['progress/', 'Progress']];
  const UNDER = { 'keywords/': 'mobs/', 'makers/': 'mods/', 'settings/': 'mods/', 'commands/': 'mods/' };
  /** @param page `to` is its address, `secret` hides what it is about */
  function page({ to, title, about, body, color, image, state, secret = false, index = true }) {
    const heading = secret ? 'A surprise' : title, text = secret ? 'Something that isn’t told yet.' : plain(about);
    const full = to === '' ? 'Slop wiki' : `${heading} · Slop wiki`;
    const address = url.origin + link(to);
    write(to === '404.html' ? to : `${to}index.html`, `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; img-src 'self' data:; media-src 'self'; style-src 'self' 'unsafe-inline'; font-src 'self'; script-src 'self'; connect-src 'self'; form-action 'self'; base-uri 'none'">
<meta name="referrer" content="no-referrer">
<title>${escape(full)}</title>
<meta name="description" content="${escape(text)}">
${secret || !index ? '<meta name="robots" content="noindex">' : `<link rel="canonical" href="${escape(address)}">`}
<meta property="og:site_name" content="Slop wiki">
<meta property="og:title" content="${escape(heading)}">
<meta property="og:description" content="${escape(text)}">
${image && !secret ? `<meta property="og:image" content="${escape(url.origin + link(image))}">` : ''}
<link rel="icon" href="${link('icon.svg')}" type="image/svg+xml">
<link rel="stylesheet" href="${link('style.css')}">
<script type="module" src="${link('page.js')}"></script>
</head>
<body${color && !secret ? ` style="--field:${escape(color)}"` : ''} data-base="${base}">
<a class="skip" href="#content">Skip to the content</a>
<header>
  <a href="${base}" class="home">Slop wiki</a>
  <nav aria-label="Main">${NAV.map(([p, n]) => `<a href="${link(p)}"${to && (to.startsWith(p) || Object.entries(UNDER).some(([q, over]) => over === p && to.startsWith(q))) ? ' aria-current="true"' : ''}>${n}</a>`).join('')}</nav>
  <form action="${link('search/')}" role="search"><input type="search" name="q" aria-label="Search the wiki" placeholder="Search" autocomplete="off"></form>
</header>
<main id="content">
${secret ? `<div class="plain"><h1>A surprise</h1>${veil(body, { teaser: 'This page would give something away' })}</div><noscript><p class="plain">Showing it needs JavaScript.</p></noscript>` : body}
</main>
<footer><p>Built from the project’s own files${options.commit ? `, version <code>${escape(options.commit.slice(0, 9))}</code>` : ''}, on ${escape(options.date)}. <a href="https://github.com/${options.repository}">Source</a></p>
<p><a href="${link('makers/')}">For makers</a> · <a href="${link('settings/')}">Settings</a> · <a href="${link('commands/')}">Commands</a></p>
<p>Not an official Minecraft product, and not approved by or associated with Mojang or Microsoft.</p></footer>
</body>
</html>
`);
    if (state && !STATES[state]) problems.add(to, `unknown state ${state}`);
    if (!secret && index && to !== '') search.push({ t: title, u: to, k: 'Page', x: text });
  }
  const found = (t, u, k, x) => search.push({ t, u, k, x: plain(x) });
  const headLine = (state, extra = '') => `<p class="line">${badge(state)} ${extra}</p>`;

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

  const steps = family => `<div class="steps">${family.forms.map((x, i) => `<a href="${link(x.to)}">${picture(x.creature, ` style="width:${62 + i * 7.6}%"`)}<b>${escape(x.name)}</b><span>${tierOf(x.tier).name}</span></a>`).join('')}</div>`;
  const times = n => (n === 1 ? 'as usual' : `${number(n)} times the usual`);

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
      checkFields(s.fields, ['animation', 'spoiler'], `${text.file}, "${id}"`, problems);
      // Its name may be an everyday word, so it isn't searched for in the other texts.
      if (s.fields.spoiler == null) found(`${s.name || name}, ${x.name}`, `${x.to}#${id}`, 'Ability', say(id, keyword, id));
      return ability({ id, name: s.name || name, text: say(id, keyword, id), chips, clip: [`${family.id}/${x.tier}/${id}`, `${family.id}/${id}`], play: shown(id), teaser: s.fields.spoiler });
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
    const numbers = list([
      ['Tier', `<a href="${link('tiers/')}">${t.name}</a>`],
      ['How often', `${number(t.chance_percent)}% of hostile mobs reach this tier`],
      ['Met from', from],
      ['Health', boss ? `${number(t.health)}` : times(t.health_multiplier)],
      ['Melee damage', boss ? `${number(t.melee_damage)} before armor` : times(t.damage_multiplier)],
      !boss && t.other_damage_multiplier !== 1 && ['Other damage', times(t.other_damage_multiplier)],
      boss && ['Armor, toughness', `${number(t.armor)}, ${number(t.toughness)}`],
      ['Experience', `${number(t.xp_multiplier)} times the usual`],
      [boss ? 'It drops' : 'Loot', loot.length ? loot : 'The usual, and more experience'],
      boss && ['In each player’s bag', facts.bags[x.tier]],
      ['Height', height(x.creature)],
    ]);
    const at = family.forms.indexOf(x);
    const own = say(x.tier, title || { values: {} });
    const line = `${family.name}, ${t.name} tier, ${height(x.creature)}`;
    const nav = `<nav class="tiers" aria-label="${escape(family.name)} by tier">${family.forms.map((o, i) => `<a href="${link(o.to)}"${i === at ? ' aria-current="page"' : ''}>${picture(o.creature)}${tierOf(o.tier).name}</a>`).join('')}</nav>`;
    const what = boss ? 'Its attacks' : 'Its abilities';
    const rule = boss
      ? 'It uses one move at a time and shows each before it lands. Damage is before armor, on Normal.'
      : t.ability_slots
        ? `${t.ability_slots >= abilities.length ? 'It has both of these' : 'It has one of these two'}, besides its <a href="${link('keywords/')}">keywords</a>. Damage is before armor, on Normal.`
        : '';
    page({
      to: x.to, title: x.name, about: `${line}. ${own}`, color: family.color, image: x.creature.picture, state: family.state,
      body: `${viewer(x.name, escape(line), [x.creature])}${nav}
<div class="plain">${headLine(family.state, `<a href="${link(family.to)}">${escape(family.name)}</a>`)}${blocks(own, link)}
<h2>In numbers</h2>${numbers}</div>
${abilities.length ? `<section class="part"><h2>${what}</h2><p>${rule}</p>${abilities.join('\n')}</section>` : `<div class="plain"><h2>${what}</h2><p>None of its own yet. It rolls ${t.keywords === 1 ? 'one keyword' : `${t.keywords} keywords`} from the <a href="${link('keywords/')}">list</a>.</p></div>`}
${coming(family.open)}`,
    });
  }

  for (const family of families) {
    family.forms.forEach(x => form(family, x));
    const mine = family.keywords.map(k => `<li><a href="${link(`keywords/#${k.id}`)}">${escape(keywordName(k))}</a></li>`).join('');
    page({
      to: family.to, title: family.name, about: family.text.intro, color: family.color, image: family.forms.at(-1).creature.picture, state: family.state,
      body: `<section class="family" style="--c:${escape(family.color)}"><h1>${escape(family.name)}</h1>${blocks(family.text.intro, link)}${headLine(family.state)}${steps(family)}</section>
${mine ? `<div class="plain"><h2>Keywords only they have</h2><ul>${mine}</ul></div>` : ''}${coming(family.open)}`,
    });
  }
  const familySections = families.map(f => `<section class="family" id="${f.id}" style="--c:${escape(f.color)}"><h2><a href="${link(f.to)}">${escape(f.name)}</a></h2>${blocks(f.text.intro, link)}${steps(f)}</section>`).join('');

  // Keywords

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
  if (kt) {
    const groups = [
      ['Prefixes for any mob', k => k.kind === 'prefix' && !k.mobs.length], ['Suffixes for any mob', k => k.kind === 'suffix' && !k.mobs.length],
      ['For one kind of mob', k => (k.kind === 'prefix' || k.kind === 'suffix') && k.mobs.length],
      ['Prefixes of minibosses', k => k.kind === 'miniboss_prefix'], ['Suffixes of minibosses', k => k.kind === 'miniboss_ending'],
    ];
    const one = k => {
      const s = kt.sections.get(k.id);
      if (!s) return '';
      checkFields(s.fields, [], `${kt.file}, "${k.id}"`, problems);
      const text = fill(s.text, numbersOf(k, 'iron'), `${kt.file}, "${k.id}"`, problems, true);
      found(keywordName(k), `keywords/#${k.id}`, 'Keyword', text);
      // Many only change a number, so nothing is said of those without a picture.
      const shot = `keywords/${k.id}`;
      return `<article class="entry" id="${k.id}"><h3>${escape(keywordName(k))}</h3>${k.mobs.length ? `<p class="soft">${k.mobs.map(words).join(', ')}</p>` : ''}${blocks(text, link)}${filmed(shot, keywordName(k))}</article>`;
    };
    page({
      to: 'keywords/', title: 'Keywords', about: 'What the prefixes and suffixes in a mob’s name do.', state: 'done',
      body: `<div class="plain"><h1>Keywords</h1>${headLine('done')}${blocks(kt.intro, link)}</div>${groups.map(([title, of]) => `<section class="part"><h2>${title}</h2><div class="entries">${listed.filter(of).map(one).join('')}</div></section>`).join('')}`,
    });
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
  const METS = { command: 'Not met in a normal world yet: only a spawn egg or an operator’s command summons it.', world: 'Met in a normal world.' };
  const pageOfFact = fact => {
    const [, kind, id] = /:(slain_title|slain)\/(.+)$/.exec(fact) || [];
    if (kind === 'slain_title') { const f = families.find(x => x.title?.id === id), x = f?.forms.find(y => y.tier === 'netherite'); return x && [x.to, x.name]; }
    const b = bosses.find(x => x.id === id);
    return b && !b.secret ? [b.to, b.name.split(',')[0]] : null;
  };
  function gateText(gate) {
    const of = (gate.of || gate.all || gate.any || []).map(c => pageOfFact(c.fact || ''));
    const names = of.filter(Boolean).map(([to, n]) => `<a href="${link(to)}">${escape(n)}</a>`).join(', ');
    const count = gate.at_least ? `${gate.at_least} of these: ${names}` : gate.all ? names : '';
    return `<q>${escape(gate.hint)}</q>${names ? `<br>After ${count}.` : ''}`;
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
      checkFields(section.fields, ['animation', 'spoiler'], `${text.file}, "${id}"`, problems);
      const play = section.fields.animation || usual, teaser = section.fields.spoiler;
      if (section.fields.animation && !animations.has(play)) problems.add(`${text.file}, "${id}"`, `the model has no animation "${play}"`);
      if (teaser == null && !b.secret) found(`${section.name || name}, ${b.name.split(',')[0]}`, `${b.to}#${id}`, 'Ability', say(id, values));
      abilities.push(ability({ id, name: section.name || name, text: say(id, values), clip: [`${b.id}/${id}`], play: animations.has(play) ? play : null, model: all.indexOf(creature), teaser, secret: b.secret }));
    };
    const more = b.models.filter(([n]) => n).map(([n, c]) => [n, c, text.sections.get(`look_${n}`)]);
    const under = b.text.head.under && b.models.find(([n]) => n === b.text.head.under)?.[1];
    const all = [b.main, ...more.map(([, c]) => c), ...b.followers.map(f => f.creature)];
    for (const [id, values] of b.abilities) add(id, words(id), values, b.main);
    for (const f of b.followers) add(f.id, f.name, facts.bossConfig.followers[f.id], f.creature, 'idle');
    const short = b.name.split(',')[0];
    page({
      to: b.to, title: b.name, about: intro, color: b.color, image: b.main.picture, state: b.state, secret: b.secret,
      body: `${viewer(b.name, escape(`${height(b.main).replace(/^./, c => c.toUpperCase())}. ${plain(intro).split('. ')[0].replace(/\.$/, '')}.`), all, { under })}
<div class="plain">${headLine(b.state, METS[text.head.met] || '')}${blocks(intro, link)}
<h2>In numbers</h2>${list([
    ['Health', `${number(s.health)} for one player`],
    ['Armor', number(s.armor)],
    s.phase_health.length > 0 && ['New phases at', `${s.phase_health.map(p => `${number(p * 100)}%`).join(' and ')} of its health`],
    ['Weak state', `${number(s.weak_seconds)} s, in which it takes ${number(s.weak_damage_multiplier)} times the damage`],
    s.xp > 0 && ['Experience', number(s.xp)],
    ['It drops', [...b.loot, bossWeapon(s, facts.bossConfig.weapon_drop_percent)].filter(Boolean)],
    b.bag.length > 0 && ['In each player’s bag', b.bag],
    b.gate && ['Comes after', gateText(b.gate)],
    ['Height', height(b.main)],
  ])}</div>
<section class="part"><h2>The fight</h2>${abilities.length ? abilities.join('\n') : `<p>The attacks of ${escape(short)} aren’t built yet.</p>`}</section>
${more.length ? `<section class="part"><h2>More models</h2><div class="entries">${more.map(([n, c, sec]) => `<article class="entry">${picture(c)}<h3>${escape(c.name)}</h3>${blocks(sec?.text || '', link)}</article>`).join('')}</div></section>` : ''}
${coming(b.open, b.secret)}`,
    });
  }
  const bossCards = `<div class="cards">${bosses.map(b => {
    const html = `<a href="${link(b.to)}" class="card" style="--c:${escape(b.color)}">${picture(b.main)}<b>${escape(b.name)}</b><span>${escape(plain(fill(b.text.intro, numbersOfBoss(facts, null, b.numbers), b.text.file, problems)).split('. ')[0].replace(/\.?$/, '.'))}</span>${badge(b.state)}</a>`;
    return b.secret ? veil(html, { kind: 'card' }) : html;
  }).join('')}</div>`;

  // How large they are, all at one scale
  const PX = 10;
  const large = [
    ...families.flatMap(f => f.forms.filter(x => isBoss(x.tier)).map(x => [x.creature, x.to, x.name])),
    ...bosses.filter(b => !b.secret).map(b => [b.main, b.to, b.name.split(',')[0]]),
  ].sort((a, b) => b[0].tall - a[0].tall);
  const sizes = `<section class="part sizes" id="sizes"><h2>How large they are</h2><p>Every boss at the same scale, with a player on the far left.</p>
<div class="scroll" tabindex="0" role="group" aria-label="Sizes compared"><div class="lineup"><div class="one"><svg width="9" height="18" viewBox="0 0 16 32" aria-hidden="true"><path fill="#f1e9e2" d="M4 0h8v8H4zM0 8h16v12h-4v12H4V20H0z"/></svg><span>Player</span></div>${large.map(([c, to, name]) => `<a class="one" href="${link(to)}" style="min-width:${Math.max(Math.round(c.wide * PX), 96)}px"><img src="${link(c.drawFront())}" alt="" loading="lazy" style="width:${Math.round(c.wide * PX)}px;height:${Math.round((c.tall - c.low) * PX)}px;margin-bottom:${Math.round(c.low * PX)}px"><span>${escape(name)}</span></a>`).join('')}</div></div></section>`;

  page({ to: 'mobs/', title: 'Mobs', about: 'The families of mobs and all their forms.', state: 'done', body: `<div class="plain"><h1>Mobs</h1><p>Hostile mobs can come with a <a href="${link('tiers/')}">tier</a>. These families have a body of their own for each one. Pick one to see it in 3D.</p><p>The words in a mob’s name are its <a href="${link('keywords/')}">keywords</a>, and each tells you what it can do.</p></div>${familySections}` });
  page({
    to: 'bosses/', title: 'Bosses', about: 'Bosses with their own stories, and the largest of each family of mobs.', state: 'work',
    body: `<section class="part"><h1>Bosses</h1><p>These have their own stories. No normal world brings them yet; each page says how far it is.</p>${bossCards}</section>
<section class="part"><h2>The great horrors</h2><p>Each family of mobs ends in two bosses. These are met in the world.</p><div class="cards">${families.flatMap(f => f.forms.filter(x => isBoss(x.tier)).map(x => `<a href="${link(x.to)}" class="card" style="--c:${escape(f.color)}">${picture(x.creature)}<b>${escape(x.name)}</b><span>${escape(f.name)}, ${tierOf(x.tier).name}</span></a>`)).join('')}</div></section>${sizes}`,
  });

  // Weapons, gems and armor

  const gear = gearPages({
    root, texts, facts, problems, warnings, byNumber, bosses, write, keep, veil, repository: options.repository, link, page, found, list, headLine, badge, stage, filmed, ability, creature, picture, viewer, itemTexts: keywordTexts.get('items'),
  });

  // Items

  const it = named('items', new Map([...facts.items].map(([id, i]) => [id, `${i.kind.toLowerCase()} ${i.name}`])));
  if (it) {
    const kinds = [...new Set([...facts.items.values()].map(i => i.kind))];
    const one = ([id, i]) => {
      const s = it.sections.get(id);
      if (!s) return '';
      checkFields(s.fields, ['spoiler'], `${it.file}, "${id}"`, problems);
      const html = `<h3>${escape(i.name)}</h3>${i.quote ? `<p class="soft"><q>${escape(i.quote)}</q></p>` : ''}${blocks(s.text, link)}${gear.more(id)}`;
      if (s.fields.spoiler != null) { secrets.push(i.name); return veil(html, { teaser: s.fields.spoiler || undefined, kind: 'entry' }); }
      found(i.name, `items/#${id}`, i.kind, s.text);
      return `<article class="entry" id="${id}">${html}</article>`;
    };
    page({
      to: 'items/', title: 'Items', about: 'Things to find and to win.', state: 'work',
      body: `<div class="plain"><h1>Items</h1>${headLine('work')}${blocks(it.intro, link)}</div>${kinds.map(k => `<section class="part"><h2>${k === 'Trophy' ? 'Trophies' : `${k}s`}</h2><div class="entries">${[...facts.items].filter(([, i]) => i.kind === k).map(one).join('')}</div></section>`).join('')}`,
    });
  }

  // Mods, free pages and surprises

  const tierTable = () => table(['Tier', 'Chance', 'Health', 'Melee damage', 'Other damage', 'Experience', 'Keywords'], facts.tiers.map(t => [
    t.name, `${number(t.chance_percent)}%`, t.health ? number(t.health) : `× ${number(t.health_multiplier)}`, t.melee_damage ? number(t.melee_damage) : `× ${number(t.damage_multiplier)}`,
    `× ${number(t.other_damage_multiplier)}`, `× ${number(t.xp_multiplier)}`,
    t.keywords ? `${t.keywords}${t.ability_slots ? ` and ${t.ability_slots === 1 ? 'an ability' : `${t.ability_slots} abilities`}` : ''}` : `2 of minibosses, and ${t.normal_keyword_count_weights.map((w, i) => (w ? i : null)).filter(i => i != null).join(', ').replace(/, (\d+)$/, ' or $1')} others`,
  ]));
  const settings = readSettings(root);
  const about = reference(root, settings, {
    link, problems, found, clipBox, repository: options.repository,
    secretBosses: () => new Set(bosses.filter(b => b.secret).map(b => b.id)),
    modName: id => modTexts.get(id)?.head.title || words(id),
  });
  const TABLES = { tiers: tierTable, ...about.blocks };
  /** Puts in what a line such as `{{tiers}}` or `{{diagram roll}}` stands for. */
  const cut = (text, where) => blocks(text, link).replace(/<p>\{\{([a-z]+)(?: (.+?))?\}\}<\/p>/g, (_, n, rest = '') => {
    if (!TABLES[n]) { problems.add(where, `there is no table {{${n}}}. Known: ${Object.keys(TABLES).join(', ')}`); return ''; }
    return TABLES[n](unescape(rest), where);
  });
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
    // On its own page the named issues tell the state, so the finished ones are worth a line too.
    page({
      to: p.to, title, about: plain(p.text).replace(/\{\{.*?\}\}/g, '').slice(0, 200), color: text.head.color, state: p.state, secret,
      body: `<div class="plain"><h1>${escape(title)}</h1>${headLine(p.state)}${cut(p.text, text.file)}</div>${coming(p.open, secret)}`,
    });
    return p;
  }
  const cardOf = p => {
    const html = `<a href="${link(p.to)}" class="card wide"><b>${escape(p.title)}</b><span>${escape(plain(p.text).replace(/\{\{.*?\}\}/g, '').split('. ')[0].replace(/\.?$/, '.'))}</span>${badge(p.state)}</a>`;
    return p.secret ? veil(html, { kind: 'card', teaser: p.teaser || undefined }) : html;
  };
  // Biomes. No pictures or places are told of those there are none of.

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
    const residents = biomeFacts(b);
    if (b.life?.boss) {
      const boss = bosses.find(one => `slop_bosses:${one.id}` === b.life.boss);
      const name = boss?.name || words(b.life.boss);
      residents.push(['Preferred by', boss?.secret ? veil(escape(name)) : [name]]);
    }
    const colors = biomeColors(b).map(([label, c]) => `<li><span class="swatch" style="background:${c}"></span> ${label}</li>`).join('');
    const pictures = Object.entries(VIEWS).map(([view, label]) => {
      const id = `biome/${b.short}/${view}`;
      return clips.has(id) ? clipBox([id], `${b.name}: ${label.toLowerCase()}`, secret, { still: true }) : '';
    }).join('');
    page({
      to: p.to, title: b.name, about: plain(p.text).slice(0, 200), color: text.head.color || b.mood?.fog, state: p.state, secret,
      body: `<div class="plain"><h1>${escape(b.name)}</h1>${headLine(p.state)}${cut(p.text, text.file)}${list(residents)}${colors ? `<ul class="colors">${colors}</ul>` : ''}</div>${pictures ? `<section class="part"><h2>Pictures</h2>${pictures}</section>` : ''}${coming(p.open, secret)}`,
    });
    return [p];
  });
  if (biomePages.length) page({ to: 'biomes/', title: 'Biomes', about: 'The lands of Slop Biomes.', state: 'work', body: `<section class="part"><h1>Biomes</h1><p>The lands that Slop Biomes adds. A rare one is a surprise.</p><div class="cards">${biomePages.map(p => cardOf(p)).join('')}</div></section>` });
  TABLES.plants = () => veil(table(['Plant', 'Where to put it', 'Dye', 'Light'], flowers.map(b => {
    const dye = plantFile('data/slop_blocks/recipe/' + b.id + '.json').result.id;
    return [escape(b.name), { floor: 'On soil', tall: 'On soil with room above', wall: 'On bark', ceiling: 'Hanging' }[b.kind], escape(words(dye.split(':')[1].replace(/_dye$/, ''))), b.light];
  })), { teaser: 'The plants of a rare forest' });
  TABLES.biomes = () => (biomePages.length ? `<p><a href="${link('biomes/')}">All the lands, one by one</a></p>` : '');

  const modTexts = readFolder(texts, 'mods', problems);
  for (const id of modTexts.keys()) if (!facts.mods.includes(id)) problems.add(`wiki/texts/mods/${id}.md`, `there is no folder mods/${id}. Known: ${facts.mods.join(', ')}`);
  const mods = facts.mods.flatMap(id => {
    if (!modTexts.has(id)) { problems.add(`wiki/texts/mods/${id}.md`, `the text about ${id === 'core' ? 'the core' : `the mod in mods/${id}`} is missing. Copy another file of that folder and change it`); return []; }
    return [free('mods', id, modTexts.get(id), x => `mods/${x}/`)];
  });
  const makers = [...readFolder(texts, 'makers', problems)].map(([id, t]) => free('makers', id, t, x => `makers/${x}/`));
  const pages = [...readFolder(texts, 'pages', problems)].map(([id, t]) => free('pages', id, t, x => `${x}/`));
  const card = (to, title, about) => `<a href="${link(to)}" class="card wide"><b>${escape(title)}</b><span>${escape(about)}</span></a>`;
  page({ to: 'mods/', title: 'Mods', about: 'The mods of the project and the core they share.', state: 'work', body: `<section class="part"><h1>Mods</h1><p>One project, several mods for Fabric on Minecraft 1.21.1. Each can be installed by itself.</p><div class="cards">${mods.map(cardOf).join('')}</div><h2>For makers and servers</h2><div class="cards">${card('makers/', 'For makers', 'What data packs and other mods can build on.')}${card('settings/', 'Settings', 'Every setting with its default.')}${card('commands/', 'Commands', 'Every command, and who may use it.')}</div></section>` });

  const files = about.settingsPages(readFolder(texts, 'settings', problems));
  for (const f of files) page({ to: f.to, title: `Settings of ${f.title}`, about: f.about, body: `<div class="plain"><h1>${escape(f.title)}</h1><p class="soft">${f.whose} file <code>config/${f.name}.json</code></p>${blocks(f.about, link)}${f.body}</div>` });
  const listOf = whose => `<div class="cards">${files.filter(f => f.whose === whose).map(f => card(f.to, f.title, `config/${f.name}.json`)).join('')}</div>`;
  page({
    to: 'settings/', title: 'Settings', about: 'Every setting of every mod, with what it does and its default.',
    body: `<section class="part"><h1>Settings</h1><p>Each mod writes its settings into a file in the folder <code>config</code> on the first start, with everything at its default. After a change, <code>/slop reload</code> reads most of them again; the pages say where a restart is needed.</p><h2>For a server or a world</h2>${listOf('The server’s')}<h2>For your own game</h2><p>These change only what you see.</p>${listOf('Each player’s own')}</section>`,
  });
  page({ to: 'commands/', title: 'Commands', about: 'Every command of every mod, and who may use it.', body: `<div class="plain"><h1>Commands</h1><p>In <code>&lt;these&gt;</code> you put something of your own, and what is in <code>[these]</code> can be left out. Operators are those a server has made one, and in a world of your own you, if cheats are on. The Tab key suggests what fits.</p></div>${about.commands(readFolder(texts, 'commands', problems))}` });
  page({
    to: 'makers/', title: 'For makers', about: 'What data packs and other mods can build on.', state: 'work',
    body: `<section class="part"><h1>For makers</h1><p>Most of what these mods do is described in data files, so a data pack can change it or add to it. Mods in Java can use the same parts through Slop Core. Every example here comes out of a file that the project’s own tests load.</p><div class="cards">${makers.map(cardOf).join('')}${card('settings/', 'Settings', 'Every setting with its default.')}${card('commands/', 'Commands', 'Every command, and who may use it.')}</div>${about.blocks.diagram('family', 'the page /makers/')}</section>`,
  });

  // Progress

  const groups = [
    ['work', 'In work', 'Someone is building this now.'], ['ready', 'Next', 'Nothing stands in the way.'], ['waiting', 'Waiting', 'Needs something else first.'],
    ['planned', 'Planned', 'Agreed, but not sorted in yet.'], ['done', 'Done', ''],
  ];
  const AREAS = Object.fromEntries(['core', ...facts.mods.filter(m => m !== 'core'), 'events'].map(m => [`mod:${m}`, m === 'core' ? 'Core' : mods.find(x => x.to === `mods/${m}/`)?.title || words(m)]));
  AREAS['area:wiki'] = 'Wiki';
  const areas = i => i.labels.filter(l => AREAS[l]);
  const plan = issues.filter(i => stateOf(i) !== 'dropped');
  const row = i => {
    const inside = `<a href="https://github.com/${options.repository}/issues/${i.number}">${escape(i.title)}</a> <span class="soft">#${i.number}${areas(i).length ? ` · ${areas(i).map(l => escape(AREAS[l])).join(', ')}` : ''}${i.labels.includes('type:tracking') ? ' · Overview' : ''}</span>`;
    if (spoilers.hides(i)) return veil(inside, { tag: 'li', kind: 'issue' });
    found(i.title, `progress/#i${i.number}`, STATES[stateOf(i)], `Issue #${i.number}`);
    return `<li class="issue" id="i${i.number}" data-areas="${areas(i).map(l => escape(l)).join(' ')}">${inside}</li>`;
  };
  const counts = groups.map(([s, name]) => [s, name, plan.filter(i => stateOf(i) === s)]);
  const bar = `<ul class="bar">${counts.map(([s, name, l]) => (l.length ? `<li class="${s}" style="flex-grow:${l.length}"><a href="${link(`progress/#${s}`)}"><b>${l.length}</b> ${name}</a></li>` : '')).join('')}</ul>`;
  page({
    to: 'progress/', title: 'Progress', about: 'What is done, in work and planned.', state: 'work',
    body: `<div class="plain"><h1>Progress</h1><p>Taken from the project’s issues ${escape(options.issuesFrom)}.</p>${bar}
<label class="filter" hidden>Show <select data-filter><option value="">everything</option>${Object.entries(AREAS).filter(([l]) => plan.some(i => i.labels.includes(l))).map(([l, n]) => `<option value="${escape(l)}">${escape(n)}</option>`).join('')}</select></label></div>
${groups.map(([s, name, about], n) => { const l = counts[n][2].slice().sort((a, b) => b.number - a.number); return l.length ? `<section class="part" id="${s}"><h2>${name} <span class="soft">${l.length}</span></h2>${about ? `<p>${about}</p>` : ''}<ul class="issues">${l.map(row).join('')}</ul></section>` : ''; }).join('')}`,
  });

  // Start, search, surprises, not found

  const secretPages = [...pages, ...mods, ...makers, ...biomePages].filter(p => p.secret);
  page({
    to: 'surprises/', title: 'Surprises', about: 'What is better found out while playing.', state: 'planned',
    body: `<section class="part"><h1>Surprises</h1><p>Some things are better found out while playing. They are here too, for those who want to know now. Nothing on this page is shown before you ask for it.</p><div class="cards">${secretPages.map(cardOf).join('')}${bosses.filter(b => b.secret).map(b => veil(`<a href="${link(b.to)}" class="card" style="--c:${escape(b.color)}">${picture(b.main)}<b>${escape(b.name)}</b></a>`, { kind: 'card' })).join('')}</div></section>`,
  });
  page({ to: 'search/', title: 'Search', about: 'Search the wiki.', index: false, body: `<div class="plain" data-search="${link('search.json')}"><h1>Search</h1><form action="${link('search/')}" role="search" class="big"><input type="search" name="q" aria-label="Search the wiki" autocomplete="off"><button>Search</button></form><p role="status"></p><ol class="results"></ol><noscript><p>Searching needs JavaScript. <a href="${link('mobs/')}">Mobs</a>, <a href="${link('bosses/')}">bosses</a> and <a href="${link('keywords/')}">keywords</a> have lists.</p></noscript></div>` });
  page({ to: '404.html', title: 'Not found', about: 'There is no such page.', index: false, body: `<div class="plain"><h1>Nothing here</h1><p>This page doesn’t exist, or it has moved. Try the <a href="${link('search/')}">search</a> or the <a href="${base}">start</a>.</p></div>` });
  const star = bosses.find(b => b.id === 'morwenna' && !b.secret) || bosses.find(b => !b.secret);
  if (star) {
    const under = star.text.head.under && star.models.find(([n]) => n === star.text.head.under)?.[1];
    const guide = pages.filter(p => !p.secret).sort((a, b) => (b.to === 'start/') - (a.to === 'start/')).map(p => `<a href="${link(p.to)}">${escape(p.title)}</a>`).concat([['keywords', 'Keywords'], ['makers', 'For makers'], ['settings', 'Settings'], ['commands', 'Commands'], ['surprises', 'Surprises']].map(([to, n]) => `<a href="${link(`${to}/`)}">${n}</a>`)).join(' · ');
    page({
      to: '', title: 'Slop wiki', about: 'Mods for Minecraft with mobs that climb through six tiers, great bosses, and weapons that roll. All mobs and bosses in 3D, what they can do, and what is being built.', color: star.color, image: star.main.picture,
      body: `<div class="plain intro"><h1>Slop wiki</h1><p>Mods for Minecraft 1.21.1 with dark mobs in six tiers, great bosses, and gear that rolls. Everything here can be turned in 3D, and is built from the project itself.</p><p>${guide}</p></div>
${viewer(star.name, `<a href="${link(star.to)}">${escape(star.name.split(',')[0])}’s page</a>`, [star.main], { under, level: 2 })}
<section class="part"><h2><a href="${link('progress/')}">Progress</a></h2>${bar}</section>
<section class="part"><h2>Bosses of their own</h2><p>They have their looks and movements. Their fights are being built, and no normal world brings them yet.</p>${bossCards}</section>${familySections}${sizes}`,
    });
  }

  for (const id of clips.keys()) if (!usedClips.has(id)) problems.add(`wiki/clips/${id}.json`, 'no ability belongs to this clip. Its path is <mob or boss>/<ability>.json, <mob>/<tier>/<ability>.json, biome/<biome>/<middle, border, above or night>.json, keywords/<keyword>.json, armor/<trim, lining or bonus of a set>.json or gem/<gem>.json');
  problems.stop();

  search.sort((a, b) => a.t.localeCompare(b.t));
  write('search.json', JSON.stringify(search));
  for (const file of fs.readdirSync(path.join(root, 'wiki/site'), { recursive: true, withFileTypes: true })) {
    if (!file.isFile()) continue;
    const from = path.join(file.parentPath, file.name);
    write(path.relative(path.join(root, 'wiki/site'), from).split(path.sep).join('/'), fs.readFileSync(from));
  }
  check(out, base, secrets, problems);
  problems.stop();
  return { pages: [...written.keys()].filter(f => f.endsWith('.html')).length, warnings: [...new Set(warnings)] };
}

/** Reads the finished site once more: every link leads somewhere, and no surprise can be read. */
function check(out, base, secrets, problems) {
  const files = fs.readdirSync(out, { recursive: true }).map(f => String(f).split(path.sep).join('/'));
  const there = new Set(files), pages = new Map(), wanted = new Set(secrets.filter(Boolean));
  const anchors = file => {
    if (!pages.has(file)) pages.set(file, new Set([...fs.readFileSync(path.join(out, file), 'utf8').matchAll(/ id="([^"]+)"/g)].map(m => m[1])));
    return pages.get(file);
  };
  for (const file of files) {
    if (leaks(file, [...wanted]).length) problems.add(file, 'the name of this file gives a surprise away');
    if (!/\.(html|json|js|css|svg)$/.test(file) || file.startsWith('models/')) continue;
    const text = fs.readFileSync(path.join(out, file), 'utf8');
    for (const s of leaks(text, [...wanted])) problems.add(file, `gives a surprise away: "${s}" can be read without a click. Put it behind "spoiler:", or see wiki/spoilers.json`);
    if (!file.endsWith('.html')) continue;
    const parts = [text, ...[...text.matchAll(/data-veil="([^"]*)"/g)].map(m => Buffer.from(m[1], 'base64').toString('utf8'))];
    for (const m of parts.join('\n').matchAll(/ (?:href|src|poster|action|data-search)="([^"]*)"/g)) {
      const to = m[1];
      if (/^https:\/\//.test(to) || to.startsWith('#')) continue;
      if (!to.startsWith(base)) { problems.add(file, `the link ${to} doesn't start with ${base}`); continue; }
      const [where, anchor] = to.slice(base.length).split('#');
      const target = where === '' || where.endsWith('/') ? `${where}index.html` : where;
      if (!there.has(target)) problems.add(file, `the link ${to} leads nowhere`);
      else if (anchor && !anchors(target).has(anchor)) problems.add(file, `there is no "${anchor}" on the page that ${to} leads to`);
    }
  }
}

export { WikiError };
