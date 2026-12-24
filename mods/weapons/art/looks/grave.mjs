// Direction A, "Grave Goods": weapons put together by mourners from what lies in and around a
// grave: coffin outlines, a funeral bell, a headstone, nails, shroud linen and candle wax. Flat
// pictures, so the character is in the outline and the drawn detail.
import { circ, curve, edge, line, oval, poly, ray } from './pix.mjs';

const grip = (length) => [
    line('leather', [[-length + 2, 0, 3.6], [-1, 0, 3.6]]),
    ...[...Array(Math.floor((length - 3) / 3))].map((_, i) =>
        line('linen', [[-length + 3 + i * 3, -1.8, 1.3], [-length + 4.6 + i * 3, 1.8, 1.3]])),
];
// The guard is two coffin nails bent down towards the hand.
const guard = (w) => [
    line('m', curve([-0.5, 0], [0.5, w * 0.8], [-4.5, w], 3.2, 2)),
    line('m', curve([-0.5, 0], [0.5, -w * 0.8], [-4.5, -w], 3.2, 2)),
    circ('m', 0, 0, Math.min(2.2, w * 0.36)),
];

export const blades = {
    // Shaped like a coffin seen from above: shoulders far up the blade, then the head end.
    straight_blade: () => [
        poly('m', [[0, -3], [17, -3.2], [21.5, -5], [29.2, -2], [29.2, 2], [21.5, 5], [17, 3.2], [0, 3]]),
        line('dark', [[2, 0, 1.3], [18, 0, 1.3]]),
        line('dark', [[20, 0, 1.5], [27, 0, 1.5]]),
        line('dark', [[22.5, -2.4, 1.5], [22.5, 2.4, 1.5]]),
        circ('erase', 8, 3.4, 1.5),
    ],
    // A gravedigger's spade ground to a cleaver: a long thin neck, a broad square blade with a
    // rounded end, the hanging hole in one corner and a bite out of the edge.
    cleaver_blade: () => [
        line('m', [[0, 0, 3.4], [9, 0, 3.4]]),
        poly('m', [[7, 1.5], [10, -8.5], [23, -9.5], [23, 4.5], [10, 4]]),
        oval('m', 22.5, -2.5, 6, 7),
        circ('erase', 23, -1, 2),
        circ('erase', 15.5, -10.4, 3.4),
        line('dark', [[10, 1, 1.3], [17, 1, 1.3]]),
        line('blood', [[24, -7.6, 1.6], [27, -4.5, 1.2]]),
    ],
    // One long coffin nail, its square head left on and its point kinked.
    shiv_blade: () => [
        poly('m', [[0, -2.2], [12, -2], [15, -4.2], [24, 1.8], [15, 1], [12, 2.4], [0, 2.2]]),
        poly('m', [[0.5, -5.5], [4, -5.5], [4, 5.5], [0.5, 5.5]]),
        line('dark', [[6, 0, 1.1], [13, -0.4, 1.1]]),
    ],
    // The hook grave robbers pulled the dead out with.
    hook_blade: () => [
        line('m', [[0, 0, 3.4], [7, 0, 3.2]]),
        line('m', curve([6, 0], [23, 1.5], [17, -8], 4.4, 3.4, 14)),
        line('m', curve([17, -8], [14, -11.5], [9.5, -7], 3.4, 0.8)),
        line('m', [[12, 1.5, 2.6], [16, 6, 0.6]]),
        circ('blood', 10, -7.4, 1),
    ],
    // A funeral bell hung sideways on the haft, its lip cracked and the clapper hanging out.
    maul_head: () => [
        line('m', [[0, 6, 1.6], [0, 11, 1.6]]), circ('dark', 0, 11.5, 2.4),
        oval('m', 0, -4.5, 5, 5),
        poly('m', [[-5, -4.5], [5, -4.5], [4.6, 1], [6, 4.5], [10.5, 7.5], [11, 11], [6, 8.6], [0, 7.8], [-6, 8.6], [-11, 11], [-10.5, 7.5], [-6, 4.5], [-4.6, 1]]),
        line('dark', [[-5, -1.6, 1.3], [5, -1.6, 1.3]]),
        line('dark', [[-7, 5.6, 1.2], [7, 5.6, 1.2]]),
        line('hole', [[5.5, 8.6, 1.8], [3, 5, 1.4], [4, 2, 1]]),
        circ('m', 0, -10.8, 3.2), circ('erase', 0, -10.8, 1.4),
    ],
    // A headstone torn out of the ground, turf still on its foot, a cross cut into its face.
    grave_slab: () => [
        poly('m', [[-6, -7], [6, -7], [6, 6], [-6, 6]]),
        oval('m', 0, 5.5, 6, 6.5),
        circ('erase', -6.4, 7, 2),
        line('dark', [[0, -2.5, 1.4], [0, 8.5, 1.4]]),
        line('dark', [[-3, 4.6, 1.4], [3, 4.6, 1.4]]),
        line('wood', [[-7, -7.6, 3.4], [7, -7.6, 3.4]]),
        line('wood', [[3, -8, 1.4], [5, -12, 0.8]]),
    ],
};

export const handles = {
    short_grip: (type) => [
        ...grip(10), ...guard(type === 'dagger' ? 3.8 : 6.5),
        circ('wax', -10, 0, 2.6), circ('dark', -10, 0, 0.8),
    ],
    long_grip: (type) => [
        line('linen', curve([-11, 0], [-11, -4], [-6, -5.5], 1.8, 1)),
        ...grip(13), ...guard(type === 'dagger' ? 3.8 : 5.5),
        circ('m', -13, 0, 3), circ('erase', -13, 0, 1.3),
    ],
    long_handle: () => [
        line('wood', [[-28, 0, 2.8], [2, 0, 3.2]]),
        line('m', [[-32, 0, 1], [-28, 0, 3.4]]),
        line('m', [[-27.5, -2.2, 1.6], [-27.5, 2.2, 1.6]]),
        line('leather', [[-25, 0, 3.6], [-19, 0, 3.6]]),
        line('linen', curve([-8, 0], [-14, -2], [-13, -7], 2, 1)),
        line('linen', [[-9, -1.9, 1.8], [-7, 1.9, 1.8]]),
    ],
    short_haft: () => [
        line('wood', [[-20, 0, 3.6], [2, 0, 4]]),
        line('leather', [[-17, 0, 4.2], [-10, 0, 4.2]]),
        line('linen', [[-16, -2.2, 1.3], [-14.5, 2.2, 1.3]]),
        line('linen', [[-13, -2.2, 1.3], [-11.5, 2.2, 1.3]]),
        circ('m', -21, 0, 2.6),
        line('linen', curve([-21, -1], [-27, -3], [-22, -7], 1.4, 1)),
    ],
};

// A part of a data pack without a picture of its own: a plain blank, dull but clear.
export const missing = {
    blade: (type) => type === 'hammer'
        ? [poly('m', [[-4, -8], [4, -8], [4, 8], [-4, 8]])]
        : [poly('m', [[0, -2], [type === 'sword' ? 22 : 14, -2], [type === 'sword' ? 28 : 20, 0], [type === 'sword' ? 22 : 14, 2], [0, 2]])],
    handle: (type) => type === 'hammer'
        ? [line('wood', [[-28, 0, 3], [0, 0, 3]])]
        : [line('leather', [[-10, 0, 3], [0, 0, 3]]), line('m', [[0, -4, 2], [0, 4, 2]])],
};

// Tiers: the mourning grows. II a band and a wax seal, III nails through the back, IV a candle on
// the guard and wax running down, V a wreath of candles, a death mask and long shroud tails.
const reach = { sword: 27, dagger: 17, hammer: 7 };
// A candle stands upright on the screen, which in weapon space is up and along the weapon.
const candle = (u, v, h) => {
    const top = [u + h * 0.71, v + h * 0.71];
    return [
        line('tallow', [[u - 0.6, v - 0.6, 3], [...top, 2.8]]),
        line('tallow', [[u + 1.2, v - 1.2, 1.6], [u - 0.4, v - 2.4, 1.2]]),
        circ('flame', top[0] + 1.7, top[1] + 1.7, 1.7),
        circ('flameCore', top[0] + 1.4, top[1] + 1.4, 0.9),
    ];
};
// A coffin nail from a point on the edge, outwards.
const nail = ({ u, v, du, dv }, len) => {
    const end = [u + du * len, v + dv * len];
    return [
        line('dark', [[u - du, v - dv, 2], [...end, 2.2]]),
        line('m', [[end[0] - dv * 2.2, end[1] + du * 2.2, 2], [end[0] + dv * 2.2, end[1] - du * 2.2, 2]], 1, { flatShade: 3 }),
    ];
};

export function grow({ type, tier, at, blade }) {
    const under = [], over = [];
    const hammer = type === 'hammer';
    // A point on the back of a blade, or around a hammer head, leaning back towards the hand.
    const spot = (t, degrees) => {
        if (hammer) return ray(blade, at, 0, degrees);
        const u = at + reach[type] * t, v = edge(blade, u, 1);
        return v === null ? null : { u, v, du: 0, dv: 1 };
    };
    const base = hammer ? at - 6 : at;
    // II: shroud linen knotted under the blade and a seal of red wax on it.
    if (tier >= 2) {
        under.push(line('linen', curve([base - 1, 0], [base - 6, -6], [base - 7, -11], 3, 1)));
        over.push(line('linen', [[base + 0.5, -3.2, 2.6], [base + 2.5, 3.2, 2.6]]));
        over.push(circ('wax', base + 1.5, 0, 2.3), circ('dark', base + 1.5, 0, 0.7));
    }
    // III: coffin nails driven in from the back, their heads standing out.
    if (tier >= 3) {
        const places = hammer ? [[0, 45], [0, 135], [0, -45]] : [[0.22, 0], [0.42, 0], [0.62, 0]];
        for (const [t, degrees] of places.slice(0, tier >= 4 ? 3 : 2)) {
            const p = spot(t, degrees);
            if (p) under.push(...nail(p, tier >= 5 ? 6.5 : 5.5));
        }
    }
    // IV: a candle burning on the guard, its wax run down the blade.
    if (tier >= 4) {
        const p = hammer ? spot(0, 100) : { u: base + 0.5, v: 3 };
        over.push(...candle(p.u, p.v, 3.5));
        if (!hammer) over.push(line('tallow', [[base + 3, 0.8, 1.6], [base + 9, 0.2, 1.4]]), circ('tallow', base + 9.4, -0.4, 1.1));
    }
    // V: more candles, a death mask where blade meets handle, long shroud tails.
    if (tier >= 5) {
        under.push(line('cloth', curve([base, -1], [base - 13, -2], [base - 14, -14], 4.4, 1.2)));
        under.push(line('linen', curve([base - 1, -2], [base - 3, -12], [base + 5, -12], 2.6, 1)));
        for (const [t, degrees] of [[0.32, 60], [0.55, 150]]) {
            const p = spot(t, degrees);
            if (p) over.push(...candle(p.u, p.v, 3));
        }
        over.push(oval('dark', base + 0.5, -0.5, 4.6, 4.6), oval('tallow', base + 0.5, -0.5, 3.8, 3.8, 1, { flatShade: 3 }));
        over.push(circ('hole', base + 0.2, 1.3, 1.1), circ('hole', base + 2.2, -0.7, 1.1), line('hole', [[base - 1.6, -1, 1.1], [base, -2.6, 1.1]]));
    }
    return { under, over };
}
