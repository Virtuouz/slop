// Draws the title cards and boss bars of our bosses for Slop Titles, and writes their styles:
//
//   node mods/bosses/art/titles.mjs
//
// Every boss stands in a dark shape of its own. The letters are Slop Titles' "roman" ones.
import path from 'node:path';
import url from 'node:url';
import { Layer, bounds, rnd, save, saveJson, sheet } from '../../titles/art/lib.mjs';

const root = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources');
const G = { w: '#fffaf0', y: '#ffe2a0', g: '#f2b050', o: '#e8641e', r: '#b02c12', d: '#5c140c', k: '#080506' };
const TAU = 2 * Math.PI, LOOP = 8;
// All cards are drawn around x 320, and their name starts at NAME.
const NAME = 90;
const fonts = (...sizes) => sizes.map((H) => `slop_titles:roman_${H}`);

/** Saves layers as the frames of one picture, placed from (x, y) of the canvas. */
function piece(name, layers, x, y, { intro = 0, ticks = 3 } = {}) {
  const box = bounds(layers), id = `slop_bosses:textures/titles/${name}.png`;
  save(root, id, sheet(layers, box));
  const loop = layers.length - intro;
  return { texture: id, width: box[2], height: box[3], x: box[0] - x, y: box[1] - y, ...(intro ? { intro_frames: intro } : {}), ...(loop > 1 ? { frames: loop } : {}), ...(layers.length > 1 ? { frame_ticks: ticks } : {}) };
}
const drawn = (f, w, h) => { const g = new Layer(w, h); f(g); return g; };
const loop = (f, n = LOOP) => Array.from({ length: n }, (_, i) => drawn((g) => f(g, i / n)));
const fillOf = (name, layer) => { const id = `slop_bosses:textures/titles/${name}.png`; save(root, id, layer); return { texture: id, width: layer.w }; };
const style = (name, json) => saveJson(root, `slop_bosses:style/${name}`, json);

// ---- the black sun ----
/** `cover` is how far the moon has moved over the sun, `t` a moment of the loop in which its rays play. */
function eclipse(g, cx, cy, r, { rays = 1, cover = 1, t = 0, long = 1 } = {}) {
  const R = rnd(3), n = Math.round(r * 1.7) & ~1;
  g.group((l) => {
    for (let i = 0; i < n && rays > 0; i++) {
      const a = (i + R() * .6) / n * TAU, big = i % 4 === 0, phase = R(), play = 1 + .28 * Math.sin((t + phase) * TAU), len = (big ? r * .5 : r * (.12 + R() * .2)) * rays * (big ? long : 1) * play, w = big ? Math.max(1, r / 11) : Math.max(.7, r / 18);
      for (let q = 0; q <= len; q += .5) { const k = q / len, W = w * (1 - k); for (let e = -W; e <= W; e += .5) l.set(cx + Math.cos(a) * (r + q) - Math.sin(a) * e, cy + Math.sin(a) * (r + q) + Math.cos(a) * e, k < .3 ? G.y : k < .6 ? G.g : k < .85 ? G.o : G.r); }
    }
    l.disc(cx, cy, r, cover < 1 ? G.g : G.o);
  }, r > 14 ? '#1a0605' : G.k);
  const b = Math.max(1, r * .06 | 0); if (r > 14) { g.disc(cx, cy, r - b, G.g); g.disc(cx, cy, r - b * 2, G.w); } else g.disc(cx, cy, r - 1, G.y);
  const m = r - Math.max(2, r * .14), dx = Math.round((1 - cover) * r * 1.9);
  for (let y = -r; y <= r; y++) for (let x = -r; x <= r; x++) if (x * x + y * y <= m * m + m * .6 && (dx === 0 || (x + dx) ** 2 + (y + dx * .4) ** 2 <= r * r)) g.set(cx + x, cy + y, x * x + y * y > (m - 1.5) ** 2 && r > 14 ? '#2a0a08' : G.k);
}
/** A long lens of darkness that a name stands in. `inside` colors it. */
function lens(g, cy, hw, hh, [near, mid, far, end], rim, inside = () => G.k) {
  g.group((l) => { for (let x = -hw; x <= hw; x++) { const e = Math.abs(x) / hw, q = Math.round(hh * Math.pow(1 - e, .42)); for (let y = -q; y <= q; y++) { const ed = q - Math.abs(y); l.set(320 + x, cy + y, ed < 1 ? (e < .45 ? near : e < .72 ? mid : far) : ed < 2 ? (e < .72 ? far : end) : inside(x, y)); } } }, rim);
}
const sunInk = ['#ffffff', '#ffedc0', '#f6b858', '#c0501c'];
{
  const cy = NAME + 2, r = 42;
  const sun = [0, .2, .4, .6, .8, 1].map((cover) => drawn((g) => eclipse(g, 320, cy, r, { rays: cover < 1 ? 0 : .35, cover, long: .62 })));
  sun.push(drawn((g) => eclipse(g, 320, cy, r, { rays: .7, long: .62 })));
  const flare = [null, null, null, null, .35, .7, .9, 1].map((k) => drawn((g) => k && lens(g, cy + 17, Math.round(200 * k), Math.round(30 * k), [G.y, G.g, G.o, G.r], '#1a0605')));
  const card = {
    pieces: [piece('morwenna_sun', [...sun, ...loop((g, t) => eclipse(g, 320, cy, r, { t, long: .62 }))], 320, NAME, { intro: sun.length }), piece('morwenna_flare', flare, 320, NAME, { intro: flare.length - 1 })],
    padding: [0, 0, 0], max_name: 268, top: 48, max_height: .24, seconds: 5.5,
    name: { fonts: fonts(28, 20, 15), ink: sunInk, cold: [G.g, G.o, G.r, G.d], rim: G.k }, light: [24, 16], appear: [16, 8],
    line: { ink: '#ffedc0', rim: G.k, gap: 5 }, enter: { how: 'fade', ticks: 5 }, leave: { how: 'to_bar', ticks: 16 }, sounds: {},
  };

  // Her bar: a beam that leaves the black sun.
  const W = 266, h = 8, x = 60, y = 40, mid = y + 4;
  const back = drawn((g) => g.group((l) => { for (let i = -4; i < W + 16; i++) { const q = Math.round(i < W ? 5 : Math.max(0, 5 - (i - W) / 3)); for (let j = -q; j < q; j++) l.set(x + i, mid + j, G.k); if (i < W + 14) { l.set(x + i, mid - q - 1, i > W * .8 ? G.o : G.g); l.set(x + i, mid + q, i > W * .5 ? G.r : G.o); } } }, '#1a0605'));
  const tongues = (g, t) => { const R = rnd(9); g.group((l) => { for (let i = 12; i < W - 4; i += 5 + (R() * 6 | 0)) { const m = Math.max(1, Math.round((2 + R() * 4) * (1 + .5 * Math.sin((t + R()) * TAU)))); for (let q = 0; q < m; q++) { l.set(x + i + (q >> 1), mid - 6 - q, q < m - 2 ? G.y : q < m - 1 ? G.g : G.o); if (q < m - 2) l.set(x + i + 1 + (q >> 1), mid - 6 - q, G.g); } } }, '#1a0605'); };
  const F = new Layer(259, h * 4);
  for (let i = 0; i < 259; i++) for (let j = 0; j < h; j++) {
    F.set(i, j, [G.o, G.g, G.y, G.w, G.y, G.g, G.o, G.r][j]); F.set(i, h + j, (i * 5 + j * 3) % 7 < 2 ? '#c8bcb0' : j < 5 ? '#8c7c74' : '#64544e');
    F.set(i, h * 2 + j, (i * 7 + j * 11) % 37 === 0 ? G.d : '#120a0b');
    // Weak: her light has gone pale and ash runs through it.
    F.set(i, h * 3 + j, (i * 2 + j * 5) % 37 < 4 ? '#8c5a4c' : ['#c8a890', '#e0ccb8', '#f0e4d8', '#ffffff', '#f0e4d8', '#e0ccb8', '#c0a08c', '#8c6c60'][j]);
  }
  const moons = new Layer(13, 26); for (const s of [0, 1]) { moons.group((l) => l.disc(6, 6 + s * 13, 5, G.g), '#1a0605'); moons.disc(6, 6 + s * 13, 4, s ? '#6a4030' : G.y); moons.disc(6, 6 + s * 13, 3, G.k); }
  save(root, 'slop_bosses:textures/titles/morwenna_notch.png', moons);
  const sw = 138, second = drawn((g) => { g.group((l) => { l.rect(x + 4, mid + 7, sw + 14, 4, '#3a2018'); l.line(x + sw + 18, mid + 8, x + sw + 22, mid + 8, G.o); }, '#1a0605'); g.rect(x + 4, mid + 8, sw + 13, 2, G.k); });
  style('morwenna', { card, bar: {
    width: W, height: h, top: 19, bottom: 10, name: { fonts: fonts(11), ink: sunInk, rim: G.k }, name_y: -18, max_name: 230, edge: G.w, fill: fillOf('morwenna_fill', F),
    back: piece('morwenna_beam', [back], x, y), glow: piece('morwenna_tongues', loop(tongues, 6), x, y, { ticks: 3 }), front: piece('morwenna_head', loop((g, t) => eclipse(g, x - 2, mid, 14, { rays: .9, t })), x, y, { ticks: 4 }),
    notch: { texture: 'slop_bosses:textures/titles/morwenna_notch.png', width: 13, height: 13, y: -2 },
    second: { x: 14, y: 12, width: sw, height: 3, ink: ['#fff4dc', '#d0b890'], full: ['#ffffff', G.o], back: piece('morwenna_second', [second], x, y) },
    weak: { front: piece('morwenna_head_weak', loop((g, t) => eclipse(g, x - 2, mid, 14, { rays: .35, t })), x, y, { ticks: 6 }), ink: ['#ffffff', '#f0e0d0', '#c8a890', '#805848'] },
  } });
}

// ---- the night sky under glass, in golden rings ----
const S = { k: '#0a0612', g: '#e0b048', l: '#fff2c0', d: '#8a5c20', night: '#140c26' };
const nebula = (x, y) => Math.sin(x * .09 + y * .5) + Math.sin(x * .031 - y * .3);
const sky = (x, y) => { const s = ((x * 37 + y * 91) % 211 + 211) % 211, n = nebula(x * .6, y * .35); return s < 2 ? '#fff8dc' : s < 4 ? '#8a70c0' : n > 1.35 ? '#40246c' : n > .8 ? '#281848' : S.night; };
const ring = (l, cx, cy, a, b, tilt, c, from = 0, to = TAU) => { for (let q = from; q < to; q += .5 / a) { const u = Math.cos(q) * a, w = Math.sin(q) * b; l.set(cx + u * Math.cos(tilt) - w * Math.sin(tilt), cy + u * Math.sin(tilt) + w * Math.cos(tilt), c); } };
const STAR = ['....y....', '....y....', '....h....', '...yhy...', '..yhhhy..', 'yyhhhhhyy', '..yhhhy..', '...yhy...', '....h....', '....y....', '....y....'];
const starInk = ['#fff2c4', '#ecc868', '#b88636', '#74501e'];
{
  const cy = NAME - 14, r = 38;
  // Her rings turn around one star; `open` is how far they have unfolded.
  const sphere = (g, t, open = 1) => {
    g.group((l) => { l.disc(320, cy, Math.round(r * open), S.g); }, S.k); for (let y = -r; y <= r; y++) for (let x = -r; x <= r; x++) if (x * x + y * y <= (r * open - 1.5) ** 2) g.set(320 + x, cy + y, sky(x + 90, y));
    g.group((l) => { for (const [k, c] of [[0, S.g], [1, '#c08c34'], [2, S.d]]) for (const d of [0, 1]) ring(l, 320, cy, (r + 9 - k * 5 - d) * open, (r + 9 - k * 5 - d) * open * Math.abs(Math.cos(t * Math.PI + k * 1.05)) + 1.2, .5 - k * .9, d ? c : k ? c : S.l); }, S.k);
    const big = 13 + 3 * Math.sin(t * TAU) | 0; g.group((l) => { for (let q = -big; q <= big; q++) { const w = Math.max(0, 2 - Math.abs(q) / 4 | 0); for (let e = -w; e <= w; e++) { l.set(320 + q, cy + e, Math.abs(q) > big - 4 ? S.g : '#ffffff'); l.set(320 + e, cy + q, Math.abs(q) > big - 4 ? S.g : '#ffffff'); } } }, S.k);
  };
  const intro = [.15, .4, .65, .85, .95].map((o, i) => drawn((g) => sphere(g, i / 16 - 5 / 16, o)));
  const band = [null, null, .3, .6, .85, 1].map((k) => drawn((g) => { if (!k) return; const hw = Math.round(196 * k); lens(g, NAME + 15, hw, Math.round(28 * k), [S.l, S.g, S.g, S.d], S.k, sky); for (const s of [-1, 1]) g.group((l) => l.stamp(320 + s * (hw + 2) - 4, NAME + 10, STAR, { y: S.g, h: '#fff8dc' }), S.k); }));
  const card = {
    pieces: [piece('celophane_sphere', [...intro, ...loop((g, t) => sphere(g, t), 16)], 320, NAME, { intro: intro.length, ticks: 4 }), piece('celophane_sky', band, 320, NAME, { intro: band.length - 1 })],
    padding: [0, 0, 0], max_name: 272, top: 58, max_height: .24, seconds: 5.5,
    name: { fonts: fonts(28, 20, 15), ink: ['#ffffff', '#fff2c4', '#ecc868', '#b88636'], cold: ['#c4a0f0', '#8446cc', '#5228a0', '#2c1660'], rim: S.k }, light: [22, 16], appear: [14, 8],
    line: { ink: '#f0e0ff', rim: S.k, gap: 5 }, enter: { how: 'fade', ticks: 5 }, leave: { how: 'to_bar', ticks: 16 }, sounds: {},
  };

  const W = 262, h = 8, x = 60, y = 40, mid = y + 4;
  const glass = (weak) => drawn((g) => {
    g.group((l) => { for (let i = -3; i < W + 5; i++) { if (weak && i % 29 === 0 && i > 0 && i < W) continue; l.rect(x + i, y - 2, 1, h + 4, S.k); l.set(x + i, y - 2, i % 29 < 3 ? S.l : S.g); l.set(x + i, y + h + 1, S.d); } l.stamp(x + W + 4, mid - 4, ['..y..', '..y..', '.yhy.', 'yhhhy', '.yhy.', '..y..', '..y..'], { y: S.g, h: S.l }); }, S.k);
  });
  const cracks = drawn((g) => g.group((l) => { for (let i = 29; i < W; i += 29) { const X = x + i, s = i / 29 & 1 ? 1 : -1; l.line(X, y - 1, X + s, y + h, '#ffffff'); if (i % 58 === 0) { l.line(X, y - 2, X - s * 5, y - 6, '#d8f4ff'); l.line(X + s, y + h + 1, X + s * 5, y + h + 4, '#d8f4ff'); } } }, S.k));
  const rings = (t, weak) => drawn((g) => {
    const cx = x - 4, turn = Math.cos(t * TAU);
    g.group((l) => l.disc(cx, mid, 8, '#1c1038'), S.g);
    g.group((l) => { ring(l, cx, mid, 17, weak ? 6 : 3 + 6 * Math.abs(turn), weak ? .75 : .4, S.g, weak ? .5 : 0, weak ? 5.6 : TAU); ring(l, cx, mid, 16, weak ? 14 : 14 - 5 * Math.abs(turn), 0, '#c08c34', weak ? 3.4 : 0, weak ? 8.2 : TAU); }, S.k);
    g.stamp(cx - 4, mid - 4, ['....h....', '....h....', '...hhh...', 'hhhhhhhhh', '...hhh...', '....h....', '....h....'], { h: '#ffffff' });
  });
  const F = new Layer(W, h * 4);
  for (let i = 0; i < W; i++) for (let j = 0; j < h; j++) {
    const n = nebula(i, j), star = (i * 37 + j * 91) % 113 < 2;
    F.set(i, j, star ? '#ffffff' : n > .8 ? '#c07cf0' : n > 0 ? '#8446cc' : '#5228a0'); F.set(i, h + j, star ? '#8a70a0' : (i * 5 + j * 3) % 7 < 2 ? '#a898c0' : '#6c5c88');
    F.set(i, h * 2 + j, star ? '#5c4c80' : n > 1.1 ? '#241640' : S.night); F.set(i, h * 3 + j, star ? '#8a50d8' : n > .7 ? '#ffffff' : n > -.2 ? '#e8d4ff' : '#c4a0f0');
  }
  const N = new Layer(11, 26); for (const s of [0, 1]) N.group((l) => l.stamp(1, 1 + s * 13, STAR, s ? { y: '#6a4c78', h: '#3a2850' } : { y: S.g, h: '#fff8dc' }), S.k);
  save(root, 'slop_bosses:textures/titles/celophane_notch.png', N);
  const second = drawn((g) => { g.group((l) => l.rect(x + 16, y + 14, 150, 4, '#6a4a88'), S.k); g.rect(x + 17, y + 15, 148, 2, S.k); });
  style('celophane', { card, bar: {
    width: W, height: h, top: 19, bottom: 12, name: { fonts: fonts(11), ink: starInk, rim: S.k }, name_y: -18, max_name: 230, edge: '#ffffff', fill: fillOf('celophane_fill', F),
    back: piece('celophane_glass', [glass(false)], x, y), front: piece('celophane_rings', loop(() => {}, 0).concat(Array.from({ length: 12 }, (_, i) => rings(i / 12, false))), x, y, { ticks: 5 }),
    notch: { texture: 'slop_bosses:textures/titles/celophane_notch.png', width: 11, height: 13, y: -3 },
    second: { x: 17, y: 15, width: 148, height: 2, ink: ['#fff2c0', '#d8c088'], full: ['#ffffff', '#c07cf0'], back: piece('celophane_second', [second], x, y) },
    weak: { back: piece('celophane_glass_weak', [glass(true)], x, y), front: piece('celophane_rings_weak', [drawn((g) => { g.blit(cracks); g.blit(rings(0, true)); })], x, y), shift: [0, -1, 1, 0, 2, -1, 1, 0, -1], every: 29, ink: ['#ffffff', '#fff0c0', '#ecc868', '#b88636'] },
  } });
}

// ---- the other bosses: the same order of parts, each with a shape of its own ----
/**
 * @param ornament (g, t, open) draws what stands behind the name, `open` from 0 to 1 as it appears
 * @param band (g, k) draws the dark shape the name stands in, k from 0 to 1 as it spreads
 */
function cardOf(name, { ornament, band, ink, cold, line, rim, frames = 8, ticks = 4, top = 50, maxName = 268 }) {
  const intro = [.1, .3, .55, .8, .95].map((o) => drawn((g) => ornament(g, 0, o)));
  const bands = [null, null, .3, .6, .85, 1].map((k) => drawn((g) => k && band(g, k)));
  return {
    pieces: [piece(`${name}_crest`, [...intro, ...loop((g, t) => ornament(g, t, 1), frames)], 320, NAME, { intro: intro.length, ticks }), piece(`${name}_band`, bands, 320, NAME, { intro: bands.length - 1 })],
    padding: [0, 0, 0], max_name: maxName, top, max_height: .24, seconds: 5.5, name: { fonts: fonts(28, 20, 15), ink, cold, rim }, light: [22, 16], appear: [14, 8],
    line: { ink: line, rim, gap: 5 }, enter: { how: 'fade', ticks: 5 }, leave: { how: 'to_bar', ticks: 16 }, sounds: {},
  };
}
/**
 * A beam between two edges, with the boss's mark at its left end.
 *
 * @param fill (x, y, row) colors the four rows: health, just lost, empty, weak
 * @param crack draws what the weak state does to it
 */
function barOf(name, { edge: [light, dark], ground, head, crack, fill, notch, ink, rim, frames = 8, ticks = 4, glow, second: [a, b] }) {
  const W = 262, h = 8, x = 60, y = 40, mid = y + 4;
  const F = new Layer(W, h * 4); for (let r = 0; r < 4; r++) for (let i = 0; i < W; i++) for (let j = 0; j < h; j++) F.set(i, r * h + j, fill(i, j, r));
  const beam = (g) => g.group((l) => { for (let i = -4; i < W + 12; i++) { const q = i < W ? 6 : Math.max(0, 6 - (i - W) / 2 | 0); if (!q) continue; l.rect(x + i, mid - q, 1, q * 2, ground); l.set(x + i, mid - q, (i * 7) % 31 < 4 ? dark : light); l.set(x + i, mid + q - 1, dark); } }, rim);
  const N = new Layer(13, 34); for (const s of [0, 1]) N.group((l) => notch(l, 6, 8 + s * 17, !s), rim);
  save(root, `slop_bosses:textures/titles/${name}_notch.png`, N);
  const second = drawn((g) => { g.group((l) => l.rect(x + 16, y + 14, 150, 4, dark), rim); g.rect(x + 17, y + 15, 148, 2, ground); });
  return {
    width: W, height: h, top: 19, bottom: 12, name: { fonts: fonts(11), ink, rim }, name_y: -18, max_name: 230, edge: '#ffffff', fill: fillOf(`${name}_fill`, F),
    back: piece(`${name}_beam`, [drawn(beam)], x, y), ...(glow ? { glow: piece(`${name}_glow`, loop((g, t) => g.group((l) => glow(l, x, mid, W, t), rim), 6), x, y) } : {}),
    front: piece(`${name}_head`, loop((g, t) => head(g, x - 4, mid, t, false), frames), x, y, { ticks }),
    notch: { texture: `slop_bosses:textures/titles/${name}_notch.png`, width: 13, height: 17, y: -4 },
    second: { x: 17, y: 15, width: 148, height: 2, ink: [a, b], full: ['#ffffff', light], back: piece(`${name}_second`, [second], x, y) },
    weak: { front: piece(`${name}_head_weak`, [drawn((g) => { g.group((l) => crack(l, x, y, W, h), rim); head(g, x - 4, mid, 0, true); })], x, y), ink: ['#ffffff', ...ink.slice(0, 3)] },
  };
}
const thick = (l, x0, y0, x1, y1, w0, w1, c) => { const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0), 1) * 2; for (let i = 0; i <= n; i++) { const k = i / n, w = w0 + (w1 - w0) * k; l.disc(x0 + (x1 - x0) * k, y0 + (y1 - y0) * k, w, c); } };
const noise = (x, y, n) => ((x * 37 + y * 91 + (x * y) % 13) % n + n) % n;

// Aveline: her scythe, dark steel with bone along its back and a cold light in its edge, over a torn red banner. Its shaft
// is her bar, and her health the cloth wound around it.
{
  const A = { k: '#0c090d', d: '#221e30', m: '#3e3a52', l: '#625e78', h: '#e0d2ba', b: '#94846c', o: '#5ce6d0', y: '#e4fffa', r: '#2c968e', c: '#c02c3a', w: '#7c1a2a', v: '#48101c' }, rim = '#070508';
  /** The blade, a crescent that ends in a point: bone teeth on its back, light where it cuts. */
  const blade = (l, cx, cy, r, from, to, wide) => { for (let q = from; q <= to; q += .4 / r) { const k = (q - from) / (to - from), w = wide * Math.sin(Math.PI * Math.min(1, k * .5 + .5)) + .4; for (let e = 0; e <= w; e += .5) l.set(cx + Math.cos(q) * (r - e), cy + Math.sin(q) * (r - e), e < 1 ? A.l : w > 3 && e > w - r / 45 - .6 ? (Math.sin(q * r * .5) > -.75 ? (k > .2 && Math.sin(q * r * .21) > .2 ? A.y : A.o) : A.r) : e < w * .5 ? A.m : A.d); }
    const teeth = r > 50 ? 6 : 4; for (let i = 0; i < teeth; i++) { const q = from + (to - from) * (.1 + .62 * i / teeth), long = r * .085 * (1 - i / teeth / 2) + 1; for (let e = -1; e < long; e += .5) for (let s = -(1 - e / long) * long * .42; s <= (1 - e / long) * long * .42; s += .5) l.set(cx + Math.cos(q - s / r - e / r * .5) * (r + e), cy + Math.sin(q - s / r - e / r * .5) * (r + e), s > 0 ? A.b : A.h); } };
  const embers = (g, cx, cy, w, h, t, n) => { const R = rnd(17); for (let i = 0; i < n; i++) { const x = cx + (R() - .5) * w, p = (t + R()) % 1, y = cy - p * h + Math.sin((p + R()) * TAU); if (p < .85) g.set(x + Math.sin(p * 5 + i) * 2, y, p < .3 ? A.y : p < .6 ? A.o : A.r); } };
  const card = cardOf('aveline', {
    ink: ['#ffffff', '#f0e4dc', '#c4b0a8', '#7c625c'], cold: [A.y, A.o, A.r, '#12403e'], line: '#d4f4ec', rim, top: 52,
    ornament(g, t, open) {
      // Leaning over the name from the left, its blade across the top.
      g.group((l) => { thick(l, 320 - 120, NAME + 46, 320 - 120 + 74 * open, NAME + 46 - 92 * open, 2, 1.6, '#3c2c28'); for (const k of [.3, .62, .86]) if (k < open) for (let i = 0; i < 9; i += 1) { const u = k + i / 118, x = 200 + 74 * u, y = NAME + 46 - 92 * u; l.disc(x, y, 2.4, i % 3 === 2 ? A.w : A.c); } if (open > .5) blade(l, 320 + 8, NAME + 48, 96, -2.28, -2.28 + 1.75 * (open - .5) * 2, 15); if (open > .5) l.disc(320 - 47, NAME - 45, 4, A.m); }, rim);
      if (open > .5) g.disc(320 - 47, NAME - 45, 2, A.o);
      if (open >= 1) embers(g, 320, NAME, 250, 50, t, 26);
    },
    band(g, k) {
      const hw = Math.round(182 * k);
      g.group((l) => { for (let x = -hw; x <= hw; x++) { const e = Math.abs(x) / hw, up = Math.round((18 - noise(x, 1, 7) * .5) * Math.pow(1 - e, .3)), down = Math.round((27 + noise(x, 5, 9) * .7) * Math.pow(1 - e, .5)); for (let y = -up; y <= down; y++) l.set(320 + x, NAME + 14 + y, y === -up ? A.c : y === -up + 1 ? A.w : y === -up + 3 ? '#8c7c66' : y > down - 3 ? A.v : noise(x, y, 97) < 2 ? '#241018' : A.k); } }, rim);
      for (let x = -hw + 8; x < hw - 8; x++) if (noise(x, 5, 9) > 5 && Math.abs(x) % 3) { const e = Math.abs(x) / hw, y = NAME + 13 + Math.round((27 + noise(x, 5, 9) * .7) * Math.pow(1 - e, .5)); g.set(320 + x, y, noise(x, 2, 5) ? A.w : A.c); }
    },
  });
  const bar = barOf('aveline', {
    edge: ['#7c6058', '#3c2c28'], ground: A.k, rim, ink: ['#ffffff', '#f0e4dc', '#c4b0a8', '#7c625c'], second: ['#f0e4dc', '#b09890'],
    fill(i, j, r) {
      const weave = noise(i, j, 13) < 2, fold = (i + j * 2) % 23 < 3;
      if (r === 0) return j === 1 || j === 6 ? (weave ? '#c4ac84' : '#ecdcb8') : fold ? '#8c1c2c' : ['#e05058', '', '#d03844', '#c02c3a', '#ac2434', '#981e2e', '', '#741624'][j];
      if (r === 1) return noise(i, j, 7) < 2 ? '#b0a4a0' : '#786c6a';
      if (r === 2) return noise(i, j, 41) < 1 ? '#1c5c58' : noise(i, j, 11) < 1 ? A.d : '#120d12';
      return noise(i, j, 9) < 2 ? A.o : j < 2 ? '#ffffff' : j < 6 ? '#e0dccc' : '#a09c98';
    },
    head(g, cx, cy, t, weak) { g.group((l) => { blade(l, cx + 14, cy + 9, 25, -3.35, -1.15, 8); thick(l, cx - 9, cy, cx + 5, cy, 3, 3, '#4c3832'); l.rect(cx + 1, cy - 3, 2, 7, A.c); l.rect(cx + 4, cy - 3, 2, 7, A.w); l.disc(cx - 4, cy, 4, A.m); }, rim); g.disc(cx - 4, cy, 2, weak ? A.r : t < .5 ? A.o : A.y); },
    crack: (l, x, y, W) => { for (const i of [58, 121, 190, 233]) { l.line(x + i, y - 2, x + i + 3, y + 3, A.o); l.line(x + i + 3, y + 3, x + i, y + 10, A.o); } },
    notch: (l, x, y, live) => { l.rect(x - 2, y - 7, 4, 14, live ? A.l : A.m); l.rect(x - 1, y - 2, 2, 4, live ? A.o : A.d); l.line(x - 2, y - 7, x + 1, y - 7, live ? A.h : A.l); },
    glow: (l, x, mid, W, t) => { const R = rnd(5); for (let i = 0; i < 40; i++) { const X = x + 10 + R() * (W - 14), p = (t + R()) % 1; if (p < .8) l.set(X, mid - 7 - p * 6, p < .3 ? A.y : A.o); } },
  });
  style('aveline', { card, bar });
}

// Ondine: a butterfly whose wings have eyes.
{
  const O = { k: '#0d0812', d: '#2c1a34', m: '#6c4c6c', l: '#a880a8', h: '#e8cce4', g: '#b4cc3c', y: '#eaf898', e: '#5c7418' }, rim = '#060309';
  /** One pair of wings, `beat` from 0 (shut) to 1 (spread). */
  const wings = (l, cx, cy, size, beat, look = 0) => {
    for (const s of [-1, 1]) for (const [ax, ay, rx, ry, tilt] of [[.62, -.42, .66, .4, -.55], [.45, .32, .42, .3, .6]]) {
      const X = cx + s * ax * size * beat, Y = cy + ay * size, a = rx * size, b = ry * size;
      for (let y = -a; y <= a; y++) for (let x = -a; x <= a; x++) { const u = x * Math.cos(tilt) + y * Math.sin(tilt), v = -x * Math.sin(tilt) + y * Math.cos(tilt), d = (u / a) ** 2 + (v / b) ** 2; if (d > 1) continue; const vein = Math.abs(Math.atan2(v, u + a * 1.1) * 14 % 2) < .35; l.set(X + s * x * beat, Y + y, d > .86 ? O.h : d > .74 ? O.d : vein ? O.d : d > .45 ? O.m : '#4c3050'); }
      const r = Math.max(1.5, b * .42); l.disc(X, Y, r + 1, O.k); l.disc(X, Y, r, O.g); l.disc(X, Y, r * .62, O.y); l.disc(X + s * look * r * .3, Y, Math.max(.8, r * .34), O.k);
    }
    thick(l, cx, cy - size * .3, cx, cy + size * .5, Math.max(1, size * .05), Math.max(.6, size * .025), O.h);
    for (const s of [-1, 1]) { l.line(cx, cy - size * .3, cx + s * size * .14, cy - size * .62, O.l); l.set(cx + s * size * .14, cy - size * .62, O.y); }
  };
  const beat = (t) => .86 + .14 * Math.cos(t * TAU), look = (t) => Math.sin(t * TAU);
  const card = cardOf('ondine', {
    ink: ['#ffffff', '#f4e0f0', '#c8a0c4', '#785078'], cold: [O.y, O.g, O.e, '#2c380c'], line: '#eaf4b8', rim, top: 60, frames: 12,
    ornament: (g, t, open) => g.group((l) => wings(l, 320, NAME - 10, 74, open < 1 ? open * .9 : beat(t), look(t)), rim),
    band: (g, k) => lens(g, NAME + 15, Math.round(180 * k), Math.round(27 * k), [O.y, O.g, O.l, O.m], rim, (x, y) => noise(x, y, 61) < 1 ? '#3a2444' : O.k),
  });
  const bar = barOf('ondine', {
    edge: [O.l, O.m], ground: O.k, rim, ink: ['#ffffff', '#f4e0f0', '#c8a0c4', '#785078'], second: [O.y, O.g], frames: 12, ticks: 3,
    fill: (i, j, r) => { const scale = (i + (j >> 1) * 3) % 6 === 0; return r === 0 ? (scale ? '#5c2c60' : j < 2 ? '#e4a4dc' : j < 5 ? '#b05cac' : '#783878') : r === 1 ? (noise(i, j, 7) < 2 ? '#c8c0a0' : '#847c68') : r === 2 ? (scale ? '#241628' : '#120b16') : scale ? O.g : j < 2 ? '#ffffff' : j < 6 ? '#ecdce8' : '#b8a0b4'; },
    head: (g, cx, cy, t, weak) => g.group((l) => wings(l, cx, cy, 21, weak ? .55 : .55 + .45 * Math.abs(Math.cos(t * Math.PI)), 0), rim),
    crack: (l, x, y, W) => { for (const i of [44, 100, 151, 208]) { l.line(x + i, y - 2, x + i - 3, y + 2, O.y); l.line(x + i - 3, y + 2, x + i + 2, y + 5, O.y); l.line(x + i + 2, y + 5, x + i, y + 10, O.y); } },
    notch: (l, x, y, live) => { l.disc(x, y, 5, live ? O.h : O.m); l.disc(x, y, 3, live ? O.g : O.d); l.disc(x, y, 1, live ? O.k : '#4c3050'); },
  });
  style('ondine', { card, bar });
}

// Frater 474: a cowl with no face, and light in the seams of the dark.
{
  const F = { k: '#08080b', d: '#16161d', m: '#2c2d38', l: '#565a6c', c: '#9ce4fc', w: '#f0fcff', b: '#2c84a8' }, rim = '#030305';
  const cowl = (l, cx, base, size, lit) => {
    for (let y = 0; y < size; y++) { const k = y / size, w = k < .62 ? Math.sqrt(Math.max(0, 1 - ((k - .62) / .62) ** 2)) * size * .36 + (k < .06 ? 0 : .5) : size * (.36 + (k - .62) * 1.15); for (let x = -w; x <= w; x++) { const fold = Math.abs(x) > w - 1.2; l.set(cx + x, base - size + y, fold ? F.l : (x * 3 + y | 0) % 11 === 0 ? F.m : F.d); } }
    const f = size * .24; for (let y = -f * 1.25; y <= f * 1.25; y++) for (let x = -f; x <= f; x++) if ((x / f) ** 2 + (y / f / 1.25) ** 2 <= 1) l.set(cx + x, base - size * .5 + y, (x / f) ** 2 + (y / f / 1.25) ** 2 > .78 && y < 0 ? F.m : '#000000');
    if (lit > 0) { const c = lit > .6 ? F.c : F.b; for (let y = Math.round(size * .74); y < size; y++) l.set(cx + (y % 5 < 2 ? 1 : 0), base - size + y, c); for (const s of [-1, 1]) for (let i = 0; i < size * .3; i++) l.set(cx + s * (size * .16 + i * .8), base - size * .24 + i * .55, i % 7 ? c : F.w); }
  };
  /** A seam of light, broken like a crack. */
  const seam = (g, x0, x1, y, lit) => { let h = 0; for (let x = x0; x <= x1; x++) { if (noise(x, 3, 11) === 0) h = Math.max(-1, Math.min(1, h + (noise(x, 7, 2) ? 1 : -1))); g.set(x, y + h, lit(x)); } };
  const ink = ['#ffffff', '#dcf4fc', '#94b8c8', '#4c6878'];
  const card = cardOf('frater', {
    ink, cold: [F.b, '#1c5870', '#123c50', '#0a2430'], line: '#c4ecf8', rim, top: 66,
    // His brothers step out from behind him.
    ornament: (g, t, open) => { const lit = .5 + .5 * Math.cos(t * TAU); for (const [dx, size, on] of [[-62, 50, lit > .8 ? .5 : 0], [62, 50, lit < .2 ? .5 : 0], [-34, 60, 0], [34, 60, 0]]) g.group((l) => cowl(l, 320 + dx * open, NAME + 8, size, on), rim); g.group((l) => cowl(l, 320, NAME + 8, 74, lit + .3), rim); },
    band(g, k) {
      const hw = Math.round(176 * k);
      g.group((l) => { for (let x = -hw; x <= hw; x++) { const cut = Math.max(0, Math.abs(x) - hw + 12); for (let y = -18 + cut; y <= 28 - cut; y++) l.set(320 + x, NAME + 14 + y, y === -18 + cut || y === 28 - cut ? F.l : y === -17 + cut || y === 27 - cut ? F.m : noise(x, y, 53) < 1 ? F.m : F.k); } }, rim);
      for (const y of [-16, 26]) seam(g, 320 - hw + 18, 320 + hw - 18, NAME + 14 + y, (x) => noise(x, 2, 19) < 2 ? F.w : Math.abs(x - 320) < hw * .6 ? F.c : F.b);
    },
  });
  const bar = barOf('frater', {
    edge: [F.l, F.m], ground: F.k, rim, ink, second: [F.w, F.c],
    fill: (i, j, r) => { const vein = Math.abs(j - 3.5 - 2 * Math.sin(i * .11) - Math.sin(i * .31)) < 1; return r === 0 ? (vein ? F.w : j === 0 ? '#d4f6ff' : j < 5 ? '#64bcdc' : F.b) : r === 1 ? (noise(i, j, 7) < 2 ? '#a4acb4' : '#646c78') : r === 2 ? (vein && noise(i, 1, 5) ? '#143848' : '#0c0c11') : vein ? F.b : j < 2 ? '#ffffff' : '#c4dce4'; },
    head: (g, cx, cy, t, weak) => g.group((l) => cowl(l, cx, cy + 13, 30, weak ? 0 : .35 + .65 * Math.abs(Math.cos(t * Math.PI))), rim),
    crack: (l, x, y, W) => { for (const i of [38, 87, 142, 199, 240]) { l.line(x + i, y - 1, x + i + 2, y + 4, F.w); l.line(x + i + 2, y + 4, x + i - 1, y + 9, F.c); } },
    notch: (l, x, y, live) => { l.rect(x - 2, y - 7, 4, 14, F.m); l.rect(x - 1, y - 6, 2, 12, live ? F.c : F.d); if (live) l.rect(x - 1, y - 2, 2, 4, F.w); },
  });
  style('frater', { card, bar });
}

// Bula: an eye in a broken halo, and eight arms around it.
{
  const B = { k: '#0b0a0a', d: '#2c1416', r: '#5c1e22', g: '#a88844', l: '#e0cc8c', m: '#64502c', i: '#d8ccb0', t: '#3cc8b0', w: '#dcfff4', n: '#0e4c48' }, rim = '#050404';
  const eye = (l, cx, cy, r, look, open = 1) => { for (let y = -r; y <= r; y++) for (let x = -r * 1.7; x <= r * 1.7; x++) { const e = r * open * (1 - (x / (r * 1.7)) ** 2); if (Math.abs(y) <= e) l.set(cx + x, cy + y, Math.abs(y) > e - 1.2 ? B.l : B.i); } const q = r * .62 * Math.min(1, open * 1.3); l.disc(cx + look * r * .5, cy, q, B.n); l.disc(cx + look * r * .5, cy, q * .75, B.t); for (let y = -q; y <= q; y++) l.set(cx + look * r * .5, cy + y, B.k); };
  const arms = (l, cx, cy, r, t, open) => { for (let i = 0; i < 8; i++) { const a = -Math.PI / 2 + (i - 3.5) * .4 * open, sway = .05 * Math.sin((t + i / 8) * TAU), x1 = cx + Math.cos(a + sway) * r * .75, y1 = cy + Math.sin(a + sway) * r * .75, b = a + sway * 2 + (i < 4 ? .35 : -.35), x2 = x1 + Math.cos(b) * r * .42, y2 = y1 + Math.sin(b) * r * .42; thick(l, cx, cy, x1, y1, r * .055 + 1, r * .04 + .6, B.r); thick(l, x1, y1, x2, y2, r * .035 + .6, r * .02 + .4, B.i); l.disc(x1, y1, r * .045 + .8, B.g); for (const f of [-.5, 0, .5]) l.line(x2, y2, x2 + Math.cos(b + f) * r * .1, y2 + Math.sin(b + f) * r * .1, B.i); } };
  const halo = (l, cx, cy, r, w) => { for (let q = 0; q < TAU; q += .4 / r) { const gap = Math.abs(((q + 5.35) % TAU) - .5) < .16; if (gap) continue; for (let e = 0; e < w; e++) l.set(cx + Math.cos(q) * (r - e), cy + Math.sin(q) * (r - e), e === 0 ? B.l : e < w - 1 ? B.g : B.m); } };
  const ink = ['#ffffff', '#f0e4c0', '#c4a868', '#6c5430'];
  const card = cardOf('bula', {
    ink, cold: [B.w, B.t, '#1c847c', B.n], line: '#d8f4ec', rim, top: 66, frames: 12,
    ornament: (g, t, open) => { const cy = NAME - 21; g.group((l) => arms(l, 320, cy, 50, t, open), rim); g.group((l) => halo(l, 320, cy, 34, 4), rim); g.group((l) => l.disc(320, cy, 26, B.d), rim); g.group((l) => eye(l, 320, cy - 3, 13, Math.sin(t * TAU) * .8, open), rim); },
    band: (g, k) => lens(g, NAME + 15, Math.round(178 * k), Math.round(27 * k), [B.l, B.g, B.g, B.m], rim, (x, y) => noise(x, y, 71) < 1 ? B.r : y > 18 && noise(x, y, 5) < 1 ? B.d : B.k),
  });
  const bar = barOf('bula', {
    edge: [B.g, B.m], ground: B.k, rim, ink, second: ['#f4ead0', B.g], frames: 12,
    fill: (i, j, r) => { const swirl = Math.sin(i * .16 + Math.sin(j * .9) * 1.4); return r === 0 ? (swirl > .75 ? B.w : j < 1 ? '#a4f4e0' : swirl > -.2 ? B.t : '#24988c') : r === 1 ? (noise(i, j, 7) < 2 ? '#b8ac94' : '#786c58') : r === 2 ? (noise(i, j, 43) < 1 ? B.r : '#100c0c') : swirl > .6 ? B.t : j < 2 ? '#ffffff' : '#e4ecdc'; },
    head(g, cx, cy, t, weak) { g.group((l) => halo(l, cx, cy, 15, 3), rim); g.group((l) => l.disc(cx, cy, 10, B.d), rim); g.group((l) => eye(l, cx, cy, 6, Math.sin(t * TAU) * .7, weak ? .35 : 1), rim); },
    crack: (l, x, y, W) => { for (const i of [52, 109, 166, 221]) { l.line(x + i, y - 2, x + i + 2, y + 2, B.w); l.line(x + i + 2, y + 2, x + i - 2, y + 6, B.t); l.line(x + i - 2, y + 6, x + i, y + 10, B.w); } },
    notch: (l, x, y, live) => { for (let q = -6; q <= 6; q++) { const w = Math.round((6 - Math.abs(q)) * .6); l.rect(x - w, y + q, w * 2 + 1, 1, live ? B.g : B.m); } l.disc(x, y, 1.4, live ? B.t : B.d); },
  });
  style('bula', { card, bar });
}
