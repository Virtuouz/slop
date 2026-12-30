// What a text can put between its paragraphs: settings, commands, examples, diagrams and floor plans.
// All of it comes from the project's files. site.mjs hands over what it shares with its own pages.
import fs from 'node:fs';
import path from 'node:path';
import * as draw from './figures.mjs';
import { escape, inline } from './html.mjs';
import { readJson } from './models.mjs';
import { veil } from './spoilers.mjs';
import { checkFields } from './texts.mjs';

const capital = s => s[0].toUpperCase() + s.slice(1);
const words = id => capital(id.replace(/^.*:/, '').replaceAll('_', ' '));
/** Files that the project's own tests load or run. */
const TESTED = /^(core|testbed|mods\/[a-z-]+)\/src\/(gametest|test|main)\//;
const LEVELS = { 0: 'Everyone', 1: 'Moderators', 2: 'Operators', 3: 'Operators, level 3', 4: 'Operators, level 4' };

/** The settings files with their defaults, by name. */
export const readSettings = root => readJson(path.join(root, 'wiki/facts/settings.json'));

/**
 * @param site `link`, `problems`, `found` for the search, `badge`, `clipBox`, `repository`, and
 *   `secretBosses`, a function that gives the IDs of hidden ones
 * @returns the blocks by name: each takes the rest of its line and the text it stands in
 */
export function reference(root, settings, site) {
  const { problems } = site;
  let { link, found } = site;
  const examples = {};
  const places = readJson(path.join(root, 'wiki/facts/places.json'));
  const at = p => path.join(root, p);

  // Lists of texts, each belonging to something the project has

  /** Lines such as "- `roll_cost`: What a roll costs", with "(surprise)" before the colon if it is one. */
  function entries(text) {
    const list = [];
    for (const [i, l] of text.intro.split('\n').entries()) {
      const m = /^- `([^`]+)`( \(surprise\))?: (.+)$/.exec(l);
      if (m) list.push({ key: m[1], secret: !!m[2], text: m[3] });
      else if (/^- /.test(l)) problems.add(text.file, `"${l}" isn't like "- \`name\`: What it does"`);
      else if (/^ +\S/.test(l) && list.length) list.at(-1).text += ` ${l.trim()}`;
      else if (l.trim() && list.length) problems.add(text.file, `"${l}" (${i + 1} lines below the fields) stands between the entries. Put it above them`);
    }
    return list;
  }
  const above = text => text.intro.split(/^- `/m)[0].trim();
  const row = (id, head, about, secret) => {
    const html = `<div class="what">${head}</div><p>${inline(about, link)}</p>`;
    return secret ? veil(html, { kind: 'row' }) : `<div class="row" id="${id}">${html}</div>`;
  };
  const anchor = key => key.replaceAll('**', 'all').replaceAll('*', 'each').replace(/[^a-z0-9]+/gi, '-').replace(/^-|-$/g, '');

  // Settings

  const leaves = (o, before = []) => Object.entries(o).flatMap(([k, v]) => (v && typeof v === 'object' && !Array.isArray(v) && Object.keys(v).length ? leaves(v, [...before, k]) : [[[...before, k], v]]));
  /** `*` is any one name, `**` at the end everything below. Gives what the stars stand for, or null. */
  function match(pattern, keys) {
    const parts = pattern.split('.'), stars = [];
    for (const [i, p] of parts.entries()) {
      if (p === '**') return [...stars, keys.slice(i).join('.')];
      if (keys[i] == null || (p !== '*' && p !== keys[i])) return null;
      if (p === '*') stars.push(keys[i]);
    }
    return parts.length === keys.length ? stars : null;
  }
  function value(v) {
    if (Array.isArray(v)) return v.length === 0 ? 'none' : v.length <= 6 && v.every(x => typeof x !== 'object') ? v.join(', ') : `${v.length} entries`;
    if (v && typeof v === 'object') return 'none';
    return typeof v === 'number' ? String(+v.toFixed(3)) : v === '' ? 'empty' : String(v);
  }
  function defaults(pattern, hits) {
    if (pattern.endsWith('**') || hits.length > 8) return hits.length === 1 ? value(hits[0].value) : hits.every(h => value(h.value) === value(hits[0].value)) ? value(hits[0].value) : `${hits.length} values`;
    const all = hits.map(h => value(h.value));
    if (all.every(v => v === all[0])) return all[0];
    return hits.map((h, i) => `${words(h.stars.join(' '))} ${all[i]}`).join(' · ');
  }
  function settingsOf(name, text) {
    const mine = entries(text), hidden = site.secretBosses(), hits = new Map(mine.map(e => [e, []]));
    for (const [keys, v] of leaves(settings[name])) {
      const e = mine.find(x => match(x.key, keys));
      if (!e) problems.add(text.file, `the text for the setting ${keys.join('.')} is missing. Add a line "- \`${keys.join('.')}\`: What it does", or one with * for several alike`);
      // A hidden boss isn't named in the values either.
      else if (!keys.some(k => hidden.has(k))) hits.get(e).push({ stars: match(e.key, keys), value: v });
    }
    return mine.map(e => {
      const known = leaves(settings[name]).some(([keys]) => match(e.key, keys));
      if (!known) { problems.add(text.file, `there is no setting "${e.key}" in config/${name}.json (any more). Correct or remove its line`); return ''; }
      const secret = e.secret || e.key.split('.').some(k => hidden.has(k));
      if (!secret && !hits.get(e).length && [...hidden].length === 0) { problems.add(text.file, `the line "${e.key}" is never used, as lines above it already cover it`); return ''; }
      const shown = e.key.replaceAll('**', '…').replaceAll('*', '<any>'), id = anchor(e.key);
      const first = e.key.includes('.') ? e.key.split('.')[0] : '';
      return { ...e, id, secret, shown, group: first, defaults: hits.get(e), display: defaults(e.key, hits.get(e)) };
    }).filter(Boolean);
  }
  function rows({ name, entries }) {
    let group = null;
    const html = entries.map(({ id, secret, shown, group: first, display, ...e }) => {
      if (!secret) found(shown, `settings/${address(name)}/#${id}`, 'Setting', e.text);
      const heading = !secret && first && first !== group ? `<h2>${escape(words(first))}</h2>` : '';
      if (!secret) group = first;
      return heading + row(id, `<code>${escape(shown)}</code> <span class="soft">${escape(display)}</span>`, e.text, secret);
    });
    return `<div class="rows">${html.join('')}</div>`;
  }
  const address = name => name.replace(/^slop_/, '').replaceAll('_', '-');
  /** Checks that every settings file has its texts, and gives them in order. */
  function settingsPages(texts) {
    for (const [name, text] of texts) {
      checkFields(text.head, ['title', 'for'], text.file, problems);
      if (!settings[name]) problems.add(text.file, `there is no config/${name}.json. Known: ${Object.keys(settings).join(', ')}`);
      if (!text.head.title) problems.add(text.file, 'the line "title: …" at the top is missing');
      if (!['server', 'player'].includes(text.head.for)) problems.add(text.file, 'needs "for: server" or "for: player", whose file it is');
    }
    return Object.keys(settings).sort().flatMap(name => {
      const text = texts.get(name);
      if (!text) { problems.add(`wiki/texts/settings/${name}.md`, `the texts for config/${name}.json are missing. Copy another file of that folder and change it`); return []; }
      return [{ name, to: `settings/${address(name)}/`, title: text.head.title || name, whose: text.head.for === 'player' ? 'Each player’s own' : 'The server’s', about: above(text), entries: settingsOf(name, text) }];
    });
  }

  // Commands

  /** The commands of a tree by their fixed words, each with the ways to write it. */
  function commandsOf(tree) {
    const all = new Map();
    const walk = (node, keys, way, optional) => {
      const mine = node.argument ? keys : [...keys, node.name];
      const now = [...way, node.argument ? `<${node.name}>` : node.name];
      let ran = null;
      if (node.runs) {
        const key = mine.join(' ');
        if (!all.has(key)) all.set(key, { level: node.level, ways: [] });
        const ways = all.get(key).ways;
        // "place <poi>" and "place <poi> <seed>" are one: "place <poi> [seed]".
        if (optional && node.argument) ways.splice(ways.indexOf(optional), 1);
        ran = node.argument && optional ? `${optional} [${node.name}]` : now.join(' ');
        ways.push(ran);
        if (node.argument && optional) now.splice(0, now.length, ran);
      }
      const last = node.then.filter(n => !n.argument).length || node.then.length > 1 ? null : ran;
      for (const n of node.then) walk(n, mine, now, n.argument ? last : null);
    };
    walk(tree, [], [], null);
    return all;
  }
  const trees = () => readJson(at('wiki/facts/commands.json'));
  function commands(texts) {
    const known = trees();
    for (const [root_, text] of texts) if (!known.some(t => t.name === root_)) problems.add(text.file, `there is no command /${root_}. Known: ${known.map(t => t.name).join(', ')}`);
    return known.map(tree => {
      const text = texts.get(tree.name);
      if (!text) { problems.add(`wiki/texts/commands/${tree.name}.md`, `the texts for the command /${tree.name} are missing. Copy another file of that folder and change it`); return ''; }
      checkFields(text.head, ['title'], text.file, problems);
      const all = commandsOf(tree), mine = entries(text), hidden = site.secretBosses();
      for (const key of all.keys()) if (!mine.some(e => e.key === key)) problems.add(text.file, `the text for the command /${key} is missing. Add a line "- \`${key}\`: What it does"`);
      return { name: tree.name, title: text.head.title || tree.name, about: above(text), entries: mine.map(e => {
        const c = all.get(e.key);
        if (!c) { problems.add(text.file, `there is no command "/${e.key}" (any more). Correct or remove its line`); return ''; }
        const id = anchor(e.key), secret = e.secret || e.key.split(' ').some(k => hidden.has(k));
        return { ...e, ...c, id, secret, permission: LEVELS[c.level] || 'Only the game itself' };
      }).filter(Boolean) };
    }).filter(Boolean);
  }
  function commandHtml(groups) {
    return groups.map(tree => {
      return `<section class="part" id="${tree.name}"><h2>${escape(tree.title)}</h2>${tree.about ? `<p>${inline(tree.about, link)}</p>` : ''}<div class="rows">${tree.entries.map(e => {
        const { id, secret } = e, c = e;
        if (!secret) found(`/${e.key}`, `commands/#${id}`, 'Command', e.text);
        return row(id, `${c.ways.map(w => `<code>/${escape(w)}</code>`).join(' ')} <b class="who-may l${c.level}">${LEVELS[c.level] || 'Only the game itself'}</b>`, e.text, secret);
      }).join('')}</div></section>`;
    }).join('');
  }

  // Examples

  /** The statement that begins on the line with these words. */
  function statement(source, start, where, file) {
    const all = source.split('\n'), first = all.findIndex(l => l.includes(start));
    if (first < 0) { problems.add(where, `${file} has no line with "${start}" any more`); return ''; }
    if (all.filter(l => l.includes(start)).length > 1) problems.add(where, `${file} has several lines with "${start}". Give more of the line`);
    let depth = 0, last = first;
    for (; last < all.length; last++) {
      const bare = all[last].replace(/"(?:\\.|[^"\\])*"/g, '');
      for (const c of bare) { if ('({['.includes(c)) depth++; else if (')}]'.includes(c)) depth--; }
      if (depth <= 0 && /[;}]\s*$/.test(bare)) break;
    }
    const part = all.slice(first, last + 1), indent = Math.min(...part.filter(l => l.trim()).map(l => l.length - l.trimStart().length));
    return part.map(l => l.slice(indent)).join('\n');
  }
  function example(rest, where) {
    const [, file, key, start] = /^([^\s#]+)(?:#(\w+))?(?: from (.+))?$/.exec(rest) || [];
    if (!file || !TESTED.test(file) || file.includes('..')) { problems.add(where, `an example comes out of a file that the project's tests load, but not "${rest}"`); return ''; }
    if (!fs.existsSync(at(file))) { problems.add(where, `the example ${file} doesn't exist (any more)`); return ''; }
    const source = fs.readFileSync(at(file), 'utf8').trim();
    const part = key && JSON.parse(source)[key];
    if (key && part === undefined) problems.add(where, `${file} has no "${key}" any more`);
    const code = start ? statement(source, start, where, file) : key ? `"${key}": ${JSON.stringify(part, null, 2)}` : file.endsWith('.json') && !source.includes('\n') ? JSON.stringify(JSON.parse(source), null, 2) : source;
    examples[rest] = code;
    // Only the end of the path: the rest is where Java wants its files.
    const name = file.split('/').slice(-3).join('/');
    return `<figure class="example"><pre tabindex="0"><code>${escape(code)}</code></pre><figcaption>${/\/src\/main\//.test(file) ? 'The game’s own file, which its tests load' : 'Taken from the project’s tests'}: <a href="https://github.com/${site.repository}/blob/main/${escape(file)}">${escape(name)}</a></figcaption></figure>`;
  }

  // Diagrams

  const figure = (svg, words = '') => `<figure class="fig">${svg}${words ? `<figcaption>${inline(words, link)}</figcaption>` : ''}</figure>`;
  const combat = settings.slop_combat, MOVES = 'mods/combat/src/main/resources/data/slop_combat/slop_combat/moveset';
  const moveset = name => ({ name: words(name), ...readJson(at(`${MOVES}/${name}.json`)) });
  const DIAGRAMS = {
    roll: () => figure(draw.roll(combat)),
    stamina: () => figure(draw.stamina(combat)),
    block: () => figure(draw.block(moveset('sword').block.angle, combat.block.shield_angle)),
    swings: () => figure(draw.swings(fs.readdirSync(at(MOVES)).sort().map(f => moveset(f.replace('.json', ''))).filter(m => !m.moves)), 'Drawn from the game’s own files, all at one scale. The dot is you, looking up the page.'),
    stagger: () => figure(draw.stagger(combat.stagger.vanilla_bar, [['First light, sword', moveset('sword').light[0].stagger], ['Last light, sword', moveset('sword').light.at(-1).stagger], ['Heavy attack, sword', moveset('sword').heavy.stagger], ['Heavy attack, hammer', moveset('hammer').heavy.stagger], ['Perfect block', combat.block.perfect_stagger]])),
    jobs: () => figure(draw.jobs()),
    shapes: () => figure(draw.shapes()),
    family: () => {
      const mods = fs.readdirSync(at('mods')).filter(m => fs.existsSync(at(`mods/${m}/build.gradle`))).sort();
      const alone = m => /^standalone\s*=/m.test(fs.readFileSync(at(`mods/${m}/gradle.properties`), 'utf8'));
      const name = m => site.modName(m);
      return figure(draw.family(mods.filter(m => !alone(m)).map(name), mods.filter(alone).map(name)));
    },
    memory: () => figure(draw.flow([
      ['A mod sends a signal', '“This boss died, and these players took part.”'], ['A data file names the fact', 'It says what is worth remembering, and under which name.'],
      [['The world’s record', 'What has happened, and how often.'], ['Each player’s', 'What they took part in.']], ['A gate asks', 'It is open once its conditions hold.', 'strong'],
      [['A boss', 'may come.'], ['A place', 'fills its slot.'], ['An event', 'Planned.', 'faint']],
    ])),
    slots: () => figure(draw.flow([
      ['A player comes near', 'The place has kept room for a boss, and knows its name.'], ['It asks who has this boss', 'Any mod can answer. Neither needs the other.'],
      [['Filled', 'The boss is there. Never asked again.', 'strong'], ['Not now', 'Guards stand there. Asked again later.'], ['Declined', 'Guards are all there will be.']],
    ])),
    gear: () => figure(draw.flow([
      ['A piece rolls once', 'When it is found, bought or made.'], [['Rarity', 'How many effects and gem sockets.'], ['Tier', 'How strong all of it may be.']],
      ['An effect waits for its trigger', 'Such as a hit, a kill, a landing or a sprint.', 'strong'], ['It checks its conditions', 'Such as a target that can bleed. There may be none.'], ['It acts', 'It harms, slows, heals, shoves or leaves a trail.'],
    ])),
    planner: () => figure(draw.flow([
      ['1. Theme', 'What it is built of, and what happened to it.'], ['2. Map', 'Which spots there are, the way to the goal, branches and loops. No walls yet.'], ['3. Rooms', 'Every spot gets a room whose rules hold there.', 'strong'],
      ['4. Layout', 'Floors, stairs, walls and doors.'], ['5. Furniture', 'Pieces, chests and mobs, never in the way.'], ['6. The walk', 'A simulated player has to reach every room. Else it is planned again.', 'strong'],
      ['7. History', 'Apply the damage and walk the house again. Rubble must leave a way through.'],
    ])),
    events: () => figure(draw.flow([
      ['The director', 'Draws dates in played time and keeps events apart.', 'strong'], ['An event may start', 'Checks facts, moon, weather, place and players.'],
      [['Phases', 'Waves and scenes, one after another.'], ['Late players', 'See the current phase.']], ['The end', 'An optional reward for everyone who took part.'], ['The world remembers', 'So that something else can follow from it.', 'box'],
    ])),
    workbench: () => figure(draw.flow([
      [['Weapon bench', 'From Slop Weapons.'], ['Armor bench', 'From Slop Armor.']], ['The shared part', 'The slots, the screen with its preview, the rules for gems and all checks.', 'strong'],
      [['Weapon tabs', 'Blades, handles, gems.'], ['Armor tab', 'Gems.'], ['Your tab', 'Whatever your mod changes.', 'faint']],
    ])),
  };
  const SCENE = {
    title: s => `Title “${s.title}”${s.subtitle ? `, below it “${s.subtitle}”` : ''}`, shake: () => 'The view shakes', sound: s => `Sound: ${words(s.sound.replace(/.*\./, ''))}`, place_entity: s => `${words(s.entity)} appears, called “${s.name}”`,
    animation: s => `“${s.target}” plays “${s.animation}”`, wait: s => `Waits for a player within ${s.until.radius} blocks, at most ${s.limit} s`,
  };

  // Generated places

  function place(name, where) {
    const all = places, p = all.find(x => x.name === name);
    if (!p) { problems.add(where, `there is no place "${name}". Known: ${all.map(x => x.name).join(', ')}`); return ''; }
    const floors = [...new Set(p.rooms.map(r => r.floor))].sort((a, b) => b - a), marks = new Set(p.ways.map(w => w.mark));
    const rooms = [...p.rooms].sort((a, b) => a.spot - b.spot), goal = p.route.at(-1);
    const LEGEND = { locked: 'locked', secret: 'hidden', shortcut: 'opens from the inside' };
    const role = r => (r.steps === 0 ? 'the way in' : r.spot === goal ? 'the goal' : draw.ZONES[r.zone]);
    return `<div class="place"><p class="line"><b class="old">Example</b> A test recipe called “${escape(name)}”, seed ${p.seed}. The mod ships no places yet.</p>
<div class="floors" style="--most:${floors.length}">${floors.map(f => draw.floorPlan(p, f)).join('')}</div>
<div class="twice"><div><h4>Its rooms</h4><ol class="legend">${rooms.map(r => `<li value="${r.spot + 1}"><i class="z-${r.zone}"></i>${escape(words(r.room))} <span class="soft">${role(r)}</span></li>`).join('')}</ol>
<p class="keys"><span><i class="in"></i>way in</span><span><i class="door open"></i>door</span>${Object.entries(LEGEND).filter(([m]) => marks.has(m)).map(([m, w]) => `<span><i class="door ${m}"></i>${w}</span>`).join('')}<span><i class="stairs"></i>stairs</span></p></div>
<figure class="fig"><h4>How they hang together</h4>${draw.roomMap(p)}<figcaption>From the way in at the top. The thick line is the main route.</figcaption></figure></div>
<details><summary>Why is each room where it is?</summary><p>The engine’s own answers, as <code>/slop_poi explain</code> gives them. It counts from 0, so its spot 3 is number 4 here.</p>${rooms.map(r => `<h4>${r.spot + 1}. ${escape(words(r.room))}</h4><ul>${r.why.map(w => `<li>${escape(w.trim().replaceAll('samples:', ''))}</li>`).join('')}</ul>`).join('')}</details></div>`;
  }

  const blocks = {
      example,
      place,
      diagram: (name, where) => {
        if (!DIAGRAMS[name]) { problems.add(where, `there is no diagram "${name}". Known: ${Object.keys(DIAGRAMS).join(', ')}`); return ''; }
        return DIAGRAMS[name]();
      },
      /** A scene's file as a timeline. */
      scene: (file, where) => {
        if (!TESTED.test(file) || !fs.existsSync(at(file))) { problems.add(where, `the scene ${file} doesn't exist (any more)`); return ''; }
        return figure(draw.scene(readJson(at(file)).steps, s => { const kind = s.type.replace(/^.*:/, ''); return (SCENE[kind] || (() => words(kind)))(s); }), 'Drawn from the file below.');
      },
      /** `bars KB | 10 players: 192 98 | 30 players: 332 118`, before and after, or `bars ms, one, other | …`. */
      bars: (rest, where) => {
        const [first, ...rows] = rest.split('|').map(s => s.trim()), [unit, ...names] = first.split(',').map(s => s.trim()), read = rows.map(r => /^(.+): ([\d. ]+)$/.exec(r));
        if (!rows.length || read.includes(null)) { problems.add(where, `"{{bars ${rest}}}" isn't like "{{bars KB | 10 players: 192 98}}"`); return ''; }
        return figure(draw.bars(unit, names.length === 2 ? names : ['before', 'after'], read.map(m => ({ name: m[1], values: m[2].split(' ').map(Number) }))));
      },
      /** `clip combat/roll A roll`: the clip, or the place where it will be. */
      clip: rest => { const [, id, name] = /^(\S+) (.+)$/.exec(rest) || [null, rest, rest]; return `<div class="film"><p>${escape(name)}</p>${site.clipBox([id], name)}</div>`; },
  };
  return {
    settingsPages, commands, places, examples, blocks,
    validate(tag, arg, where) {
      if (!Object.hasOwn(blocks, tag)) problems.add(where, `there is no table {{${tag}}}. Known: ${Object.keys(blocks).join(', ')}`);
      else blocks[tag](arg, where);
    },
    render(helpers) {
      ({ link, found } = helpers);
      site.clipBox = helpers.clipBox;
      return { rows, commands: commandHtml, blocks };
    },
  };
}
