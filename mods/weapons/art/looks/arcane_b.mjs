// Arcane B, "Unmade": a plain weapon cut in pieces by the runes in it. The pieces never fell. I one
// clean cut with light in it, III the pieces have come apart, V they fan out around a line of light.
import { circ, line, poly } from '../pix.mjs';
import { between, crescent, cut, flat, kinds, place, stroke } from './kit.mjs';
import { sweep, swung } from './metal.mjs';

const steel = (w) => ({ shade: (u, v) => (v > w * 0.52 ? 4 : v > 0 ? 3 : 2) });
const bright = flat(4);
/** A line of light, white in the middle where it is wide enough. */
const beam = (a, b, w, d = 1) => [line('light', [[...a, w], [...b, w]], d, flat(2)), line('light', [[...a, w * 0.45], [...b, w * 0.45]], d + 1, flat(4))];
/** Small cut marks along a weapon, each a slanting stroke. */
const runes = (at, v, d, level = 3) => at.map((u, i) => stroke('light', [[u, v + 0.5, 0.9], [u + 0.9, v - 0.6, 0.9]], d, i % 2 ? level - 1 : level));

function straight(tier, kind) {
    const great = kind === 'greatsword', g = great ? 1.2 : 1, len = great ? 25.4 : 27.6;
    const w = 2.5 * g, s = steel(w);
    const guard = [
        line('old', [[0.2, 5.6, 2.7], [0, 0, 2.8], [0.2, -5.6, 2.7]], 4),
        circ('light', 0.2, 0, 1.2, 6, bright),
    ];
    // A piece of blade between two cuts, v from lo to hi. The cuts are level on the screen, so
    // they stay sharp in pixels.
    const piece = (from, to, hi, lo, d = 3, end) => poly('old', [
        [from - hi, hi], ...(end ?? [[to - hi, hi], [to - lo, lo]]), [from - lo, lo],
    ], d, { shade: (u, v) => (v > hi - (hi - lo) * 0.25 ? 4 : v > (hi + lo) / 2 ? 3 : 2) });
    const point = (h, x = 5) => [[len - x, h * 0.88], [len, 0], [len - x, -h * 0.88]];
    const root = (to, h) => poly('old', [[0, h], [to - h, h], [to + h, -h], [0, -h]], 3, steel(h));
    if (tier === 1) {
        return [
            ...beam([14, 0], [20, 0], 2.4),
            root(15.4, w), piece(18.2, 0, w, -w, 2, point(w)),
            ...runes([4, 7.4, 10.8], 0, 3),
            ...guard,
        ];
    }
    const t = great ? 0.92 : 1;
    if (tier === 3) {
        const h = w * 1.08;
        return [
            ...beam([1, 0], [len - 3, 0], 2.4),
            root(7.6 * t, h), piece(11.4 * t, 16 * t, h, -h), piece(19.8 * t, 0, h, -h, 3, point(h)),
            ...runes([3, 13.2 * t], 0, 4),
            ...guard,
        ];
    }
    // The light is the blade now, and the steel only its shell, sliced and drifting off.
    const h = 4.5 * g;
    return [
        line('light', [[0, 0, 3.8], [len - 4, 0, 3], [len - 2, 0, 1.4]], 3, flat(2)), line('light', [[0, 0, 1.5], [len - 5, 0, 1.1]], 4, flat(4)),
        ...[[2.6, 9.4], [12, 17.4], [20, 24]].flatMap(([a, b], i) => [
            piece(a * t + 1, b * t + 1, h - i * 0.5, 1.7, 2), piece(a * t - 1, b * t - 1, -1.7, -h + i * 0.5, 2),
        ]),
        poly('old', [[len - 4.4, 2.8], [len + 0.6, 0], [len - 4.4, -2.8], [len - 3, 0]], 2, steel(3)),
        ...[1, -1].map((s) => line('old', [[0.2, 4.6 * s, 2.7], [3, 8.4 * s, 2]], 5)),
        line('old', [[0, 2.6, 2.8], [0, -2.6, 2.8]], 5),
        circ('light', 0.2, 0, 1.4, 6, bright),
    ];
}

function scythe(tier, kind) {
    const { outer, inner } = sweep([1, 0, 1.2, 0, 1.35][tier - 1]);
    const blade = [
        crescent('old', outer, inner, 3, flat(1)),
        crescent('old', between(outer, inner, 0.36), inner, 2, flat(3)),
        crescent('old', between(outer, inner, 0.68), inner, 2, { ...flat(4), keen: true }),
    ];
    // The part of the blade between two cuts, counted from the heel at 0 to the tip at 39, and
    // moved out a little.
    const piece = (from, to, du = 0, dv = 0) => blade.map((s) => ({
        ...s, test: (u, v) => { const a = u - du, b = v - dv, t = 8.6 - a - b; return t > from && t < to && s.test(a, b); },
    }));
    const core = (d = 1) => [crescent('light', between(outer, inner, 0.4), between(outer, inner, 0.74), d, flat(3))];
    const collar = [
        line('old', [[-1.8, 0, 4.4], [4.8, 0, 4.8]], 4, { shade: (u, v) => (v > 1 ? 4 : v > -0.8 ? 2 : 1) }),
        ...runes([-1, 1.4, 3.6], 0, 5),
    ];
    if (tier === 1) return [...swung([...core(), ...piece(-9, 19), ...piece(22, 50)], kind), ...collar];
    const beak = (du, dv) => [
        ...beam([3, 1], [3.6 + du, 4 + dv], 1.4, 2),
        poly('old', [[0.6 + du, 3 + dv], [5.4 + du, 2.8 + dv], [5.8 + du, 8.4 + dv]], 4, { shade: (u) => (u > 4 + du ? 4 : 2) }),
    ];
    if (tier === 3) return [...swung([...core(2), ...piece(-9, 13), ...piece(16.8, 25), ...piece(28.6, 50)], kind), ...collar, ...beak(0, 0.4)];
    return [
        // Each piece further out than the last, as if the swing had not ended.
        ...swung([...core(2), ...piece(-9, 9), ...piece(12.6, 18.4, 0.3, 0), ...piece(22, 27.4, 0.4, -0.3), ...piece(31, 50)], kind),
        ...collar, ...beak(0.4, 1.2),
        ...beam([4.6, 0], [8, 0], 1.6, 3),
        poly('old', [[7.4, 2], [11.4, 0], [7.4, -2]], 4, { shade: (u, v) => (v > 0.2 ? 4 : 2) }),
    ];
}

function hammer(tier, kind) {
    const c = 5.4;
    const lit = (u) => (u > c + 1.8 ? 4 : u > c - 1 ? 3 : u > c - 2.8 ? 2 : 1);
    const slab = (a, b, w = 3.8, du = 0) => poly('old', [[c - w + du, a], [c + w + du, a], [c + w + du, b], [c - w + du, b]], 7, { shade: (u) => lit(u - du) });
    const neck = [
        line('old', [[-1.8, 0, 4.4], [c - 2, 0, 4.6]], 6, { shade: (u, v) => (v > 1 ? 4 : v > -0.8 ? 2 : 1) }),
        ...runes([-1], 0, 7),
    ];
    let shapes;
    if (tier === 1) {
        shapes = [...neck, ...beam([c, 2], [c, 5], 5, 4), slab(-7.8, 2.6), slab(4.4, 7.8),
            ...runes([c - 2.4, c + 0.2], -2, 8), stroke('old', [[c - 3.6, -5.2, 0.9], [c + 3.6, -5.2, 0.9]], 7, 0)];
    } else if (tier === 3) {
        shapes = [...neck, ...beam([c, -6], [c, 6], 3.4, 4), slab(-1.9, 1.9, 3.4), slab(4, 8.6, 4, 0.5), slab(-8.6, -4, 4, -0.5),
            ...runes([c - 0.4], 0, 8), ...runes([c - 2, c + 0.8], 6.4, 8), ...runes([c - 2.8, c], -6.2, 8)];
    } else {
        shapes = [
            ...neck, ...beam([c, -6.4], [c, 6.4], 3.6, 4), ...beam([c - 2, 0], [c + 6, 0], 2, 3),
            slab(-1.5, 1.5, 3),
            // The faces are twice as heavy as they were, and further away.
            slab(5, 9.8, 4.8, 0.2), slab(-9.8, -5, 4.8, -0.2),
            ...[1, -1].map((s) => stroke('light', [[c - 3.6, 7 * s, 1], [c + 3.6, 7 * s, 1]], 8, 2)),
            poly('old', [[c + 4.6, 1.9], [c + 8.2, 0], [c + 4.6, -1.9]], 5, { shade: (u, v) => (v > 0 ? 4 : 2) }),
            circ('light', c, 0, 1.2, 8, bright),
        ];
    }
    return kind === 'mace' ? place(shapes, { scale: 0.88 }) : shapes;
}

export const head = { straight, scythe, hammer };

export function handle(tier, kind) {
    const { len, long, grip } = kinds[kind];
    const haft = long && kind !== 'greatsword', end = -len;
    const loose = tier >= 3;
    const from = haft ? -grip - 4.5 : end + (loose ? 2.4 : 1), to = haft ? -grip + 5 : -0.6;
    return [
        ...(haft && tier === 5
            // Above the hand the haft is in pieces too.
            ? [...beam([to, 0], [0, 0], 1.6, 2), ...[0, 1].map((i) => {
                const step = -to / 2, a = to + i * step;
                return line('old', [[a + (i ? 1.6 : 0.4), 0, 3], [a + step - 1, 0, 3]], 3);
            }), line('old', [[end, 0, 3], [to, 0, 3]], 3)]
            : haft ? [line('old', [[end, 0, 2.8], [0, 0, 3]], 3), ...runes(tier === 1 ? [-4] : [-7, -4], 0, 4)] : []),
        line('black', [[from, 0, 3.6], [to, 0, 3.6]], 4, flat(2)),
        ...[...Array(Math.floor((to - from) / 2.3) + 1)].map((_, i) => stroke('black', [[from + i * 2.3, -2, 0.9], [from + 0.9 + i * 2.3, 2, 0.9]], 4, 1)),
        ...(loose
            ? [cut([[end + 2.4, 3], [end + 2.4, -3], [end - 4, -3], [end - 4, 3]]), ...beam([end + 3, 0], [end, 0], 1.6, 2),
                circ('old', end - 0.4, 0, 2.2, 5), ...(tier === 5 ? [circ('light', end - 0.4, 0, 0.9, 6, bright)] : [])]
            : [circ('old', end, 0, 2.3, 4), circ('light', end, 0, 0.8, 5, bright)]),
    ];
}
