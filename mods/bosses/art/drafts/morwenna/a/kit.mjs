// Building blocks and painters of "The Same Bride, Finished". A painter is (face, w, h, rng, cube) => (x, y) =>
// [r, g, b, glow] or null for a hole.
import { FACES } from '../../../../../mob-affixes/art/scripts/lib.mjs';
import { Fine } from '../../../scripts/aveline_lib.mjs';
export { Fine, FACES };
export const cl = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v)),
  mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t),
  sh = (c, k) => c.map(v => v * k);
export const add = (a, b) => a.map((v, i) => v + b[i]),
  sub = (a, b) => a.map((v, i) => v - b[i]),
  mul = (a, k) => a.map(v => v * k),
  dot = (a, b) => a.reduce((n, v, i) => n + v * b[i], 0),
  len = a => Math.hypot(...a),
  unit = a => mul(a, 1 / (len(a) || 1)),
  cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]],
  mid = (a, b, t = .5) => a.map((v, i) => v + (b[i] - v) * t);
const hash = (x, y, s) => {
  let t = Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(s | 0, 1442695041) | 0;
  t = Math.imul(t ^ t >>> 13, 1274126177);
  return ((t ^ t >>> 16) >>> 0) / 4294967296;
};
/** Smooth waves without a grid, 0..1. */
export const wob = (x, y, s) => {
  const X = Math.floor(x),
    Y = Math.floor(y),
    u = x - X,
    v = y - Y,
    k = t => t * t * (3 - 2 * t),
    a = k(u),
    b = k(v);
  return (hash(X, Y, s) * (1 - a) + hash(X + 1, Y, s) * a) * (1 - b) + (hash(X, Y + 1, s) * (1 - a) + hash(X + 1, Y + 1, s) * a) * b;
};
export const ramp = (R, t) => {
  t = cl(t) * (R.length - 1);
  const i = Math.min(R.length - 2, Math.floor(t));
  return mix(R[i], R[i + 1], t - i);
};
// ---- colors: black that is warm, never violet; the light of an eclipse from white-gold to red; ash skin
/** Thread that holds a little of the sun: copper by day, at night the only line that draws her. */
export const EMBER = [[92, 34, 22], [140, 60, 34], [190, 100, 54], [226, 148, 86]];
export const BLACK = [[15, 12, 13], [26, 22, 23], [41, 35, 36], [60, 51, 51], [86, 74, 71]],
  RED = [[40, 8, 13], [76, 15, 21], [116, 26, 29], [158, 42, 38], [196, 72, 50]],
  SUN = [[92, 18, 24], [168, 38, 34], [226, 92, 46], [248, 174, 88], [255, 226, 164], [255, 246, 220]],
  GOLD = [[88, 58, 38], [146, 106, 64], [204, 166, 104], [240, 214, 160], [255, 242, 212]],
  LACE = [[92, 82, 76], [138, 126, 114], [182, 168, 150], [214, 202, 182], [238, 230, 212]],
  SKIN = [164, 149, 141];
// ---- shapes
/** Angles (applied x, y, z) of three columns. */
const euler = (X, Y, Z) => {
  const D = 180 / Math.PI;
  return [Math.atan2(Y[2], Z[2]) * D, Math.asin(cl(-X[2], -1, 1)) * D, Math.atan2(X[1], X[0]) * D];
};
/** A smooth curve through points, n steps between each two. */
export const curve = (P, n) => {
  const o = [];
  for (let i = 0; i + 1 < P.length; i++) for (let k = 0; k < n; k++) {
    const t = k / n,
      [a, b, c, d] = [-1, 0, 1, 2].map(j => P[cl(i + j, 0, P.length - 1)]);
    o.push(b.map((_, q) => .5 * (2 * b[q] + (c[q] - a[q]) * t + (2 * a[q] - 5 * b[q] + 4 * c[q] - d[q]) * t * t + (3 * b[q] - a[q] - 3 * c[q] + d[q]) * t * t * t)));
  }
  return [...o, P.at(-1)];
};
let jit = 0;
/** A box that runs from a down to b. `side` is roughly where its own +x points. size: [across, thick]; over: how much longer
 * than the way, on both ends together. Its own up points to a, its +z is x cross y. */
export const span = (m, b_, a, b, side, [w, t], mat, o = {}) => {
  const Y = unit(sub(a, b));
  let X = unit(sub(side, mul(Y, dot(side, Y))));
  // straight along z the three angles are no longer told apart: turn it a hair
  if (Math.abs(X[2]) > .9999) X = unit(sub(add(X, [.02, .02, 0]), mul(Y, dot(add(X, [.02, .02, 0]), Y))));
  const Z = cross(X, Y),
    l = len(sub(a, b)) + (o.over ?? .3),
    c = mid(a, b);
  m.cube(b_, [c[0] - w / 2, c[1] - l / 2, c[2] - t / 2], [w, l, t], mat, {
    rot: euler(X, Y, Z),
    px: 2,
    inflate: (jit = (jit + 1) % 7) * .006,
    ...o,
    up: undefined
  });
  return Z;
};
/** A round limb from a to b: two crossed boxes for each step, r(t) = [half across, half deep]. */
export const limb = (m, b_, a, b, side, n, r, mat, o = {}) => {
  for (let i = 0; i < n; i++) {
    const p = mid(a, b, i / n),
      q = mid(a, b, (i + 1) / n),
      [w, d] = r((i + .5) / n);
    span(m, b_, p, q, side, [w * 2, d * 1.3], mat(i, n), o);
    span(m, b_, p, q, side, [w * 1.36, d * 2], mat(i, n), o);
  }
};
/** A net of cloth: P[i][j] points, i along, j across. One flat box for each cell, bone(i). */
export const net = (m, P, bone, mat, {
  t = .5,
  px = 2,
  over = 1.2,
  wide = .8,
  skip = () => false
} = {}) => {
  for (let i = 0; i + 1 < P.length; i++) for (let j = 0; j + 1 < P[0].length; j++) {
    if (skip(i, j)) continue;
    const A = mid(P[i][j], P[i][j + 1]),
      B = mid(P[i + 1][j], P[i + 1][j + 1]),
      X = add(sub(P[i][j + 1], P[i][j]), sub(P[i + 1][j + 1], P[i + 1][j]));
    const w = Math.max(len(sub(P[i][j + 1], P[i][j])), len(sub(P[i + 1][j + 1], P[i + 1][j]))) + wide;
    span(m, bone(i, j), A, B, X, [w, t], mat(i, j, w), {
      px,
      over
    });
  }
};
/** Paint by place on a strip: fn(u, v, front): u 0..1 along its own +x, v downward, front: the face against its +z. */
export const cloth = (fn, thin = false) => (f, w, h, r, c) => (x, y) => {
  if (f == 'up' || f == 'down') return thin ? null : fn((x + .5) / w, f == 'up' ? .01 : .99, f, c);
  const v = (y + .5) / h;
  if (f == 'north') return fn(1 - (x + .5) / w, v, f, c);
  if (f == 'south') return fn((x + .5) / w, v, f, c);
  return thin ? null : fn(f == 'east' ? .985 : .015, v, f, c);
};
/** Paint by the place of the texel on a body that is not turned. */
export const place = fn => (f, w, h, r, c) => {
  const q = FACES[f].c;
  return (i, j) => {
    const a = (i + .5) / w,
      b = (j + .5) / h,
      p = [0, 1, 2].map(k => c.from[k] + c.size[k] * (q[0][k] + (q[1][k] - q[0][k]) * a + (q[3][k] - q[0][k]) * b));
    return fn(...p, f, i, j);
  };
};
/** Rows of [height, half breadth, depth to the front, to the back]. */
export const outline = K => y => {
  let i = K.findIndex(k => k[0] >= y);
  if (i <= 0) return (i < 0 ? K.at(-1) : K[0]).slice(1);
  const a = K[i - 1],
    b = K[i],
    t = (y - a[0]) / (b[0] - a[0]),
    s = t * t * (3 - 2 * t) * .5 + t * .5;
  return [1, 2, 3].map(j => a[j] + (b[j] - a[j]) * s);
};
/** A body from an outline, corners cut. */
export const round = (m, b, O, y0, y1, step, mat, {
  cx = 0,
  cz = 0,
  k = 1
} = {}) => {
  for (let y = y0; y < y1 - .01; y += step) {
    const [hw, f, bk] = O(y + step / 2),
      w = hw * 2 * k,
      d = (f + bk) * k,
      z = cz + (bk - f) / 2 * k;
    for (const [p, q] of w > 8 ? [[1, .62], [.86, .84], [.66, 1]] : [[1, .62], [.68, 1]]) m.cube(b, [cx - w * p / 2, y, z - d * q / 2], [w * p, step, d * q], mat, {
      px: 2
    });
  }
};
// ---- painters
/** Black satin that follows a body, embroidered in white-gold: ribs that curl from the breastbone like vines. */
export const satin = (O, {
  ribs = false,
  cx = 0,
  cz = 0,
  plain = false,
  cloth = 0
} = {}) => place((x, y, z, f) => {
  const [hw, fr, bk] = O(y),
    X = (x - cx) / hw,
    Z = z - cz < 0 ? (z - cz) / fr : (z - cz) / bk,
    a = Math.atan2(X, -Z),
    s = Math.abs(a) / Math.PI,
    ax = Math.abs(a);
  let t = .56 - s * .34 + (X > 0 ? .05 : -.03);
  const u = ((a / Math.PI * 7 + .5) % 1 + 1) % 1;
  t += u < .12 ? -.13 : u < .5 ? .05 : 0;
  if (f == 'up') t += .1;
  if (f == 'down') t -= .25;
  if (ribs && f != 'up' && f != 'down' && z < cz + .5) {
    const q = Math.abs(x - cx),
      end = (y > 76 ? 3.6 : 5.6) + .6 * Math.sin(y * 1.85);
    if (q < .5) return [...ramp(EMBER, .9 - .3 * (Math.floor(y * 2) % 4 == 0)), 1];
    const r = ((y + q * q * .13 - q * .3) % 4 + 4) % 4;
    if (q < end && r < .55) return [...ramp(GOLD, .84 - q * .075), 0];
    if (q < end && r < 1.1) return [...BLACK[0], 0];
    if (Math.abs(q - end) < .4 && r < 1.5) return [...ramp(EMBER, .55), 1];
  }
  return [...(cloth ? sh([112, 104, 100], .62 + t * .75) : ramp(BLACK, t)), 0];
});
/** Plain satin for boxes that are turned: one soft light along the limb, a seam, sometimes a gold edge. */
export const sleeve = ({
  edge = 0,
  lace = 0,
  k = 0,
  cloth = 0
} = {}) => (f, w, h) => (x, y) => {
  const u = (x + .5) / w,
    v = (y + .5) / h;
  let t = .5 + k - .55 * Math.abs(u - .4) + (f == 'up' ? .1 : f == 'down' ? -.2 : 0);
  if ((y + (x >> 1)) % 9 == 0) t -= .12;
  if (edge && y >= h - edge) return [...ramp(GOLD, y == h - 1 ? .75 : .3), 0];
  if (lace && f != 'up' && f != 'down') {
    const c = x - (w >> 1),
      q = (y % 8 + 8) % 8;
    if (w > 3 && c == 0 && (q == 3 || q == 5) || w > 3 && Math.abs(c) == 1 && q == 4) return [...ramp(GOLD, .74), 0];
    if (w > 3 && c == 0 && q == 4) return [...RED[3], 0];
    if ((Math.abs(c) + q) % 8 == 0) t += .22;
  }
  return [...(cloth ? sh([112, 104, 100], .62 + t * .75) : ramp(BLACK, t)), 0];
};
export const metal = (k = 0) => (f, w, h) => (x, y) => [...ramp(GOLD, .62 + k - .4 * (y + .5) / h + (y == 0 || x == 0 ? .22 : 0) - (w > 2 && x == w - 1 ? .22 : 0) - (f == 'down' ? .3 : 0)), 0];
/** Skin: ash, smooth, darker toward the edges. nail: the last texels are dark. */
export const skin = ({
  k = 1,
  nail = 0,
  base = SKIN,
  wet = 0
} = {}) => (f, w, h) => (x, y) => {
  const v = (y + .5) / h,
    u = (x + .5) / w;
  let c = sh(base, k * (1.02 - .13 * Math.abs(u - .4) * 2) * (f == 'down' ? .72 : f == 'east' || f == 'west' ? .9 : 1));
  if (nail && y >= h - nail && f != 'south') c = mix(c, [52, 40, 42], .75);
  if (wet) c = mix(c, [38, 34, 38], cl((v - (1 - wet)) / wet) * .85);
  return [...c, 0];
};
/** Skin of the drowned: gray, sinews drawn along the arm. */
export const drowned = ({
  nail = 0,
  wet = 0
} = {}) => (f, w, h) => (x, y) => {
  const v = (y + .5) / h,
    u = (x + .5) / w;
  let k = 1.05 - .5 * Math.abs(u - .38);
  if (w > 3 && (x + Math.round(Math.sin(y * .21) * 1.2)) % 4 == 2) k *= .84;
  if (f == 'down') k *= .65;
  let c = sh([146, 140, 138], k);
  if (nail && y >= h - nail) c = [60, 50, 50];
  if (wet) c = mix(c, [26, 22, 26], cl((v - (1 - wet)) / wet) * .92);
  return [...c, 0];
};
/** Long black hair: broad strands with a soft gray sheen. s0, s1: place along the whole lock, for the sheen and thin ends. */
export const hair = ({
  seed = 1,
  s0 = 0,
  s1 = 1,
  fray = 0,
  k = 0
} = {}) => (f, w, h) => {
  const L = [...Array(w)].map((_, i) => [.5, .24, .38, .66, .16, .42, .27, .58, .13][(i * 4 + seed) % 9]),
    e = [...Array(w)].map((_, i) => h * (1 - fray * (.1 + .9 * hash(i, 2, seed))));
  return (x, y) => {
    if ((f == 'up' || f == 'down') && fray) return null;
    if (y >= e[x]) return null;
    const s = s0 + (s1 - s0) * (y + .5) / h,
      b = Math.exp(-(((s * 3.1 + seed * .13) % 1 - .35) ** 2) * 30);
    return [...ramp(BLACK, L[cl(x + Math.round(Math.sin(y * .1 + seed) * .7), 0, w - 1)] * .9 + k + b * .24 - (f == 'down' ? .1 : 0) - .1 * Math.abs((x + .5) / w - .45)), 0];
  };
};
/** Thorn wood: hair that hardened. t: 0 at the root, 1 at the tip, where the sun has scorched it gold. */
export const thorn = (a = 0, b = 1) => (f, w, h) => (x, y) => {
  const t = b + (a - b) * (y + .5) / h;
  if (t > .45 && x == 0 && f != 'up' && f != 'down') return [...ramp(EMBER, t - .4), 1];
  let k = .44 - x / w * .3 + (x == 0 ? .22 : 0);
  if ((y + x * 2) % 7 == 0) k -= .16;
  let c = ramp(BLACK, k);
  if (t > .5) c = mix(c, ramp(SUN, .08 + k * .75), cl((t - .5) * 2));
  if (f == 'down') c = sh(c, .7);
  return [...c, 0];
};
/** Lace: a drawn net of fine threads with small suns in it. (S, T) in units on the whole veil, len its length, half its half width. */
export const lace = (at, {
  len: L,
  half,
  burn = 0,
  torn = () => 0
}) => cloth((u, v) => {
  const [S, T] = at(u, v),
    H = half(T),
    e = H - Math.abs(S);
  if (e < 0) return null;
  const q = torn(S, T);
  if (q > 0) return null;
  const x = Math.floor(S * 2 + 400),
    y = Math.floor(T * 2),
    t = T / L;
  const fold = .62 + .2 * Math.sin(S * .8) + .1 * Math.sin(S * .31 + 1);
  let c = ramp(LACE, fold + .12 - t * .25);
  c = mix(c, [52, 41, 38], cl(t * 1.15 - .42 + burn) * .8);
  const edge = e < .5 ? 1 : e < 1 ? .55 : 0,
    sc = e < 2.6 && (y + (x >> 1)) % 6 < 1;
  if (edge == 1 || q > -.6 && burn) return [...(burn && q > -.6 ? ramp(SUN, .2) : sh(c, 1.15)), 0];
  if (edge || sc) return [...sh(c, .85), 0];
  const X = (S + 300) % 11 - 5.5,
    Y = (T + Math.floor((S + 300) / 11) % 2 * 7) % 14 - 7,
    d = Math.hypot(X, Y),
    an = Math.atan2(Y, X);
  if (d < 1.3) return [...sh(c, .62), 0];
  if (d < 2.1) return [...sh(c, 1.12), 0];
  if (d < 3.8 && Math.abs(Math.sin(an * 4)) < .34) return [...c, 0];
  if (t < .09 || Math.abs(x % 6 - 3) + Math.abs((y + Math.floor(x / 6) % 2 * 3) % 6 - 3) > 2) return [...sh(c, .92), 0];
  return null;
}, true);
/** Corona rays in thread: e units from the edge, X units along it. Null where there is only cloth. Long and short, thinning. */
export const rays = (e, X, {
  k = 1,
  step = 2.5,
  glow = 0,
  seed = 0
} = {}) => {
  if (e < .55) return [...ramp(GOLD, .55), 0];
  if (e < 1.05) return [...BLACK[0], 0];
  if (e < 1.6) return [...ramp(GOLD, .9), glow];
  const n = Math.floor(X / step + 500),
    x = X / step + 500 - n,
    H = k * [25, 7, 13, 5, 19, 8, 11, 4.5, 16, 6][(n + seed) % 10],
    a = Math.abs(x - .5) * step,
    s = e / H,
    arc = 1.7 + 1.5 * Math.sin(x * Math.PI);
  if (Math.abs(e - arc) < .3 && a > .3) return [...ramp(GOLD, .6), 0];
  if (e >= H) return e < H + 1.1 && H > 9 * k && a < .3 && e > H + .5 ? [...ramp(SUN, .3), 0] : null;
  if (a > (s < .16 ? .75 : .29)) return null;
  return [...ramp(SUN, .95 - s * .8), s < .4 ? glow : 0];
};
