// Armor of the second round. Each line has its own outline, each way of making its own parts: nothing here is the smith's
// plate in another color. Units are the game's, the front is -Z. The surface has two pixels to a unit, as our bosses do.
import { start } from '../../../armor/art/plain.mjs';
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

export const suits = {
    // Steady: broad and square. Cubes that grew into each other, open on the outside, stepped inside.
    grown(slim) {
        const f = begin('grown', slim), S = skin('grown'), L = skin('grown', { base: 4.3 }), D = skin('grown', { base: 2.2 }), V = skin('grown', { base: 3.2, odd: true }), K = skin('grown', { base: 0.6, plain: true }), mats = [skin('grown', { base: 5, plain: true }), skin('grown', { base: 3.8, plain: true }), skin('grown', { base: 2.7, plain: true }), K];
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

    // Steady: broad and square. Few, very thick slabs, struck so often that their corners are gone.
    struck(slim) {
        const f = begin('struck', slim), S = skin('struck', { grit: 0.45 }), L = skin('struck', { base: 4, grit: 0.45 }), D = skin('struck', { base: 2.1, grit: 0.45 }), K = skin('struck', { base: 0.3, plain: true }), C = skin('struck', { base: 3.4, jag: 0.24 });
        // A slab: thick, its cut side in layers, the outer one worn smaller.
        const slab = (bone, [x, y, z], [w, h, d], m = S, rot, out = [0, 0, -1]) => { f.box(bone, [x, y, z], [w, h, d], m, rot); f.box(bone, [x + out[0] * d * 0.5, y + out[1] * d * 0.5, z + out[2] * d * 0.5], [w - (out[0] ? 0 : 1.5), h - (out[1] ? 0 : 1.5), d - (out[2] ? 0 : 1.5)].map((v, i) => (out[i] ? v * 0.9 : v)), L, rot); };
        // Blows that went deep, in the plate itself.
        const H = (x, y, r) => skin('struck', { base: 3.3, grit: 0.45, dent: [x, y, r] });
        f.piece('helmet');
        f.box('head', [0, 28.2, 0], [10, 8.8, 10], S).box('head', [0, 33, 0], [11.4, 1.6, 11.4], L).box('head', [0, 34.3, 0.2], [10, 1.2, 10], S).box('head', [0.3, 35.2, 0.6], [7.6, 0.9, 7.4], D);
        f.box('head', [0, 31.2, -5.2], [10.8, 2.2, 1.6], S).box('head', [0, 29.4, -5], [8.6, 1.1, 0.7], K).box('head', [-2.8, 26.2, -5.4], [5.2, 5, 1.6], S).box('head', [2.9, 26, -5.3], [5, 4.6, 1.4], C).box('head', [0, 26, -5.2], [0.8, 4.4, 1], K);
        f.box('head', [0, 28.8, 5.1], [9.4, 7.6, 1], H(0.42, 0.45, 0.36)); f.box('head', [0, 24.4, 4.6], [10.4, 1.8, 2.4], D);
        f.piece('chestplate');
        slab('body', [0, 20.2, -3.5], [10, 7.6, 2.4], S); f.box('body', [0, 15, -3.1], [9.4, 3.6, 1.8], D).box('body', [0, 17, -3.6], [9.8, 1, 2.2], L);
        f.box('body', [0, 20.2, -5], [9, 6.8, 0.8], H(0.68, 0.45, 0.3));
        // The neck stands behind a wall.
        f.box('body', [0, 25, -4], [9.6, 2, 1.8], S).box('body', [0, 26.6, 4.8], [11.4, 6, 1.8], S).box('body', [0, 29.4, 4.8], [10.2, 1, 2.2], L);
        slab('body', [0, 18.4, 3.9], [10.4, 10.8, 2.6], S, [0, 0, 0], [0, 0, 1]); f.box('body', [0, 18.4, 5.5], [9.6, 10, 0.8], H(0.42, 0.42, 0.4));
        for (const { u, f: fa, s, A, O } of f.sides) {
            for (const [i, y, w, d, m] of [[0, 25.2, 8.2, 8.8, L], [1, 23.3, 8.8, 9, S], [2, 21.2, 8, 8.2, D], [3, 19.4, 7, 7.2, S]]) f.box(u, [A(2 - i * 0.12), y, 0], [w, i === 3 ? 1.4 : 1.9, d], m, [0, 0, -3 * s]);
            f.box(u, [A(0.2), 27.2, 0], [1.8, 3.4, 8], S, [0, 0, -3 * s]).box(u, [A(2.4), 26.6, 0.6], [4.4, 1, 6.2], S, [0, 0, -3 * s]);
            f.box(fa, [A(0.4), 15.2, 0], [6.4, 4.6, 6.6], S).box(fa, [O(1.4), 15.2, 0], [1.2, 3.4, 4.8], L).box(fa, [A(0.4), 12.8, 0], [6.8, 0.9, 7], D);
        }
        f.piece('leggings');
        f.box('body', [0, 12.8, 0], [10.8, 2, 7], S).box('body', [0, 12.8, -3.7], [4, 2.6, 1], L);
        for (const { t, s, L: at } of f.sides) f.box(t, [at(0.6), 9.8, -3.4], [4.8, 4.6, 1.6], C).box(t, [at(3.1), 9.6, 0], [1.6, 4.8, 6.6], S, [0, 0, 4 * s]).box(t, [at(0.6), 9.6, 3.2], [4.8, 4.8, 1.6], S);
        f.piece('boots');
        for (const { b, L: at } of f.sides) f.box(b, [at(0.3), 4, 0], [6.2, 4.4, 6.4], S).box(b, [at(0.3), 6.4, -2.4], [5, 1.4, 3], L).box(b, [at(0.3), 1.2, -1], [6.6, 2.4, 8], D).box(b, [at(0.3), 2, -4.2], [5, 1.4, 1.8], S);
        return f.done();
    },

    // Quick: slim and slanted. Long thin blades, laid along the wind, that run out behind.
    lattice(slim) {
        const f = begin('lattice', slim), S = skin('lattice'), L = skin('lattice', { base: 4.4 }), D = skin('lattice', { base: 2.2 }), B = skin('lattice', { base: 1.9, odd: true }), P = skin('lattice', { base: 3.6, jag: 0.16 }), K = skin('lattice', { base: 0.2, plain: true });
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
        f.box('body', [0, 19.6, -3], [9.8, 8.6, 1.8], B).box('body', [0, 24.4, 0], [9.8, 1.8, 7.6], S);
        // On the front they all run from the right shoulder down to the left hip.
        for (const [i, y, w] of [[0, 23, 7], [1, 20.8, 9.4], [2, 18.6, 9.6], [3, 16.4, 8.8], [4, 14.3, 7]]) f.box('body', [(i - 1.6) * -0.35, y, -4 - (4 - i) * 0.16], [w, 2, 1.1], i % 2 ? S : L, [0, 0, 20]);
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

    // Quick: slim, and everything trails. Drops with a heavy round head, each drawing its tail.
    drop(slim) {
        const f = begin('drop', slim), S = skin('drop', { fall: 1.8 }), L = skin('drop', { base: 4.2, fall: 2 }), D = skin('drop', { base: 2 }), K = skin('drop', { base: 0.3, plain: true });
        // Round out of boxes: three that cross.
        const round = (bone, [x, y, z], [a, b, c], m = S) => f.box(bone, [x, y, z], [a, b * 0.72, c * 0.72], m).box(bone, [x, y, z], [a * 0.72, b, c * 0.72], m).box(bone, [x, y, z], [a * 0.72, b * 0.72, c], m);
        const T = skin('drop', { base: 2.6, fall: 0.2, rim: 0 }), G = skin('drop', { base: 4.6, fall: 0.2, rim: 0 }), tail = (bone, pts) => f.curve(bone, pts, (i, n) => (i < n * 0.7 ? T : G), pts.length > 4 ? 10 : 6);
        f.piece('helmet');
        f.box('head', [0, 28.2, 0], [9.4, 7.4, 9.2], S).box('head', [0, 32.3, 0.6], [8, 1.8, 9.4], S).box('head', [0, 33.4, 1.4], [5.4, 1.2, 8], L).box('head', [0, 28.4, 5], [7.2, 7, 1.6], D);
        f.box('head', [0, 29, -4.9], [7.6, 0.9, 0.6], K).box('head', [0, 31, -4.9], [7.6, 2.4, 1.2], L).box('head', [0, 26.4, -4.9], [7, 4, 1.2], S).box('head', [0, 25.8, -5.6], [3.6, 3.4, 0.9], S);
        tail('head', [[0, 32.6, 4.6, 5], [0, 33.4, 7.6, 3.9], [0.4, 33.8, 10.8, 2.8], [1, 33.4, 14, 1.8], [1.8, 32.4, 17, 1], [2.6, 31, 19.4, 0.5]]);
        for (const s of [1, -1]) tail('head', [[4.6 * s, 29.4, 2, 2], [4.8 * s, 30, 5.2, 1.5], [5 * s, 30, 8.4 + s, 1], [5.4 * s, 29.4, 11 + s * 1.6, 0.5]]);
        f.piece('chestplate');
        // One large drop across the chest, that ran down from the right shoulder.
        f.box('body', [0, 18.4, -2.7], [8.6, 10.8, 1.2], D);
        f.path('body', [[4.2, 24.4, -3, 1.6], [3, 22.4, -3.5, 2.6], [1.4, 20, -3.8, 3.8], [-0.4, 17.8, -3.8, 4.6]], (i) => (i ? S : L)); round('body', [-1, 16.6, -3.7], [6, 5.6, 3], L);
        f.path('body', [[-4, 23.8, -3, 1.4], [-3.4, 22, -3.3, 2], [-2.9, 21, -3.4, 2.4]], () => S);
        f.box('body', [0, 18.6, 2.8], [8.4, 10.6, 1.2], D); round('body', [0, 21, 3.6], [8, 5, 2.8], S);
        for (const { u, f: fa, s, w, A, O } of f.sides) {
            round(u, [A(0.9), 24, -0.6], [w + 2.4, 5, 6.6], S); f.box(u, [A(0.8), 26, -0.8], [w * 0.7, 0.8, 3], L);
            tail(u, [[A(1.4), 24.8, 2, 3.4], [A(1.9), 25.4, 5, 2.5], [A(2.4), 25.2, 8 + s, 1.7], [A(2.8), 24.2, 10.8 + s * 1.6, 1], [A(3), 22.6, 13 + s * 2, 0.5]]);
            f.box(u, [A(0.3), 20.4, 0], [w + 1, 1.8, 5], D);
            round(fa, [A(0.1), 15, -0.4], [w + 1.6, 4.6, 5.6], S); tail(fa, [[O(0.4), 15.6, 1.8, 1.9], [O(0.7), 16.6, 4.4, 1.3], [O(0.9), 17, 7, 0.7]]);
        }
        f.piece('leggings');
        for (const { t, s, L: at } of f.sides) { round(t, [at(0.4), 9.8, -2.5], [4, 4.4, 1.8], S); round(t, [at(2.6), 9.9, 0], [1.8, 4, 4.6], S); tail(t, [[at(2.9), 10, 2, 1.7], [at(3.2), 9.6, 4.6, 1.1], [at(3.4), 8.6, 6.8, 0.6]]); }
        f.piece('leggings', 1);
        // Tails from the back, no two of one length: this is what others see of the one who wears it.
        for (const [x, l, y, th] of [[-3.2, 6.8, 13, 1.5], [-1.1, 10, 13.4, 2], [1.2, 8, 13.2, 1.7], [3.3, 11.4, 13, 1.5]]) tail('skirt_back', [[x, y, 3, th], [x - 0.2, y - l * 0.3, 4.4, th * 0.85], [x - 0.5, y - l * 0.6, 6.4, th * 0.6], [x - 0.9, y - l * 0.85, 9, th * 0.36], [x - 1.2, y - l, 11, 0.4]]);
        f.piece('boots');
        for (const { b, L: at } of f.sides) { round(b, [at(0.1), 4, -0.4], [5.6, 4.8, 5.8], S); round(b, [at(0.1), 1.1, -2.6], [5, 2.2, 5], L); tail(b, [[at(2.2), 4.6, 2, 1.8], [at(2.6), 5.4, 4.6, 1.2], [at(2.9), 5.4, 7, 0.6]]); }
        return f.done();
    },

    // Reckless: jagged, open, uneven. A pale crust that burst, over a body that is only black.
    husk(slim) {
        const f = begin('husk', slim), S = skin('husk', { base: 4.4, jag: 0.4 }), U = skin('husk', { base: 4.6, top: 0.45 }), W = skin('husk', { base: 4.4 }), B = skin('husk', { base: 1.9, odd: true, plain: true }), K = skin('husk', { base: 0.4, odd: true, plain: true }), E = skin('husk', { base: 2.4, jag: 0.3 });
        const at = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
        // A splinter: flat, broad at its foot, broken to a point off its middle.
        const fang = (bone, a, b, th) => { const o = (t, k) => { const p = at(a, b, t); return [p[0], p[1], p[2] + k * th * 0.3]; }; f.bar(bone, o(0, 0), o(0.62, 0), [th * 0.55, th * 1.7], P).bar(bone, o(0.3, 0.7), o(1, 0.9), [th * 0.42, th * 0.75], P); }, P = skin('husk', { base: 4.4, fall: -2.2, rim: 0 });
        f.piece('helmet');
        f.box('head', [0, 28.4, 0.1], [9.2, 8.6, 9], B).box('head', [0, 28.6, -4.6], [7.6, 1.2, 0.5], K);
        // The left half of the skull is still covered. Of the right only the brow is.
        f.box('head', [-3, 30.2, -5], [4.6, 7, 1], S).box('head', [-5, 29.4, 0.2], [1, 8, 9.6], S).box('head', [-0.6, 33, 0], [9.4, 1.4, 10], W).box('head', [2.6, 31.8, -5], [5, 2.8, 1], S).box('head', [5, 31.2, 1.4], [1, 4.6, 6.4], S).box('head', [-1, 29.6, 5.2], [8, 6.8, 1], S).box('head', [-1.8, 25.2, -5.1], [3, 2.4, 0.9], U);
        // What is left of its rim.
        for (const [a, l, th] of [[74, 3, 1.5], [98, 6.4, 1.9], [122, 4.4, 1.7], [146, 7.6, 1.8], [170, 3.6, 1.5]]) { const q = (a * Math.PI) / 180, x = Math.cos(q), y = Math.sin(q); fang('head', [x * 4.6, 30 + y * 3.6, 2.6], [x * (5.6 + l), 30 + y * (4.6 + l), 4.4], th); }
        f.piece('chestplate');
        f.box('body', [0, 18.4, -2.5], [8.6, 10.8, 0.8], K).box('body', [0, 18.4, 2.7], [8.6, 11, 0.9], K);
        // The front burst outwards, off the middle.
        f.box('body', [-2.9, 21.6, -3.7], [4, 5.6, 1], S, [0, 10, 7]).box('body', [3.2, 22.4, -3.6], [3.4, 3.8, 1], S, [0, -8, -9]).box('body', [-3.4, 16.2, -3.4], [2.8, 5.4, 1], U, [0, 8, -4]).box('body', [3, 15.4, -3.5], [3.8, 5.2, 1], U, [0, -10, 6]).box('body', [-0.4, 13.6, -3.4], [5, 2.2, 0.9], U);
        fang('body', [-3.4, 19, -3.8], [-0.4, 18.2, -5.4], 1.3); fang('body', [3.8, 19.4, -3.6], [1.3, 17.6, -5], 1.2); fang('body', [2, 14.6, -3.8], [0.9, 17, -5.2], 1.1); fang('body', [0.6, 23.4, -3.6], [0.2, 20.6, -5], 1.1);
        f.box('body', [-2.6, 25, 0.4], [4.4, 2.2, 7.4], U, [0, 0, 8]);
        // From behind: split from the neck to the belt, one side torn far more than the other.
        f.box('body', [-3, 20, 3.7], [4, 9, 1], S, [0, -9, 3]).box('body', [-3.9, 14.4, 3.6], [2.4, 4, 1], U).box('body', [3.1, 22, 3.7], [3.4, 5, 1], S, [0, 12, -6]).box('body', [3.5, 15, 3.6], [3, 5, 1], U, [0, 8, 5]);
        for (const [y, s, l] of [[22.6, -1, 2.6], [20, 1, 3.2], [18, -1, 2.2], [16, 1, 2.8], [14.4, -1, 2.6]]) fang('body', [s * 2.6, y, 3.8], [s * (2.8 - l), y - 0.6, 5.4], 1.1);
        for (const { u, f: fa, s, w, A, O } of f.sides) {
            f.box(u, [A(0.2), 21.6, 0], [w + 1, 5, 5], B);
            if (s < 0) {
                f.box(u, [A(1), 25, 0], [w + 3.2, 3.8, 8], S, [0, 0, 14]).box(u, [O(2), 22.4, 0.2], [1.1, 6.4, 7.6], S, [0, 0, 11]).box(u, [A(1), 22.6, -3.9], [w + 1.8, 5, 1], S, [-10, 0, 8]).box(u, [A(1), 22.4, 3.9], [w + 1.8, 5.4, 1], S, [10, 0, 8]);
                for (const [z, l, x] of [[-2.8, 4.6, 2.2], [-0.4, 7.6, 2.8], [2.2, 5.6, 2.4]]) fang(u, [A(x), 26, z], [A(x + l * 0.62), 26 + l, z * 1.5], 1.9);
            } else {
                f.box(u, [A(0.8), 24.6, -0.6], [w + 1.8, 2.2, 6], S, [0, 0, -16]); fang(u, [A(1.4), 25, 1.2], [A(4.2), 27.2, 2.6], 1.4); f.box(u, [O(0.9), 21.6, 1], [0.8, 3, 3], S, [0, 0, -8]);
            }
            f.box(fa, [A(0), 15, 0], [w + 0.9, 4.6, 4.9], B).box(fa, [A(0.2), 15.2, s < 0 ? -2.6 : 2.6], [w + 1.4, s < 0 ? 5 : 3.2, 0.9], S).box(fa, [O(0.8), 15.8, 0], [0.9, s < 0 ? 5 : 3.4, 5], S); if (s < 0) fang(fa, [O(0.8), 16.8, 1.4], [O(3), 19.4, 3.6], 1.3);
        }
        f.piece('leggings');
        f.box('body', [-1.6, 12.8, -3], [5, 1.8, 0.9], E, [0, 0, 5]);
        for (const { t, s, L: at } of f.sides) f.box(t, [at(0.4), 9.6 + s * 0.5, -2.9], [3.8, 5 - s, 0.9], S, [0, 0, 5 * s]).box(t, [at(2.8), 9.4, 0.3], [0.9, s < 0 ? 6.4 : 4, 5], S, [0, 0, 9 * s]).box(t, [at(0.4), 9.8, 2.9], [4, s < 0 ? 3.4 : 5.6, 0.9], S);
        f.piece('boots');
        for (const { b, s, L: at } of f.sides) { f.box(b, [at(0.1), 3.8, 0], [5, 4.4, 5], B).box(b, [at(0.1), s < 0 ? 4.4 : 3.6, -2.9], [4.4, s < 0 ? 5.6 : 3.4, 0.9], U).box(b, [at(0.1), 1, -2.4], [5.4, 1.8, 3.8], s < 0 ? W : B).box(b, [at(2.7), 4, 0.2], [0.8, s < 0 ? 5 : 3, 4], U); if (s < 0) fang(b, [at(1), 6.4, -3], [at(1.6), 9, -4.4], 1.3); }
        return f.done();
    },

    // Reckless: jagged, open, uneven. Black shards, and behind them the light that gets past.
    corona(slim) {
        const lit = [2, 1], f = begin('corona', slim), S = skin('corona', { base: 3, jag: 0.3, edge: lit }), U = skin('corona', { base: 3, top: 0.36, edge: lit }), W = skin('corona', { base: 3.2 }), D = skin('corona', { base: 1.6 }), K = skin('corona', { base: 0, plain: true });
        const flare = (bone, pts) => f.curve(bone, pts.map((p) => [p[0], p[1], p[2], p[3] * 0.62]), (i, n) => ray('corona', 3.2 - (3.4 * i) / n, 3.2 - (3.4 * (i + 1)) / n), 6);
        f.piece('helmet');
        f.box('head', [0, 28.4, 0.1], [9.2, 8.6, 9], W).box('head', [-2.4, 29.1, -4.9], [3, 0.6, 0.6], ray('corona', 3, 3)).box('head', [1.7, 28.8, -4.9], [2.2, 0.45, 0.6], ray('corona', 2.4, 2.4)).box('head', [2.2, 31.8, -5], [5.4, 3.4, 1], S, [0, 0, -9]).box('head', [-2.6, 31.4, -4.9], [4.4, 3, 1], S, [0, 0, 12]).box('head', [2.4, 25.8, -4.9], [4.6, 4.2, 1], U, [0, 0, 8]).box('head', [-2.4, 25.4, -4.9], [4.4, 3.4, 1], U, [0, 0, -7]).box('head', [5, 29.6, 0.4], [1, 7.6, 8], S).box('head', [-5, 30.4, 0], [1, 5.6, 8.4], S).box('head', [0, 33, 0.2], [9.4, 1.2, 9.4], W, [0, 0, 4]);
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

