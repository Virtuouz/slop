// What the metals are made of: how the surface of each broke, grew or ran, for the armor and all else that is worn or built.
import { rng } from '../../mob-affixes/art/scripts/lib.mjs';
import { metals } from './metals.mjs';

const lerp = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
/** The color of a height on the ramp, in half steps, so that it stays a drawing and no gradient. */
export const tone = (m, v, odd = false) => {
    const r = odd ? m.odd : m.ramp, q = Math.max(0, Math.min(r.length - 1, Math.round(v * 2) / 2)), i = Math.floor(q);
    return lerp(r[i], r[Math.min(r.length - 1, i + 1)], q - i);
};
export const seeded = (...n) => rng(Math.abs(Math.round(n.reduce((a, v) => a * 31.7 + v * 13.1, 7))) % 2147483000 + 1);

/** How each breaks its surface: (w, h, random) gives for a pixel by how many steps it is lighter, [steps, odd] or a color. */
export const surface = {
    riftsteel(w, h, r) {
        // The faces of a crystal are flat. It only shows how it grew at one corner, in one or two low steps, and in its bright edges.
        const cx = r() < 0.5 ? 0 : w - 1, cy = r() < 0.5 ? 0 : h - 1, a = Math.round(w * (0.35 + 0.3 * r())), b = Math.round(h * (0.35 + 0.3 * r())), big = w > 5 && h > 5, tilt = r() - 0.5, odd = r() < 0.22;
        return (x, y) => {
            const dx = Math.abs(x - cx), dy = Math.abs(y - cy), film = (x * tilt + y * 0.5) / Math.max(w, h);
            if (!big) return [film, false];
            const inA = dx < a && dy < b, inB = dx < a * 0.55 && dy < b * 0.55;
            if ((dx === a && dy <= b) || (dy === b && dx <= a)) return [cy ? 1.5 : -1.4, false];
            if (inB && (dx === Math.floor(a * 0.55 - 0.01) || dy === Math.floor(b * 0.55 - 0.01))) return [cy ? 0.9 : -1.2, false];
            return [film + (inB ? -1 : inA ? -0.5 : 0.25), odd && inA && !inB];
        };
    },
    skyiron(w, h, r) {
        // Two families of long blades that cross, thin bright ones in one direction, broad dull ones in the other.
        const a = 6 + Math.floor(r() * 2), b = 7 + Math.floor(r() * 3), p = r() * 9, q = r() * 9, on = [...Array(80)].map(() => r()), long = w > h;
        // A narrow blade is one of them seen alone: it runs its whole length.
        if (Math.min(w, h) < 6) return (x, y) => { const c = long ? y : x, l = long ? x : y; return [[0.9, -0.5, 0.5, -0.9, 0.2, -0.4][c % 6] + (on[Math.floor((l + c * 3) / 7) % 80] < 0.22 ? -0.8 : 0), false]; };
        return (x, y) => {
            const u = x * 0.86 + y * 0.5 + p, v = x * -0.5 + y * 0.86 + q + 40, i = Math.floor(u / a), j = Math.floor(v / b), fu = u - i * a, fv = v - j * b, over = on[(i * 7 + j) % 80] < 0.5;
            if (over && fu < 1.2) return [1.6, false];
            if (over && fu < 2.3) return [-0.9, false];
            if (fv < 1.3) return [on[(j * 5 + i) % 80] < 0.7 ? 1.1 : 0.2, false];
            if (fv < 2.4) return [-1.1, false];
            return [(on[(i * 11 + j * 3) % 80] - 0.5) * 0.9, false];
        };
    },
    cobalt(w, h, r) {
        // Slivers that all lean one way, each a bright line with its shade beside it. None runs the whole length.
        const p = r() * 9, on = [...Array(60)].map(() => r());
        return (x, y) => {
            const u = x * 2 + y + p, i = Math.floor(u / 6), q = u - i * 6, l = Math.floor((y + on[i % 60] * 9) / 7), a = on[(i * 7 + l * 3) % 60];
            return [a < 0.28 ? (q < 2 ? 0.3 : -0.2) : q < 1.6 ? 1.3 : q < 3 ? 0.3 : q > 4.6 ? -1 : -0.3, false];
        };
    },
    wraithsteel(w, h, r) {
        // Leaves laid over each other. At the edge of each the one behind it can just be seen, pale and not quite in step.
        const step = 6 + Math.floor(r() * 3), p = r() * 7, lean = 0.35 + r() * 0.2, big = Math.min(w, h) > 4;
        return (x, y) => {
            const u = y + (w - x) * lean + p, i = Math.floor(u / step), q = u - i * step, k = ((i * 5) % 3) * 0.25 - 0.25;
            if (!big) return [k, false];
            return q < 1 ? [1.3, false] : q >= step - 1 ? [-0.7, false] : q >= step - 2 ? [-0.9, true] : [k + 0.3 - q * 0.12, false];
        };
    },
    bloodiron(w, h, r) {
        // Vessels as thick as fingers, round, with the shade under them. They fork and run on over the edge.
        const runs = [...Array(Math.max(1, Math.round((w * h) / 55)))].map(() => [r() * w, r() * h, r() * 6.28, r()]), hit = [...Array(w * h)].map(() => 9);
        for (const [a, b, turn, k] of runs) for (const s of [0, Math.PI + 0.5]) {
            let x = a, y = b, q = turn + s;
            for (let i = 0; i < Math.max(w, h) * 1.2; i++) {
                x += Math.cos(q) * 0.7; y += Math.sin(q) * 0.7; q += Math.sin(i * 0.45 + k * 9) * 0.3;
                for (let v = Math.max(0, Math.floor(y - 3)); v <= Math.min(h - 1, y + 3); v++) for (let u = Math.max(0, Math.floor(x - 3)); u <= Math.min(w - 1, x + 3); u++) { const dx = u + 0.5 - x, dy = v + 0.5 - y, d = Math.hypot(dx, dy); if (d < Math.abs(hit[v * w + u])) hit[v * w + u] = (dx + dy * 1.3 > 0 ? 1 : -1) * Math.max(0.01, d); }
            }
        }
        return (x, y) => { const d = hit[y * w + x], a = Math.abs(d); return [a < 0.8 ? (d < 0 ? 1 : 0.6) : a < 1.5 ? (d < 0 ? 0.5 : -0.4) : a < 2.5 && d > 0 ? -1 : -0.4, false]; };
    },
    wrathsteel(w, h, r) {
        // Fibers, pulled until they gave. Here and there one has parted, and what is under it is dark red.
        const p = r() * 9, on = [...Array(90)].map(() => r()), tall = h > w * 1.4;
        return (x, y) => {
            const c = tall ? x : y, l = tall ? y : x, u = c + Math.round(Math.sin(l * 0.5 + p) * 0.8) + 20, i = Math.floor(l / 5 + on[u % 30] * 3), a = on[(u * 11 + i * 5) % 90];
            return a < 0.05 && Math.min(w, h) > 4 ? [-1.8, true] : [a > 0.86 ? 0.8 : a > 0.5 ? 0.25 : a > 0.25 ? -0.2 : -0.6, false];
        };
    },
    steel(w, h, r) {
        // Folded, and drawn out again: long quiet lines.
        const p = r() * 9;
        return (x, y) => [0.55 * Math.sin((y + 1.2 * Math.sin(x * 0.42 + p) + 0.8 * Math.sin(x * 0.17 + p * 2)) * 2.1), false];
    },
    eclipse(w, h, r) {
        const facets = [...Array(Math.max(1, Math.round((w * h) / 34)))].map(() => [r() * w, r() * h, r() * 1.9 - 0.7]);
        return (x, y) => {
            const s = facets.map(([a, b, v]) => [Math.hypot(x - a, (y - b) * 0.7), v]).sort((p, q) => p[0] - q[0]);
            return [s[1] && s[1][0] - s[0][0] < 0.6 ? 1.4 : s[0][1], false];
        };
    },
};

/**
 * A plate of it for the armor.
 *
 * @param base how light it is, on the ramp
 * @param jag how much of its lower edge may be missing, as a share of its height
 * @param top the same for the upper edge
 * @param edge a color of its own along what broke, as [index in odd, glow]
 */
export const skin = (id, { base = 3.4, fall = 1.2, jag = 0, top = 0, edge, odd = false, plain = false, rim = 1.2, grit: rough = 0.7 } = {}) => (f, w, h, _, c) => {
    const m = metals[id], r = seeded(...c.from, ...c.size, 'neswud'.indexOf(f[0])), g = plain ? () => [0, false] : surface[id](w, h, r), grit = [...Array(w * h)].map(() => r());
    const wide = f !== 'up' && f !== 'down', R = seeded(...c.from, 5), tear = (share) => {
        // Uneven teeth: a few points along the edge, joined.
        const out = [];
        let a = R() * share * h;
        while (out.length < w) { const n = 1 + Math.floor(R() * 4), b = R() * share * h * (R() < 0.35 ? 0.15 : 1); for (let i = 0; i < n; i++) out.push(a + ((b - a) * (i + 1)) / n); a = b; }
        return out;
    };
    const low = jag ? tear(jag) : null, high = top ? tear(top) : null, side = f === 'east' || f === 'west';
    return (x, y) => {
        const u = f === 'south' ? w - 1 - x : x, lo = low ? (side ? low[0] : low[u]) : 0, hi = high ? (side ? high[0] : high[u]) : 0;
        if ((wide && (y >= h - Math.floor(lo) || y < Math.floor(hi))) || (f === 'down' && jag) || (f === 'up' && top)) return [0, 0, 0, 0, 0];
        const broke = wide && ((low && y >= h - Math.floor(lo) - 1) || (high && y <= Math.floor(hi)));
        if (broke && edge && (u + c.from[1] * 3 + w) % 11 > 4) return [...m.odd[edge[0]], edge[1]];
        const [dv, o] = g(x, y);
        let v = base + dv + (grit[y * w + x] - 0.5) * rough;
        if (f === 'up') v += 0.7;
        if (f === 'down') v -= 1.8;
        if (wide && h > 1) v += 0.35 - (fall * y) / (h - 1);
        if (wide && y === 0 && h > 2) v += rim;
        if (wide && y === h - 1 && h > 2) v -= rim;
        if (wide && w > 5 && x === w - 1) v -= 0.6;
        if (broke) v += 1;
        return [...tone(m, odd || o ? v * 0.72 : v, odd || o), 0];
    };
};
/** Light itself: brightest where it leaves the metal. In the game it breathes. */
export const ray = (id, from, to) => Object.assign((f, w, h) => (x, y) => { const o = metals[id].odd, t = h > 1 ? 1 - y / (h - 1) : 0, v = from + (to - from) * t, i = Math.max(0, Math.min(o.length - 1, Math.round(v))); return [...o[i], i > 1 ? 1 : 0.6]; }, { ember: 1 });

const ringed = (f, x, y, w, h) => (f === 'up' ? 0.6 : f === 'down' ? -1.8 : 0.5 - (1.2 * y) / Math.max(1, h - 1) - 0.7 * (Math.abs((x + 0.5) / w - 0.45) * 2) ** 2);
/** Scales and rings: how each metal is sewn into something that hangs and bends. Which light a pixel of the pattern has, by its place in it. */
const weave = {
    riftsteel: (x, y) => ['4433', '4332', '3322', '2211'][y % 4][x % 4],
    cobalt: (x, y) => { const u = (((x + (y >> 1)) % 4) + 4) % 4; return y % 5 === 4 ? '0' : '4321'[u]; },
    wraithsteel: (x, y) => ['4332', '3322', '2221', '4433'][y % 4][(x + (y >> 2) * 2) % 4],
    bloodiron: (x, y) => ['1221', '2332', '2321', '1110'][y % 4][(x + (y >> 2) * 2) % 4],
    wrathsteel: (x, y) => ['4231', '4132', '3241', '2241'][(y + (x >> 2)) % 4][x % 4],
    steel: (x, y) => ['3331', '3003', '1333', '0330'][y % 4][(x + 1) % 4],
    skyiron: (x, y) => { const u = (((x + (y >> 1)) % 4) + 4) % 4; return y % 7 === 6 ? '1' : '4310'[u]; },
    eclipse: (x, y) => ['3331', '3003', '1333', '0330'][y % 4][(x + 1) % 4],
};
export const scales = (id, { base = 0, jag = 0 } = {}) => (f, w, h, _, c) => {
    const m = metals[id], p = weave[id], r = seeded(...c.from, f.charCodeAt(0)), some = [...Array(97)].map(() => r()), R = seeded(...c.from, 9), low = [];
    while (low.length < w) { const v = Math.floor(R() * jag * h), n = 1 + Math.floor(R() * 3); for (let i = 0; i < n; i++) low.push(v); }
    return (x, y) => {
        const wide = f !== 'up' && f !== 'down', u = f === 'south' ? w - 1 - x : x;
        if (jag && ((wide && y >= h - low[u]) || f === 'down')) return [0, 0, 0, 0, 0];
        const k = p(x, y), row = Math.floor(y / 3), one = some[(((x + (row % 2) * 2) >> 2) * 13 + row * 29) % 97];
        if (id === 'eclipse' && k === '0' && one < 0.16) return [...m.odd[one < 0.07 ? 2 : 1], 1];
        return [...tone(m, Number(k) * (id === 'riftsteel' ? 0.9 : 0.95) + base + ringed(f, x, y, w, h) + (one - 0.5) * (id === 'riftsteel' ? 1.6 : 0.7)), 0];
    };
};
/** One strip of cloth. thread: the metal runs through it as a fine line. */
export const strip = (id, { thread = 0, jag = 0, dark = 1 } = {}) => (f, w, h, _, c) => {
    const base = metals[id].cloth.map((v) => v * dark), r = seeded(...c.from, f.charCodeAt(0)), g = [...Array(w * h)].map(() => r()), R = seeded(...c.from, 4), low = [];
    while (low.length < w) { const v = Math.floor(R() * jag * h), n = 1 + Math.floor(R() * 2); for (let i = 0; i < n; i++) low.push(v); }
    return (x, y) => {
        const wide = f !== 'up' && f !== 'down', u = f === 'south' ? w - 1 - x : x;
        if (jag && ((wide && y >= h - low[u]) || f === 'down')) return [0, 0, 0, 0, 0];
        if (thread && wide && h > 1 && y === Math.min(1, h - 1) && (x + c.from[1]) % 3 !== 0) { const run = (x + Math.round(c.from[1] * 5) + 60) % 17; return id === 'eclipse' ? (run < 5 ? [...metals.eclipse.odd[run === 2 ? 2 : 1], 1] : [...tone(metals[id], 4.6), 0]) : [...tone(metals[id], 5.2 - (x % 2)), 0]; }
        const k = (0.86 + g[y * w + x] * 0.16 + ((x + y) & 1) * 0.08) * (f === 'up' || (y === 0 && h > 1) ? 1.24 : y === h - 1 && h > 1 ? 0.66 : f === 'down' ? 0.6 : 1) * (jag ? 1.1 - (0.45 * y) / h : 1);
        return [...base.map((v) => Math.min(255, v * k)), 0];
    };
};
