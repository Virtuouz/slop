// A sword of each metal of the three lines, from the smith's own shapes: his guard, his grip, his five steps of light. The
// blade alone is the metal's: its outline first, as that is what one sees across a field, then what runs through it.
import { circ, curve, line, poly } from '../../weapons/art/pix.mjs';
import { colors, flat, paint, place } from '../../weapons/art/kit.mjs';
import { guard, handle, head } from '../../weapons/art/metal.mjs';
import { kinds } from '../../weapons/art/parts.mjs';
import { colorOf, metals } from './metals.mjs';

const SOCKET = kinds.sword.socket;
const of = (form, a) => a[form - 1];
const both = (f) => [1, -1].flatMap(f);
/** Colors of a metal that aren't its ramp, as something to draw with. */
for (const [name, m] of Object.entries(metals)) for (const c of Object.keys(m.more ?? {})) colors[`${name}.${c}`] = Array(5).fill(colorOf(name, c));
/** An outline given by [u, half width], the same on both sides. */
export const even = (pts, shade, o = {}) => poly('m', [...pts, ...pts.toReversed().map(([u, v]) => [u, -v])], 2, { shade, ...o });
export const wide = (pts, u) => {
    for (let i = 1; i < pts.length; i++) if (u <= pts[i][0]) { const [a, b] = [pts[i - 1], pts[i]]; return a[1] + ((b[1] - a[1]) * (u - a[0])) / (b[0] - a[0] || 1); }
    return 0;
};
/** Ground on both sides of a ridge. */
export const ground = (pts, ridge = 0.5) => (u, v) => { const w = wide(pts, u); return v > w * 0.5 ? 4 : Math.abs(v) < ridge ? 1 : v > 0 ? 3 : 2; };

export const blades = {
    diamond: (form) => head.straight_blade(form, 'sword'),
    netherite: (form) => head.straight_blade(form, 'sword'),

    enderite(form) {
        // Each step narrower than the one before, with square corners.
        const k = of(form, [1, 1.08, 1.16, 1.24, 1.36]), at = of(form, [[0, 11, 19], [0, 11, 19], [0, 8, 15, 21], [0, 8, 15, 21], [0, 7, 13.5, 19.5]]), ends = [...at.slice(1), 26.6];
        const w = at.map((_, i) => (3.3 - i * (form < 3 ? 0.8 : 0.72)) * k);
        const pts = at.flatMap((u, i) => (i === at.length - 1 ? [[u, w[i]], [23.6, w[i]], [26.6, 0]] : [[u, w[i]], [ends[i], w[i]]]));
        return [
            even(pts, (u, v) => (v > 0 ? 3 : 2)),
            // And in each step the next one, going down.
            ...at.flatMap((u, i) => {
                const end = i === at.length - 1 ? 23 : ends[i], a = w[i] - 1.35, sq = (c, d, g) => poly(c, [[u + g + 1, d], [end - g, d], [end - g, -d], [u + g + 1, -d]], 2, flat(3));
                return a < 0.6 ? [] : [sq('enderite.k', a, 0.6), ...(a > 1.5 ? [sq('ender_step', a - 0.9, 1.6)] : []), line('ender_lit', [[u + 1.6, -a, 0.9], [end - 0.6, -a, 0.9]], 2, flat(4))];
            }),
        ];
    },
    cobalt(form) {
        // The back is broken into slivers that lean towards the point.
        const w = of(form, [2, 2.2, 2.4, 2.5, 2.7]), teeth = of(form, [[17], [12, 18], [9, 14, 19], [7, 12, 17], [5.5, 10, 14.5, 19]]), out = of(form, [1.4, 1.7, 2.1, 2.5, 3.1]);
        const back = [[0, w * 0.9], ...teeth.flatMap((u) => [[u - 0.6, w * 0.85], [u + 3.4 + out * 0.5, w + out], [u + 2.6, w * 0.7]]), [23.4, w * 0.5]];
        return [poly('m', [...back, [27, -w * 0.9], [21.5, -w * 1.15], [0, -w * 0.9]], 2, { shade: (u, v) => (v < -w * 0.45 ? 3 : v > w * 0.5 ? 3 : 2) })];
    },
    wraithsteel(form) {
        // One blade, and a pale thin one beside it, not quite in step.
        const w = of(form, [1.7, 1.8, 1.9, 2, 2.1]), off = of(form, [3.4, 3.6, 3.9, 4.2, 4.6]), from = of(form, [6, 5, 4, 3, 1.5]), pts = [[0, w], [19.5, w * 0.92], [26.4, 0]];
        const ghost = (s, a, b, g) => line('wraithsteel.g', [[a, g * 0.62 * s, 0.9], [a + 3, g * s, 1.7], [b - 5, g * 0.96 * s, 1.6], [b, g * 0.42 * s, 0.7]], 1);
        return [
            ghost(1, from, of(form, [21, 22, 23.6, 25, 26.6]), off),
            ...(form > 3 ? [ghost(-1, from + 2.6, of(form, [0, 0, 0, 18, 21.6]), off * 0.9)] : []),
            ...(form === 5 ? [line('wraithsteel.h', [[9, off + 2.6, 0.9], [21, off + 1.9, 0.9]], 1)] : []),
            even(pts, ground(pts)),
        ];
    },
    starmetal(form) {
        // Heavy at the head, thin behind it, with barbs that the fall has drawn back.
        const w = of(form, [2.6, 2.8, 3.1, 3.3, 3.6]), pts = [[0, w * 0.62], [10, w * 0.66], [18.4, w], [27, 0]], barbs = of(form, [[17], [17, 12], [17.6, 12.6], [18, 12], [18.6, 11.4]]), l = of(form, [4.4, 4.8, 5.6, 6.2, 7]);
        return [
            ...barbs.flatMap((u, i) => both((s) => (s < 0 && (form < 3 || (form === 3 && i)) ? [] : [line('m', curve([u, w * 0.6 * s], [u - l * 0.4, (w + 1.6) * s], [u - l, (w + of(form, [1, 1.2, 1.7, 2.1, 3])) * s], of(form, [2.2, 2.2, 2.4, 2.7, 3]), 0.8), 2, flat(s > 0 ? 3 : 2))]))),
            even(pts, ground(pts, 0.1)),
        ];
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
            run('wrathsteel.q', 0.9), run('wrathsteel.v', -0.5),
            // The staples.
            ...of(form, [[7, 14], [6, 11, 16], [5, 10, 15], [4.6, 9, 13.4, 17.8], [4.6, 9, 13.4, 17.8]]).map((u) => line('staple', [[u, w - 0.7, 1.15], [u + 0.8, -w + 0.7, 1.15]], 3, flat(4))),
        ];
    },
    eclipse(form) {
        // A round hole where the blade should be strongest, and from Rare on the rays that are left around it.
        const w = of(form, [2, 2.1, 2.3, 2.5, 2.8]), r = of(form, [2.9, 3.1, 3.4, 3.7, 4.1]), c = of(form, [8, 8, 8.4, 9, 9.6]), pts = [[0, w], [18, w * 0.92], [27, 0]];
        const rays = of(form, [[], [], [90, -90], [52, 128, -52, -128], [38, 90, 142, -38, -90, -142]]), l = of(form, [0, 0, 2.6, 3, 3.8]);
        return [
            ...rays.map((d) => { const x = Math.cos((d * Math.PI) / 180), y = Math.sin((d * Math.PI) / 180); return line('m', [[c + x * r, y * r, 2.9], [c + x * (r + 1.2 + l), y * (r + 1.2 + l), 0.8]], 2, flat(y > 0 ? 4 : 2)); }),
            even(pts, ground(pts)),
            circ('m', c, 0, r + 1.2, 3, { shade: (u, v) => { const a = (u - c) * 0.5 + v; return a > r * 0.4 ? 4 : a > -r * 0.3 ? 3 : 2; } }),
            circ('eclipse.k', c, 0, r - 0.35, 3),
        ];
    },
};
colors.ender_step = Array(5).fill(colorOf('enderite', '1'));
colors.ender_lit = Array(5).fill(colorOf('enderite', '4'));
colors.staple = [0, 1, 2, 3, 4].map((i) => colorOf('wrathsteel', i));

/** What runs through the blade, on pixels that are the metal and no outline. u counts from the guard. */
export const grain = {
    diamond: (u, v, l) => (l < 4 && l > 0 && ((u + v * 1.2) % 7 + 7) % 7 < 1 ? '4' : undefined),
    cobalt: (u, v, l) => { const s = ((u - v * 1.7) % 5.6 + 5.6) % 5.6; return l === 0 ? undefined : s < 1.1 ? '4' : s < 2.2 ? '3' : s > 4.6 ? '1' : undefined; },
    starmetal: (u, v, l, form) => {
        if (l === 0) return undefined;
        for (const [at, lane, n] of [[22.6, 0, 9], [12.4, 0.9, 7], [15, -1.6, 7], ...(form > 2 ? [[8, -0.8, 6]] : [])]) {
            const t = (at - u) / n;
            if (Math.abs(v - lane) < 0.72 && t >= -0.08 && t < 1) return t < 0.16 ? 'w' : t < 0.42 ? 'c' : t < 0.72 ? 'b' : 'a';
        }
        return undefined;
    },
    bloodiron: (u, v, l) => { if (l === 0) return undefined; const d = v - 1.05 * Math.sin(u * 0.62 + 0.5); return Math.abs(d) < 0.62 ? (Math.floor(u) % 9 === 4 ? 'v' : '4') : d < 0 && d > -1.4 ? '1' : undefined; },
};

/** RGBA of a metal's sword, 32 wide or as the icon for a slot. */
export function sword(metal, form, icon = false) {
    const size = icon ? 16 : 32, today = metal === 'diamond' || metal === 'netherite';
    // The smith's straight blade comes with its guard.
    const shapes = [...handle(form, 'sword', 'short_grip'), ...blades[metal](form), ...(today ? [] : guard(form, 5.2))];
    const px = paint(place(shapes, { du: SOCKET, dv: 0 }), size), out = new Uint8ClampedArray(px);
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
        const i = (y * size + x) * 4, [r, g, b, a] = px.subarray(i, i + 4);
        if (!a || r !== g || g !== b) continue;
        const l = Math.max(0, Math.min(4, Math.round((r - 40) / 50))), mx = ((x + 0.5) * 32) / size, my = ((y + 0.5) * 32) / size;
        const u = (mx + 32 - my) * Math.SQRT1_2 - SOCKET, v = (32 - my - mx) * Math.SQRT1_2;
        out.set(colorOf(metal, (u > 3 && grain[metal]?.(u, v, l, form)) || String(l)), i);
    }
    return out;
}
export const forged = Object.keys(blades);
