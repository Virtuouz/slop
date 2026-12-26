// The drawing tools of the titles: a canvas on the interface's pixels, the capitals, and PNG files.
// Other mods' art scripts use them too. No dependencies.
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';

const hx = {}; export const rgb = (c) => hx[c] ??= [1, 3, 5].map((i) => parseInt(c.slice(i, i + 2), 16));
export class Layer {
  constructor(w = 640, h = 360) { this.w = w; this.h = h; this.d = new Float32Array(w * h * 4); }
  set(x, y, c, a = 1) { x = Math.round(x); y = Math.round(y); if (!c || x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4, d = this.d, [r, g, b] = rgb(c), o = a + d[i + 3] * (1 - a);
    if (!o) return; const k = d[i + 3] * (1 - a); d[i] = (r * a + d[i] * k) / o; d[i + 1] = (g * a + d[i + 1] * k) / o; d[i + 2] = (b * a + d[i + 2] * k) / o; d[i + 3] = o; }
  has(x, y) { return x >= 0 && y >= 0 && x < this.w && y < this.h && this.d[(y * this.w + x) * 4 + 3] > 0; }
  rect(x, y, w, h, c, a = 1) { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.set(x + i, y + j, c, a); }
  line(x0, y0, x1, y1, c, a = 1) { const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0), 1); for (let i = 0; i <= n; i++) this.set(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n, c, a); }
  disc(cx, cy, r, c, a = 1) { for (let y = -Math.ceil(r); y <= r; y++) for (let x = -Math.ceil(r); x <= r; x++) if (x * x + y * y <= r * r + r * 0.6) this.set(cx + x, cy + y, c, a); }
  stamp(x, y, rows, pal, flip) { rows.forEach((r, j) => [...r].forEach((c, i) => pal[c] && this.set(x + (flip ? r.length - 1 - i : i), y + j, pal[c]))); }
  outline(c, diag = false, a = 1) { const e = [], n = [[1, 0], [-1, 0], [0, 1], [0, -1], ...(diag ? [[1, 1], [-1, 1], [1, -1], [-1, -1]] : [])]; for (let y = 0; y < this.h; y++) for (let x = 0; x < this.w; x++) if (!this.has(x, y) && n.some(([i, j]) => this.has(x + i, y + j))) e.push([x, y]); e.forEach(([x, y]) => this.set(x, y, c, a)); }
  blit(o, dx = 0, dy = 0, a = 1) { for (let y = 0; y < o.h; y++) for (let x = 0; x < o.w; x++) { const i = (y * o.w + x) * 4, k = o.d[i + 3] * a; if (k <= 0) continue; const X = x + dx, Y = y + dy; if (X < 0 || Y < 0 || X >= this.w || Y >= this.h) continue; const t = (Y * this.w + X) * 4, d = this.d, q = k + d[t + 3] * (1 - k), m = d[t + 3] * (1 - k); for (let n = 0; n < 3; n++) d[t + n] = (o.d[i + n] * k + d[t + n] * m) / q; d[t + 3] = q; } }
  /** Draw something apart, give it a dark rim, and lay it down. */
  group(f, rim, a = 1, diag = false) { const l = new Layer(this.w, this.h); f(l); if (rim) l.outline(rim, diag); this.blit(l, 0, 0, a); }
}
export const rnd = (seed) => { let s = seed * 2654435761 >>> 0 || 1; return () => { s ^= s << 13; s >>>= 0; s ^= s >>> 17; s ^= s << 5; s >>>= 0; return s / 4294967296; }; };

// ---- large capitals: strokes set on whole pixels. "roman" has round bowls and flat serifs, "iron" is cut and spurred ----
function glyph(ch, H, s, h, iron) {
  const set = new Set(), dot = (x, y) => { if (y >= -3 && y < H + 3) set.add(x + ',' + y); }, R = Math.round, W = { A: .92, C: .82, D: .88, E: .7, F: .68, H: .9, K: .88, L: .7, M: 1.12, N: .92, O: .92, P: .74, R: .86, S: .66, T: .84, W: 1.3, Z: .8, B: .78, U: .9, I: .3, Y: .88, V: .9, G: .88, J: .6, Q: .92, X: .9, 0: .72, 1: .34, 2: .68, 3: .66, 4: .78, 5: .66, 6: .72, 7: .7, 8: .72, 9: .72, '-': .4, '.': .16, ',': .16, '!': .16, ':': .16, "'": .14, '?': .6, '&': .92, '(': .34, ')': .34, '/': .5 }[ch], w = Math.max("-.,!:'()1/".includes(ch) ? s : s * 2 + 3, R(H * W)), m = R(H * .48), e = s >= 3 ? 2 : 1;
  const bar = (x0, x1, y, t = h) => { for (let j = 0; j < t; j++) for (let x = x0; x <= x1; x++) dot(x, y + j); };
  const foot = (x, y, t = s) => { bar(x - e, x + t - 1 + e, y, 1); if (iron) { const up = y > m ? -1 : 1; bar(x - 1, x + t, y + up, 1); if (up < 0) { dot(x + (t >> 1), y + 1); } else dot(x - e - 1, y + 1); } };
  const stem = (x, y0 = 0, y1 = H - 1, t = s, f = 3) => { for (let y = y0; y <= y1; y++) bar(x, x + t - 1, y, 1); if (f & 1) foot(x, y0, t); if (f & 2) foot(x, y1, t); if (iron && s > 2 && y1 - y0 > H * .7) { dot(x - 1, m); dot(x - 1, m + 1); dot(x - 2, m); } };
  const dia = (x0, y0, x1, y1, t) => { for (let y = y0; y <= y1; y++) { const x = R(x0 + (x1 - x0) * (y - y0) / Math.max(1, y1 - y0)); bar(x, x + t - 1, y, 1); } };
  const inside = (x, y, x0, y0, x1, y1) => { const rx = (x1 - x0 + 1) / 2, ry = (y1 - y0 + 1) / 2, a = Math.abs((x + .5 - x0 - rx) / rx), b = Math.abs((y + .5 - y0 - ry) / ry); return rx > 0 && ry > 0 && (iron ? a <= 1 && b <= 1 && a + b <= 1.3 : a ** 2.2 + b ** 2.2 <= 1); };
  const ring = (x0, y0, x1, y1, ts, th, keep = () => 1) => { for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) if (inside(x, y, x0, y0, x1, y1) && !inside(x, y, x0 + ts, y0 + th, x1 - ts, y1 - th) && keep(x, y)) dot(x, y); };
  const bowl = (y0, y1, x1) => { const x0 = -(x1 - 2 * s); ring(x0 + s, y0, x1, y1, s, h, (x) => x >= s); bar(s, s + 1, y0, h); bar(s, s + 1, y1 - h + 1, h); };
  const tick = (x, y0, y1) => { for (let y = y0; y <= y1; y++) dot(x, y); }, t5 = Math.max(2, R(H * .2)), thin = Math.max(1, s - (s > 2 ? 2 : 1));
  if (ch === 'A') { const c = R(w / 2 - s / 2); dia(c, 0, 0, H - 1, thin); dia(c, 0, w - s, H - 1, s); bar(R(w * .22), R(w * .72), R(H * .64)); foot(0, H - 1, thin); foot(w - s, H - 1); if (iron) { dot(c - 1, 0); dot(c - 2, -1); } }
  if (ch === 'C' || ch === 'G') { ring(0, 0, w - 1, H - 1, s, h, (x, y) => x < w * .66 || y < H * .26 || y > H * .76); tick(w - 1, 1, 1 + t5); tick(w - 2, 1, t5); if (ch === 'G') stem(w - s, m, H - 2, s, 1); }
  if (ch === 'D') { stem(0); bowl(0, H - 1, w - 1); }
  if (ch === 'E' || ch === 'F') { stem(0); bar(0, w - 1, 0); tick(w - 1, 0, t5); bar(s, R(w * .68), m); tick(R(w * .68), m - 1 - (H > 15), m + h + (H > 15)); if (ch === 'E') { bar(0, w - 1, H - h); tick(w - 1, H - 1 - t5, H - 1); } }
  if (ch === 'H') { stem(0); stem(w - s); bar(s, w - s, m); }
  if (ch === 'I') stem(0);
  if (ch === 'K') { stem(0); dia(w - thin - 1, 0, s, m + 1, thin); dia(s + R(w * .12), m - 1, w - s, H - 1, s); foot(w - thin - 1, 0, thin); foot(w - s, H - 1); }
  if (ch === 'L') { stem(0); bar(0, w - 1, H - h); tick(w - 1, H - 1 - t5 - 1, H - 1); }
  if (ch === 'M') { const t = thin; stem(0, 0, H - 1, t); stem(w - s); const c = R(w * .47), b = R(H * .78); dia(t - 1, 0, c - (s >> 1), b, s); dia(w - s, 0, c + (s >> 1), b, t); }
  if (ch === 'N') { stem(0, 0, H - 1, thin); stem(w - thin, 0, H - 1, thin, 1); dia(0, 0, w - s, H - 1, s); }
  if (ch === 'O') ring(0, 0, w - 1, H - 1, s, h);
  if (ch === 'P') { stem(0); bowl(0, m + 1, w - 1); }
  if (ch === 'R') { stem(0); bowl(0, m, R(w * .84)); dia(R(w * .4), m, w - s, H - 1, s); foot(w - s, H - 1); }
  if (ch === 'B') { stem(0); bowl(0, m, R(w * .85)); bowl(m, H - 1, w - 1); }
  if (ch === 'S') { const q = Math.max(1, s - 1); ring(0, 0, w - 1, m + (h > 1 ? 1 : 0), q, h, (x, y) => !(x > w / 2 && y > H * .22)); ring(0, m - (h > 1 ? 1 : 0), w - 1, H - 1, q, h, (x, y) => !(x < w / 2 && y < H * .76)); tick(w - 1, 0, t5); tick(0, H - 1 - t5, H - 1); if (s > 2) dia(R(w * .22), m - 1, R(w * .5), m + 1, R(w * .3)); }
  if (ch === 'T') { stem(R(w / 2 - s / 2), 0, H - 1, s, 2); bar(0, w - 1, 0); tick(0, 0, t5); tick(w - 1, 0, t5); }
  if (ch === 'U') { stem(0, 0, R(H * .7), s, 1); stem(w - s, 0, R(H * .7), s, 1); ring(0, R(H * .3), w - 1, H - 1, s, h, (x, y) => y > H * .66); }
  if (ch === 'V' || ch === 'Y') { const b = ch === 'Y' ? m : H - 1, c = R(w / 2 - s / 2); dia(0, 0, c, b, s); dia(w - thin, 0, c + 1, b, thin); foot(0, 0); foot(w - thin, 0, thin); if (ch === 'Y') stem(c, m, H - 1, s, 2); }
  if (ch === 'W') { const a = R(w * .27), c = R(w * .5), d = R(w * .74); dia(0, 0, a, H - 1, s); dia(c, 0, a + 1, H - 1, thin); dia(c - (s >> 1), 0, d, H - 1, s); dia(w - thin, 0, d + 1, H - 1, thin); foot(0, 0); foot(w - thin, 0, thin); foot(c - (s >> 1), 0); }
  if (ch === 'Z') { bar(0, w - 1, 0); bar(0, w - 1, H - h); dia(w - s, 0, 0, H - 1, s); tick(0, 0, t5); tick(w - 1, H - 1 - t5, H - 1); }
  if (ch === 'J') { stem(w - s, 0, R(H * .72), s, 1); ring(0, R(H * .4), w - 1, H - 1, s, h, (x, y) => y > H * .7); tick(0, R(H * .68), R(H * .76)); }
  if (ch === 'Q') { ring(0, 0, w - 1, H - 1, s, h); dia(R(w * .5), R(H * .7), w - s + 1, H + 1, s); }
  if (ch === 'X') { dia(0, 0, w - s, H - 1, s); dia(w - thin, 0, 0, H - 1, thin); foot(0, 0); foot(w - thin, 0, thin); foot(0, H - 1, thin); foot(w - s, H - 1); }
  // Digits and signs.
  if (ch === '0') ring(0, 0, w - 1, H - 1, s, h);
  if (ch === '1') { const c = R(w / 2 - s / 2); stem(c, 0, H - 1, s, 2); dia(c, 0, c - 2, 2, 1); }
  if (ch === '2') { ring(0, 0, w - 1, R(H * .56), s, h, (x, y) => y < H * .3 || x > w / 2 && y < H * .42); dia(w - s, R(H * .38), 0, H - 1 - h, s); bar(0, w - 1, H - h); tick(w - 1, H - 1 - t5, H - 1); }
  if (ch === '3') { ring(0, 0, w - 1, m + h - 1, s, h, (x, y) => y < H * .2 || x > w * .4); ring(0, m, w - 1, H - 1, s, h, (x, y) => y > H * .8 || x > w * .4); }
  if (ch === '4') { stem(w - s - 1, 0, H - 1, s, 2); dia(w - s - 1, 0, 0, R(H * .66), thin); bar(0, w - 1, R(H * .66)); }
  if (ch === '5') { bar(0, w - 1, 0); for (let y = 0; y <= m; y++) bar(0, thin - 1, y, 1); ring(0, R(H * .36), w - 1, H - 1, s, h, (x, y) => x > w * .4 || y > H * .8 || y < H * .42); }
  if (ch === '6') { ring(0, m - 1, w - 1, H - 1, s, h); ring(0, 0, w - 1, H - 1, s, h, (x, y) => x < w * .5 && y < H * .7 || y < H * .2); }
  if (ch === '7') { bar(0, w - 1, 0); tick(0, 0, t5); dia(w - s, 0, R(w * .25), H - 1, s); }
  if (ch === '8') { ring(0, 0, w - 1, m + h - 1, s, h); ring(0, m, w - 1, H - 1, s, h); }
  if (ch === '9') { ring(0, 0, w - 1, m + h, s, h); ring(0, 0, w - 1, H - 1, s, h, (x, y) => x > w * .5 && y > H * .3 || y > H * .8); }
  if (ch === '-') bar(0, w - 1, m);
  const spot = (y) => bar(0, s - 1, y, Math.max(2, s - 1));
  if (ch === '.') spot(H - Math.max(2, s - 1));
  if (ch === ',') { spot(H - Math.max(2, s - 1)); dia(s - 1, H - 1, 0, H + 2, 1); }
  if (ch === ':') { spot(H - Math.max(2, s - 1)); spot(R(H * .4)); }
  if (ch === '!') { for (let y = 0; y < H * .7; y++) bar(0, s - 1, y, 1); spot(H - Math.max(2, s - 1)); }
  if (ch === "'") for (let y = 0; y < H * .25; y++) bar(0, Math.max(1, s - 2), y, 1);
  if (ch === '?') { ring(0, 0, w - 1, R(H * .56), s, h, (x, y) => y < H * .3 || x > w / 2); const c = R(w / 2 - s / 2); for (let y = R(H * .5); y < H * .72; y++) bar(c, c + s - 1, y, 1); bar(c, c + s - 1, H - Math.max(2, s - 1), Math.max(2, s - 1)); }
  if (ch === '&') { ring(R(w * .12), 0, R(w * .62), m, thin, h); ring(0, m - 1, R(w * .74), H - 1, s, h); dia(R(w * .3), R(H * .4), w - s, H - 1, s); }
  if (ch === '(' || ch === ')') { const l = ch === '('; ring(l ? 0 : -w, 0, l ? 2 * w - 1 : w - 1, H - 1, thin + 1, h, (x) => x >= 0 && x < w); }
  if (ch === '/') dia(w - 1, 0, 0, H - 1, thin);
  return { w, px: [...set].map((k) => k.split(',').map(Number)) };
}
const cache = {};
/** Lay out a name: {w, H, px:[[x,y,letter]], letters:[x of each]}. */
export function name(t, H, { s = Math.max(2, Math.round(H / 7)), h = H > 19 ? 2 : 1, iron = false, gap = Math.max(2, Math.round(H / 7)) + 1 } = {}) {
  const px = [], letters = []; let x = 0, n = 0;
  for (const c of t.toUpperCase()) { if (c === ' ') { x += Math.round(H * .45); continue; } const k = [c, H, s, h, iron].join(), q = cache[k] ??= glyph(c, H, s, h, iron); letters.push([x, q.w]); for (const [i, j] of q.px) px.push([x + i, j, n]); x += q.w + gap; n++; }
  const o = { w: x - gap, H, px, letters }; o.is = new Set(px.map(([a, b]) => a + ',' + b)); return o;
}
/** Paint a name centered on cx. paint(x, y, letter, is) gives a color or null. */
export function putName(g, n, cx, y, paint, { rim = '#0a090c', diag = true, a = 1, shadow = null } = {}) {
  const x0 = Math.round(cx - n.w / 2); if (shadow) for (const [i, j] of n.px) g.set(x0 + i + 1, y + j + 2, shadow, a);
  g.group((l) => { for (const [i, j, k] of n.px) l.set(x0 + i, y + j, paint(i, j, k, (a, b) => n.is.has((i + a) + ',' + (j + b)))); }, rim, a, diag); return x0;
}
/** Light from above: edge colors [top, body, low, bottom edge]. */
export const bevel = ([t, b, l, e], H) => (x, y, k, is) => !is(0, -1) ? t : !is(0, 1) ? e : y > H * .55 ? l : b;


// ---- the letters as the game reads them ----
const MARKS = { '\u0300': [[0, 0], [1, 1], [2, 2]], '\u0301': [[2, 0], [1, 1], [0, 2]], '\u0302': [[0, 2], [1, 1], [2, 0], [3, 1], [4, 2]], '\u030c': [[0, 0], [1, 1], [2, 2], [3, 1], [4, 0]], '\u0308': [[0, 0], [0, 1], [4, 0], [4, 1]], '\u0303': [[0, 1], [1, 0], [2, 1], [3, 1], [4, 0]], '\u030a': [[1, 0], [2, 0], [0, 1], [3, 1], [1, 2], [2, 2]], '\u0307': [[0, 0], [1, 0], [0, 1], [1, 1]], '\u0304': [[0, 0], [1, 0], [2, 0], [3, 0], [4, 0]], '\u0327': [[1, 0], [2, 1], [0, 2], [1, 2]] };
/** Space above and below the letters in a sheet: accents, spurs and the rim. */
export const ABOVE = 9, BELOW = 6;
/** What makes the space between two letters look as large as between two stems, for each pair. */
function kerning(H, gap, glyphs, cells, iron) {
  const LETTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', edges = {}, cap = gap + Math.round(H * .3), kern = {};
  [...LETTERS].forEach((ch, n) => {
    const left = Array(H).fill(99), right = Array(H).fill(-99);
    // A row counts its neighbors too, since letters also touch across a corner.
    for (const [x, y] of cells[n].px) for (const q of [y - 1, y, y + 1]) if (q >= 0 && q < H) { left[q] = Math.min(left[q], x); right[q] = Math.max(right[q], x - glyphs[ch].advance + 1); }
    edges[ch] = { left, right };
  });
  const space = (a, b) => edges[a].right.map((r, y) => Math.min(cap, gap + edges[b].left[y] - r));
  const mean = (d) => d.reduce((s, v) => s + v, 0) / H, usual = space('H', 'H'), least = Math.max(3, Math.round(H * .15), Math.min(...usual));
  for (const a of LETTERS) for (const b of LETTERS) {
    const d = space(a, b), room = Math.min(...d), k = Math.max(least - room, Math.min(0, Math.round(H * .28) - room), Math.round((mean(usual) - mean(d)) * .5), -Math.round(H * .12));
    if (k) kern[a + b] = k;
  }
  return kern;
}
/**
 * A sheet of five rows: the rim, then the pixels that take each of the four ink colors. The game
 * tints them, so one sheet serves every style.
 */
export function face(H, { s = Math.max(2, Math.round(H / 7)), h = H > 19 ? 2 : 1, iron = false, gap }) {
  const row = H + ABOVE + BELOW, cells = [], glyphs = {}; let at = 0;
  const add = (ch, px, w) => { const xs = px.map(([x]) => x), lo = Math.min(...xs) - 1, hi = Math.max(...xs) + 1; cells.push({ at, px, lo }); glyphs[ch] = { u: at, width: hi - lo + 1, left: lo, advance: ch === 'I' ? hi + lo + 1 : w }; /* its feet stand out equally */ at += hi - lo + 1; };
  for (const ch of "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-.,:!?&'()/") { const g = glyph(ch, H, s, h, iron); add(ch, g.px, g.w); }
  for (const [ch, px] of Object.entries(MARKS)) { const k = H > 19 ? 2 : 1, top = ch === '\u0327' ? H : -2 - 3 * k, w = (Math.max(...px.map(([x]) => x)) + 1) * k; add(ch, px.flatMap(([x, y]) => Array.from({ length: k * k }, (_, i) => [x * k + i % k, top + y * k + (i / k | 0)])), w); }
  const o = new Layer(at, row * 5);
  for (const { at: u, px, lo } of cells) {
    const is = new Set(px.map(([x, y]) => x + ',' + y)), has = (x, y) => is.has(x + ',' + y);
    for (const [x, y] of px) { const X = u + x - lo, Y = ABOVE + y; const n = !has(x, y - 1) ? 1 : !has(x, y + 1) ? 4 : y > H * .55 ? 3 : 2; o.set(X, Y + n * row, '#ffffff'); for (let j = -1; j < 2; j++) for (let i = -1; i < 2; i++) if (!has(x + i, y + j)) o.set(X + i, Y + j, '#ffffff'); }
  }
  return { sheet: o, json: { width: at, height: H, above: ABOVE, below: BELOW, gap, space: Math.round(H * .5) + 2, glyphs, kern: kerning(H, gap, glyphs, cells, iron) } };
}

// ---- pictures with transparency ----
const table = Array.from({ length: 256 }, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1; return n >>> 0; });
const chunk = (type, data) => { const b = Buffer.concat([Buffer.from(type), data]); let c = ~0 >>> 0; for (const x of b) c = table[(c ^ x) & 255] ^ (c >>> 8); const o = Buffer.alloc(b.length + 8); o.writeUInt32BE(data.length); b.copy(o, 4); o.writeUInt32BE(~c >>> 0, b.length + 4); return o; };
/** A layer, or the part of it from (x, y), as PNG. */
export function png(layer, x = 0, y = 0, w = layer.w, h = layer.h) {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const X = x + i, Y = y + j; if (X < 0 || Y < 0 || X >= layer.w || Y >= layer.h) continue; const a = (Y * layer.w + X) * 4, t = j * (w * 4 + 1) + 1 + i * 4; for (let n = 0; n < 3; n++) raw[t + n] = Math.round(layer.d[a + n]); raw[t + 3] = Math.round(layer.d[a + 3] * 255); }
  const head = Buffer.alloc(13); head.writeUInt32BE(w); head.writeUInt32BE(h, 4); head[8] = 8; head[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}
/** The smallest box around everything drawn in any of the layers: [x, y, w, h]. */
export function bounds(layers) {
  let x0 = 1e9, y0 = 1e9, x1 = -1, y1 = -1;
  for (const l of layers) for (let y = 0; y < l.h; y++) for (let x = 0; x < l.w; x++) if (l.has(x, y)) { x0 = Math.min(x0, x); y0 = Math.min(y0, y); x1 = Math.max(x1, x); y1 = Math.max(y1, y); }
  return x1 < 0 ? [0, 0, 1, 1] : [x0, y0, x1 - x0 + 1, y1 - y0 + 1];
}
/** Layers cut to the same box and put under each other, as the game expects the frames. */
export function sheet(layers, [x, y, w, h] = bounds(layers)) {
  const o = new Layer(w, h * layers.length);
  layers.forEach((l, n) => { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) { const X = x + i, Y = y + j; if (X < 0 || Y < 0 || X >= l.w || Y >= l.h) continue; const a = (Y * l.w + X) * 4; o.d.set(l.d.subarray(a, a + 4), ((n * h + j) * w + i) * 4); } });
  return o;
}
export function save(root, id, layer) { const [space, name] = id.split(':'), file = path.join(root, 'assets', space, name); fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, png(layer)); }
export function saveJson(root, id, json) { const [space, name] = id.split(':'), file = path.join(root, 'assets', space, 'titles', name + '.json'); fs.mkdirSync(path.dirname(file), { recursive: true }); fs.writeFileSync(file, JSON.stringify(json, null, 2) + '\n'); }
