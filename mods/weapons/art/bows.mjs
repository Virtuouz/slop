// Ranged drafts. Local u runs out from the middle of the grip, v back towards the archer.
// Each stave is a list of [u, v, width] stations, ending at the string notch.
import { circ, curve, line, oval, poly } from './pix.mjs';
import { flat, place, stroke } from './kit.mjs';
import { beam, shatter } from './arcane.mjs';

export const FIELD = 64;
export const staves = {
    short: [[5, 0, 4], [10, 0.6, 3.7], [15, 2.6, 3.3], [19, 5.8, 2.8], [21, 10, 2.2]],
    horn: [[5, 0, 4], [8, -2, 5], [12, -2, 5], [15, 0, 4.5], [17, 5, 4], [18, 11, 3.2]],
    sickle: [[5, 0, 4], [10, 2, 4], [15, 5, 3], [19, 9, 3], [21, 13, 2]],
    wish: [[5, 0, 4], [9, -3, 4], [14, -4, 3.2], [19, -3, 3], [21, 0, 3], [21, 6, 3], [21.5, 12, 3]],
    jaw: [[5, 0, 4], [8, 1, 6], [13, 3, 6], [17, 6, 6], [19, 10, 5], [19.5, 15, 3.5]],
    long: [[5, 0, 4], [12, 0.5, 3.6], [19, 2, 3.4], [25, 4.5, 2.8], [29.6, 7.5, 2]],
    ribs: [[5, 0, 4], [11, -2, 5], [17, -2, 4.6], [23, 1, 4], [27, 6, 3.5], [29, 14, 2.4]],
    harp: [[5, 0, 4], [10, -2, 4], [16, -5, 4], [21, -5, 4.6], [25, -2, 5], [27, 4, 4], [27.5, 17, 3]],
    spine: [[5, 0, 4], [11, 1, 3], [17, 4, 3], [23, 8, 3], [29, 10, 2]],
    gallows: [[5, 0, 4], [10, -1, 7], [20, -1, 6], [26, -1, 6], [27, 15, 5]],
    arbalest: [[3, 0, 5], [9, 0, 4.5], [15, 1, 4], [21, 3, 3.5], [25, 6, 3]],
    repeater: [[3, 0, 5], [9, -3, 4], [15, -2, 4], [19, 3, 3], [20, 9, 3]],
};

// Turn each section a little further than the one before, keeping its length.
// Find the bend at which the two halves of the string reach the nocking point.
function flex(stave, pull) {
    const [span, brace] = stave.at(-1);
    const bent = (angle) => {
        const points = [stave[0]], turns = [0];
        for (const [u, v, w] of stave.slice(1)) {
            const [a, b] = stave[points.length - 1], [x, y] = points.at(-1);
            const t = angle * ((u + a) / 2 - stave[0][0]) / (span - stave[0][0]);
            turns.push(t);
            points.push([x + (u - a) * Math.cos(t) - (v - b) * Math.sin(t),
                y + (u - a) * Math.sin(t) + (v - b) * Math.cos(t), w]);
        }
        return { points, turns };
    };
    let low = 0, high = 1.5;
    for (let i = 0; i < 28 && pull; i++) {
        const mid = (low + high) / 2, [x, y] = bent(mid).points.at(-1);
        if (Math.hypot(x, y - brace - pull) > span) low = mid;
        else high = mid;
    }
    const { points, turns } = bent(low);
    // Fittings travel with the section they are fixed to, including the horns past the notch.
    const at = (i, a = 0, b = 0) => {
        const [u, v] = points.at(i), t = turns.at(i), c = Math.cos(t), s = Math.sin(t);
        return [u + c * a - s * b, v + s * a + c * b];
    };
    return { points, at };
}

const pin = (p, k = 'm') => [circ('black', ...p, 1.65, 6), circ(k, ...p, 0.9, 7, flat(4))];
const bright = { ...flat(4), keen: true };
const edge = (points, w, offset) => points.map(([u, v, width]) => [u, v + offset * width, w]);

function fittings(id, { at, points }, side) {
    const p = (...pts) => pts.map((args) => at(...args));
    const plate = (pts, level = 2, d = 3) => poly('m', p(...pts), d, flat(level));
    const hook = (a, b, c, w, k = 'm') => line(k, curve(...p(a, b, c), w, 0.6), 3, bright);
    switch (id) {
        case 'short':
            return [stroke('black', [[...at(1, 0, -1.8), 1.6], [...at(1, -1, 1.8), 1.6]], 5, 2)];
        case 'horn':
            return [
                line('m', curve(at(-1), at(-1, 8, -1), at(-1, 3, -14), 3.8, 0.5), 3),
                hook([-1], [-1, 6, -2], [-1, 3, -14], 1.6),
                poly('black', p([1, -2, 2], [2, 1, 1], [2, 0, -2], [1, 0, -1]), 5),
                ...pin(at(2)),
            ];
        case 'sickle': {
            // A pair of harvesting knives with the cutting edges on the outside.
            const blade = (k, outer, inner, shade) => poly(k, [
                ...curve(...p(...outer)), ...curve(...p(...inner)).reverse(),
            ], 3, shade);
            const tip = [1, -6, -16], outside = [[2, 2, 1], [2, 5, -20], tip];
            return [
                blade('m', outside, [[0, 2, 0], [1, 6, -9], tip], flat(2)),
                blade('m', outside, [[2, 0, 0], [2, 4, -16], tip], bright),
                plate([[0, 2, -1], [1, 1, -3], [2, 1, 1], [2, -1, 2]], 1),
                ...pin(at(1)),
            ];
        }
        case 'wish':
            return [
                line('m', curve(at(0), at(2, -3, 13), at(-1), 3.6, 2.7), 3, flat(3)),
                oval('m', ...at(-1, 0, -1), 2.5, 3, 5),
                ...pin(at(-1, 0, -1)),
            ];
        case 'jaw':
            return [
                ...[1, 2, 3, 4].flatMap((i) => {
                    const tip = [i, i === 4 ? 2 : 0, [0, -12, -7, -9, -14][i]];
                    return [plate([[i, -1.9, -1], [i, 1.9, -1], tip], 3),
                        plate([[i, -1.9, -1], [i, 0, -1], tip], 4)];
                }),
                stroke('black', edge(points.slice(1, -1), 1.3, 0.1), 5, 1),
                ...pin(at(1)), ...pin(at(4)),
            ];
        case 'long':
            return [stroke('leather', edge(points.slice(0, 2), 1.8, 0.17), 5, 2)];
        case 'ribs':
            return [1, 2, 3].flatMap((i) => {
                const start = at(i), end = at(i, -3.6, -10 - (i === 2 ? 3 : 0));
                return [line('m', curve(start, at(i, 3.6, -12), end, 3.8, 0.9), 3, flat(3)),
                    line('m', curve(start, at(i, 3, -11), end, 1.5, 0.5), 4, bright),
                    ...pin(at(i))];
            });
        case 'harp':
            return [
                line('m', curve(at(2), at(4, 6, -6), at(5, 2, 2), 2.6, 1.5), 3),
                ...(side > 0 ? [hook([4], [4, 7, 0], [4, 5, -10], 5)] : []),
                ...[0, 4, 8, 12].flatMap((offset) => pin(at(-1, 0, -offset))),
            ];
        case 'spine':
            return [1, 2, 3].flatMap((i) => [
                plate([[i, -2, 1], [i, -1, -4], [i, 6, -9 + i], [i, 2, -2], [i, 2, 2]], 2, 4),
                plate([[i, -1, -3], [i, 6, -9 + i], [i, 1, -2], [i, 0, 2]], 4),
                plate([[i, -2, 0], [i, 2, 0], [i, 3, 4], [i, -1, 2]], 1),
                ...pin(at(i)),
            ]);
        case 'gallows': {
            const [u, v] = at(-1, 0, -5);
            return [
                ...(side < 0 ? [] : [
                    stroke('leather', [[u, v, 2], [u - 7, v, 1.7]], 2, 3),
                    oval('leather', u - 11, v, 5.6, 3.4, 2, flat(3)),
                    oval('erase', u - 11, v, 3.6, 1.7),
                    stroke('linen', [[u - 6, v - 1, 2], [u - 6, v + 1, 2]], 3, 2),
                ]),
                stroke('black', [[...at(2, -3), 3.6], [...at(-1, 0, -5), 3.4]], 4, 3),
                plate([[3, -3, -4], [3, 4, -4], [-1, 3, 2], [-1, -2, 2]], 2, 5),
                plate([[3, 1, -4], [3, 4, -4], [-1, 3, 2], [-1, 1, 2]], 4, 5),
                ...[at(3), at(-1, 0, -5), at(1)].flatMap((pt) => pin(pt)),
                stroke('black', [[...at(2, 0, -3), 2], [...at(2, 0, 3), 2]], 6, 2),
            ];
        }
        case 'arbalest':
            return [stroke('black', edge(points.slice(0, 3), 1.6, 0.2), 4, 3), ...pin(at(1))];
        case 'repeater':
            return [
                line('m', curve(at(0), at(2, -2, 9), at(-1), 3.3, 2.1), 3),
                plate([[2, -2, -1], [2, 3, -6], [3, 0, 1], [3, -1, -1]], 3),
                ...pin(at(2)),
            ];
    }
}

function limb(id, bend, family, side) {
    const { points, at } = bend;
    const body = [
        line('m', points, 4, flat(2)),
        stroke('m', edge(points, 1.5, -0.24), 4, 4),
        ...fittings(id, bend, side),
    ];
    const notch = [circ('black', ...at(-1), 1.65, 5), circ('linen', ...at(-1), 0.85, 5, flat(4))];
    if (family === 'metal') return [...body, ...notch];
    if (family === 'bone') {
        const eye = at(id === 'arbalest' ? 2 : 1, 1.5, -0.5);
        const open = id === 'jaw' || (side > 0 && id !== 'arbalest');
        return [
            ...body.map((s) => s.k === 'black' ? { ...s, k: 'flesh' } : { ...s, keen: false, worn: 0.15 }),
            ...points.slice(1, -1).map(([u, v], i) => oval('m', u, v, 2, i % 2 ? 2.4 : 3, 5)),
            line('flesh', edge(points.slice(0, -1), 1.7, 0.22), 6),
            line('vein', curve(at(1), at(2, 0, -2), at(-2), 1.1, 0.6), 6),
            ...(id === 'jaw' ? [line('tooth', curve(at(4), at(4, 4, -8), at(4, 0, -15), 4.3, 0.8), 5)] : []),
            ...(id === 'horn' ? [line('tooth', curve(at(-1), at(-1, 8, -1), at(-1, 3, -14), 3.6, 0.8), 4)] : []),
            ...(open ? [
                oval('flesh', ...eye, 3.7, 3.9, 6), circ('irisEdge', ...eye, 2.8, 7),
                circ('iris', ...eye, 2.1, 7), oval('hole', ...eye, 1.8, 0.8, 7),
            ].map((s) => ({ ...s, eye: true })) : [
                oval('m', ...eye, 2.8, 3.4, 6), oval('hole', ...eye, 1.2, 1.6, 7),
                line('m', curve(at(1), at(1, -1, -5), at(1, -4, -6), 2.6, 0.8), 4),
            ]),
            ...notch,
        ];
    }
    // The old metal stays at the ends. A white thread shows through the breaks.
    const cuts = id === 'ribs' ? [[9, 14], [20, 25]] : [[9, 13.5], [17, 22]];
    return [
        ...shatter(body, (u, v) => u + v * 0.45, cuts, {
            heart: (u, v) => points.some(([a, b]) => Math.hypot(u - a, v - b) < 1.4), rim: id === 'ribs' ? 0.55 : 0.95,
            push: (i) => [0, i === 1 ? -1.1 : 0],
        }),
        ...notch,
    ];
}

function grip(id, family) {
    const skin = family === 'bone' ? 'sinew' : family === 'arcane' ? 'black'
        : ['jaw', 'sickle', 'spine', 'gallows'].includes(id) ? 'oxblood' : 'leather';
    const w = id === 'gallows' ? 5 : 4;
    // A steel knuckle guard on the cutting bows, a split collar on the Wishbone.
    const guarded = id === 'sickle' || id === 'spine';
    return [
        ...(guarded ? [
            line('m', curve([-6, -2], [0, -13], [6, -2], 2.6, 2.6), 3, flat(3)),
            poly('m', [[-3, -6], [0, -10], [3, -6]], 4, bright),
        ] : []),
        ...(id === 'wish' ? [line('m', [[-6, -1, 3], [0, -3, 2], [6, -1, 3]], 3)] : []),
        line(skin, [[-5, 0, w], [5, 0, w]], 5, { shade: (u, v) => (u + v * 0.55 + 10) % 2.6 < 1 ? 1 : 3 }),
        ...[-1, 1].flatMap((s) => [
            poly(family === 'metal' ? 'black' : 'm', [[4 * s, -3], [7 * s, -3.5], [7 * s, 3], [4 * s, 2.6]], 6),
            ...(family === 'arcane' ? beam([5 * s, -2], [5 * s, 2], 1.6, 6)
                : [stroke('m', [[4.6 * s, -2.4, 1.4], [4.6 * s, 2.4, 1.4]], 6, 3)]),
        ]),
    ];
}

// Top view. Either stock takes either prod at the same crosspiece and catches the string at 24.
function stock(type, family) {
    const light = type === 'fork', bone = family === 'bone', magic = family === 'arcane';
    const wood = bone ? 'm' : magic ? 'old' : 'wood', skin = bone ? 'sinew' : 'leather';
    const strip = (k, from, to, w, d, level) => stroke(k, [[0, from, w], [0, to, w]], d, level);
    const band = (v, width, k) => stroke(k, [[-width, v, 2], [width, v, 2]], 6, 2);
    return [
        // Stirrup and bed.
        poly('m', [[-4, 0], [-5, -7], [-3, -10], [3, -10], [5, -7], [4, 0]], 3),
        poly('erase', [[-2, -1], [-3, -6], [-2, -8], [2, -8], [3, -6], [2, -1]]),
        strip(wood, 1, light ? 33 : 39, light ? 6 : 8, 5, 2),
        ...[1, -1].flatMap((s) => [
            line(wood, [[2 * s, 32, 4], [(light ? 7 : 4) * s, light ? 39 : 44, light ? 4 : 5]], 5),
            line('m', [[3 * s, 3, 1.6], [3 * s, 24, 1.6]], 6, flat(s > 0 ? 2 : 4)),
        ]),
        ...(!light ? [
            poly(wood, [[-3, 33], [3, 33], [5, 44], [-5, 44]], 6,
                { shade: (u, v) => u < -1.5 ? 3 : u > 1.5 || v > 42 ? 1 : 2 }),
            band(44, 6, 'm'), ...pin([-3, 43]), ...pin([3, 43]),
        ] : []),
        poly('m', [[-5, -3], [5, -3], [5, 1], [3, 4], [-3, 4], [-5, 1]], 6),
        ...pin([-3, 0]), ...pin([3, 0]),
        ...(bone ? [8, 14, 20, 36, 39].map((v) => oval('m', 0, v, 5.4, 1.8, 6)) : []),
        strip('black', -2, 24, 3.4, 6, 1),
        strip(wood, 0, 23, 1.5, 6, 3),
        band(24, 4, 'black'), ...pin([0, 24]),
        poly(skin, [[-3, 26], [3, 26], [3, 34], [-3, 34]], 6,
            { shade: (u, v) => (v + 0.5 * u) % 2.8 < 1 ? 1 : 3 }),
        band(34, 3, 'm'),
        ...(magic ? [...beam([-3, 30], [3, 30], 2), ...beam([0, -2], [0, 22], 1.7)] : []),
    ];
}

function magazine() {
    return [
        poly('black', [[-6, 4], [6, 4], [6, 20], [-6, 20]], 6),
        ...[-3, 0, 3].flatMap((u) => [
            stroke('wood', [[u, 6, 2], [u, 18, 2]], 6, 3),
            poly('m', [[u, 3], [u - 1.5, 8], [u + 1.5, 8]], 7, bright),
            stroke('oxblood', [[u, 15, 2], [u, 19, 2]], 7, 3),
        ]),
        ...[9, 14].map((v) => stroke('m', [[-6, v, 1.8], [6, v, 1.8]], 7, 2)),
    ];
}

export function bow(id, draw = 0, family = 'metal', mount) {
    const cross = id === 'arbalest' || id === 'repeater';
    const stave = staves[id], [span, brace] = stave.at(-1);
    const pull = draw * ((cross ? 24 : span < 26 ? 26 : 30) - brace);
    const bend = flex(stave, pull);
    const limbs = [1, -1].flatMap((side) => place(limb(id, bend, family, side), { scale: side, across: 1 }));
    const strings = (id === 'harp' ? [0, 4, 8, 12] : [0]).map((offset) => {
        const [u, v] = bend.at(-1, 0, -offset);
        const reach = offset ? v + Math.sqrt(Math.max(0, span * span - u * u)) : brace + pull;
        return [[-u, v], [0, reach], [u, v]];
    });
    const handle = cross ? stock(mount ?? (id === 'arbalest' ? 'tiller' : 'fork'), family) : grip(id, family);
    return { id, cross, limbs, handle, strings, cover: id === 'repeater' ? magazine() : [] };
}

// Turn the diagonal weapon field upright for bows, flat for stocks.
// In the slot, open the space inside the bow and use more of the field.
export function layers({ id, cross, limbs, handle, strings, cover }, icon = false, gripX = 22) {
    const short = staves[id].at(-1)[0] < 26;
    const scale = icon && short && !cross ? 1.22 : 1;
    const wide = icon && !cross ? (id === 'long' ? 2 : 1.5) : 1;
    const [x, y] = cross ? [32, 14] : [icon ? 24 : gripX, 32];
    const position = {
        turn: cross ? -45 : 45, du: (x + FIELD - y) * Math.SQRT1_2,
        dv: (FIELD - y - x) * Math.SQRT1_2, scale, across: -wide,
    };
    // Snap straight strings to pixel centres. In the harp icon keep the two outer strings.
    const cords = strings.flatMap((pts, i) => {
        if (icon && i && i < strings.length - 1) return [];
        const step = icon ? 4 : 1, base = cross ? y : x;
        const snap = (v) => ((Math.floor((base + v * wide) / step) + 0.5) * step - base) / wide;
        const width = (icon ? 3.4 : 1.03) / wide;
        return [line(i ? 'tallow' : 'linen', pts.map(([u, v]) => [u, snap(v), width]), 1, { ...bright, small: 2 })];
    });
    return [limbs, handle, cords, cover].map((part) => place(part, position));
}

// The bows in the game. travel is how many pixels the string comes back, one for each picture.
// The data of the limbs names the same grip, brace and travel.
export const built = {
    short: { kind: 'short_bow', limbs: 'short_limbs', travel: 16, x: 22 },
    jaw: { kind: 'short_bow', limbs: 'jaw_limbs', travel: 11, x: 22 },
    horn: { kind: 'short_bow', limbs: 'horn_limbs', travel: 15, x: 22 },
    sickle: { kind: 'short_bow', limbs: 'sickle_limbs', travel: 13, x: 22 },
    wish: { kind: 'short_bow', limbs: 'wishbone_limbs', travel: 14, x: 22 },
    long: { kind: 'long_bow', limbs: 'long_limbs', travel: 22, x: 24 },
    ribs: { kind: 'long_bow', limbs: 'ribcage_limbs', travel: 16, x: 24 },
    harp: { kind: 'long_bow', limbs: 'harp_limbs', travel: 13, x: 24 },
    spine: { kind: 'long_bow', limbs: 'spine_limbs', travel: 20, x: 24 },
    gallows: { kind: 'long_bow', limbs: 'gallows_limbs', travel: 15, x: 24 },
};

// What each of the five forms adds, on the limb and beside the grip. Everything keeps its station
// through the bend.
const trims = {
    // A collar, spurs, a second band and finally bright pins.
    short: ({ at, trim, pin, form, bone }) => [
        ...(form >= 2 ? [line(trim, [at(0, 2, -3), at(1, 0, -2)].map(p => [...p, 1.6]), 4, bright)] : []),
        ...(form >= 3 ? [poly(trim, [at(2, -3, -1), at(2, 3, -1), at(2, 4, -7)], 4)] : []),
        ...(form >= 4 ? [line(bone ? 'vein' : 'black', [[...at(1, 1, 0), 2], [...at(2, 1, 0), 3]], 5), pin(2, 0, 1.4)] : []),
        ...(form === 5 ? [pin(3, -1, 2), line(trim, [[...at(2, 4, -6), 1.5], [...at(3, 1, -5), 1]], 3)] : []),
    ],
    // More and longer teeth, then a bound root, and caps on the fangs beside the grip.
    jaw: ({ at, trim, pin, form, bone }) => {
        const tooth = (i, u, len, w = 1.6, k = 'm') => poly(k, [at(i, u - w, -2), at(i, u + w, -2), at(i, u + 0.6, -len)], 5, bright);
        return [
            ...(form >= 2 ? [tooth(2, 2.4, 9), pin(1, 0, 1.6)] : []),
            ...(form >= 3 ? [tooth(3, 2, 12), poly(trim, [at(4, -1, 2), at(4, 3, 1), at(4, 7, -5), at(4, 3, -2)], 4, bright)] : []),
            ...(form >= 4 ? [line(bone ? 'vein' : 'oxblood', [[...at(1, 0, 2), 2], [...at(3, 0, 2), 2], [...at(4, 0, 1), 1.4]], 6), pin(3, 1, 1.4)] : []),
            ...(form === 5 ? [tooth(1, 0, 16, 2.2), line(trim, [[...at(1, 0, -9), 2.6], [...at(1, 0, -13), 1.8]], 6, bright), pin(4, 0, 2)] : []),
        ];
    },
    // Rings around the horn, a second pair of points, and capped tips.
    horn: ({ at, trim, pin, form, bone }) => {
        const ring = (i, u, w = 3) => stroke(trim, [[...at(i, u, -w), 1.5], [...at(i, u, w), 1.5]], 6, 4);
        return [
            ...(form >= 2 ? [ring(1, 1.5)] : []),
            ...(form >= 3 ? [line('m', curve(at(2), at(2, 5, -4), at(2, 3, -13), 3, 0.5), 3, bright), ring(3, 0, 2.6)] : []),
            ...(form >= 4 ? [line(bone ? 'vein' : 'oxblood', [[...at(1, 0, 1), 1.6], [...at(2, 0, 1), 2], [...at(3, 0, 1), 1.4]], 6), ring(2, 1.5)] : []),
            ...(form === 5 ? [line(trim, curve(at(-1, 5.4, -5), at(-1, 5.6, -9), at(-1, 3, -14), 2.6, 0.6), 5, bright), pin(2, 0, 2)] : []),
        ];
    },
    // Notches in the back of the blade, a fuller, and a second small sickle.
    sickle: ({ at, trim, pin, form, bone }) => [
        ...(form >= 2 ? [poly('m', [at(2, 3, -3), at(3, -1, -4), at(2, 5, -11)], 4, bright), pin(2, 0, 1.4)] : []),
        ...(form >= 3 ? [line('m', curve(at(1, -1, -1), at(1, -2, -8), at(1, 3, -13), 3, 0.5), 3, bright)] : []),
        ...(form >= 4 ? [line(bone ? 'vein' : 'oxblood', curve(at(2, 0, 0), at(2, 3, -9), at(1, 0, -12), 1.7, 0.6), 6)] : []),
        ...(form === 5 ? [line(trim, curve(at(2, 2, -1), at(2, 5, -16), at(1, -5, -16), 1.5, 0.6), 7, bright), pin(1, 0, 2.1)] : []),
    ],
    // Knots where the bone forks, a spur on each side of the fork, and a bound middle.
    wish: ({ at, trim, pin, form, bone }) => [
        ...(form >= 2 ? [pin(1, 0, 1.7), pin(3, 0, 1.4)] : []),
        ...(form >= 3 ? [line('m', curve(at(3, 0, -1), at(3, 4, -5), at(3, 1, -11), 2.8, 0.6), 4, bright)] : []),
        ...(form >= 4 ? [0, 0.4, 0.8].map((t) => {
            const [a, b] = [at(1), at(2)], u = a[0] + (b[0] - a[0]) * t, v = a[1] + (b[1] - a[1]) * t;
            return stroke(bone ? 'vein' : 'oxblood', [[u, v - 2.4, 1.2], [u + 1, v + 2.4, 1.2]], 6, 3);
        }) : []),
        ...(form === 5 ? [line('m', curve(at(2, 0, -1), at(2, 1, -6), at(2, -4, -10), 2.6, 0.6), 4, bright),
            line(trim, [[...at(-1, 0, -6), 1.6], [...at(-1, 0, 1), 2.2]], 6, bright)] : []),
    ],
    // More ribs between the ribs, and a spine that shows along the back.
    ribs: ({ at, trim, pin, form, bone }) => {
        const rib = (i, u, len) => line('m', curve(at(i, u), at(i, u + 3.4, -len * 0.8), at(i, u - 2.6, -len), 2.4, 0.6), 3, bright);
        return [
            ...(form >= 2 ? [rib(1, 3, 8)] : []),
            ...(form >= 3 ? [rib(2, 3, 11), pin(1, 0, 1.8)] : []),
            ...(form >= 4 ? [line(bone ? 'vein' : 'oxblood', [[...at(1, 0, 1), 1.8], [...at(2, 0, 1), 2], [...at(3, 0, 1), 1.6]], 6), rib(3, 2.6, 9)] : []),
            ...(form === 5 ? [1, 2, 3].map((i) => line(trim, curve(at(i, 2.4, -8), at(i, 1.4, -12), at(i, -3.6, i === 2 ? -13 : -10), 1.8, 0.6), 5, bright)) : []),
        ];
    },
    // Tuning pins, scrollwork, and a crowned pillar.
    harp: ({ at, trim, pin, form, bone }) => [
        ...(form >= 2 ? [-2, -6, -10].map((v) => circ(trim, ...at(-1, 2.6, v), 1, 6, bright)) : []),
        ...(form >= 3 ? [line('m', curve(at(1), at(2, -2, 8), at(3, -1, 3), 2.2, 1), 4, bright)] : []),
        ...(form >= 4 ? [line(bone ? 'vein' : 'oxblood', [[...at(1, 0, 0), 1.6], [...at(2, 0, 0), 1.8], [...at(3, 0, 0), 1.8]], 6), pin(3, 0, 1.6)] : []),
        ...(form === 5 ? [line(trim, curve(at(4, 0, -2), at(4, 5, -4), at(4, 3, -10), 2.2, 0.6), 5, bright), pin(2, 0, 2)] : []),
    ],
    // Longer thorns, small ones between them, and a cord down the middle.
    spine: ({ at, trim, pin, form, bone }) => {
        const thorn = (i, u, len, k = 'm') => poly(k, [at(i, u - 1.6, -1), at(i, u + 1.6, -1), at(i, u + 3.6, -len)], 5, bright);
        return [
            ...(form >= 2 ? [thorn(1, 3, 7), thorn(2, 3, 6)] : []),
            ...(form >= 3 ? [thorn(3, 2.6, 9), pin(2, 0, 1.6)] : []),
            ...(form >= 4 ? [line(bone ? 'vein' : 'oxblood', [[...at(1, 0, 1), 1.4], [...at(2, 0, 1), 1.6], [...at(3, 0, 1), 1.2]], 6)] : []),
            ...(form === 5 ? [1, 2, 3].map((i) => poly(trim, [at(i, 1.5, -4), at(i, 3.5, -4.5), at(i, 6, -10 + i)], 6, bright)) : []),
        ];
    },
    // Iron straps over the beams, nails, and a hook at the crosspiece.
    gallows: ({ at, trim, pin, form, bone }) => {
        const strap = (i, u) => stroke(trim, [[...at(i, u, -3.6), 1.9], [...at(i, u, 3.6), 1.9]], 6, 4);
        return [
            ...(form >= 2 ? [strap(1, 3)] : []),
            ...(form >= 3 ? [line('m', curve(at(3, 1, -3), at(3, 5, -7), at(3, 1, -11), 3, 0.7), 4, bright), strap(2, -3)] : []),
            ...(form >= 4 ? [0.3, 0.5, 0.7].map((t) => {
                const [a, b] = [at(1), at(2)], u = a[0] + (b[0] - a[0]) * t, v = a[1] + (b[1] - a[1]) * t;
                return stroke(bone ? 'vein' : 'oxblood', [[u - 2, v - 3, 1.3], [u + 2, v + 3, 1.3]], 6, 3);
            }) : []),
            ...(form === 5 ? [strap(2, 2), pin(3, 0, 2.4), poly(trim, [at(-1, 3, -8), at(-1, 5, -4), at(-1, 7, -9)], 5, bright)] : []),
        ];
    },
    // Rings over the leather, horn tips past the string, lacing, and a ring at every joint.
    long: ({ at, trim, pin, form, bone }) => {
        const ring = (i, u = 0) => stroke(trim, [[...at(i, u, -2.6), 1.7], [...at(i, u, 2.6), 1.7]], 6, 4);
        return [
            ...(form >= 2 ? [ring(1)] : []),
            ...(form >= 3 ? [line(trim, curve(at(-1), at(-1, 4, -1), at(-1, 3, -6), 2.8, 0.8), 4, bright), ring(2)] : []),
            ...(form >= 4 ? [0.25, 0.5, 0.75].map((t) => {
                const [a, b] = [at(1), at(2)], u = a[0] + (b[0] - a[0]) * t, v = a[1] + (b[1] - a[1]) * t;
                return stroke(bone ? 'vein' : 'black', [[u - 1, v - 2, 1], [u + 1, v + 2, 1]], 6, 3);
            }) : []),
            ...(form === 5 ? [ring(3), pin(2, 0, 1.6), poly(trim, [at(2, -2, -2), at(2, 2, -2), at(2, 2, -7)], 4, bright)] : []),
        ];
    },
};

// Row zero is the unstrung hand, every further one a pixel of draw.
export function gameBow(id, family, form, row, icon = false) {
    const { travel, x } = built[id], stave = staves[id], brace = stave.at(-1)[1];
    const full = (stave.at(-1)[0] < 26 ? 26 : 30) - brace, pulled = Math.max(0, row - 1);
    const parts = bow(id, pulled / full, family);
    const { at } = flex(stave, pulled);
    const magic = family === 'arcane', bone = family === 'bone';
    const trim = magic ? 'light' : bone ? 'tooth' : form === 5 ? 'gold' : 'm';
    for (const side of [-1, 1]) {
        const pin = (i, v, r) => circ(trim, ...at(i, 0, v), r, 6, bright);
        parts.limbs.push(...place(trims[id]({ at, trim, pin, form, bone }), { scale: side, across: 1 }));
        if (form > 1) parts.handle.push(circ(trim, side * 5, -3, 0.6 + form * 0.32, 6, bright));
    }
    // Nothing that rarity adds grows over the eye.
    if (id !== 'short') parts.limbs.sort((a, b) => !!a.eye - !!b.eye);
    // One grip fits all limbs of a kind. What the shape has of its own there comes with the limbs.
    if (id !== 'short' && id !== 'long') parts.limbs.push(...parts.handle);
    if (row) {
        const n = brace + pulled, tip = n - 31;
        parts.strings[0][1][0] = 3;
        const shaft = [
            stroke('wood', [[3, n, 1.4], [3, tip, 1.4]], 2, 4),
            poly('old', [[3, tip], [5, tip + 4], [1, tip + 4]], 6, bright),
            poly('linen', [[3, n], [5, n - 1], [4, n - 6], [3, n - 5]], 2, bright),
        ];
        // The Ribcage has three spread from one nock, the Harp four beside each other.
        const beside = id === 'ribs' ? [-10, 10, 0].map((turn) => ({ turn, pu: 3, pv: n }))
            : id === 'harp' ? [6, 3, -3, 0].map((du) => ({ du })) : [{}];
        parts.cover = beside.flatMap((how) => place(shaft, how));
    }
    const [limbs, handle, strings, arrow] = layers(parts, icon, x);
    return [[...strings, ...limbs, ...arrow], handle];
}
