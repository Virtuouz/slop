// Her face, and the hair that frames it. It is the woman of the first model, drawn anew at four texels to the unit. What makes
// her: wide cheekbones and one long line from them down to a small chin; eyes set far apart under heavy, level lids that cut the
// red iris and rise a little outward; thin brows, high above them; a long slim nose; small full lips of dark plum, closed; one
// dark line of a tear under her left eye; a high forehead between two sweeps of parted hair, with a loose strand at each cheek.
import { place, ramp, sh, mix, outline, wob, SKIN, BLACK, SUN, EMBER, cl } from './kit.mjs';
export const CHIN = 84.4;
/** Half the breadth of her face at a height over the chin. */
export const JAW = outline([[0, .7, 0, 0], [.25, 1.05, 0, 0], [.6, 1.4, 0, 0], [1.2, 1.85, 0, 0], [2.2, 2.4, 0, 0], [3.2, 2.96, 0, 0], [4.2, 3.48, 0, 0], [5.2, 3.92, 0, 0], [6.2, 4.18, 0, 0], [7.4, 4.25, 0, 0], [9.4, 4.2, 0, 0], [11, 4, 0, 0], [12.6, 3.5, 0, 0]]);
// her right eye, outer corner on the left; the other is its mirror
const EYE = ['..cccccccc..', '.cccccccccc.', 'LLLLLLLLcc..', '.LLLLLLLLLLL', '..LkDDDDkLL.', '..vwIPPIwv..', '..vwIPPIws..', '...vwIIvs...', '....ssss....'],
  EX = 3,
  EY = 15;
const BROW = ['..bbbbbbb...', '.b.......bb.'],
  BX = 3,
  BY = 11;
const NOSE = ['........', '.n....n.', '..oooo..'],
  NX = 14,
  NY = 29;
const LIPS = ['...MM..MM...', '..MMMMMMMM..', '.DDDDDDDDDD.', '..mmhhhhmm..', '...mmmmmm...', '.....tt.....', '....tttt....'],
  LX = 12,
  LY = 34;
const KEY = {
  c: [118, 92, 98],
  L: [30, 18, 24],
  k: [96, 78, 80],
  w: [168, 150, 146],
  v: [140, 120, 118],
  D: [108, 16, 28],
  I: [190, 38, 48],
  P: [44, 6, 14],
  s: [122, 96, 98],
  b: [66, 48, 50],
  n: [82, 56, 60],
  o: [126, 106, 104],
  M: [98, 42, 54],
  l: [0, 0, 0],
  D2: [58, 24, 34],
  m: [126, 60, 70],
  h: [148, 82, 88],
  t: [128, 110, 106]
};
const at = (A, x, y) => A[y]?.[x] || '.';
/** Lines of breaking, in units from the middle and over the chin: the tear, and what grows out of it. */
export const TEAR = [[-2.3, 6.9], [-2.25, 5.8], [-2.35, 4.6]],
  CRACK = [[-2.3, 6.9], [-2.1, 5.7], [-2.5, 4.6], [-2, 3.3], [-2.35, 1.9], [-2.1, 1]],
  UP = [[-2.5, 8.4], [-3, 9.8], [-2.5, 11], [-3, 12.6]],
  SIDE = [[-2.5, 4.6], [-3.3, 5], [-4.3, 4.5]],
  MORE = [[[1.1, 12.6], [1.8, 11.3], [1.4, 10.4], [2.4, 9.4], [2.5, 8.6]], [[4.3, 7.2], [3.5, 6.4], [3.8, 5.7], [3, 4.9], [3.1, 4]], [[-3.3, 5], [-3.5, 6.2], [-4.3, 6.8]], [[-2.5, 11], [-1.4, 11.5], [-.9, 12.6]]];
export const near = (x, y, P) => Math.min(...P.slice(1).map((c, i) => {
  const a = P[i],
    t = cl(((x - a[0]) * (c[0] - a[0]) + (y - a[1]) * (c[1] - a[1])) / ((c[0] - a[0]) ** 2 + (c[1] - a[1]) ** 2));
  return Math.hypot(x - a[0] - (c[0] - a[0]) * t, y - a[1] - (c[1] - a[1]) * t);
}));
/** The picture of her face at (X, y): X toward her right, y over the chin. form 1 Bride, 2 Refusal, 3 Eclipsed. */
export const paint = (X, y, form) => {
  const col = Math.floor((4.5 - X) * 4),
    row = Math.floor((12.5 - y) * 4),
    a = Math.abs(X),
    mir = c => col > 17 ? 35 - col : col;
  let c = SKIN;
  const to = (k, t) => c = mix(c, k, cl(t));
  // the planes, soft: temples, the hollow below the cheekbone, light on forehead, cheekbone, chin
  to([112, 92, 94], (a - 2.9) * .3);
  const ho = Math.abs(y - 4.4 + (a - 3.1) * .9);
  if (a > 1.9 && ho < 1.1) to([116, 94, 96], .34 * (1 - ho / 1.1));
  if (a > 2.1 && a < 3.7 && Math.abs(y - 6) < .5) to([196, 180, 170], .26);
  if (a < 1.7 && y > 9.6 && y < 11.6) to([196, 180, 170], .24 * (1 - a / 1.9));
  to([118, 100, 100], (y - 11.2) * .25);
  to([112, 94, 94], (1.5 - y) * .26);
  if (a < .9 && y > .7 && y < 1.8) to([188, 170, 162], .24);
  // about the eyes she is tired
  {
    const e = Math.hypot((a - 2.25) / 1.75, (y - 7.5) / 1.35);
    if (e < 1) to([116, 86, 96], .5 * (1 - e * .7));
  }
  if (X > .2 && X < .62 && y > 5.4 && y < 8.6) to([116, 94, 96], .42);
  if (X < .12 && X > -.3 && y > 5.4 && y < 8.4) to([200, 184, 174], .4);
  let g = 0,
    ch = at(NOSE, col - NX, row - NY);
  if (ch != '.') c = KEY[ch];
  ch = at(LIPS, col - LX, row - LY);
  if (ch != '.') {
    c = ch == 't' ? mix(c, KEY.t, .6) : KEY[ch == 'D' ? 'D2' : ch];
  }
  ch = at(BROW, mir() - BX, row - BY);
  if (ch == 'b') c = KEY.b;
  const eye = at(EYE, mir() - EX, row - EY);
  if (eye != '.') {
    c = eye == 'c' || eye == 's' ? mix(c, KEY[eye], .55) : KEY[eye];
    if ('IDP'.includes(eye) && eye != 'P') g = 1;
  }
  if (form == 1) {
    if (near(X, y, TEAR) < .15 && !'LDIPwk'.includes(eye)) c = mix(c, [46, 20, 28], y > 5 ? .92 : .75);
  } else {
    const L = [CRACK, UP, SIDE, ...(form == 3 ? MORE : [])],
      d = Math.min(...L.map(P => near(X, y, P)));
    if (X < 0 && 'DIP'.includes(eye)) return [...ramp(SUN, eye == 'P' ? 1 : eye == 'I' ? .86 : .6), 1];
    if (!'LDIPkwv'.includes(eye) || eye == '.') {
      if (d < .15) return [...ramp(SUN, .92 - Math.min(.45, Math.abs(y - 7) * .07)), 1];
      if (d < .42) c = mix(c, [58, 30, 32], form == 3 ? .75 : .6);else if (form == 3 && d < .8) c = mix(c, [84, 62, 62], .4);
    }
  }
  // in her last form the light behind the skin shows through it a little
  return form == 3 && !g ? [...sh(c, .64), 1] : [...c, g];
};
export const face = form => place((X, Y, Z, f) => {
  let [r, g, b, l] = paint(X, Y - CHIN, form);
  const k = f == 'north' ? 1 : f == 'down' ? .72 : f == 'up' ? 1 : .86;
  if (f == 'north') return [r, g, b, l];
  const c = mix([r, g, b], SKIN, .6);
  return [...sh(c, k * .94), 0];
});
/** The front of her face, cut by the texel along its outline. */
export const plate = (form, lo = -1, hi = 99) => place((X, Y, Z, f) => {
  const y = Y - CHIN;
  if (f != 'north' || y < lo || y > hi || Math.abs(X) > JAW(y)[0]) return null;
  return paint(X, y, form);
});
const S = [...Array(64)].map((_, i) => {
  const k = Math.sin(i * 91.7) * 43758.5453;
  return k - Math.floor(k);
});
const strand = (i, k = 0) => ramp(BLACK, [.46, .22, .36, .6, .15, .42, .26][((i * 3 + (i >> 2)) % 7 + 7) % 7] + k);
export const scalp = place((x, y, z, f) => {
  const u = f == 'north' || f == 'south' || f == 'up' ? Math.floor(x * 1.6 + 80) : Math.floor(z * 1.6 + 80),
    sheen = Math.exp(-((y - CHIN - 10.2) ** 2) * .8) * .2;
  if (f == 'up' && Math.abs(x) < .3) return [...BLACK[0], 0];
  return [...strand(u, (f == 'up' ? .12 : 0) + (f == 'down' ? -.2 : 0) + sheen), 0];
});
/** Parted in the middle: two sweeps off a high forehead, and one loose strand down each cheek. */
export const hairline = place((x, Y, z, f) => {
  if (f != 'north') return null;
  const y = Y - CHIN,
    a = Math.abs(x),
    s = x < 0 ? 1 : 0,
    E = [[0, 12.5], [1.2, 12], [2.5, 11.1], [3.4, 10], [3.9, 8.6], [4.25, 7], [5, 5]];
  let i = E.findIndex(p => p[0] > a);
  i = Math.max(1, i);
  const t = (a - E[i - 1][0]) / (E[i][0] - E[i - 1][0]),
    e = E[i - 1][1] + (E[i][1] - E[i - 1][1]) * t + (S[Math.floor(x * 4 + 40)] - .5) * .3;
  if (a > 5.2 - Math.max(0, y - 12) * 1.6 || y > 13.4) return null;
  if (y > e) {
    const q = y + a * 1.05;
    return [...(y < e + .25 && y > 8.6 ? ramp(EMBER, .45 - a * .1) : strand(Math.floor(q * 1.7 + s * 3), a < .25 ? -.2 : .02)), y < e + .25 && y > 8.6 && a > .5 ? 1 : 0];
  }
  const P = s ? [[2.6, 11.2], [3.7, 9.2], [3.85, 7], [3.2, 4], [3, 1.4]] : [[2.8, 11], [3.8, 9], [3.95, 6.2], [3.5, 3.6], [3.9, -.4]],
    d = near(a, y, P);
  return d < (y > 4 ? .2 : .14) ? [...strand(4, y > 5 ? .05 : -.05), 0] : null;
});
