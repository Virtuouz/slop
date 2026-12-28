// Legendary plate of the three metals of the last level, and what all armor here is built with. Each line has its own outline,
// each way of making its own parts: nothing here is the smith's plate in another color. Units are the game's, the front is -Z. The surface has two pixels to a unit, as our bosses do.
import { start } from '../../armor/art/plain.mjs';
import { ray, skin } from './matter.mjs';

const FINE = 2;
export class Fine {
    constructor(all) { this.m = all.m; this.sides = all.sides; }
    piece(p, back = 0) { this.m.piece = p; this.m.back = back; return this; }
    box(bone, at, size, mat, rot = [0, 0, 0]) {
        // The legs meet in the middle: the left one is a little larger, so that two faces never lie in one plane.
        if (/(leg|shin)_l/.test(bone)) size = size.map((v) => v + 0.12);
        const n = size.map((v) => Math.max(1, Math.round(v * FINE)));
        this.m.cube(bone, at.map((v, i) => v - n[i] / 2), n, mat, { rot });
        Object.assign(this.m.bones.find((b) => b.name === bone).cubes.at(-1), { grow: size.map((v, i) => (v - n[i]) / 2), trim: 0, piece: this.m.piece, back: this.m.back });
        return this;
    }
    bar(bone, a, b, th, mat, over = 0.3) {
        const d = [0, 1, 2].map((i) => b[i] - a[i]), l = Math.hypot(...d), t = Array.isArray(th) ? th : [th, th];
        return this.box(bone, d.map((v, i) => a[i] + v / 2), [t[0], l + over, t[1]], mat, [(Math.asin(d[2] / l) * 180) / Math.PI, 0, (Math.atan2(-d[0], d[1]) * 180) / Math.PI]);
    }
    /** Bars through points, each [x, y, z, thickness]. mat(i, n) is the i-th bar's. */
    path(bone, pts, mat) { for (let i = 1; i < pts.length; i++) this.bar(bone, pts[i - 1], pts[i], pts[i - 1][3], mat(i - 1, pts.length - 1)); return this; }
    /** The same through a smooth curve in many short bars, so that no joint shows. */
    curve(bone, pts, mat, n = 9) {
        const at = (i) => pts[Math.max(0, Math.min(pts.length - 1, i))], out = [];
        for (let k = 0; k <= n; k++) {
            const u = (k / n) * (pts.length - 1), i = Math.min(pts.length - 2, Math.floor(u)), t = u - i, [a, b, c, d] = [at(i - 1), at(i), at(i + 1), at(i + 2)];
            out.push([0, 1, 2, 3].map((q) => 0.5 * (2 * b[q] + (c[q] - a[q]) * t + (2 * a[q] - 5 * b[q] + 4 * c[q] - d[q]) * t * t + (3 * b[q] - a[q] - 3 * c[q] + d[q]) * t ** 3)));
        }
        return this.path(bone, out.map((p) => [p[0], p[1], p[2], Math.max(0.3, p[3])]), mat);
    }
    done() {
        const size = 1024;
        Object.assign(this.m, { tw: size, th: size, tex: new Uint8ClampedArray(size * size * 4), glow: new Uint8ClampedArray(size * size * 4) });
        return this.m.pack();
    }
}
export const begin = (id, slim, form = 5) => new Fine(start(id, form, slim));

/** A hollow crystal: frames in frames, each deeper and pushed to one corner. face: which way it is open. */
function hopper(f, bone, [x, y, z], s, face, { n = 3, deep = 0.8, push = [0.5, -0.4], miss = -1, mats }) {
    const put = (a, b, c, sa, sb, sc, mat) => {
        if (face === 'z') f.box(bone, [x + a, y + b, z - c], [sa, sb, sc], mat);
        else if (face === 'back') f.box(bone, [x - a, y + b, z + c], [sa, sb, sc], mat);
        else if (face === 'up') f.box(bone, [x + a, y + c, z + b], [sa, sc, sb], mat);
        else f.box(bone, [x + face * c, y + b, z + a], [sc, sb, sa], mat);
    };
    let q = s, ox = 0, oy = 0;
    for (let k = 0; k < n; k++) {
        const t = Math.max(0.6, q * 0.17), c = -k * deep, mat = mats[k % mats.length];
        const arms = [[0, q / 2 - t / 2, q, t], [-q / 2 + t / 2, 0, t, q - 2 * t], [0, -q / 2 + t / 2, q, t], [q / 2 - t / 2, 0, t, q - 2 * t]];
        arms.forEach(([a, b, sa, sb], i) => { if (k === 0 && i === miss) return; put(ox + a, oy + b, c, sa, sb, deep + 0.5 + (i % 2) * 0.25, mat); });
        const next = q - 2 * t - 0.1;
        ox += push[0] * t * 0.6; oy += push[1] * t * 0.6;
        q = next;
    }
    put(ox, oy, -n * deep, q + 1, q + 1, 0.8, mats.at(-1));
}

export const legendary = {
    // Steady: broad and square. Cubes that grew into each other, open on the outside, stepped inside.
    riftsteel(slim) {
        const f = begin('riftsteel', slim), S = skin('riftsteel'), L = skin('riftsteel', { base: 4.3 }), D = skin('riftsteel', { base: 2.2 }), V = skin('riftsteel', { base: 3.2, odd: true }), K = skin('riftsteel', { base: 0.6, plain: true }), mats = [skin('riftsteel', { base: 5, plain: true }), skin('riftsteel', { base: 3.8, plain: true }), skin('riftsteel', { base: 2.7, plain: true }), K];
        const cube = (bone, x, y, z, s, m = S, rot) => f.box(bone, [x, y, z], [s, s, s], m, rot);
        f.piece('helmet');
        f.box('head', [0, 28.6, 0.2], [9.8, 9, 9.6], S).box('head', [0, 32.6, 0.2], [10.6, 1.8, 10.4], L);
        f.box('head', [0, 29.2, -4.9], [8, 1.1, 0.8], K).box('head', [0, 30.8, -5.2], [10.2, 2, 1.4], S).box('head', [2.6, 26.2, -5.1], [5, 4.6, 1.5], S).box('head', [-2.7, 25.9, -5], [4.6, 4, 1.2], D).box('head', [-0.1, 26.6, -5.7], [2, 5, 0.9], L);
        hopper(f, 'head', [1.2, 34.6, 0.8], 7.4, 'up', { mats, push: [0.8, 0.5] });
        cube('head', -3.6, 34.3, -2.4, 3, S); cube('head', -4.4, 35.4, -0.4, 1.8, V); cube('head', 4.7, 33.6, 4.2, 2.6, D);
        hopper(f, 'head', [-0.6, 28.4, 6], 6.8, 'back', { mats, miss: 1 }); cube('head', 3.6, 31.4, 5.4, 2.8, S);
        f.piece('chestplate');
        f.box('body', [0, 19.8, -3.2], [9.4, 8.4, 2], S).box('body', [0, 14.4, -2.9], [8.6, 3, 1.6], D).box('body', [2.5, 21.6, -4.3], [4.8, 4, 1.4], L).box('body', [-2.9, 22.6, -4], [3.4, 2.4, 1], S);
        hopper(f, 'body', [-1.7, 18.6, -4.9], 5.4, 'z', { mats, miss: 3, push: [-0.7, 0.6] }); cube('body', 3, 17.6, -4.2, 2.4, V); cube('body', 1.9, 16, -4.1, 1.6, S);
        f.box('body', [0, 24.4, -3.3], [8.8, 1.6, 1.6], L).box('body', [0, 24.9, 3.9], [9.6, 2.6, 1.6], S);
        f.box('body', [0, 18.6, 3.3], [9.6, 11, 2], S);
        hopper(f, 'body', [1, 20.2, 5.4], 7.6, 'back', { mats, n: 3, push: [0.9, -0.8] }); hopper(f, 'body', [-2.7, 15, 5], 4.6, 'back', { mats, n: 2, miss: 2 }); cube('body', 3.2, 14.8, 4.7, 2.2, V);
        for (const { u, f: fa, s, A, O } of f.sides) {
            f.box(u, [A(1.5), 23.8, 0], [7.4, 5.4, 7.6], S).box(u, [A(1.2), 20.4, 0], [6, 2, 6.2], D);
            hopper(f, u, [O(3.2), 23.6, s * 0.5], 6.8, s, { mats, n: 3, miss: s > 0 ? -1 : 0, push: [0.6 * s, -0.6] });
            hopper(f, u, [A(1), 27.2, 0.7], 5.2, 'up', { mats, n: 2, miss: 1 });
            cube(u, A(3.8), 26.8, -2.7, 2.8, s > 0 ? S : V); cube(u, A(4.4), 20.8, 2.6, 2.4, s > 0 ? V : S);
            f.box(fa, [A(0.3), 15, 0], [5.8, 4, 6], S).box(fa, [A(0.5), 13, 0], [6.6, 1.2, 6.8], L); cube(fa, O(1.2), 16.4, 1, 2.8, V); cube(fa, O(1.3), 14.4, -1.6, 2, L);
        }
        f.piece('leggings');
        f.box('body', [0, 12.9, -3], [4, 2.6, 1.2], L).box('body', [0, 12.9, 0], [10.2, 1.6, 6.2], S);
        for (const { t, s, L: at } of f.sides) {
            f.box(t, [at(0.5), 10.2, -3.2], [4.4, 3.6, 1.2], S).box(t, [at(0.9), 8, -3.4], [3.6, 2, 1.4], L).box(t, [at(3), 10, 0], [1.4, 4.2, 5.6], S).box(t, [at(3.5), 8.4, -0.6], [1.2, 2.4, 2.4], V).box(t, [at(0.6), 10, 3], [4.6, 4, 1.2], D);
        }
        f.piece('boots');
        for (const { b, s, L: at } of f.sides) {
            f.box(b, [at(0.2), 3.6, 0], [5.8, 4.4, 5.8], S).box(b, [at(0.2), 6.1, -2.8], [4.4, 2.2, 1.8], L).box(b, [at(0.2), 1.1, -1.6], [6, 2.2, 6.4], D); cube(b, at(2.6), 4.4, 1.6, 2.4, V); cube(b, at(1.4), 2.4, -4.3, 2, S);
        }
        return f.done();
    },

    // Quick: slim and slanted. Long thin blades, laid along the wind, that run out behind.
    skyiron(slim) {
        const f = begin('skyiron', slim), S = skin('skyiron'), L = skin('skyiron', { base: 4.4 }), D = skin('skyiron', { base: 2.2 }), B = skin('skyiron', { base: 1.9, odd: true }), P = skin('skyiron', { base: 3.6, jag: 0.16 }), K = skin('skyiron', { base: 0.2, plain: true });
        f.piece('helmet');
        f.box('head', [0, 28.4, 0.3], [9, 8.6, 9], B).box('head', [0, 32.8, 0.8], [7.4, 1.2, 8.4], S, [8, 0, 0]);
        f.box('head', [0, 29.3, -4.6], [8, 0.9, 0.6], K);
        for (const s of [1, -1]) {
            f.box('head', [2.1 * s, 26.4, -4.9], [4.4, 4.6, 0.8], S, [0, 20 * s, 0]).box('head', [2.2 * s, 31, -4.8], [4.8, 2, 0.8], L, [0, 18 * s, 7 * s]);
            // Three blades on each side, each longer and higher than the one before.
            for (const [i, y, z, l] of [[0, 26, 0.8, 9], [1, 28.6, 2.2, 11.4], [2, 31.2, 3.8, 13.6]]) f.box('head', [(4.9 + i * 0.12) * s, y + (s > 0 ? 0.3 : 0), z], [0.8, 2, l], i === 1 ? L : S, [-17 - i * 5, 0, 0]);
        }
        f.box('head', [0, 34, 3.2], [1, 1.8, 13], L, [-24, 0, 0]);
        f.box('head', [0, 24.6, 0.6], [10, 1.8, 9.8], S);
        f.piece('chestplate');
        f.box('body', [0, 19.6, -3], [9.8, 8.6, 1.8], B).box('body', [0, 24, 0], [9.8, 1.4, 6.8], S);
        // On the front they all run from the right shoulder down to the left hip.
        for (const [i, y, w] of [[0, 22.3, 6.2], [1, 20.6, 9.2], [2, 18.6, 9.6], [3, 16.4, 8.8], [4, 14.3, 7]]) f.box('body', [(i - 1.6) * -0.35, y, -4 - (4 - i) * 0.16], [w, 2, 1.1], i % 2 ? S : L, [0, 0, 20]);
        f.box('body', [0, 18.6, 3], [9.6, 10.8, 1.8], B);
        for (const [i, x, l] of [[0, -3.6, 9], [1, -1.8, 11], [2, 0.1, 12], [3, 1.9, 11.4], [4, 3.7, 9.6]]) f.box('body', [x, 24 - l / 2, 4.4 + (i % 2) * 0.4], [2, l, 1], i % 2 ? L : P, [-7, 0, -13]);
        for (const { u, f: fa, s, w, A, O } of f.sides) {
            f.box(u, [A(1.2), 23.9, 0.4], [w + 3.4, 4.6, 7.4], B, [0, 0, -7 * s]).box(u, [A(0.7), 20.8, 0], [w + 2, 2.2, 6], S, [0, 0, 5 * s]);
            for (const [i, y, l] of [[0, 25.2, 9.4], [1, 23.3, 11], [2, 21.3, 8.8]]) f.box(u, [A(0.7 + i * 0.12), y + (s > 0 ? 0.4 : -0.2), 1.7 + i * 0.4], [w + 4 - i * 0.4, 1, l - (s < 0 ? 1.6 : 0)], i === 1 ? S : L, [-22 - i * 5, 0, -6 * s]).box(u, [O(3.1 - i * 0.2), y - 0.9, 1.5 + i * 0.4], [0.8, 2, l - 1.4], i === 1 ? L : S, [-22 - i * 5, 0, 0]);
            f.box(fa, [A(0.1), 15.2, 0], [w + 1.8, 4.2, 5.8], S).box(fa, [O(1.1), 16, 1.4], [0.8, 2.2, 8], L, [-30, 0, 0]).box(fa, [O(1), 13.9, 0.6], [0.8, 1.6, 6], S, [-30, 0, 0]);
        }
        f.piece('leggings');
        f.box('body', [0, 12.8, -2.9], [7.6, 1.2, 0.8], L, [0, 0, 8]);
        for (const { t, s, L: at } of f.sides) f.box(t, [at(0.3), 10.4, -2.8], [4.4, 2.2, 1.2], S, [0, 0, 14]).box(t, [at(0.3), 8.4, -2.9], [4.4, 2.2, 1.2], L, [0, 0, 14]).box(t, [at(2.9), 9.8, 0.6], [1.2, 3.8, 6.2], S, [-24, 0, 0]);
        f.piece('leggings', 1);
        for (const [i, x, l] of [[0, -3.7, 6], [1, -1.8, 8.4], [2, 0.1, 10.4], [3, 2, 9], [4, 3.8, 11.6]]) f.box('skirt_back', [x - 0.6, 13.4 - l / 2, 3.6 + (i % 2) * 0.4 + l * 0.08], [1.9, l, 0.7], i % 2 ? P : S, [-13, 0, -9]);
        f.piece('boots');
        for (const { b, s, L: at } of f.sides) f.box(b, [at(0.1), 3.8, -2.6], [4.4, 5, 1.2], S, [0, 0, 6]).box(b, [at(0.1), 3.6, 0.2], [5.9, 4.4, 5.8], B).box(b, [at(2.8), 4.6, 1.6], [0.7, 1.8, 7.2], L, [-30, 0, 0]).box(b, [at(0.1), 1, -2.9], [4.6, 1.6, 3.4], S, [6, 0, 0]).box(b, [at(0.1), 0.9, -4.9], [2.6, 1.1, 1.8], L);
        return f.done();
    },

    // Reckless: jagged, open, uneven. Black shards, and behind them the light that gets past.
    eclipse(slim) {
        const lit = [2, 1], f = begin('eclipse', slim), S = skin('eclipse', { base: 3, jag: 0.3, edge: lit }), U = skin('eclipse', { base: 3, top: 0.36, edge: lit }), W = skin('eclipse', { base: 3.2 }), D = skin('eclipse', { base: 1.6 }), K = skin('eclipse', { base: 0, plain: true });
        const flare = (bone, pts) => f.curve(bone, pts.map((p) => [p[0], p[1], p[2], p[3] * 0.62]), (i, n) => ray('eclipse', 3.2 - (3.4 * i) / n, 3.2 - (3.4 * (i + 1)) / n), 6);
        f.piece('helmet');
        f.box('head', [0, 28.4, 0.1], [9.2, 8.6, 9], W).box('head', [-2.4, 29.1, -4.9], [3, 0.6, 0.6], ray('eclipse', 3, 3)).box('head', [1.7, 28.8, -4.9], [2.2, 0.45, 0.6], ray('eclipse', 2.4, 2.4)).box('head', [2.2, 31.8, -5], [5.4, 3.4, 1], S, [0, 0, -9]).box('head', [-2.6, 31.4, -4.9], [4.4, 3, 1], S, [0, 0, 12]).box('head', [2.4, 25.8, -4.9], [4.6, 4.2, 1], U, [0, 0, 8]).box('head', [-2.4, 25.4, -4.9], [4.4, 3.4, 1], U, [0, 0, -7]).box('head', [5, 29.6, 0.4], [1, 7.6, 8], S).box('head', [-5, 30.4, 0], [1, 5.6, 8.4], S).box('head', [0, 33, 0.2], [9.4, 1.2, 9.4], W, [0, 0, 4]);
        // Behind the head, and only on one side: threads of light, no two alike.
        for (const [a, l, z] of [[52, 3.4, 3.6], [72, 7, 4], [88, 4.6, 4.8], [104, 10.6, 4.4], [120, 6.4, 5], [137, 12.6, 4.2], [152, 7.4, 4.8], [168, 5, 4.2]]) { const q = (a * Math.PI) / 180, p = (r, t) => [Math.cos(q + t) * r, 29.6 + Math.sin(q + t) * r, z + r * 0.08]; flare('head', [[...p(4.6, 0), 0.9], [...p(5.4 + l * 0.4, 0.05), 0.7], [...p(5.4 + l * 0.75, 0.13), 0.5], [...p(5.4 + l, 0.26), 0.35]]); }
        f.piece('chestplate');
        f.box('body', [0, 18.4, -2.6], [8.6, 10.8, 1], D).box('body', [0, 18.4, 2.8], [8.6, 11, 1], K);
        f.box('body', [-2.4, 21.4, -3.6], [5.2, 6, 1], S, [0, 0, 12]).box('body', [2.6, 20.2, -3.8], [4.6, 7.6, 1], S, [0, 0, -14]).box('body', [-1.4, 15.8, -3.4], [6, 4.6, 1], S, [0, 0, -8]).box('body', [2.8, 14.6, -3.3], [3.6, 3.6, 1], S, [0, 0, 10]);
        f.box('body', [-2.8, 20.8, 3.7], [4.4, 7.6, 1], S, [0, 0, -9]).box('body', [3, 21.4, 3.7], [3.8, 5.8, 1], S, [0, 0, 12]).box('body', [2.4, 15.4, 3.6], [4.4, 5, 1], S, [0, 0, -7]).box('body', [-3, 14.6, 3.6], [3.6, 3.6, 1], S, [0, 0, 8]);
        // Out of the gap in the back.
        for (const [y, x, l, d] of [[23.4, 0.5, 6.4, 1], [21.6, 0, 9, 1], [19.8, 0.4, 5, 0.6], [18, 0, 7.4, 1], [16, 0.3, 4.2, 0.7], [14.4, 0.1, 5.6, 1]]) flare('body', [[x, y, 3.2, 1], [x - 0.6 * d, y + 0.5, 3.2 + l * 0.4, 0.75], [x - 1.8 * d, y + 1.6, 3.2 + l * 0.75, 0.5], [x - 3.4 * d, y + 3.2, 3.2 + l, 0.35]]);
        for (const { u, f: fa, s, w, A, O } of f.sides) {
            f.box(u, [A(0.2), 21.8, 0], [w + 1.1, 5.4, 5.1], D);
            if (s < 0) {
                f.box(u, [A(1.2), 25, 0], [w + 3, 3.4, 7.6], S, [0, 0, 20]).box(u, [O(1.7), 22.4, 0], [1.1, 5.8, 7], S, [0, 0, 12]);
                // An arch of light that rises and comes back down.
                flare(u, [[A(1.6), 26.2, 1, 1], [A(3.4), 30, 1.8, 0.8], [A(6.4), 31.6, 2.2, 0.65], [A(9), 29.6, 2, 0.5], [A(9.6), 26.4, 1.4, 0.35]]);
                for (const [z, l] of [[-2, 4.6], [2.6, 7.6]]) flare(u, [[A(2.2), 25.8, z, 0.9], [A(3.6), 25.8 + l * 0.6, z * 1.3, 0.6], [A(5.8), 25.8 + l, z * 1.8, 0.35]]);
            } else {
                f.box(u, [A(0.8), 24.8, 0], [w + 2, 2.6, 6.4], W, [0, 0, -14]);
                for (const [z, l, x] of [[-2.2, 3.6, 1.8], [0.2, 6, 2.2], [2.4, 4.4, 1.6]]) f.bar(u, [A(x), 25, z], [A(x + l * 0.5), 25 + l * 0.7, z * 1.3], 1.7, W).bar(u, [A(x + l * 0.45), 25 + l * 0.62, z * 1.3], [A(x + l), 25 + l * 1.2, z * 1.7], 0.9, W);
                f.box(u, [O(0.9), 21.8, 0], [0.9, 4.6, 5.4], S, [0, 0, -8]);
            }
            f.box(fa, [A(0.1), 15.2, 0], [w + 1, 4.6, 5], W).box(fa, [O(0.7), 15.6, 0], [0.9, s < 0 ? 5.4 : 3.8, 5.4], S, [0, 0, -5 * s]).box(fa, [A(0.1), 15.4, -2.8], [w + 1.2, 4.4, 0.9], S); if (s > 0) f.bar(fa, [O(0.8), 16.6, 1.6], [O(2.4), 19.6, 4], 1.1, W);
        }
        f.piece('leggings');
        for (const { t, s, L: at } of f.sides) f.box(t, [at(0.4), 9.8, -2.9], [4, 4.6 + s, 0.9], S, [0, 0, 8 * s]).box(t, [at(2.7), 9.6, 0.2], [0.9, 5 - s, 5.2], S, [0, 0, 10 * s]).box(t, [at(0.4), 9.8, 2.9], [4, 5 + s, 0.9], S, [0, 0, -5 * s]);
        f.piece('boots');
        for (const { b, s, L: at } of f.sides) f.box(b, [at(0.1), 3.8, 0], [5.2, 4.4, 5.2], D).box(b, [at(0.1), 4.4, -2.9], [4.4, 5, 0.9], U, [0, 0, 5 * s]).box(b, [at(0.1), 1, -2.6], [5.2, 1.8, 3.8], W).box(b, [at(0.1), 0.9, -4.9], [2.2, 1.2, 1.6], W).box(b, [at(2.7), 4.4, 0.2], [0.9, 5 + s, 4], U);
        return f.done();
    },
};

