// The game's own models: boxes on a tree of bones, moved by keyframes. Only the mathematics, so that
// the page and the build, which draws the small pictures, share it. Matrices are three rows of four.
const RAD = Math.PI / 180;

/** Rotation about x, then y, then z, as the game does it, followed by a move. */
function transform(rx, ry, rz, x, y, z) {
  const a = Math.cos(rx), b = Math.sin(rx), c = Math.cos(ry), d = Math.sin(ry), e = Math.cos(rz), f = Math.sin(rz);
  return [
    c * e, b * d * e - a * f, a * d * e + b * f, x,
    c * f, b * d * f + a * e, a * d * f - b * e, y,
    -d, b * c, a * c, z,
  ];
}
function multiply(m, n) {
  const out = new Array(12);
  for (let r = 0; r < 12; r += 4) {
    for (let c = 0; c < 4; c++) {
      out[r + c] = m[r] * n[c] + m[r + 1] * n[4 + c] + m[r + 2] * n[8 + c] + (c === 3 ? m[r + 3] : 0);
    }
  }
  return out;
}
export const apply = (m, x, y, z) => [
  m[0] * x + m[1] * y + m[2] * z + m[3],
  m[4] * x + m[5] * y + m[6] * z + m[7],
  m[8] * x + m[9] * y + m[10] * z + m[11],
];
export const turn = (m, x, y, z) => [
  m[0] * x + m[1] * y + m[2] * z,
  m[4] * x + m[5] * y + m[6] * z,
  m[8] * x + m[9] * y + m[10] * z,
];

// The corners of each side, in the order top left, bottom left, bottom right, top right.
const SIDES = {
  north: [[1, 1, 0], [1, 0, 0], [0, 0, 0], [0, 1, 0]], south: [[0, 1, 1], [0, 0, 1], [1, 0, 1], [1, 1, 1]],
  east: [[1, 1, 1], [1, 0, 1], [1, 0, 0], [1, 1, 0]], west: [[0, 1, 0], [0, 0, 0], [0, 0, 1], [0, 1, 1]],
  up: [[0, 1, 0], [0, 1, 1], [1, 1, 1], [1, 1, 0]], down: [[0, 0, 1], [0, 0, 0], [1, 0, 0], [1, 0, 1]],
};
const NORMAL = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };
const NAMES = ['north', 'east', 'south', 'west', 'up', 'down'];

/** Where each side of a box finds its picture, as [left, top, right, bottom]. */
function boxUv([u, v], sx, sy, sz) {
  const x = Math.floor(sx), y = Math.floor(sy), z = Math.floor(sz);
  return {
    east: [u, v + z, u + z, v + z + y], north: [u + z, v + z, u + z + x, v + z + y],
    west: [u + z + x, v + z, u + 2 * z + x, v + z + y], south: [u + 2 * z + x, v + z, u + 2 * z + 2 * x, v + z + y],
    up: [u + z + x, v + z, u + z, v], down: [u + z + 2 * x, v, u + z + x, v + z],
  };
}

/** The triangles of a bone: x, y, z, normal x, y, z, u, v for each corner. */
function triangles(bone, [tw, th]) {
  const out = [];
  for (const [ox, oy, oz, sx, sy, sz, grow, px, py, pz, rx, ry, rz, uv] of bone.c) {
    const lo = [-(ox + sx) - grow, oy - grow, oz - grow], hi = [-ox + grow, oy + sy + grow, oz + sz + grow];
    // Two sides of a flat box would lie in the same place and flicker.
    for (let i = 0; i < 3; i++) if (hi[i] - lo[i] < 0.004) { lo[i] -= 0.004; hi[i] += 0.004; }
    let sides = {};
    if (uv.length === 2) sides = boxUv(uv, sx, sy, sz);
    else {
      uv.forEach((f, i) => {
        if (!f) return;
        const q = [f[0], f[1], f[0] + f[2], f[1] + f[3]];
        sides[NAMES[i]] = i > 3 ? [q[2], q[3], q[0], q[1]] : q;
      });
    }
    const m = transform(-rx * RAD, -ry * RAD, rz * RAD, 0, 0, 0);
    for (const side in sides) {
      const [u0, v0, u1, v1] = sides[side];
      if (u0 === u1 || v0 === v1) continue;
      const n = turn(m, ...NORMAL[side]);
      const corners = SIDES[side].map((corner, i) => {
        const [x, y, z] = corner.map((k, a) => (k ? hi[a] : lo[a]));
        const p = turn(m, x + px, y - py, z - pz);
        return [
          p[0] - px + bone.o[0], p[1] + py - bone.o[1], p[2] + pz - bone.o[2], ...n,
          (i < 2 ? u0 : u1) / tw, (i === 0 || i === 3 ? v0 : v1) / th,
        ];
      });
      for (const i of [0, 1, 2, 0, 2, 3]) out.push(...corners[i]);
    }
  }
  return new Float32Array(out);
}

/** Keys are written one after another: time, x, y, z. */
function sample(keys, t) {
  const n = keys.length / 4;
  let i = 0;
  while (i < n - 1 && keys[(i + 1) * 4] <= t) i++;
  const a = i * 4, b = Math.min(i + 1, n - 1) * 4, span = keys[b] - keys[a];
  const f = span > 0 ? Math.max(0, Math.min(1, (t - keys[a]) / span)) : 0;
  return [1, 2, 3].map(k => keys[a + k] + (keys[b + k] - keys[a + k]) * f);
}

/**
 * One creature.
 * @param data the model: `t` texture size, `b` bones, `a` animations
 * @param look how the game shows it: `scale`, and by the bones' numbers what is only sometimes seen
 */
export class Creature {
  constructor(data, look) {
    this.data = data;
    this.look = look;
    this.stage = 0;
    this.scale = look.scale / 16;
    this.shapes = data.b.map(b => triangles(b, data.t));
    this.at = data.b.map(b => {
      const o = b.p < 0 ? [0, 0, 0] : data.b[b.p].o;
      return [-(b.o[0] - o[0]), b.o[1] - o[1], b.o[2] - o[2]];
    });
    this.sometimes = new Set([...Object.values(look.warnings || {}).flat(2), ...Object.values(look.parts || {}).flatMap(p => p.show || [])]);
    this.pose('idle', 0);
  }

  /** The name an animation has at this stage. */
  resolve(name) {
    for (let s = this.stage; s >= 0; s--) if (this.data.a[`${name}_${s}`]) return `${name}_${s}`;
    return name;
  }

  /** The names to choose from, without their stages. */
  names() {
    if (this.look.names) return this.look.names;
    const found = new Set(Object.keys(this.data.a).map(n => (/^change_/.test(n) ? n : n.replace(/_\d$/, ''))));
    const first = ['idle', 'walk', 'run', 'spawn', 'arrival'];
    return [...found].sort((a, b) => (first.indexOf(a) + 1 || 9) - (first.indexOf(b) + 1 || 9) || a.localeCompare(b));
  }

  animation(name) {
    return this.data.a[this.resolve(name)];
  }

  /** Works out `matrices`, one for each bone, in blocks, and `visible`. */
  pose(name, time) {
    const full = this.resolve(name), a = this.data.a[full];
    if (a) time = a.m === 1 ? time % a.l : Math.min(time, a.l);
    const visible = this.shown(name, time, full);
    this.matrices = [];
    this.visible = [];
    const s = this.scale;
    this.data.b.forEach((b, i) => {
      const t = a && a.t[i], r = b.r || [0, 0, 0], at = [...this.at[i]];
      const turned = [-r[0], -r[1], r[2]];
      if (t && t.r) { const v = sample(t.r, time); turned[0] -= v[0]; turned[1] -= v[1]; turned[2] += v[2]; }
      if (t && t.p) { const v = sample(t.p, time); at[0] -= v[0]; at[1] += v[1]; at[2] += v[2]; }
      const m = transform(turned[0] * RAD, turned[1] * RAD, turned[2] * RAD, ...at);
      if (t && t.s) {
        const v = sample(t.s, time);
        for (let k = 0; k < 12; k++) if (k % 4 < 3) m[k] *= v[k % 4] || 1e-5;
      }
      this.matrices[i] = multiply(b.p < 0 ? [s, 0, 0, 0, 0, s, 0, 0, 0, 0, s, 0] : this.matrices[b.p], m);
      this.visible[i] = visible[i] && (b.p < 0 || this.visible[b.p]);
    });
    return a;
  }

  /** What the game shows and hides by itself: warnings, weapons, stages of a fight. */
  shown(name, time, full) {
    const look = this.look, show = new Set(), hide = new Set();
    const on = key => {
      const p = (look.parts || {})[key];
      if (p) { (p.show || []).forEach(n => show.add(n)); (p.hide || []).forEach(n => hide.add(n)); }
    };
    on('holding_bow');
    on('playing_' + name);
    if (name === 'burnt_out') on('burnt_out');
    if (/^cocoon(_heal|_frayed)?$/.test(name)) on('wrapped');
    if (name === 'brood_wrap') on('brood_wrap');
    if (name === 'blood_ward') on('blood_ward');
    const swell = name === 'swell', strike = swell ? 1.5 : (look.strikes || {})[name];
    const steps = strike && ((look.warnings || {})[swell ? 'fuse' : name] || (look.warnings || {}).default);
    if (steps && time < strike + 0.25) steps.forEach((s, i) => { if (time / strike >= i / steps.length) s.forEach(n => show.add(n)); });
    const change = /^change_(\d)_(\d)$/.exec(full);
    const now = change ? [+change[1], +change[2]] : name === 'death' && (look.dying || []).length ? look.dying : [this.stage];
    const staged = new Set();
    for (const rule of look.stages || []) {
      if (!now.some(s => s >= rule.first && (rule.last == null || s <= rule.last))) rule.bones.forEach(n => staged.add(n));
    }
    const never = new Set(look.never || []);
    return this.data.b.map((b, i) => !hide.has(i) && !staged.has(i) && !never.has(i) && (!this.sometimes.has(i) || show.has(i)));
  }

  /** The box round what can be seen now, in blocks: lowest and highest corner. */
  box() {
    const lo = [Infinity, Infinity, Infinity], hi = [-Infinity, -Infinity, -Infinity];
    this.shapes.forEach((shape, i) => {
      if (!this.visible[i]) return;
      for (let k = 0; k < shape.length; k += 8) {
        apply(this.matrices[i], shape[k], shape[k + 1], shape[k + 2]).forEach((v, a) => {
          if (v < lo[a]) lo[a] = v;
          if (v > hi[a]) hi[a] = v;
        });
      }
    });
    return [lo, hi];
  }
}

/** How bright a side is, as the game lights its mobs. */
export function shade([x, y, z]) {
  const l = Math.hypot(x, y, z) || 1, k = 1 / Math.hypot(0.35, 1, 0.7) / l;
  const a = Math.max(0, (0.35 * x + y - 0.7 * z) * k), b = Math.max(0, (-0.35 * x + y + 0.7 * z) * k);
  return Math.min(1, 0.45 + 0.6 * (a + b));
}
