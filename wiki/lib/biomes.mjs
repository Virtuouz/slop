// The biomes of Slop Biomes, put together from their files as the mod does it. See "Sharing parts" in
// mods/biomes/README.md.
import fs from 'node:fs';
import path from 'node:path';
import { words } from './facts.mjs';
import { readJson } from './models.mjs';

const PARTS = ['biome', 'ground', 'shape', 'growth', 'mood', 'life', 'places'];

/** Every file of a kind in the data of all mods, by `namespace:path`. */
function files(root, kind) {
  const found = new Map();
  for (const mod of fs.readdirSync(path.join(root, 'mods')).sort()) {
    const data = path.join(root, 'mods', mod, 'src/main/resources/data');
    if (!fs.existsSync(data)) continue;
    for (const ns of fs.readdirSync(data).sort()) {
      const dir = path.join(data, ns, 'slop_biomes', kind);
      if (!fs.existsSync(dir)) continue;
      for (const file of fs.readdirSync(dir, { recursive: true }).map(String).filter(f => f.endsWith('.json')).sort()) {
        const full = path.join(dir, file);
        found.set(`${ns}:${file.slice(0, -5).split(path.sep).join('/')}`, { file: path.relative(root, full).split(path.sep).join('/'), json: readJson(full) });
      }
    }
  }
  return found;
}

const isObject = v => v !== null && typeof v === 'object' && !Array.isArray(v);

/** Lays `over` on `under`, field by field. `null` takes a field out, and a list replaces a list. */
function merge(under, over) {
  const result = { ...under };
  for (const [key, value] of Object.entries(over)) {
    if (value === null) delete result[key];
    else if (isObject(value)) result[key] = merge(isObject(result[key]) ? result[key] : {}, value);
    else result[key] = value;
  }
  return result;
}

/** A part as a biome names it: an ID, a list of them, or the fields with `base`. */
function resolve(kind, part, under, used, way = []) {
  if (typeof part === 'string') {
    if (way.includes(part)) throw new Error(`${part} is built on itself`);
    const found = kind.get(part);
    if (!found) throw new Error(`there is no file ${part}`);
    used.add(found.file);
    return resolve(kind, found.json, under, used, [...way, part]);
  }
  if (Array.isArray(part)) return part.reduce((result, one) => resolve(kind, one, result, used, way), under);
  const { base, ...own } = part;
  return merge(base === undefined ? under : resolve(kind, base, under, used, way), own);
}

/**
 * All biomes of the mods' data, each with its parts put together. The examples and the tests' biomes
 * aren't among them, as they are in no mod's data.
 * @returns the biomes, sorted by name
 */
export function readBiomes(root, problems) {
  const parts = Object.fromEntries(PARTS.map(p => [p, files(root, p)]));
  if (!parts.biome.size) return [];
  const lang = {};
  for (const mod of fs.readdirSync(path.join(root, 'mods'))) {
    const assets = path.join(root, 'mods', mod, 'src/main/resources/assets');
    for (const ns of fs.existsSync(assets) ? fs.readdirSync(assets) : []) {
      const file = path.join(assets, ns, 'lang/en_us.json');
      if (fs.existsSync(file)) Object.assign(lang, readJson(file));
    }
  }
  const biomes = [...parts.biome].map(([id, { file, json }]) => {
    const [ns, at] = id.split(':'), used = new Set([file]);
    const biome = { id, short: at.replaceAll('/', '-'), name: lang[`biome.${ns}.${at.replaceAll('/', '.')}`], location: {} };
    if (!biome.name) {
      problems.add('language file', `the name biome.${ns}.${at.replaceAll('/', '.')} is missing`);
      biome.name = words(id);
    }
    try {
      for (const kind of PARTS.slice(1)) biome[kind] = json[kind] === undefined ? {} : resolve(parts[kind], json[kind], {}, used);
      // Where it is, is never shared with other biomes.
      biome.location = json.location || {};
    } catch (e) {
      problems.add(file, e.message);
    }
    biome.from = [...used].sort();
    biome.rare = Object.values(biome.location).some(spot => spot.every !== undefined);
    return biome;
  });
  for (const b of biomes) if (biomes.some(o => o !== b && o.short === b.short)) problems.add('wiki/lib/biomes.mjs', `two biomes are called "${b.short}", and each needs a text of its own`);
  return biomes.sort((a, b) => a.name.localeCompare(b.name));
}

const DIMENSIONS = { 'minecraft:overworld': 'Overworld', 'minecraft:the_nether': 'Nether', 'minecraft:the_end': 'End' };
const block = state => words(state.replace(/\[.*/, ''));

/** The names of a block, of blocks with their thickness or of a list of those. */
const blocks = value => [...new Set([value].flat().flatMap(one => (typeof one === 'string' ? [one] : Object.keys(one))).map(block))].join(', ');

/** `#minecraft:is_forest` as `forest biomes`, `minecraft:plains` as `Plains`. */
const land = name => (name.startsWith('#') ? `${words(name.slice(1)).replace(/^(Is|Has Structure) /, '').toLowerCase()} biomes` : words(name));

/** The same complete lists and fallbacks as LifeMaker. */
function lifeFacts(life, dimensions) {
  const rows = [];
  function table(label, mobs, usual) {
    if (!mobs) return rows.push([label, [`As in ${usual}`]]);
    const names = Object.entries(mobs).filter(([, m]) => m && m.weight !== 0).map(([id, m]) => {
      const min = m.group?.min ?? 1, max = m.group?.max ?? 4;
      return `${words(id)} (weight ${m.weight ?? 10}, groups of ${min === max ? min : `${min}–${max}`}${m.limit ? `, limit ${m.limit} per chunk` : ''})`;
    });
    rows.push([label, names.length ? names : ['None']]);
  }
  const nether = 'minecraft:the_nether', end = 'minecraft:the_end';
  if (!dimensions.length || dimensions.some(d => d !== nether && d !== end)) {
    if (life.day || life.night) {
      table('By day', life.day ?? life.mobs, 'plains');
      table('At night', life.night ?? life.mobs, 'plains');
    } else table('Mobs', life.mobs, 'plains');
  }
  if (!dimensions.length || dimensions.includes(nether)) table('In the Nether', life.nether ?? life.mobs, 'Nether wastes');
  if (!dimensions.length || dimensions.includes(end)) table('In the End', life.end ?? life.mobs, 'End highlands');
  if (life.elites != null || life.families) {
    const families = Object.entries(life.families || {}).map(([id, factor]) => `${words(id)} ×${factor} on top`);
    rows.push(['Chance of a tier', [`All eligible mobs ×${life.elites ?? 1}`, ...families]]);
  }
  return rows;
}

/** What the page says of a biome, as pairs of a label and lines. */
export function biomeFacts(b) {
  const out = [];
  for (const [dimension, spot] of Object.entries(b.location)) {
    const names = take => Object.entries(spot.instead_of || {}).filter(([, v]) => v === take).map(([k]) => land(k));
    const amount = spot.every !== undefined
      ? `Rare: about one in every ${spot.every} blocks`
      : `${+(spot.share * 100).toFixed(1)}% of the land it may take`;
    const shares = Object.entries(spot.shares || {}).map(([id, part]) => `, except ${+(part * 100).toFixed(1)}% of ${land(id)}`).join('');
    const from = spot.from_middle?.min ? `, at least ${spot.from_middle.min} blocks from the middle of the world` : '';
    const but = names(false);
    out.push([DIMENSIONS[dimension] || words(dimension), [`${amount}${shares}${from}`, `In place of ${names(true).join(', ')}${but.length ? `, but not ${but.join(', ')}` : ''}`]]);
  }
  const profile = b.shape?.profile || [];
  if (profile.length && b.location['minecraft:overworld']?.every) {
    const heights = profile.map(p => p.height), low = -Math.min(0, ...heights), high = Math.max(0, ...heights);
    const wide = 2 * profile.at(-1).at, long = wide * (b.shape.stretch || 1);
    out.push(['Shape in the normal Overworld', [
      ...(low ? [`Up to ${low} blocks lower than the land around`] : []),
      ...(high ? [`Up to ${high} blocks higher than the land around`] : []),
      `Up to ${wide} blocks across${long > wide ? ` and ${long} long` : ''}, smaller where there is little room`,
    ]]);
  }
  const g = b.ground || {};
  const ground = [['top', 'On top'], ['below', 'Below'], ['cliff', 'On cliffs'], ['under_water', 'Under water']]
    .filter(([k]) => g[k]).map(([k, label]) => `${label}: ${blocks(g[k])}`);
  const patches = Object.keys(g.patches || {});
  if (patches.length) ground.push(`Patches: ${patches.map(block).join(', ')}`);
  if (ground.length) out.push(['Ground', ground]);
  out.push(...lifeFacts(b.life || {}, Object.keys(b.location)));
  const places = b.places || {};
  if (places.chance != null) out.push(['Place chance', [`${+(places.chance * 100).toFixed(2)}% of suitable starts`]]);
  const kinds = Object.entries(places.kinds || {});
  if (kinds.length) {
    const eligible = kinds.filter(([, weight]) => weight > 0).map(([id, weight]) => `${words(id)} (weight ${weight})`);
    out.push(['Allowed places', eligible.length ? eligible : ['None']]);
  }
  const styles = Object.entries(places.styles || {});
  if (styles.length) out.push(['Style weights', styles.map(([id, factor]) => `${words(id)} ×${factor}`)]);
  const mood = b.mood || {};
  if (mood.precipitation === false) out.push(['Weather', ['No rain or snow']]);
  else if (mood.temperature < 0.15) out.push(['Weather', ['It snows']]);
  return out;
}

/** The colors of its sky, fog, water and plants, as far as its files give them. */
export const biomeColors = b => [['sky', 'Sky'], ['fog', 'Fog'], ['water', 'Water'], ['grass', 'Grass'], ['leaves', 'Leaves']]
  .filter(([k]) => /^#[0-9a-f]{6}$/i.test(b.mood?.[k])).map(([k, label]) => [label, b.mood[k]]);
