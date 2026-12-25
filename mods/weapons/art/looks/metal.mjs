// Metal: a smith made these. I a soldier's tool that has been used, III good work by a master,
// V a blackened heirloom with gold let into it, and the marks of everyone who carried it.
import { circ, curve, line, poly } from '../pix.mjs';
import { between, crescent, cut, flat, kinds, place, stroke } from './kit.mjs';

// A straight blade's cross section: the shining edge, lit bevel, groove, dark bevel.
const bevels = (half, groove, to) => (u, v) => {
    if (v > half * 0.52) return 4;
    if (u < to && Math.abs(v) < groove) return 1;
    return v > 0 ? 3 : 2;
};

function straight(tier, kind) {
    const wide = kind === 'greatsword' ? 1.2 : 1, len = kind === 'greatsword' ? 25.4 : 27.6;
    if (tier === 1) {
        const w = 2.3 * wide;
        return [
            poly('m', [[0, w], [len - 5, w * 0.86], [len, 0], [len - 5, -w * 0.86], [0, -w]], 2, { shade: bevels(w, 0.55, len * 0.55), worn: 0.16 }),
            // Notches nobody ground out.
            cut([[11, -w - 1], [12.2, -w + 0.9], [13.6, -w - 1]]),
            cut([[18.5, w + 1], [19.4, w - 0.9], [20.6, w + 1]]),
            line('m', [[0.8, 5.6, 2.8], [0, 0, 2.8], [0.2, -5.4, 2.8]], 4, { worn: 0.2 }),
        ];
    }
    if (tier === 3) {
        const w = 2.6 * wide;
        return [
            poly('m', [[0, w], [len - 6.5, w * 0.92], [len, 0], [len - 6.5, -w * 0.92], [0, -w]], 2, { shade: bevels(w, 0.75, len * 0.68) }),
            line('m', curve([0, 0], [0.6, 4], [3.6, 7.2], 2.8, 1.8), 4),
            line('m', curve([0, 0], [0.6, -4], [3.6, -7.2], 2.8, 1.8), 4),
            circ('m', 4, 7.4, 1.35, 5), circ('m', 4, -7.4, 1.35, 5),
            poly('m', [[-1.4, 2.2], [3.4, 1.5], [4.6, 0], [3.4, -1.5], [-1.4, -2.2]], 5, { shade: (u, v) => (v > 0.4 ? 4 : v > -0.7 ? 2 : 1) }),
        ];
    }
    const w = 3.3 * wide;
    return [
        // Broad at the root, drawn in, then widening again: a shape of its own from afar.
        poly('m', [[3, w * 0.8], [6, w * 0.8], [7.4, w * 1.4], [9.6, w * 0.95], [len - 13, w * 0.82], [len - 9, w * 0.98], [len, 0],
            [len - 9, -w * 0.98], [len - 13, -w * 0.82], [9.6, -w * 0.95], [7.4, -w * 1.4], [6, -w * 0.8], [3, -w * 0.8]], 2,
        { shade: (u, v) => (v > w * 0.5 ? 4 : Math.abs(v) < 0.95 && u < len - 8 ? 1 : v > 0 ? 3 : 2) }),
        // An oath in gold, letter by letter.
        ...[0, 1, 2, 3, 4].map((i) => stroke('gold', [[9.4 + i * 2.5, 0.35, 1.05], [10.3 + i * 2.5, -0.35, 1.05]], 4, i % 2 ? 3 : 4)),
        // Quillons like the arms of a church candlestick.
        line('black', curve([0.4, 0], [-0.6, 5.4], [3.4, 8.8], 3.4, 2.2), 5),
        line('black', curve([0.4, 0], [-0.6, -5.4], [3.4, -8.8], 3.4, 2.2), 5),
        ...[1, -1].flatMap((s) => [circ('gold', 4.4, 9 * s, 1.5, 6), circ('gold', 1.6, 9.9 * s, 1, 5)]),
        poly('gold', [[-1.4, 2.6], [2, 2.8], [5.4, 0], [2, -2.8], [-1.4, -2.6]], 6, { shade: (u, v) => (v > 0.9 ? 4 : v > -1 ? 2 : 1) }),
        circ('garnet', 1.3, 0, 1.5, 7, { shade: (u, v) => (v > 0.4 ? 4 : v > -0.6 ? 2 : 1) }),
    ];
}

// The scythe's curves, from the heel at the socket to the tip. Outer is the back, inner the edge.
export const sweep = (fat = 1) => ({
    outer: [[5.6, 3], [7.5, -14.5], [-13.5, -17]],
    inner: [[5.6 - 5.4 * fat, -1], [3 - 1.6 * fat, -10.5], [-13.5, -17]],
});
/** One blade for both: the sickle's is smaller and opened up, so that its tip clears the hand. */
export const swung = (shapes, kind) => (kind === 'sickle' ? place(shapes, { turn: 56, scale: 0.92, pu: 3, pv: 0 }) : shapes);

function scythe(tier, kind) {
    const { outer, inner } = sweep([0.95, 0, 1.12, 0, 1.3][tier - 1]);
    const blade = [
        // The back stiff and dark, the inside ground thin and bright.
        crescent('m', outer, inner, tier === 1 ? 2 : 3, { ...flat(tier === 1 ? 2 : 1), worn: tier === 1 ? 0.14 : 0 }),
        crescent('m', between(outer, inner, 0.36), inner, 2, flat(3)),
        crescent('m', between(outer, inner, 0.68), inner, 2, { ...flat(4), keen: true }),
    ];
    if (tier === 1) {
        return [
            ...swung([...blade, cut([[-1.2, -10.8], [-2.4, -13], [-3.3, -10.8]])], kind),
            // Bound on with an iron ring and two rivets.
            line('m', [[-1.6, 0, 4.2], [4.8, 0.3, 4.2]], 4, { worn: 0.15 }),
            line('leather', [[0.6, 2.2, 1.2], [1.4, -2.2, 1.2]], 5),
        ];
    }
    if (tier === 3) {
        return [
            ...swung([...blade, poly('m', [[1.4, 1], [5.6, 1], [5.4, 7.6]], 3)], kind),
            poly('m', [[4, 1.7], [9.6, 0], [4, -1.7]], 3, { shade: (u, v) => (v > 0 ? 4 : 1) }),
            line('m', [[-2, 0, 4.4], [5, 0, 5]], 4, { shade: (u, v) => (v > 1 ? 4 : v > -0.8 ? 2 : 1) }),
            circ('gold', 0, 0, 0.8, 5), circ('gold', 3.2, 0, 0.8, 5),
        ];
    }
    return [
        ...swung([
            ...blade,
            crescent('gold', between(outer, inner, 0.2), between(outer, inner, 0.42), 4, { shade: (u, v) => (Math.floor(v * 0.7) % 2 ? 3 : 2) }),
            // Pierced like the window of a chapel.
            circ('erase', 1.6, -5.4, 1), circ('erase', -0.6, -8.8, 0.9),
            poly('m', [[-0.6, 1.4], [5.8, 1], [6.6, 8.8], [4, 5]], 4, { shade: (u, v) => (u > 4.2 ? 4 : 1) }),
        ], kind),
        poly('m', [[4, 2.2], [6.4, 1.3], [11, 0], [6.4, -1.3], [4, -2.2]], 4, { shade: (u, v) => (v > 0 ? 4 : 1) }),
        line('black', [[-3.4, 0, 4.6], [5, 0, 5.6]], 4),
        stroke('gold', [[-2.8, 2.4, 1.3], [-2.8, -2.4, 1.3]], 5), stroke('gold', [[5, 2.8, 1.3], [5, -2.8, 1.3]], 5),
        circ('garnet', 1.2, 0, 1.5, 6, { shade: (u, v) => (v > 0.4 ? 4 : v > -0.6 ? 2 : 1) }),
    ];
}

function hammer(tier, kind) {
    const c = 5.4;
    const lit = (u) => (u > c + 1.8 ? 4 : u > c - 1 ? 3 : u > c - 2.8 ? 2 : 1);
    const shapes = tier === 1 ? [
        line('wood', [[0, 0, 3.4], [c + 5, 0, 3.4]], 4),
        poly('m', [[c - 3.2, 7], [c + 3.2, 7], [c + 3.6, 6], [c + 3.6, -6], [c + 3.2, -7], [c - 3.2, -7], [c - 3.6, -6], [c - 3.6, 6]], 7, { shade: lit, worn: 0.16 }),
        stroke('m', [[c - 3, 4.6, 1], [c + 3, 4.6, 1]], 7, 1), stroke('m', [[c - 3, -4.6, 1], [c + 3, -4.6, 1]], 7, 1),
        line('m', [[-1, 0, 4.4], [0.4, 0, 4.4]], 5),
    ] : tier === 3 ? [
        poly('m', [[c + 2, 1.8], [c + 7.4, 0], [c + 2, -1.8]], 3, { shade: (u, v) => (v > 0 ? 4 : 1) }),
        // Narrow at the eye, flaring to two faces.
        ...[1, -1].map((s) => poly('m', [[c - 2.2, 0], [c + 2.2, 0], [c + 2.4, 4.6 * s], [c + 4, 6 * s], [c + 4, 8.6 * s], [c - 4, 8.6 * s], [c - 4, 6 * s], [c - 2.4, 4.6 * s]], 7, { shade: lit })),
        ...[1, -1].map((s) => stroke('m', [[c - 4, 6 * s, 0.9], [c + 4, 6 * s, 0.9]], 7, 1)),
        line('m', [[-2, 0, 4.4], [c + 2.6, 0, 5]], 7, { shade: (u, v) => (v > 1 ? 4 : v > -0.8 ? 2 : 1) }),
        circ('gold', 0.2, 0, 0.8, 8), circ('gold', c, 0, 1, 8),
    ] : [
        poly('gold', [[c + 3, 2], [c + 5, 1], [c + 8, 0], [c + 5, -1], [c + 3, -2]], 4, { shade: (u, v) => (v > 0 ? 4 : 1) }),
        poly('m', [[c - 3.2, 3], [c + 3.2, 3], [c + 3.2, -3], [c - 3.2, -3]], 6, flat(1)),
        ...[1, -1].flatMap((s) => [
            poly('m', [[c - 3, 2 * s], [c + 3, 2 * s], [c + 4.6, 5 * s], [c + 4.6, 9.2 * s], [c - 5, 9.2 * s], [c - 5, 5 * s]], 7, { shade: lit }),
            stroke('gold', [[c - 5, 5.4 * s, 1.2], [c + 4.6, 5.4 * s, 1.2]], 8),
            // A pointed window in each cheek, dark inside.
            poly('black', [[c - 3, 6.4 * s], [c + 1, 6.4 * s], [c + 2.6, 7.4 * s], [c + 1, 8.4 * s], [c - 3, 8.4 * s]], 5, flat(0)),
        ]),
        line('black', [[-3, 0, 4.6], [c + 3, 0, 5.4]], 7),
        stroke('gold', [[-2.4, 2.4, 1.3], [-2.4, -2.4, 1.3]], 8),
        circ('garnet', c, 0, 1.7, 8, { shade: (u, v) => (v > 0.4 ? 4 : v > -0.6 ? 2 : 1) }),
    ];
    return kind === 'mace' ? place(shapes, { scale: 0.88 }) : shapes;
}

export const head = { straight, scythe, hammer };

export function handle(tier, kind) {
    const { len, long, grip } = kinds[kind];
    const haft = long && kind !== 'greatsword';
    const end = -len;
    // Leather only where the hand is; on a sword that's all of it.
    const from = haft ? -grip - 4.5 : end + 1, to = haft ? -grip + 5 : -0.6;
    const skin = tier === 5 ? 'oxblood' : 'leather';
    const wrap = [
        line(skin, [[from, 0, 3.6], [to, 0, 3.6]], 4, flat(2)),
        ...[...Array(Math.floor((to - from) / 2.3) + 1)].map((_, i) =>
            stroke(skin, [[from + i * 2.3, -2, 0.9], [from + 0.9 + i * 2.3, 2, 0.9]], 4, tier === 1 ? 0 : 1)),
    ];
    const wood = tier === 1 ? 'wood' : 'ash';
    const shaft = !haft ? [] : tier === 1
        // Cut from a branch, not quite straight.
        ? [line('wood', [...curve([end, 0.7], [end * 0.6, -1.1], [0, 0], 2.8, 3, 12)], 3)]
        : [line(wood, [[end, 0, 3], [0, 0, 3.2]], 3)];
    const caps = {
        1: haft ? [line('m', [[end - 0.4, 0.6, 3.4], [end + 1, 0.4, 3.4]], 4, { worn: 0.2 })] : [circ('m', end, 0, 2.3, 4, { worn: 0.2 })],
        3: haft
            ? [line('m', [[end - 0.6, 0, 3.4], [end + 2, 0, 3.8]], 4), stroke('m', [[-7, 1.9, 1.3], [-7, -1.9, 1.3]], 4)]
            : [circ('m', end, 0, 2.7, 4), circ('m', end, 0, 1.1, 5, flat(1))],
        5: [
            ...(haft ? [stroke('gold', [[-6.4, 2, 1.3], [-6.4, -2, 1.3]], 5), stroke('gold', [[from - 1, 2, 1.3], [from - 1, -2, 1.3]], 5)] : []),
            poly('black', [[end + 2, 2], [end + 0.8, 3], [end - 1.4, 2.2], [end - 3, 0], [end - 1.4, -2.2], [end + 0.8, -3], [end + 2, -2]], 6),
            ...(haft ? [] : [stroke('gold', [[from + 2.4, 2, 1.1], [from + 2.4, -2, 1.1]], 5)]),
            circ('gold', end, 0, 1.5, 7), circ('garnet', end, 0, 0.75, 8, flat(3)),
        ],
    }[tier];
    // A strip of red cloth, tied on for someone who didn't come back.
    const cloth = tier === 5 ? [
        line('oxblood', curve([-1.8, -1.6], [-4.5, -5.5], [-9, -5.2], 2.2, 1), 1, { shade: (u, v) => (v > -4.6 ? 3 : 2) }),
        // Next to a sword's guard a second strip would only be clutter.
        ...(haft ? [line('oxblood', curve([-1.8, -1.6], [-6.5, -3.6], [-7, -8.4], 1.8, 0.9), 1)] : []),
    ] : [];
    return [...cloth, ...shaft, ...wrap, ...caps];
}
