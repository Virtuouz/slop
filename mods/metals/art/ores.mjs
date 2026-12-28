// Ores that lie in the rock, not on it. The rock is the game's own and stays below: these pictures only shade it, stain it and
// crack it, with pixels that let it through, and show the metal where the rock is open. Three of each, so that a vein doesn't
// repeat itself.
import { metals } from './metals.mjs';
import { seeded, tone } from './matter.mjs';
import { face, moves, N, noise, out, seeds, shade, vessel } from './relief.mjs';

/** Where the rock is open, per variant: blobs [x, y, half width, half height, turn]. */
const spots = {
    tin: [[[4.6, 5, 2.4, 2.6, 0], [10.4, 7.4, 2, 2.3, 0.3], [6.6, 12, 2, 1.8, 0], [13, 13, 1.4, 1.4, 0]], [[8, 4.4, 2.6, 2.2, 0.2], [3.4, 9.4, 1.9, 2.2, 0], [10.4, 11.4, 2.5, 2.5, 0], [13.6, 5, 1.3, 1.5, 0]], [[4.4, 11, 2.6, 2.5, 0], [11.4, 4.4, 2.3, 2.4, 0], [10, 12.6, 1.7, 1.6, 0], [4, 3.6, 1.5, 1.4, 0]]],
    silver: [[[5.4, 6, 1.9, 5.2, 0.3], [11.6, 10.4, 1.6, 4.2, 0.2]], [[8.4, 8, 2, 6.4, 0.42], [3.4, 10.6, 1.1, 3, 0.3], [13.4, 4.4, 0.9, 2.4, 0.3]], [[4.6, 10, 1.7, 4.6, 0.1], [11, 5.4, 1.9, 4.4, 0.25]]],
    cobalt: [[[4.6, 6, 1.5, 5.4, 0.46], [10.6, 9.6, 1.7, 5.4, 0.46], [14, 3.4, 0.9, 2.6, 0.46]], [[7.4, 7.4, 1.9, 6.6, 0.46], [12.8, 11.4, 1.1, 3.6, 0.46], [2.8, 4, 0.9, 2.8, 0.46]], [[4.4, 11, 1.3, 4, 0.46], [9.6, 5.6, 1.6, 5, 0.46], [13.2, 12, 1.1, 3.2, 0.46]]],
    // Its holes are the vessels in relief.mjs.
    bloodiron: [[], [], []],
    riftsteel: [[[5, 5, 3.6, 3.4, 0], [11.4, 10.8, 3, 3, 0], [12.4, 3.6, 1.6, 1.4, 0]], [[8.6, 7.4, 4.2, 3.8, 0], [3, 12.6, 1.8, 1.6, 0], [13.6, 12.8, 1.4, 1.6, 0]], [[4.4, 10.8, 3.2, 3.2, 0], [11.6, 4.6, 3, 2.6, 0], [11, 12.8, 1.6, 1.4, 0]]],
    skyiron: [[[7.6, 7.8, 6, 2.5, -0.5], [13, 13, 2, 1.2, -0.5]], [[5, 5, 4, 1.9, -0.5], [10.6, 11.4, 4.2, 2, -0.5]], [[9, 8.4, 5.6, 2.8, -0.5], [2.8, 13, 2, 1.1, -0.5]]],
    eclipse: [[[7.8, 7.8, 3.9, 3.8, 0]], [[8.6, 7.2, 4.1, 3.7, 0.4]], [[7.2, 8.6, 3.7, 4, 0.2]]],
};
/** How ragged the rock breaks round it. */
const ragged = { tin: 1, silver: 1.6, cobalt: 0.7, riftsteel: 1.2, eclipse: 0 };
export function ore(id, variant) {
    const r = seeded(seeds[id][1], seeds[id][0], variant), f = face[id](seeded(variant + 5, seeds[id][0], seeds[id][2]), false, variant), rough = noise(r, 4), stain = noise(r, 8), list = spots[id][variant], m = metals[id];
    // Below 0 the rock is open. What is deep inside has the lowest numbers. The edge is as uneven as the rock breaks.
    const inside = id === 'bloodiron' ? (x, y) => vessel(variant, x, y)[0] - 1.9 + (rough(x, y) - 0.5) * 0.7 : (x, y) => Math.min(...list.map(([a, b, w, h, t]) => {
        const dx = x + 0.5 - a, dy = y + 0.5 - b, u = dx * Math.cos(t) + dy * Math.sin(t), v = -dx * Math.sin(t) + dy * Math.cos(t);
        const d = id === 'riftsteel' ? Math.max(Math.abs(u) / w, Math.abs(v) / h) : Math.hypot(u / w, v / h);
        return (d - 1) * Math.min(w, h) + (rough(x, y) - 0.5) * (ragged[id] ?? 2.4);
    }));
    // Cracks run away from it, and stop somewhere in the rock.
    const cracks = new Map();
    for (const [a, b, w, h] of id === 'bloodiron' ? [[6, 9, 3, 3], [12, 6, 2, 2]] : list) for (let k = 0; k < (w > 2.5 ? 3 : 1); k++) {
        let q = r() * 6.28, x = a + Math.cos(q) * w * 0.8, y = b + Math.sin(q) * h * 0.8;
        for (let i = 0; i < 3 + r() * 5; i++) { x += Math.cos(q); y += Math.sin(q); q += (r() - 0.5) * 1.3; const u = Math.floor(x), v = Math.floor(y); if (u >= 0 && v >= 0 && u < N && v < N) cracks.set(v * N + u, 1 - i / 9); }
    }
    const [count, ticks] = moves[id] ?? [1], all = [];
    for (let k = 0; k < count; k++) {
        const t = k / count, p = new Uint8ClampedArray(N * N * 4), put = (x, y, c, a) => p.set([...c, Math.round(a * 255)], (y * N + x) * 4);
        for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
            const d = inside(x, y), i = y * N + x;
            if (d >= 0) {
                // Rock. It is lit where it breaks off below and right of the hole, stained close to it, and dark in the cracks.
                const from = inside(x - 1, y - 1) < 0 || inside(x, y - 1) < 0, to = inside(x + 1, y + 1) < 0 || inside(x, y + 1) < 0, c = id === 'eclipse' && streamer(x, y, list[0], t, variant);
                if (c) put(x, y, c[0], c[1]);
                else if (cracks.has(i)) put(x, y, tone(m, 0), 0.45 + 0.35 * cracks.get(i));
                else if (cracks.has(i - N) || cracks.has(i - 1)) put(x, y, [255, 250, 235], 0.16);
                // Vessels are as light as deepslate: only the dark round them shows them to somebody who can't tell red from gray.
                else if (id === 'bloodiron' && d < 1.2) put(x, y, tone(m, 0), 0.72);
                else if (from && d < 1.3) put(x, y, [255, 250, 235], 0.3);
                else if (to && d < 1.3) put(x, y, [0, 0, 0], 0.22);
                // Not up to the edge of the block, or one would see where it ends.
                else if (d < 3.4 && Math.min(x, y, 15 - x, 15 - y) > 1 && stain(x, y) + rough(x, y) * 0.5 > 0.45 + d * 0.13) put(x, y, tone(m, 1.6, id === 'skyiron'), 0.42 - d * 0.07);
                continue;
            }
            // The upper left wall of the hole throws its shadow on the metal.
            const deep = inside(x - 1, y - 1) >= 0 || inside(x, y - 1) >= 0 ? -1.9 : inside(x - 2, y - 2) >= 0 ? -0.8 : 0, lip = inside(x + 1, y) >= 0 || inside(x, y + 1) >= 0 ? 0.7 : 0;
            put(x, y, metal(id, f, x, y, d, deep + lip, list, t), 1);
        }
        all.push(p);
    }
    return out(all, ticks);
}
/** The metal inside the hole. Most of them are simply their own face; three have a shape of their own there. */
function metal(id, f, x, y, d, bias, list, t) {
    const m = metals[id], ball = ([a, b, w, h]) => [(x + 0.5 - a) / w, (y + 0.5 - b) / h];
    if (id === 'tin') {
        // A tooth in each hole, blunt, with a hollow in its crown.
        const [u, v] = list.map(ball).reduce((p, q) => (Math.hypot(...p) < Math.hypot(...q) ? p : q)), l = -(u * 0.6 + v * 0.8);
        return d > -0.55 ? tone(m, 1 + l) : tone(m, 4.8 + l * 1.9 - (Math.hypot(u, v + 0.1) < 0.28 ? 1.5 : 0));
    }
    // It fills its hole, so nothing throws a shadow on it.
    if (id === 'bloodiron') return shade(id, f, x, y, t, 0.7);
    if (id === 'eclipse') {
        const [u, v] = ball(list[0]), l = -(u * 0.7 + v * 0.8);
        // A black ball. What lies behind it reaches round its edge, brightest at a place that wanders.
        if (d > -0.95) return tone(m, 0.6 + 2.4 * (0.5 + 0.5 * Math.cos(Math.atan2(v, u) - t * 6.283)) ** 1.6, true);
        return tone(m, 0.9 + l * 1.5 + (Math.hypot(u + 0.35, v + 0.4) < 0.24 ? 2.4 : 0));
    }
    return shade(id, f, x, y, t, bias + (id === 'silver' ? 0.8 : id === 'cobalt' ? 1.3 : 0));
}
/** A thread of the corona over the rock: they stand at uneven distances, and grow and shrink out of step. */
function streamer(x, y, [a, b, w, h], t, variant) {
    const u = x + 0.5 - a, v = y + 0.5 - b, q = Math.atan2(v, u), d = Math.hypot(u / w, v / h) * w - w;
    for (const [at, l, phase] of [[0.5, 3, 0.1], [1.5, 2, 0.5], [2.2, 4.4, 0.8], [3.3, 2.4, 0.3], [4.1, 5, 0.6], [5.2, 3.4, 0]]) {
        const here = at + variant * 1.3 + d * 0.09, off = Math.abs(Math.atan2(Math.sin(q - here), Math.cos(q - here))) * (d + w), reach = l * (0.62 + 0.38 * Math.sin((t + phase) * 6.283));
        if (off < 0.62 && d < reach) return [tone(metals.eclipse, 2.7 - (d / reach) * 1.6, true), 0.95 - 0.6 * (d / reach)];
    }
    return null;
}
/** The rocks each lies in: name of its block and the game's textures for the side and the ends. */
const rock = { stone: ['', 'stone'], deepslate: ['deepslate_', 'deepslate', 'deepslate_top'], end_stone: ['end_stone_', 'end_stone'], netherrack: ['nether_', 'netherrack'], blackstone: ['blackstone_', 'blackstone', 'blackstone_top'], crater_rock: ['', 'crater_rock'] };
export const homes = Object.entries({ tin: ['stone', 'deepslate'], silver: ['stone', 'deepslate'], cobalt: ['stone'], bloodiron: ['deepslate'], riftsteel: ['end_stone'], skyiron: ['crater_rock'], eclipse: ['netherrack', 'blackstone'] })
    .flatMap(([id, list]) => list.map((r) => { const [before, side, end = side] = rock[r], at = r === 'crater_rock' ? 'slop_metals' : 'minecraft'; return { id, name: `${before}${id}_ore`, side: `${at}:block/${side}`, end: `${at}:block/${end}` }; }));
