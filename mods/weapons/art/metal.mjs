// Metal: a smith made these. Five forms, one per rarity, and what grows is the smith's craft, not the
// ornament: I a plain soldier's tool, II better made, with a longer guard and more iron on it, III a
// master's shapes, IV blackened fittings and hooks, V the grandest shape, with a little gold on the
// fittings. Engravings are left to named weapons.
import { circ, curve, line, poly } from './pix.mjs';
import { between, crescent, cut, flat, stroke } from './kit.mjs';
import { kinds } from './parts.mjs';

const round = (u, v) => (v > 1 ? 4 : v > -0.8 ? 2 : 1);
const of = (form, values) => values[form - 1];
const both = (f) => [1, -1].flatMap(f);
/** What fittings are made of. */
const fitting = (form) => (form >= 4 ? 'black' : 'm');
const lift = { shade: (u, v) => (v > 0 ? 4 : 1) };

/** The steel around the end of the haft, for every head on one. */
function collar(form, to, wide = 4.6) {
    return [
        line(fitting(form), [[-1.8, 0, wide - 0.3], [to, 0, wide]], 4, { shade: round }),
        ...(form >= 3 ? [stroke(form === 5 ? 'gold' : 'm', [[-1.6, 2.4, 1.3], [-1.6, -2.4, 1.3]], 5, form === 5 ? undefined : 4)] : []),
    ];
}

/** A cross guard, arms wide to each side. */
export function guard(form, arm) {
    if (form === 1) {
        return [line('m', [[0.8, arm, 2.7], [0, 0, 2.8], [0.2, -arm, 2.7]], 4), circ('m', 0.9, arm, 1.6, 5), circ('m', 0.3, -arm, 1.6, 5)];
    }
    const k = fitting(form), far = arm + of(form, [0, 2.4, 1.6, 2, 3]);
    if (form === 2) {
        // Longer, its ends beaten broad.
        return [
            line('m', [[0.2, far, 2.6], [0.2, -far, 2.6]], 4),
            ...both((s) => [poly('m', [[-1.8, (far + 0.8) * s], [2.6, (far + 0.8) * s], [1.6, (far - 1.6) * s], [-1, (far - 1.6) * s]], 5)]),
        ];
    }
    const tip = of(form, [0, 0, 4, 5, 6]), w = of(form, [0, 0, 2.8, 3, 3.4]);
    return [
        ...both((s) => [line(k, curve([0.2, 0], [of(form, [0, 0, 0.4, 0, -0.8]), 0.6 * far * s], [tip, far * s], w, form === 3 ? 2 : 1.4), 4)]),
        // A second pair of arms, bent back over the hand.
        ...(form === 5 ? both((s) => [line(k, curve([-0.4, 0.5 * far * s], [-2, 0.8 * far * s], [-3.4, (far - 0.6) * s], 2.2, 1.1), 4)]) : []),
        ...(form === 3 ? both((s) => [circ('m', tip + 0.4, far * s, 1.35, 5)]) : []),
        poly('m', [[-1.4, 2.5], [2.4, 2], [5, 0], [2.4, -2], [-1.4, -2.5]], 5, { shade: (u, v) => (v > 0.6 ? 4 : v > -0.9 ? 2 : 1) }),
        ...(form === 5 ? [circ('gold', 0.8, 0, 1.4, 6)] : []),
    ];
}
/** Hooks that stand off a blade, to catch another. */
const hooks = (u, v, long, k = 'm', sides = [1, -1]) => sides.map((s) => poly(k, [[u - 1.5, v * 0.6 * s], [u + 1.7, v * 0.6 * s], [u + 1.6 + long * 0.7, (v + long) * s], [u + 0.2, (v + long * 0.55) * s]], 3, { shade: () => (s > 0 ? 4 : 2) }));

function straight_blade(form, kind) {
    const great = kind === 'greatsword', w = (great ? 3.3 : 2.2) * of(form, [1.02, 1.24, 1.24, 1.24, 1.34]);
    const len = great ? 26 : 26.4, foot = great ? 7 : 0;
    const groove = of(form, [0.55, 0.6, 0.75, 0.8, 0.9]), to = len * of(form, [0.5, 0.62, 0.68, 0.68, 0.72]);
    const shade = (u, v) => (v > w * 0.52 ? 4 : u < to && Math.abs(v) < groove ? 1 : v > 0 ? 3 : 2);
    // From III on it is drawn in and widens again towards the point: a shape of its own from afar.
    const waist = of(form, [0, 0, 0.82, 0.74, 0.66]);
    const side = form <= 2 ? [[foot, w], [len - 6.5, w * 0.9], [len, 0]]
        : [[foot, w], [foot + 4.6, w], [len - 14 + foot * 0.4, w * waist], [len - 8, w * of(form, [0, 0, 1, 1.12, 1.3])], [len, 0]];
    return [
        // The greatsword's second grip above the guard, and the lugs that keep a blade off the hand.
        ...(great ? [
            line(of(form, ['leather', 'leather', 'black', 'oxblood', 'oxblood']), [[2, 0, 3.4], [8, 0, 3.6]], 2),
            ...both((s) => [poly('m', [[foot - 0.6, 1.4 * s], [foot + 2.6, 1.4 * s], [foot + 4.4, (w + 2 + form * 0.4) * s], [foot + 1.6, (w + 0.8 + form * 0.2) * s]], 3)]),
        ] : []),
        ...(form >= 4 ? hooks(foot + (great ? 7 : 5), w, form - 1.8) : []),
        poly('m', [...side, ...side.slice(0, -1).map(([u, v]) => [u, -v]).reverse()], 2, { shade }),
        ...guard(form, great ? 7.4 : 5.2),
    ];
}

function cleaver_blade(form, kind) {
    const great = kind === 'greatsword', g = (great ? 1.3 : 1) * of(form, [1, 1.05, 1.1, 1.12, 1.18]), len = great ? 25.4 : 25;
    // A falchion: the back straight, the belly heavy towards the tip.
    const back = 2.3 * g, belly = 4.9 * g;
    // First the point is clipped, then the back grows teeth.
    const teeth = of(form, [[], [len - 7], [len - 7], [len - 7, len - 11], [len - 7, len - 11, len - 15]]), high = of(form, [0, 1.3, 2.1, 2.4, 2.9]);
    const pts = [[0, back], ...teeth.toReversed().flatMap((u) => [[u - 0.6, back + 0.4], [u + 1.6, back + high], [u + 2.4, back - 0.4]]),
        ...(form === 1 ? [[len - 7, back + 0.6]] : []), [len, -2.4],
        [len - 2.6, -belly * 0.86], [len - 7, -belly], [len - 13, -belly * 0.76], [2, -2.2 * g], [0, -2.2 * g]];
    const edge = (u) => -belly * Math.min(1, 0.45 + (u / (len - 7)) * 0.55);
    return [
        poly('m', pts, 3, { shade: (u, v) => (v > back - 1 ? 4 : v > back - 2.2 ? 1 : v > edge(u) + 2.3 ? 2 : 3) }),
        ...(form >= 3 ? [6.5, 9.5, 12.5].slice(0, form - 2).map((u) => circ('erase', u + 5, -0.6, 0.85)) : []),
        ...guard(form, great ? 6.6 : 4.4),
    ];
}

function shiv_blade(form, kind) {
    const shade = (w) => (u, v) => (v > w * 0.45 ? 4 : Math.abs(v) < 0.5 ? 1 : v > 0 ? 3 : 2);
    if (kind === 'spear') {
        const w = of(form, [2.8, 3.1, 3.4, 3.6, 4.1]), len = 13.8, wing = of(form, [0, 2, 2, 2.4, 3]);
        return [
            // Wings, so that nothing runs up the shaft.
            ...both((s) => [poly(fitting(form), [[-0.6, 1.2 * s], [1.8, 1.2 * s], [4.6 + wing * 0.6, (5.7 + wing * 0.7) * s], [1.4, (4.5 + wing * 0.4) * s]], 3)]),
            // A second pair below, bent back.
            ...(form >= 3 ? both((s) => [poly(fitting(form), [[-1.6, 1.2 * s], [0.6, 1.2 * s], [-3, (4 + form * 0.4) * s]], 3)]) : []),
            poly('m', form >= 3
                ? [[1.6, 1.2], [4, w], [5.6, w * 1.02], [8, w * 0.52], [9.4, w * 0.6], [len, 0], [9.4, -w * 0.6], [8, -w * 0.52], [5.6, -w * 1.02], [4, -w], [1.6, -1.2]]
                : [[1.6, 1.2], [4.6, w], [7, w * 0.92], [len, 0], [7, -w * 0.92], [4.6, -w], [1.6, -1.2]], 2, { shade: shade(w) }),
            ...collar(form, 2.4, 3.9),
        ];
    }
    const w = of(form, [1.75, 2.1, 2.3, 2.3, 2.5]), len = 19;
    const side = form <= 2 ? [[0, w], [len * 0.45, w * 0.9], [len, 0]] : [[0, w], [3.4, w], [7.4, w * of(form, [0, 0, 0.66, 0.6, 0.54])], [11.4, w * of(form, [0, 0, 1, 1.1, 1.3])], [len, 0]];
    return [
        ...(form >= 4 ? hooks(3.4, w, form - 2.2) : []),
        poly('m', [...side, ...side.slice(0, -1).map(([u, v]) => [u, -v]).reverse()], 2, { shade: shade(w) }),
        ...guard(form, 3.2),
    ];
}

function hook_blade(form, kind) {
    const spear = kind === 'spear', fat = of(form, [1, 1.12, 1.2, 1.3, 1.45]);
    // The dagger's bends forward like a claw, the spear's is a glaive with a hook on its back.
    const outer = spear ? [[0, 2.3], [9, 5.4], [14, -3.4]] : [[0, 2.1], [15, 7.4], [18.6, -6]];
    const inner = spear ? [[1, -2.6 * fat], [6, -5.2 * fat], [14, -3.4]] : [[0, -2], [10.4 - 1.5 * (fat - 1), 1.8 - 3 * (fat - 1)], [18.6, -6]];
    // Thorns along the back.
    const thorns = spear ? [] : of(form, [[], [], [5.4], [4.4, 8], [3.6, 7, 10.4]]), long = of(form, [0, 0, 1.6, 2, 2.6]);
    return [
        ...(spear ? [line(fitting(form), curve([1.4, 1], [5, 3.6], [2.6 - form * 0.4, 5.8 + form * 0.6], 2.8, 1), 3)] : []),
        ...(spear && form >= 4 ? [line('black', curve([4.6, 2], [8, 4], [6.4, 6 + (form - 4)], 2.2, 0.9), 3)] : []),
        ...thorns.map((u, i) => poly('m', [[u - 1.6, 2 + i * 0.4], [u + 1.4, 2 + i * 0.4], [u - 0.8, 3.4 + long + i * 0.4]], 3, flat(3))),
        crescent('m', outer, inner, 2, flat(1)),
        crescent('m', between(outer, inner, 0.28), inner, 2, flat(3)),
        crescent('m', between(outer, inner, 0.64), inner, 2, flat(4)),
        ...(form === 3 || form === 4 ? [circ('erase', spear ? 6 : 6.4, spear ? 0 : 1.6, 0.8)] : []),
        ...(form === 5 ? [circ('erase', spear ? 4.8 : 5, spear ? 0 : 1, 0.8), circ('erase', spear ? 7.6 : 8.2, spear ? -0.2 : 1.6, 0.8)] : []),
        ...(spear ? collar(form, 2.4, 3.9) : guard(form, 3)),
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
function scythe_blade(form, kind, part = 'scythe_blade') {
    const { outer, inner } = sweep(part, kind, of(form, [0.96, 1.06, 1.12, 1.18, 1.3])), small = kind === 'sickle';
    const mid = (t, share) => {
        const p = between(outer, inner, share), s = 1 - t;
        return [0, 1].map((n) => s * s * p[0][n] + 2 * s * t * p[1][n] + t * t * p[2][n]);
    };
    // Thorns on the back, pointing to the tip.
    const thorns = of(form, [[], [], [0.24, 0.44], [0.22, 0.42], [0.2, 0.38, 0.56]]).map((t) => {
        const a = mid(t - 0.07, 0.12), b = mid(t + 0.05, 0.12), tip = mid(t + 0.1, -of(form, [0, 0, 0.62, 0.62, 0.7]));
        return poly('m', [a, b, tip], 3, flat(3));
    });
    const holes = of(form, [[], [], [], [0.34], [0.3, 0.46]]);
    return [
        ...thorns,
        // The back stiff and dark, the inside ground thin and bright.
        crescent('m', outer, inner, 3, flat(1)),
        crescent('m', between(outer, inner, 0.36), inner, 2, flat(3)),
        crescent('m', between(outer, inner, 0.68), inner, 2, { ...flat(4), keen: true }),
        ...holes.map((t) => circ('erase', ...mid(t, 0.62), 0.95)),
        ...(form >= 2 ? [poly(fitting(form), [[0.6, 1], [5, 1], [small ? 3.4 : 4.4, 5.6 + form * 0.6]], 3, { shade: (u) => (u > 3.4 ? 4 : 1) })] : []),
        ...(form >= 3 && !small ? [poly(fitting(form), [[4, 2], [6.4, 1.2], [7 + form * 0.6, 0], [4, -1.8]], 3, lift)] : []),
        ...collar(form, 4.6),
    ];
}
const reaping_hook = (form, kind) => scythe_blade(form, kind, 'reaping_hook');

/** One bit of an axe, out to the front at s -1, to the back at s 1. */
export function bit(size, c, s, beard) {
    const at = (u, v) => [c + u * size, v * size * s];
    return {
        body: [at(2, 0.6), at(2.4, 4), at(5.6, 9), at(3.4, 11.2), at(0, 12), at(-4, 11.4), at(-beard, 9), at(-2.8, 4), at(-2, 0.6)],
        edge: [at(4.6, 7.8), at(5.6, 9), at(3.4, 11.2), at(0, 12), at(-4, 11.4), at(-beard, 9), at(-beard + 1.6, 8), at(-3.4, 9), at(0, 9.7), at(2.8, 9)],
    };
}
const axeSize = (form, kind) => (kind === 'hatchet' ? 0.86 : 1.12) * of(form, [0.96, 1, 1.02, 1.04, 1.08]);
/** What makes a bit richer: a notch in its beard, then windows, then teeth at its corner. */
const worked = (form, size, c, s) => [
    ...(form >= 3 ? [circ('erase', c - 0.2, 6.4 * size * s, 0.95)] : []),
    ...(form >= 4 ? [circ('erase', c - 2.8 * size, 7.6 * size * s, 0.8)] : []),
    ...(form === 5 ? [circ('erase', c + 2.4 * size, 7.6 * size * s, 0.8)] : []),
];
const horn = (form, size, c, s) => (form >= 4 ? [poly('m', [[c + 2.6 * size, 5.4 * size * s], [c + 4.8 * size, 8 * size * s], [c + (5.8 + form * 0.4) * size, 5.2 * size * s]], 3, flat(4))] : []);
function axe_head(form, kind) {
    const size = axeSize(form, kind), c = 4, { body, edge } = bit(size, c, -1, of(form, [6, 7.2, 8, 8.6, 9.6]));
    return [
        // What the back is good for: a flat poll, then a beak.
        form === 1 ? poly('m', [[c - 2, 0], [c + 2, 0], [c + 2.2, 3.6 * size], [c - 2.2, 3.6 * size]], 4, { shade: (u) => (u > c ? 3 : 1) })
            : form === 2 ? poly('m', [[c - 1.6, 0], [c + 1.6, 0], [c + 2.6, 5 * size], [c - 2.6, 5 * size]], 4, { shade: (u) => (u > c ? 3 : 1) })
                : poly(fitting(form), [[c - 1.8, 1], [c + 2.2, 1], [c + 1, 4 * size], [c - 2.4, (4.4 + form * 1.2) * size]], 4, { shade: (u) => (u > c ? 4 : 2) }),
        ...horn(form, size, c, -1),
        poly('m', body, 3, { shade: (u) => (u > c + 1 ? 3 : 2) }),
        poly('m', edge, 2, { ...flat(4), keen: true }),
        ...worked(form, size, c, -1),
        ...(form >= 2 ? [poly(fitting(form), [[c + 1, 1.8], [c + (3.4 + form * 0.6) * size, 0], [c + 1, -1.8]], 3, lift)] : []),
        ...collar(form, c + 0.6, 4),
    ];
}
function twin_axe(form, kind) {
    const size = axeSize(form, kind) * 0.88, c = 4;
    return [
        ...both((s) => {
            const { body, edge } = bit(size, c, s, of(form, [5.4, 6.2, 7, 7.6, 8.6]));
            return [
                ...horn(form, size, c, s),
                poly('m', body, 3, { shade: (u) => (u > c + 1 ? 3 : 2) }),
                poly('m', edge, 2, { ...flat(s > 0 ? 4 : 3), keen: s < 0 }),
                ...worked(form, size, c, s),
            ];
        }),
        ...(form >= 2 ? [poly(fitting(form), [[c + 1, 1.8], [c + (4 + form * 0.7) * size, 0], [c + 1, -1.8]], 3, lift)] : []),
        ...collar(form, c + 0.6, 4),
    ];
}

/** Light on a block, from its top down to where the haft goes in. */
export const lit = (c, s = 1) => (u) => (u > c + 1.8 * s ? 4 : u > c - 1 * s ? 3 : u > c - 2.8 * s ? 2 : 1);
function maul_head(form, kind) {
    if (kind === 'mace') return flanged(form);
    const c = 5.4, shade = lit(c);
    if (form <= 2) {
        const w = 3.8, far = form === 1 ? 7 : 7.8;
        return [
            line('wood', [[0, 0, 3.4], [c + 5, 0, 3.4]], 4),
            poly('m', [[c - w + 0.4, far], [c + w - 0.4, far], [c + w, far - 1], [c + w, 1 - far], [c + w - 0.4, -far], [c - w + 0.4, -far], [c - w, 1 - far], [c - w, far - 1]], 6, { shade }),
            // II has a thicker ring around each face.
            ...both((s) => (form === 1 ? [stroke('m', [[c - 3, 4.6 * s, 1], [c + 3, 4.6 * s, 1]], 6, 1)] : [
                poly('m', [[c - w - 1, 5.2 * s], [c + w + 1, 5.2 * s], [c + w + 1, (far + 0.4) * s], [c - w - 1, (far + 0.4) * s]], 7, { shade }),
                stroke('m', [[c - w, 4.6 * s, 1], [c + w, 4.6 * s, 1]], 7, 0),
            ])),
            ...collar(form, form === 1 ? 0.6 : 1.4, form === 1 ? 4.4 : 5),
        ];
    }
    const far = of(form, [0, 0, 8.6, 9, 9.4]), wide = of(form, [0, 0, 4, 4.4, 5]);
    return [
        poly(fitting(form), [[c + 2, 1.8], [c + 5.6 + form * 0.5, 0], [c + 2, -1.8]], 3, lift),
        // Narrow at the eye, flaring to two faces.
        ...both((s) => [
            // The corners of the grandest are drawn out to points.
            ...(form >= 4 ? [1, -1].map((e) => poly('m', [[c + (wide - 1.6) * e, (far - 2.4) * s], [c + (wide - 0.4) * e, (far - 0.4) * s], [c + (wide + form * 0.9 - 2) * e, (far + form * 0.7 - 2) * s], [c + wide * e, (far - 3) * s]], 6, flat(e > 0 ? 4 : 2))) : []),
            poly('m', [[c - 2.4, 0], [c + 2.4, 0], [c + 2.6, 4 * s], [c + wide, 5.6 * s], [c + wide, far * s], [c - wide, far * s], [c - wide, 5.6 * s], [c - 2.6, 4 * s]], 6, { shade }),
            stroke(form >= 4 ? 'black' : 'm', [[c - wide, 5.8 * s, form >= 4 ? 1.5 : 1.1], [c + wide, 5.8 * s, form >= 4 ? 1.5 : 1.1]], 7, form >= 4 ? 2 : 1),
        ]),
        ...collar(form, c + 2.6, 5),
        ...(form === 5 ? [circ('gold', c, 0, 1.5, 6)] : []),
    ];
}
/** The mace: ridges of steel around a core, broad shoulders and a point. */
function flanged(form) {
    const c = 6, w = of(form, [5.4, 6, 6.5, 7, 7.8]);
    return [
        line(fitting(form), [[c + 3, 0, 3], [c + 6.6 + form * 0.6, 0, 0.8]], 4, lift),
        // A second row of ridges below the first.
        ...(form >= 4 ? both((s) => [poly('black', [[c - 5.6, 1 * s], [c - 5, (form + 0.4) * s], [c - 2, 3 * s]], 5, flat(s > 0 ? 3 : 1))]) : []),
        ...both((s) => [poly('m', [[c - 5, 1 * s], [c - 3.4, 3.2 * s], [c - 1, w * 0.72 * s], [c + of(form, [0.6, 0.8, 1.2, 1.6, 2]), w * s], [c + 2.6, w * 0.92 * s], [c + 4.6, 2.6 * s], [c + 5, 0]], 6, {
            shade: (u, v) => { const a = Math.abs(v) / w; return a > 0.66 ? (v > 0 ? 4 : 3) : a > 0.4 ? 1 : 2; },
        })]),
        line('m', [[c - 5, 0, 2.2], [c, 0, 3], [c + 5, 0, 2]], 7, { shade: (u, v) => (v > 0 ? 4 : 2) }),
        // The ridges end in teeth.
        ...(form >= 3 ? both((s) => [cut([[c - 2.2, w * 1.1 * s], [c - 1.2, w * 0.72 * s], [c - 0.8, w * 1.1 * s]])]) : []),
        ...collar(form, 1.4, 4.6),
        ...(form === 5 ? [circ('gold', c + 0.2, 0, 1.4, 8)] : []),
    ];
}

function grave_slab(form, kind) {
    if (kind === 'mace') return studded(form);
    // A slab as heavy as a gravestone, arched on top, with lines nobody can read any more.
    const w = of(form, [7, 7.6, 7.6, 7.8, 8.2]), c = 4.6;
    const arch = (g) => [[c - 4.4 * g, w * g], [c + 4.4 * g, w * g], [c + 6.4 * g, w * 0.7 * g], [c + 6.4 * g, -w * 0.7 * g], [c + 4.4 * g, -w * g], [c - 4.4 * g, -w * g]];
    // III stands under a gable, IV and V have spikes at the corners like a cemetery's gate.
    const points = form >= 4 ? [[c + 5.6, w * 0.62], [c + 5.6, -w * 0.62], [c - 4, w * 0.8], [c - 4, -w * 0.8]].slice(0, form === 4 ? 2 : 4) : [];
    return [
        ...(form >= 3 ? [poly('m', [[c + 5.6, w * 0.66], [c + 8.4 + form * 0.3, 0], [c + 5.6, -w * 0.66]], 6, { shade: (u, v) => (v > 0 ? 4 : 2) }),
            // And has a foot on each side of the haft.
            ...both((s) => [poly('m', [[c - 4, w * 0.95 * s], [c - 6.2, w * 0.9 * s], [c - 4, w * 0.45 * s]], 6, flat(s > 0 ? 3 : 1))])] : []),
        ...points.map(([u, v]) => poly('black', [[u - 1.4, v], [u + 1.4, v * 0.8], [u + (u > c ? 2.8 : -1.6), v * (u > c ? 1.36 : 1.42)]], 6, flat(3))),
        poly(form >= 4 ? 'black' : 'm', arch(1), 6, { shade: (u, v) => (v > w * 0.72 ? 4 : v > -w * 0.72 ? 1 : 2) }),
        poly('m', arch(0.74), 5, { shade: (u) => (u > c + 3 ? 3 : 2) }),
        ...[2.6, 0.4, -1.8].map((u, i) => stroke('m', [[c + u, (3.8 - i * 0.7), 0.9], [c + u, -(3.4 - (i % 2) * 1.6), 0.9]], 5, 0)),
        // Rivets hold the rim.
        ...(form >= 2 ? both((s) => [circ(form === 5 ? 'gold' : 'm', c - 3.4, w * 0.84 * s, 1, 7, flat(4)), circ(form === 5 ? 'gold' : 'm', c + 3.8, w * 0.84 * s, 1, 7, flat(4))]) : []),
        ...collar(form, 1.4, 5),
    ];
}
/** The slab's small sister: a stone in an iron cage, with studs, then spikes. */
function studded(form) {
    const c = 6.4, r = of(form, [4.7, 4.8, 4.9, 5.1, 5.4]);
    return [
        ...[90, 45, 0, -45, -90, 135, -135].map((deg) => {
            const x = Math.cos((deg * Math.PI) / 180), y = Math.sin((deg * Math.PI) / 180), far = r + of(form, [1.2, 2, 2.7, 3.2, 3.8]), w = of(form, [1.3, 1.4, 1.7, 1.8, 2]);
            return poly('m', [[c + x * (r - 1) - y * w, y * (r - 1) + x * w], [c + x * far, y * far], [c + x * (r - 1) + y * w, y * (r - 1) - x * w]], 4, { shade: () => (y > -0.2 ? 4 : 2) });
        }),
        circ(fitting(form), c, 0, r, 7, { shade: (u, v) => { const l = (u - c) * 0.7 + v; return l > r * 0.62 ? 4 : l > 0 ? 3 : l > -r * 0.6 ? 2 : 1; } }),
        ...[[[c - r + 0.6, 0, 1.1], [c + r - 0.6, 0, 1.1]], [[c, r - 0.6, 1.1], [c, -r + 0.6, 1.1]]].map((bar) => stroke('m', bar, 7, form >= 4 ? 3 : 0)),
        ...(form === 5 ? [circ('gold', c, 0, 1.6, 8)] : []),
        ...collar(form, 1.6, 4.4),
    ];
}

export const head = { straight_blade, cleaver_blade, shiv_blade, hook_blade, scythe_blade, reaping_hook, axe_head, twin_axe, maul_head, grave_slab };

/** Short grips and long ones, slim shafts and stout ones. */
export function handle(form, kind, part) {
    const { len, handle: length, grip, sword } = kinds[kind];
    const stout = part === 'short_haft', tail = part === 'long_grip';
    const haft = (length === 'long' && !sword) || len > 12, end = -len + (stout ? 4.4 : tail ? -1.2 : 0), hand = -grip + (stout ? 2 : 0);
    // Leather only where the hands are; on a sword that's all of it.
    const from = haft ? Math.max(end + 1, hand - 5) : end + 1, to = haft ? hand + 4.6 : -0.6;
    const skin = of(form, ['leather', 'leather', 'black', 'oxblood', 'oxblood']), wood = form <= 2 ? 'wood' : 'ash', thick = stout ? 0.8 : 0, k = fitting(form);
    const band = (u, wide = 1.3) => stroke('m', [[u, 2 + thick / 2, wide], [u, -2 - thick / 2, wide]], 5);
    const gold = (u) => stroke('gold', [[u, 2 + thick / 2, 1.3], [u, -2 - thick / 2, 1.3]], 5);
    const shaft = haft ? [line(wood, [[end, 0, 3 + thick], [0, 0, 3.3 + thick]], 3)] : [];
    // A knob, a wheel, a wheel with a hollow, a black one with a spike, and a crown of points.
    const spike = (long) => poly(k, [[end - 0.6, 1.3], [end - 2 - long, 0], [end - 0.6, -1.3]], 4, flat(3));
    const pommel = haft ? [
        ...(form >= 3 ? [spike(form === 3 ? 0.4 : 1.2)] : []),
        line(k, [[end - 0.4, 0, 3.2 + thick + (form >= 2 ? 0.5 : 0)], [end + of(form, [1.4, 2, 2, 2.4, 2.4]), 0, 3.6 + thick]], 4),
        ...(form >= 4 ? [(form === 5 ? gold : band)(end + 3)] : []),
    ] : [
        ...(form >= 4 ? [spike(form === 4 ? 0.6 : 0.9)] : []),
        ...(tail
            // Drawn out like a pear, for a second hand to pull at.
            ? [line(k, [[end - 1, 0, 3.6 + (form - 1) * 0.15], [end + 2.4, 0, 2.6]], 4)] : [circ(k, end, 0, of(form, [2.4, 2.6, 2.7, 2.6, 2.8]), 4)]),
        ...(form >= 3 ? [circ(form === 5 ? 'gold' : 'm', end, 0, form === 5 ? 1.3 : 1.1, 5, form === 3 ? flat(1) : {})] : []),
    ];
    return [
        ...shaft,
        line(skin, [[from, 0, 3.6 + thick], [to, 0, 3.6 + thick]], 4, flat(2)),
        ...[...Array(Math.max(0, Math.floor((to - from) / 2.3)) + 1)].map((_, i) =>
            stroke(skin, [[from + i * 2.3, -2 - thick / 2, 0.9], [from + 0.9 + i * 2.3, 2 + thick / 2, 0.9]], 4, 1)),
        ...((sword && !stout) || (form === 2 && !haft) ? [band((from + to) / 2 - 0.6, form === 2 ? 1.9 : 1.3)] : []),
        ...(haft && to < -3 ? [band(to + 0.9)] : []),
        // Rings that keep the leather tight. Better leather from III on needs none.
        ...(haft && !sword && form === 2 ? [0.25, 0.62].map((t) => band(from + (to - from) * t, 2.1)) : []),
        // Langets: strips of steel down the haft, so that nobody cuts the head off.
        ...(haft && form >= 2 && to < -5 ? [line(k, [[Math.max(to + 2.6, -2.4 - form), 0, 1.3], [-0.6, 0, 1.3]], 4, flat(form >= 4 ? 3 : 4))] : []),
        ...(stout && haft ? [band(-3)] : []),
        ...pommel,
    ];
}
