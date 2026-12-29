// Things that are worn and held. Our own armor comes from mods/armor/art. The game's armor is drawn here in its shape
// and with our own pixels, and the weapons are stand-ins: in the game all of it is drawn from the loot pool.
import { skeleton } from './figure.mjs';
import { BLACK, bone, chain, DIAMOND, DULL, flat, GOLD, IRON, leather, metal, NETHERITE, paint, pit, rope, tone, wood } from './paint.mjs';
import * as mailcoat from '../../armor/art/mailcoat.mjs';
import * as plate from '../../armor/art/plate.mjs';
import * as wrap from '../../armor/art/wrap.mjs';

const CUTS = { mail: mailcoat, plate, wrap };
const made = new Map();
const keep = (k, f) => made.get(k) ?? made.set(k, f()).get(k);
/** One of our shells: ours('plate_metal', 5). */
export const ours = (name, form) => keep(name + form, () => { const [cut, k] = name.split('_'); return CUTS[cut][k](form, false); });

const TIERS = {
    leather: leather([134, 84, 54]), chain: chain([132, 134, 144]), iron: metal([186, 186, 190], { rivet: 1 }), gold: metal([222, 170, 74]),
    diamond: metal([92, 200, 194], { bright: 1.1 }), netherite: metal([84, 74, 80], { rivet: 1, bright: 1.1 }),
};
/** Leaves only some pixels of a material: keep(face, x, y, w, h). */
const cut = (mat, on) => (f, w, h, r) => { const b = mat(f, w, h, r); return (x, y) => { const v = b(x, y); return on(f, x, y, w, h) ? v : [0, 0, 0, 0, 0]; }; };
/** The game's four pieces: a second skin one pixel out, half a pixel for leggings. */
export const vanilla = (tier) => keep('v' + tier, () => {
    const m = skeleton('vanilla'), M = TIERS[tier], o = { soft: 1 }, edge = (mat, y0) => (f, w, h, r) => { const b = mat(f, w, h, r); return (x, y) => { const v = b(x, y); return f !== 'up' && f !== 'down' && y === y0 ? [...tone(v.slice(0, 3), 0.62), 0, v[4] ?? 1] : v; }; };
    m.open = true;
    m.piece = 'helmet';
    m.box('head', [0, 28, 0], [10, 10, 10], M, o);
    Object.assign(m.bones.find((b) => b.name === 'head').cubes.at(-1), { size: [8, 8, 8], from: [-4, 24, -4], grow: [1.02, 1.02, 1.02], pivot: [0, 28, 0], mat: cut(edge(M, 3), (f, x, y) => (f === 'up' ? true : f === 'down' ? false : f === 'north' ? y < 3 || (y === 3 && x !== 2 && x !== 5 && x !== 1 && x !== 6) || (y < 6 && (x === 0 || x === 7)) : f === 'south' ? y < 6 : y < 4 || (y < 6 && (f === 'east' ? x < 4 || x > 5 : x > 3 || x < 2)))) });
    const box = (b, from, size, g, mat) => { m.box(b, from.map((v, i) => v + size[i] / 2), size, mat, o); m.bones.find((q) => q.name === b).cubes.at(-1).grow = Array.isArray(g) ? g : [g, g, g]; };
    m.piece = 'chestplate';
    box('body', [-4, 12, -2], [8, 12, 4], 1, cut(edge(M, 8), (f, x, y) => f !== 'down' && f !== 'up' && !(f === 'north' && y < 2 && x > 1 && x < 6) && (y < 11 || (x > 1 && x < 6))));
    for (const [n, s] of [['r', 1], ['l', -1]]) box('arm_' + n, [6 * s - 2, 18, -2], [4, 6, 4], [1, 1.02, 1.03], cut(edge(M, 4), (f, x, y) => f !== 'down' && y < 6));
    m.piece = 'leggings';
    box('body', [-4, 12, -2], [8, 12, 4], 0.5, cut(M, (f, x, y) => f !== 'up' && f !== 'down' && y > 6));
    for (const [n, s] of [['r', 1], ['l', -1]]) { box('leg_' + n, [2 * s - 2, 6, -2], [4, 6, 4], [0.4, 0, 0.4 + (s < 0 ? 0.02 : 0)], M); box('shin_' + n, [2 * s - 2, 4, -2], [4, 2, 4], [0.4, 0, 0.4 + (s < 0 ? 0.02 : 0)], cut(M, (f, x, y) => y < 1 || x % 3)); }
    m.piece = 'boots';
    for (const [n, s] of [['r', 1], ['l', -1]]) box('shin_' + n, [2 * s - 2, 0, -2], [4, 5, 4], [0.9, 0.9, 0.9 + (s < 0 ? 0.03 : 0)], cut(edge(M, 1), (f) => f !== 'up'));
    // As the game lets boots end on the ground, not under it.
    for (const n of ['r', 'l']) { const c = m.bones.find((q) => q.name === 'shin_' + n).cubes.at(-1); c.from = [c.from[0], 0.9, c.from[2]]; c.pivot = [c.pivot[0], 3.4, c.pivot[2]]; }
    return m;
});
/** gear('leather', null, ['mail_metal', 1], 'iron'): from head to feet. */
export const gear = (...of) => of.map((g) => (!g ? null : Array.isArray(g) ? ours(...g) : vanilla(g)));

// Held things. The shaft lies along the hand's own direction: forward from a hanging arm, up from a raised one; the
// edge looks down the arm. at 0 is the fist.
const S = { wood: [[126, 92, 60], [150, 150, 154]], iron: [[104, 74, 50], [176, 178, 184]], gold: [[70, 46, 40], [214, 162, 72]], diamond: [[62, 52, 56], [96, 200, 194]], netherite: [[48, 40, 46], [92, 82, 92]] };
export function hold(m, side, kind, tier, { slide = 0 } = {}) {
    const s = side === 'r' ? 1 : -1, b = 'forearm_' + side, x = 6 * s, y = 12.9, [w, e] = S[tier], W = wood(w), E = metal(e, { bright: 1.25 }), D = metal(tone(e, 0.6));
    const B = (dz, dy, dx, l, h, t, mat, rot = 0) => m.box(b, [x + dx, y + dy, -dz - slide], [t, h, l], mat, { rot: [rot, 0, 0] });
    const lash = rope([92, 74, 58]), before = m.bones.find((q) => q.name === b).cubes.length;
    if (kind === 'axe') { B(6, 0, 0, 20, 1.2, 1.2, W); B(12.6, -2.8, 0, 5, 5.2, 1, E); B(12.6, -5.8, 0, 7, 1.4, 0.7, E); B(12.6, 1.2, 0, 2.6, 2.2, 1.8, D); B(0, 0, 0, 3, 1.6, 1.6, lash); }
    if (kind === 'cleaver') { B(1, 0, 0, 7, 1.3, 1.2, W); B(9.5, -2.2, 0, 11, 6, 0.8, E); B(9.5, -5.4, 0, 11.4, 0.9, 0.5, metal([214, 212, 210])); B(13.6, 0, 0, 1.4, 1.4, 0.95, pit); }
    if (kind === 'sword') { B(-0.4, 0, 0, 5, 1.2, 1.2, lash); B(-3.4, 0, 0, 1.6, 1.8, 1.8, D); B(2.6, 0, 0, 1.3, 6, 1.6, D); B(10.6, 0, 0, 15, 2.2, 0.8, E); B(18.8, 0, 0, 1.8, 1.2, 0.7, E); }
    if (kind === 'spear') { B(4, 0, 0, 40, 1.1, 1.1, W); B(26, 0, 0, 6, 2.4, 0.8, E); B(30, 0, 0, 3, 1.2, 0.7, E); B(22.6, 0, 0, 1.6, 1.8, 1.8, lash); }
    if (kind === 'halberd') { B(6, 0, 0, 44, 1.2, 1.2, W); B(30.5, 0, 0, 7, 1.5, 0.9, E); B(24, -3.4, 0, 7, 4.6, 0.9, E); B(24, -6, 0, 9, 1, 0.6, E); B(24, 2.6, 0, 1.6, 4.4, 1, E, 20); B(19.6, 0, 0, 2.4, 2, 2, D); }
    if (kind === 'pick') { B(6, 0, 0, 18, 1.2, 1.2, W); B(14.6, 0, 0, 2.4, 3.4, 1.8, D); for (const d of [1, -1]) { B(14.3, d * 3.4, 0, 1.7, 4.4, 1.3, E, d * 10); B(13, d * 6.8, 0, 1.2, 3.6, 1, E, d * 26); } }
    if (kind === 'crossbow') {
        const C = (dy, dx, dz, h, ww, l, mat, rz = 0) => m.box(b, [x + dx, y + dy, -dz], [ww, h, l], mat, { rot: [0, 0, rz] });
        C(-2, 0, 0.6, 16, 1.6, 1.8, W); C(-9.4, 0, 0.8, 1.6, 2.6, 2.4, D);
        for (const d of [1, -1]) { C(-9, d * 3, 0.8, 1.5, 5, 1.5, E, d * 14); C(-7.4, d * 6.6, 0.8, 1.2, 4, 1.2, E, d * 32); C(-4, d * 4, 0.8, 0.4, 8.8, 0.4, rope([206, 198, 176]), d * 34); }
        C(-6, 0, 1.9, 11, 0.6, 0.6, bone()); C(-11.8, 0, 1.9, 1.4, 1.2, 1.2, E);
    }
    if (kind === 'flask') { m.box(b, [x, y - 2.4, 0], [2.4, 3, 2.4], flat([150, 84, 176], 0.6)).box(b, [x, y - 0.4, 0], [1.2, 1.4, 1.2], bone([170, 176, 166])); }
    for (const c of m.bones.find((q) => q.name === b).cubes.slice(before)) c.held = true;
    return m;
}
