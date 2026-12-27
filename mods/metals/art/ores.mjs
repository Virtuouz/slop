// What lies in the rock. Only that: the rock itself is the game's own block below it, so an ore sits in any stone without a seam.
// Each returns its frames, one if it doesn't move.
import { Pic } from './pic.mjs';

const still = (rows) => () => [new Pic(rows)];

/** Milk teeth: blunt, with two roots, each in its dark socket. */
const tin = still([
    '................',
    '.34.43....34.43.',
    '0344443..0344443',
    '0334432..0334432',
    '0332232..0332232',
    '.03.02....03.02.',
    '.02.01.33.02.01.',
    '..0..0344402....',
    '......03442.....',
    '.....033320..34.',
    '..34..02.20.0344',
    '.0443..0..0.0334',
    '.03343......032.',
    '.0232320....0203',
    '..02.020....0.02',
    '...0..0.......0.',
]);

/** Long gray hair, that runs in thin strands from block to block, and here and there an end hangs out. */
function silver() {
    const p = new Pic(null, { wrap: true }), k = Math.PI / 8;
    // Across the block each strand keeps its distance, and down the block it sways: [where, how far, from which row, how long].
    const strands = [[1.5, 1.4, 0.4, 0, 16], [4.4, 1.7, 0.7, 5, 12], [7.6, 1.5, 0.3, 0, 16], [10.4, 1.8, 0.9, 12, 11], [13.2, 1.3, 0.6, 0, 16]].map(([x, a, f, from, n]) => [...Array(n)].map((_, i) => [Math.round(x + a * Math.sin((from + i) * k + f)), from + i, i / n, n < 16]));
    for (const s of strands) for (const [x, y] of s) p.set(x + 1, y, '0');
    strands.forEach((s, n) => s.forEach(([x, y, t, loose]) => p.set(x, y, loose && t > 0.75 ? '2' : (y + n * 5) % 16 < 9 ? '4' : '3')));
    return [p];
}

/** Slivers, all leaning one way: one bright line, its shaded side, and the slot it lies in. */
export function sliver(p, x, y, n) {
    for (let i = 0; i < n; i++) p.set(x + (i >> 1) + 2, y - i, 'k', true).set(x + (i >> 1) - 1, y - i, 'k', true);
    for (let i = 0; i < n; i++) {
        const t = i / (n - 1), x1 = x + (i >> 1);
        p.set(x1, y - i, t > 0.45 ? '4' : '3');
        if (i > 0 && i < n - 1) p.set(x1 + 1, y - i, t > 0.6 ? '3' : '2');
    }
    return p.set(x, y + 1, 'k', true);
}
function cobalt() {
    const p = new Pic();
    for (const [x, y, n] of [[1, 8, 8], [6, 5, 5], [9, 10, 8], [4, 14, 6], [13, 6, 5], [11, 15, 5], [0, 14, 3]]) sliver(p, x, y, n);
    return [p];
}

/** Vessels that run on from block to block. What runs in them can just be seen: a brighter spot that wanders. */
const VESSELS = [
    [[0, 6], [3, 6], [5, 8], [9, 8], [11, 6], [15, 6]],
    [[5, 8], [5, 11], [7, 13], [7, 15]], [[7, 0], [7, 2], [10, 5], [11, 6]],
];
const THIN = [[[7, 2], [4, 3], [3, 1]], [[11, 6], [13, 9], [13, 12]], [[5, 11], [2, 12], [1, 14]], [[13, 9], [15, 11]], [[7, 13], [10, 13], [11, 14]]];
function along(pts) {
    const out = [];
    for (let i = 1; i < pts.length; i++) {
        const [a, b] = [pts[i - 1], pts[i]], n = Math.max(Math.abs(b[0] - a[0]), Math.abs(b[1] - a[1]));
        for (let k = i === 1 ? 0 : 1; k <= n; k++) out.push([Math.round(a[0] + ((b[0] - a[0]) * k) / n), Math.round(a[1] + ((b[1] - a[1]) * k) / n)]);
    }
    return out;
}
function bloodiron(frames = 16) {
    return [...Array(frames)].map((_, f) => {
        const p = new Pic(null, { wrap: true }), runs = VESSELS.map(along), thin = THIN.map(along);
        for (const run of [...runs, ...thin]) for (const [x, y] of run) for (const [a, b] of [[0, 1], [1, 0], [-1, 0]]) p.set(x + a, y + b, 'k');
        for (const run of thin) for (const [x, y] of run) p.set(x, y, '3');
        for (const run of runs) for (const [x, y] of run) p.set(x, y + 2, 'k', true).set(x, y + 1, '1');
        for (const run of runs) run.forEach(([x, y], i) => {
            // The lit side of the vessel, and the swelling that goes along it.
            const far = ((i - f) % frames + frames) % frames;
            p.set(x, y, far < 2 || far === frames - 1 ? '4' : (x + y) % 4 ? '4' : '3');
            if (far === 0) p.set(x, y + 1, 'v');
        });
        // Clots where they meet.
        for (const [x, y] of [[5, 8], [11, 6]]) p.lay(['.33.', '3432', '2321', '.11.'], x - 1, y - 1);
        return p;
    });
}

/** The black sun: one round hole in every block, and a thin edge of light that goes round it. */
export function sun(p, cx, cy, r, turn, { cracks = 1 } = {}) {
    p.each((x, y, c) => {
        const dx = x - cx, dy = y - cy, d = Math.hypot(dx, dy), a = Math.atan2(dy, dx);
        if (d < r - 1.05) return dx + dy < -r * 0.7 ? 'q' : 'k';
        if (d < r) return d < r - 0.3 && Math.cos(a - turn) < -0.2 ? 'q' : Math.cos(a - turn) > 0.62 ? '4' : Math.cos(a - turn) > 0.05 ? '3' : Math.cos(a - turn) > -0.55 ? '2' : '1';
        return c;
    });
    if (!cracks) return p;
    // The rock has cracked towards it.
    for (const [a, l] of [[0.5, 3], [1.75, 3], [2.8, 4], [4.0, 3], [5.35, 4]]) {
        p.line(cx + Math.cos(a) * (r + 0.4), cy + Math.sin(a) * (r + 0.4), cx + Math.cos(a + 0.18) * (r + l), cy + Math.sin(a + 0.18) * (r + l), (t) => (t < 0.5 ? '1' : '0'), true);
    }
    return p;
}
const eclipse = (frames = 16) => [...Array(frames)].map((_, f) => sun(new Pic(), 7.5, 7.5, 5.6, (f / frames) * 2 * Math.PI - 2.2));

/** Bright heads with long tails, all falling the same way, out of one block and into the next. */
export function falling(p, f, marks) {
    for (const [x0, y0, n] of marks) {
        const x = x0 - f, y = y0 + f;
        for (let i = n; i > 0; i--) {
            p.set(x + i, y - i + 1, 'k').set(x + i, y - i, i > n * 0.66 ? 'a' : i > n * 0.33 ? 'b' : 'c');
            if (i < n * 0.45) p.set(x + i + 1, y - i, 'b');
        }
        p.set(x, y, 'w').set(x - 1, y, 'w').set(x, y + 1, 'w').set(x - 1, y + 1, 'c').set(x + 1, y, 'c').set(x, y - 1, 'c').set(x - 2, y + 1, 'k').set(x - 1, y + 2, 'k').set(x, y + 2, 'k');
    }
    return p;
}
const starmetal = (frames = 16) => [...Array(frames)].map((_, f) => falling(new Pic(null, { wrap: true }), f, [[3, 4, 7], [10, 13, 8], [13, 5, 4]]));

/** Steps that lead down into the stone, square in square. */
export function stairs(p, x, y, n, f = -1) {
    for (let ring = 0; n - ring * 2 > 0; ring++) {
        const a = ring, b = n - 1 - ring, hot = f === ring;
        for (let j = a; j <= b; j++) for (let i = a; i <= b; i++) {
            if (i > a && j > a && i < b && j < b) continue;
            // Light comes from above, so the far walls of a pit are bright and the near ones dark.
            const lit = j === b || i === b;
            p.set(x + i, y + j, n - ring * 2 <= 2 ? 'k' : hot ? (ring ? (lit ? 'w' : '4') : lit ? '3' : '2') : ring % 2 ? (lit ? '4' : '2') : lit ? '1' : 'k');
        }
    }
    return p;
}
const enderite = (frames = 8) => [...Array(frames)].map((_, f) => {
    const p = new Pic();
    stairs(p, 1, 1, 9, f < 5 ? f : -1);
    stairs(p, 9, 9, 6, f >= 2 && f < 5 ? f - 2 : -1);
    stairs(p, 2, 11, 4, f === 5 ? 0 : -1);
    stairs(p, 11, 2, 4, f === 6 ? 0 : -1);
    return p;
});

export const ores = { tin, silver, cobalt, bloodiron, starmetal, enderite, eclipse };
/** How many ticks each frame shows. */
export const pace = { bloodiron: 5, starmetal: 12, enderite: 9, eclipse: 8 };
export const places = {
    tin: ['stone', 'deepslate'], silver: ['stone', 'deepslate'], cobalt: ['stone'], bloodiron: ['deepslate'],
    starmetal: ['crater_rock'], enderite: ['end_stone'], eclipse: ['netherrack', 'blackstone'],
};

/** The rock of a crater: it was thrown up in slabs, and they cracked when they came down. Our own block, as the game has none. */
export function crater() {
    // Each pixel belongs to the nearest of these points, and where two are equally near is a crack. Each slab leans to its own side.
    const slabs = [[2, 2, 0.6, 0.3], [9, 1, -0.4, 0.5], [13, 6, 0.3, 0.6], [5, 8, 0.7, -0.1], [10, 11, 0.1, 0.7], [1, 13, -0.3, 0.6]];
    const near = (d) => ((((d + 8) % 16) + 16) % 16) - 8;
    return new Pic(null, { wrap: true }).each((x, y) => {
        const by = slabs.map(([a, b, u, v]) => { const dx = near(x - a), dy = near(y - b); return [Math.hypot(dx, dy * 1.25), dx * u + dy * v]; }).sort((p, q) => p[0] - q[0]);
        if (by[1][0] - by[0][0] < 0.7) return (x * 3 + y * 5) % 7 ? '0' : '1';
        const l = by[0][1] + (((x * 7 + y * 11) % 5) - 2) * 0.35;
        return l < -1.7 ? '4' : l < -0.4 ? '3' : l < 1.3 ? '2' : '1';
    });
}
export const craterColors = { ramp: ['#1C1A1E', '#2B282D', '#38343A', '#454047', '#5A545B'] };
