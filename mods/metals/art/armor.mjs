// Plate armor in each metal of the three lines: the smith's own plate (mods/armor/art/plate.mjs) in the metal's colors, what
// runs through it, and a few shapes that only this metal has. They grow with the rarity, as everything does.
import { mix, sh } from '../../armor/art/suit.mjs';
import { dark, forged } from '../../armor/art/plain.mjs';
import { metal as plate } from '../../armor/art/plate.mjs';
import { colorOf } from './metals.mjs';

const wideFace = (f) => f !== 'up' && f !== 'down';
/** One flat color of a metal, a little darker towards its foot. */
const plain = (metal, c, foot = 0.8) => () => (f, w, h) => (x, y) => [...sh(colorOf(metal, c), f === 'down' ? 0.6 : h > 1 ? 1 - ((1 - foot) * y) / (h - 1) : 1), 0];

// What runs through a plate: for each pixel of a face a character, or nothing.
const grain = {
    diamond: (f, w, h, r) => { const a = Math.floor(r() * 9); return (x, y) => (w * h < 24 || h < 3 ? undefined : (x + y + a) % 9 === 0 && y > 0 ? '4' : (x + y + a) % 9 === 1 ? '1' : undefined); },
    netherite: (f, w, h, r) => { const g = [...Array(w * h)].map(() => r()); return (x, y) => (g[y * w + x] < 0.04 ? '2' : undefined); },
    // Steps inside every plate that has room for them.
    enderite: (f, w, h) => (x, y) => {
        if (w < 5 || h < 4) return undefined;
        const d = Math.min(x, y, w - 1 - x, h - 1 - y), low = y > (h - 1) / 2 && y === h - 1 - d;
        return d === 0 ? undefined : d === 1 ? (low ? '4' : 'k') : d === 2 ? (low ? '3' : '2') : 'k';
    },
    // Long slants, and only where there is room for them, or it looks like camouflage.
    cobalt: (f, w, h, r) => { const a = Math.floor(r() * 11); return (x, y) => { const s = (x * 2 + y + a) % 11; return w * h < 20 || h < 3 ? undefined : s < 2 && y ? '4' : s === 2 && y ? '1' : undefined; }; },
    // The last column and the last row are where the plate has just been.
    wraithsteel: (f, w, h) => (x, y) => (w > 4 && h > 2 && wideFace(f) ? (y === h - 1 && x > 1 ? 'g' : y === h - 2 && x > 0 ? 'k' : undefined) : undefined),
    starmetal: (f, w, h, r) => {
        const n = w * h > 60 ? 2 : w * h > 26 && h > 3 ? 1 : 0, at = [...Array(n)].map((_, i) => [Math.floor(r() * w * 0.45) + (i ? w >> 1 : 0), h - 1 - Math.floor(r() * h * 0.5), 4 + Math.floor(r() * 4)]);
        return (x, y) => { for (const [a, b, l] of at) { const t = x - a; if (t >= 0 && t < l && b - y === t) return t < 1 ? 'w' : t < 2 ? 'c' : t < l - 2 ? 'b' : 'a'; } return undefined; };
    },
    bloodiron: (f, w, h, r) => {
        const on = new Map();
        for (let k = 0; k < Math.floor((w * h) / 26); k++) {
            let x = Math.floor(r() * w), y = 0, to = r() < 0.5 ? -1 : 1;
            for (let s = 0; s < h * 2 && y < h; s++) { on.set(y * w + x, s % 7 === 5 ? 'v' : '3'); if (r() < 0.6) y++; else { x += to; if (x < 0 || x >= w) break; } if (r() < 0.25) to = -to; }
        }
        return (x, y) => on.get(y * w + x) ?? (on.has((y - 1) * w + x) && y ? '1' : undefined);
    },
    wrathsteel: (f, w, h, r) => {
        const cut = w * h > 24 && wideFace(f) && r() < 0.6, x0 = 1 + Math.floor(r() * (w - 2)), lean = r() < 0.5 ? 1 : -1;
        return (x, y) => { if (!cut) return undefined; const d = x - Math.round(x0 + lean * ((y - h / 2) * 0.5)); return d === 0 ? (y === 0 || y === h - 1 ? 'q' : 'v') : d === 1 ? 'q' : d === -1 ? '4' : undefined; };
    },
    eclipse: (f, w, h, r) => {
        const g = [...Array(w * h)].map(() => r());
        return (x, y) => (g[y * w + x] < 0.07 ? '2' : undefined);
    },
};
const steelOf = (metal, form) => (o) => {
    // Between the steps of the ramp, and a little of plain steel in it: it was forged, not painted.
    const calm = (a, b, t) => mix(mix(colorOf(metal, a), colorOf(metal, b), t), [118, 120, 130], 0.12);
    const [light, low, edge] = { eclipse: [0.75, 0.6, 0.35], cobalt: [0.08, 0, 0], bloodiron: [0.05, 0, 0] }[metal] ?? [0.45, 0.25, 0.35];
    const base = forged(calm('2', '3', light), calm('1', '2', low), calm('3', '4', edge))(o);
    return (f, w, h, r) => {
        const b = base(f, w, h, r), g = grain[metal](f, w, h, r, form);
        return (x, y) => {
            const c = g(x, y);
            // Not brighter than the light on the plate, or it looks painted on.
            return c === undefined ? b(x, y) : [...sh(colorOf(metal, c), f === 'down' ? 0.6 : 1 - (0.22 * y) / Math.max(1, h - 1)), 0];
        };
    };
};
const of = (form, a) => a[form - 1];
/** Where a plate was a moment ago: only the edge it left last is bright, and towards the plate it is gone. A frame all round would look like a pane. */
const ghost = (f, w, h) => (x, y) => {
    const late = h - 1 - y, t = 1 - late / Math.max(1, h - 1);
    if (late === 0 && h > 1) return [...sh(colorOf('wraithsteel', 'g'), 0.95), 0];
    if (h === 1) return [...sh(colorOf('wraithsteel', 'g'), 0.8), 0];
    return [...mix(colorOf('wraithsteel', '1'), colorOf('wraithsteel', 'h'), Math.min(1, 0.1 + 0.9 * t * t + (late === 1 ? 0.2 : 0))), 0];
};

/** The black disc with its bright edge, as three boxes that make it round, and a rim behind. */
function sun(m, bone, [x, y, z], r, o = {}) {
    const rim = plain('eclipse', '4', 0.62)(), hole = plain('eclipse', 'k', 1)();
    for (const [a, b] of [[1, 0.5], [0.5, 1], [0.8, 0.8]]) m.box(bone, [x, y, z], [2 * r * a, 2 * r * b, 0.6], rim, o);
    const q = r - 0.75;
    for (const [a, b] of [[1, 0.5], [0.5, 1], [0.8, 0.8]]) m.box(bone, [x, y, z - 0.25], [2 * q * a, 2 * q * b, 0.6], hole, o);
}

const own = {
    diamond: {},
    netherite: {},
    enderite: {
        crest(m, form, S) {
            // The head goes up in steps.
            m.box('head', [0, 34.6, 0], [6.4, 1, 6.6], S);
            if (form > 3) m.box('head', [0, 35.5, 0], [4.4, 1, 4.6], S);
            if (form > 4) m.box('head', [0, 36.4, 0], [2.4, 1, 2.6], S);
        },
        add({ m, sides }, S, D, form) {
            m.piece = 'chestplate';
            const z = of(form, [-4, -4.2, -4.9, -5.1, -5.4]), k = of(form, [0.7, 0.8, 0.95, 1.1, 1.3]);
            // Square in square, each deeper: the frame stands out, the middle is dark.
            for (const [a, b, c, e] of [[0, 2.1 + k, 4.6 + 2 * k, 0.9], [0, -2.1 - k, 4.6 + 2 * k, 0.9]]) m.box('body', [a, 19.2 + b, z], [c + 0.4, e, 0.9], S);
            for (const s of [1, -1]) m.box('body', [(2 + k) * s, 19.2, z], [0.9, 3.6 + 2 * k, 0.9], S);
            m.box('body', [0, 19.2, z + 0.45], [3.6 + 2 * k, 3.6 + 2 * k, 0.4], plain('enderite', 'k', 1)());
            m.box('body', [0, 19.2, z + 0.25], [1.7 + k, 1.7 + k, 0.4], plain('enderite', '2', 1)()).box('body', [0, 19.2, z + 0.05], [0.8 + k * 0.4, 0.8 + k * 0.4, 0.4], plain('enderite', 'k', 1)());
            m.box('body', [0, 17.7 - k * 0.6, z + 0.15], [3 + 1.6 * k, 0.5, 0.4], plain('enderite', '4', 1)());
            for (const { u, s, w, A } of sides) for (let i = 0; i < of(form, [1, 1, 2, 2, 3]); i++) m.box(u, [A(0.6 + i * 0.2), 26 + of(form, [0, 0.2, 0.5, 0.8, 1]) + i * 1, 0], [w - 0.2 - i * 0.9, 1.1, 4.4 - i * 1.1], S, { rot: [0, 0, -9 * s] });
        },
    },
    cobalt: {
        crest(m, form, S) {
            for (const [x, y, z, l] of [[0, 35, -2.6, 2.6], [0, 35.8, 0, 3.4], [0, 36, 2.8, 4], [0, 35.2, 5.2, 4]].slice(0, form)) m.box('head', [x, y, z], [0.7, l, 1.4], S, { rot: [-48, 0, 0] });
        },
        add({ m, sides }, S, D, form) {
            // Slivers on helmet, shoulders, elbows and heels, all leaning back as if in a storm.
            const L = of(form, [2.6, 3, 3.6, 4.2, 5.2]), lean = { rot: [-56, 0, 0] };
            m.piece = 'helmet';
            for (const s of [1, -1]) for (let i = 0; i < of(form, [1, 1, 2, 2, 3]); i++) m.box('head', [(5.2 + i * 0.1) * s, 31.4 - i * 1.9, 3.2 + i * 0.3], [0.6, L - i * 0.7, 1.2], S, lean);
            m.piece = 'chestplate';
            for (const { u, f, O } of sides) {
                for (let i = 0; i < of(form, [1, 2, 2, 3, 3]); i++) m.box(u, [O(0.9 + form * 0.22 - i * 0.1), 25.6 + form * 0.25 - i * 1.9, 2.6 + i * 0.2], [0.7, L + 0.8 - i * 0.6, 1.3], S, lean);
                if (form > 1) m.box(f, [O(1), 17.6, 2.6], [0.7, L, 1.2], S, lean);
            }
            m.piece = 'boots';
            for (const { b, L: at } of sides) m.box(b, [at(2.7), 5.2, 2.4], [0.7, L - 0.4, 1.1], S, lean);
        },
    },
    wraithsteel: {
        crest(m, form, S) {
            const G = ghost;
            const l = of(form, [1.4, 1.8, 2.4, 3, 3.6]);
            // A fin, and the same fin again behind it.
            m.box('head', [0, 34.2 + l / 2, 0], [0.9, l, 6.6], S, { rot: [-12, 0, 0] });
            m.box('head', [0, 35 + l / 2, 2.6 + form * 0.3], [0.5, l, 6.4], G, { rot: [-12, 0, 0] });
        },
        add({ m, sides }, S, D, form) {
            const G = ghost, H = plain('wraithsteel', 'h', 0.6)(), gap = of(form, [0.5, 0.6, 0.8, 1, 1.2]);
            // A pale sheet behind and outside of each plate, where the plate was a moment ago.
            m.piece = 'helmet';
            for (const s of [1, -1]) m.box('head', [(5.2 + gap) * s, 28.8, 1.6 + gap], [0.4, of(form, [4, 5, 6.4, 7, 7.6]), of(form, [3, 4, 5, 5.6, 6.4])], G);
            m.piece = 'chestplate';
            m.back = 1;
            m.box('body', [0, 19.6, 4 + gap], [of(form, [5, 5.6, 6.6, 7.2, 8]), of(form, [5, 6, 7.4, 8, 9]), 0.4], G);
            m.back = 0;
            for (const { u, f, s, O } of sides) {
                const k = of(form, [0.5, 0.75, 1, 1.3, 1.6]);
                m.box(u, [O(1.5 + k * 0.9 + gap), 23.8 + k * 0.4, 0.8], [0.4, of(form, [3, 3.6, 4.6, 5.4, 6.4]), of(form, [4, 4.6, 5.2, 6, 6.8])], G, { rot: [0, 0, -9 * s] });
                if (form > 4) m.box(u, [O(2.6 + k * 0.9 + gap), 24.6 + k * 0.4, 1.8], [0.35, 4.6, 5], H, { rot: [0, 0, -9 * s] });
                if (form > 2) m.box(f, [O(1.4 + gap), 15.2, 0.6], [0.4, 3.6, 4], G);
            }
            m.piece = 'boots';
            for (const { b, L } of sides) m.box(b, [L(3 + gap * 0.8), 4, 0.8], [0.4, of(form, [2.6, 3, 3.6, 4, 4.4]), 3.4], G);
        },
    },
    starmetal: {
        crest(m, form, S) { tail(m, 'head', [0, 34.6, -4.4], [0, 37 + form * 0.3, 8 + form * 0.9], 1.7, S); },
        add({ m, sides }, S, D, form) {
            // Bright heads in front, and what they drag behind them.
            const l = of(form, [3.6, 4.4, 5.4, 6.6, 8]);
            m.piece = 'helmet';
            for (const s of [1, -1]) tail(m, 'head', [5.1 * s, 31, -3.4], [(5.6 + l * 0.12) * s, 32 + l * 0.24, 1.6 + l], of(form, [0.9, 1, 1.1, 1.2, 1.3]), S);
            m.piece = 'chestplate';
            for (const { u, f, O } of sides) {
                const k = of(form, [0.5, 0.75, 1, 1.3, 1.6]);
                tail(m, u, [O(0.9 + k), 25.8 + k * 0.7, -2.8 - k * 0.4], [O(1.6 + k), 27.6 + l * 0.32, 1.2 + l], 1.5, S);
                if (form > 2) tail(m, u, [O(1.3 + k), 22.4, -2.8], [O(1.8 + k), 23.4 + l * 0.1, l - 0.4], 1.1, S);
                if (form > 1) tail(m, f, [O(0.9), 17.6, -1.6], [O(1.2), 18.8, 0.6 + l * 0.7], 1, S);
            }
            m.piece = 'boots';
            for (const { b, L } of sides) tail(m, b, [L(2.8), 5.2, -2.4], [L(3.1), 6.8, 1 + l * 0.45], 0.9, S);
        },
    },
    bloodiron: {
        crest(m, form, S) {
            // A root that lies over the skull, and from Rare on rises from it as a bent thorn on each side.
            const T = plain('bloodiron', '1', 0.8)(), k = form * 0.3;
            m.path('head', [[0, 33.6, -5, 1.2], [0.6, 34.9, -2.4, 1.4], [-0.4, 35, 0.6, 1.4], [0.5, 34.8, 3.4, 1.2], [0, 32, 5.3, 0.9]], T, { over: 0.4 });
            if (form > 2) for (const s of [1, -1]) m.path('head', [[4.6 * s, 32.6, -2.6, 1.7], [6 * s, 33.4, -2.2, 1.4], [6.8 * s, 34.8 + k * 0.6, -1.2, 1.1], [6.6 * s, 36.2 + k, 0.4, 0.7]], T, { over: 0.4 });
        },
        add({ m, sides }, S, D, form) {
            const V = plain('bloodiron', '3', 0.62)(), T = plain('bloodiron', '1', 0.8)(), t = of(form, [0.6, 0.7, 0.8, 0.9, 1]), z = of(form, [-3.9, -4, -4.7, -5, -5.3]);
            m.piece = 'chestplate';
            const o = { over: 0.2 };
            m.path('body', [[-0.4, 13.8, z + 1.4, t], [0.6, 16.4, z + 0.5, t * 1.2], [-0.3, 18.8, z, t * 1.3], [1.4, 21, z, t], [3.6, 22.8, z + 0.5, t * 0.8], [4.4, 23.6, z + 1.3, t * 0.7]], V, o);
            m.path('body', [[-0.3, 18.8, z, t], [-2.2, 20.4, z, t], [-3.6, 22.8, z + 0.6, t * 0.8], [-4.2, 23.8, z + 1.4, t * 0.7]], V, o);
            if (form > 2) m.path('body', [[0.6, 16.4, z + 0.5, t * 0.8], [2.8, 17.4, z + 0.5, t * 0.7], [3.9, 16.2, z + 0.9, t * 0.6]], V, o);
            m.box('body', [-0.3, 18.8, z - 0.1], [1.7 + form * 0.12, 1.9 + form * 0.12, 1], V);
            for (const { u, f, O } of sides) {
                const k = of(form, [0.5, 0.75, 1, 1.3, 1.6]), n = of(form, [1, 1, 2, 2, 3]);
                // Thorns, no two alike.
                for (let i = 0; i < n; i++) {
                    const z0 = [0.6, -2.2, 3.2][i], far = [1, 0.62, 0.45][i] * (1 + k * 0.5);
                    m.path(u, [[O(0.6 + k * 0.8), 25 + k * 0.5, z0, 1.9 * (i ? 0.8 : 1)], [O(1.4 + k + far * 0.9), 26 + k * 0.6 + far * 0.7, z0 + 0.3, 1.4 * (i ? 0.8 : 1)], [O(1.2 + k + far * 1.5), 26.6 + k * 0.6 + far * 2.2, z0 + 1, 0.8]], T, { over: 0.4 });
                }
                if (form > 1) m.path(f, [[O(0.6), 17, 0.4, 1], [O(1.6), 18.6, 1.4, 0.8], [O(1.7), 20 + form * 0.2, 2.8, 0.6]], T);
                m.path(f, [[O(0.6), 13.4, -1, t], [O(0.7), 15.2, 0.8, t], [O(0.7), 16.8, -0.4, t]], V, o);
            }
            m.piece = 'boots';
            for (const { b, L } of sides) m.path(b, [[L(-0.6), 1.8, -3.4, t], [L(0.6), 3.6, -3.7, t], [L(-0.2), 5.2, -3.9, t]], V, o);
        },
    },
    wrathsteel: {
        crest(m, form, S) {
            // Split from brow to neck, and stapled.
            for (const s of [1, -1]) m.box('head', [1.7 * s, 34.8, 0], [1.4, 1.4, 8.6], S, { rot: [0, 0, 14 * s] });
            m.box('head', [0, 34.3, 0], [1.6, 0.7, 8.4], plain('wrathsteel', 'v', 1)());
            for (const z of form > 3 ? [-3, 0, 3] : [-2, 2]) m.box('head', [0, 35.4, z], [4.6, 0.7, 0.9], plain('wrathsteel', '4')());
        },
        add({ m, sides }, S, D, form) {
            const red = plain('wrathsteel', 'v', 0.6)(), deep = plain('wrathsteel', 'q', 0.8)(), pin = plain('wrathsteel', '4', 0.75)(), z = of(form, [-3.95, -4.05, -4.8, -5.05, -5.3]), n = of(form, [2, 2, 3, 3, 4]);
            m.piece = 'chestplate';
            const cut = { rot: [0, 0, 24], pivot: [0, 18.8, z] }, h = of(form, [6, 6.6, 7.4, 8, 8.8]), w = of(form, [0.9, 1, 1.3, 1.5, 1.9]);
            // The lips of the tear stand out, what is between them lies deeper.
            for (const s of [1, -1]) m.box('body', [(w / 2 + 0.35) * s, 18.8, z], [0.8, h, 0.8], S, cut);
            m.box('body', [0, 18.8, z + 0.15], [w, h - 0.4, 0.5], red, cut).box('body', [0, 18.8, z + 0.05], [w * 0.35, h - 1.8, 0.5], deep, cut);
            for (let i = 0; i < n; i++) m.box('body', [0, 18.8 + (i - (n - 1) / 2) * (h / n), z - 0.45], [w + 2.6, 0.7, 0.6], pin, { ...cut, rot: [0, 0, 24 + (i % 2 ? 7 : -6)] });
            for (const { u, f, s, w: aw, A, O } of sides) {
                const k = of(form, [0.5, 0.75, 1, 1.3, 1.6]);
                // Broken upwards: jagged stumps on the shoulders, the right side worse than the left.
                for (let i = 0; i < of(form, [1, 2, 3, 3, 4]) - (s < 0 && form > 1 ? 1 : 0); i++) m.box(u, [O(0.5 + k * 0.5 - (i % 2) * 0.8), 26.4 + k * 0.8 + (i % 2) * 0.5, -2.4 + i * 1.7], [1.1, [2.2, 3.4, 2.6, 3.8][i] * (0.6 + k * 0.3), 1.5], S, { rot: [(i - 1.5) * 9, 0, -16 * s] });
                if (form > 2) m.box(u, [O(1.25 + k * 0.72), 22, 0.2], [0.5, 4, 0.9], red, { rot: [18, 0, 5 * s] }).box(u, [O(1.45 + k * 0.75), 22.6, 0.2], [0.5, 0.7, 3], pin, { rot: [8, 0, 5 * s] }).box(u, [O(1.45 + k * 0.75), 21.2, 0], [0.5, 0.7, 3], pin, { rot: [-9, 0, 5 * s] });
                m.box(f, [A(0), 15, -2.85], [0.8, 2.6, 0.5], red, { rot: [0, 0, 20 * s] }).box(f, [A(0), 15, -3.15], [aw - 1.4, 0.6, 0.5], pin, { rot: [0, 0, -8 * s] });
            }
            m.piece = 'boots';
            for (const { b, s, L } of sides) if (form > 1) m.box(b, [L(0.1), 3.6, form > 2 ? -3.75 : -3.3], [0.8, 3, 0.5], red, { rot: [0, 0, 18 * s] }).box(b, [L(0.1), 3.6, form > 2 ? -4.05 : -3.6], [2.6, 0.6, 0.5], pin);
        },
    },
    eclipse: {
        crest(m, form, S) { m.box('head', [0, 34.6, 0], [1.4, 0.9, 8], S); },
        add({ m, sides }, S, D, form) {
            const z = of(form, [-3.9, -4.1, -4.9, -5.2, -5.5]), r = of(form, [2.2, 2.5, 2.9, 3.3, 3.8]);
            m.piece = 'chestplate';
            // The rays that are left stand off the hole.
            for (const [d, l] of of(form, [[], [[90, 1.4]], [[90, 1.8], [35, 1.4], [145, 1.4]], [[90, 2], [40, 1.8], [140, 1.8], [-90, 1.4]], [[90, 2], [45, 2.4], [135, 2.4], [0, 1.6], [180, 1.6], [-45, 1.8], [-135, 1.8], [-90, 2.2]]])) {
                const x = Math.cos((d * Math.PI) / 180), y = Math.sin((d * Math.PI) / 180);
                m.bar('body', [x * (r - 0.6), 19 + y * (r - 0.6), z + 0.1], [x * (r + l), 19 + y * (r + l), z + 0.3], 0.8, S);
            }
            sun(m, 'body', [0, 19, z], r);
            for (const { u, s, O } of sides) if (form > 1) {
                const k = of(form, [0.5, 0.75, 1, 1.3, 1.6]), q = of(form, [0, 1.5, 1.8, 2, 2.3]), rim = plain('eclipse', '4', 0.62)(), hole = plain('eclipse', 'k', 1)();
                for (const [a, b] of [[1, 0.5], [0.5, 1], [0.8, 0.8]]) m.box(u, [O(1.35 + k * 0.9), 23.4, 0], [0.7, 2 * q * a, 2 * q * b], rim, { rot: [0, 0, -4 * s] }).box(u, [O(1.6 + k * 0.9), 23.4, 0], [0.7, 2 * (q - 0.6) * a, 2 * (q - 0.6) * b], hole, { rot: [0, 0, -4 * s] });
            }
            if (form > 3) {
                // Behind the head what is left of a corona, broken on one side.
                m.piece = 'helmet';
                const R0 = form > 4 ? 7.4 : 6.6;
                for (let i = 0; i < (form > 4 ? 9 : 7); i++) {
                    const a = ((-28 + i * 26) * Math.PI) / 180, l = [2.4, 1.4, 3, 1.6, 3.6, 1.6, 3, 1.4, 1][i] * (form > 4 ? 1 : 0.7);
                    m.bar('head', [Math.cos(a) * (R0 - 2.4), 29.6 + Math.sin(a) * (R0 - 2.4), 5.4], [Math.cos(a) * (R0 + l), 29.6 + Math.sin(a) * (R0 + l), 5.9], [0.9, 0.7], S);
                }
                for (let i = 0; i < (form > 4 ? 8 : 6); i++) { const a = ((-15 + i * 26) * Math.PI) / 180; m.box('head', [Math.cos(a) * (R0 - 0.6), 29.6 + Math.sin(a) * (R0 - 0.6), 5.6], [1, 3.6, 0.8], S, { rot: [0, 0, (a * 180) / Math.PI] }); }
            }
        },
    },
};
/** A tail from its head backwards: bright in front, thinner and darker behind. */
function tail(m, bone, a, b, th, S) {
    const at = (t) => a.map((v, i) => v + (b[i] - v) * t), c = ['w', 'c', 'b', 'a'].map((k) => plain('starmetal', k, 0.85)());
    m.bar(bone, at(0), at(0.1), th * 0.9, c[0]).bar(bone, at(0.1), at(0.28), th, c[1]).bar(bone, at(0.28), at(0.6), th * 0.85, S).bar(bone, at(0.6), at(0.84), th * 0.6, S).bar(bone, at(0.84), at(1), th * 0.35, S);
    m.bar(bone, at(0.08).map((v, i) => v + (i === 1 ? th * 0.42 : 0)), at(0.56).map((v, i) => v + (i === 1 ? th * 0.4 : 0)), th * 0.5, c[2]);
}

export function armor(metal, form, slim = false) {
    const { crest, add } = own[metal];
    return plate(form, slim, {
        id: `plate_${metal}`, steel: steelOf(metal, form),
        dim: ['diamond', 'netherite'].includes(metal) ? undefined : () => forged(mix(colorOf(metal, '2'), [74, 73, 88], 0.55), mix(colorOf(metal, '0'), [40, 38, 50], 0.6), mix(colorOf(metal, '3'), [124, 122, 146], 0.5))(),
        crest: crest && ((m, f, S) => crest(m, f, S)), add: add && ((all, S, D) => add(all, S, D, form)),
    });
}
export const suits = Object.keys(own);
export { dark };
