// Ores that lie in the rock, not on it. The rock is the game's own and stays below: these pictures only shade it, stain it and
// crack it, with pixels that let it through, and show the metal where the rock is open. Three of each, so that a vein doesn't
// repeat itself.
import { matter, seeded, tone } from './matter.mjs';
import { face, N, noise, out, shade } from './relief.mjs';

/** Where the rock is open, per variant: blobs [x, y, half width, half height, turn]. */
const spots = {
    grown: [[[5, 5, 3.6, 3.4, 0], [11.4, 10.8, 3, 3, 0], [12.4, 3.6, 1.6, 1.4, 0]], [[8.6, 7.4, 4.2, 3.8, 0], [3, 12.6, 1.8, 1.6, 0], [13.6, 12.8, 1.4, 1.6, 0]], [[4.4, 10.8, 3.2, 3.2, 0], [11.6, 4.6, 3, 2.6, 0], [11, 12.8, 1.6, 1.4, 0]]],
    struck: [[[6.4, 6, 4.4, 3, 0.4], [12.2, 12, 2.4, 1.8, -0.3]], [[9.4, 9.4, 4.4, 3.2, -0.5], [3.4, 3.8, 1.9, 1.5, 0.3]], [[4.6, 11, 3, 2.4, 0.2], [11.2, 5, 3.4, 2.4, 0.7]]],
    lattice: [[[7.6, 7.8, 6, 2.5, -0.5], [13, 13, 2, 1.2, -0.5]], [[5, 5, 4, 1.9, -0.5], [10.6, 11.4, 4.2, 2, -0.5]], [[9, 8.4, 5.6, 2.8, -0.5], [2.8, 13, 2, 1.1, -0.5]]],
    drop: [[[5.4, 9.4, 2.8, 2.5, 0], [12, 5, 1.9, 1.7, 0]], [[9, 6.6, 3.1, 2.7, 0], [3.4, 13, 1.7, 1.5, 0]], [[4.6, 5, 2, 1.8, 0], [11, 11, 2.8, 2.5, 0]]],
    husk: [[[7.8, 7.8, 4.8, 4.5, 0.2]], [[7, 8.6, 4.2, 4.8, -0.4]], [[8.8, 7.2, 4.9, 4.2, 0.7]]],
    corona: [[[7.8, 7.8, 3.9, 3.8, 0]], [[8.6, 7.2, 4.1, 3.7, 0.4]], [[7.2, 8.6, 3.7, 4, 0.2]]],
};
const square = { grown: 1 };

export function ore(id, variant) {
    const r = seeded(id.charCodeAt(0), id.length, variant), f = face[id](seeded(variant + 5, id.length, id.charCodeAt(1))), rough = noise(r, 4), stain = noise(r, 8), list = spots[id][variant], m = matter[id];
    // Below 0 the rock is open. What is deep inside has the lowest numbers. The edge is as uneven as the rock breaks.
    const inside = (x, y) => Math.min(...list.map(([a, b, w, h, t]) => {
        const dx = x + 0.5 - a, dy = y + 0.5 - b, u = dx * Math.cos(t) + dy * Math.sin(t), v = -dx * Math.sin(t) + dy * Math.cos(t);
        const d = square[id] ? Math.max(Math.abs(u) / w, Math.abs(v) / h) : Math.hypot(u / w, v / h);
        return (d - 1) * Math.min(w, h) + (id === 'corona' ? 0 : square[id] ? (rough(x, y) - 0.5) * 1.2 : (rough(x, y) - 0.5) * (id === 'husk' ? 3 : 2.4));
    }));
    // Cracks run away from it, and stop somewhere in the rock.
    const cracks = new Map();
    for (const [a, b, w, h] of list) for (let k = 0; k < (w > 2.5 ? 3 : 1); k++) {
        let q = r() * 6.28, x = a + Math.cos(q) * w * 0.8, y = b + Math.sin(q) * h * 0.8;
        for (let i = 0; i < 3 + r() * 5; i++) { x += Math.cos(q); y += Math.sin(q); q += (r() - 0.5) * 1.3; const u = Math.floor(x), v = Math.floor(y); if (u >= 0 && v >= 0 && u < N && v < N) cracks.set(v * N + u, 1 - i / 9); }
    }
    const count = id === 'corona' ? 12 : 1, all = [];
    for (let k = 0; k < count; k++) {
        const t = k / count, p = new Uint8ClampedArray(N * N * 4), put = (x, y, c, a) => p.set([...c, Math.round(a * 255)], (y * N + x) * 4);
        for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
            const d = inside(x, y), i = y * N + x;
            if (d >= 0) {
                // Rock. It is lit where it breaks off below and right of the hole, stained close to it, and dark in the cracks.
                const from = inside(x - 1, y - 1) < 0 || inside(x, y - 1) < 0, to = inside(x + 1, y + 1) < 0 || inside(x, y + 1) < 0, c = id === 'corona' && streamer(x, y, list[0], t, variant);
                if (c) put(x, y, c[0], c[1]);
                else if (cracks.has(i)) put(x, y, tone(m, 0), 0.45 + 0.35 * cracks.get(i));
                else if (cracks.has(i - N) || cracks.has(i - 1)) put(x, y, [255, 250, 235], 0.16);
                else if (from && d < 1.3) put(x, y, [255, 250, 235], 0.3);
                else if (to && d < 1.3) put(x, y, [0, 0, 0], 0.22);
                else if (d < 3.4 && stain(x, y) + rough(x, y) * 0.5 > 0.45 + d * 0.13) put(x, y, tone(m, id === 'husk' ? 0.6 : 1.6, id === 'lattice'), 0.42 - d * 0.07);
                continue;
            }
            // The upper left wall of the hole throws its shadow on the metal.
            const deep = inside(x - 1, y - 1) >= 0 || inside(x, y - 1) >= 0 ? -1.9 : inside(x - 2, y - 2) >= 0 ? -0.8 : 0, lip = inside(x + 1, y) >= 0 || inside(x, y + 1) >= 0 ? 0.7 : 0;
            put(x, y, metal(id, f, x, y, d, deep + lip, list, t), 1);
        }
        all.push(p);
    }
    return out(all);
}
/** The metal inside the hole. Most of them are simply their own face; three have a shape of their own there. */
function metal(id, f, x, y, d, bias, list, t) {
    const m = matter[id], ball = ([a, b, w, h]) => [(x + 0.5 - a) / w, (y + 0.5 - b) / h];
    if (id === 'drop') {
        // Each a round drop, and the rock melted where it went in.
        const [u, v] = list.map(ball).reduce((p, q) => (Math.hypot(...p) < Math.hypot(...q) ? p : q)), l = -(u * 0.7 + v * 0.8);
        return u * u + v * v > 0.8 ? tone(m, 0.3) : tone(m, 2.4 + l * 1.7 + (Math.hypot(u + 0.32, v + 0.38) < 0.3 ? 2.6 : 0) + (u > 0.35 && v > 0.2 ? 0.9 : 0));
    }
    if (id === 'struck') {
        // The rock's own weight has struck it: a dent in steps, bright on the side away from the light.
        const [u, v] = list.map(ball).reduce((p, q) => (Math.hypot(...p) < Math.hypot(...q) ? p : q)), e = Math.hypot(u, v);
        return tone(m, e > 0.75 ? 3.4 + (u + v) * -0.5 + bias * 0.5 : e < 0.26 ? 5.2 : 2.7 + (u * 0.7 + v * 0.8) * 2.8 + (Math.floor(e * 6) % 2 ? 0.4 : -0.5));
    }
    if (id === 'husk') {
        // A shell in pieces: it bulges out of the rock, and through the crack one sees that there is nothing in it.
        const [u, v] = ball(list[0]), k = list[0][4], along = u * Math.cos(k) + v * Math.sin(k), cross = -u * Math.sin(k) + v * Math.cos(k) + 0.28 * Math.sin(along * 5 + k * 9) + 0.1;
        const second = Math.abs(along - 0.25 + 0.3 * cross) < 0.13 && cross < 0, gap = 0.27 - 0.1 * Math.abs(along);
        if (Math.abs(cross) < gap || second) return tone(m, Math.abs(cross) < gap * 0.6 ? 0 : 1, true);
        if (Math.abs(cross) < gap + 0.2) return tone(m, cross > 0 ? 6 : 2);
        return tone(m, 4.1 - (u * 0.7 + v * 0.9) * 1.5 + (f(x, y).v) * 0.4 + Math.min(0, bias) * 0.5);
    }
    if (id === 'corona') {
        const [u, v] = ball(list[0]), l = -(u * 0.7 + v * 0.8);
        // A black ball. What lies behind it reaches round its edge, brightest at a place that wanders.
        if (d > -0.95) return tone(m, 0.6 + 2.4 * (0.5 + 0.5 * Math.cos(Math.atan2(v, u) - t * 6.283)) ** 1.6, true);
        return tone(m, 0.9 + l * 1.5 + (Math.hypot(u + 0.35, v + 0.4) < 0.24 ? 2.4 : 0));
    }
    return shade(id, f, x, y, 0, bias);
}
/** A thread of the corona over the rock: they stand at uneven distances, and grow and shrink out of step. */
function streamer(x, y, [a, b, w, h], t, variant) {
    const u = x + 0.5 - a, v = y + 0.5 - b, q = Math.atan2(v, u), d = Math.hypot(u / w, v / h) * w - w;
    for (const [at, l, phase] of [[0.5, 3, 0.1], [1.5, 2, 0.5], [2.2, 4.4, 0.8], [3.3, 2.4, 0.3], [4.1, 5, 0.6], [5.2, 3.4, 0]]) {
        const here = at + variant * 1.3 + d * 0.09, off = Math.abs(Math.atan2(Math.sin(q - here), Math.cos(q - here))) * (d + w), reach = l * (0.62 + 0.38 * Math.sin((t + phase) * 6.283));
        if (off < 0.62 && d < reach) return [tone(matter.corona, 2.7 - (d / reach) * 1.6, true), 0.95 - 0.6 * (d / reach)];
    }
    return null;
}
export const home = { grown: 'end_stone', struck: 'end_stone', lattice: 'crater', drop: 'crater', husk: 'netherrack', corona: 'netherrack' };
