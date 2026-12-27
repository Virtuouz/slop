// Bars of the second round: what a smith gets when he lets each metal be what it is. A crystal, a beaten cake, a sheaf, a
// drop, a burst shell, a splinter. None of them is the bar of another in a new color.
import { matter, seeded, tone } from './matter.mjs';
import { N, noise, out } from './relief.mjs';

const seg = (x, y, [ax, ay], [bx, by]) => { const dx = bx - ax, dy = by - ay, t = Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy))); return [Math.hypot(x - ax - t * dx, y - ay - t * dy), t, ((x - ax) * dy - (y - ay) * dx) / Math.hypot(dx, dy)]; };
// For each a function of the pixel's middle: nothing, or [step] or [step, odd].
const shapes = {
    grown() {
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
        return (x, y) => cube(x, y, 1, 6, 8, 3, true) ?? cube(x, y, 9, 9, 5, 1, false) ?? cube(x, y, 8, 4, 3, 2, false);
    },
    struck() {
        // A cake of it, flat and square, beaten until the blow stayed.
        return (x, y) => {
            const u = (x - 8 + (y - 7) * 0.5) / 6.2, v = (y - 7) / 3.1, top = Math.max(Math.abs(u), Math.abs(v)) < 1 && Math.abs(u) + Math.abs(v) < 1.72;
            if (top) {
                const a = (x - 7.6) / 4.2, b = (y - 6.8) / 2.1, e = Math.hypot(a, b);
                return [e < 0.34 ? 5.6 : e < 1 ? 2.6 + (a + b * 1.1) * 1.9 + (e > 0.66 ? 0.5 : -0.4) : y < 5 ? 5.4 : u < -0.7 ? 4.8 : 4];
            }
            // Its side: layer on layer.
            const w = (x - 8 + 1.5) / 6.2, k = Math.floor(y - 10);
            return Math.abs(w) < 1.02 - (k === 3 ? 0.12 : 0) && k >= 0 && k < 4 ? [[4.4, 1.4, 3, 1.6][k] - (w > 0.4 ? 0.6 : 0)] : null;
        };
    },
    lattice() {
        // Three long crystals, each with a lit side and a dark one, none ending where the next does.
        const rods = [[[5, 14], [13.6, 9], 1.9], [[1.8, 11.6], [14.4, 4.6], 2.1], [[4.4, 6.6], [11.2, 2.6], 1.6]];
        return (x, y) => {
            for (const [a, b, w] of rods) { const [d, t, s] = seg(x, y, a, b); if (d < w && t > 0 && t < 1) return t < 0.08 ? [6] : [s > w * 0.3 ? 5.2 : s > -w * 0.35 ? 3.6 : 1.8]; if (d < w + 0.6 && t > 0 && t < 1) return [0.6]; }
            return null;
        };
    },
    drop() {
        const pts = [[4.6, 11, 3.3], [7, 9.4, 2.3], [9.6, 7, 1.5], [11.6, 4.4, 1.1], [14, 2.6, 0.7]];
        return (x, y) => {
            let best = null;
            for (let i = 1; i < pts.length; i++) { const [d, t] = seg(x, y, pts[i - 1], pts[i]), r = pts[i - 1][2] + (pts[i][2] - pts[i - 1][2]) * t, q = d / r; if (q <= 1 && (!best || q < best[0])) best = [q, i - 1 + t]; }
            if (!best) return null;
            const [a, b, r] = pts[0], u = (x - a) / r, v = (y - b) / r, l = -(u * 0.6 + v * 0.8), head = best[1] < 0.55;
            if (Math.hypot(u + 0.34, v + 0.42) < 0.3) return [6];
            if (head) return [2.4 + l * 1.8 + (Math.hypot(u, v) > 0.72 && l < -0.3 ? 2.2 : 0)];
            return [best[1] > 3.2 ? 5 : y < pts[0][1] - (x - pts[0][0]) * 0.95 - 0.3 ? 4.4 : 1.8];
        };
    },
    husk() {
        const n = noise(seeded(4, 9), 4);
        return (x, y) => {
            // A bar with nothing in it, broken across: the two halves no longer fit.
            const tear = 8.6 - (y - 8) * 0.35 + [0.6, -0.9, 0.2, 1.2, -0.4, -1.3, 0.8, 0.1][Math.floor(y) % 8], far = x > tear, Y = y + (far ? 1 : -0.6), u = x - 8 + (Y - 8.6) * 0.45;
            if (Math.abs(u) > 6.6 || Y < 4.6 || Y > 12.4 || (Math.abs(u) > 5.9 && (Y < 5.6 || Y > 11.4))) return null;
            const gap = Math.abs(x - tear);
            if (gap < 1.3) return [gap < 0.6 ? 0 : 1.4, true];
            const burnt = gap < 2.2 ? -2.4 : gap < 3.2 ? -1.1 : 0;
            return [Math.max(0.6, (Y < 7.6 ? 5.6 : Y < 8.6 ? 4.6 : 3.4) + burnt + (n(x, y) - 0.5) * 1.1)];
        };
    },
    corona(t) {
        const thread = [[[11.4, 5], [13.6, 2.4], 0.1], [[8, 5.6], [8.8, 1.4], 0.5], [[12.6, 8], [15.4, 6.6], 0.8], [[5, 8], [3, 4.4], 0.3]];
        return (x, y) => {
            const [d, q, s] = seg(x, y, [2, 12.6], [14, 5]), w = q < 0.36 ? 0.5 + q * 8.6 : 0.3 + (1 - q) * 5.1;
            if (d < w && q > 0 && q < 1) { const e = d / w; return e > 0.72 && s > 0 ? [1 + 2 * (0.5 + 0.5 * Math.sin((t - q) * 6.283)), true] : [s < 0 ? (q > 0.36 ? 1.7 : 0.8) : q > 0.36 ? 3.9 : 2.7]; }
            for (const [a, b, p] of thread) { const [f, g] = seg(x, y, a, b); if (f < 0.55 && g < 0.55 + 0.45 * Math.sin((t + p) * 6.283)) return [2.8 - g * 2.2, true]; }
            return null;
        };
    },
};
export function ingot(id) {
    const count = id === 'corona' ? 12 : 1, frames = [];
    for (let k = 0; k < count; k++) {
        const f = shapes[id](k / count), px = [...Array(N * N)].map((_, i) => f((i % N) + 0.5, Math.floor(i / N) + 0.5)), p = new Uint8ClampedArray(N * N * 4), solid = (x, y) => x >= 0 && y >= 0 && x < N && y < N && px[y * N + x] && !(id === 'corona' && px[y * N + x][1]);
        px.forEach((q, i) => {
            const x = i % N, y = Math.floor(i / N), c = q ? tone(matter[id], q[0], q[1]) : solid(x - 1, y) || solid(x + 1, y) || solid(x, y - 1) || solid(x, y + 1) ? tone(matter[id], 0) : null;
            if (c) p.set([...c, 255], i * 4);
        });
        frames.push(p);
    }
    return out(frames);
}
