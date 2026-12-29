// What the metal and arcane looks share: colors, shapes, and a painter that knows bevels.
// Weapon space is that of pix.mjs: u from pommel to tip, v across, the weapon's front at -v.
import { FLECK, GRAYS, N, fixed, flat as plain, line, poly, ramp, raster } from './pix.mjs';

// Five steps from dark to light. Warm things darken to brown, light to its own deep color.
export const colors = {
    // Today's bone look, for mixed weapons.
    ...fixed,
    ...Object.fromEntries(Object.entries(plain).map(([k, c]) => [k, Array(5).fill(c)])),
    bone: ramp('#E6D8B4'),
    leather: ramp('#74452F'),
    oxblood: ramp('#7A2B2E'),
    wood: ramp('#7D5C40'),
    ash: ramp('#5A4B48'),
    gold: ['#2A1A10', '#6A4420', '#A87A34', '#D8AE58', '#F6E3A0'],
    garnet: ['#2A060C', '#6E1020', '#B0202E', '#E8505A', '#FFC8C0'],
    black: ['#0C0A12', '#1C1A26', '#2F2C3C', '#4C4860', '#7C7894'],
    // The steel of what an arcane weapon once was.
    old: ['#0E0C16', '#2A2A3A', '#4A4C60', '#767A90', '#B4BACC'],
    crystal: ['#06343E', '#0E6670', '#22A8A2', '#6FE0C8', '#E4FFF0'],
};
for (const k in colors) {
    colors[k] = colors[k].map((c) => (typeof c === 'string' ? [1, 3, 5].map((i) => parseInt(c.slice(i, i + 2), 16)) : c));
}
/** The five steps of a light, from its rim to its white heart, as MaterialColors.java makes them. */
function beamed(color) {
    const c = [1, 3, 5].map((i) => parseInt(color.slice(i, i + 2), 16));
    const mix = (to, t) => c.map((v, i) => Math.round(v + (to[i] - v) * t));
    return [mix([14, 10, 18], 0.6), mix([14, 10, 18], 0.3), c, mix([255, 255, 255], 0.42), mix([255, 255, 255], 0.86)];
}
const PURPLE = '#A84CF4';

// These shine by themselves: no black outline, and never darker than they are.
const glows = new Set(['crystal', 'light']);
const glowing = (c) => glows.has(c.k);

/** Moves, turns (degrees, about the point pu, pv) and scales shapes, their shading with them. */
export function place(shapes, { du = 0, dv = 0, turn = 0, scale = 1, across = scale, pu = 0, pv = 0 }) {
    const c = Math.cos((turn * Math.PI) / 180), s = Math.sin((turn * Math.PI) / 180);
    const back = (a, b) => {
        const x = a - du - pu, y = b - dv - pv;
        return [(x * c + y * s) / scale + pu, (-x * s + y * c) / across + pv];
    };
    return shapes.map((shape) => ({
        ...shape,
        test: (a, b) => shape.test(...back(a, b)),
        shade: shape.shade && ((a, b) => shape.shade(...back(a, b))),
    }));
}

/** A long crystal from one point to another, w wide, with one lit and one dark side. */
export function shard(k, [u0, v0], [u1, v1], w, d = 3, o = {}) {
    const len = Math.hypot(u1 - u0, v1 - v0), x = (u1 - u0) / len, y = (v1 - v0) / len;
    const at = (t, s) => [u0 + x * len * t - y * s * w, v0 + y * len * t + x * s * w];
    // The light comes from the upper left, which is +v.
    const lit = x + 0.25 * -y >= 0 ? 1 : -1;
    return poly(k, [at(0, 0.32), at(0.62, 0.5), at(1, 0.04), at(1, -0.04), at(0.55, -0.5), at(0, -0.32)], d, {
        shade: (a, b) => {
            const side = (-(a - u0) * y + (b - v0) * x) * lit, along = ((a - u0) * x + (b - v0) * y) / len;
            const ridge = Math.min(0.5, w * 0.14);
            if (Math.abs(side) <= ridge) return along > 0.2 ? 4 : 3;
            return side > 0 ? (side > w * 0.34 || along > 0.7 ? 3 : 2) : along > 0.7 ? 2 : 1;
        },
        ...o,
    });
}

/** The space between an outer and an inner curve that meet in one tip: a scythe's blade. */
export function crescent(k, outer, inner, d, o = {}) {
    const run = ([a, b, c]) => [...Array(17)].map((_, i) => {
        const t = i / 16, s = 1 - t;
        return [0, 1].map((n) => s * s * a[n] + 2 * s * t * b[n] + t * t * c[n]);
    });
    return poly(k, [...run(outer), ...run(inner).reverse()], d, o);
}
/** The curve a share of the way from one curve to another. */
export const between = (a, b, t) => a.map((p, i) => p.map((x, n) => x + (b[i][n] - x) * t));
export const cut = (pts) => poly('erase', pts);
/** What of the shapes is left a little way inside their outline. */
export const inside = (shapes, by, k, o) => {
    const at = (a, b) => shapes.some((s) => s.test(a, b));
    return { k, d: 2, ...o, test: (a, b) => at(a, b) && at(a + by, b) && at(a - by, b) && at(a, b + by) && at(a, b - by) };
};
export const flat = (level) => ({ shade: () => level });
export const stroke = (k, pts, d, level) => line(k, pts, d, level === undefined ? {} : flat(level));

const noise = (x, y) => {
    const n = Math.sin(x * 127.1 + y * 311.7) * 43758.5453;
    return n - Math.floor(n);
};

/** Which shape each pixel shows, 32 or 16 pixels wide, or 64 for a great blade on its larger field. */
export function cells(shapes, size = N, field = N) {
    // The picture and its thickness ask for the same ones, and a draw has hundreds of them.
    if (!known.has(shapes)) known.set(shapes, new Map());
    const sizes = known.get(shapes), key = `${size}/${field}`;
    if (!sizes.has(key)) sizes.set(key, raster(shapes, size, size === field ? 7 : 6, field));
    return sizes.get(key);
}
const known = new WeakMap();

/** RGBA. Gray stands for the material's color as in pix.mjs, and gray without green for its light. */
export function paint(shapes, size = N, field = N) {
    const icon = size < N, grid = cells(shapes, size, field), px = new Uint8ClampedArray(size * size * 4);
    const at = (x, y) => (x < 0 || y < 0 || x >= size || y >= size ? null : grid[y * size + x]);
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
        const c = at(x, y), i = (y * size + x) * 4;
        if (!c) {
            if (icon && (at(x - 1, y) || at(x, y - 1))) px.set([14, 10, 18, 255], i);
            continue;
        }
        const up = at(x, y - 1), left = at(x - 1, y), down = at(x, y + 1), right = at(x + 1, y);
        const s = shapes[c.id], glow = glowing(c);
        const mx = ((x + 0.5) * field) / size, my = ((y + 0.5) * field) / size;
        let level = s.shade ? s.shade((mx + field - my) * Math.SQRT1_2, (field - my - mx) * Math.SQRT1_2)
            : up && left && up.id === c.id && left.id === c.id ? 2 : 3;
        if (glow) {
            if (!down || !right) level = Math.max(icon ? 2 : 0, level - 1);
        } else if (icon) {
            level = !down || !right ? Math.min(2, Math.max(1, level)) : Math.min(4, Math.max(2, level + (!up || !left ? 1 : 0)));
        } else if (!down || !right) level = s.keen ? 3 : 0;
        else if (!up || !left) level = Math.max(3, s.shade ? level : 3);
        else if (!s.shade && (down.id > c.id || right.id > c.id)) level = 1;
        const inside = up && left && down && right;
        // Age: dark spots and rust inside, never on the outline.
        let rust = false;
        if (s.worn) level = Math.min(icon ? 4 : 3, level);
        if (s.worn && inside && !icon) {
            const n = noise(x, y);
            if (n < s.worn) { rust = noise(y, x) < 0.45; level = Math.max(1, level - 1); }
        }
        if (!icon && s.tones) level = s.tones[level];
        const color = c.k === 'm' ? Array(3).fill(rust ? FLECK : GRAYS[level])
            : c.k === 'light' ? [GRAYS[level], 0, GRAYS[level]] : colors[c.k][level];
        px.set([...color, 255], i);
    }
    return px;
}

/** A picture's grays in the colors of a material. */
export function tinted(pixels, color, fleck, light = PURPLE) {
    const steps = ramp(color), beam = beamed(light), rust = fleck ? [1, 3, 5].map((i) => parseInt(fleck.slice(i, i + 2), 16)) : steps[1];
    const out = new Uint8ClampedArray(pixels);
    for (let i = 0; i < out.length; i += 4) {
        const [r, g, b, a] = out.subarray(i, i + 4);
        if (a && r === g && g === b) out.set(r === FLECK ? rust : steps[Math.max(0, Math.min(4, Math.round((r - 40) / 50)))], i);
        else if (a && r === b && !g) out.set(beam[Math.round((r - 40) / 50)], i);
    }
    return out;
}
