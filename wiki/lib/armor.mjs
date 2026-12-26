// Our own armor: what its data says, and its models on a plain figure.
import fs from 'node:fs';
import path from 'node:path';
import { readJson } from './models.mjs';
import { readPng, writePng } from './png.mjs';

// The parts a box of these files can hang on, in their order: the pivot, x to the wearer's left.
const PARTS = [['head', 0, 24, 0], ['body', 0, 24, 0], ['right_arm', -5, 22, 0], ['left_arm', 5, 22, 0], ['right_leg', -2, 12, 0], ['left_leg', 2, 12, 0], ['front', 0, 13, -2], ['back', 0, 13, 2]];
// The figure under it: part, corner, size and the row of its color.
const FIGURE = [[0, [-4, 24, -4], [8, 8, 8], 0], [1, [-4, 12, -2], [8, 12, 4], 1], [2, [-8, 12, -2], [4, 12, 4], 1], [3, [4, 12, -2], [4, 12, 4], 1], [4, [-4, 0, -2], [4, 12, 4], 2], [5, [0, 0, -2], [4, 12, 4], 2]];
const COLORS = [[176, 158, 142], [92, 96, 100], [66, 64, 72]];
// Swings of a walk, in degrees: arms against legs. Cloth in front only goes forward, behind only back.
const STEP = { right_arm: 24, left_arm: -24, right_leg: -30, left_leg: 30 };

function animations() {
  const swing = degrees => [0, 0, 0, 0, 0.35, degrees, 0, 0, 0.7, 0, 0, 0, 1.05, -degrees, 0, 0, 1.4, 0, 0, 0];
  const walk = Object.fromEntries(PARTS.flatMap(([name], i) => {
    if (STEP[name]) return [[i, { r: swing(STEP[name]) }]];
    const cloth = { front: -28, back: 28 }[name];
    return cloth ? [[i, { r: [0, 0, 0, 0, 0.35, cloth, 0, 0, 0.7, 0, 0, 0, 1.05, cloth, 0, 0, 1.4, 0, 0, 0] }]] : [];
  }));
  const breathe = { 2: { r: [0, 0, 0, 0, 1.5, 0, 0, 1.5, 3, 0, 0, 0] }, 3: { r: [0, 0, 0, 0, 1.5, 0, 0, -1.5, 3, 0, 0, 0] } };
  return { idle: { l: 3, m: 1, t: breathe }, walk: { l: 1.4, m: 1, t: walk } };
}

/** One form of a shell on a figure, as `readModel` gives a creature. The pictures come as bytes. */
export function readShell(assets, look, form) {
  const file = path.join(assets, `shell_models/${look}_${form}`), { texture: [wide, high], boxes } = readJson(`${file}.json`);
  const b = PARTS.map(([, x, y, z]) => ({ p: -1, o: [x, y, z], c: [] }));
  FIGURE.forEach(([part, at, size, color]) => b[part].c.push([...at, ...size, 0, 0, 0, 0, 0, 0, 0, Array(6).fill([color * 4 + 1, high + 1, 1, 1])]));
  for (const n of boxes) {
    if (n[3] === 2) continue; // For slim arms.
    const [, x, y, z] = PARTS[n[0]], mid = [x + n[5], y - n[6], z + n[7]], half = n.slice(8, 11);
    const [w, h, d, u, v] = n.slice(14, 19);
    const sides = [[u + d, v + d, w, h], [u, v + d, d, h], [u + 2 * d + w, v + d, w, h], [u + d + w, v + d, d, h], [u + d, v, w, d], [u + d + w, v + d, w, -d]];
    // The bits are in the order front, right, left, back, top, bottom.
    const seen = [0, 1, 3, 2, 4, 5].map((bit, i) => (n[19] >> bit & 1 ? sides[i] : 0));
    b[n[0]].c.push([...mid.map((m, i) => +(m - half[i]).toFixed(3)), ...half.map(s => +(s * 2).toFixed(3)), 0, ...mid.map(m => +m.toFixed(3)), n[11], n[12], n[13], seen]);
  }
  const picture = name => {
    const from = readPng(fs.readFileSync(name), name), data = new Uint8Array(wide * (high + 4) * 4);
    data.set(from.data.subarray(0, wide * high * 4));
    return { width: wide, height: high + 4, data };
  };
  const map = picture(path.join(assets, `textures/entity/shell/${look}_${form}.png`)), glow = picture(path.join(assets, `textures/entity/shell/${look}_${form}_glow.png`));
  COLORS.forEach((color, i) => { for (let y = high; y < high + 4; y++) for (let x = i * 4; x < i * 4 + 4; x++) map.data.set([...color, 255], (y * wide + x) * 4); });
  return { model: { t: [wide, high + 4], b, a: animations() }, bones: new Map(PARTS.map(([name], i) => [name, i])), map: writePng(map), glow: writePng(glow) };
}

/** Shells and linings by their data. */
export function readArmor(root, lang) {
  const base = path.join(root, 'mods/armor/src/main/resources'), data = path.join(base, 'data/slop_armor/slop_armor');
  const all = folder => fs.readdirSync(path.join(data, folder)).sort().map(f => ({ id: f.slice(0, -5), ...readJson(path.join(data, folder, f)) }));
  return {
    assets: path.join(base, 'assets/slop_armor'),
    shells: all('shell').map(s => ({ ...s, name: lang[`shell.slop_armor.${s.id}`] || s.id, look: (s.look || s.id).replace(/^.*:/, '') })),
    linings: all('lining').map(l => ({ ...l, name: lang[`lining.slop_armor.${l.id}`] || l.id })),
  };
}
