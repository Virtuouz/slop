// The seven occupations. Each has one thing of its own that stays whatever gear was drawn. It is carried behind, above or
// beside the body, where no piece of armor reaches, and sits as far out as fit says the armor is deep.
import { bone, bottle, chain, cloth, DULL, flat, GOLD, horn, IRON, leather, mark, metal, mix, paint, pit, rope, skin, tone, wood } from './paint.mjs';

const RUST = [104, 88, 84], strapMat = leather([84, 58, 44], { seam: false });
/** Straps over whatever is on the chest, so that the load belongs to its bearer. */
function straps(m, fit, { cross = false, mat = strapMat } = {}) {
    const z = fit.front - 0.35, top = Math.min(z, -2.6);
    for (const s of cross ? [1] : [1, -1]) {
        m.box('body', [cross ? 0 : 2.9 * s, 18.2, z], [1.3, cross ? 13.5 : 11, 0.5], mat, { rot: [0, 0, cross ? 34 : 4 * s] });
        m.box('body', [cross ? 3.6 : 3 * s, 24.3, (top + fit.back) / 2], [1.4, 0.6, fit.back - top + 0.8], mat);
    }
    if (!cross) m.box('body', [0, 19.6, z - 0.15], [5.4, 0.9, 0.5], mat);
}

/** The guard: the door of a house that is gone. He still stands before it. */
export function door(m, fit) {
    const z = fit.back + 2.6, a = 9, o = { rot: [a, 0, 1.5], pivot: [0, 14, z] }, B = (p, s, mat) => { m.box('gear', p, s, mat, { rot: o.rot }); m.bones.find((b) => b.name === 'gear').cubes.at(-1).pivot = o.pivot; };
    const W = wood([124, 88, 58], { boards: 3 }), I = metal([88, 86, 92], { rivet: 1, rust: 0.8 });
    B([0, 24.5, z], [15, 21, 1.3], W);
    // An arched top, and a barred window in it that shows above any helmet.
    B([0, 42.2, z], [12.4, 1.6, 1.3], W); B([0, 43.6, z], [8, 1.4, 1.3], W);
    for (const s of [1, -1]) B([5.6 * s, 38.2, z], [3.8, 6.6, 1.3], W);
    B([0, 35.9, z], [8, 1.8, 1.3], W); B([0, 41, z], [8, 1, 1.3], W);
    for (const x of [-2.2, 0, 2.2]) B([x, 38.6, z], [0.6, 4, 0.7], metal(DULL));
    for (const y of [17.5, 33.4]) B([0, y, z], [15.5, 1.7, 1.8], I);
    // The ring hangs outside, so he carries it with the inside to his back. Tallies cover it.
    B([4.2, 23.6, z + 1], [1.4, 1.6, 0.8], I); B([4.2, 21.8, z + 1.2], [2.8, 0.6, 0.5], I); B([3, 23, z + 1.2], [0.6, 2.6, 0.5], I); B([5.4, 23, z + 1.2], [0.6, 2.6, 0.5], I);
    straps(m, fit);
}

/** The marksman: a quiver of shafts longer than an arm, and a strip of veil that tells it the wind. */
export function quiver(m, fit) {
    const z = fit.back + 2.2, up = (t, dx = 0) => [-3 + t * 0.34 + dx, 13 + t, z + 0.4], L = leather([92, 60, 46]);
    m.bar('gear', up(0), up(13.5), [5.4, 3.4], L).bar('gear', up(12.6), up(14.4), [6, 4], metal(RUST, { rust: 0.7 })).bar('gear', up(3), up(4.4), [5.8, 3.8], strapMat);
    const F = [[182, 172, 158], [118, 38, 42]];
    for (const [i, [dx, dz, l]] of [[-2, -0.8, 27], [-0.9, 0.7, 31], [0.2, -0.6, 25], [1.2, 0.8, 34], [2.1, -0.4, 29], [-1.6, 0.9, 23], [2.2, 1, 24]].entries()) {
        const p = (t) => { const [x, y, c] = up(t); return [x + dx * (1 + (t - 12) * 0.075), y, c + dz]; };
        m.bar('gear', p(12), p(l), [0.7, 0.7], wood([150, 122, 84])).bar('gear', p(l - 4.4), p(l), [2.1, 0.5], cloth(F[i % 3 ? 0 : 1], { mend: 0 })).bar('gear', p(l - 4), p(l - 0.4), [0.5, 2.1], cloth(F[i % 3 ? 0 : 1], { mend: 0 }));
    }
    // It lifts before an arrow flies.
    const V = cloth([196, 188, 176], { mend: 0, tear: 0.12 }), a = up(33.6, 3.4), pts = [a, [a[0] + 3.4, a[1] + 0.4, a[2] + 0.6], [a[0] + 7, a[1] - 1.4, a[2] + 1.6], [a[0] + 10.4, a[1] - 1, a[2] + 2.8], [a[0] + 13.4, a[1] - 3, a[2] + 3.4]];
    for (let i = 1; i < pts.length; i++) m.bar('loose', pts[i - 1], pts[i], [2.4 - i * 0.2, 0.4 + (i % 2) * 0.1], V, { over: 1.6 });
    straps(m, fit, { cross: true });
}

/** The miner: a light on a rod that reaches over its head and hangs before its face, as a deep fish has it. */
export function lamp(m, fit) {
    const z = fit.back + 1.6, R = metal(RUST, { rust: 0.9 });
    m.box('gear', [0, 19, z + 0.6], [7.4, 8, 3.4], leather([88, 66, 50])).box('gear', [0, 23.4, z + 0.7], [7.8, 1.6, 3.8], leather([110, 80, 56]));
    // A coil of rope below, and short props of timber across.
    m.box('gear', [0, 14.4, z + 0.8], [9.4, 1.8, 1.8], wood([118, 88, 60])).box('gear', [0, 12.7, z + 0.9], [8, 1.6, 1.6], wood([98, 72, 52]));
    for (const s of [1, -1]) m.box('gear', [4.3 * s, 18.6, z + 0.6], [1.6, 4.6, 4], rope());
    const p = [[-2.6, 20, z + 2.8], [-3.6, 30, z + 3.6], [-5, 38, z + 1.4], [-7.4, 42.6, z - 6], [-9.2, 43.2, z - 10.2], [-10, 41, z - 14]];
    m.path('gear', p.map((q, i) => [...q, 1.5 - i * 0.12]), R);
    for (const i of [1, 2, 3]) m.box('gear', p[i], [2, 1.2, 2], rope([110, 92, 70]));
    m.bar('loose', p[5], [-10, 37.6, z - 14.4], [0.5, 0.5], chain());
    // A jar of something that glows by itself. No flame, so nothing has to flicker.
    const G = paint((P) => { P.fill((x, y) => tone([206, 220, 140], (x + 2 * y) % 5 === 0 ? 0.8 : 1.15 - 0.25 * (y / P.h))); for (let y = 0; y < P.h; y++) for (let x = 0; x < P.w; x++) P.set(x, y, tone([214, 226, 150], (x * 3 + y * 5) % 7 < 2 ? 0.82 : 1.1), 0.95); });
    m.box('loose', [-10, 37.2, z - 14.4], [3.6, 0.8, 3.6], R).box('loose', [-10, 34.8, z - 14.4], [3, 4.4, 3], G).box('loose', [-10, 32.4, z - 14.4], [3.8, 0.8, 3.8], R);
    for (const [x, c] of [[1, 1], [1, -1], [-1, 1], [-1, -1]]) m.box('loose', [-10 + x * 1.7, 34.8, z - 14.4 + c * 1.7], [0.5, 4.6, 0.5], R);
    straps(m, fit);
}

/**
 * The flier: wings of thin gray skin on bones that aren't its own. Folded, their wrists stand above its head and they
 * close round it like a coat. They take the place of a chestplate, as an elytra does. spread: 0 folded, 1 open.
 */
export function wings(m, fit, { spread = 0 } = {}) {
    const z = fit.back + 1, B = bone([204, 192, 166]), M = [134, 124, 140], at = (e, w, q) => w.map((v, j) => v + (e[j] - v) * q);
    const skinOf = (last) => paint((P) => {
        const { w, h, r } = P;
        // Lit where it is stretched, dark in the hollows, with veins that run down from the wrist.
        P.fill((x, y) => tone(M, (1.12 - 0.34 * Math.sin((Math.PI * (x + 0.5)) / w)) * ((x + y) & 1 ? 0.95 : 1.04)));
        for (let i = 0; i < Math.max(1, w * h / 34); i++) P.walk(Math.floor(r() * w), 0, 0, 1, h, (x, y) => P.set(x, y, mix(tone(M, 0.7), [112, 58, 72], 0.5)), 0.25);
        if (last && P.side) for (let x = 0; x < w; x++) { const up = Math.round(h * 0.75 * Math.sin((Math.PI * (x + 0.5)) / w)); for (let y = h - up; y < h; y++) P.set(x, y, [0, 0, 0], 0, 0); P.mul(x, h - up - 1, 0.55); }
        if (last && P.f === 'down') px(P);
    });
    const px = (P) => { for (let y = 0; y < P.h; y++) for (let x = 0; x < P.w; x++) P.set(x, y, [0, 0, 0], 0, 0); };
    for (const [n, s] of [['r', 1], ['l', -1]]) {
        const root = [2.2 * s, 22, z], wrist = spread ? [14 * s, 30, z + 1] : [7.6 * s, 37, z + 3];
        const tips = spread ? [[36, 25, 1], [32, 9, 3], [21, 1, 3], [9, 3, 1.6]] : [[13.6, 9, -4.6], [13, 1.4, 0.6], [8.4, 0.8, 3.4], [2, 3.4, 3.2]];
        m.bar('gear', root, wrist, [2, 2], B).box('gear', wrist, [2.6, 2.4, 2.6], B);
        m.path('gear', [[...wrist, 1.3], [wrist[0] + 1.4 * s, wrist[1] + 3, wrist[2] - 0.6, 1], [wrist[0] + 1 * s, wrist[1] + 6, wrist[2] - 2.4]], horn);
        tips.forEach(([x, y, d], i) => {
            const t = [x * s, y, z + d], knee = at(t, wrist, 0.45).map((v, j) => v + (j === 0 ? 0.9 * s : j === 2 ? 0.5 : 0));
            m.path('gear', [[...wrist, 1.3], [...knee, 1], t], B, { over: 0.6 });
            if (!i) return;
            const e = [tips[i - 1][0] * s, tips[i - 1][1], z + tips[i - 1][2]], K = 7;
            for (let k = 0; k < K; k++) {
                const lo = k / K, hi = (k + 1.1) / K, mid = (lo + hi) / 2, A = at(e, wrist, mid), C = at(t, wrist, mid), side = A.map((v, j) => C[j] - v), w = Math.hypot(...side);
                const c = A.map((v, j) => (v + C[j]) / 2), mean = e.map((v, j) => (v + t[j]) / 2 - wrist[j]), len = Math.hypot(...mean) * (hi - lo);
                // Turned so that its width runs from bone to bone and its length away from the wrist.
                const Y = mean.map((v) => -v / Math.hypot(...mean)), dot = side.reduce((q, v, j) => q + v * Y[j], 0), X0 = side.map((v, j) => v - Y[j] * dot), l = Math.hypot(...X0) || 1, X = X0.map((v) => v / l);
                const Z = [X[1] * Y[2] - X[2] * Y[1], X[2] * Y[0] - X[0] * Y[2], X[0] * Y[1] - X[1] * Y[0]], D = 180 / Math.PI;
                m.box('gear', c, [Math.max(1, w), len, 0.3], skinOf(k === K - 1), { rot: [Math.atan2(Y[2], Z[2]) * D, Math.asin(Math.max(-1, Math.min(1, -X[2]))) * D, Math.atan2(X[1], X[0]) * D] });
            }
        });
    }
    straps(m, fit);
    m.box('body', [0, 19, fit.front - 0.5], [2.6, 2.6, 0.8], metal(RUST, { rust: 0.5 }));
}

/** The brewer: a yoke with bottles on strings. One of them watches. */
export function yoke(m, fit) {
    const z = fit.back + 2.4, W = wood([108, 78, 54]);
    m.box('gear', [0, 27.4, z], [11, 2, 1.8], W);
    for (const s of [1, -1]) m.bar('gear', [5 * s, 27.4, z], [11 * s, 28.8, z], [1.8, 1.6], W).bar('gear', [10.6 * s, 28.8, z], [16 * s, 28, z], [1.5, 1.5], W).box('gear', [2.6 * s, 24.6, z - 0.4], [1.2, 5, 1.2], W);
    const B = [[-15, 6, 0, [118, 170, 92]], [-12, 9.5, 1, [150, 78, 170]], [-9.4, 5, 0, [196, 120, 60]], [9.6, 8.6, 1, [96, 150, 170]], [12.4, 5, 0, [172, 60, 66]], [15, 8, 2, [196, 190, 170]]];
    for (const [x, l, kind, c] of B) {
        const y = 28 - l, w = kind === 1 ? 3 : 2.6, h = kind === 2 ? 4 : kind ? 3 : 3.8;
        m.box('loose', [x, y + l / 2 + 0.4, z], [0.4, l, 0.4], rope()).box('loose', [x, y, z], [1.2, 1.4, 1.2], paint((P) => P.fill(() => [128, 132, 124]))).box('loose', [x, y + 0.9, z], [1.5, 0.7, 1.5], strapMat);
        m.box('loose', [x, y - 0.5 - h / 2, z], [w, h, w], kind === 2 ? flat([112, 128, 112]) : bottle(c, 0.42));
        // The eye turns with whoever walks by.
        if (kind === 2) m.box('loose', [x, y - 2.8, z - 1], [2.2, 2.6, 1.4], mark(flat([226, 218, 190], 0.45), ['..', '.k', '.k'], { k: [40, 22, 30] }));
    }
    // A box of glass on the back, corks in a row.
    m.box('gear', [0, 19.4, z + 0.2], [8.4, 8.4, 3], wood([96, 70, 50])).box('gear', [0, 19.5, z + 1.6], [6.8, 6.8, 0.5], pit);
    for (const [i, c] of [[118, 170, 92], [172, 60, 66], [150, 78, 170], [196, 120, 60]].entries()) m.box('gear', [-2.5 + i * 1.7, 18.2 + (i % 2) * 0.4, z + 1.9], [1.3, 4, 0.9], bottle(c, 0.35));
    straps(m, fit);
}

/** The butcher: an apron down to the hooves over whatever it wears, and a rack of clean hooks above its head. */
export function apron(m, fit) {
    const z = fit.front - 0.45, A = leather([164, 134, 106], { seam: false }), L = leather([154, 122, 96], { seam: false, stain: [108, 50, 46] }), I = metal([132, 130, 134], { rust: 0.3 });
    m.box('body', [0, 18.3, z], [8, 8.6, 0.6], A).box('body', [0, 13.4, z - 0.2], [10.4, 1.4, 0.8], strapMat);
    for (const s of [1, -1]) m.box('body', [3 * s, 23.4, z + 0.1], [1.2, 2.6, 0.6], strapMat).box('body', [3.2 * s, 24.4, (z + fit.back) / 2], [1.2, 0.6, fit.back - z], strapMat);
    // The lower part hangs from the belt and is pushed by the knees.
    m.bone('apron', 'body', [0, 13, z]);
    m.box('apron', [0, 7.4, z - 0.3], [11.4, 11.6, 0.7], L);
    for (const s of [1, -1]) m.box('apron', [5.8 * s, 7.8, z + 1.1], [0.6, 10.4, 2.8], A);
    m.box('apron', [2.6, 10.4, z - 0.85], [4, 3.4, 0.6], leather([118, 86, 66]));
    // The rack.
    const r = fit.back + 2.2, X = 7.2;
    m.box('gear', [0, 20, r], [8, 1.2, 1.2], I);
    for (const s of [1, -1]) m.path('gear', [[3.4 * s, 14, r, 1.3], [3.8 * s, 24, r, 1.3], [X * s, 30, r + 0.6, 1.3], [X * s, 43, r - 1.4, 1.2]], I);
    m.bar('gear', [-9.6, 42.6, r - 1.4], [9.6, 42.6, r - 1.4], [1.4, 1.4], I);
    const hook = (x, l, d = 1) => {
        const y = 42 - l, o = r - 1.4;
        m.box('loose', [x, y + l / 2, o], [0.7, l, 0.7], chain([140, 140, 146]));
        m.path('loose', [[x, y, o, 1], [x, y - 2.6, o, 1], [x + 1.4 * d, y - 4.2, o, 1], [x + 3 * d, y - 3.6, o, 0.9], [x + 3.4 * d, y - 1.6, o]], metal([176, 176, 180]));
    };
    hook(-9, 5, -1); hook(9, 9, 1); hook(-4.6, 1.4, 1); hook(2.4, 0.8, 1);
    // One hook holds a boot. It isn't a piglin's.
    const bx = 12, by = 42 - 9 - 6.4;
    m.box('loose', [bx, by + 1, r - 1.4], [2.2, 4.4, 2.4], leather([74, 52, 44])).box('loose', [bx, by - 1.6, r - 2.4], [2.2, 1.6, 4.4], leather([74, 52, 44])).box('loose', [bx, by - 2.6, r - 2.4], [2.4, 0.5, 4.6], leather([44, 34, 34], { seam: false }));
}

/** The royal guard: the standard of the throne on its back, in all about 2.8 blocks high, and no ears, so that it can't tell what is said there. */
export function standard(m, fit) {
    const z = fit.back + 1.6, TOP = 39.7, G = metal(GOLD, { bright: 1.2 }), R = cloth([122, 32, 40], { hem: GOLD, mend: 0, fold: 0.8 });
    m.bar('gear', [0, 13, z], [0, TOP, z + 1.2], [1.4, 1.4], wood([72, 50, 46]));
    for (const y of [18, 24]) m.box('gear', [0, y, z + (y - 13) * 0.036], [2.2, 1.4, 2.2], G);
    // An empty crown on top, large enough for the head of a king.
    const c = [0, TOP, z + 1.2], R5 = 4.6;
    for (const [x, d, w, l] of [[0, -R5, 10.2, 1], [0, R5, 10.2, 1], [R5, 0, 1, 8.2], [-R5, 0, 1, 8.2]]) m.box('gear', [x, c[1], c[2] + d], [w, 2.4, l], G);
    m.box('gear', [0, c[1] - 0.6, c[2]], [8.4, 0.8, 1], G).box('gear', [0, c[1] - 0.6, c[2]], [1, 0.8, 8.4], G);
    // Points that stand apart, the one in front tallest, one at the side broken off.
    for (const [x, d, l] of [[-R5, -R5, 3.4], [R5, -R5, 3.4], [-R5, R5, 3.4], [R5, R5, 3.4], [0, -R5, 5.6], [0, R5, 4.6], [R5, 0, 1]]) m.box('gear', [x, c[1] + 1.9, c[2] + d], [x && d ? 1.8 : x ? 1 : 3, 1.5, x && d ? 1.8 : d ? 1 : 3], G).box('gear', [x, c[1] + 2.4 + l / 2, c[2] + d], [1.1, l, 1.1], G);
    m.box('gear', [0, TOP - 3.6, z + 1.2], [19, 1.4, 1.4], G);
    for (const s of [1, -1]) m.box('gear', [9.7 * s, TOP - 3.6, z + 1.2], [1.5, 2.8, 2.4], G);
    // Two narrow cloths hang from the bar past the shoulders to the heels.
    const eye = ['', 'gggg', 'gkkg', 'gkkg', 'gggg'];
    for (const s of [1, -1]) for (let i = 0; i < 4; i++) m.box('loose', [(6.6 + i * 0.15) * s, TOP - 8.4 - i * 8.7, z + 1.5 + [0, 0.6, 0.9, 0.5][i]], [5 - i * 0.2, 9.3, 0.5], i === 3 ? cloth([122, 32, 40], { hem: GOLD, tear: 0.3 }) : i ? cloth([122, 32, 40], { mend: 0, fold: 0.8 }) : mark(mark(R, eye, { g: GOLD, k: [48, 18, 24] }), eye, { g: GOLD, k: [48, 18, 24] }, 'south'), { rot: [[3, 3, 0, -3][i], 0, s * 1] });
    straps(m, fit, { mat: leather([108, 34, 40], { seam: false }) });
    m.box('body', [0, 19.6, fit.front - 0.8], [3, 3, 0.7], mark(metal(GOLD, { bright: 1.3 }), ['...', '.k.', '...'], { k: [60, 24, 24] }));
    // Where the ears were.
    for (const s of [1, -1]) m.box('head', [(fit.has[0] ? 5.2 : 4.9) * s, 29.4, 0.4], [1, 3, 3.6], G).box('head', [(fit.has[0] ? 5.8 : 5.4) * s, 29.4, 0.4], [0.6, 1.2, 1.4], pit);
}
