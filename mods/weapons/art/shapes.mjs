// "Still Alive": the weapons were never made. They grew from something that isn't
// quite dead: spine, jaw, fang, talon, ram skull, rib cage, and an eye that opens with the tiers.
// Built as 3D models, so bone is round, the jaw thick and the eye stands out: the number after a
// shape's points is its thickness in pixels.
import { circ, curve, edge, line, oval, poly, ray } from './pix.mjs';

// One knuckle of spine at u, with a thorn sweeping back towards the hand.
const vertebra = (u, r, thorn = 0, d = 3) => [
    ...(thorn ? [line('m', curve([u, r * 0.5], [u - 0.5, r + thorn * 0.7], [u - thorn, r + thorn], 2.2, 0.6), 1)] : []),
    oval('m', u, 0, 2.1, r, d),
];

export const blades = {
    // A backbone drawn out to a sting.
    straight_blade: () => [
        line('flesh', [[0, 0, 2], [24, 0, 1.6]], 2),
        ...vertebra(2.5, 3, 3.5), ...vertebra(7.5, 2.9, 3.5), ...vertebra(12.5, 2.7, 3),
        ...vertebra(17.5, 2.5, 2.6), ...vertebra(22, 2.1, 2),
        line('m', curve([23.5, 0], [27, -0.5], [29.5, 1.5], 3.2, 0.5), 2),
    ],
    // A lower jaw, teeth and all, the hinge standing up at its far end.
    cleaver_blade: () => [
        ...[7.5, 13, 18.5].map((u, i) =>
            poly('tooth', [[u - 2.6, -3], [u + 2.2, -3], [u + 2, -10.5 + i * 0.5]], 2, { flatShade: 3 })),
        line('m', [[0, 0, 4], [7, -1.5, 6.6], [18, -1.5, 7.2], [23, 0, 7.6]], 4),
        line('m', curve([22, -1], [27, 1], [23.5, 9], 6, 3.6), 3),
        circ('m', 23.5, 9, 2.7, 5),
        line('m', [[24, 2, 2.8], [29.5, 6, 1.8]], 2),
        circ('hole', 20.5, -0.5, 1.5, 2),
        line('dark', [[6, -0.8, 1], [15, -1.2, 1]], 4),
    ],
    // One long fang in its torn gum.
    shiv_blade: () => [
        line('tooth', curve([1, 0], [13, 4.5], [23, -3], 6, 1, 16), 2),
        line('m', curve([1, 0], [11, 3.6], [19, 0.6], 5.4, 3, 16), 3),
        line('flesh', [[0, -2.8, 3], [3, 0, 3.6], [0.5, 3.2, 3]], 4),
        line('dark', curve([5, 0.8], [10, 2.2], [15, 0.8], 1, 0.8), 4),
    ],
    // A talon with its dew claw, closing to a ring.
    hook_blade: () => [
        line('flesh', [[0, 0, 4], [5, 0, 4.4]], 4),
        line('m', curve([4, 0], [22, 5], [17.5, -7], 5, 3, 14), 3),
        line('m', curve([17.5, -7], [15, -11], [9, -8.5], 3.2, 1.2), 2),
        line('m', curve([4, -1], [10, -2], [9.5, -5.5], 3.2, 1.4), 2),
    ],
    // A ram's skull, its horns curled round and its long face down.
    maul_head: () => [
        line('dark', curve([1, 2], [11, 8], [3, 12], 4.6, 3.4), 3),
        line('dark', curve([3, 12], [-6, 14], [-7, 7], 3.4, 2.4), 3),
        line('dark', curve([-7, 7], [-7, 3], [-3, 4.5], 2.4, 0.8), 2),
        oval('m', 0, 1, 5.4, 5.8, 7),
        line('m', [[0, -2, 8.4], [-0.5, -11, 4]], 6),
        circ('hole', 1.8, 1, 2, 7), circ('hole', -2.8, 0.4, 1.7, 7),
        circ('hole', 0.6, -10, 0.8, 7), circ('hole', -1.6, -9.6, 0.8, 7),
        ...[-4.5, -1.5].map((v) => poly('tooth', [[-2.5, v - 3], [-5, v - 4], [-2.2, v - 5]], 4)),
    ],
    // Three ribs still joined to their piece of spine, spread like a hand over what's between them.
    grave_slab: () => [
        poly('flesh', [[-1.5, -8], [1.5, -8], [6.5, 1], [0, 4], [-6.5, 1]], 2),
        line('m', curve([-2, -7], [-12, -1], [-6, 10.5], 4.2, 1.6), 5),
        line('m', curve([2, -7], [12, -1], [6, 10.5], 4.2, 1.6), 5),
        line('m', curve([0, -6], [-1.5, 3], [1, 12], 3.8, 1.6), 7),
        oval('m', 0, -8.5, 4.6, 3.2, 8),
        circ('hole', -1.8, -8.5, 0.8, 9), circ('hole', 1.8, -8.5, 0.8, 9),
    ],
};

export const handles = {
    // Sinew wound tight, two small claws for a guard and a knuckle at the end.
    short_grip: () => [
        line('sinew', [[-9, 0, 3.4], [-1, 0, 3.4]], 3),
        ...[-7.5, -4.8, -2.2].map((u) => line('flesh', [[u - 0.7, -1.7, 1], [u + 0.7, 1.7, 1]], 3)),
        line('m', curve([-1, 1], [0, 6], [4.5, 6.5], 3.2, 1.4), 2),
        line('m', curve([-1, -1], [-1, -6], [-5, -7], 3.2, 1.4), 2),
        circ('m', -10, 1, 2, 3), circ('m', -10, -1.2, 2, 3),
    ],
    // The end of a tail, curling round under the hand.
    long_grip: () => [
        line('flesh', [[-12, 0, 2], [0, 0, 2.4]], 2),
        ...[-2, -5.2, -8.4, -11.4].map((u, i) => oval('m', u, 0, 1.6, 2.2 - i * 0.12, 3)),
        line('m', curve([-12.5, 0], [-17, -1], [-14, -5], 2.4, 1.4), 2),
        line('m', curve([-14, -5], [-11.5, -7], [-10.5, -4.5], 1.4, 0.5), 1),
        line('m', curve([-0.5, 1], [2, 6], [-4, 7], 3, 1.4), 2),
        line('m', curve([-0.5, -1], [2, -6], [-4, -7], 3, 1.4), 2),
    ],
    // A spine for a haft.
    long_handle: () => [
        line('flesh', [[-29, 0, 2], [0, 0, 2.6]], 2),
        ...[-4, -8.5, -13, -17.5, -22, -26.5].flatMap((u) => vertebra(u, 2.3, 1.4)),
        line('sinew', [[-24, 0, 4], [-18, 0, 4]], 4),
        line('m', curve([-28, 0], [-32.5, 0], [-31, -4], 2.6, 0.6), 2),
    ],
    // A thigh bone, its knuckle at the hand.
    short_haft: () => [
        line('m', [[-20, 0, 3.2], [-2, 0, 3.6]], 3),
        circ('m', -20.5, 1.8, 2.5, 4), circ('m', -20.5, -1.8, 2.5, 4),
        line('sinew', [[-16, 0, 4.2], [-9, 0, 4.2]], 4),
        ...[-14.5, -12, -9.8].map((u) => line('flesh', [[u - 0.7, -2, 1], [u + 0.7, 2, 1]], 4)),
    ],
};

export const missing = {
    blade: (type) => type === 'hammer'
        ? [oval('m', 0, 0, 5, 8, 5)]
        : [line('m', [[0, 0, 4], [type === 'sword' ? 27 : 19, 0, 0.6]], 2)],
    handle: (type) => type === 'hammer'
        ? [line('m', [[-28, 0, 3], [0, 0, 3]], 3)]
        : [line('sinew', [[-10, 0, 3.2], [0, 0, 3.2]], 3), line('m', [[0, -4, 2], [0, 4, 2]], 3)],
};

// The eye where blade meets handle. It is shut until tier III. Its slit stands upright on screen.
const eye = (u, v, r, open) => open
    ? [
        oval('flesh', u, v, r + 1.4, r + 1.4, 6),
        circ('irisEdge', u, v, r, 7),
        circ('iris', u, v, r * 0.7, 8),
        line('hole', [[u - r * 0.5, v - r * 0.5, 1.2], [u + r * 0.5, v + r * 0.5, 1.2]], 8),
        circ('flameCore', u - r * 0.5, v + r * 0.45, 0.55, 8),
    ]
    : [oval('flesh', u, v, r + 1, r + 1, 5), line('hole', [[u - r, v + r * 0.6, 1], [u, v - r * 0.1, 1], [u + r, v - r * 0.4, 1]], 5)];

// Tiers: it wakes up. I asleep with a shut lid, II thorns come through, III the eye opens, IV roots
// of vein climb the blade, V a second eye, a full crown of thorns and feelers that trail behind.
const reach = { sword: 27, dagger: 17, hammer: 7 };
export function grow({ type, tier, at, blade }) {
    const under = [], over = [];
    const hammer = type === 'hammer';
    const base = hammer ? at - 6.5 : at + 0.5;
    const count = [0, 2, 3, 3, 4][tier - 1];
    for (let i = 0; i < count; i++) {
        const t = count < 2 ? 0 : i / (count - 1);
        let p;
        if (hammer) {
            p = ray(blade, at, 0, [20, 130, -40, 75, -110][i]);
        } else {
            const u = at + reach[type] * (0.22 + 0.6 * t), v = edge(blade, u, 1);
            p = v === null ? null : { u, v, du: -0.2, dv: 0.98 };
        }
        if (!p) continue;
        // Thorns stand upright on the screen, whatever the edge does, so they stay clean in pixels.
        const len = 3 + tier * 0.7;
        const { u, v } = p;
        under.push(poly('tooth', [[u - 2.2, v - 0.6], [u + 1.4, v - 1.8], [u + len * 0.75 + 0.6, v + len * 0.75], [u + len * 0.75 - 0.9, v + len * 0.75 + 0.9]], 2));
    }
    if (tier >= 4) {
        const far = reach[type] * (tier >= 5 ? 0.9 : 0.55);
        const from = hammer ? at - 6 : at;
        over.push(line('vein', curve([from, 0], [from + far * 0.3, 3], [from + far * 0.55, -1], 1.3, 1), 4));
        over.push(line('vein', curve([from + far * 0.55, -1], [from + far * 0.8, -3.5], [from + far, 0], 1, 0.6), 4));
    }
    if (tier >= 5) {
        under.push(line('flesh', curve([base, -2], [base - 8, -12], [base - 17, -7], 3, 0.8), 2));
        under.push(line('flesh', curve([base - 1, 2], [base - 10, 10], [base - 16, 6], 2.6, 0.8), 2));
        const u = hammer ? at + 1 : at + reach[type] * 0.5;
        over.push(...eye(u, 0.3, 1.6, true));
    }
    over.push(...eye(base, 0, [1.5, 1.6, 2, 2.3, 2.8][tier - 1], tier >= 3));
    return { under, over };
}

// What a named weapon wears on top, by its ID's path. Gravemaker carries the grave light of the
// zombie it was taken from.
export const named = {
    gravemaker: (at) => [
        circ('soul', at - 0.8, 2.5, 1.3, 9), circ('soul', at - 0.8, -3, 1.3, 9),
        line('soul', [[at - 8, 0, 1], [at - 4, 0.6, 1]], 6),
    ],
};
