// Pictures of 16 by 16 of the bare metal: how light each pixel is follows from what it is, an edge that stands up, a wall
// away from the light, a floor. The same face shows in the block and in the ore, so a metal looks alike in both.
import { encode } from '../../../weapons/art/canvas.mjs';
import { matter, seeded, tone } from './matter.mjs';

export const N = 16;
const near = (d) => (((d + 24) % 16) + 16) % 16 - 8;
/** Value noise that repeats after 16. */
export const noise = (r, cell = 4) => {
    const n = N / cell, g = [...Array(n * n)].map(() => r()), at = (i, j) => g[(((j % n) + n) % n) * n + (((i % n) + n) % n)], s = (t) => t * t * (3 - 2 * t);
    return (x, y) => { const u = x / cell, v = y / cell, i = Math.floor(u), j = Math.floor(v), a = s(u - i), b = s(v - j); return (at(i, j) * (1 - a) + at(i + 1, j) * a) * (1 - b) + (at(i, j + 1) * (1 - a) + at(i + 1, j + 1) * a) * b; };
};

/** By how many steps a pixel is lighter than the metal at rest: { v, odd, set, light }. t: 0 to 1, for what moves. */
export const face = {
    grown(r, full) {
        // Hollow cubes that grew through each other. Each goes down in steps towards a corner of its own, so none is a target.
        const p = () => r() * N, cubes = full ? [[13.5, 14, 3, 0, 1], [14, 3.5, 3.5, 1, 0], [6.5, 6.5, 6, 1, 1], [11, 11, 3, 0, 0], [2.5, 14, 2, 1, 1]] : [[p(), p(), 3, 1, 1], [p(), p(), 3.5, 0, 1], [p(), p(), 4.5, 1, 0]];
        const map = [...Array(N * N)].map(() => ({ v: -1.8 }));
        cubes.forEach(([a, b, s, u, v], n) => {
            let x0 = Math.round(a - s), y0 = Math.round(b - s), x1 = Math.round(a + s) - 1, y1 = Math.round(b + s) - 1;
            for (let lv = 0; x1 - x0 > 0 && y1 - y0 > 0; lv++) {
                for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
                    const up = y === y0 || x === x0, low = y === y1 || x === x1;
                    // The outermost edge stands up and is lit from outside, every wall below it from inside.
                    map[((y + 32) % N) * N + ((x + 32) % N)] = { v: lv === 0 ? (up ? 2.6 : low ? 0.7 : 0) : (up ? -2.1 : low ? 1.5 - lv * 0.3 : -0.4 - lv * 0.5), odd: lv === 1 && n % 2 === 0 && !up && !low };
                }
                if (lv) { x0++; x1--; y0++; y1--; } else { x0 += 1 + u; x1 -= 2 - u; y0 += 1 + v; y1 -= 2 - v; }
            }
        });
        return (x, y) => map[y * N + x];
    },
    struck(r, full) {
        const p = () => r() * N, dents = full ? [[5.6, 6, 5.6], [12.8, 12.6, 3.8], [13, 3.4, 2.4], [3.4, 14.4, 2.2]] : [[p(), p(), 4.4], [p(), p(), 3.2], [p(), p(), 2]], n = noise(r, 8);
        return (x, y) => {
            for (const [a, b, R] of dents) {
                const dx = near(x + 0.5 - a), dy = near(y + 0.5 - b), d = Math.hypot(dx, dy * 1.1) / R;
                if (d > 1) continue;
                const side = (dx + dy * 1.2) / (d * R * 1.5 + 0.01);
                // The rim, the wall in steps, and a floor that the blow polished.
                return { v: d > 0.82 ? side * 2.4 + 0.3 : d < 0.3 ? 1.6 : side * 1.5 - 0.6 + (Math.floor(d * R + 0.5) % 2 ? 0.4 : -0.4) };
            }
            return { v: (n(x, y) - 0.5) * 1.2 - ((x * 5 + y * 3) % 7 === 0 ? 0.5 : 0) };
        };
    },
    lattice(r) {
        // Long blades in two directions and a few in a third, one laid over the other, each with a bright and a dark side.
        const map = [...Array(N * N)].map(() => -0.2), dirs = [[1, 0.5], [0.5, -1], [1, -0.5]];
        for (let i = 0; i < 9; i++) {
            const [a, b] = dirs[[0, 1, 0, 2, 0, 1, 0, 1, 0][i]], l = 8 + r() * 7, x0 = r() * N, y0 = (i * 5 + r() * 3) % N, broad = 2 + (i % 2), steep = Math.abs(b) > Math.abs(a);
            for (let t = 0; t < l; t++) for (let q = 0; q <= broad; q++) {
                const x = Math.floor(x0 + a * t + (steep ? q : 0)), y = Math.floor(y0 + b * t + (steep ? 0 : q));
                map[((y + 64) % N) * N + ((x + 64) % N)] = q === 0 ? 2.4 : q === broad ? -2.2 : 0.5 + (i % 3) * 0.4;
            }
        }
        return (x, y) => ({ v: map[y * N + x] });
    },
    drop(r) {
        // What ran and set: long swells that lean, each with one hard shine.
        const n = noise(r, 8), at = (x, y) => (((x + y * 2 + 2.4 * Math.sin((y / 8) * Math.PI)) % 16) + 16) % 16;
        return (x, y) => { const q = at(x, y); return { v: 1.5 * Math.cos(((q - 3.6) / 16) * 2 * Math.PI) + (q > 3.2 && q < 4.6 ? (n(x, y) > 0.4 ? 2 : 0.8) : q > 13 ? 0.7 : 0) }; };
    },
    husk(r, full) {
        // The crust burst along one line that runs on into the next block, gaping here and closed there.
        const n = noise(r, 4), m = noise(r, 8), w = 2 * Math.PI / N, line = (x) => 8 + 2.2 * Math.sin(x * w) + 0.7 * Math.sin(x * w * 3 + 1), gape = (x) => 1.3 + 1.5 * Math.sin(x * w * 2 + 2), big = (a) => (a + N) % N;
        return (x, y) => {
            const off = near(y + 0.5 - line(x)), g = full ? gape(x) : -9, o = g - Math.abs(off);
            if (o > 0.6) return { set: 0.5 + ((x + y) % 2) * 0.3, odd: true };
            if (o > 0) return { set: off > 0 ? 6 : 1.2 };
            return { v: (full && o > -1.6 && off < 0 ? -1.3 : 0.4) + (n(big(x + 1), big(y + 1)) - n(big(x - 1), big(y - 1))) * 2.4 + (m(x, y) - 0.5) * 1.4 };
        };
    },
    corona(r) {
        const pts = [...Array(6)].map(() => [r() * N, r() * N, r() * 1.8 - 0.8, r()]);
        return (x, y, t = 0) => {
            const [[da, a], [db, b]] = pts.map((p) => [Math.hypot(near(x + 0.5 - p[0]), near(y + 0.5 - p[1])), p]).sort((p, q) => p[0] - q[0]);
            if (db - da > 0.9) return { v: a[2] + (near(x + 0.5 - a[0]) + near(y + 0.5 - a[1])) * -0.09 };
            // In some of the seams there is light, and it wanders.
            const k = 0.5 + 0.5 * Math.sin((t + a[3] + (x + y) / 32) * 2 * Math.PI);
            return (a[3] + b[3]) % 1 < 0.45 ? { set: k > 0.72 ? 3 : k > 0.35 ? 2 : 1, odd: true, light: 1 } : { v: -1.8 };
        };
    },
};
const level = { grown: 3.2, struck: 3, lattice: 3.1, drop: 2.3, husk: 4, corona: 2.1 };
const calm = { grown: 0.72, lattice: 0.4, drop: 0.85 };
/** RGB of one pixel of a metal's face. */
export function shade(id, f, x, y, t = 0, bias = 0) {
    const q = f(x, y, t);
    return tone(matter[id], q.set ?? level[id] + q.v * (calm[id] ?? 1) + bias, q.odd);
}
export const out = (frames) => ({ frames, png: () => { const o = new Uint8ClampedArray(N * N * 4 * frames.length); frames.forEach((p, i) => o.set(p, i * N * N * 4)); return encode(N, N * frames.length, o); } });

/** The block: the metal alone. */
export function block(id) {
    const moves = id === 'corona' ? 12 : 1, f = face[id](seeded(3, id.length, id.charCodeAt(0)), true), frames = [];
    for (let k = 0; k < moves; k++) {
        const p = new Uint8ClampedArray(N * N * 4);
        for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) p.set([...shade(id, f, x, y, k / moves, (x === 0 || y === 0 ? 0.5 : 0) - (x === N - 1 || y === N - 1 ? 0.8 : 0)), 255], (y * N + x) * 4);
        frames.push(p);
    }
    return out(frames);
}
