// Turns the game's model and animation files into one small file for each creature.
import fs from 'node:fs';
import path from 'node:path';

const round = (n, d = 2) => +(+n).toFixed(d);
const ZERO = [0, 0, 0];

export const readJson = file => JSON.parse(fs.readFileSync(file, 'utf8'));

/** Drops keys that a straight line between their neighbours already gives. */
function thin(keys, tolerance) {
  const keep = new Set([0, keys.length - 1]);
  const go = (a, b) => {
    let worst = 0, at = -1;
    for (let i = a + 1; i < b; i++) {
      const f = (keys[i][0] - keys[a][0]) / (keys[b][0] - keys[a][0] || 1);
      const off = Math.max(...[1, 2, 3].map(k => Math.abs(keys[a][k] + (keys[b][k] - keys[a][k]) * f - keys[i][k])));
      if (off > worst) { worst = off; at = i; }
    }
    if (worst > tolerance) { keep.add(at); go(a, at); go(at, b); }
  };
  go(0, keys.length - 1);
  return keys.filter((_, i) => keep.has(i));
}

// A model with worn states holds the boxes of all of them. Here each state gets bones of its own, so
// that the viewer offers them as forms: as it is met, with everything awake that can wake, and broken.
const WORN = [
  { bones: 'worn_whole_', first: 0, last: 1 }, { bones: 'worn_asleep_', first: 0, last: 0 },
  { bones: 'worn_awake_', first: 1, last: 1 }, { bones: 'worn_broken_', first: 2 },
];

/** Puts the boxes that only one worn state has on bones below their own. See `WornParts` in the mod. */
function splitWorn(bones, wear) {
  const wakes = new Set(wear.instruments.flatMap(i => i.wakes));
  return bones.flatMap(bone => {
    const parts = { '': [] };
    (bone.cubes || []).forEach((cube, i) => {
      const kind = wear.bones[bone.name][i][0] & 7;
      // Awake and broken at once would be a fourth form; the third is told by its holes.
      if (kind === 4) return;
      const form = kind === 5 ? '' : kind === 3 ? 'worn_awake_' : kind ? 'worn_broken_' : wakes.has(bone.name) ? 'worn_asleep_' : 'worn_whole_';
      (parts[form] ??= []).push(cube);
    });
    const { '': always, ...forms } = parts;
    return [{ ...bone, cubes: always }, ...Object.entries(forms).map(([form, cubes]) => ({ name: form + bone.name, parent: bone.name, pivot: bone.pivot, cubes }))];
  });
}

function geometry(file, wearFile) {
  const g = readJson(file)['minecraft:geometry'][0];
  if (fs.existsSync(wearFile)) g.bones = splitWorn(g.bones, readJson(wearFile));
  const named = new Map(g.bones.map(b => [b.name, b])), index = new Map(), sorted = [];
  // A bone comes after its parent.
  const add = b => {
    if (index.has(b.name)) return;
    if (b.parent != null && named.has(b.parent)) add(named.get(b.parent));
    index.set(b.name, sorted.push(b) - 1);
  };
  g.bones.forEach(add);
  const bones = sorted.map(b => ({
    p: index.has(b.parent) ? index.get(b.parent) : -1,
    o: b.pivot || ZERO,
    ...(b.rotation ? { r: b.rotation } : {}),
    c: (b.cubes || []).map(c => [
      ...[...c.origin, ...c.size, c.inflate || 0, ...(c.pivot || ZERO), ...(c.rotation || ZERO)].map(n => round(n, 4)),
      Array.isArray(c.uv)
        ? c.uv
        : ['north', 'east', 'south', 'west', 'up', 'down'].map(k => (c.uv[k] ? [...c.uv[k].uv, ...c.uv[k].uv_size].map(n => round(n, 3)) : 0)),
    ]),
  }));
  return { t: [g.description.texture_width, g.description.texture_height], b: bones, index };
}

function animations(file, index) {
  const out = {};
  for (const [name, a] of Object.entries(readJson(file).animations)) {
    const tracks = {};
    let last = 0;
    for (const [bone, channels] of Object.entries(a.bones || {})) {
      if (!index.has(bone)) continue;
      for (const [channel, keys] of Object.entries(channels)) {
        const id = channel[0], neutral = id === 's' ? 1 : 0;
        const list = Array.isArray(keys) ? [[0, ...keys]] : Object.entries(keys).map(([s, k]) => [+s, ...(k.vector || k)]).sort((x, y) => x[0] - y[0]);
        last = Math.max(last, list[list.length - 1][0]);
        if (list.every(k => k.slice(1).every(x => Math.abs(x - neutral) < 1e-4))) continue;
        const digits = id === 's' ? 3 : 2;
        (tracks[index.get(bone)] ??= {})[id] = thin(list, { r: 0.12, p: 0.02, s: 0.004 }[id]).flatMap(k => [round(k[0], 3), ...k.slice(1).map(n => round(n, digits))]);
      }
    }
    out[name] = { l: a.animation_length ?? last, m: a.loop === true ? 1 : a.loop ? 2 : 0, t: tracks };
  }
  return out;
}

/**
 * Reads a model. Bones go by number in what is published, so `bones` finds the number of a name.
 * @param assets the mod's folder of assets
 */
export function readModel(assets, geo, animation, texture) {
  const key = [assets, geo, animation, texture].join('\n');
  if (!known.has(key)) known.set(key, readFiles(assets, geo, animation, texture));
  return known.get(key);
}
// The tests build the site many times.
const known = new Map();

function readFiles(assets, geo, animation, texture) {
  const { t, b, index } = geometry(path.join(assets, `geo/${geo}.geo.json`), path.join(assets, `wear/${path.basename(geo)}.json`));
  const a = animations(path.join(assets, `animations/${animation}.animation.json`), index);
  const map = path.join(assets, `textures/entity/${texture}.png`), glow = ['_glowmask.png', '_light.png'].map(end => map.replace(/\.png$/, end)).find(f => fs.existsSync(f));
  const model = { t, b, a };
  return { model, bones: index, map, glow: glow || null };
}

const numbers = (bones, names) => names.filter(n => bones.has(n)).map(n => bones.get(n));

/** How a mob of one tier is shown, from its settings file. */
export function tierLook(settings, bones, scale) {
  const look = { scale: round(scale / settings.size, 4) };
  if (settings.strikes) look.strikes = settings.strikes;
  if (settings.warnings) look.warnings = Object.fromEntries(Object.entries(settings.warnings).map(([k, steps]) => [k, steps.map(s => numbers(bones, s))]));
  if (settings.parts) {
    look.parts = Object.fromEntries(Object.entries(settings.parts).map(([k, p]) => [k, { show: numbers(bones, p.show || []), hide: numbers(bones, p.hide || []) }]));
  }
  return look;
}

/** How a boss or a follower is shown, from what its code says. */
export function bossLook(facts, bones) {
  const starting = prefix => [...bones].filter(([name]) => name.startsWith(prefix)).map(([, i]) => i);
  return {
    scale: round(facts.scale, 4),
    stages: [...facts.stages, ...WORN.filter(w => starting(w.bones).length)].map(s => ({ bones: starting(s.bones), first: s.first, ...(s.last == null ? {} : { last: s.last }) })),
    dying: facts.dying,
    // Damage and such, which only a fight shows.
    never: starting('extra_'),
  };
}
