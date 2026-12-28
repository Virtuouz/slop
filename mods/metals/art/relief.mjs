// Pictures of 16 by 16 of the bare metal: how light each pixel is follows from what it is, an edge that stands up, a wall
// away from the light, a floor. The same face shows in the block and in the ore, so a metal looks alike in both.
import { encode } from '../../weapons/art/canvas.mjs';
import { metals } from './metals.mjs';
import { seeded, tone } from './matter.mjs';

export const N = 16;
const TAU = 2 * Math.PI;
export const near = (d) => (((d + 24) % 16) + 16) % 16 - 8;
/** Value noise that repeats after 16. */
export const noise = (r, cell = 4) => {
    const n = N / cell, g = [...Array(n * n)].map(() => r()), at = (i, j) => g[(((j % n) + n) % n) * n + (((i % n) + n) % n)], s = (t) => t * t * (3 - 2 * t);
    return (x, y) => { const u = x / cell, v = y / cell, i = Math.floor(u), j = Math.floor(v), a = s(u - i), b = s(v - j); return (at(i, j) * (1 - a) + at(i + 1, j) * a) * (1 - b) + (at(i, j + 1) * (1 - a) + at(i + 1, j + 1) * a) * b; };
};
/** The two nearest of some points to a pixel, over the edge of the picture too: [distance, point]. */
const nearest = (pts, x, y, flat = 1) => pts.map((p) => [Math.hypot(near(x + 0.5 - p[0]), near(y + 0.5 - p[1]) * flat), p]).sort((p, q) => p[0] - q[0]);
/** Long pieces laid one over the other: [x, y, length, how broad], all along one of the directions. */
function laid(r, count, dirs, [short, long], broad, [up, low], rest) {
    const map = [...Array(N * N)].map(() => rest);
    for (let i = 0; i < count; i++) {
        const [a, b] = dirs[i % dirs.length], l = short + r() * (long - short), x0 = r() * N, y0 = (i * 5 + r() * 3) % N, w = broad + (i % 2), steep = Math.abs(b) > Math.abs(a);
        for (let t = 0; t < l; t++) for (let q = 0; q <= w; q++) {
            const x = Math.floor(x0 + a * t + (steep ? q : 0)), y = Math.floor(y0 + b * t + (steep ? 0 : q));
            map[((y + 64) % N) * N + ((x + 64) % N)] = q === 0 ? up : q === w ? low : 0.5 + (i % 3) * 0.4;
        }
    }
    return map;
}

/** Vessels through the block. All variants enter and leave at the same places, so that they run on from block to block. */
const vessels = [
    [[[0, 6], [3, 6], [6, 9], [10, 8], [12, 6], [16, 6]], [[7, 0], [7, 2], [10, 4], [12, 6]], [[6, 9], [5, 12], [7, 14], [7, 16]]],
    [[[0, 6], [2, 6], [5, 4], [8, 6], [11, 9], [14, 7], [16, 6]], [[7, 0], [8, 3], [8, 6]], [[11, 9], [10, 12], [7, 14], [7, 16]], [[5, 4], [3, 9], [4, 12]]],
    [[[0, 6], [3, 8], [6, 11], [9, 10], [12, 7], [16, 6]], [[7, 0], [6, 3], [3, 5], [3, 8]], [[6, 11], [7, 13], [7, 16]], [[12, 7], [13, 11], [12, 13]]],
];
/** Where a pixel is on them: how far off, which side is the lit one, and how far along. */
export function vessel(variant, x, y) {
    let best = [99, 0, 0];
    vessels[variant].forEach((run, n) => {
        let gone = 0;
        for (let i = 1; i < run.length; i++) {
            const [[ax, ay], [bx, by]] = [run[i - 1], run[i]], dx = bx - ax, dy = by - ay, l = Math.hypot(dx, dy), t = Math.max(0, Math.min(1, ((x + 0.5 - ax) * dx + (y + 0.5 - ay) * dy) / (l * l))), u = x + 0.5 - ax - dx * t, v = y + 0.5 - ay - dy * t, d = Math.hypot(u, v) + (n > 2 ? 0.5 : 0);
            if (d < best[0]) best = [d, -(u * 0.6 + v * 0.8) / Math.max(0.6, d), gone + l * t];
            gone += l;
        }
    });
    return best;
}
/** How light a vessel is there. t: a swelling goes along it. */
const pipe = ([d, side, at], thick, t) => {
    const swell = Math.max(0, Math.cos(((at / 16) - t) * TAU) - 0.75) * 4;
    return d > thick + swell * 0.4 ? null : { v: side * 1.8 + (1 - d / thick) * 1.5 + (at % 5 < 1 ? -0.6 : 0) + swell * 0.9 };
};

/** By how many steps a pixel is lighter than the metal at rest: { v, odd, set }. t: 0 to 1, for what moves. */
export const face = {
    /** Milk teeth, side by side and worn flat. */
    tin(r) {
        const pts = [[3, 3], [8.6, 2.4], [13.6, 4.4], [2, 9], [7.4, 8], [12.4, 9.8], [4.6, 13.6], [10, 14]].map(([a, b]) => [a + r() - 0.5, b + r() - 0.5, r()]);
        return (x, y) => {
            const [[a, p], [b]] = nearest(pts, x, y), u = near(x + 0.5 - p[0]), v = near(y + 0.5 - p[1]);
            if (b - a < 0.8) return { v: -2 };
            // Each has a hollow in its crown.
            return { v: Math.hypot(u + 0.3, v) < 1 ? -0.6 : -(u * 0.35 + v * 0.45) + (p[2] - 0.5) * 0.6 + (b - a < 1.8 && u + v < 0 ? 0.6 : 0) };
        };
    },
    /** Hair, combed once and long ago. */
    silver(r) {
        const on = [...Array(8)].map(() => r());
        return (x, y) => {
            const u = x + 1.7 * Math.sin((y / N) * TAU + 0.5) + 0.6 * Math.sin((y / N) * 2 * TAU + x * 0.2), s = ((u % 16) + 16) % 16, i = Math.floor(s / 2.667), q = s - i * 2.667, k = on[i];
            return { v: q < 0.95 ? 1.6 + k * 0.7 - (((y + k * 16) % 16) > 11 ? 1.3 : 0) : q < 1.8 ? 0.1 + (k - 0.5) : -1.5 - k * 0.6 };
        };
    },
    /** Cast thick, and hammered until it lay flat. In the seams it has gone green. */
    bronze(r) {
        const pts = [...Array(9)].map((_, i) => [(i % 3) * 5.3 + 1 + r() * 3.4, Math.floor(i / 3) * 5.3 + 1 + r() * 3.4, r()]);
        return (x, y) => {
            const [[a, p], [b]] = nearest(pts, x, y, 1.1), u = near(x + 0.5 - p[0]), v = near(y + 0.5 - p[1]);
            if (b - a < 0.55 && p[2] < 0.3) return { set: 0.6, odd: true };
            return { v: b - a < 0.7 ? (u + v > 0 ? 1.3 : -0.7) : (u * 0.6 + v * 0.8) * 0.28 + (p[2] - 0.5) };
        };
    },
    /** Folded on itself, over and over. */
    steel(r) {
        const n = noise(r, 8), m = noise(r, 4);
        return (x, y) => { const q = (((y + n(x, y) * 6 + m(x, y) * 1.4) % 4) + 4) % 4; return { v: q < 1 ? 1.1 : q < 2 ? 0.2 : q < 3 ? -0.9 : -0.1 }; };
    },
    /** Slivers like sleet, all leaning one way. */
    cobalt(r) { const map = laid(r, 20, [[0.5, -1]], [6, 12], 2, [2.3, -1.9], -1); return (x, y) => ({ v: map[y * N + x] }); },
    bloodiron(r, full, variant = 0) {
        // Between the vessels lies what they fed.
        const n = noise(r, 4);
        return (x, y, t = 0) => pipe(vessel(variant, x, y), 2, t) ?? (vessel(variant, x - 1, y - 1)[0] < 2 ? { v: -2.3 } : { v: -0.9 + (n(x, y) - n(x + 1, y + 1)) * 3 });
    },
    /** Leaves beaten so thin that the next one shows at their edge. */
    wraithsteel(r) {
        const at = [0, 4, 9, 12], k = at.map(() => r() - 0.5);
        return (x, y) => {
            const u = (((y + x + 1.4 * Math.sin((x / N) * TAU)) % 16) + 16) % 16, i = at.findLastIndex((a) => a <= u), q = u - at[i], end = (at[i + 1] ?? 16) - u, lean = (((x - y + i * 7) % 16) + 16) % 16 / 16;
            return q < 1 ? { v: 2.2 - lean * 1.6 } : end <= 1 ? { v: -2.2 } : end <= 2 ? { set: 1.5 + lean, odd: true } : { v: 0.6 - q * 0.3 + k[i] - lean * 0.8 };
        };
    },
    /** Torn once through, and stapled. */
    wrathsteel(r, full) {
        const on = [...Array(64)].map(() => r()), line = (x) => 8 + 1.7 * Math.sin((x / N) * TAU + 1) + 0.8 * Math.sin((x / N) * 3 * TAU), gape = (x) => 1.5 + 0.8 * Math.sin((x / N) * 2 * TAU);
        return (x, y) => {
            const off = y + 0.5 - line(x), a = Math.abs(off) - gape(x), st = [3, 8, 13].find((s) => x === s || x === s + 1);
            if (full && st !== undefined && Math.abs(off - (st % 2 ? 0.5 : -0.4)) < 4) return { set: x === st ? (Math.abs(off) > 3 ? 6 : 5) : 2.4 };
            if (a < -0.7) return { set: 1 + (x + y) % 2, odd: true };
            if (a < 0) return { set: off > 0 ? 2.6 : 0, odd: true };
            const u = y + Math.round(Math.sin(x * 0.785) * 0.8) + 16, k = on[(u * 11 + Math.floor((x + on[u % 16] * 8) / 5) % 3 * 7) % 64];
            return { v: a < 1 ? (off > 0 ? 1.9 : -1.2) : k > 0.8 ? 1.2 : k > 0.45 ? 0.3 : k > 0.2 ? -0.4 : -1.1 };
        };
    },
    riftsteel(r, full) {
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
    /** Long blades in two directions and a few in a third, one laid over the other, each with a bright and a dark side. */
    skyiron(r) { const map = laid(r, 9, [0, 1, 0, 2, 0, 1, 0, 1].map((i) => [[1, 0.5], [0.5, -1], [1, -0.5]][i]), [8, 15], 2, [2.4, -2.2], -0.2); return (x, y) => ({ v: map[y * N + x] }); },
    eclipse(r) {
        const pts = [...Array(6)].map(() => [r() * N, r() * N, r() * 1.8 - 0.8, r()]);
        return (x, y, t = 0) => {
            const [[da, a], [db, b]] = nearest(pts, x, y);
            if (db - da > 0.9) return { v: a[2] + (near(x + 0.5 - a[0]) + near(y + 0.5 - a[1])) * -0.09 };
            // In some of the seams there is light, and it wanders.
            const k = 0.5 + 0.5 * Math.sin((t + a[3] + (x + y) / 32) * TAU);
            return (a[3] + b[3]) % 1 < 0.45 ? { set: k > 0.72 ? 3 : k > 0.35 ? 2 : 1, odd: true } : { v: -1.8 };
        };
    },
};
/** How light each is at rest, and how much of its relief shows. */
const level = { tin: 3.7, silver: 3.4, bronze: 3.2, steel: 3, cobalt: 3, bloodiron: 2.8, wraithsteel: 3.3, wrathsteel: 2.7, riftsteel: 3.2, skyiron: 3.1, eclipse: 2.1 };
const calm = { tin: 0.55, silver: 0.33, bronze: 0.8, steel: 0.95, cobalt: 0.38, bloodiron: 0.75, wraithsteel: 0.6, wrathsteel: 0.7, riftsteel: 0.72, skyiron: 0.4 };
/** What chance starts from. Another number is another picture of the same metal. */
export const seeds = { ...Object.fromEntries(Object.keys(metals).map((id) => [id, [id.length, id.charCodeAt(0), id.charCodeAt(1)]])), riftsteel: [5, 103, 114], skyiron: [7, 108, 97], eclipse: [6, 99, 111] };
/** What moves, as [frames, ticks for each]. */
export const moves = { eclipse: [12, 8], bloodiron: [16, 5] };
/** RGB of one pixel of a metal's face. */
export function shade(id, f, x, y, t = 0, bias = 0) {
    const q = f(x, y, t);
    return tone(metals[id], q.set ?? level[id] + q.v * (calm[id] ?? 1) + bias, q.odd);
}
export const out = (frames, ticks) => ({ frames, ticks, png: () => { const o = new Uint8ClampedArray(N * N * 4 * frames.length); frames.forEach((p, i) => o.set(p, i * N * N * 4)); return encode(N, N * frames.length, o); } });
const picture = (color) => { const p = new Uint8ClampedArray(N * N * 4); for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) { const c = color(x, y); if (c) p.set(c.length > 3 ? c : [...c, 255], (y * N + x) * 4); } return p; };
export { picture };

/** The block: the metal alone. */
export function block(id) {
    const [count, ticks] = moves[id] ?? [1], f = face[id](seeded(3, seeds[id][0], seeds[id][1]), true);
    return out([...Array(count)].map((_, k) => picture((x, y) => shade(id, f, x, y, k / count, (x === 0 || y === 0 ? 0.5 : 0) - (x === N - 1 || y === N - 1 ? 0.8 : 0)))), ticks);
}
/** What was mined, heaped together: lumps of it with dark between them. */
export function rubble(id) {
    const r = seeded(9, seeds[id][0], seeds[id][2]), f = face[id](seeded(2, seeds[id][0], seeds[id][1])), pts = [[2.4, 2.6], [9, 2], [14, 6], [5, 8.4], [10.6, 9.4], [2, 13.4], [8, 14.4], [14.4, 13]].map(([a, b]) => [a + r() - 0.5, b + r() - 0.5, Math.floor(r() * 16), r()]);
    return out([picture((x, y) => {
        const [[a, p], [b]] = nearest(pts, x, y), u = near(x + 0.5 - p[0]), v = near(y + 0.5 - p[1]);
        return b - a < 0.8 ? tone(metals[id], u + v > 0 ? 0 : 0.8) : shade(id, f, (x + p[2]) % N, (y + p[2] * 5) % N, 0, -(u * 0.5 + v * 0.6) * 0.45 - 0.5 + p[3] * 0.4);
    })]);
}

/** The rock of a crater: thrown up in slabs, that cracked when they came down. Our own block, as the game has none. */
export function crater() {
    const ramp = { ramp: [[20, 18, 21], [31, 29, 33], [44, 41, 46], [58, 54, 59], [73, 68, 73], [92, 86, 90]] }, r = seeded(8, 1), n = noise(r, 4), slabs = [[2, 2, 0.6, 0.3], [9, 1, -0.4, 0.5], [13, 6, 0.3, 0.6], [5, 8, 0.7, -0.1], [10, 11, 0.1, 0.7], [1, 13, -0.3, 0.6]];
    return out([picture((x, y) => {
        // Each slab leans to its own side.
        const [[a, p], [b]] = nearest(slabs, x, y, 1.25), u = near(x + 0.5 - p[0]), v = near(y + 0.5 - p[1]);
        return tone(ramp, b - a < 0.7 ? 0.4 + n(x, y) : 2.7 - (u * p[2] + v * p[3]) * 0.4 + (n(x, y) - 0.5) * 2);
    })]);
}
