// A player and what is worn on it, as boxes. Units are the game's: 16 to a block, feet at 0, front towards -Z,
// so the wearer's right hand is at +X. A box has whole pixels and a "grow" per axis, which is what the game's own
// CubeDeformation does, so a sketch can become a model without changing its shape.
import { FACES, Model } from '../../mob-affixes/art/scripts/lib.mjs';

export const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
export const sh = (c, k) => c.map((v) => Math.max(0, Math.min(255, v * k)));

const vec = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);

// Where pieces meet, in the height above the ground. Every shell keeps to them, so that pieces of different
// shells can be worn together: each piece covers the skin up to its seam, and boots reach over the leggings.
export const SEAMS = { neck: 24.1, waist: 12.1, wrist: 13, ankle: 1.6, bootTop: 2.5 };
const span = (from, to) => [(from + to) / 2, to - from];

export class Suit extends Model {
    /** A box by its middle and its size, which may be a fraction. */
    box(bone, at, size, mat, o = {}) {
        const n = size.map((v) => Math.max(1, Math.round(v)));
        this.cube(bone, at.map((v, i) => v - n[i] / 2), n, mat, o);
        Object.assign(this.bones.find((b) => b.name === bone).cubes.at(-1),
            // piece: which of the four items it belongs to. soft: cloth that bends with the limb. back: hidden by a cape.
            { grow: size.map((v, i) => (v - n[i]) / 2), trim: o.trim || 0, piece: o.piece ?? this.piece, soft: o.soft, back: o.back ?? this.back });
        return this;
    }

    /** A box from one point to another. */
    bar(bone, a, b, th, mat, o = {}) {
        const d = b.map((v, i) => v - a[i]), l = Math.hypot(...d), t = Array.isArray(th) ? th : [th, th];
        const rot = [(Math.asin(d[2] / l) * 180) / Math.PI, 0, (Math.atan2(-d[0], d[1]) * 180) / Math.PI];
        return this.box(bone, vec(a, b, 0.5), [t[0], l + (o.over ?? 0.3), t[1]], mat, { ...o, rot });
    }

    /** Bars through points, each [x, y, z, thickness at its start]. */
    path(bone, pts, mat, o = {}) {
        for (let i = 1; i < pts.length; i++) {
            const th = pts[i - 1][3] ?? 1;
            this.bar(bone, pts[i - 1].slice(0, 3), pts[i].slice(0, 3), th, mat, o);
        }
        return this;
    }

    // The cloth under every shell, from seam to seam. It bends with the limb as the skin does.

    shirt(mat) {
        const [y, h] = span(SEAMS.waist, SEAMS.neck);
        return this.box('body', [0, y, 0], [8.7, h, 4.7], mat, { soft: 1 });
    }

    /** @param reach how far down it goes, for a hand that is covered too */
    sleeve(n, s, upper, lower, reach = SEAMS.wrist) {
        const { w, x } = this.arm, [y, h] = span(reach, 18);
        return this.box('arm_' + n, [x * s, 21.05, 0], [w + 0.6, 6.1, 4.6], upper, { soft: 1 })
            .box('forearm_' + n, [x * s, y, 0], [w + 0.6, h, 4.6], lower, { soft: 1 });
    }

    /** Wide enough to hide the skin on the inside too. The legs overlap there, so one is a little deeper. */
    trouser(n, s, upper, lower) {
        const [y, h] = span(SEAMS.ankle, 6), deep = s > 0 ? 4.6 : 4.64;
        return this.box('leg_' + n, [2 * s, 9, 0], [4.9, 6, deep], upper, { soft: 1 })
            .box('shin_' + n, [2 * s, y, 0], [4.9, h, deep], lower, { soft: 1 });
    }

    shoe(n, s, mat) {
        const [y, h] = span(0, SEAMS.bootTop), deep = s > 0 ? 5.4 : 5.44;
        return this.box('shin_' + n, [2.15 * s, y, -0.3], [5.1, h, deep], mat);
    }

    quads() {
        const out = [];
        for (const b of this.bones) {
            for (const c of b.cubes) {
                const m = this.matrix({ name: '', parent: b.name, pivot: c.pivot, rotation: c.rotation });
                const app = (v, w = 1) => [0, 1, 2].map((i) => m[i * 4] * v[0] + m[i * 4 + 1] * v[1] + m[i * 4 + 2] * v[2] + w * m[i * 4 + 3]);
                for (const [face, F] of Object.entries(FACES)) {
                    const [u, v, w, h] = F.r(...c.size);
                    const p = F.c.map((q) => app(q.map((t, i) => c.from[i] + t * c.size[i] + (t * 2 - 1) * c.grow[i])));
                    out.push({ p, n: app(F.n, 0), uv: [c.uv[0] + u, c.uv[1] + v, w, h], b: b.name, c, face });
                }
            }
        }
        return out;
    }

    /**
     * Lays an armor trim over every plate marked for it. The pattern is asked by where a pixel lies on the body, not
     * by the plate it is on, so any pattern fits any plate. pattern(bone, side, x, y) gives a brightness or nothing.
     */
    trim(pattern, color) {
        for (const { p, n, uv: [u, v, w, h], b, c } of this.quads()) {
            if (!c.trim) continue;
            const side = Math.abs(n[2]) >= Math.abs(n[0]) ? (n[2] < 0 ? 'front' : 'back') : n[0] > 0 ? 'right' : 'left';
            for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
                const at = vec(vec(p[0], p[1], (i + 0.5) / w), vec(p[3], p[2], (i + 0.5) / w), (j + 0.5) / h);
                const k = pattern(b, side, side === 'front' || side === 'back' ? at[0] : at[2], at[1]);
                if (!k) continue;
                const o = ((v + j) * this.tw + u + i) * 4;
                if (this.tex[o + 3]) this.tex.set(sh(color, k), o);
            }
        }
        return this;
    }
}

const speck = (from, to, face) => (f, w, h, r) => (x, y) => {
    const own = face?.(f, x, y, w, h);
    return own || [...mix(from, to, r()), 0];
};
const HAIR = [58, 42, 34], SKIN = [188, 146, 118], SKIN2 = [174, 132, 106];
const hair = (f, x, y, w, h) => {
    if (f === 'up' || (f === 'south' && y < 6) || (['east', 'west'].includes(f) && y < 4)) return [...sh(HAIR, 0.85 + ((x * 7 + y * 3) % 5) * 0.07), 0];
    if (f !== 'north') return null;
    if (y < 2 || (y === 2 && (x === 0 || x === 7 || x === 3))) return [...sh(HAIR, 0.9 + (x % 3) * 0.08), 0];
    if (y === 4 && (x === 1 || x === 6)) return [226, 224, 218, 0];
    if (y === 4 && (x === 2 || x === 5)) return [52, 66, 72, 0];
    if (y === 6 && x > 2 && x < 5) return [128, 84, 74, 0];
    return null;
};

/** The wearer: a plain figure of our own, with limbs that bend at elbow and knee. slim: arms three wide. */
export function wearer(slim) {
    const m = new Suit('wearer', 256, 256, 7);
    const aw = slim ? 3 : 4, ax = 4 + aw / 2, top = 22;
    m.arm = { w: aw, x: ax, out: 4 + aw };
    m.bone('root', null, [0, 0, 0]).bone('body', 'root', [0, 24, 0]).bone('head', 'root', [0, 24, 0]);
    m.bone('skirt_front', 'body', [0, 13, -2]).bone('skirt_back', 'body', [0, 13, 2]);
    for (const [n, s] of [['r', 1], ['l', -1]]) {
        m.bone('arm_' + n, 'root', [5 * s, top, 0]).bone('forearm_' + n, 'arm_' + n, [ax * s, 18, 0]);
        m.bone('leg_' + n, 'root', [2 * s, 12, 0]).bone('shin_' + n, 'leg_' + n, [2 * s, 6, 0]);
    }
    const skin = speck(SKIN, SKIN2), shirt = speck([86, 92, 88], [72, 78, 76]), cloth = speck([62, 58, 66], [52, 48, 56]), boot = speck([54, 44, 38], [44, 36, 32]);
    m.box('head', [0, 28, 0], [8, 8, 8], speck(SKIN, SKIN2, hair));
    m.box('body', [0, 18, 0], [8, 12, 4], shirt);
    for (const [n, s] of [['r', 1], ['l', -1]]) {
        m.box('arm_' + n, [ax * s, 21, 0], [aw, 6, 4], shirt).box('forearm_' + n, [ax * s, 15, 0], [aw, 6, 4], skin);
        m.box('leg_' + n, [2 * s, 9, 0], [4, 6, 4], cloth).box('shin_' + n, [2 * s, 3, 0], [4, 6, 4], (f, w, h, r, c) => {
            const a = cloth(f, w, h, r, c), b = boot(f, w, h, r, c);
            return (x, y) => (f === 'down' || (f !== 'up' && y > 3) ? b : a)(x, y);
        });
    }
    return m;
}

// Poses. Hanging parts: positive x swings forward. The sneaking one has vanilla's own numbers.
const both = (o) => o;
export const poses = {
    stand: null,
    walk: both({
        arm_r: { r: [-34, 0, 0] }, forearm_r: { r: [22, 0, 0] }, arm_l: { r: [34, 0, 0] }, forearm_l: { r: [34, 0, 0] },
        leg_r: { r: [36, 0, 0] }, shin_r: { r: [-14, 0, 0] }, leg_l: { r: [-30, 0, 0] }, shin_l: { r: [-38, 0, 0] },
        skirt_front: { r: [38, 0, 0] }, skirt_back: { r: [-46, 0, 0] },
    }),
    sneak: both({
        body: { r: [-28.6, 0, 0], p: [0, -3.2, 0] }, head: { p: [0, -4.2, 0] },
        arm_r: { r: [-23, 0, 0], p: [0, -3.2, 0] }, arm_l: { r: [-23, 0, 0], p: [0, -3.2, 0] },
        leg_r: { p: [0, -0.2, 4] }, leg_l: { p: [0, -0.2, 4] }, skirt_front: { r: [46, 0, 0] }, skirt_back: { r: [18, 0, 0] },
    }),
    swing: both({
        body: { r: [0, 14, 0] }, head: { r: [0, -22, 0] }, arm_r: { r: [118, 0, -16] }, forearm_r: { r: [38, 0, 0] },
        arm_l: { r: [-26, 0, -10] }, forearm_l: { r: [58, 0, 0] }, leg_r: { r: [-16, 0, 0] }, leg_l: { r: [20, 0, 0] }, shin_l: { r: [-16, 0, 0] },
        skirt_front: { r: [22, 0, 0] }, skirt_back: { r: [-20, 0, 0] },
    }),
    block: both({
        head: { r: [-24, 26, 0] }, arm_r: { r: [58, 0, 28] }, forearm_r: { r: [76, 0, 0] }, arm_l: { r: [50, 0, -24] }, forearm_l: { r: [84, 0, 0] },
        leg_r: { r: [30, 0, 0] }, shin_r: { r: [-46, 0, 0] }, leg_l: { r: [-14, 0, 0] }, shin_l: { r: [-20, 0, 0] },
        skirt_front: { r: [32, 0, 0] }, skirt_back: { r: [-22, 0, 0] },
    }),
};
