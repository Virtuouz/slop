// Morwenna A from #517. The Refusal alone wears the raised train.
// 16 units per block, facing -Z. The sun is drawn by the effects engine.
import * as K from './kit.mjs';
import { face, plate, scalp, hairline, CHIN, JAW } from './head.mjs';
const {
  Fine,
  cl,
  mix,
  sh,
  add,
  sub,
  mul,
  len,
  unit,
  cross,
  mid,
  wob,
  ramp,
  span,
  limb,
  net,
  cloth,
  round,
  outline,
  satin,
  sleeve,
  metal,
  skin,
  drowned,
  hair,
  thorn,
  lace,
  rays,
  curve,
  BLACK,
  RED,
  SUN,
  GOLD,
  EMBER
} = K;
const D = Math.PI / 180;
export const TORSO = outline([[44, 8.2, 3.8, 4.6], [47, 9.4, 4.1, 5.9], [50.5, 9.9, 4.2, 6.2], [54, 9.1, 4.1, 5.3], [57, 7.3, 3.8, 4], [60, 5.8, 3.4, 3.1], [62, 5.5, 3.3, 2.9], [64.5, 6, 3.6, 3.2], [67, 6.7, 4.3, 3.7], [69.5, 7.2, 5.1, 4.1], [71.5, 7.4, 5.3, 4.3], [74, 7.6, 4.8, 4.4], [76.5, 7.5, 3.9, 4.2], [79, 6, 2.9, 3.5], [81, 3.4, 2.5, 2.9]]);
export const LEG = outline([[0, 1.6, 3.4, 1.6], [2, 1.4, 1.9, 1.5], [6, 1.7, 1.7, 1.9], [12, 2.3, 2.2, 3], [18, 2.8, 2.5, 3.8], [23, 2.6, 2.7, 3], [27, 2.7, 3.2, 2.6], [33, 3.5, 3.5, 3.2], [40, 4.4, 3.9, 4.2], [46, 4.7, 4, 5.4]]);
/** form 1 or 2. plain: the figure alone, in a closed black dress without gown and ornament. */
export function build(form = 1, {
  plain = false
} = {}) {
  const m = new Fine('morwenna_a_' + form, 1024, 768, 517),
    two = form == 2;
  const B = (n, p, v, r) => {
      m.bone(n, p, v, r);
      return n;
    },
    C = (b, c, s, mat, o = {}) => m.cube(b, c.map((v, i) => v - s[i] / 2), s, mat, o);
  const bar = (b, a, e, t, mat, o = {}) => span(m, b, e, a, o.side || [1, 0, .01], [t, o.d ?? t], mat, o);
  const path = (b, P, t0, t1, mat, o = {}) => P.slice(1).forEach((p, i) => {
    const n = P.length - 1,
      t = t0 + (t1 - t0) * i / Math.max(1, n - 1);
    bar(typeof b == 'function' ? b(i) : b, P[i], p, Math.max(.5, Math.round(t * 2) / 2), mat(i / n, (i + 1) / n), o);
  });
  B('root', null, [0, 0, 0]);
  B('body', 'root', [0, 58, 1], two ? [-3, 0, 0] : [0, 0, 0]);
  B('chest', 'body', [0, 60, 1], two ? [-5, -7, 4] : [0, -6, 2.5]);
  B('neck', 'chest', [0, 79, .6], two ? [4, 3, -3] : [2, 0, -3]);
  B('head', 'neck', [0, 84, .6], two ? [-2, 5, -5] : [5, 8, -7]);
  // ---------------------------------------------------------------- body
  round(m, 'body', TORSO, plain ? 44 : 54, 60, 2, satin(TORSO, {
    plain: true,
    cloth: plain
  }), {
    cz: 0
  });
  round(m, 'chest', TORSO, 60, 80, 2, satin(TORSO, {
    ribs: !plain,
    cloth: plain
  }));
  for (const s of [-1, 1]) span(m, 'chest', [s * 3.2, 81.6, .4], [s * 9.4, 78.2, .4], [0, 0, -1], [6.4, 2.5], sleeve({
    k: .06,
    cloth: plain
  }));
  const col = sleeve({
    lace: plain ? 0 : 1,
    cloth: plain
  });
  C('neck', [0, 82.4, .7], [4.5, 5, 4.5], col, {
    px: 2
  });
  C('neck', [0, 80.6, .7], [6, 2, 5.5], plain ? col : sleeve({
    edge: 1
  }), {
    px: 2
  });
  C('neck', [0, 83.4, .6], [3.6, 5, 3.6], skin({
    k: .8
  }), {
    px: 2.5
  });
  if (!plain) {
    C('neck', [0, 84.4, .7], [5, .5, 5], metal(.1), {
      px: 2
    });
    // the sash, a clasp like a small eclipse
    for (const [w, d] of [[12.5, 5.5], [9.5, 7.5]]) {
      C('body', [0, 61, -.2], [w, 2.5, d], sleeve({
        k: .12
      }), {
        px: 2
      });
      C('body', [0, 59.6, -.2], [w, .5, d], metal(-.1), {
        px: 2
      });
      C('body', [0, 62.4, -.2], [w, .5, d], metal(), {
        px: 2
      });
    }
    C('body', [0, 61, -4.2], [3.5, 3.5, .5], metal(.1), {
      px: 2,
      rot: [0, 0, 45]
    });
    C('body', [0, 61, -4.5], [2, 2, .5], () => () => [14, 10, 12, 0], {
      px: 2,
      rot: [0, 0, 45]
    });
  }
  // ---------------------------------------------------------------- head
  B('hair_back', 'head', [0, CHIN + 9, 5]);
  B('hair_back_2', 'hair_back', [0, 72, 8]);
  const H = 'head',
    F = face(form);
  m.cube(H, [-4.5, CHIN, -4.85], [9, 12.5, .25], plate(form), {
    px: 4,
    name: 'face'
  });
  for (const [y0, y1, z] of [[0, .5, -4.4], [.5, 1.25, -4.5], [1.25, 2.25, -4.55], [2.25, 3.25, -4.6], [3.25, 4.25, -4.6], [4.25, 5.5, -4.6], [5.5, 12.5, -4.6]]) {
    const w = Math.floor(JAW((y0 + y1) / 2 - .1)[0] * 4) / 2 - .25;
    m.cube(H, [-w / 2, CHIN + y0, z], [w, y1 - y0, y1 > 5 ? 5 : 4.4], F, {
      px: 4
    });
  }
  m.cube(H, [-.375, CHIN + 5.25, -5.25], [.75, 2.75, .5], F, {
    px: 4,
    name: 'nose'
  });
  m.cube(H, [-.5, CHIN + 4.75, -5.5], [1, .75, .75], F, {
    px: 4,
    name: 'nose'
  });
  m.cube(H, [-1, CHIN + 3, -5], [2, 1, .25], F, {
    px: 4,
    name: 'lips'
  });
  C(H, [0, CHIN + 7, 1.6], [9.6, 9.6, 8.4], scalp, {
    px: 2.5
  });
  C(H, [0, CHIN + 12.2, .2], [8.8, 1.6, 8.8], scalp, {
    px: 2.5
  });
  C(H, [0, CHIN + 13.2, .6], [6.4, .8, 6.4], scalp, {
    px: 2.5
  });
  C(H, [0, CHIN + 2.4, 2.6], [7.6, 3.6, 5.6], scalp, {
    px: 2.5
  });
  m.cube(H, [-5.5, CHIN - 1, -5.05], [11, 14.5, 0], hairline, {
    px: 4,
    name: 'hairline'
  });
  for (const s of [-1, 1]) {
    const n = 'hair_' + (s < 0 ? 'left' : 'right');
    B(n, H, [s * 4.6, CHIN + 8, -1]);
    B(n + '_2', n, [s * 6.4, 74, -4]);
    C(H, [s * 4.9, CHIN + 7, -.2], [.8, 10, 4.4], scalp, {
      px: 2.5
    });
    const L = two ? [[[4.9, 8, -3.6], [5.4, 1, -4.4], [7, -6, -5.8], [8.6, -14, -6.4], [11.4, -21, -6], [15.4, -26, -5.4]], [[5.2, 7, -.6], [7, 1, 1], [10.4, -4, 4], [15, -8, 6.6], [20, -9.6, 8.6], [25.4, -9, 10]], [[5, 4, 2], [7.6, -3, 4], [11.4, -10, 7], [16.4, -16, 10], [22, -19.6, 13], [28, -21, 15]]] : [[[4.9, 8, -3.6], [5, 1, -4.2], [5.4, -6, -5], [5.6, -14, -6.3], [5.2, -22, -5], [4.8, -29, -4.6]], [[5.2, 7, -.6], [6.4, 0, 1], [8.6, -6, 4], [11, -15, 5.6], [12, -26, 6.4], [12.6, -37, 7.4]], [[5, 4, 2], [6.4, -4, 4], [8, -14, 6.6], [9, -26, 7.6], [9, -38, 9], [9.4, -47, 10]]];
    if (plain) L.length = 0;
    L.forEach((P, k) => {
      const Q = P.map(([x, y, z]) => [x * s, CHIN + y, z]);
      Q.slice(1).forEach((q, i) => span(m, i < 2 ? n : n + '_2', Q[i], q, [1, 0, .01], [[2.5, 3, 3, 2.5, 2][i] - (k ? 0 : .5), 1], hair({
        seed: 3 + k * 4 + s,
        s0: i / 5,
        s1: (i + 1) / 5,
        fray: i == 4 ? .6 : 0
      }), {
        px: 2,
        over: 1
      }));
    });
  }
  {
    const Y = plain ? [[92, 5], [88, 5.6], [84, 6], [80, 6.4], [75, 6.6]] : two ? [[92, 5], [82, 10], [72, 16], [64, 23], [60, 31]] : [[92, 5], [80, 6.8], [66, 8.4], [52, 9.6], [40, 11.4]];
    net(m, Y.map(([y, z], i) => [-1, -.34, .34, 1].map(k => [k * (4.4 + i * (plain ? .1 : two ? 4.4 : 1.5)), y, z - Math.abs(k) * 1.4])), i => i < 2 ? 'hair_back' : 'hair_back_2', (i, j) => hair({
      seed: j * 3 + 1,
      s0: i / 4,
      s1: (i + 1) / 4,
      fray: i == 3 ? .55 : 0
    }), {
      t: 1
    });
  }
  if (!plain) {
    // ---------------------------------------------------------------- crown: a wreath of thorn, silver-gold spires, branches with lanterns
    B('crown', H, [0, CHIN + 12.4, 1]);
    B('crown_fine', 'crown', [0, CHIN + 12.4, 1]);
    const ring = [...Array(11)].map((_, i) => {
      const a = (i / 10 * 2 - 1) * 150 * D;
      return [Math.sin(a) * 5.5, CHIN + 13 + (i % 2 ? .4 : -.2) - Math.abs(a) * .5, .2 - Math.cos(a) * 5.5];
    });
    ring.slice(1).forEach((p, i) => bar('crown', ring[i], p, 1, thorn(.1, .5), {
      px: 2
    }));
    for (const [x, h, z] of [[0, 8, -5.6], [2, 5, -5.3], [-2, 5.5, -5.3], [3.9, 3.5, -4.2], [-3.9, 3, -4.2]]) {
      span(m, 'crown', [x * 1.25, CHIN + 13 + h, z + 1], [x, CHIN + 12.8 - Math.abs(x) * .15, z], [1, 0, 0], [1, .5], metal(.12), {
        px: 2
      });
    }
    C('crown', [0, CHIN + 13, -6], [1.5, 1.5, .5], () => (x, y) => [...(x + y == 2 ? RED[4] : RED[2]), 0], {
      px: 2,
      rot: [0, 0, 45]
    });
    const BR = [
    // each branch bends about the sun: hair at its root, thorn wood, scorched at the tip
    [[4, 10, 2], [9, 15, 4], [13.5, 23, 5], [15, 32, 5], [13, 41, 4]], [[4.6, 8, 2], [12, 11, 5], [20, 17, 7], [25.5, 26, 7], [27, 36, 5]], [[4.8, 6, 2], [13, 6.5, 4], [23, 9, 5], [32, 15, 4], [38, 24, 2]]];
    const tip = {};
    for (const s of [-1, 1]) BR.forEach((R, k) => {
      const g = two ? 1.16 + .1 * k : 1,
        un = s > 0 ? [1, .9, 1.06][k] : [1.05, 1.05, .88][k],
        P = curve(R.map(([x, y, z], i) => [x * s * (i ? g * un : 1), CHIN + y * (i ? g * un : 1) + (two && i > 2 ? 2 : 0), z - (two ? i * 1.2 : 0)]), 2);
      path('crown', P, 2, .5, (a, b) => a < .12 ? hair({
        seed: k + 2
      }) : thorn(a, b));
      tip[k + ',' + s] = P[5];
      P.slice(1, 8).forEach((p, i) => {
        if (i % 2 || i == 6) return;
        const w = i % 4 ? 1 : -1;
        const o = mid(p, P[i + 2], .4),
          d = unit(sub(P[i + 2], p)),
          q = w,
          l = (two ? 3.6 : 2.8) * (1 - i * .07);
        bar('crown_fine', o, add(o, mul(unit([d[0] * .5 - d[1] * q * s, d[1] * .5 + d[0] * q * s, -.35]), l)), .5, thorn(.15 + i * .1, .6 + i * .1));
      });
    });
    // lanterns: small cages. flame_<n> is empty: a point of light that swings late and gutters is added by the game
    const glass = (f, w, h) => (x, y) => f == 'up' || f == 'down' ? [...RED[0], 0] : [...ramp(SUN, .5 - .3 * Math.abs((y + .5) / h - .55) - (x == 0 || x == w - 1 ? .18 : 0)), 1],
      link = (f, w, h) => (x, y) => y % 4 == 3 ? null : [...ramp(GOLD, y % 4 == 1 ? .6 : .3), 0];
    [['1,-1', 11], ['2,-1', 6], ['0,-1', 7], ['1,1', 7], ['2,1', 12], ['0,1', 9]].forEach(([k, l], i) => {
      const [x, y, z] = tip[k],
        n = 'lantern_' + i,
        sw = two ? [k.endsWith('-1') ? -3 : 3, 0, 2] : [0, 0, 0],
        e = [x + sw[0], y - l, z + sw[2]];
      B(n, 'crown', [x, y, z]);
      B('flame_' + i, n, add(e, [0, -2, 0]));
      span(m, n, [x, y, z], e, [1, 0, 0], [.5, .5], link, {
        px: 2
      });
      C(n, add(e, [0, -.4, 0]), [2.5, .5, 2.5], metal(), {
        px: 2
      });
      C(n, add(e, [0, -2, 0]), [1.5, 3, 1.5], glass, {
        px: 2
      });
      C(n, add(e, [0, -3.7, 0]), [2.5, .5, 2.5], metal(-.1), {
        px: 2
      });
    });
    // ---------------------------------------------------------------- veil: pale lace under the crown, smoked dark where it nears the water
    {
      const R = two ? [[97, 4.4, 4.4], [91, 10, 8.6], [82, 18, 14], [74, 26, 22], [70, 33, 32], [74, 38, 42]] : [[97, 4.4, 4.4], [90, 9.5, 7.6], [79, 17, 9.6], [64, 21.5, 12.5], [47, 25, 17], [29, 28, 23], [12, 31, 31]],
        len_ = [0];
      R.slice(1).forEach((r, i) => len_.push(len_[i] + Math.hypot(r[0] - R[i][0], r[2] - R[i][2])));
      const L = len_.at(-1);
      const P = R.map(([y, hw, z], i) => [-1, -.5, 0, .5, 1].map(k => [k * hw + (two ? i * i * .9 : 0), y - Math.abs(k) * .6 * i + (two ? k * i * 1.1 : 0), z - Math.abs(k) ** 2 * (2 + i * 1.1)]));
      const half = T => {
        let i = len_.findIndex(l => l >= T);
        i = Math.max(1, i < 0 ? R.length - 1 : i);
        const t = (T - len_[i - 1]) / (len_[i] - len_[i - 1]);
        return R[i - 1][1] + (R[i][1] - R[i - 1][1]) * t + .3;
      };
      if (two) R.length = 6;
      R.slice(1).forEach((_, i) => B(i ? 'veil_' + (i + 1) : 'veil', i ? i > 1 ? 'veil_' + i : 'veil' : H, P[i][2]));
      net(m, P, i => i ? 'veil_' + (i + 1) : 'veil', (i, j, w) => lace((u, v) => {
        const a = R[i][1] * (1 - v) + R[i + 1][1] * v;
        return [(j - 2) * a * .5 + (u - .5) * w + a * .25, len_[i] + (len_[i + 1] - len_[i]) * v];
      }, {
        len: L,
        half,
        burn: two ? .42 : 0,
        torn: two ? (S, T) => T - L * .74 + Math.max(0, Math.abs(S) - 14) * .9 + wob(S * .22, 1, 4) * 9 + wob(S * .7, 2, 5) * 6 - (T > L * .45 && wob(S * .2, T * .13, 9) > .74 ? -99 : 0) : () => -9
      }), {
        t: 0,
        over: .6,
        wide: .2
      });
    }
  }
  // ---------------------------------------------------------------- arms
  const ARMS = plain ? {
    right: [[8.2, 77, .8], [12.4, 63.4, 1.4], [16.4, 51.4, -.8]],
    left: [[-8.2, 77, .8], [-12.4, 63.4, 1.4], [-16.4, 51.4, -.8]]
  } : two ? {
    right: [[8.2, 77, .8], [20, 85.5, 0], [29.5, 94.5, -5]],
    left: [[-8.2, 77, .8], [-20.6, 70, -2], [-31.5, 76.5, -8.5]]
  } : {
    right: [[8.2, 77, .8], [16.2, 65.4, -.6], [24.6, 62, -10.6]],
    left: [[-8.2, 77, .8], [-18.6, 66.6, .6], [-29.4, 59.4, -3]]
  };
  /** A hand. d: where the fingers point, n: where the palm faces, th: +1 when the thumb lies on d cross n. curl: for each finger. */
  const hand = (b, fine, W, d, n, th, {
    s = 1,
    curl = [8, 12, 18, 26],
    spread = 1,
    mat = skin,
    ring = false,
    nails = 1,
    thumb = .7,
    px = 2
  } = {}) => {
    d = unit(d);
    n = unit(sub(n, mul(d, K.dot(n, d))));
    const t = mul(unit(cross(d, n)), th),
      P = (l, o, q = 0) => add(W, add(mul(d, l * s), add(mul(t, o * s), mul(n, q * s)))),
      seg = (b_, a, e, w, t_, o) => span(m, b_, a, e, t, [w * s, t_ * s], mat(o || {}), {
        px,
        over: .35 * s
      });
    seg(b, P(-.6, 0), P(1.8, 0), 2.4, 1.6);
    seg(b, P(1.2, .1), P(4.4, .1), 3.6, 1.3);
    [[1.4, 3.8], [.48, 4.5], [-.44, 4.2], [-1.3, 3.2]].forEach(([o, l], i) => {
      const c = curl[i] * D,
        g = o * .17 * spread,
        at = (a, r) => [Math.cos(a) * r, Math.sin(a) * r],
        [l1, q1] = at(c, l * .5),
        [l2, q2] = at(c * 2.1, l * .52),
        a = P(4.1, o),
        e = P(4.1 + l1, o + g * l * .5, q1),
        f = P(4.1 + l1 + l2, o + g * l, q1 + q2);
      seg(fine, a, e, .95, 1);
      seg(fine, e, f, .75, .8, {
        nail: nails
      });
      if (ring && i == 2) {
        const q = mid(a, e, .45);
        span(m, fine, add(q, mul(d, -.35 * s)), add(q, mul(d, .35 * s)), t, [1.35 * s, 1.4 * s], metal(.2), {
          px,
          over: 0
        });
      }
    });
    const a = P(.9, 1.4),
      e = P(2.9, 1.6 + 1.5 * thumb, .5),
      f = P(4.9, 1.9 + 1.9 * thumb, 1);
    seg(fine, a, e, 1.2, 1.1);
    seg(fine, e, f, .85, .9, {
      nail: nails
    });
  };
  const HANDS = plain ? {
    right: [[.2, -1, -.1], [-1, 0, 0], 1],
    left: [[-.2, -1, -.1], [1, 0, 0], -1]
  } : two ? {
    right: [[.35, 1, -.25], [-.1, -.2, -1], -1],
    left: [[-1, .42, -.45], [.1, -.5, -1], 1]
  } : {
    right: [[.55, -.02, -1], [.15, 1, .05], 1],
    left: [[-.8, -.72, -.35], [-.2, -.3, -1], 1]
  };
  for (const [side, s] of [['right', 1], ['left', -1]]) {
    const [S, E, W] = ARMS[side],
      a = 'arm_' + side,
      f = 'forearm_' + side,
      h = 'hand_' + side,
      sl = 'sleeve_' + side;
    B(a, 'chest', S);
    B(f, a, E);
    B(h, f, W);
    B(h + '_fine', h, W);
    B(sl, f, E);
    B('muzzle_' + side, h, W);
    const d = unit(sub(E, S)),
      d2 = unit(sub(W, E)),
      X = [.01, 0, -1];
    limb(m, a, sub(S, mul(d, -.2)), E, X, 4, t => [2.6 - .75 * t, 2.5 - .6 * t], () => sleeve({
      cloth: plain
    }), {
      over: .3
    });
    limb(m, f, E, W, X, 4, t => [2 - .75 * t + .25 * Math.sin(t * 3), 1.95 - .8 * t + .25 * Math.sin(t * 3)], i => sleeve({
      edge: i == 3 && !plain ? 1 : 0,
      lace: plain ? 0 : 1,
      cloth: plain
    }), {
      over: .3
    });
    C(f, E, [3.4, 3.4, 3.4], sleeve({
      cloth: plain
    }), {
      px: 2,
      rot: [20, 0, s * 30]
    });
    C(a, S, [4.6, 4.2, 4.8], sleeve({
      cloth: plain
    }), {
      px: 2,
      rot: [0, 0, s * 20]
    });
    const [hd, hn, th] = HANDS[side];
    hand(h, h + '_fine', W, hd, hn, th, plain ? {
      curl: [12, 16, 20, 24]
    } : two ? {
      s: 1.12,
      curl: side == 'right' ? [-4, 14, 22, 10] : [4, 0, 16, 26],
      spread: 1.5
    } : side == 'right' ? {
      s: 1.05,
      curl: [6, 10, 16, 22],
      spread: .8
    } : {
      s: 1.05,
      curl: [2, 12, 18, 14],
      spread: 1.2
    });
    if (plain) continue;
    // shoulder: three leaves of black brocade, one over the other
    const leaf = (l, k) => cloth((u, v) => {
      const w = .5 * Math.sqrt(cl((1 - v) * 2.2)) + .02,
        e = w - Math.abs(u - .5);
      if (e < 0) return null;
      if (e < .09) return [...ramp(EMBER, .85 - .3 * v), 1];
      if (e < .17) return [...BLACK[0], 0];
      if (Math.abs(u - .5) < .05 && v > .25) return [...ramp(GOLD, .35), 0];
      return [...ramp(BLACK, .62 - .5 * Math.abs(u - .42) - .1 * v + k), 0];
    }, true);
    const out = [s, 0, 0];
    [[0, 7, 5.5, .9], [-2.6, 6, 5, .55], [2.8, 6, 5, .55]].forEach(([z, l, w, o], i) => span(m, a, add(S, [s * (.6 - Math.abs(z) * .12), 3 - Math.abs(z) * .25, z]), add(S, add(mul(d, l), [s * 2.6 * o, 1.8, z * 1.25])), [0, 0, 1], [w, .5], leaf(l, i ? 0 : .08), {
      px: 2
    }));
    // the hanging sleeve: a long open leaf of cloth from the elbow, black outside, eclipse red inside
    const rows = two ? [[0, 1, 0], [7, .95, 1.6], [15, .8, 4.6], [24, .55, 9], [32, .12, 15]] : [[0, 1, 0], [8, .98, .8], [17, .86, 2], [27, .6, 3.4], [36, .12, 5]],
      A = sub(E, mul(d2, 2.6)),
      Z = add(E, mul(d2, 9.6)),
      fly = two ? [-s * .25, -1, .25] : [0, -1, .12],
      L = 36;
    const P = rows.map(([g, k, back], i) => {
      const c = add(mid(A, Z, .5), add(mul(fly, g * (two ? 1 : 1)), [two ? -s * 0 : 0, 0, back * .5])),
        hw = mul(sub(Z, A), .5 * k);
      return [-1, 0, 1].map(q => add(add(c, mul(hw, q * (1 - (i > 2 ? .25 : 0)))), i ? [s * (q ? 0 : 1.6), (q < 0 ? -1 : 1) * 0, q ? 0 : .8] : [0, 0, 0]));
    });
    for (let i = 1; i < 4; i++) B(sl + '_' + (i + 1), i > 1 ? sl + '_' + i : sl, P[i][1]);
    net(m, P, i => i ? sl + '_' + (i + 1) : sl, (i, j, w) => {
      const g0 = rows[i][0],
        g1 = rows[i + 1][0],
        k0 = rows[i][1],
        k1 = rows[i + 1][1],
        W2 = len(sub(Z, A)) / 2;
      return cloth((u, v, f) => {
        const g = g0 + (g1 - g0) * v,
          hw = W2 * (k0 + (k1 - k0) * v),
          x = (j - .5) * hw + (u - .5) * w,
          e = (hw + .2 - Math.abs(x)) * .94;
        if (e < 0) return null;
        const inside = f == 'south' == s > 0;
        if (e < .5) return [...ramp(EMBER, .62), 1];
        if (e < 1) return [...BLACK[0], 0];
        if (e < 1.5 && (!inside || g > 20)) return [...ramp(GOLD, .4), 0];
        const fo = .5 + .28 * Math.sin(x * 1.15 + 1) + .08 * Math.sin(x * 2.9);
        return inside ? [...ramp(RED, fo * .85), 0] : [...ramp(BLACK, fo * .92), 0];
      });
    }, {
      t: .5,
      over: .6,
      wide: .3
    });
  }
  if (plain) {
    for (const [side, s] of [['right', 1], ['left', -1]]) {
      const x = s * 4.9;
      B('leg_' + side, 'body', [x, 46, 0]);
      round(m, 'leg_' + side, LEG, 0, 2, 2, () => (x, y) => [...BLACK[3], 0], {
        cx: s * 4.2
      });
      for (let y = 2; y < 46; y += 2) round(m, 'leg_' + side, LEG, y, y + 2, 2, satin(LEG, {
        cloth: 1,
        cx: s * (4.2 + y / 46 * .7)
      }), {
        cx: s * (4.2 + y / 46 * .7)
      });
    }
    return finish(m);
  }
  // ---------------------------------------------------------------- the gown
  // Its profile: radius at a height. Behind her it is deeper, in form 2 it is thrown wide as she turns.
  const prof = K.outline(two ? [[0, 37, 0, 0], [10, 31, 0, 0], [22, 23.5, 0, 0], [36, 16.8, 0, 0], [46, 12.6, 0, 0], [52, 11, 0, 0], [56, 8.8, 0, 0], [61, 6, 0, 0]] : [[0, 28, 0, 0], [8, 25, 0, 0], [20, 20, 0, 0], [34, 15.6, 0, 0], [46, 12.4, 0, 0], [52, 10.9, 0, 0], [56, 8.6, 0, 0], [61, 6, 0, 0]]),
    rim = (th, y, k = 1) => {
      const a = th * D,
        r = prof(y)[0] * k * (1 + .1 * cl(-Math.cos(a)) * (1 - y / 61)),
        tw = two ? (1 - y / 61) ** 1.5 * 16 * D : 0;
      return [Math.sin(a + tw) * r, y, .8 - Math.cos(a + tw) * r * .86];
    };
  const fold = (u, k = .0) => .5 + k + .3 * Math.cos((u - .38) * Math.PI * 1.35) - .24 + (Math.floor(u * 9) % 4 == 1 ? -.06 : 0);
  // under everything a pleated skirt of eclipse red; the gown opens over it in front
  B('rose', 'body', [0, 40, -8]);
  for (const th of [-20, 0, 20]) {
    const Y = two ? [54, 38, 20, 3] : [54, 38, 20, .3],
      P = Y.map(y => [-1, 1].map(k => add(rim(th + k * 10.5, y, .86), [0, 0, 0])));
    net(m, P, () => 'rose', (i, j, w) => cloth((u, v) => {
      const y = Y[i] + (Y[i + 1] - Y[i]) * v,
        p = (u * w / 2.4 % 1 + 1) % 1,
        e = y - Y[3];
      if (e < 2.2) return [...ramp(GOLD, e < .7 ? .35 : e < 1.4 ? .8 : .2), 0];
      const q = rays(e - 1.4, (u - .5) * w + j, {
        k: .8,
        step: 2.4,
        seed: 4
      });
      if (e < 24 && q && e > 3.2) return [...sh(q.slice(0, 3), .35), 0];
      return [...ramp(RED, .12 + .38 * Math.sin(p * Math.PI) + (1 - y / 60) * .16 - (p < .13 ? .16 : 0)), 0];
    }), {
      t: .5,
      over: .7,
      wide: .4
    });
  }
  // the gown itself: twelve breadths that fall in deep folds, every other one set back
  B('skirt_top', 'body', [0, 60, 1]);
  B('skirt_mid', 'skirt_top', [0, 46, 1]);
  B('skirt_low', 'skirt_mid', [0, 24, 1]);
  const hem = (i, th) => two ? [5, 9, 2, 1, 3, 6, 2, 4, 1, 3, 8, 11][i] : .4;
  for (let i = 0; i < 13; i++) {
    const th = 36 + i * 24,
      deep = i % 2 ? .95 : 1.04,
      Y = [60, 46, 24, hem(i % 12, th)],
      half = [13, 13, 13, 13.5],
      P = Y.map((y, k) => [-1, 1].map(q => rim(th + q * half[k], y, k ? deep : 1)));
    let s = 0;
    const S = [0];
    for (let k = 1; k < 4; k++) S.push(s += len(sub(mid(...P[k]), mid(...P[k - 1]))));
    ['skirt_mid_', 'skirt_low_'].forEach((n, k) => B(n + i, k ? 'skirt_mid_' + i : 'skirt_mid', mid(...P[k + 1])));
    net(m, P, k => k ? (k == 1 ? 'skirt_mid_' : 'skirt_low_') + i : 'skirt_top', (k, j, w) => cloth((u, v) => {
      const e = S[3] - (S[k] + (S[k + 1] - S[k]) * v),
        X = (u - .5) * w,
        edge = i == 0 && u < .5 || i == 12 && u > .5 ? i == 0 ? X + w / 2 : w / 2 - X : 9;
      if (e > 1.6 && edge < 1.7) {
        if (edge < .55) return [...ramp(EMBER, .8), 1];
        if (edge < 1.1) return [...BLACK[0], 0];
        return [...ramp(GOLD, .4), 0];
      } // The train's wedding rings return in the back pleats, in three sizes.
      if (!two && i >= 3 && i <= 9 && k === 2) {
        const size = i === 6 ? 1.25 : i % 2 ? .74 : .96;
        const x = X / size,
          y = (e - (i === 6 ? 8.6 : i % 2 ? 5.8 : 7.2)) / size;
        const r = Math.hypot(x, y),
          a = Math.atan2(y, x);
        if (r < 1.85) return [...BLACK[0], 0];
        if (r < 2.5) return [...ramp(GOLD, .78 + y * .08), 1];
        if (r < 3.1) return [...RED[1], 0];
        if (r < 4.7 + 1.2 * Math.cos(a * 4) && Math.abs(Math.sin(a * 6)) < .31) return [...ramp(EMBER, .94 - .09 * (r - 3)), 1];
      }
      const q = rays(e, X + i * 13, {
        k: 1.05,
        seed: i * 3,
        glow: e < 12 ? 1 : 0
      });
      if (q) return q;
      return [...ramp(BLACK, fold(u, i % 2 ? -.07 : .03) * (1.06 - .16 * e / 60)), 0];
    }), {
      t: 1,
      over: 1,
      wide: .5
    });
  }
  // overskirt: drawn up at the sides, points of brocade that end at different heights, a gold edge and thorns drawn in the black
  for (const [i, [th, y1, w]] of [[34, 31, 30], [62, 38, 28], [90, 27, 28], [120, 33, 30], [150, 24, 30], [180, 29, 32], [210, 22, 30], [240, 35, 30], [270, 28, 28], [298, 38, 28], [326, 29, 30]].entries()) {
    const n = 'over_' + i;
    B(n, 'skirt_top', rim(th, 58));
    const lift = two ? 6 : 0,
      Y = [59.6, (59 + y1) / 2 + 2, y1 - lift * .5],
      P = Y.map((y, k) => [-1, 1].map(q => add(rim(th + q * w / 2, y, 1.12 + (two ? .1 * k : 0) + k * .03), [0, k ? lift * (k - 1) : 0, 0])));
    const L = Y[0] - Y[2];
    net(m, P, () => n, (k, j, w_) => cloth((u, v, f) => {
      const t = (k + v) / 2,
        X = Math.abs(u - .5) * 2,
        cut = 1 - .34 * Math.pow(X, 1.6) - t,
        e = Math.min(cut * L * 1.05, (1 - X) * w_ * .5 + (t < .55 ? 3 : 0));
      if (e < 0) return null;
      if (e < .55) return [...ramp(EMBER, .75 - .25 * X), 1];
      if (e < 1.1) return [...BLACK[0], 0];
      if (e < 1.6) return [...ramp(GOLD, .3), 0];
      const y = t * L,
        x = (u - .5) * w_,
        vine = Math.abs(x - Math.sin(y * .42) * 1.7),
        tw = Math.abs(y % 7.5 - 3.7 - Math.abs(x) * .8);
      let b = .44 + .2 * Math.cos((u - .4) * 3) - .08 * t;
      if (vine < .32) b += .24;else if (tw < .3 && Math.abs(x) > 1.2 && Math.abs(x) < 4.2) b += .17;
      return [...ramp(BLACK, b), 0];
    }), {
      t: .5,
      over: .8,
      wide: .2
    });
  }
  // ---------------------------------------------------------------- the train, one net from her waist outward. j runs from the edge at her feet to the edge the drowned hold.
  const TR = [];
  if (two) {
    for (const [a, b, s] of [[[-8, 42, 9], [-2, 56, 11], 0], [[-22, 27, 11], [-14, 12, 24], 0], [[-39, 31, 10], [-42, 8, 28], 0], [[-51, 47, 6], [-68, 27, 28], 0], [[-56, 68, 1], [-84, 58, 25], 0], [[-54, 90, -5], [-86, 92, 19], 0], [[-46, 109, -12], [-74, 121, 10], 0], [[-33, 123, -19], [-52, 141, -1], 0], [[-17, 131, -25], [-26, 147, -13], 0], [[0, 134, -29], [-1, 139, -25], 0]]) TR.push([a, b, [0, 8, 0]]);
    {
      const c = [0, 1, 2].map(k => curve(TR.map(r => r[k]), 2));
      TR.length = 0;
      c[0].forEach((a, i) => TR.push([0, .3, .66, 1].map(t => add(mid(a, c[1][i], t), [0, -c[2][i][0] * Math.sin(t * Math.PI), c[2][i][1] * Math.sin(t * Math.PI)]))));
    }
    const tn = i => i ? 'train_' + (i + 1) : 'train';
    for (let i = 0; i + 1 < TR.length; i++) B(tn(i), i ? tn(i - 1) : 'root', mid(TR[i][1], TR[i][2]));
    {
      let s = 0;
      const S = TR.map((r, i) => i ? s += len(sub(mid(r[0], r[3]), mid(TR[i - 1][0], TR[i - 1][3]))) : 0),
        L = S.at(-1),
        Wd = TR.map(r => [0, 1, 2].reduce((a, j) => (a.push(a[j] + len(sub(r[j + 1], r[j]))), a), [0]));
      net(m, TR, tn, (i, j, w) => cloth((u, v, f) => {
        const g = t => Wd[i][t] * (1 - v) + Wd[i + 1][t] * v,
          T = g(j) + (g(j + 1) - g(j)) * u,
          far = g(3) - T,
          X = S[i] + (S[i + 1] - S[i]) * v,
          under = f != 'north',
          end = (L - X) * .55;
        const lin = .42 + .2 * Math.sin(X * .55 + T * .12) + .1 * Math.sin(X * .23 + 2) - .05 * (Math.floor(T * 2) % 6 == 0);
        if (end < .4) return null;
        if (end < 1.6 && T > 1.6) return [...ramp(GOLD, end < 1 ? .6 : .2), 0];
        const q = rays(T, X, {
          k: .95,
          seed: 2,
          glow: T < 16 ? 1 : 0
        });
        if (q && !under) return q;
        if (far < 1.3) return far < .6 ? [...ramp(EMBER, .6), 1] : [...ramp(GOLD, .25), 0];
        if (far < 1.9) return [...BLACK[0], 0];
        if (under) return [...ramp(RED, lin * .9), 0];
        {
          const gx = (X % 16 + 16) % 16 - 8,
            gy = far - 9,
            r = Math.hypot(gx, gy),
            an = Math.atan2(gy, gx);
          if (r < 1.6) return [...BLACK[0], 0];
          if (r < 2.2) return [...ramp(GOLD, .55), 0];
          if (r > 2.8 && r < 5.4 + 1.2 * Math.cos(an * 4) && Math.abs(Math.sin(an * 6)) < .26) return [...ramp(GOLD, .42 - r * .03), 0];
        }
        return [...ramp(BLACK, lin), 0];
      }), {
        t: .5,
        over: 1.6,
        wide: .8
      });
    }
    // ---------------------------------------------------------------- the drowned. Each wears a wedding ring.
  }

  B('hands', 'root', [0, 0, 0]);
  {
    let k = 0;
    /** An arm out of the water: foot, elbow, wrist; fingers along d, palm to n. */
    const arm = (F, E, W, d, n, o = {}) => {
      const b = 'drowned_' + k++;
      B(b, 'hands', F);
      const s = o.s || 1.35,
        Q = [.2, .1, 1],
        sw = (A, B_, k) => add(mid(A, B_, k), mul(unit(cross(sub(B_, A), Q)), len(sub(B_, A)) * .07)),
        J = sw(E, F, .42),
        V = sw(W, E, .6);
      // upper arm: thin below the elbow bone, fuller, then lost in the water; forearm: a muscle near the elbow, a narrow wrist
      span(m, b, J, E, Q, [2.5, 2.5], drowned({}), {
        px: 2,
        over: .9
      });
      span(m, b, F, J, Q, o.air ? [2, 2] : [3.4, 3], drowned({
        wet: o.air ? .9 : .7
      }), {
        px: 2,
        over: .8
      });
      span(m, b, V, E, Q, [3.4, 2.8], drowned({}), {
        px: 2,
        over: .7
      });
      span(m, b, W, V, Q, [2.1, 1.9], drowned({}), {
        px: 2,
        over: .6
      });
      C(b, E, [2.4, 2.4, 2.4], drowned({}), {
        px: 2,
        rot: [20, 30, 40]
      });
      hand(b, b, W, d, n, o.th || 1, {
        s,
        mat: drowned,
        ring: true,
        curl: o.curl || [52, 56, 58, 60],
        nails: 1,
        ...o
      });
    };
    if (!two) {
      arm([25, 0, -22], [25.6, 6, -22], [24.4, 11.5, -20.6], [-.35, 1, .55], [-.3, -.5, 1], {
        curl: [16, 20, 26, 30],
        s: 1.25
      });
      arm([33, 0, -8], [34.5, 8, -8.4], [31.6, 15, -7], [-.55, 1, .2], [-.9, -.4, 0], {
        curl: [14, 22, 24, 34],
        th: -1,
        s: 1.25
      });
      arm([-15, 0, -29], [-15, 4, -29], [-14, 8.5, -27.4], [.25, 1, .6], [.1, -.6, 1], {
        curl: [22, 20, 30, 34],
        s: 1.15
      });
    } else {
      for (const i of [6,9,13]) {
        const p = TR[i][3];
        arm(add(p, [-17, -13, 2]), add(p, [-13, -6, 0]), add(p, [-3.4, -.6, -.6]), [1, .25, -.3], [.1, -.3, -1], {
          air: 1,
          th: i % 2 ? 1 : -1
        });
      }
      arm([33, 0, -20], [37, 9, -21], [33, 19, -18], [-.7, .8, .5], [-.7, -.6, .4], {
        curl: [30, 34, 40, 44]
      });
      arm([18, 0, -34], [21, 7, -36], [18, 15, -33.4], [-.3, 1, .6], [0, -.6, 1], {
        curl: [30, 36, 30, 40],
        th: -1
      });
      arm([-22, 0, -36], [-25, 8, -38], [-21, 16, -34], [.3, 1, .6], [0, -.6, 1], {
        curl: [26, 30, 40, 38]
      });
      arm([-41, 0, -12], [-44, 11, -13], [-39, 22, -11], [.75, .8, .1], [.6, -.7, 0], {
        curl: [30, 34, 36, 46],
        th: -1
      });
      arm([44, 0, 4], [47, 12, 3], [41, 25, 3], [-.75, .9, .1], [-.7, -.6, 0], {
        curl: [28, 34, 40, 40]
      });
    }
  }
  // Only the empty pivot and casting point remain.
  const SC = two ? [-3, 125, 18] : [0, 115.5, 20];
  B('eclipse', 'root', SC, [6, two ? 6 : 0, 0]);
  B('muzzle_sun', 'eclipse', add(SC, [0, 0, -10]));
  B('muzzle_mouth', 'head', [0, CHIN + 3, -5]);
  // ---------------------------------------------------------------- her pool, black and still
  B('pool', 'root', [0, 0, 0]);
  {
    const O = two ? [[0, 0, 47, 40], [-20, 4, 40, 30]] : [[0, -1, 34, 31]],
      inn = (x, z) => Math.max(...O.map(([a, b, c, d]) => {
        const t = Math.atan2((z - b) / d, (x - a) / c);
        return 1 + .05 * Math.sin(t * 5 + a) + .03 * Math.sin(t * 11 + 2) - Math.hypot((x - a) / c, (z - b) / d);
      })),
      water = k => K.place((x, y, z, f) => {
        if (f != 'up') return null;
        const q = inn(x, z) + k;
        if (q < 0) return null;
        const d = Math.hypot(x * .8, z);
        if (q < .035) return [...ramp(GOLD, .12), 0];
        return [...ramp(BLACK, Math.floor(d + Math.sin(Math.atan2(z, x) * 4) * 1.4) % 8 == 0 ? .42 : .1), 0];
      });
    const x0 = two ? -66 : -37,
      x1 = two ? 52 : 37,
      z0 = two ? -44 : -35,
      z1 = two ? 42 : 33;
    m.cube('pool', [x0, -.35, z0], [x1 - x0, .5, z1 - z0], water(0), {
      px: 1
    });
    for (let i = 0; i < 3; i++) B('ripple_' + i, 'pool', [0, .2, 0]);
  }
  return finish(m);
}
const finish = m => {
  for (const b of m.bones) for (const c of b.cubes) c.name = c.name || b.name;
  m.pack();
  return m;
};
