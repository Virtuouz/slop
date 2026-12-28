// The tools every metal has, in the shapes one knows from the game: pickaxe, axe, shovel, hoe and sword, 16 wide.
// A head has the kind's outline first. Then the metal's line bends it, and what the metal is shows on it.
import { metals } from './metals.mjs';
import { tone } from './matter.mjs';
import { moves, N, out, picture } from './relief.mjs';
import { sword } from './swords.mjs';

const wood = { ramp: [[26, 17, 12], [50, 33, 22], [76, 51, 33], [104, 72, 46], [132, 96, 62], [160, 122, 82]] };
/** Heads: below 1 is metal. u runs along the handle from its end, v across it, to the upper left. */
const heads = {
    pickaxe: (u, v) => { const q = Math.atan2(v, u - 4.6), d = Math.hypot(u - 4.6, v); return Math.abs(q) > 0.75 ? 9 : Math.abs(d - 11.3) / (1.75 - 1.1 * (Math.abs(q) / 0.75) ** 2); },
    axe: (u, v) => { const t = (v + 1.8) / 8.6; return t < 0 || t > 1 ? 9 : Math.max(Math.abs(u - 16 + t * 0.6) / (2 + 3.4 * t * t), (v - 5.4) / 1.6 + ((u - 15.6) / 5.4) ** 2); },
    shovel: (u, v) => Math.max(Math.abs(v) / (u > 18.4 ? 2.7 - (u - 18.4) * 0.75 : 2.7), Math.abs(u - 17.1) / 4.1),
    hoe: (u, v) => (v < -1.4 || v > 7.4 ? 9 : v > 5.6 ? Math.max(Math.abs(u - 15.6) / 2.8, 0) : Math.abs(u - 17.2) / 1.3),
};
/** How a line's smith bends it. */
const bend = {
    steady: (u, v) => [u, v],
    quick: (u, v) => [u + Math.abs(v) * 0.16 - 0.3, v * 0.93],
    reckless: (u, v) => [u + 0.55 * Math.sin(v * 2.1 + 1), v + 0.45 * Math.sin(u * 2.3)],
};
/** What else shows on a head, [step] or [step, odd], by the pixel, its light so far and how near its edge is (1). */
const marks = {
    copper: (x, y, l, e) => ((x * 5 + y * 3) % 13 === 0 && e > 0.5 ? [1, true] : [l]),
    steel: (x, y, l) => [l + ((x + y * 2) % 4 === 0 ? 0.6 : -0.1)],
    cobalt: (x, y, l) => [l + [1, 0, -0.9][((x * 2 + y) % 3 + 3) % 3]],
    wraithsteel: (x, y, l, e, low) => (low ? [2.4, true] : [l + 0.3]),
    skyiron: (x, y, l, e, low, u, v) => (Math.abs(v) < 1.6 && u < 17 ? [2, true] : [l + [0.9, -0.8, 0.1][(x + y * 2) % 3]]),
    bloodiron: (x, y, l) => [l + 1.1 * Math.sin(x * 1.5 + 1.3 * Math.sin(y * 1.1))],
    wrathsteel: (x, y, l, e) => (e < 0.36 ? [(x + y) % 2 + 1, true] : [l + ((x * 3 + y) % 4 === 0 ? 1 : 0)]),
    eclipse: (x, y, l, e, low, u, v, high) => (high ? [2, true] : [l - 0.6]),
    riftsteel: (x, y, l, e) => (e < 0.45 ? [1] : [l + 0.5]),
};
export const kinds = [...Object.keys(heads), 'sword'];
/** The corona of eclipse ore wanders along the edge: one frame of it. */
const wander = (id, px, t) => {
    const o = metals[id].odd, lit = o.slice(1).map((c) => c.join()), p = new Uint8ClampedArray(px);
    for (let i = 0; i < N * N; i++) if (lit.includes([...px.subarray(i * 4, i * 4 + 3)].join())) p.set(o[Math.round(1.9 + 1.1 * Math.sin((t + ((i % N) - i / N) / 24) * 2 * Math.PI))], i * 4);
    return p;
};
export function tool(id, kind) {
    const m = metals[id], f = heads[kind], of = bend[m.line ?? 'steady'];
    const at = (x, y) => { const u = (x + N - y) * Math.SQRT1_2, v = (N - y - x) * Math.SQRT1_2; return [u, v]; };
    const head = (x, y) => (x < 0 || y < 0 || x >= N || y >= N ? 9 : f(...of(...at(x + 0.5, y + 0.5)))), grip = (x, y) => { const [u, v] = at(x + 0.5, y + 0.5); return x >= 0 && y < N && Math.abs(v) < 0.8 && u > 2.4 && u < 17; };
    const still = kind === 'sword' ? sword(id, 1, true) : picture((x, y) => {
        const e = head(x, y), [u, v] = at(x + 0.5, y + 0.5);
        if (e < 1) {
            const high = head(x, y - 1) >= 1 || head(x - 1, y) >= 1, low = head(x, y + 1) >= 1 || head(x + 1, y) >= 1, l = high && !low ? 5.2 : low && !high ? 2.2 : 3.6, [s, odd] = marks[id](x, y, l, e, low && !high, u, v, high && !low);
            return tone(m, s, odd);
        }
        if (grip(x, y)) return tone(wood, v > 0.1 ? 4 : 2.4 - ((x + y) % 3 === 0 ? 0.6 : 0));
        if ([[1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, b]) => head(x + a, y + b) < 1)) return tone(m, 0.2);
        return grip(x - 1, y) || grip(x, y - 1) || grip(x + 1, y) || grip(x, y + 1) ? tone(wood, 0) : null;
    });
    if (id !== 'eclipse') return out([still]);
    const [count, ticks] = moves.eclipse;
    return out([...Array(count)].map((_, k) => wander(id, still, k / count)), ticks);
}
