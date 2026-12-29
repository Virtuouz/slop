// A body that wears armor: the player's bones and pivots, limbs that bend as Slop Combat bends them, and rules for
// what of the body gives way to which piece. Units as in mods/armor/art/suit.mjs: feet at 0, front towards -Z,
// the wearer's right hand at +X.
import { FACES } from '../../mob-affixes/art/scripts/lib.mjs';
import { Suit } from '../../armor/art/suit.mjs';

export const PIECES = ['helmet', 'chestplate', 'leggings', 'boots'];
const D = Math.PI / 180, HALF = 2;
const JOINTS = { arm_r: 18, arm_l: 18, leg_r: 6, leg_l: 6 };
const UPPER = { forearm_r: 'arm_r', forearm_l: 'arm_l', shin_r: 'leg_r', shin_l: 'leg_l' };
const LOWER = Object.fromEntries(Object.entries(UPPER).map(([a, b]) => [b, a]));
const dirOf = (m, v) => [0, 1, 2].map((i) => m[i * 4] * v[0] + m[i * 4 + 1] * v[1] + m[i * 4 + 2] * v[2]);
const at = (m, v) => dirOf(m, v).map((x, i) => x + m[i * 4 + 3]);
const turnX = ([x, y, z], a) => [x, Math.cos(a) * y - Math.sin(a) * z, Math.sin(a) * y + Math.cos(a) * z];

/** Where a bend takes a point: Bend.move of Slop Combat, with y up and the front at -Z. level: rides rigidly there. */
function bend(p, angle, joint, level) {
    const y = level ?? p[1], s = joint + HALF - y;
    if (s <= 0 && level === undefined) return p;
    const part = Math.max(0, Math.min(1, s / (2 * HALF))), t = angle * part, r = (2 * HALF) / angle, over = Math.max(0, s - 2 * HALF);
    const down = s <= 0 ? s : r * Math.sin(t) + over * Math.cos(t), ahead = s <= 0 ? 0 : r * (1 - Math.cos(t)) + over * Math.sin(t);
    const [x, dy, dz] = turnX([p[0], p[1] - y, p[2]], t);
    return [x, joint + HALF - down + dy, -ahead + dz];
}

export class Figure extends Suit {
    /**
     * Boxes marked soft, and the skin, bend like cloth. All others ride whole on the nearest of five levels, as
     * ShellRenderer moves hard plates.
     */
    quads() {
        const out = [];
        for (const b of this.bones) {
            const up = UPPER[b.name] ?? b.name, joint = JOINTS[up], angle = joint === undefined ? 0 : (this.pose?.[LOWER[up]]?.r?.[0] ?? 0) * D;
            for (const c of b.cubes) {
                const own = this.matrix({ name: '', parent: null, pivot: c.pivot, rotation: c.rotation }), whole = this.matrix({ ...b, name: joint === undefined ? b.name : up, parent: joint === undefined ? b.parent : this.bones.find((q) => q.name === up).parent, pivot: joint === undefined ? b.pivot : this.bones.find((q) => q.name === up).pivot });
                const bent = Math.abs(angle) > 1e-3, soft = c.soft && !c.rotation.some(Boolean);
                const mid = at(own, c.from.map((v, i) => v + c.size[i] / 2))[1];
                // What a hand holds goes with the hand, however far it reaches.
                const level = bent && c.held ? joint - HALF : bent && !soft ? Math.max(joint - HALF, Math.min(joint + HALF, Math.round(mid))) : undefined;
                const place = (p, y) => at(whole, bent ? bend(p, angle, joint, y) : p);
                for (const [face, F] of Object.entries(FACES)) {
                    const [u, v, w, h] = F.r(...c.size);
                    const P = F.c.map((q) => at(own, q.map((t, i) => c.from[i] + t * c.size[i] + (t * 2 - 1) * c.grow[i])));
                    const n = dirOf(own, F.n), uv = [c.uv[0] + u, c.uv[1] + v, w, h];
                    if (!bent || !soft || face === 'up' || face === 'down') {
                        const y = level ?? (bent ? P[0][1] : undefined);
                        const t = bent ? angle * Math.max(0, Math.min(1, (joint + HALF - y) / (2 * HALF))) : 0;
                        out.push({ p: P.map((p) => place(p, bent ? y : undefined)), n: dirOf(whole, turnX(n, t)), uv, v: [0, 1], b: b.name, c, face });
                        continue;
                    }
                    const top = P[0][1], low = P[3][1], cuts = [top];
                    for (let i = 0; i <= 5; i++) { const y = joint + HALF - i * 0.8; if (y < top - 1e-3 && y > low + 1e-3) cuts.push(y); }
                    cuts.push(low);
                    for (let i = 1; i < cuts.length; i++) {
                        const [a, z] = [cuts[i - 1], cuts[i]], k = (y) => (top - y) / (top - low), t = angle * Math.max(0, Math.min(1, (joint + HALF - (a + z) / 2) / (2 * HALF)));
                        const q = [[P[0], a], [P[1], a], [P[2], z], [P[3], z]].map(([p, y]) => place([p[0], y, p[2]]));
                        out.push({ p: q, n: dirOf(whole, turnX(n, t)), uv, v: [k(a), k(z)], b: b.name, c, face });
                    }
                }
            }
        }
        return out;
    }
}

/** The bones of the player model, with the hem of a coat in four parts. */
export function skeleton(id) {
    const m = new Figure(id, 512, 64, 11);
    m.arm = { w: 4, x: 6, out: 8 };
    m.bone('root', null, [0, 0, 0]).bone('body', 'root', [0, 24, 0]).bone('head', 'root', [0, 24, 0]);
    m.bone('skirt_front', 'body', [0, 13, -2]).bone('skirt_back', 'body', [0, 13, 2]);
    for (const [n, s] of [['r', 1], ['l', -1]]) {
        m.bone('arm_' + n, 'root', [5 * s, 22, 0]).bone('forearm_' + n, 'arm_' + n, [6 * s, 18, 0]);
        m.bone('leg_' + n, 'root', [2 * s, 12, 0]).bone('shin_' + n, 'leg_' + n, [2 * s, 6, 0]);
        // Each front tail lies on its own leg; the back ones share the leg that reaches further back.
        m.bone('tail_' + n, 'body', [2 * s, 12.6, -2]);
    }
    m.bone('tail_back', 'body', [0, 12.6, 2]);
    m.bone('gear', 'body', [0, 24, 3]);
    // What hangs or trails and would move by itself in the game.
    m.bone('loose', 'gear', [0, 24, 3]);
    m.bone('ear_r', 'head', [4.4, 30, 0]).bone('ear_l', 'head', [-4.4, 30, 0]);
    return m;
}

/** Cloth lies on the leg that reaches further out, as ShellRenderer.hang has it. */
export function hang(pose = {}) {
    const lean = pose.body?.r?.[0] ?? 0, leg = (n) => (pose['leg_' + n]?.r?.[0] ?? 0) - lean, r = leg('r'), l = leg('l');
    const F = (v) => ({ r: [Math.max(0, v) + 2, 0, 0] });
    return { tail_r: F(r), tail_l: F(l), tail_back: { r: [Math.min(-3, r, l), 0, 0] }, skirt_front: F(Math.max(r, l)), skirt_back: { r: [Math.min(-3, r, l), 0, 0] }, ...pose };
}

/** z of the frontmost (or, with back, hindmost) surface over x, y among some boxes at rest, or null. */
export function depth(m, x, y, back = false) {
    const pose = m.pose;
    m.pose = null;
    let best = null;
    for (const { p, n } of m.quads()) {
        if (Math.abs(n[2]) < 0.3) continue;
        const z = p[0][2] - (n[0] * (x - p[0][0]) + n[1] * (y - p[0][1])) / n[2], d = [x - p[0][0], y - p[0][1], z - p[0][2]];
        const on = [p[1], p[3]].every((q) => { const e = q.map((v, i) => v - p[0][i]), t = d.reduce((s, v, i) => s + v * e[i], 0) / e.reduce((s, v) => s + v * v, 0); return t >= 0 && t <= 1; });
        if (on && (best === null || (back ? z > best : z < best))) best = z;
    }
    m.pose = pose;
    return best;
}

/**
 * Puts pieces on a body.
 *
 * @param make draws the body: make(fit), fit tells what it wears and how deep that is, see fitOf
 * @param gear four suits or nothing, from head to feet, each with boxes that name their piece
 * @param extra (m, fit) adds what belongs to an occupation
 */
export function dress(make, gear = [], extra) {
    const fit = fitOf(gear), m = make(fit);
    m.piece = undefined;
    extra?.(m, fit);
    gear.forEach((suit, i) => suit?.bones.forEach((b) => {
        const mine = m.bones.find((q) => q.name === b.name);
        for (const c of b.cubes) if (c.piece === PIECES[i]) mine.cubes.push({ ...c });
    }));
    return pack(m);
}
export function pack(m) {
    for (let h = 128; ; h *= 2) {
        m.th = h;
        m.tex = new Uint8ClampedArray(m.tw * h * 4);
        m.glow = new Uint8ClampedArray(m.tw * h * 4);
        try { return m.pack(); } catch (e) { if (e.message !== 'texture full') throw e; }
    }
}
/** The few numbers of a set of armor that a body and an occupation's own item need. */
export function fitOf(gear) {
    const alone = (i) => { const m = skeleton('part'); gear[i]?.bones.forEach((b) => m.bones.find((q) => q.name === b.name).cubes.push(...b.cubes.filter((c) => c.piece === PIECES[i]).map((c) => ({ ...c, uv: [0, 0] })))); return m; };
    const [helmet, chest] = [alone(0), alone(1)], most = (m, pts, back) => pts.map(([x, y]) => depth(m, x, y, back)).filter((v) => v !== null).reduce((a, b) => (back ? Math.max(a, b) : Math.min(a, b)), back ? 2.3 : -2.3);
    const opaque = !!gear[0] && !gear[0].open;
    // Over the mouth: a helmet that covers this is closed.
    const face = opaque ? [[0, 26], [1.2, 26], [0, 25]].map(([x, y]) => depth(helmet, x, y)).filter((z) => z !== null && z < -3) : [];
    return {
        has: PIECES.map((_, i) => !!gear[i]),
        // Cloth of its own that hangs behind.
        skirt: gear.some((g, i) => g?.bones.find((b) => b.name === 'skirt_back').cubes.some((c) => c.piece === PIECES[i])), closed: face.length === 3, snout: face.length ? Math.min(...face) : null,
        brow: gear[0] ? Math.min(-4, ...[[0, 31], [2, 31], [0, 32]].map(([x, y]) => depth(helmet, x, y) ?? 0)) : -4.2,
        back: most(chest, [[0, 22], [0, 18], [2.5, 20], [-2.5, 20], [2.5, 15], [0, 14]], true), front: most(chest, [[0, 21], [2, 19], [0, 17], [-2, 15], [0, 14]], false),
    };
}
