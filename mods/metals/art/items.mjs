// What lies in the hand: what was mined, the bar, a nugget, and what goes into the furnace for an alloy. A bar is what a smith
// gets when he lets each metal be what it is, so none is the bar of another in a new color.
import { metals } from './metals.mjs';
import { seeded, tone } from './matter.mjs';
import { face, moves, N, noise, out, picture, seeds } from './relief.mjs';

/** How far a point is from a line, how far along it, and on which side. */
export const seg = (x, y, [ax, ay], [bx, by]) => { const dx = bx - ax, dy = by - ay, t = Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy))); return [Math.hypot(x - ax - t * dx, y - ay - t * dy), t, ((x - ax) * dy - (y - ay) * dx) / Math.hypot(dx, dy)]; };
/** Round things in a heap, each [x, y, radius], the first in front. light(u, v, i) gives what it is like from -1 to 1. */
const heap = (balls, light) => (x, y) => { for (const [i, [a, b, w, h = w]] of balls.entries()) { const u = (x - a) / w, v = (y - b) / h, d = Math.hypot(u, v); if (d < 1) return light(u, v, i, d); if (d < 1 + 0.75 / w) return [0.4]; } return null; };
/** Long things, each [from, to, half width], the first in front, lit from the upper left. */
const sheaf = (rods, tip = 0.08) => (x, y) => {
    for (const [a, b, w] of rods) { const [d, t, s] = seg(x, y, a, b); if (d < w && t > 0 && t < 1) return t > 1 - tip || t < tip ? [6] : [s > w * 0.3 ? 5.2 : s > -w * 0.35 ? 3.6 : 1.8]; if (d < w + 0.6 && t > 0 && t < 1) return [0.6]; }
    return null;
};
/** A lump, uneven round its edge, with what the metal's own face shows on it. */
const lump = (id, more = () => null) => {
    const f = face[id](seeded(4, seeds[id][0], seeds[id][1]), false), n = noise(seeded(5, seeds[id][1]), 4);
    return (x, y) => {
        const u = (x - 7.8) / 6.3, v = (y - 8.4) / 5.6, d = Math.hypot(u, v) + (n(Math.floor(x), Math.floor(y)) - 0.5) * 0.36;
        if (d > 1) return more(x, y, d);
        const q = f(Math.floor(x), Math.floor(y), 0);
        return more(x, y, d) ?? (q.set !== undefined ? [q.set, q.odd] : [3.3 + q.v * 0.6 - (u * 0.7 + v * 0.9) * 1.7, q.odd]);
    };
};

/** A cube of Riftsteel, seen a little from above and from the right: [x, y, how wide, how deep], and how far it is hollow. */
const cube = (x, y, a, b, s, d, deep) => {
    const u = x - a, v = y - b;
    if (u >= 0 && u < s && v >= 0 && v < s) {
        const e = Math.min(u, v), g = Math.min(s - 1 - Math.floor(u), s - 1 - Math.floor(v)), q = Math.min(Math.floor(u), Math.floor(v), g);
        if (q === 0) return [e < 1 ? 5.6 : 3.6];
        if (q === 1) return [e < 2 ? 1 : 4.6];
        if (q === 2 && deep) return [e < 3 ? 0.6 : 3.2];
        return [deep ? 1.4 : 2.4, deep];
    }
    if (v < 0 && v >= -d && u >= -v * 1 && u < s - v) return [v < -d + 1 ? 6 : 4.6];
    if (u >= s && u < s + d && v >= -(u - s) - 1 && v < s - (u - s) - 1) return [u > s + d - 1 ? 1.4 : 2.2];
    return null;
};

// For each a function of the pixel's middle: nothing, or [step] or [step, odd].
const bars = {
    /** Poured into the sand: low, soft at its edges, sunk where it cooled last. */
    tin() {
        return (x, y) => {
            const u = (x - 8 + (y - 8.4) * 0.5) / 6.6, v = (y - 8) / 3.7, e = Math.abs(u) ** 4 + Math.abs(v) ** 4;
            if (e < 1) { const a = (x - 8.2 + (y - 7.6) * 0.5) / 4.6, b = (y - 7.6) / 1.9, d = Math.hypot(a, b); return [d < 1 ? 3.6 + (a * 0.6 + b) * 1.5 : 4.9 - v * 1.1 - Math.max(0, u) * 0.7]; }
            const w = (y - 10) / 3.4; return Math.abs((x - 7) / 6.4) ** 4 + Math.abs(w) ** 4 < 1 && y > 9 ? [2 - w * 0.6 - (x > 11 ? 0.7 : 0)] : null;
        };
    },
    /** Drawn in at the waist, so that a man can carry it on his shoulder. */
    bronze() {
        return (x, y) => {
            const X = x + (y - 8) * 0.35, t = (X - 8) / 6.8, half = 1.7 + 2.4 * t * t, v = (y - 7.4) / half;
            if (Math.abs(t) > 1) return null;
            if (Math.abs(v) < 1) return [Math.abs(v) > 0.72 || Math.abs(t) > 0.9 ? (v + t < 0 ? 5.8 : 2.8) : 4 - v * 0.7 - t * 0.6 + ((Math.floor(x) * 5 + Math.floor(y) * 3) % 7 === 0 ? -0.9 : 0)];
            return v > 0 && y - 7.4 < half + 2 ? (Math.floor(x) % 6 === 2 ? [0.6, true] : [1.6 - t * 0.5]) : null;
        };
    },
    /** Three strands, plaited while they were soft. */
    silver() {
        return (x, y) => {
            const t = (x - y + 11) / 22, c = (x + y - 16) * 0.7071, at = t * Math.PI * 4.2;
            if (t < 0.02 || t > 0.98) return null;
            const one = [0, 1, 2].map((i) => [Math.cos(at + (i * 2 * Math.PI) / 3), (c - 1.9 * Math.sin(at + (i * 2 * Math.PI) / 3)) / 1.65]).filter(([, d]) => Math.abs(d) < 1).sort((a, b) => b[0] - a[0]);
            return one.length ? [4.3 - one[0][1] * 2.1 + one[0][0] * 0.7 - (Math.abs(one[0][1]) > 0.75 && one.length > 1 ? 1.4 : 0)] : null;
        };
    },
    /** Long and flat, drawn out under the hammer. One sees at its end how often it was folded. */
    steel() {
        return (x, y) => {
            const u = x + y * 0.55, top = y - (12.2 - x * 0.62);
            if (u < 5.4 || u > 18.6 || top < -3.2 || top > 4) return null;
            if (u < 7) return Math.abs(top) < 4 ? [[4.6, 1.4][Math.floor(top + 4) % 2]] : null;
            return top < 0 ? [top < -2.3 ? 6 : 4.4 + 0.5 * Math.sin(u * 1.1 + top)] : top < 2.6 ? [[3, 1.8, 2.6][Math.floor(top)]] : null;
        };
    },
    /** Slivers, sintered at a slant: its ends are as they broke. */
    cobalt() {
        return (x, y) => {
            const s = x + (y - 8) * 0.5, i = Math.floor(s / 2.2), q = s - i * 2.2, up = [6, 4.4, 5.2, 3.6, 4.6, 3.2, 5.4][i] ?? 99, low = [11.6, 13, 12, 13.6, 12.4, 13.2, 11][i] ?? 0;
            if (i < 0 || i > 6 || y < up || y > low) return null;
            return [(y < up + 1 ? 6 : q < 0.9 ? 4.9 : q < 1.6 ? 3.4 : 1.5) - (y > low - 1.6 ? 1.2 : 0)];
        };
    },
    /** Leaves, one on the other, not in step. */
    wraithsteel() {
        return (x, y) => {
            for (const [i, dx] of [[0, 0], [1, 1.5], [2, 0.3], [3, 2.1]]) {
                const Y = y - 4.6 - i * 2.1, u = x - 1.6 - dx - (3.6 - Y) * 1.1;
                if (Y > 0 && Y < 3.6 && u > 0 && u < 9.4) return Y < 1 && i === 0 ? [6] : u > 8.4 || Y > 2.7 ? [i % 2 ? 2.8 : 2, true] : [(i ? 3.4 : 4.7) - Y * 0.4 + (u < 1 ? 0.8 : 0)];
                if (Y >= 3.6 && Y < 4.2 && u > 0 && u < 9.4) return [0.6];
            }
            return null;
        };
    },
    /** It won't lie straight: a knot of vessels that were forced together. */
    bloodiron() {
        const runs = [[[1.6, 12.4], [5, 10.4], [7.6, 12], [11, 9]], [[2.6, 9], [5.6, 6.6], [9, 8.4], [13.8, 6.4]], [[4.6, 13.4], [8.6, 9.6], [10, 5.4], [14, 3.2]], [[3, 6.4], [6.4, 9.4], [11.4, 11.6], [13.6, 10]]];
        return (x, y) => {
            for (const [n, run] of runs.entries()) for (let i = 1; i < run.length; i++) { const [d, t, s] = seg(x, y, run[i - 1], run[i]); if (d < 1.55) return i === run.length - 1 && t > 0.96 ? [1, true] : [3.7 + s * 1.5 - n * 0.25]; if (d < 2.1 && n < 3) return [0.6]; }
            return null;
        };
    },
    /** Pulled apart along its length, and stapled. */
    wrathsteel() {
        return (x, y) => {
            const c = y - (11.6 - x * 0.46), at = Math.floor(x), tear = [0.4, 0.9, 0.2, -0.5, -0.1, 0.7, 1.1, 0.3, -0.6, -0.3, 0.5, 0.9, 0.1, -0.4, 0.2, 0.6][at] ?? 0, off = c - tear, wide = 0.6 + 0.9 * Math.sin((x / 16) * Math.PI);
            for (const s of [4, 8, 12]) if (at === s && Math.abs(c) < 4.4) return [Math.abs(c) > 3.5 ? 5 : 6];
            if (x < 1.4 || x > 14.6 || c < -4.2 - (at % 5 === 2 ? 0.7 : 0) || c > 4 + (at % 4 === 1 ? 0.6 : 0)) return null;
            if (Math.abs(off) < wide) return [off < -wide + 0.8 ? 0 : 1.7, true];
            if ([5, 9, 13].includes(at)) return [0.8];
            return [off < 0 ? (c < -3.2 ? 4.8 : 3.2 + ((at * 5 + Math.floor(y)) % 4) * 0.3) : off < wide + 1 ? 4.6 : 2 + ((at * 3 + Math.floor(y)) % 4) * 0.25];
        };
    },
    riftsteel() {
        return (x, y) => cube(x, y, 1, 6, 8, 3, true) ?? cube(x, y, 9, 9, 5, 1, false) ?? cube(x, y, 8, 4, 3, 2, false);
    },
    skyiron() {
        // Three long crystals, each with a lit side and a dark one, none ending where the next does.
        const rods = [[[5, 14], [13.6, 9], 1.9], [[1.8, 11.6], [14.4, 4.6], 2.1], [[4.4, 6.6], [11.2, 2.6], 1.6]];
        return (x, y) => {
            for (const [a, b, w] of rods) { const [d, t, s] = seg(x, y, a, b); if (d < w && t > 0 && t < 1) return t < 0.08 ? [6] : [s > w * 0.3 ? 5.2 : s > -w * 0.35 ? 3.6 : 1.8]; if (d < w + 0.6 && t > 0 && t < 1) return [0.6]; }
            return null;
        };
    },
    eclipse(t) {
        const thread = [[[11.4, 5], [13.6, 2.4], 0.1], [[8, 5.6], [8.8, 1.4], 0.5], [[12.6, 8], [15.4, 6.6], 0.8], [[5, 8], [3, 4.4], 0.3]];
        return (x, y) => {
            const [d, q, s] = seg(x, y, [2, 12.6], [14, 5]), w = q < 0.36 ? 0.5 + q * 8.6 : 0.3 + (1 - q) * 5.1;
            if (d < w && q > 0 && q < 1) { const e = d / w; return e > 0.72 && s > 0 ? [1 + 2 * (0.5 + 0.5 * Math.sin((t - q) * 6.283)), true] : [s < 0 ? (q > 0.36 ? 1.7 : 0.8) : q > 0.36 ? 3.9 : 2.7]; }
            for (const [a, b, p] of thread) { const [f, g] = seg(x, y, a, b); if (f < 0.55 && g < 0.55 + 0.45 * Math.sin((t + p) * 6.283)) return [2.8 - g * 2.2, true]; }
            return null;
        };
    },
};
const raws = {
    /** Teeth, roots and all. */
    tin: () => heap([[5, 10, 3, 3.4], [10.6, 11, 2.8, 2.6], [9, 6, 2.7, 3], [13, 7.2, 1.9, 2.3], [4.2, 5, 2, 2.1]], (u, v, i, d) => [Math.hypot(u, v + 0.15) < 0.27 ? 2.6 : 4 - (u * 0.6 + v) * 1.7]),
    /** A tuft of it. */
    silver: () => {
        const n = noise(seeded(6, 2), 4);
        return (x, y) => { const u = (x - 7.8) / 6.2, v = (y - 8.6) / 5.6, a = Math.atan2(v, u), d = Math.hypot(u, v), loose = [1.1, 0.86, 0.94, 0.84, 1.2, 0.9, 0.86, 1.05, 0.88, 0.92, 1.16][Math.floor((a + 3.1416) * 1.75) % 11]; if (d > loose) return null; const q = Math.sin((x * 0.5 + y * 0.9 + n(x, y) * 7 + n(y, x) * 4) * 1.5); return [3.3 + q * 1.6 - (u * 0.5 + v * 0.9) * 1.1]; };
    },
    cobalt: () => sheaf([[[4, 13], [9.4, 2], 1.4], [[7.6, 14], [13, 5], 1.5], [[1.8, 11], [5, 4.4], 1.2], [[10.6, 13.6], [14.4, 8], 1.1]]),
    bloodiron: () => {
        const ends = [[[9, 7], [12.6, 1.8]], [[11, 10], [15.2, 8.2]], [[6, 11], [3.4, 15]]];
        return lump('bloodiron', (x, y, d) => { for (const [a, b] of ends) { const [e, t, s] = seg(x, y, a, b); if (e < 1.35 && (d > 1 || t > 0.3)) return t > 0.88 ? [1, true] : [3.8 + s * 1.5]; } return null; });
    },
    riftsteel: () => (x, y) => cube(x, y, 1, 8, 6, 2, true) ?? cube(x, y, 8, 9, 5, 2, false) ?? cube(x, y, 5, 4, 5, 2, true) ?? cube(x, y, 2, 6, 3, 1, false),
    /** Burnt outside. Where it broke one sees the blades. */
    skyiron: () => lump('skyiron', (x, y, d) => { const open = (x - 10) * 0.8 + (y - 6) * -0.4; return d <= 1 && (open < -2.6 || d > 0.9) ? [1.6 - (y - 8) * 0.14 + ((Math.floor(x) * 5 + Math.floor(y) * 7) % 5 === 0 ? 1.1 : 0), true] : null; }),
    eclipse: (t) => { const thread = bars.eclipse(t), ball = (x, y) => { const u = (x - 7.4) / 4.6, v = (y - 9) / 4.6, d = Math.hypot(u, v) + 0.12 * Math.sin(Math.atan2(v, u) * 2 + 1); return d > 1 ? null : d > 0.8 ? [0.8 + 2.2 * (0.5 + 0.5 * Math.cos(Math.atan2(v, u) - t * 6.283)), true] : [1.2 - (u + v) * 1.6 + (Math.hypot(u + 0.3, v + 0.35) < 0.2 ? 2 : 0)]; }; return (x, y) => { const q = thread(x, y); return ball(x, y) ?? (q?.[1] && y < 8 ? q : null); }; },
};
/** Of a bar only a corner: smaller, and turned another way. */
const small = (f) => (x, y) => { const u = (x - 8) * 1.75, v = (y - 8.4) * 1.75; return f(8 + u, 8.4 + v); };

function draw(id, shape) {
    const [count, ticks] = id === 'eclipse' ? moves[id] : [1], frames = [], m = metals[id];
    for (let k = 0; k < count; k++) {
        const f = shape(k / count), px = [...Array(N * N)].map((_, i) => f((i % N) + 0.5, Math.floor(i / N) + 0.5)), solid = (x, y) => x >= 0 && y >= 0 && x < N && y < N && px[y * N + x] && !(id === 'eclipse' && px[y * N + x][1]);
        frames.push(picture((x, y) => { const q = px[y * N + x]; return q ? tone(m, q[0], q[1]) : solid(x - 1, y) || solid(x + 1, y) || solid(x, y - 1) || solid(x, y + 1) ? tone(m, 0) : null; }));
    }
    return out(frames, ticks);
}
export const ingot = (id) => draw(id, bars[id]);
export const nugget = (id) => draw(id, (t) => small(bars[id](t)));
export const raw = (id) => draw(id, raws[id]);
export const mined = Object.keys(raws), cast = Object.keys(bars);

/** Filings of two things, heaped up before they go into the furnace. */
export function blend([a, much], [b]) {
    const r = seeded(much * 10, 3), n = [...Array(N * N)].map(() => r());
    return out([picture((x, y) => {
        const top = 13.6 - 8.6 * Math.exp(-(((x - 7.6) / 4.4) ** 2)) + (n[x] - 0.5) * 1.6, low = 13.4 - Math.abs(x - 7.5) * 0.12, scattered = y > 11 && y < 15 && x > 0 && x < 15 && n[y * N + x] < 0.1;
        if (!scattered && (y < top || y > low)) return y >= top - 1 && y <= low + 1 && x > 1 && x < 14 ? tone(metals[a], 0.3) : null;
        const k = n[(y * N + x * 7) % 256], m = metals[k < much ? a : b];
        return tone(m, 3.2 + (y - top < 1.4 ? 1.6 : 0) - (x - 7.6) * 0.18 + (n[(x * 13 + y * 5) % 256] - 0.5) * 2.6);
    })]);
}
