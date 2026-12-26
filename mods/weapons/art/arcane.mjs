// Arcane: a plain weapon cut in pieces by the runes in it. The pieces never fell: light holds them.
// Five forms, one per rarity, and the gaps and the light grow with each. I a clean cut, II two, III the
// pieces have moved apart, IV the light breaks out along the weapon, V the light is the weapon, and
// splinters of it float around.
import { circ, line, poly } from './pix.mjs';
import { between, crescent, flat, inside, stroke } from './kit.mjs';
import { bit, sweep } from './metal.mjs';
import { kinds } from './parts.mjs';

const of = (form, values) => values[form - 1];
const steel = (w) => (u, v) => (v > w * 0.52 ? 4 : v > 0 ? 3 : 2);
const round = (u, v) => (v > 1 ? 4 : v > -0.8 ? 2 : 1);
const bright = { ...flat(4), small: 2.4 };
/** A line of light, white in the middle. */
export const beam = (a, b, w, d = 3) => [
    line('light', [[...a, w], [...b, w]], d, { ...flat(2), small: 3 }), line('light', [[...a, w * 0.4], [...b, w * 0.4]], d, bright),
];
/** Small marks cut along a weapon, each a slanting stroke. */
export const runes = (at, v, d) => at.map((u, i) => stroke('light', [[u, v + 0.6, 1], [u + 0.9, v - 0.6, 1]], d, i % 2 ? 2 : 3));

/**
 * Cuts a weapon in pieces and shows the light inside.
 *
 * @param body what it was, whole
 * @param t where along it a point is, for the cuts
 * @param gaps from where to where of t there is no steel
 * @param o.gone where else there is none
 * @param o.heart where the light is white
 * @param o.push how far a piece has moved, by its number
 */
export function shatter(body, t, gaps, { gone = () => false, heart = () => false, push = () => [0, 0], thick = 3, rim = 0.7 } = {}) {
    const ends = [[-99, -99], ...gaps, [99, 99]];
    return [
        inside(body, rim, 'light', { d: thick, small: 3, shade: (u, v) => (heart(u, v) ? 4 : inner(body, u, v) ? 3 : 2) }),
        ...ends.slice(1).flatMap(([to], i) => {
            const from = ends[i][1], [du, dv] = push(i, gaps.length);
            return body.map((s) => ({
                ...s,
                shade: s.shade && ((u, v) => s.shade(u - du, v - dv)),
                test: (u, v) => {
                    const a = u - du, b = v - dv, at = t(a, b);
                    return at > from && at < to && !gone(a, b) && s.test(a, b);
                },
            }));
        }),
    ];
}
const inner = (body, u, v) => [[1.5, 0], [-1.5, 0], [0, 1.5], [0, -1.5]].every(([a, b]) => body.some((s) => s.test(u + a, v + b)));

/** Splinters that have turned to light all through and float beside the weapon, each [u, v, length, turn]. */
const splinters = (form, at) => (form < 5 ? [] : at.map(([u, v, length, turn]) => {
    const x = Math.cos((turn * Math.PI) / 180), y = Math.sin((turn * Math.PI) / 180), long = length * 1.3;
    return poly('light', [[u, v], [u + x * long * 0.4 - y * 1.5, v + y * long * 0.4 + x * 1.5], [u + x * long, v + y * long], [u + x * long * 0.4 + y * 1.5, v + y * long * 0.4 - x * 1.5]], 3, { ...flat(3), small: 2 });
}));

function collar(form, to, wide = 4.6) {
    return [
        line('old', [[-1.8, 0, wide - 0.2], [to, 0, wide]], 4, { shade: round }),
        ...(form <= 2 ? runes([-0.8, 1.6].slice(0, form), 0, 5) : beam([-0.8, 0], [to - 1.4, 0], of(form, [0, 0, 1.3, 1.6, 2]), 5)),
    ];
}
/** What an uncommon spear has over a common one: a bar below the point. */
const lugs = (form) => (form !== 2 ? [] : [line('old', [[-0.4, 5, 2.4], [-0.4, -5, 2.4]], 3)]);
function guard(form, arm) {
    // From form III on the arms have let go.
    const loose = of(form, [0, 0, 1, 1.5, 2]);
    return [
        ...(loose ? beam([0.2, arm], [0.2, -arm], 1.6) : []),
        ...[1, -1].map((s) => (loose
            ? line('old', [[0.2, (2.6 + loose) * s, 3], [form >= 4 ? 2 : 0.8, (arm + loose) * s, 2.8]], 4)
            : line('old', [[0, 0, 2.8], [0.2, arm * s, 2.7]], 4))),
        line('old', [[0, 1.8, 2.8], [0, -1.8, 2.8]], 4),
        circ('light', 0.2, 0, of(form, [1.1, 1.3, 1.4, 1.6, 2]), 5, bright),
    ];
}

/** The cuts of a blade along its length: level on the screen, so they stay sharp in pixels. */
const level = (u, v) => u + v;
function cuts(from, to, form, wider = 0) {
    const n = of(form, [1, 2, 2, 3, 3]), wide = of(form, [8.4 + wider, 5.2, 5.2, 3.4, 3.6]), way = (to - from) / (n + (form === 1 ? 0.7 : 0.6));
    return [...Array(n)].map((_, i) => [from + way * (i + 0.8), from + way * (i + 0.8) + wide]);
}

function straight_blade(form, kind) {
    const great = kind === 'greatsword', len = great ? 26 : 26.4;
    const w = (great ? 3.3 : 2.4) * of(form, [1, 1.02, 1.1, 1.24, great ? 1.42 : 1.6]);
    const body = [poly('old', [[0, w], [len - 5.5, w * 0.9], [len, 0], [len - 5.5, -w * 0.9], [0, -w]], 2, { shade: steel(w) })];
    const open = of(form, [0, 0, 0, great ? 1.3 : 1.1, great ? 2 : 1.7]);
    return [
        // The lugs of a greatsword float beside it.
        ...(great ? [1, -1].map((s) => poly('old', [[6.4, (w + 0.6) * s], [9.4, (w + 0.6) * s], [11.4, (w + 3) * s], [8.4, (w + 2.4) * s]], 2)) : []),
        ...shatter(body, level, cuts(great ? 3 : 1, len - 3, form, great ? 2 : 0), {
            gone: (u, v) => open && Math.abs(v) < open && u < len - 3.4,
            heart: (u, v) => Math.abs(v) < of(form, [0.6, 0.6, 0.7, 0.7, 0.8]) && u < len - 4,
            push: (i) => (form === 5 ? [i * 0.3, 0] : form === 3 ? [0, i % 2 ? 1.3 : -0.4] : [0, 0]),
        }),
        ...splinters(form, [[8, w + 2.2, 4.6, 14], [15, -w - 2.4, 4.4, -10], [18, w + 1.8, 3.4, 8]]),
        ...(form <= 2 ? runes([3.4, 6.4, 13, 21].slice(0, form + 1), 0, 3) : []),
        ...guard(form, great ? 7.6 : 5.2),
    ];
}

function cleaver_blade(form, kind) {
    const great = kind === 'greatsword', g = (great ? 1.3 : 1) * of(form, [1, 1, 1.06, 1.1, 1.16]), len = great ? 25.4 : 25;
    const back = 2.3 * g, belly = 4.9 * g;
    const body = [poly('old', [[0, back], [len - 6, back + 0.6], [len, -2.4], [len - 2.6, -belly * 0.86], [len - 7, -belly], [len - 13, -belly * 0.76], [0, -2.2 * g]], 3, {
        shade: (u, v) => (v > back - 1 ? 4 : v > -belly * 0.45 ? 2 : 3),
    })];
    // The light eats its way along the belly.
    const edge = (u) => -belly * Math.min(1, 0.45 + (u / (len - 7)) * 0.55) + of(form, [0, 0, 0, 2, 3.2]);
    return [
        ...shatter(body, level, cuts(1, len - 5, form), {
            gone: (u, v) => form >= 4 && v < edge(u) && u > 3,
            heart: (u, v) => v < edge(u) - 0.6 && v > edge(u) - 1.8 && form >= 4, thick: 4,
            push: (i) => (form === 5 ? [i * 0.2, i * 0.35] : form === 3 ? [0, i % 2 ? 1.2 : -0.5] : [0, 0]),
        }),
        ...splinters(form, [[7, back + 2, 4.4, 12], [13.5, back + 2.4, 4, 8], [12, -belly - 1.6, 4, -14]]),
        ...(form <= 3 ? runes([4, 7, 14].slice(0, form), 0, 4) : []),
        ...guard(form, great ? 6.6 : 4.4),
    ];
}

function shiv_blade(form, kind) {
    const spear = kind === 'spear', len = spear ? 13.8 : 19, w = (spear ? 3.4 : 1.9) * of(form, [1, 1.05, 1.12, 1.25, 1.45]);
    const body = [poly('old', spear
        ? [[1.4, 1.3], [4.6, w], [7, w * 0.92], [len, 0], [7, -w * 0.92], [4.6, -w], [1.4, -1.3]]
        : [[0, w], [len * 0.5, w * 0.88], [len, 0], [len * 0.5, -w * 0.88], [0, -w]], 2, { shade: steel(w) })];
    const open = of(form, [0, 0, 0, 0.9, 1.4]);
    const n = spear ? of(form, [1, 1, 2, 2, 2]) : of(form, [1, 2, 2, 2, 3]), first = spear ? 4.6 : 4, way = spear ? 4.6 : 11.5 / n + 0.6;
    const wide = of(form, spear ? [5.4, 6.2, 4, 2.6, 2.6] : [6, 4.2, 3.8, 3.4, 2.8]);
    return [
        ...(spear && form >= 3 ? [1, -1].map((s) => poly('old', [[0, (2.6 + form * 0.2) * s], [4, (2.8 + form * 0.2) * s], [6 + form * 0.4, (6 + form * 0.4) * s]], 3)) : []),
        ...shatter(body, level, [...Array(n)].map((_, i) => [first + i * way, first + i * way + wide]), {
            gone: (u, v) => open && Math.abs(v) < open && u < len - 2.6, heart: (u, v) => Math.abs(v) < 0.55 && u < len - 3,
            push: (i) => (form === 3 && !spear ? [0, i % 2 ? 1.1 : -0.4] : [0, 0]),
        }),
        ...splinters(form, spear ? [[5.4, w + 1.8, 3.6, 20], [5.4, -w - 1.8, 3.6, -20]] : [[6.4, w + 1.8, 3.8, 12], [10, -w - 1.8, 3.6, -10]]),
        ...(spear ? [...lugs(form), ...collar(form, 2.4, 3.9)] : guard(form, 3.2)),
    ];
}

/** A curved blade whose cutting edge turns to light, from the tip down. */
function curved(form, outer, inner, t, range, thick = 1) {
    const body = [
        crescent('old', outer, inner, 3, flat(1)),
        crescent('old', between(outer, inner, 0.3), inner, 2, flat(3)),
        crescent('old', between(outer, inner, 0.64), inner, 2, { ...flat(4), keen: true }),
    ];
    const n = of(form, [1, 2, 2, 3, 3]), wide = of(form, [9.4, 6.4, 4.6, 3.6, 4]) * thick, way = (range[1] - range[0]) / (n + 0.5);
    const gaps = [...Array(n)].map((_, i) => [range[0] + way * (i + 0.7), range[0] + way * (i + 0.7) + wide]);
    // How much of the blade is still steel, from the back.
    const share = of(form, [2, 2, 0.7, 0.58, 0.44]), left = [crescent('x', outer, between(outer, inner, share), 1)];
    const since = form === 3 ? gaps[0][0] : -99;
    const white = [crescent('x', between(outer, inner, share + 0.06), between(outer, inner, Math.min(1, share + 0.3)), 1)];
    return shatter(body, t, gaps, {
        gone: (u, v) => share < 1 && t(u, v) > since && !left[0].test(u, v),
        heart: (u, v) => share < 1 && t(u, v) > since && white[0].test(u, v), rim: form >= 3 ? 0.1 : 0.5,
    });
}

function hook_blade(form, kind) {
    const spear = kind === 'spear', fat = of(form, [1.1, 1.15, 1.25, 1.4, 1.6]);
    const outer = spear ? [[0, 2.3], [9, 5.4], [14, -3.4]] : [[0, 2.1], [15, 7.4], [18.6, -6]];
    const inner = spear ? [[1, -2.6 * fat], [6, -5.2 * fat], [14, -3.4]] : [[0, -2], [10.4 - 1.5 * (fat - 1), 1.8 - 3 * (fat - 1)], [18.6, -6]];
    return [
        ...(spear && form >= 2 ? [poly('old', [[1.6, 3.4], [4.2, 3.4 + form * 0.2], [1.6, 6.4 + form * 0.4]], 3)] : []),
        ...curved(form, outer, inner, spear ? level : (u, v) => u - v, spear ? [1, 13] : [0, 22], spear ? 0.7 : 0.85),
        ...splinters(form, spear ? [[6, 4.6, 3.6, 10]] : [[5, 4.6, 4, 28], [10.4, 5.8, 3.6, 0]]),
        ...(spear ? [...lugs(form), ...collar(form, 2.4, 3.9)] : guard(form, 3)),
    ];
}

function scythe_blade(form, kind, part = 'scythe_blade') {
    const { outer, inner } = sweep(part, kind, of(form, [1.08, 1.12, 1.22, 1.32, 1.45])), small = kind === 'sickle';
    const t = small ? (u, v) => u - v : (u, v) => 8 - u - v, apart = of(form, [0, 0, 0.3, 1, 1.6]);
    return [
        ...curved(form, outer, inner, t, small ? [4, part === 'reaping_hook' ? 22 : 27] : [6, 40], small || form > 1 ? 1 : 1.25),
        ...splinters(form, small ? [[9, 4.2, 4, -4], [14.6, 2.6, 4, -28]] : [[9.6, -5.4, 4.4, -70], [9, -11.6, 4.4, -90], [6, -17.4, 4, -112]]),
        // A heel, from form III on a splinter of it, and from form IV one of the point.
        ...(form === 2 ? [poly('old', [[0, 1], [4.8, 1], [5.6, 6.2], [2.6, 5]], 3, { shade: (u) => (u > 3.4 ? 4 : 2) }), circ('light', 3, 3, 1, 5, bright)] : []),
        ...(form >= 3 ? [
            ...beam([2.6, 1], [3, 4 + apart], 1.5),
            poly('old', [[0.6, 3 + apart], [5, 2.8 + apart], [5.2, 6.6 + apart]], 3, { shade: (u) => (u > 3.6 ? 4 : 2) }),
        ] : []),
        ...(form >= 4 && !small ? [...beam([4, 0], [7, 0], 1.6), poly('old', [[6 + apart * 0.4, 1.8], [9.4 + apart * 0.4, 0], [6 + apart * 0.4, -1.8]], 3, { shade: (u, v) => (v > 0.2 ? 4 : 2) })] : []),
        ...collar(form, 4.6),
    ];
}
const reaping_hook = (form, kind) => scythe_blade(form, kind, 'reaping_hook');

const axeSize = (form, kind) => (kind === 'hatchet' ? 0.86 : 1.1) * of(form, [0.96, 0.98, 1, 1.03, 1.06]);
/** One bit: first a cut between edge and cheek, then more, until the edge is light. */
function shards(form, size, c, s, beard) {
    const { body, edge } = bit(size, c, s, beard), whole = [poly('old', body, 3, { shade: (u) => (u > c + 2 ? 4 : u > c - 2 ? 3 : 2) })];
    const rim = poly('x', edge), out = (u, v) => v * s / size, wide = of(form, [4.4, 3.6, 3.4, 3, 3.2]);
    const first = 5.4 - wide / 2;
    return shatter(whole, out, [[first, first + wide]], {
        // The edge piece breaks in two, and in the end it is the light that cuts.
        gone: (u, v) => (form >= 2 && out(u, v) > first && Math.abs(u - c + 0.6) < of(form, [0, 1.3, 1.1, 1.3, 1.7]) * size)
            || (form >= 4 && rim.test(u, v)),
        heart: (u, v) => (form >= 4 ? rim.test(u, v) && out(u, v) < (form === 5 ? 11 : 10.6) : Math.abs(out(u, v) - 5.4) < 0.5),
        push: (i) => (form === 5 && i ? [0, 0.3 * s] : [0, 0]), thick: 4, rim: form >= 4 ? 0.2 : 0.6,
    });
}
function axe_head(form, kind) {
    const size = axeSize(form, kind), c = 4, apart = of(form, [0, 0, 0.8, 1.2, 1.8]);
    return [
        ...shards(form, size, c, -1, of(form, [6, 6.4, 7.6, 8, 8.8])),
        ...splinters(form, [[c + 6.4 * size, -6.6 * size, 3.8, -60], [c - 7.6 * size, -5 * size, 3.8, -104]]),
        ...(apart ? beam([c, 0], [c, 3.4 + apart], 1.8) : []),
        poly('old', [[c - 2, apart ? 2 + apart : 0], [c + 2, apart ? 2 + apart : 0], [c + 1.6, (3.8 + apart) * size + 0.8], [c - 2.2, (4 + apart * 1.8) * size + 0.8]], 4, { shade: (u) => (u > c ? 4 : 2) }),
        ...collar(form, c + 0.6, 4),
    ];
}
function twin_axe(form, kind) {
    const size = axeSize(form, kind) * 0.87, c = 4, beard = of(form, [5.4, 5.6, 6.4, 6.8, 7.6]);
    return [...shards(form, size, c, 1, beard), ...shards(form, size, c, -1, beard),
        ...splinters(form, [[c + 4.6 * size, -3 * size, 3.6, -40], [c + 4.6 * size, 3 * size, 3.6, 40]]), ...collar(form, c + 0.6, 4)];
}

const block = (c) => (u) => (u > c + 1.8 ? 4 : u > c - 1 ? 3 : u > c - 2.8 ? 2 : 1);
function maul_head(form, kind) {
    if (kind === 'mace') return flanged(form);
    const c = 5.4, w = of(form, [3.6, 3.7, 4, 4.3, 4.7]), far = of(form, [7.6, 8, 8.6, 9.2, 9.8]);
    const shade = block(c), slab = (a, b, wide = w) => poly('old', [[c - wide, a], [c + wide, a], [c + wide, b], [c - wide, b]], 6, { shade });
    const gap = of(form, [5.6, 3.2, 3.4, 3.4, 3.8]), core = of(form, [0, 2.2, 1.9, 1.6, 0]);
    const near = form === 1 ? -0.4 : core + gap;
    return [
        ...collar(form, c - 2),
        // Behind everything a bar of light as wide as the block.
        poly('light', [[c - w + 0.8, far - 2], [c + w - 0.8, far - 2], [c + w - 0.8, 2 - far], [c - w + 0.8, 2 - far]], 5, {
            small: 2.4, shade: (u) => (Math.abs(u - c) < (form >= 4 ? 1.5 : 1) ? 4 : Math.abs(u - c) < w - 1.6 ? 3 : 2),
        }),
        ...(form === 1 ? [slab(-far, near), slab(near + gap, far + 0.4)]
            : [...(core ? [slab(-core, core, w - 0.6)] : []), slab(near, far), slab(-far, -near)]),
        ...(form === 1 ? runes([c - 2.4, c + 0.4], -4, 7) : form <= 3 ? [1, -1].flatMap((s) => runes([c - 2, c + 0.8], ((near + far) / 2) * s, 7))
            : [1, -1].map((s) => stroke('light', [[c - w + 1, (near + far) / 2 * s, 1.2], [c + w - 1, (near + far) / 2 * s, 1.2]], 7, 3))),
        ...(form === 5 ? [circ('light', c, 0, 2.6, 6, { small: 3, shade: (u, v) => (Math.hypot(u - c, v) < 1.7 ? 4 : 3) })] : []),
        ...splinters(form, [[c + 6.4, 4.4, 3.4, 40], [c + 6.4, -4.4, 3.4, -40], [c - 6.4, 5.4, 3.4, 150], [c - 6.4, -5.4, 3.4, 210]]),
        ...(form >= 3 ? [...beam([c + 2, 0], [c + 5, 0], 1.6), poly('old', [[c + 4.4, 1.7], [c + 6.6 + form * 0.3, 0], [c + 4.4, -1.7]], 4, { shade: (u, v) => (v > 0 ? 4 : 2) })] : []),
    ];
}
/** The mace: its ridges stand off from a burning core. */
function flanged(form) {
    const c = 6, w = of(form, [5.2, 5.6, 6.2, 6.8, 7.6]), core = of(form, [1.2, 1.5, 2, 2.6, 3.2]);
    const body = [1, -1].map((s) => poly('old', [[c - 5, 0], [c - 3.4, 3.2 * s], [c - 1, w * 0.72 * s], [c + 0.6, w * s], [c + 2.6, w * 0.92 * s], [c + 4.8, 2.6 * s], [c + 5.6, 0]], 6, {
        shade: (u, v) => (Math.abs(v) / w > 0.6 ? (v > 0 ? 4 : 3) : 2),
    }));
    return [
        ...collar(form, 1.4, 4.4),
        ...shatter(body, level, form === 1 ? [] : [[c - 0.6, c - 0.6 + of(form, [0, 1.8, 2, 2.4, 2.8])]], {
            gone: (u, v) => Math.abs(v) < core && u > c - 4 && u < c + 4.4, heart: (u, v) => Math.abs(v) < core * 0.45, thick: 7,
            push: (i) => (form >= 4 ? [i ? 0.6 : -0.2, 0] : [0, 0]),
        }),
        ...splinters(form, [[c - 4, 6, 3.4, 130], [c - 4, -6, 3.4, 230], [c + 5, 6.4, 3.4, 30], [c + 5, -6.4, 3.4, -30]]),
        ...(form >= 3 ? [poly('old', [[c + 6, 1.4], [c + 8 + form * 0.4, 0], [c + 6, -1.4]], 4, { shade: (u, v) => (v > 0 ? 4 : 2) })] : []),
    ];
}

function grave_slab(form, kind) {
    if (kind === 'mace') return studded(form);
    const w = of(form, [6.8, 7, 7.4, 7.9, 8.6]), c = 4.6;
    const body = [poly('old', [[c - 4.4, w], [c + 4.4, w], [c + 6.4, w * 0.7], [c + 6.4, -w * 0.7], [c + 4.4, -w], [c - 4.4, -w]], 6, {
        shade: (u, v) => (v > w * 0.7 || u > c + 3.6 ? 4 : v > -w * 0.6 ? 3 : 2),
    })];
    // Broken like a stone: a crack down the middle, then one across, then a corner.
    const crack = of(form, [2.2, 1.9, 1.9, 1.8, 2.2]), bent = (u, v) => v - 0.8 * Math.sin(u * 0.9);
    return [
        ...shatter(body, bent, [[-crack, crack]], {
            gone: (u, v) => (form >= 2 && v > 0 && Math.abs(u - c - 0.6 - v * 0.25) < crack * 0.8) || (form >= 3 && v < 0 && Math.abs(u - c + 1.4 - v * 0.2) < crack * 0.8)
                || (form >= 4 && Math.abs(Math.abs(v) - w * 0.62) < crack * 0.5 && u < c + 4),
            heart: (u, v) => Math.abs(bent(u, v)) < crack * 0.45, thick: 5,
            push: (i) => [0, (i ? 0.25 : -0.25) * (form - 1)],
        }),
        ...splinters(form, [[c + 7, 1.6, 3.6, 40], [c + 7.4, -3.4, 3.4, -20], [c - 6.2, w * 0.8, 3, 150], [c - 6.2, -w * 0.8, 3, 210]]),
        ...(form <= 3 ? runes([c - 2.8, c + 2.6], w * 0.55, 7) : []),
        ...collar(form, 0.8, 4.6),
    ];
}
/** The slab's small sister: a ball in shells around a light. */
function studded(form) {
    const c = 6.6, r = of(form, [4.8, 4.9, 5.2, 5.6, 6]), wide = of(form, [1.7, 1.5, 1.4, 1.5, 1.9]);
    const body = [circ('old', c, 0, r, 6, { shade: (u, v) => { const l = (u - c) * 0.7 + v; return l > r * 0.62 ? 4 : l > 0 ? 3 : 2; } })];
    return [
        ...collar(form, 1.4, 4.4),
        ...shatter(body, (u) => u - c, [[-wide, wide]], {
            gone: (u, v) => (form >= 2 && Math.abs(v) < wide) || (form >= 4 && Math.hypot(u - c, v) < r * (form === 5 ? 0.66 : 0.5)),
            heart: (u, v) => Math.hypot(u - c, v) < (form >= 4 ? r * 0.34 : 1.3), thick: 7, push: (i) => (form >= 3 ? [i ? 0.4 : -0.4, 0] : [0, 0]),
        }),
        ...(form >= 2 ? [45, -45, 135, -135, ...(form >= 4 ? [90, -90, 0] : [])].map((deg) => {
            const x = Math.cos((deg * Math.PI) / 180), y = Math.sin((deg * Math.PI) / 180), near = r + (form >= 3 ? 0.8 : -0.4), far = near + of(form, [0, 1.6, 2.2, 2.8, 3.2]);
            return poly('old', [[c + x * near - y * 2, y * near + x * 2], [c + x * far, y * far], [c + x * near + y * 2, y * near - x * 2]], 4, { shade: () => (y > -0.2 ? 4 : 2) });
        }) : []),
    ];
}

export const head = { straight_blade, cleaver_blade, shiv_blade, hook_blade, scythe_blade, reaping_hook, axe_head, twin_axe, maul_head, grave_slab };

export function handle(form, kind, part) {
    const { len, handle: length, grip, sword } = kinds[kind];
    const stout = part === 'short_haft', tail = part === 'long_grip';
    const haft = (length === 'long' && !sword) || len > 12, end = -len + (stout ? 4.4 : tail ? -0.8 : 0), hand = -grip + (stout ? 2 : 0);
    const loose = form >= 3, thick = stout ? 0.8 : 0;
    const from = Math.max(end + (loose ? 2.8 : 1.4), haft ? hand - 5 : -99), to = haft ? hand + 4.6 : -0.6;
    // Above the hand the haft comes apart too, a piece more with every form.
    const rest = [from > end + 4 ? line('old', [[end + (loose ? 2.6 : 0), 0, 3 + thick], [from, 0, 3 + thick]], 3) : null].filter(Boolean);
    const above = [], n = form >= 3 && -to > 7 ? 2 : 1, gap = of(form, [0, 0, 2.6, 2, 2.4]);
    if (haft) {
        above.push(line('light', [[to, 0, 2.4], [0, 0, 2.4]], 3, { ...flat(3), small: 3 }));
        for (let i = 0; i < n; i++) {
            const a = to + (-to / n) * i, b = to + (-to / n) * (i + 1);
            above.push(poly('old', [[a - 1, 1.6 + thick / 2], [b - gap, 1.6 + thick / 2], [b - gap, -1.6 - thick / 2], [a - 1 + (i ? 1 : 0), -1.6 - thick / 2]], 3, { shade: round }));
        }
        // One clean cut through the haft, then two.
        if (!loose) for (let i = 1; i <= form; i++) above.push(line('light', [[to * (i / (form + 1)) - 2.1, 0, 3.2], [to * (i / (form + 1)) + 2.1, 0, 3.2]], 4, { ...flat(3), small: 3 }));
    }
    const pommel = !loose
        ? [circ('old', end, 0, haft ? 2 : 2.4, 4), circ('light', end, 0, form === 1 ? 1.2 : 1.6, 5, bright)]
        : [...beam([end + 3.4, 0], [end + 0.6, 0], 1.7), circ('old', end - 0.2, 0, 2.2, 4), circ('light', end - 0.2, 0, form === 5 ? 1.2 : 0.9, 5, bright)];
    return [
        ...rest, ...above,
        // I still has the leather it had when it was whole.
        line(form === 1 ? 'leather' : 'black', [[from, 0, 3.6 + thick], [to, 0, 3.6 + thick]], 4, flat(2)),
        ...[...Array(Math.max(0, Math.floor((to - from) / 2.3)) + 1)].map((_, i) => stroke(form === 1 ? 'leather' : 'black', [[from + i * 2.3, -2 - thick / 2, 0.9], [from + 0.9 + i * 2.3, 2 + thick / 2, 0.9]], 4, 1)),
        // The cut goes through the grip as well, until the light has better places.
        ...(form <= 3 && !sword ? [stroke('light', [[(from + to) / 2, 2 + thick / 2, 1.9], [(from + to) / 2, -2 - thick / 2, 1.9]], 5, 3)] : []),
        ...(sword && !stout ? beam([(from + to) / 2 - 0.4, 2], [(from + to) / 2 - 0.4, -2], 1.3, 5) : []),
        ...(tail ? [stroke('old', [[from + 0.4, 2.2, 1.4], [from + 0.4, -2.2, 1.4]], 5, 3)] : []),
        ...pommel,
    ];
}
