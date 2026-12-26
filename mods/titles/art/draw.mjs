// Draws the letters and the look "Iron and Thorn", and writes the styles that use them:
//
//   node mods/titles/art/draw.mjs
//
// The styles in resources/assets/slop_titles/titles/style/iron come from here. Cards, triggers and
// bars are written by hand. Other mods' art scripts draw with lib.mjs too.
import path from 'node:path';
import url from 'node:url';
import { Layer, bounds, face, rnd, save, saveJson, sheet } from './lib.mjs';

const root = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources');
const I = { o: '#0a090c', d: '#24232a', m: '#4a4852', l: '#75727c', h: '#a19da3', r: '#5e3a28' };
const T = { d: '#2a1a18', m: '#4b302a', l: '#74503f', t: '#c2b194' };
const cold = [I.h, I.l, I.m, I.d];
const pale = ['#f1ead2', '#d3c8a4', '#a89a74', '#6d6248'];

// ---- letters: "iron" is cut and spurred, "roman" has round bowls and flat serifs ----
const strokes = (H) => (H > 20 ? 5 : H > 13 ? 3 : 2);
for (const H of [28, 26, 20, 16, 14, 10]) {
  const { sheet: s, json } = face(H, { iron: true, s: strokes(H), gap: H > 20 ? 5 : H > 13 ? 4 : 3 });
  save(root, `slop_titles:textures/titles/font/iron_${H}.png`, s);
  saveJson(root, `slop_titles:font/iron_${H}`, { texture: `slop_titles:textures/titles/font/iron_${H}.png`, ...json });
}
for (const H of [28, 20, 15, 11]) {
  const { sheet: s, json } = face(H, { gap: H > 20 ? 6 : Math.round(H / 5) + (H > 11 ? 1 : 2) });
  save(root, `slop_titles:textures/titles/font/roman_${H}.png`, s);
  saveJson(root, `slop_titles:font/roman_${H}`, { texture: `slop_titles:textures/titles/font/roman_${H}.png`, ...json });
}

// ---- the iron plate ----
const thorn = (g, x, y, dx, dy, thick) => { g.line(x, y, x + dx, y + dy, T.l); if (thick) g.line(x + 1, y, x + dx, y + dy, T.m); g.set(x + dx, y + dy, T.t); };
const REACH = 13, TILE = 45, HIGH = 8;
/**
 * The frame, drawn small enough to be cut into corners and repeating edges. Grade 2 has pointed
 * corners, 3 thorns on them, 4 a vine along the edges. `grow` is how far the thorns have grown.
 */
function plate(g, x, y, w, h, grade, corner, grow = 1) {
  g.group((l) => {
    l.line(x, y, x + w - 1, y, I.l); l.line(x, y, x, y + h - 1, I.l); l.line(x + 1, y + 1, x + w - 2, y + 1, I.m); l.line(x + 1, y + 1, x + 1, y + h - 2, I.m);
    l.line(x, y + h - 1, x + w - 1, y + h - 1, I.m); l.line(x + w - 1, y + 1, x + w - 1, y + h - 1, I.m); l.line(x + 1, y + h - 2, x + w - 2, y + h - 2, I.d); l.line(x + w - 2, y + 2, x + w - 2, y + h - 2, I.d);
    const r = rnd(w * 7 + h); for (let i = 0; i < w / 9; i++) { const X = x + 8 + r() * (w - 16) | 0; l.set(X, y + (r() < .5 ? 0 : h - 1), I.r); if (r() < .4) l.set(X + 1, y + 1, I.r); }
    for (const sx of [0, 1]) for (const sy of [0, 1]) {
      const X = sx ? x + w - 1 : x, Y = sy ? y + h - 1 : y, u = sx ? -1 : 1, v = sy ? -1 : 1, n = 6 + grade * 3;
      for (let i = 0; i < n; i++) for (let j = -1; j < 3; j++) { const c = j < 0 ? I.h : j < 2 ? I.m : I.d; if (i < n - 1 || j === 0) { l.set(X + u * i, Y + v * j, sy && j < 0 ? I.m : c); if (i < corner - 2) l.set(X + u * j, Y + v * i, sx && j < 0 ? I.m : c); } }
      if (grade > 1) { l.rect(X + u - 3, Y + v - 3, 7, 7, I.m); l.line(X + u - 3, Y + v - 3, X + u + 3, Y + v - 3, I.h); l.line(X + u - 3, Y + v - 3, X + u - 3, Y + v + 3, I.l); l.line(X + u + 3, Y + v - 2, X + u + 3, Y + v + 3, I.d); }
      if (grade > 2 && grow > 0) { const k = grow; thorn(l, X - u * 2, Y - v * 2, -u * Math.round(6 * k), -v * Math.round(4 * k), 1); if (v < 0 || grade > 3) thorn(l, X + u * 5, Y - v * 2, u * 2, -v * Math.round(5 * k)); if (h > 24) thorn(l, X - u * 2, Y + v * 6, -u * Math.round(5 * k), v * 2); }
    }
    if (grade > 3 && grow > 0) {
      const span = w / 2 - 14, up = (q) => Math.round(1.7 * Math.sin(q * 2 * Math.PI / 15));
      for (const s of [-1, 1]) for (let i = 0; i < span; i++) {
        const X = s < 0 ? x + 14 + i : x + w - 15 - i, a = up(i), b = up(i + 5);
        l.set(X, y - 1 + a, T.m); l.set(X, y - 2 + a, T.l); l.set(X, y + h + b, T.m); l.set(X, y + h - 1 + b, T.l);
        const k = (n) => Math.round(n * grow);
        if (i % 15 === 4) thorn(l, X, y - 2 + a, s * -2, -k(5)); if (i % 15 === 11) thorn(l, X, y - 2 + a, s * 2, -k(4)); if (i % 15 === 8) thorn(l, X, y + 1, s, k(3)); if (i % 15 === 6) thorn(l, X, y + h + b, s * -2, k(5));
      }
    }
  }, I.o);
  if (grade > 1) for (const X of [x + 1, x + w - 2]) for (const Y of [y + 1, y + h - 2]) { g.rect(X - 1, Y - 1, 3, 3, I.o); g.set(X, Y, I.h); }
}
function frame(name, grade, corner, stages) {
  const w = 2 * corner + 2 * TILE, h = 2 * corner + HIGH, W = w / 2 + corner + REACH * 2, H = h + REACH * 2;
  const frames = stages.map((grow) => {
    const l = new Layer(w + REACH * 2, H); plate(l, REACH, REACH, w, h, grade, corner, grow);
    // One tile between the corners is enough. The game mirrors it on the right half.
    const o = new Layer(2 * (corner + REACH) + TILE, H); const cut = corner + REACH;
    for (let y = 0; y < H; y++) for (let x = 0; x < o.w; x++) { const X = x < cut + TILE ? x : x + TILE, a = (y * l.w + X) * 4; o.d.set(l.d.subarray(a, a + 4), (y * o.w + x) * 4); }
    return o;
  });
  const box = [0, 0, frames[0].w, H];
  save(root, `slop_titles:textures/titles/iron/${name}.png`, sheet(frames, box));
  const cut = corner + REACH;
  return { texture: `slop_titles:textures/titles/iron/${name}.png`, width: box[2], height: H, slice: [cut, cut, cut, cut], reach: [REACH, REACH, REACH, REACH], ...(stages.length > 1 ? { intro_frames: stages.length - 1, frame_ticks: 3 } : {}) };
}
const frames = { plate: frame('plate', 2, 13, [1]), card: frame('card', 3, 20, [0, .35, .7, 1]), boss: frame('boss', 4, 20, [0, .2, .45, .75, 1]) };

const chain = new Layer(5, 8); chain.group((l) => { l.line(2, 0, 2, 2, I.l); l.stamp(1, 3, ['.h.', 'l.m', 'l.m', 'l.d', '.m.'], I); }, I.o);
save(root, 'slop_titles:textures/titles/iron/chain.png', chain);
const hang = { texture: 'slop_titles:textures/titles/iron/chain.png', width: 5, height: 8, spread: .36 };

// ---- crests: one stone in the color of the place ----
const tones = {
  plain: { stone: ['#3c3a2c', '#8a8460', '#e0d8a8'], ink: pale },
  forest: { stone: ['#1e3a20', '#3f7a3a', '#8fd06a'], ink: pale },
  frost: { stone: ['#1f3f5c', '#4f9cc4', '#d2f4ff'], ink: ['#ffffff', '#cfe2ea', '#93b2c4', '#566f82'] },
  water: { stone: ['#123a3c', '#2f8a84', '#9ce8d6'], ink: ['#f0f4e6', '#c4d8cc', '#8caca4', '#4e7070'] },
  sand: { stone: ['#5c3a14', '#c88a34', '#ffe0a0'], ink: ['#fff4d8', '#ead09a', '#bc9258', '#7c5630'] },
  deep: { stone: ['#0c2430', '#1c6474', '#5ce0e0'], ink: ['#dce4e6', '#a8b8bc', '#74868c', '#465258'] },
  ember: { stone: ['#5c140c', '#e0521e', '#ffe9b0'], ink: ['#ffeeda', '#ecbc94', '#b87850', '#74402c'] },
  end: { stone: ['#3c1450', '#a03cc0', '#f0b0ff'], ink: ['#f4ecd8', '#d8cca8', '#a898a0', '#685870'] },
  blood: { stone: ['#4c0c10', '#b4242a', '#ff9080'], ink: ['#fff0dc', '#e8c8a4', '#b48870', '#744840'] },
  ash: { stone: ['#1c1a20', '#5c5864', '#d8d4e0'], ink: ['#ffffff', '#d4d0d0', '#98949c', '#5c5862'] },
};
function crest(tone, big) {
  const g = new Layer(60, 30), cx = 30, y = 14, r = big ? 5 : 2, [d, m, h] = tones[tone].stone;
  g.group((l) => {
    for (const s of [-1, 1]) { l.line(cx, y, cx + s * 17, y, I.l); l.line(cx, y + 1, cx + s * 15, y + 1, I.m); if (big) { thorn(l, cx + s * 8, y, s, -5, 1); thorn(l, cx + s * 13, y, s * 2, -3); } }
    for (let j = -r - 1; j <= r + 1; j++) for (let i = -r - 1; i <= r + 1; i++) { const k = Math.abs(i) + Math.abs(j); if (k <= r + 1) l.set(cx + i, y + j, k > r ? (j < 0 ? I.h : I.m) : i + j < -1 ? h : i + j < 2 ? m : d); }
  }, I.o);
  const box = bounds([g]), name = `slop_titles:textures/titles/iron/crest_${tone}${big ? '' : '_small'}.png`;
  save(root, name, sheet([g], box));
  return { texture: name, width: box[2], height: box[3], x: box[0] - cx, y: box[1] - y };
}

const style = (name, json) => saveJson(root, `slop_titles:style/iron/${name}`, json);
const fonts = (...sizes) => sizes.map((H) => `slop_titles:iron_${H}`);
const base = {
  frame: frames.card, fill: ['#ed0c0a0f', '#ed17141a'], hang, padding: [20, 8, 6], min_width: 60, top: 28, seconds: 4.5,
  name: { fonts: fonts(26, 20, 14), ink: pale, cold, rim: I.o }, light: [12, 10],
  line: { ink: pale[1], rim: I.o, divider: I.m, divider_mark: T.t, gap: 8 },
  enter: { how: 'drop', ticks: 12 }, leave: { how: 'rise', ticks: 10 }, sounds: {},
};
style('card', { card: { ...base, pieces: [crest('plain', true)] } });
style('plate', { parent: 'slop_titles:iron/card', card: { frame: frames.plate, padding: [14, 8, 6], top: 20, seconds: 2.8, name: { fonts: fonts(14, 10) }, light: [7, 6], enter: { how: 'drop', ticks: 8 }, leave: { how: 'rise', ticks: 8 }, pieces: [crest('plain', false)] } });
for (const [tone, { stone, ink }] of Object.entries(tones)) {
  const line = { ink: ink[1], divider_mark: stone[2] };
  if (tone !== 'plain') {
    style(`${tone}_card`, { parent: 'slop_titles:iron/card', card: { name: { ink }, line, pieces: [crest(tone, true)] } });
    style(`${tone}_plate`, { parent: 'slop_titles:iron/plate', card: { name: { ink }, line, pieces: [crest(tone, false)] } });
  }
}
style('place', { parent: 'slop_titles:iron/water_card', card: { name: { fonts: fonts(20, 16, 14) } } });

// ---- bars ----
const fills = {
  blood: ['#f07858', '#b42a24', '#6c1418'], dragon: ['#e09cf4', '#9440b8', '#541c70'], ash: ['#f0ece4', '#a09a98', '#5c5860'],
  ember: ['#ffb45a', '#dc4a1c', '#94240f'], star: ['#c08cf4', '#8446cc', '#4e2390'],
};
const lost = ['#a08a72', '#806a58'];
function fill(name, colors, h) {
  // 143 is where both the pattern of the empty bar and the stripes of the weak one repeat.
  const g = new Layer(143, h * 4), weak = ['#fff6d8', '#e6d8c8', '#b0a090'];
  for (let x = 0; x < 143; x++) for (let y = 0; y < h; y++) {
    const at = (c) => c[y < 1 ? 0 : y < h - 2 ? 1 : 2];
    g.set(x, y, at(colors)); g.set(x, h + y, lost[y < h / 2 ? 0 : 1]);
    g.set(x, h * 2 + y, y === 0 ? '#050406' : (x + y * 3) % 11 === 0 ? '#1e1a20' : '#121014');
    g.set(x, h * 3 + y, (x * 2 + y * 3) % 26 < 3 ? colors[2] : at(weak));
  }
  save(root, `slop_titles:textures/titles/iron/${name}.png`, g);
  return { texture: `slop_titles:textures/titles/iron/${name}.png`, width: 143 };
}
/** What surrounds the fill, as one picture; the fill starts at (x, y) on the canvas. */
function around(name, W, h, grade, { weak = false, big = true } = {}) {
  const g = new Layer(W + 80, 70), x = 40, y = 30, bx = x - 4, by = y - 3, bw = W + 8, bh = h + 6;
  for (const s of [-1, 1]) { const X = x + W / 2 + s * Math.round(bw * (big ? .42 : .32)) | 0, n = weak && s > 0 ? 9 : 20; g.group((l) => { for (let q = by - 2, i = 0; q > by - 2 - n; q -= i % 2 ? 3 : 5, i++) { if (i % 2) l.line(X, q - 3, X, q, I.l); else l.stamp(X - 1, q - 4, ['.h.', 'l.m', 'l.m', 'l.d', '.m.'], I); } }, I.o); }
  // The grade's corners would meet in a frame this low.
  plate(g, bx, by, bw, bh, grade, bh / 2 | 0);
  if (weak) g.group((l) => { for (const [cx, s] of [[bx + bw * .3 | 0, 1], [bx + bw * .71 | 0, -1]]) { l.line(cx, by - 2, cx + 3 * s, by + 1, '#fff2c4'); l.line(cx + 3 * s, by + 1, cx + s, by + 2, '#fff2c4'); l.line(cx + s, by + bh - 3, cx + 4 * s, by + bh, '#fff2c4'); } }, I.o);
  const box = bounds([g]), id = `slop_titles:textures/titles/iron/${name}.png`; save(root, id, sheet([g], box));
  return { texture: id, width: box[2], height: box[3], x: box[0] - x, y: box[1] - y };
}
function notch() {
  const g = new Layer(5, 34); for (const o of [0, 17]) g.group((l) => { l.rect(1, o + 2, 3, 3, o ? I.l : I.h); l.line(2, o + 5, 2, o + 13, I.l); l.line(3, o + 5, 3, o + 11, I.d); l.set(2, o + 14, T.t); }, I.o);
  save(root, 'slop_titles:textures/titles/iron/notch.png', g); return { texture: 'slop_titles:textures/titles/iron/notch.png', width: 5, height: 17, y: -5 };
}
function second() {
  const g = new Layer(170, 20), w = 151; g.group((l) => { l.rect(8, 6, w, 6, I.m); l.line(8, 11, 8 + w - 1, 11, I.d); thorn(l, 7, 7, -4, 3); thorn(l, 8 + w, 7, 4, 3); }, I.o); g.rect(10, 7, w - 4, 3, '#0c0a0f');
  const box = bounds([g]); save(root, 'slop_titles:textures/titles/iron/second.png', sheet([g], box));
  return { x: 57, y: 11, width: 147, height: 3, ink: ['#d8d2c4', '#98928c'], full: ['#ffd7a0', '#e8502f'], back: { texture: 'slop_titles:textures/titles/iron/second.png', width: box[2], height: box[3], x: box[0] - 10 + 57, y: box[1] - 7 + 11 } };
}
const bar = {
  width: 262, height: 7, top: 18, bottom: 12, name: { fonts: fonts(10), ink: pale, cold, rim: I.o }, name_y: -14, max_name: 250,
  fill: fill('fill_blood', fills.blood, 7), edge: '#ffffff', front: around('bar', 262, 7, 3), notch: notch(), second: second(),
  weak: { front: around('bar_weak', 262, 7, 3, { weak: true }), shift: [0, 1, 2, 3, 4, 5, 6, 7], every: 33, ink: ['#ffffff', '#fff2c4', '#ecc868', '#b88636'] },
};
style('bar', { bar });
for (const [tone, ink] of [['dragon', tones.end.ink], ['ash', tones.ash.ink], ['ember', tones.ember.ink]]) style(`${tone}_bar`, { parent: 'slop_titles:iron/bar', bar: { fill: fill(`fill_${tone}`, fills[tone], 7), name: { ink } } });
const small = { width: 142, height: 4, top: 13, bottom: 7, name: { fonts: [], ink: pale, rim: I.o }, name_y: -13, max_name: 200, fill: fill('fill_small', fills.blood, 4), edge: '#ffffff', front: around('bar_small', 142, 4, 1, { big: false }), second: { x: 11, y: 7, width: 120, height: 2, ink: ['#d8d2c4', '#98928c'], full: ['#ffd7a0', '#e8502f'], back: null } };
{ const g = new Layer(124, 6); g.rect(0, 0, 124, 4, I.m); g.rect(1, 1, 122, 2, '#0c0a0f'); g.rect(0, 4, 124, 1, I.o); save(root, 'slop_titles:textures/titles/iron/second_small.png', sheet([g], [0, 0, 124, 5])); small.second.back = { texture: 'slop_titles:textures/titles/iron/second_small.png', width: 124, height: 5, x: 9, y: 6 }; }
style('small_bar', { bar: small });
style('small_star_bar', { parent: 'slop_titles:iron/small_bar', bar: { fill: fill('fill_small_star', fills.star, 4) } });
// A great foe that is not one of ours: vine and thorns, and its bar in the same colors.
for (const [name, tone, fillOf] of [['dragon', 'end', 'dragon'], ['wither', 'ash', 'ash']]) style(name, { parent: `slop_titles:iron/${fillOf}_bar`, card: { ...base, frame: frames.boss, padding: [24, 8, 6], top: 30, max_height: .24, seconds: 5, name: { fonts: fonts(28, 20, 14), ink: tones[tone].ink, cold, rim: I.o }, light: [16, 12], line: { ...base.line, ink: tones[tone].ink[1], divider_mark: tones[tone].stone[2] }, pieces: [crest(tone, true)], leave: { how: 'to_bar', ticks: 14 } } });
