// Metal: a smith made these. I a soldier's tool that has been used, II the same well kept, III good
// work by a master, IV blackened fittings with gold bands, V an heirloom with gold let into it, a
// garnet, and a strip of red cloth tied on for someone who didn't come back.
import { circ, curve, line, poly } from './pix.mjs';
import { between, crescent, cut, flat, stroke } from './kit.mjs';
import { kinds } from './parts.mjs';

const garnet = (u, v, r, d) => circ('garnet', u, v, r, d, { shade: (a, b) => (b > v + 0.4 ? 4 : b > v - 0.6 ? 2 : 1) });
const round = (u, v) => (v > 1 ? 4 : v > -0.8 ? 2 : 1);
const of = (step, values) => values[step - 1];
const old = (step) => (step === 1 ? { worn: 0.16 } : {});

/** The iron or steel around the end of the haft, for every head on one. */
function collar(step, to, wide = 4.6) {
    const k = step >= 4 ? 'black' : 'm';
    return [
        line(k, [[-1.8, 0, wide - 0.3], [to, 0, wide]], 4, { shade: round, ...old(step) }),
        ...(step === 1 ? [line('leather', [[0.6, 2.2, 1.2], [1.4, -2.2, 1.2]], 5)] : []),
        ...(step === 3 ? [circ('gold', 0, 0, 0.8, 5), circ('gold', to - 1.6, 0, 0.8, 5)] : []),
        ...(step >= 4 ? [stroke('gold', [[-1.6, 2.4, 1.3], [-1.6, -2.4, 1.3]], 5)] : []),
    ];
}

/** A cross guard, arms wide to each side. */
function guard(step, arm) {
    if (step <= 2) {
        return [
            line('m', [[0.8, arm, 2.7], [0, 0, 2.8], [0.2, -arm, 2.7]], 4, old(step)),
            ...(step === 2 ? [circ('m', 0.9, arm, 1.6, 5), circ('m', 0.3, -arm, 1.6, 5)] : []),
        ];
    }
    const k = step >= 4 ? 'black' : 'm', w = step === 5 ? 3.4 : 2.9, far = arm + (step === 5 ? 2.6 : 1.2);
    return [
        ...[1, -1].map((s) => line(k, curve([0.2, 0], [step === 5 ? -0.6 : 0.4, 0.6 * far * s], [3.6, far * s], w, 2), 4)),
        ...[1, -1].map((s) => circ(step >= 4 ? 'gold' : 'm', 4.2, far * s, step === 5 ? 1.6 : 1.35, 5)),
        ...(step === 5 ? [1, -1].map((s) => circ('gold', 1.6, (far + 1) * s, 1, 5)) : []),
        poly(step >= 4 ? 'gold' : 'm', [[-1.4, 2.5], [2.4, 2], [5, 0], [2.4, -2], [-1.4, -2.5]], 5, { shade: (u, v) => (v > 0.6 ? 4 : v > -0.9 ? 2 : 1) }),
        ...(step === 5 ? [garnet(1.3, 0, 1.5, 6)] : []),
    ];
}
/** An oath in gold, letter by letter. */
const oath = (from, to, v = 0) => [...Array(Math.floor((to - from) / 2.5) + 1)].map((_, i) =>
    stroke('gold', [[from + i * 2.5, v + 0.35, 1.05], [from + 0.9 + i * 2.5, v - 0.35, 1.05]], 3, i % 2 ? 3 : 4));

function straight_blade(step, kind) {
    const great = kind === 'greatsword', w = (great ? 3.3 : 2.2) * of(step, [1, 1.02, 1.08, 1.14, 1.25]);
    const len = great ? 26 : 26.4, foot = great ? 7 : 0;
    const groove = of(step, [0, 0.55, 0.75, 0.8, 0.95]), to = len * of(step, [0, 0.5, 0.68, 0.68, 0.7]);
    const shade = (u, v) => (v > w * 0.52 ? 4 : u < to && Math.abs(v) < groove ? 1 : v > 0 ? 3 : 2);
    // V is drawn in and widens again: a shape of its own from afar.
    const side = step === 5
        ? [[foot + 3, w * 0.8], [foot + 4.4, w * 1.35], [foot + 6.6, w * 0.95], [len - 13 + foot * 0.4, w * 0.82], [len - 8.4, w], [len, 0]]
        : [[foot, w], [len - 6.5, w * 0.9], [len, 0]];
    return [
        // The greatsword's second grip above the guard, and the lugs that keep a blade off the hand.
        ...(great ? [
            line(step >= 4 ? 'oxblood' : 'leather', [[2, 0, 3.4], [8, 0, 3.6]], 2),
            ...[1, -1].map((s) => poly('m', [[foot - 0.6, 1.4 * s], [foot + 2.6, 1.4 * s], [foot + 4.4, (w + 2.9) * s], [foot + 1.6, (w + 1.2) * s]], 3, old(step))),
        ] : []),
        poly('m', [...side, ...side.slice(0, -1).map(([u, v]) => [u, -v]).reverse()], 2, { shade, ...old(step) }),
        // Notches nobody ground out.
        ...(step === 1 ? [cut([[11, -w - 1], [12.2, -w + 0.9], [13.6, -w - 1]]), cut([[17.5, w + 1], [18.4, w - 0.9], [19.6, w + 1]])] : []),
        ...(step === 5 ? oath(foot + 7, to) : []),
        ...guard(step, great ? 7.4 : 5.2),
    ];
}

function cleaver_blade(step, kind) {
    const great = kind === 'greatsword', g = (great ? 1.3 : 1) * of(step, [1, 1, 1.05, 1.08, 1.12]), len = great ? 25.4 : 25;
    // A falchion: the back straight, the belly heavy towards the tip.
    const back = 2.3 * g, belly = 4.9 * g;
    const pts = [[0, back], [len - 7, back + 0.6], ...(step >= 3 ? [[len - 5.6, back + 2], [len - 4.4, back - 0.6]] : []), [len, -2.4],
        [len - 2.6, -belly * 0.86], [len - 7, -belly], [len - 13, -belly * 0.76], [2, -2.2 * g], [0, -2.2 * g]];
    const edge = (u) => -belly * Math.min(1, 0.45 + (u / (len - 7)) * 0.55);
    return [
        poly('m', pts, 3, { shade: (u, v) => (v > back - 1 ? 4 : v > back - 2.2 ? 1 : v > edge(u) + 2.3 ? 2 : 3), ...old(step) }),
        ...(step === 1 ? [cut([[14, -belly - 1], [15, -belly + 1.6], [16.6, -belly - 1]])] : []),
        ...(step >= 3 ? [6.5, 9.5, 12.5].slice(0, step - 2).map((u) => circ('erase', u + 5, -0.6, 0.85)) : []),
        ...(step === 5 ? [stroke('gold', [[5, back - 1.7, 1.1], [len - 7, back - 1.3, 1.1]], 4, 3)] : []),
        ...guard(step, great ? 6.6 : 4.4),
    ];
}

function shiv_blade(step, kind) {
    const shade = (w) => (u, v) => (v > w * 0.45 ? 4 : Math.abs(v) < 0.5 && step >= 2 ? 1 : v > 0 ? 3 : 2);
    if (kind === 'spear') {
        const w = of(step, [2.7, 2.8, 3.1, 3.3, 3.7]), len = 13.8;
        return [
            // Wings, so that nothing runs up the shaft.
            ...(step >= 2 ? [1, -1].map((s) => poly(step >= 4 ? 'black' : 'm', [[-0.6, 1.2 * s], [1.8, 1.2 * s], [4 + step * 0.3, (4.6 + step * 0.55) * s], [1.4, (3.4 + step * 0.5) * s]], 3)) : []),
            poly('m', [[1.6, 1.2], [4.6, w], [7, w * 0.92], [len, 0], [7, -w * 0.92], [4.6, -w], [1.6, -1.2]], 2, { shade: shade(w), ...old(step) }),
            ...(step === 5 ? oath(5.4, 9) : []),
            ...collar(step, 2.4, 3.9),
            ...(step === 5 ? [garnet(1.6, 0, 1.3, 6)] : []),
        ];
    }
    const w = of(step, [1.7, 1.75, 1.9, 2, 2.3]), len = 19;
    return [
        poly('m', [[0, w], [len * 0.45, w * 0.86], [len, 0], [len * 0.45, -w * 0.86], [0, -w]], 2, { shade: shade(w), ...old(step) }),
        ...(step === 1 ? [cut([[8, -w - 1], [9, -w + 0.8], [10.2, -w - 1]])] : []),
        ...(step === 5 ? oath(5.6, 11) : []),
        ...guard(step, 3.2),
    ];
}

function hook_blade(step, kind) {
    const spear = kind === 'spear', fat = of(step, [1, 1, 1.1, 1.2, 1.35]);
    // The dagger's bends forward like a claw, the spear's is a glaive with a hook on its back.
    const outer = spear ? [[0, 2.3], [9, 5.4], [14, -3.4]] : [[0, 2.1], [15, 7.4], [18.6, -6]];
    const inner = spear ? [[1, -2.6 * fat], [6, -5.2 * fat], [14, -3.4]] : [[0, -2], [10.4 - 1.5 * (fat - 1), 1.8 - 3 * (fat - 1)], [18.6, -6]];
    return [
        ...(spear && step >= 2 ? [line(step >= 4 ? 'black' : 'm', curve([1.4, 1], [5, 3.6], [2.6 - step * 0.3, 5.4 + step * 0.5], 2.8, 1), 3)] : []),
        crescent('m', outer, inner, 2, { ...flat(1), ...old(step) }),
        crescent('m', between(outer, inner, 0.28), inner, 2, { ...flat(3), ...old(step) }),
        crescent('m', between(outer, inner, 0.64), inner, 2, flat(4)),
        ...(step >= 4 ? [crescent('gold', between(outer, inner, 0.14), between(outer, inner, 0.36), 3, { shade: (u) => (Math.floor(u * 0.7) % 2 ? 3 : 2) })] : []),
        ...(step === 3 ? [circ('erase', spear ? 6 : 6.4, spear ? 0 : 1.6, 0.8)] : []),
        ...(spear ? collar(step, 2.4, 3.9) : guard(step, 3)),
    ];
}

/** Outer and inner curve of a scythe's or sickle's blade. The outer is the back. */
export function sweep(part, kind, fat = 1) {
    const hook = part === 'reaping_hook';
    const [outer, near] = kind === 'sickle'
        ? hook ? [[[3, 2.5], [20.5, -1], [5, -17]], [10.6, -4]] : [[[3, 2.5], [18.4, 2], [10.4, -17.6]], [10.8, -1.4]]
        : hook ? [[[5.6, 3], [9.6, -15], [-12, -24]], [3.4, -12]] : [[[5.4, 3], [9, -14], [-7, -26]], [2.6, -13]];
    const thick = (kind === 'sickle' ? 1.25 : 1.1) * (hook ? 1.18 : 1) * fat, mid = outer[1];
    return { outer, inner: [[-0.4, -1.4], [mid[0] + (near[0] - mid[0]) * thick, mid[1] + (near[1] - mid[1]) * thick], outer[2]] };
}
function scythe_blade(step, kind, part = 'scythe_blade') {
    const { outer, inner } = sweep(part, kind, of(step, [0.92, 0.96, 1.04, 1.1, 1.2])), small = kind === 'sickle';
    const mid = (t, share) => {
        const p = between(outer, inner, share), s = 1 - t;
        return [0, 1].map((n) => s * s * p[0][n] + 2 * s * t * p[1][n] + t * t * p[2][n]);
    };
    const notch = mid(0.62, 1.05);
    return [
        // The back stiff and dark, the inside ground thin and bright.
        crescent('m', outer, inner, step === 1 ? 2 : 3, { ...flat(step === 1 ? 2 : 1), ...old(step) }),
        crescent('m', between(outer, inner, 0.36), inner, 2, { ...flat(3), ...old(step) }),
        crescent('m', between(outer, inner, 0.68), inner, 2, { ...flat(4), keen: true }),
        ...(step === 1 ? [circ('erase', ...notch, 1.1)] : []),
        ...(step >= 4 ? [crescent('gold', between(outer, inner, 0.18), between(outer, inner, 0.42), 4, { shade: (u, v) => (Math.floor((u + v) * 0.6) % 2 ? 3 : 2) })] : []),
        // Pierced like the window of a chapel.
        ...(step === 5 ? [circ('erase', ...mid(0.34, 0.68), 1), circ('erase', ...mid(0.5, 0.68), 0.9)] : []),
        ...(step >= 3 ? [poly('m', [[0.6, 1], [5, 1], [small ? 3.4 : 5.2, 4.6 + step * 0.8]], 3, { shade: (u) => (u > 3.4 ? 4 : 1) })] : []),
        ...(step >= 3 && !small ? [poly('m', [[4, 2], [6.4, 1.2], [7 + step * 0.6, 0], [4, -1.8]], 3, { shade: (u, v) => (v > 0 ? 4 : 1) })] : []),
        ...collar(step, 4.6),
        ...(step === 5 ? [stroke('gold', [[4.8, 2.8, 1.3], [4.8, -2.8, 1.3]], 5), garnet(1.6, 0, 1.5, 6)] : []),
    ];
}
const reaping_hook = (step, kind) => scythe_blade(step, kind, 'reaping_hook');

/** One bit of an axe, out to the front at s -1, to the back at s 1. */
export function bit(size, c, s, beard) {
    const at = (u, v) => [c + u * size, v * size * s];
    return {
        body: [at(2, 0.6), at(2.4, 4), at(5.6, 9), at(3.4, 11.2), at(0, 12), at(-4, 11.4), at(-beard, 9), at(-2.8, 4), at(-2, 0.6)],
        edge: [at(4.6, 7.8), at(5.6, 9), at(3.4, 11.2), at(0, 12), at(-4, 11.4), at(-beard, 9), at(-beard + 1.6, 8), at(-3.4, 9), at(0, 9.7), at(2.8, 9)],
    };
}
const axeSize = (step, kind) => (kind === 'hatchet' ? 0.86 : 1.12) * of(step, [0.94, 0.96, 1, 1.02, 1.06]);
function axe_head(step, kind) {
    const size = axeSize(step, kind), c = 4, { body, edge } = bit(size, c, -1, of(step, [6, 6, 7.6, 8, 8.8]));
    return [
        ...(step === 1 ? [line('wood', [[0, 0, 3.2], [c + 4 * size, 0, 3.2]], 4)] : []),
        // What the back is good for: a flat poll, then a beak.
        step <= 2 ? poly('m', [[c - 2, 0], [c + 2, 0], [c + 2.2, 3.6 * size], [c - 2.2, 3.6 * size]], 4, { shade: (u) => (u > c ? 3 : 1), ...old(step) })
            : poly(step >= 4 ? 'black' : 'm', [[c - 1.8, 1], [c + 2.2, 1], [c + 1, 4 * size], [c - 2.4, (5 + step) * size]], 4, { shade: (u) => (u > c ? 4 : 2) }),
        poly('m', body, 3, { shade: (u) => (u > c + 1 ? 3 : 2), ...old(step) }),
        poly('m', edge, 2, { ...flat(4), keen: step > 1, ...old(step) }),
        ...(step === 1 ? [cut([[c + 1, -13 * size], [c + 0.2, -10.6 * size], [c - 1, -13 * size]])] : []),
        ...(step >= 4 ? [stroke('gold', [[c + 3.2 * size, -6.4 * size, 1.1], [c - 0.4, -7.4 * size, 1.1], [c - 4 * size, -7 * size, 1.1]], 4)] : []),
        ...(step === 5 ? [circ('erase', c, -5 * size, 1.05)] : []),
        ...(step >= 3 ? [poly('m', [[c + 1, 1.8], [c + 5 * size + step * 0.5, 0], [c + 1, -1.8]], 3, { shade: (u, v) => (v > 0 ? 4 : 1) })] : []),
        ...collar(step, c + 0.6, 4),
        ...(step === 5 ? [garnet(c - 0.6, 0, 1.5, 6)] : []),
    ];
}
function twin_axe(step, kind) {
    const size = axeSize(step, kind) * 0.88, c = 4;
    return [
        ...(step === 1 ? [line('wood', [[0, 0, 3.2], [c + 4 * size, 0, 3.2]], 4)] : []),
        ...[1, -1].flatMap((s) => {
            const { body, edge } = bit(size, c, s, of(step, [5.4, 5.4, 6.4, 6.8, 7.6]));
            return [
                poly('m', body, 3, { shade: (u) => (u > c + 1 ? 3 : 2), ...old(step) }),
                poly('m', edge, 2, { ...flat(s > 0 ? 4 : 3), keen: s < 0 && step > 1, ...old(step) }),
                ...(step >= 4 ? [stroke('gold', [[c + 3.2 * size, 6.4 * size * s, 1.1], [c - 0.4, 7.4 * size * s, 1.1], [c - 4 * size, 7 * size * s, 1.1]], 4)] : []),
            ];
        }),
        ...(step >= 3 ? [poly('m', [[c + 1, 1.8], [c + 6 * size + step * 0.6, 0], [c + 1, -1.8]], 3, { shade: (u, v) => (v > 0 ? 4 : 1) })] : []),
        ...collar(step, c + 0.6, 4),
        ...(step === 5 ? [garnet(c, 0, 1.6, 6)] : []),
    ];
}

/** Light on a block, from its top down to where the haft goes in. */
export const lit = (c, s = 1) => (u) => (u > c + 1.8 * s ? 4 : u > c - 1 * s ? 3 : u > c - 2.8 * s ? 2 : 1);
function maul_head(step, kind) {
    if (kind === 'mace') return flanged(step);
    const c = 5.4, shade = lit(c), both = (f) => [1, -1].flatMap(f);
    if (step <= 2) {
        const w = step === 1 ? 3.6 : 3.8;
        return [
            line('wood', [[0, 0, 3.4], [c + 5, 0, 3.4]], 4),
            poly('m', [[c - w + 0.4, 7], [c + w - 0.4, 7], [c + w, 6], [c + w, -6], [c + w - 0.4, -7], [c - w + 0.4, -7], [c - w, -6], [c - w, 6]], 6, { shade, ...old(step) }),
            ...both((s) => stroke('m', [[c - 3, 4.6 * s, 1], [c + 3, 4.6 * s, 1]], 6, 1)),
            ...collar(step, 0.6, 4.4),
        ];
    }
    const far = of(step, [0, 0, 8.6, 9, 9.4]), wide = of(step, [0, 0, 4, 4.3, 4.8]);
    return [
        poly(step >= 4 ? 'gold' : 'm', [[c + 2, 1.8], [c + 6.6 + step * 0.25, 0], [c + 2, -1.8]], 3, { shade: (u, v) => (v > 0 ? 4 : 1) }),
        // Narrow at the eye, flaring to two faces.
        ...both((s) => [
            poly('m', [[c - 2.4, 0], [c + 2.4, 0], [c + 2.6, 4 * s], [c + wide, 5.6 * s], [c + wide, far * s], [c - wide, far * s], [c - wide, 5.6 * s], [c - 2.6, 4 * s]], 6, { shade }),
            stroke(step >= 4 ? 'gold' : 'm', [[c - wide, 5.8 * s, 1.1], [c + wide, 5.8 * s, 1.1]], step >= 4 ? 7 : 6, step >= 4 ? undefined : 1),
        ]),
        ...collar(step, c + 2.6, 5),
        ...(step === 5 ? [garnet(c, 0, 1.7, 6)] : []),
    ];
}
/** The mace: ridges of steel around a core, broad shoulders and a point. */
function flanged(step) {
    const c = 6, w = of(step, [5, 5.4, 6.2, 6.6, 7.4]);
    return [
        line('m', [[c + 3, 0, 3], [c + 6 + step * 0.7, 0, 0.8]], 4, { shade: (u, v) => (v > 0 ? 4 : 1), ...old(step) }),
        ...[1, -1].map((s) => poly('m', [[c - 5, 1 * s], [c - 3.4, 3.2 * s], [c - 1, w * 0.72 * s], [c + 0.6, w * s], [c + 2.6, w * 0.92 * s], [c + 4.6, 2.6 * s], [c + 5, 0]], 6, {
            shade: (u, v) => { const a = Math.abs(v) / w; return a > 0.66 ? (v > 0 ? 4 : 3) : a > 0.4 ? 1 : 2; }, ...old(step),
        })),
        line('m', [[c - 5, 0, 2.2], [c, 0, 3], [c + 5, 0, 2]], 7, { shade: (u, v) => (v > 0 ? 4 : 2), ...old(step) }),
        // The ridges end in teeth.
        ...(step >= 3 ? [1, -1].flatMap((s) => [cut([[c - 1.6, w * 1.1 * s], [c - 0.6, w * 0.72 * s], [c - 0.2, w * 1.1 * s]].map(([u, v]) => [u - 0.6, v]))]) : []),
        ...(step >= 4 ? [1, -1].map((s) => stroke('gold', [[c - 3.6, 2.3 * s, 1], [c + 0.4, 3.4 * s, 1], [c + 4.2, 1.9 * s, 1]], 7)) : []),
        ...collar(step, 1.4, 4.6),
        ...(step === 5 ? [garnet(c + 0.4, 0, 1.5, 8)] : []),
    ];
}

function grave_slab(step, kind) {
    if (kind === 'mace') return studded(step);
    // A slab as heavy as a gravestone, arched on top, with lines nobody can read any more.
    const w = of(step, [6.8, 7, 7.4, 7.8, 8.4]), c = 4.6;
    const arch = (g) => [[c - 4.4 * g, w * g], [c + 4.4 * g, w * g], [c + 6.4 * g, w * 0.7 * g], [c + 6.4 * g, -w * 0.7 * g], [c + 4.4 * g, -w * g], [c - 4.4 * g, -w * g]];
    return [
        poly('m', arch(1), 6, { shade: (u, v) => (v > w * 0.72 ? 4 : v > -w * 0.72 ? 1 : 2), ...old(step) }),
        poly('m', arch(0.74), 5, { shade: (u) => (u > c + 3 ? 3 : 2), ...old(step) }),
        ...[2.6, 0.4, -1.8].map((u, i) => stroke(step === 5 ? 'gold' : 'm', [[c + u, (3.8 - i * 0.7), 0.9], [c + u, -(3.4 - (i % 2) * 1.6), 0.9]], 5, step === 5 ? 3 : 0)),
        ...(step === 1 ? [cut([[c + 6, -3], [c + 2.6, -4], [c + 4, -7]])] : []),
        ...(step >= 4 ? [1, -1].map((s) => stroke('gold', [[c - 5, w * 0.86 * s, 1.1], [c + 4.4, w * 0.86 * s, 1.1]], 7)) : []),
        ...(step >= 3 ? [1, -1].flatMap((s) => [circ(step >= 4 ? 'gold' : 'm', c - 3.6, w * 0.5 * s, 0.9, 7)]) : []),
        ...collar(step, 1.4, 5),
        ...(step === 5 ? [garnet(c + 4.4, 0, 1.4, 7)] : []),
    ];
}
/** The slab's small sister: a stone in an iron cage, with studs, then spikes. */
function studded(step) {
    const c = 6.4, r = of(step, [4.6, 4.7, 4.9, 5.1, 5.4]);
    const around = [90, 45, 0, -45, -90, 135, -135];
    return [
        ...around.map((deg) => {
            const x = Math.cos((deg * Math.PI) / 180), y = Math.sin((deg * Math.PI) / 180), far = r + of(step, [1, 1.2, 2.4, 2.8, 3.4]), w = step <= 2 ? 1.3 : 1.7;
            return poly(step >= 4 ? 'gold' : 'm', [[c + x * (r - 1) - y * w, y * (r - 1) + x * w], [c + x * far, y * far], [c + x * (r - 1) + y * w, y * (r - 1) - x * w]], 4, { shade: () => (y > -0.2 ? 4 : 2) });
        }),
        circ(step >= 4 ? 'black' : 'm', c, 0, r, 7, { shade: (u, v) => { const l = (u - c) * 0.7 + v; return l > r * 0.62 ? 4 : l > 0 ? 3 : l > -r * 0.6 ? 2 : 1; }, ...old(step) }),
        stroke(step >= 4 ? 'gold' : 'm', [[c - r + 0.6, 0, 1.1], [c + r - 0.6, 0, 1.1]], 7, step >= 4 ? undefined : 0),
        stroke(step >= 4 ? 'gold' : 'm', [[c, r - 0.6, 1.1], [c, -r + 0.6, 1.1]], 7, step >= 4 ? undefined : 0),
        ...(step === 5 ? [garnet(c, 0, 1.7, 8)] : []),
        ...collar(step, 1.6, 4.4),
    ];
}

export const head = { straight_blade, cleaver_blade, shiv_blade, hook_blade, scythe_blade, reaping_hook, axe_head, twin_axe, maul_head, grave_slab };

/** Short grips and long ones, slim shafts and stout ones. */
export function handle(step, kind, part) {
    const { len, handle: length, grip, sword } = kinds[kind];
    const stout = part === 'short_haft', tail = part === 'long_grip';
    const haft = (length === 'long' && !sword) || len > 12, end = -len + (stout ? 4.4 : tail ? -1.2 : 0), hand = -grip + (stout ? 2 : 0);
    // Leather only where the hands are; on a sword that's all of it.
    const from = haft ? Math.max(end + 1, hand - 5) : end + 1, to = haft ? hand + 4.6 : -0.6;
    const skin = step >= 4 ? 'oxblood' : 'leather', wood = step <= 2 ? 'wood' : 'ash', thick = stout ? 0.8 : 0;
    const band = (u, k = step >= 4 ? 'gold' : 'm') => stroke(k, [[u, 2 + thick / 2, 1.3], [u, -2 - thick / 2, 1.3]], 5);
    const shaft = !haft ? [] : [line(wood, step === 1 && !stout
        // Cut from a branch, not quite straight.
        ? curve([end, 0.6], [end * 0.6, -0.9], [0, 0], 2.8, 3.2, 12) : [[end, 0, 3 + thick], [0, 0, 3.3 + thick]], 3)];
    const pommel = step === 5 ? [
        poly('black', [[end + 2, 2], [end + 0.8, 2.8], [end - 1.2, 2.1], [end - 2.6, 0], [end - 1.2, -2.1], [end + 0.8, -2.8], [end + 2, -2]], 5),
        circ('gold', end, 0, 1.5, 6), circ('garnet', end, 0, 0.75, 7, flat(3)),
    ] : haft ? [
        line(step === 4 ? 'black' : 'm', [[end - 0.4, 0, 3.2 + thick], [end + 1.4, 0, 3.6 + thick]], 4, old(step)),
        ...(step === 4 ? [band(end + 2.4)] : []),
    ] : tail
        // Drawn out like a pear, for a second hand to pull at.
        ? [line(step === 4 ? 'black' : 'm', [[end - 1, 0, 3.6], [end + 2.4, 0, 2.6]], 4, old(step)), ...(step === 4 ? [band(end + 2.6)] : [])]
        : [circ(step === 4 ? 'black' : 'm', end, 0, 2.4, 4, old(step)), ...(step >= 3 ? [circ(step === 4 ? 'gold' : 'm', end, 0, 1.1, 5, step === 4 ? {} : flat(1))] : [])];
    const cloth = step === 5 ? [
        line('oxblood', curve([-1.8, -1.6], [-4.5, -5.5], [-9, -5.2], 2.2, 1), 1, { shade: (u, v) => (v > -4.6 ? 3 : 2) }),
        // Next to a sword's guard a second strip would only be clutter.
        ...(haft ? [line('oxblood', curve([-1.8, -1.6], [-6.5, -3.6], [-7, -8.4], 1.8, 0.9), 1)] : []),
    ] : [];
    return [
        ...cloth, ...shaft,
        line(skin, [[from, 0, 3.6 + thick], [to, 0, 3.6 + thick]], 4, flat(2)),
        ...[...Array(Math.max(0, Math.floor((to - from) / 2.3)) + 1)].map((_, i) =>
            stroke(skin, [[from + i * 2.3, -2 - thick / 2, 0.9], [from + 0.9 + i * 2.3, 2 + thick / 2, 0.9]], 4, step === 1 ? 0 : 1)),
        ...(sword && !stout ? [band((from + to) / 2 - 0.6)] : []),
        ...(haft && step >= 2 && to < -3 ? [band(to + 0.9)] : []),
        ...(stout && haft ? [band(-3)] : []),
        ...pommel,
    ];
}
