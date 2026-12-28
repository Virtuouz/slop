// A sword of each metal that changes how one plays, from the smith's own shapes: his guard, his grip, his five steps of light.
// The blade alone is the metal's: its outline first, as that is what one sees across a field, then what runs through it.
import { curve, line, poly } from '../../weapons/art/pix.mjs';
import { colors, flat, paint, place } from '../../weapons/art/kit.mjs';
import { guard, handle } from '../../weapons/art/metal.mjs';
import { kinds } from '../../weapons/art/parts.mjs';
import { metals, played } from './metals.mjs';

const SOCKET = kinds.sword.socket;
const of = (form, a) => a[form - 1];
/** The smith's five steps out of the seven of a metal. */
const steps = (id) => (id === 'eclipse' ? [0, 1, 3, 5, 6] : [0, 2, 3, 5, 6]).map((i) => metals[id].ramp[i]);
// What isn't its ramp, as something to draw with: k the deepest shade, l a light one, a and on for what else is in it.
for (const id of played) { const m = metals[id]; for (const [c, v] of [['k', m.ramp[0]], ['l', m.ramp[4]], ...m.odd.map((v, i) => ['abcde'[i], v])]) colors[`${id}.${c}`] = Array(5).fill(v); }
/** An outline given by [u, half width], the same on both sides. */
const even = (pts, shade, o = {}) => poly('m', [...pts, ...pts.toReversed().map(([u, v]) => [u, -v])], 2, { shade, ...o });
const wide = (pts, u) => {
    for (let i = 1; i < pts.length; i++) if (u <= pts[i][0]) { const [a, b] = [pts[i - 1], pts[i]]; return a[1] + ((b[1] - a[1]) * (u - a[0])) / (b[0] - a[0] || 1); }
    return 0;
};
/** Ground on both sides of a ridge. */
const ground = (pts, ridge = 0.5) => (u, v) => { const w = wide(pts, u); return v > w * 0.5 ? 4 : Math.abs(v) < ridge ? 1 : v > 0 ? 3 : 2; };


const blades = {
    cobalt(form) {
        // The back is broken into slivers that lean towards the point.
        const w = of(form, [2, 2.2, 2.4, 2.5, 2.7]), teeth = of(form, [[17], [12, 18], [9, 14, 19], [7, 12, 17], [5.5, 10, 14.5, 19]]), out = of(form, [1.4, 1.7, 2.1, 2.5, 3.1]);
        const back = [[0, w * 0.9], ...teeth.flatMap((u) => [[u - 0.6, w * 0.85], [u + 3.4 + out * 0.5, w + out], [u + 2.6, w * 0.7]]), [23.4, w * 0.5]];
        return [poly('m', [...back, [27, -w * 0.9], [21.5, -w * 1.15], [0, -w * 0.9]], 2, { shade: (u, v) => (v < -w * 0.45 ? 3 : v > w * 0.5 ? 3 : 2) })];
    },
    wraithsteel(form) {
        // One blade, and a second leaf close behind it that ends a little earlier.
        const w = of(form, [1.7, 1.8, 1.9, 2, 2.1]), off = of(form, [2.6, 2.8, 3, 3.3, 3.6]), from = of(form, [5, 4, 3, 2, 1]), to = of(form, [20, 21, 22.4, 23.6, 24.6]), pts = [[0, w], [19.5, w * 0.92], [26.4, 0]];
        const leaf = (s, a, b) => [poly('m', [[a, w * 0.5 * s], [a + 2, off * s], [b - 3, off * 0.94 * s], [b, w * 0.7 * s]], 1, { shade: () => (s > 0 ? 2 : 1) }), line('wraithsteel.c', [[a + 2.4, off * s, 0.7], [b - 3.4, off * 0.94 * s, 0.7]], 1)];
        return [...leaf(1, from, to), ...(form > 3 ? leaf(-1, from + 5, to - 4) : []), even(pts, ground(pts))];
    },
    bloodiron(form) {
        // Grown more than forged: it swells and thins, and vessels leave it as thorns.
        const g = of(form, [1, 1.08, 1.16, 1.22, 1.34]), pts = [[0, 1.8], [4, 2.6], [8, 1.8], [12.6, 2.7], [17, 1.8], [20.4, 2.2], [27, 0]].map(([u, w]) => [u, w * g]);
        const thorns = of(form, [[[12, 1]], [[12, 1], [5, -1]], [[12.6, 1], [5, -1], [19, -1]], [[4.4, 1], [13, 1], [8.6, -1], [18, -1]], [[4, 1], [12.4, 1], [19.4, 1], [6.4, -1], [15.4, -1]]]), l = of(form, [2.2, 2.6, 3, 3.6, 4.4]);
        return [
            ...thorns.map(([u, s]) => line('m', curve([u - 1, 1 * s], [u + 1, 2.9 * g * s], [u + l + 1, (2.3 * g + l * 0.62) * s], 2.3, 0.8), 2, flat(s > 0 ? 3 : 2))),
            even(pts, (u, v) => (v > wide(pts, u) * 0.45 ? 3 : v > -wide(pts, u) * 0.5 ? 2 : 1)),
        ];
    },
    wrathsteel(form) {
        // Broad, notched, and torn from the guard almost to the point.
        const w = of(form, [2.7, 2.9, 3.2, 3.5, 3.9]), notch = of(form, [[15], [9, 17], [8, 16], [7, 13, 19], [6, 11.6, 17.6]]);
        const side = (s, d) => [[0, w * s], ...notch.flatMap((u) => [[u + d - 1, w * s], [u + d, (w - 1.5) * s], [u + d + 1.6, (w + (form > 3 ? 0.9 : 0)) * s]]), [20.6, w * 0.94 * s]];
        const zig = [[2, 0.2], [6, 0.7], [10, -0.6], [14, 0.6], [18, -0.4], [of(form, [19.6, 20.4, 21.4, 22, 22.6]), 0.2]], t = of(form, [1.5, 1.7, 2, 2.3, 2.7]);
        const run = (k, more, o) => line(k, zig.map(([u, v], i) => [u, v, (i === 0 || i === zig.length - 1 ? 0.6 : t) + more]), 2, o);
        return [
            poly('m', [...side(1, 0), [26.8, 0], ...side(-1, 2.6).reverse()], 2, { shade: (u, v) => (v > w * 0.5 ? 3 : v > -w * 0.4 ? 2 : 1) }),
            run('wrathsteel.a', 0.9), run('wrathsteel.c', -0.5),
            // The staples.
            ...of(form, [[7, 14], [6, 11, 16], [5, 10, 15], [4.6, 9, 13.4, 17.8], [4.6, 9, 13.4, 17.8]]).map((u) => line('wrathsteel.l', [[u, w - 0.7, 1.15], [u + 0.8, -w + 0.7, 1.15]], 3, flat(4))),
        ];
    },
    // Cubes in a row that grew out of the guard, each smaller, open on alternate sides.
    riftsteel(form) {
        const k = of(form, [1, 1.08, 1.16, 1.24, 1.36]), at = of(form, [[0, 11, 19], [0, 11, 19], [0, 8, 15, 21], [0, 8, 15, 21], [0, 7, 13.5, 19.5]]), ends = [...at.slice(1), 26.6], w = at.map((_, i) => (3.3 - i * 0.72) * k);
        const pts = at.flatMap((u, i) => (i === at.length - 1 ? [[u, w[i]], [23.6, w[i]], [26.6, 0]] : [[u, w[i]], [ends[i], w[i]]]));
        return [even(pts, (u, v) => (v > 0 ? 3 : 2)), ...at.slice(0, -1).flatMap((u, i) => {
            const s = i % 2 ? -1 : 1, e = ends[i], sq = (c, a, b, lo, hi, z) => poly(c, [[a, lo * s], [b, lo * s], [b, hi * s], [a, hi * s]], z, flat(3)), W = w[i];
            return [sq('riftsteel.k', u + 1.4, e - 1.2, -W * 0.45, W * 0.62, 3), sq('riftsteel.b', u + 2.6, e - 1.2, -W * 0.45, W * 0.2, 4), line('riftsteel.l', [[u + 1.6, -W * 0.5 * s, 0.8], [e - 0.8, -W * 0.5 * s, 0.8]], 5, flat(4))];
        })];
    },
    // Three long crystals side by side, none ending where the other does.
    skyiron(form) {
        const w = of(form, [1, 1.05, 1.1, 1.2, 1.3]), far = of(form, [0, 1, 2, 3, 3.6]);
        const one = (from, to, off, t, z, a, b) => [poly('m', [[from, off - t], [from + 1, off + t], [to - 3, off + t], [to, off - t * 0.2], [to - 1.4, off - t]], z, { shade: (u, v) => (v - off > t * 0.2 ? a : b) })];
        return [...one(0, 17.6 - far * 0.4, 1.7 * w, 1, 1, 3, 2), ...one(0, 27, 0, 1.15 * w, 3, 4, 2), ...one(1, 21.6, -1.7 * w, 0.95, 2, 3, 1), ...(form > 2 ? one(5, 12 + far, 3.2 * w, 0.7, 0, 3, 1) : []), ...(form > 3 ? one(9, 23.6, -3 * w, 0.6, 0, 2, 1) : [])];
    },
    // Black, and only its edge can be seen.
    eclipse(form) {
        const w = of(form, [2, 2.1, 2.3, 2.5, 2.7]), pts = [[0, w], [9, w * 0.8], [18, w * 0.96], [27, 0]], l = of(form, [2, 2.4, 3, 3.6, 4.4]);
        return [...of(form, [[[12, 1]], [[12, 1]], [[12, 1], [6, -1]], [[5, 1], [14, 1], [9, -1]], [[4, 1], [10, 1], [16.6, 1], [7, -1], [13.6, -1]]]).map(([u, s], i) => line('m', [[u, w * 0.6 * s, 2.2], [u + 1.2 + l * 0.4, (w + l * (i % 2 ? 0.8 : 0.5)) * s, 0.8]], 2, flat(1))), even(pts, (u, v) => (v > w * 0.3 ? 2 : 1)),
            line('eclipse.c', [[3, w * 0.98, 0.7], [9, w * 0.86, 0.9], [18, w * 0.98, 0.9], [26, 0.5, 0.7]], 4), line('eclipse.b', [[6, -w * 0.9, 0.6], [13, -w * 0.86, 0.7]], 4)];
    },
};

/** What runs through the blade, on pixels that are the metal and no outline. u counts from the guard. Gives a step. */
const grain = {
    cobalt: (u, v, l) => { const s = ((u - v * 1.7) % 5.6 + 5.6) % 5.6; return l === 0 ? undefined : s < 1.1 ? 4 : s < 2.2 ? 3 : s > 4.6 ? 1 : undefined; },
    bloodiron: (u, v, l) => { if (l === 0) return undefined; const d = v - 1.05 * Math.sin(u * 0.62 + 0.5); return Math.abs(d) < 0.62 ? 4 : d < 0 && d > -1.4 ? 1 : undefined; },
    skyiron: (u, v, l) => (l > 1 && l < 4 && ((u * 0.8 + v * 2) % 6 + 6) % 6 < 0.9 ? l - 1 : undefined),
};

/** RGBA of a metal's sword, 32 wide or as the icon for a slot. form: its rarity, from 1 to 5. */
export function sword(id, form, icon = false) {
    const size = icon ? 16 : 32, ramp = steps(id), px = paint(place([...handle(form, 'sword', 'short_grip'), ...blades[id](form), ...guard(form, 5.2)], { du: SOCKET, dv: 0 }), size), out = new Uint8ClampedArray(px);
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
        const i = (y * size + x) * 4, [r, g, b, a] = px.subarray(i, i + 4);
        if (!a || r !== g || g !== b) continue;
        const l = Math.max(0, Math.min(4, Math.round((r - 40) / 50))), mx = ((x + 0.5) * 32) / size, my = ((y + 0.5) * 32) / size;
        const u = (mx + 32 - my) * Math.SQRT1_2 - SOCKET, v = (32 - my - mx) * Math.SQRT1_2;
        out.set(ramp[(u > 3 ? grain[id]?.(u, v, l) : undefined) ?? l], i);
    }
    return out;
}
