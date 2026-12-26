// What the two families are made of. A material is (face, width, height, random) => (x, y) => [r, g, b, glow, opacity].
import { mix, sh } from './suit.mjs';

const patches = (w, h, r) => {
    const n = Math.ceil(w / 3 + 1), g = [...Array(n * Math.ceil(h / 3 + 1))].map(() => r());
    return (x, y) => g[Math.floor(y / 3) * n + Math.floor(x / 3)];
};
/** Broad soft patches, a lit upper edge, a dark lower one. */
const surface = (light, dark, { edge = 1.14, foot = 0.72, grain = 0.06, night = 0 } = {}) => (f, w, h, r) => {
    const p = patches(w, h, r), col = [...Array(w)].map(() => 1 - grain * 2 * r());
    return (x, y) => {
        let c = sh(mix(light, dark, p(x, y) * 0.65), col[x] * (1 - grain * ((x + y) & 1)));
        if (y === 0 && h > 1) c = sh(c, edge);
        if (y === h - 1 && h > 2) c = sh(c, foot);
        if (f === 'down') c = sh(c, 0.6);
        // A faint light of its own on the upper edge, or the shape is lost at night.
        return [...c, night && y === 0 && h > 1 && f !== 'down' && f !== 'up' ? night : 0];
    };
};
/** Pixels drawn on one face, over a material: rows of characters, colors by character. */
export const stamp = (mat, rows, colors, face = 'north') => (f, w, h, r) => {
    const b = mat(f, w, h, r);
    return f !== face ? b : (x, y) => colors[rows[y]?.[x]] || b(x, y);
};
/** Fine lines that run down and wander. */
const cracked = (mat, color, amount, glow = 0) => (f, w, h, r) => {
    const b = mat(f, w, h, r), at = new Set();
    for (let k = 0; k < amount * w * h / 40 + (r() < amount * 0.5 ? 1 : 0) - 0.5; k++) {
        let x = Math.floor(r() * w), y = Math.floor(r() * h * 0.5);
        for (let s = 0; s < 2 + r() * h; s++) { if (x < 0 || y >= h || x >= w) break; at.add(y * w + x); if (r() < 0.65) y++; else x += r() < 0.5 ? -1 : 1; }
    }
    return (x, y) => (at.has(y * w + x) ? [...color, glow] : b(x, y));
};
/** Cloth with folds. tear: how much of its height the lower edge may lose. */
export const cloth = (base, tear = 0, dim = 0.3) => (f, w, h, r) => {
    const fold = [...Array(w)].map((_, x) => 0.9 + 0.2 * Math.sin(x * 1.9 + r())), g = [...Array(w * h)].map(() => r());
    let v = r() * tear * h;
    const cut = [...Array(w)].map(() => (v = Math.max(0, Math.min(tear * h, v + (r() - 0.5) * tear * h * 1.3))));
    return (x, y) => {
        let c = sh(base, fold[x] * (0.86 + g[y * w + x] * 0.2 + ((x + y) & 1) * 0.05) * (1 - (dim * y) / h));
        if (y === 0) c = sh(c, 1.2);
        if (f === 'down') c = sh(c, 0.6);
        return [...c, 0, tear && f !== 'up' && (f === 'down' || y >= h - cut[x]) ? 0 : 1];
    };
};

// Bone. Warm bone, dark flesh and sinew from the weapons, and one light: marrow.
export const MARROW = [214, 34, 96], MARROW_HOT = [255, 128, 170];
const plain = surface([186, 170, 134], [136, 118, 90]);
export const bone = {
    raw: cracked(plain, [84, 68, 52], 0.5),
    old: cracked(surface([176, 162, 132], [112, 98, 78], { night: 0.3 }), [58, 44, 38], 0.8),
    marrow: cracked(surface([168, 152, 124], [100, 86, 70], { night: 0.35 }), [52, 36, 34], 0.8),
    pale: surface([222, 212, 184], [184, 170, 142]),
    dark: surface([110, 94, 76], [72, 58, 48]),
    horn: surface([96, 78, 60], [56, 44, 38], { edge: 1.3, night: 0.35 }),
    tooth: (f, w, h) => (x, y) => [...mix([226, 214, 180], [150, 126, 92], h > 1 ? y / (h - 1) : 0.3), 0],
    pit: () => () => () => [20, 13, 16, 0],
    flesh: surface([98, 54, 64], [62, 32, 42]),
    sinew: surface([146, 84, 76], [104, 56, 54]),
    hide: surface([84, 62, 50], [58, 42, 36], { foot: 0.85 }),
    wrap: (f, w, h, r) => { const b = surface([92, 60, 54], [58, 36, 38])(f, w, h, r); return (x, y) => { const c = b(x, y); return (y + (x >> 1)) % 3 === 0 ? [...sh(c.slice(0, 3), 0.62), 0] : c; }; },
    cloth: (tear) => cloth([88, 32, 40], tear),
    vein: () => () => [201, 58, 52, 0.8],
    glow: (f, w, h, r) => () => [...mix(MARROW, MARROW_HOT, r() * r()), 1],
};
// Marrow is the coal in these bones: it breathes (see Embers.java).
bone.glow.ember = true;

// Rift. Black glass with a cold edge, a gray mask without a face, and the night sky where the body should be.
export const VIOLET = [150, 72, 255], STAR = [240, 228, 255];
const EDGE = [104, 106, 178], NIGHT = [46, 38, 76];
export const rift = {
    /** cut: which corner catches the light. */
    glass: (cut = 0, tip = false) => (f, w, h, r) => {
        const o = tip ? 1 : 2 + r() * 3;
        return (x, y) => {
            const d = x * (cut ? -1 : 1) + y * 0.7, band = !tip && h > 3 && Math.abs(d - o) < 0.8;
            let c = mix(NIGHT, [19, 14, 32], h > 1 ? y / (h - 1) : 0.4);
            if (band) c = mix(c, [120, 112, 176], 0.6);
            const rim = w > 1 && x === (cut ? w - 1 : 0);
            if (rim || w === 1) c = mix(c, EDGE, w === 1 ? (y % 5 === 1 ? 0.6 : 0.16) : 0.9);
            if (f === 'down') c = sh(c, 0.6);
            return [...c, rim ? 0.3 : 0];
        };
    },
    mask: (f, w, h, r) => { const b = surface([172, 166, 180], [126, 120, 138], { grain: 0.03, foot: 0.8, night: 0.4 })(f, w, h, r); return b; },
    shroud: (tear) => cloth([62, 53, 72], tear, 0.35),
    hood: cloth([66, 57, 78], 0, 0.15),
    wrap: (f, w, h, r) => { const b = cloth([56, 49, 64], 0, 0.1)(f, w, h, r); return (x, y) => { const c = b(x, y); return y % 3 === 0 ? [...sh(c.slice(0, 3), 0.72), 0] : c; }; },
    pit: () => () => () => [9, 6, 16, 0],
    /** The night sky, seen through the wearer. */
    sky: (f, w, h, r) => {
        const g = [...Array(w * h)].map(() => r()), a = r() * 6, b = r() * 6;
        return (x, y) => {
            const n = 0.5 + 0.5 * Math.sin(x * 0.6 + a + Math.sin(y * 0.4)) * Math.sin(y * 0.5 + b), v = g[y * w + x];
            if (v < 0.026) return [...(v < 0.008 ? STAR : [150, 124, 232]), 1];
            return [...mix([20, 13, 46], [70, 38, 128], n * n), 0.75];
        };
    },
    rim: () => () => () => [...VIOLET, 1],
    star: () => () => () => [...STAR, 1],
    /** A length of splinter: k runs from its root to its tip. */
    splinter: (k) => (f, w, h) => (x, y) => {
        const t = Math.min(1, k + 0.34 * (1 - y / h));
        if (t > 0.82) return [...STAR, 1];
        const core = w > 1 && x === Math.floor(w / 2);
        return core ? [...mix([112, 48, 206], STAR, t * t), 0.95] : [...mix([32, 22, 62], [84, 46, 168], t), 0.25 + t * 0.3];
    },
};
