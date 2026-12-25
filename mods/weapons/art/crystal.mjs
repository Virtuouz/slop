// Crystal: a good weapon broke, and crystal grew out of the break. I a crack that has begun to
// close, III half the weapon is crystal, V the steel is only splinters in its flesh.
//
// No weapon looks like this yet. It is kept for named ones, to be laid over a kind in shapes.mjs,
// `named`, or drawn as a part of its own. To look at it:
//
//   node mods/weapons/art/crystal.mjs sheet.png
import fs from 'node:fs';
import url from 'node:url';
import { canvas } from './canvas.mjs';
import { circ, curve, line, poly } from './pix.mjs';
import { between, crescent, flat, paint, place, shard, stroke } from './kit.mjs';

// Drawn before the kinds in parts.mjs had their final measures.
const kinds = {
    sword: { head: 'straight', socket: 14.5, len: 9.6, grip: 5 },
    greatsword: { head: 'straight', socket: 18.5, len: 13.8, grip: 7, long: true },
    sickle: { head: 'scythe', socket: 18, len: 13.2, grip: 8 },
    scythe: { head: 'scythe', socket: 31, len: 26.4, grip: 17.5, long: true },
    mace: { head: 'hammer', socket: 20, len: 15.2, grip: 8.5 },
    hammer: { head: 'hammer', socket: 26, len: 21.4, grip: 14.5, long: true },
};
const sweep = (fat) => ({
    outer: [[5.6, 3], [7.5, -14.5], [-13.5, -17]],
    inner: [[5.6 - 5.4 * fat, -1], [3 - 1.6 * fat, -10.5], [-13.5, -17]],
});
// One blade for both: the sickle's is smaller and opened up, so that its tip clears the hand.
const swung = (shapes, kind) => (kind === 'sickle' ? place(shapes, { turn: 56, scale: 0.92, pu: 3, pv: 0 }) : shapes);

const steel = (w) => ({ shade: (u, v) => (v > w * 0.52 ? 4 : v > 0 ? 3 : 2) });
const bright = flat(4);

function straight(tier, kind) {
    const great = kind === 'greatsword', g = great ? 1.2 : 1, len = great ? 25.4 : 27.6;
    const w = 2.5 * g;
    const guard = [
        line('old', [[1, 5.6, 2.7], [0, 0, 3], [1, -5.6, 2.7]], 4),
        circ('crystal', 0.2, 0, 1.4, 6, { shade: (u, v) => (v > 0.2 ? 4 : 2) }),
    ];
    if (tier === 1) {
        return [
            poly('old', [[0, w], [len - 5, w * 0.88], [len, 0], [len - 5, -w * 0.88], [0, -w]], 2, steel(w)),
            // The break runs slanting through the blade, and has healed.
            line('crystal', [[11, w + 0.6, 1.2], [13.2, 0.6, 2.2], [12.8, -0.6, 2.2], [16, -w - 0.6, 1.4]], 3, { shade: (u, v) => (v > -0.4 ? 4 : 2) }),
            shard('crystal', [13, w - 0.6], [17.8, w + 3], 2),
            ...guard,
        ];
    }
    if (tier === 3) {
        return [
            // The blade it lost, in crystal: a little too long and not quite straight.
            shard('crystal', [9, -0.2], [len + 0.4, -0.4], 5.6 * g, 3),
            shard('crystal', [11, 1.4], [20.5, 5.4], 2.8, 2),
            shard('crystal', [10.5, -1.6], [17.5, -5], 2.4, 2),
            poly('old', [[0, w], [13.6, w], [11.2, 0.9], [14.6, -0.2], [11, -1.2], [12.6, -w], [0, -w]], 4, steel(w)),
            line('crystal', [[3.4, 0, 0.9], [11, 0, 1.1]], 5, bright),
            ...guard,
            shard('crystal', [0.5, 3.6], [4.6, 7.4], 2.2, 3),
        ];
    }
    return [
        // One straight blade again, with a single side crystal that breaks its line.
        shard('crystal', [9, 2], [18.4, 6], 3, 3),
        poly('crystal', [[2, 3 * g], [len - 7, 3 * g], [len + 0.4, -0.6], [len - 4, -3 * g], [2, -3 * g]], 4, {
            shade: (u, v) => {
                const ridge = v - 0.7 + (u > len - 8 ? (u - len + 8) * 0.16 : 0);
                if (Math.abs(ridge) < 0.5) return 4;
                return ridge > 0 ? (v > 2.2 * g ? 3 : 2) : v < -1.9 * g ? 2 : 1;
            },
        }),
        // What is left of the old blade, carried apart as the crystal swelled.
        poly('old', [[0, 2.8], [7.6, 2.6], [5.4, 0.8], [8.4, -0.5], [5, -2.7], [0, -2.8]], 5, steel(2.6)),
        poly('old', [[10, 2.6], [15.6, 2.4], [13.8, 0.7], [11.4, 0.9]], 5, { shade: (u, v) => (v > 1.6 ? 4 : 3) }),
        poly('old', [[11, -0.9], [17.4, -0.7], [15.4, -2.9], [12.6, -3]], 5, flat(2)),
        poly('old', [[18.4, 1.9], [21.6, 1.3], [19.6, 0.3]], 5, flat(4)),
        ...guard,
        shard('crystal', [0.5, 3.2], [4.4, 8.6], 2.6, 4), shard('crystal', [0.5, -3.2], [4.4, -8.6], 2.6, 4),
    ];
}

function scythe(tier, kind) {
    const { outer, inner } = sweep([1, 0, 1.15, 0, 1.3][tier - 1]);
    // A quarter circle of blade, cut across at a height, for where steel ends.
    const steelBlade = [
        crescent('old', outer, inner, 3, flat(1)),
        crescent('old', between(outer, inner, 0.36), inner, 2, flat(3)),
        crescent('old', between(outer, inner, 0.68), inner, 2, { ...flat(4), keen: true }),
    ];
    const above = (shapes, v0, slant) => shapes.map((s) => ({ ...s, test: (u, v) => v > v0 + slant * Math.sin(u * 2.2) && s.test(u, v) }));
    const crystalBlade = [
        crescent('crystal', outer, inner, 3, flat(1)),
        crescent('crystal', between(outer, inner, 0.34), inner, 3, flat(3)),
        crescent('crystal', between(outer, inner, 0.72), inner, 2, flat(4)),
    ];
    const collar = [
        line('old', [[-1.8, 0, 4.4], [4.8, 0, 4.8]], 4, { shade: (u, v) => (v > 1 ? 4 : v > -0.8 ? 2 : 1) }),
        line('crystal', [[-0.6, 0, 1.2], [3.6, 0, 1.2]], 5, bright),
    ];
    if (tier === 1) {
        return [
            ...swung([
                ...steelBlade,
                line('crystal', [[6, -7.6, 1.4], [2.4, -8.6, 2], [-2, -10.4, 1.4]], 4, { shade: (u) => (u < 2.4 ? 4 : 3) }),
            ], kind),
            ...collar,
        ];
    }
    if (tier === 3) {
        return [
            ...swung([
                ...crystalBlade,
                shard('crystal', [3.4, -8], [7.4, -10.5], 2.2, 2),
                ...above(steelBlade, -7.4, 1.2),
            ], kind),
            ...collar,
            shard('crystal', [2.4, 1.4], [6.4, 6.6], 2.6, 3),
        ];
    }
    return [
        ...swung([
            shard('crystal', [0.8, -8.4], [-6.4, -8.4], 2.2, 2), shard('crystal', [2.6, -5], [-3.6, -4.2], 2.2, 2),
            ...crystalBlade,
            poly('old', [[4.6, -1], [5.6, -4], [2.6, -5.4], [1.6, -2]], 5, flat(2)),
            poly('old', [[3.6, -7.4], [2.8, -10.4], [0.6, -9.6], [1.6, -7]], 5, flat(3)),
            poly('old', [[-1.6, -12.4], [-4.4, -14], [-4.8, -12.8], [-2.4, -11.4]], 5, flat(3)),
        ], kind),
        ...collar,
        shard('crystal', [2.4, 1], [4.6, 9], 3, 4), shard('crystal', [4, 0.4], [9.4, 3.2], 2.6, 4),
    ];
}

function hammer(tier, kind) {
    const c = 5.4;
    const lit = (u) => (u > c + 1.8 ? 4 : u > c - 1 ? 3 : u > c - 2.8 ? 2 : 1);
    const face = (k, s, from, to, o) => poly(k, [[c - 3.6, from * s], [c + 3.6, from * s], [c + 3.8, to * s], [c - 3.8, to * s]], 7, o);
    const neck = [
        line('old', [[-1.8, 0, 4.4], [c - 2, 0, 4.6]], 6, { shade: (u, v) => (v > 1 ? 4 : v > -0.8 ? 2 : 1) }),
        line('crystal', [[-0.8, 0, 1.1], [2, 0, 1.1]], 7, bright),
    ];
    let shapes;
    if (tier === 1) {
        shapes = [
            ...neck,
            face('old', 1, -7.6, 7.6, { shade: lit }),
            line('crystal', [[c + 4, 3.4, 1.4], [c + 0.6, 1.6, 2], [c - 0.6, 3, 1.8], [c - 4, 1, 1.4]], 8, { shade: (u) => (u > c - 1 ? 4 : 3) }),
            shard('crystal', [c + 3, 2.6], [c + 6.4, 4.4], 2, 5),
        ];
    } else if (tier === 3) {
        // One face still iron, the other a druse of crystal.
        shapes = [
            shard('crystal', [c + 1.6, 1], [c + 4.2, 8.6], 3.8, 6), shard('crystal', [c - 1.8, 1], [c - 5, 8.4], 3.8, 5),
            shard('crystal', [c, 0.6], [c - 0.4, 10.4], 4.6, 7),
            ...neck,
            poly('old', [[c + 3.6, 1], [c + 1.6, 2.6], [c + 0.2, 0.8], [c - 1.4, 2.8], [c - 3.6, 1.2], [c - 3.8, -7.8], [c + 3.8, -7.8]], 7, { shade: lit }),
            stroke('old', [[c - 3.6, -5.2, 0.9], [c + 3.6, -5.2, 0.9]], 7, 0),
            line('crystal', [[c - 0.4, 0.4, 1.4], [c + 0.6, -2, 1.1], [c - 0.4, -4, 0.9]], 8, bright),
        ];
    } else {
        // The block it was can still be read: two iron faces, thrown apart by what grew between them.
        shapes = [
            shard('crystal', [c + 1, 1], [c + 7.4, 2.8], 3.2, 5), shard('crystal', [c + 1, -1.4], [c + 6.8, -3.4], 2.8, 5),
            shard('crystal', [c - 1, 2.4], [c - 6.6, 4], 2.6, 5), shard('crystal', [c - 1, -2.4], [c - 6.6, -4], 2.6, 5),
            ...neck,
            shard('crystal', [c, -6], [c, 6.6], 8.4, 7),
            ...[1, -1].flatMap((s) => [
                poly('old', [[c + 4.2, 5.2 * s], [c + 1.4, 6.2 * s], [c - 0.8, 4.8 * s], [c - 4.2, 6 * s], [c - 4.2, 9.6 * s], [c + 4.2, 9.6 * s]], 7, { shade: lit }),
                line('crystal', [[c + 0.2, 5 * s, 1.2], [c - 0.6, 8.2 * s, 0.9]], 8, bright),
            ]),
        ];
    }
    return kind === 'mace' ? place(shapes, { scale: 0.88 }) : shapes;
}

const head = { straight, scythe, hammer };

function handle(tier, kind) {
    const { len, long, grip } = kinds[kind];
    const haft = long && kind !== 'greatsword', end = -len;
    const from = haft ? -grip - 4.5 : end + 1, to = haft ? -grip + 5 : -0.6;
    return [
        ...(haft ? [line('ash', [[end, 0, 3], [0, 0, 3.2]], 3)] : []),
        line('black', [[from, 0, 3.6], [to, 0, 3.6]], 4, flat(2)),
        ...[...Array(Math.floor((to - from) / 2.3) + 1)].map((_, i) => stroke('black', [[from + i * 2.3, -2, 0.9], [from + 0.9 + i * 2.3, 2, 0.9]], 4, 1)),
        // It creeps down the haft, tier by tier, and past the hand.
        ...(haft && tier >= 3 ? [line('crystal', curve([-1, 0.4], [-4, -1.4], [-grip + 6, 0.6], 1.2, 0.9), 5, flat(3))] : []),
        ...(haft && tier === 5 ? [shard('crystal', [-5, 1], [-1.6, 5], 2.2, 3), shard('crystal', [-8, -1], [-5, -4.4], 2, 3)] : []),
        ...(tier === 1 ? [line('old', [[end - 0.6, 0, 3.6], [end + 0.8, 0, 4]], 4), circ('crystal', end, 0, 0.9, 5, bright)]
            : tier === 3 ? [shard('crystal', [end + 1, 0], [end - 3.2, 0], 3.4, 4), line('old', [[end + 1, 2, 1.8], [end + 1, -2, 1.8]], 5)]
                : [shard('crystal', [end + 2, 0], [end - 4, 0], 5, 5), line('old', [[end + 1.6, 2, 1.8], [end + 1.6, -2, 1.8]], 6)]),
    ];
}

if (process.argv[1] === url.fileURLToPath(import.meta.url) && process.argv[2]) {
    const rows = Object.entries(kinds), c = canvas(3 * 210 + 10, rows.length * 210 + 10, '#6C6A6F');
    rows.forEach(([kind, k], row) => [1, 3, 5].forEach((tier, i) => {
        const shapes = [...handle(tier, kind), ...head[k.head](tier, kind)];
        c.image(paint(place(shapes, { du: k.socket })), 32, 32, 10 + i * 210, 10 + row * 210, 6);
    }));
    fs.writeFileSync(process.argv[2], c.png());
}
