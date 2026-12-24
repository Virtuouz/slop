// Draws weapons from parts: flat shapes in weapon space become pixels, shaded by material.
//
// Weapon space: u runs from the pommel (bottom left) to the tip (top right) of the picture, v runs
// across it, positive towards the upper left, which is the weapon's back. A 32 pixel picture is
// about 45 units long.
export const N = 32;
const HALF = Math.SQRT1_2;

export const hex = (s) => [1, 3, 5].map((i) => parseInt(s.slice(i, i + 2), 16));
const mix = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * t));

/** Five steps from outline to shine. Only the color is needed, so a data pack's material works. */
export function ramp(color) {
    const c = hex(color), dark = [14, 10, 18];
    return [mix(dark, c, 0.14), mix(dark, c, 0.36), mix(dark, c, 0.6), mix(dark, c, 0.84), mix(c, [255, 250, 235], 0.25)];
}

export const materials = {
    iron: { ramp: ramp('#B4B6C0'), grain: 'pits' },
    bone: { ramp: ramp('#E6D8B4'), grain: 'veins' },
};

// What isn't the material keeps its own color.
const fixed = {
    leather: ramp('#7A5238'),
    wood: ramp('#6B5446'),
    linen: ramp('#B7AC93'),
    cloth: ramp('#4C3A52'),
    wax: ramp('#A8362C'),
    tallow: ramp('#DCC99A'),
    blood: ramp('#6E2420'),
    sinew: ramp('#9C5A55'),
    flesh: ramp('#6A3D4C'),
    tooth: ramp('#EDE3C8'),
    dark: ramp('#3A3440'),
};
const flat = {
    hole: [16, 10, 16],
    flame: [255, 196, 92],
    flameCore: [255, 244, 200],
    iris: [232, 172, 42],
    irisEdge: [150, 84, 24],
    vein: [201, 58, 52],
    soul: [150, 222, 190],
};
export const glows = new Set(['flame', 'flameCore', 'iris', 'soul']);

// Shapes. d is the thickness in pixels, for the 3D models.
export const poly = (k, pts, d = 1, o = {}) => ({ k, d, ...o, test: inPoly(pts) });
export const circ = (k, u, v, r, d = 1, o = {}) => ({ k, d, ...o, test: (a, b) => (a - u) ** 2 + (b - v) ** 2 <= r * r });
export const oval = (k, u, v, ru, rv, d = 1, o = {}) => ({ k, d, ...o, test: (a, b) => ((a - u) / ru) ** 2 + ((b - v) / rv) ** 2 <= 1 });
/** A stroke through points [u, v, width]; the width runs smoothly from point to point. */
export const line = (k, pts, d = 1, o = {}) => ({
    k, d, ...o,
    test: (a, b) => pts.slice(1).some(([u2, v2, w2], i) => {
        const [u1, v1, w1] = pts[i];
        const du = u2 - u1, dv = v2 - v1;
        const t = Math.max(0, Math.min(1, ((a - u1) * du + (b - v1) * dv) / (du * du + dv * dv || 1)));
        return Math.hypot(a - u1 - du * t, b - v1 - dv * t) <= (w1 + (w2 - w1) * t) / 2;
    }),
});
function inPoly(pts) {
    return (a, b) => {
        let inside = false;
        for (let i = 0, j = pts.length - 1; i < pts.length; j = i++) {
            const [ui, vi] = pts[i], [uj, vj] = pts[j];
            if (vi > b !== vj > b && a < ((uj - ui) * (b - vi)) / (vj - vi) + ui) inside = !inside;
        }
        return inside;
    };
}
/** A shape moved along the weapon. */
export const moved = (shapes, du, dv = 0) => shapes.map((s) => ({ ...s, test: (a, b) => s.test(a - du, b - dv) }));
export const curve = (p0, p1, p2, w0, w1, steps = 10) => [...Array(steps + 1)].map((_, i) => {
    const t = i / steps, s = 1 - t;
    return [0, 1].map((k) => s * s * p0[k] + 2 * s * t * p1[k] + t * t * p2[k]).concat(w0 + (w1 - w0) * t);
});

/** How far out on one side (+1 back, -1 front) the shapes reach at u, or null. */
export function edge(shapes, u, side) {
    for (let v = 18; v >= -18; v -= 0.25) {
        if (shapes.some((s) => s.k !== 'erase' && s.k !== 'hole' && s.test(u, v * side))) return v * side;
    }
    return null;
}

/** The outermost point of the shapes on a ray from (u, v), for what grows around a hammer head. */
export function ray(shapes, u, v, degrees) {
    const du = Math.cos((degrees * Math.PI) / 180), dv = Math.sin((degrees * Math.PI) / 180);
    for (let r = 16; r >= 0; r -= 0.25) {
        const a = u + du * r, b = v + dv * r;
        if (shapes.some((s) => s.k !== 'erase' && s.k !== 'hole' && s.test(a, b))) return { u: a, v: b, du, dv };
    }
    return null;
}

const toUv = (x, y) => [(x + (N - y)) * HALF, (N - y - x) * HALF];

/** Pixels of the shapes, later ones on top: {k, d, part} or null. */
export function raster(shapes) {
    const out = [];
    for (let y = 0; y < N; y++) {
        for (let x = 0; x < N; x++) {
            const hits = new Array(shapes.length).fill(0);
            let empty = 0;
            for (let j = 0; j < 4; j++) {
                for (let i = 0; i < 4; i++) {
                    const [u, v] = toUv(x + (i + 0.5) / 4, y + (j + 0.5) / 4);
                    let top = -1;
                    for (let s = shapes.length - 1; s >= 0; s--) {
                        if (shapes[s].test(u, v)) { top = s; break; }
                    }
                    if (top < 0 || shapes[top].k === 'erase') empty++;
                    else hits[top]++;
                }
            }
            const best = hits.indexOf(Math.max(...hits));
            const s = shapes[best];
            out.push(16 - empty >= 7 ? { k: s.k, d: s.d, id: best, flatShade: s.flatShade } : null);
        }
    }
    return out;
}

const noise = (x, y) => {
    const n = Math.sin(x * 127.1 + y * 311.7) * 43758.5453;
    return n - Math.floor(n);
};

/** RGBA of a rastered weapon in a material, lit from the upper left. */
export function paint(cells, material) {
    const px = new Uint8ClampedArray(N * N * 4);
    const at = (x, y) => (x < 0 || y < 0 || x >= N || y >= N ? null : cells[y * N + x]);
    for (let y = 0; y < N; y++) {
        for (let x = 0; x < N; x++) {
            const c = at(x, y);
            if (!c) continue;
            let color = flat[c.k];
            if (!color) {
                const r = c.k === 'm' ? material.ramp : fixed[c.k];
                const up = at(x, y - 1), left = at(x - 1, y), down = at(x, y + 1), right = at(x + 1, y);
                let level = 2;
                if (c.flatShade !== undefined && down && right) level = c.flatShade;
                else if (!down || !right) level = 0;
                else if (!up || !left) level = 3;
                else if (down.id > c.id || right.id > c.id) level = 1;
                else if (up.id !== c.id || left.id !== c.id) level = 3;
                if (level === 2 && c.k === 'm') {
                    const n = noise(x, y);
                    if (material.grain === 'pits') level = n < 0.14 ? 1 : n > 0.93 ? 3 : 2;
                    if (material.grain === 'veins') level = noise(x + y * 3, 1) < 0.2 ? 1 : n > 0.8 ? 3 : 2;
                } else if (level === 2 && noise(x, y) < 0.18) level = 1;
                color = r[level];
                if (c.k === 'm' && material.grain === 'pits' && level === 1 && noise(y, x) < 0.22) color = [104, 58, 40];
            }
            px.set([...color, 255], (y * N + x) * 4);
        }
    }
    return px;
}
