// The swords of the second round. The outlines of the first are kept where they were liked; what a blade is made of is new.
import { circ, line, poly } from '../../../weapons/art/pix.mjs';
import { colors, flat } from '../../../weapons/art/kit.mjs';
import { metals } from '../metals.mjs';
import { blades, even, grain, ground, sword, wide } from '../swords.mjs';
import { matter } from './matter.mjs';

const hex = (c) => `#${c.map((v) => Math.round(v).toString(16).padStart(2, '0')).join('')}`, of = (form, a) => a[form - 1];
for (const [id, m] of Object.entries(matter)) {
    const at = { grown: [0, 2, 3, 5, 6], struck: [0, 2, 3, 5, 6], lattice: [0, 2, 3, 5, 6], drop: [0, 1, 3, 5, 6], husk: [0, 2, 3, 5, 6], corona: [0, 1, 3, 5, 6] }[id];
    metals[id] = { ramp: at.map((i) => hex(m.ramp[i])), more: { k: hex(m.ramp[0]), a: hex(m.odd[0]), b: hex(m.odd[1]), c: hex(m.odd[2]), d: hex(m.odd.at(-1)), l: hex(m.ramp[4]) } };
    for (const [c, v] of Object.entries(metals[id].more)) colors[`${id}.${c}`] = Array(5).fill([1, 3, 5].map((i) => parseInt(v.slice(i, i + 2), 16)));
}
Object.assign(blades, {
    // Cubes in a row that grew out of the guard, each smaller, open on alternate sides.
    grown(form) {
        const k = of(form, [1, 1.08, 1.16, 1.24, 1.36]), at = of(form, [[0, 11, 19], [0, 11, 19], [0, 8, 15, 21], [0, 8, 15, 21], [0, 7, 13.5, 19.5]]), ends = [...at.slice(1), 26.6], w = at.map((_, i) => (3.3 - i * 0.72) * k);
        const pts = at.flatMap((u, i) => (i === at.length - 1 ? [[u, w[i]], [23.6, w[i]], [26.6, 0]] : [[u, w[i]], [ends[i], w[i]]]));
        return [even(pts, (u, v) => (v > 0 ? 3 : 2)), ...at.slice(0, -1).flatMap((u, i) => {
            const s = i % 2 ? -1 : 1, e = ends[i], sq = (c, a, b, lo, hi, z) => poly(c, [[a, lo * s], [b, lo * s], [b, hi * s], [a, hi * s]], z, flat(3)), W = w[i];
            return [sq('grown.k', u + 1.4, e - 1.2, -W * 0.45, W * 0.62, 3), sq('grown.b', u + 2.6, e - 1.2, -W * 0.45, W * 0.2, 4), line('grown.l', [[u + 1.6, -W * 0.5 * s, 0.8], [e - 0.8, -W * 0.5 * s, 0.8]], 5, flat(4))];
        })];
    },
    // A bar more than a blade. Its edge comes from the blows, not from a stone.
    struck(form) {
        const w = of(form, [2.8, 3, 3.2, 3.5, 3.8]);
        return [poly('m', [[0, w * 0.86], [20.6, w], [26.8, -w * 0.7], [25.4, -w], [0, -w * 0.86]], 2, { shade: (u, v) => (Math.abs(v) > w * 0.62 || u - 20.6 > (w - v) * 1.9 - 2.2 ? (v > -w * 0.6 ? 4 : 3) : 2) }), ...of(form, [[[10, 0]], [[7, 0], [15, 0]], [[7, 0], [15, 0]], [[6, 0], [13, 0], [19.6, 0]], [[6, 0.2], [12.8, -0.2], [19.4, 0.1]]]).flatMap(([u, v], i) => { const r = (i ? 0.44 : 0.5) * w; return [circ('struck.k', u + 0.35, v + 0.45, r, 3), circ('m', u - 0.15, v - 0.15, r * 0.82, 4, flat(2)), circ('m', u - 0.5, v - 0.55, r * 0.36, 5, flat(4))]; })];
    },
    // Three long crystals side by side, none ending where the other does.
    lattice(form) {
        const w = of(form, [1, 1.05, 1.1, 1.2, 1.3]), far = of(form, [0, 1, 2, 3, 3.6]);
        const one = (from, to, off, t, z, a, b) => [poly('m', [[from, off - t], [from + 1, off + t], [to - 3, off + t], [to, off - t * 0.2], [to - 1.4, off - t]], z, { shade: (u, v) => (v - off > t * 0.2 ? a : b) })];
        return [...one(0, 17.6 - far * 0.4, 1.7 * w, 1, 1, 3, 2), ...one(0, 27, 0, 1.15 * w, 3, 4, 2), ...one(1, 21.6, -1.7 * w, 0.95, 2, 3, 1), ...(form > 2 ? one(5, 12 + far, 3.2 * w, 0.7, 0, 3, 1) : []), ...(form > 3 ? one(9, 23.6, -3 * w, 0.6, 0, 2, 1) : [])];
    },
    // The first Starmetal, slimmer: the drop at the point, one tail on each side drawn close.
    drop(form) {
        const w = of(form, [1.9, 2, 2.1, 2.2, 2.3]), pts = [[0, w * 0.6], [11, w * 0.62], [19, w], [22, w * 0.86], [27, 0]], l = of(form, [4, 5, 6.4, 7.6, 9]);
        return [...[[18, 1], ...(form > 2 ? [[15, -1]] : []), ...(form > 4 ? [[11, 1]] : [])].map(([u, s]) => line('m', [[u, w * 0.6 * s, 1.7], [u - l * 0.5, (w + 0.7) * s, 1.4], [u - l, (w + 0.9) * s, 0.7]], 2, flat(s > 0 ? 3 : 1))), even(pts, ground(pts, 0.1))];
    },
    // The first Eclipse blade, burst on one side.
    husk(form) {
        const r = of(form, [2.9, 3.1, 3.4, 3.7, 4]);
        return [...blades.eclipse(form).filter((s) => s.k !== 'eclipse.k'), circ('husk.a', of(form, [8, 8, 8.4, 9, 9.6]), 0, r - 0.4, 3), poly('husk.a', [[8.4, 0], [6.8, -r - 2], [11.4, -r - 2.4], [10.6, 0]], 4, flat(2)), line('husk.a', [[12, 0.2, 1.2], [15, -0.8, 0.9], [18, 0.4, 0.9], [21, -0.2, 0.6]], 4)];
    },
    // Black, and only its edge can be seen.
    corona(form) {
        const w = of(form, [2, 2.1, 2.3, 2.5, 2.7]), pts = [[0, w], [9, w * 0.8], [18, w * 0.96], [27, 0]], l = of(form, [2, 2.4, 3, 3.6, 4.4]);
        return [...of(form, [[[12, 1]], [[12, 1]], [[12, 1], [6, -1]], [[5, 1], [14, 1], [9, -1]], [[4, 1], [10, 1], [16.6, 1], [7, -1], [13.6, -1]]]).map(([u, s], i) => line('m', [[u, w * 0.6 * s, 2.2], [u + 1.2 + l * 0.4, (w + l * (i % 2 ? 0.8 : 0.5)) * s, 0.8]], 2, flat(1))), even(pts, (u, v) => (v > w * 0.3 ? 2 : 1)),
            line('corona.c', [[3, w * 0.98, 0.7], [9, w * 0.86, 0.9], [18, w * 0.98, 0.9], [26, 0.5, 0.7]], 4), line('corona.b', [[6, -w * 0.9, 0.6], [13, -w * 0.86, 0.7]], 4)];
    },
});
Object.assign(grain, {
    lattice: (u, v, l) => (l > 1 && l < 4 && ((u * 0.8 + v * 2) % 6 + 6) % 6 < 0.9 ? String(l - 1) : undefined),
    drop: (u, v, l) => (l === 0 ? undefined : u > 17.6 && u < 23 && v > 0.2 && v < 1.1 ? '4' : u < 16 && Math.abs(v - 0.3) < 0.5 && u % 7 < 4 ? '3' : u > 24.4 ? 'd' : undefined),
    husk: (u, v, l) => (l === 0 ? undefined : ((u * 3 + v * 7) % 11 + 11) % 11 < 0.8 ? '2' : undefined),
});
export { sword, wide };
