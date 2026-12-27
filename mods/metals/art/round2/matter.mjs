// Second round: six ways to make the last metal of each line, two for each, to choose from. What isn't chosen goes.
//
// Here is what they are made of: seven steps of light from the deepest shade to the shine, and how the surface broke, grew
// or ran. Everything else (ore, ingot, block, sword, armor) asks here, so that it is one material everywhere.
import { rng } from '../../../mob-affixes/art/scripts/lib.mjs';

const hex = (s) => [1, 3, 5].map((i) => parseInt(s.slice(i, i + 2), 16));
const lerp = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
export const matter = {
    // Enderite. Grown: it crystallizes as hollow, stepped cubes, one in the other and through each other.
    grown: { metal: 'enderite', name: 'Grown', ramp: ['#08090C', '#11171A', '#1D2829', '#2F403D', '#4C6159', '#8C9A86', '#E6E8CC'], odd: ['#121418', '#20242B', '#333944', '#525B66', '#808A90'] },
    // Struck: so dense that every blow stays in it as a dent with steps, like a shell-shaped break in flint.
    struck: { metal: 'enderite', name: 'Struck', ramp: ['#08090A', '#151817', '#272B2A', '#3F4542', '#61665D', '#90907E', '#D0CBB0'], odd: ['#0C1F1C', '#143630', '#23544A'] },
    // Starmetal. Slow: iron that took a million years to cool, grown in long crossing blades under a burnt skin.
    lattice: { metal: 'starmetal', name: 'Lattice', ramp: ['#121216', '#26272D', '#43454D', '#686B72', '#92958F', '#C1BFB2', '#F1ECDA'], odd: ['#17110F', '#2C211C', '#48372D', '#6C5542'] },
    // Fallen: it was liquid when it fell, and every piece is a drop with the tail it drew behind it.
    drop: { metal: 'starmetal', name: 'Drop', ramp: ['#040406', '#0C0D13', '#181A23', '#2A2E3B', '#4A5162', '#8A929E', '#F2F1E6'], odd: ['#6B5B3C', '#B9A06B', '#F3E4B4'] },
    // Eclipse ore. Burnt out: a bleached crust that broke open, and nothing behind it.
    husk: { metal: 'eclipse', name: 'Husk', ramp: ['#140D0B', '#3A2920', '#6B563F', '#9A8765', '#C4B48F', '#E6DCBC', '#FFFBEA'], odd: ['#040305', '#0D0A0F', '#1A151C', '#2D252D'] },
    // Corona: the black itself is the metal, and the light only shows along its edge.
    corona: { metal: 'eclipse', name: 'Corona', ramp: ['#030305', '#0C0A0F', '#17141B', '#25212B', '#393440', '#575061', '#857C8B'], odd: ['#4A3A33', '#A08A6C', '#E8D9B4', '#FFFDF2'] },
};
for (const m of Object.values(matter)) { m.ramp = m.ramp.map(hex); m.odd = m.odd.map(hex); }
/** The color of a height on the ramp, in half steps, so that it stays a drawing and no gradient. */
export const tone = (m, v, odd = false) => {
    const r = odd ? m.odd : m.ramp, q = Math.max(0, Math.min(r.length - 1, Math.round(v * 2) / 2)), i = Math.floor(q);
    return lerp(r[i], r[Math.min(r.length - 1, i + 1)], q - i);
};
export const seeded = (...n) => rng(Math.abs(Math.round(n.reduce((a, v) => a * 31.7 + v * 13.1, 7))) % 2147483000 + 1);

/** How each breaks its surface: (w, h, random) gives for a pixel by how many steps it is lighter, [steps, odd] or a color. */
export const surface = {
    grown(w, h, r) {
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
    struck(w, h, r) {
        const n = w * h < 40 ? 0 : Math.max(1, Math.round((w * h) / 150)), at = [...Array(n)].map(() => [w * (0.15 + 0.7 * r()), h * (0.15 + 0.7 * r()), 2 + r() * Math.min(5, Math.min(w, h) * 0.34), 1 + r() * 0.4]), wave = r() * 6;
        return (x, y) => {
            for (const [a, b, R, q] of at) {
                const dx = x + 0.5 - a, dy = (y + 0.5 - b) * q, d = Math.hypot(dx, dy) / R;
                if (d > 1.12) continue;
                // Away from the light the wall of a dent is bright. Its rings are steps of the break.
                const side = (dx + dy * 1.3) / (R * 1.6);
                return [d < 0.28 ? 0.9 : d > 0.9 ? side * 3.2 : side * 2 * d - 0.35 + (Math.floor(d * R) % 2 ? -0.4 : 0.3), false];
            }
            return [0.2 * Math.sin(x * 0.3 + y * 0.2 + wave), false];
        };
    },
    lattice(w, h, r) {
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
    drop(w, h, r) {
        // Smooth and dark, with one hard shine and the lines in which it ran.
        const a = w * (0.16 + 0.1 * r()), run = r() * 8, big = w > 4 && h > 4;
        return (x, y) => {
            if (!big) return [w > 2 && x === 0 ? 1.3 : x === w - 1 ? -0.6 : 0, false];
            const u = x - a - y * 0.12, s = (y * 0.95 - x * 0.35 + run + 40) % 8;
            return [Math.abs(u) < 0.6 && y > 0 && y < h * 0.4 ? 2.1 : Math.abs(u) < 1.6 && y < h * 0.4 ? 0.4 : x > w * 0.8 ? 0.9 : s < 1 ? 0.7 : s < 2 ? -0.5 : -0.1, false];
        };
    },
    husk(w, h, r) {
        const cracks = new Map(), pore = [...Array(w * h)].map(() => r());
        for (let k = 0; k < Math.round((w * h) / 70); k++) { let x = r() * w, y = r() < 0.5 ? 0 : h - 1, dy = y ? -1 : 1, dx = r() - 0.5; for (let i = 0; i < 3 + r() * h * 0.7; i++) { cracks.set((y | 0) * w + (x | 0), 1); if (r() < 0.45) x += dx < 0 ? -1 : 1; else y += dy; if (r() < 0.2) dx = -dx; } }
        return (x, y) => {
            const i = y * w + x;
            if (cracks.has(i)) return [-2.2, false];
            if (cracks.has(i - 1) || cracks.has(i - w)) return [0.6, false];
            return [pore[i] < 0.1 ? -1 : pore[i] > 0.92 ? 0.6 : 0, false];
        };
    },
    corona(w, h, r) {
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
export const skin = (id, { base = 3.4, fall = 1.2, jag = 0, top = 0, edge, odd = false, plain = false, dent, rim = 1.2, grit: rough = 0.7 } = {}) => (f, w, h, _, c) => {
    const m = matter[id], r = seeded(...c.from, ...c.size, 'neswud'.indexOf(f[0])), g = plain ? () => [0, false] : surface[id](w, h, r), grit = [...Array(w * h)].map(() => r());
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
        let [dv, o] = g(x, y);
        if (dent && (f === 'north' || f === 'south')) {
            // One blow that went deeper than all others: [across, down, how far], as shares of the plate.
            const R = dent[2] * w, dx = u + 0.5 - dent[0] * w, dy = y + 0.5 - dent[1] * h, d = Math.hypot(dx, dy * 1.08 + dx * 0.12) / R, l = (f === 'south' ? -dx : dx) + dy * 1.2, side = l / (d * R * 1.5 + 0.01);
            dv = d > 1 ? 0 : d > 0.86 ? side * 2.4 : d < 0.2 ? 1.8 : side * 1.7 * (0.5 + d * 0.5) - 1.2 * (1 - d) + (Math.floor(d * R * 0.6) % 2 ? 0.5 : -0.35);
        }
        let v = base + dv + (grit[y * w + x] - 0.5) * rough;
        if (f === 'up') v += 0.7;
        if (f === 'down') v -= 1.8;
        if (wide && h > 1) v += 0.35 - (fall * y) / (h - 1);
        if (wide && y === 0 && h > 2) v += rim;
        if (wide && y === h - 1 && h > 2) v -= rim;
        if (wide && w > 5 && x === w - 1) v -= 0.6;
        // Next to where it broke it is burnt, for as far as the heat came.
        if (id === 'husk' && jag && wide) { const near = h - Math.floor(lo) - 1 - y; if (near < 4) v -= [2.6, 1.7, 0.9, 0.4][near]; } else if (id === 'husk' && top && wide) { const near = y - Math.floor(hi); if (near < 4) v -= [2.6, 1.7, 0.9, 0.4][near]; } else if (broke) v += 1;
        return [...tone(m, odd || o ? v * 0.72 : v, odd || o), 0];
    };
};
/** Light itself: brightest where it leaves the metal. Only for things that move in the game. */
export const ray = (id, from, to) => (f, w, h) => (x, y) => { const o = matter[id].odd, t = h > 1 ? 1 - y / (h - 1) : 0, v = from + (to - from) * t, i = Math.max(0, Math.min(o.length - 1, Math.round(v))); return [...o[i], i > 1 ? 1 : 0.6]; };

const ringed = (f, x, y, w, h) => (f === 'up' ? 0.6 : f === 'down' ? -1.8 : 0.5 - (1.2 * y) / Math.max(1, h - 1) - 0.7 * (Math.abs((x + 0.5) / w - 0.45) * 2) ** 2);
/** Scales and rings: how each metal is sewn into something that hangs and bends. Which light a pixel of the pattern has, by its place in it. */
const weave = {
    grown: (x, y) => ['4433', '4332', '3322', '2211'][y % 4][x % 4],
    struck: (x, y) => ['444440', '431120', '421330', '313420', '111110'][y % 5][x % 6],
    lattice: (x, y) => { const u = (((x + (y >> 1)) % 4) + 4) % 4; return y % 7 === 6 ? '1' : '4310'[u]; },
    drop: (x, y) => ['1431', '4532', '1321', '0110'][y % 4][(x + (y >> 2 & 1) * 2) % 4],
    husk: (x, y) => ['4443', '4332', '1210'][y % 3][(x + ((y / 3 | 0) % 2) * 2) % 4],
    corona: (x, y) => ['3331', '3003', '1333', '0330'][y % 4][(x + 1) % 4],
};
export const scales = (id, { base = 0, jag = 0 } = {}) => (f, w, h, _, c) => {
    const m = matter[id], p = weave[id], r = seeded(...c.from, f.charCodeAt(0)), some = [...Array(97)].map(() => r()), R = seeded(...c.from, 9), low = [];
    while (low.length < w) { const v = Math.floor(R() * jag * h), n = 1 + Math.floor(R() * 3); for (let i = 0; i < n; i++) low.push(v); }
    return (x, y) => {
        const wide = f !== 'up' && f !== 'down', u = f === 'south' ? w - 1 - x : x;
        if (jag && ((wide && y >= h - low[u]) || f === 'down')) return [0, 0, 0, 0, 0];
        const k = p(x, y), row = Math.floor(y / 3), one = some[(((x + (row % 2) * 2) >> 2) * 13 + row * 29) % 97];
        if (id === 'husk' && one < 0.11) return [...tone(m, 0.8 + (y % 3 === 0 ? 0.6 : 0), true), 0];
        if (id === 'corona' && k === '0' && one < 0.16) return [...m.odd[one < 0.07 ? 2 : 1], 1];
        return [...tone(m, Number(k) * (id === 'grown' ? 0.9 : 0.95) + base + ringed(f, x, y, w, h) + (id === 'husk' ? 1.2 : 0) + (one - 0.5) * (id === 'grown' ? 1.6 : 0.7)), 0];
    };
};
/** What the cloth and leather around each metal look like. */
export const wool = { grown: [66, 74, 70], struck: [88, 80, 62], lattice: [92, 84, 78], drop: [48, 52, 66], husk: [112, 98, 82], corona: [50, 45, 57] };
/** One strip of cloth. thread: the metal runs through it as a fine line. */
export const strip = (id, { thread = 0, jag = 0, dark = 1 } = {}) => (f, w, h, _, c) => {
    const base = wool[id].map((v) => v * dark), r = seeded(...c.from, f.charCodeAt(0)), g = [...Array(w * h)].map(() => r()), R = seeded(...c.from, 4), low = [];
    while (low.length < w) { const v = Math.floor(R() * jag * h), n = 1 + Math.floor(R() * 2); for (let i = 0; i < n; i++) low.push(v); }
    return (x, y) => {
        const wide = f !== 'up' && f !== 'down', u = f === 'south' ? w - 1 - x : x;
        if (jag && ((wide && y >= h - low[u]) || f === 'down')) return [0, 0, 0, 0, 0];
        if (thread && wide && h > 1 && y === Math.min(1, h - 1) && (x + c.from[1]) % 3 !== 0) { const run = (x + Math.round(c.from[1] * 5) + 60) % 17; return id === 'corona' ? (run < 5 ? [...matter.corona.odd[run === 2 ? 2 : 1], 1] : [...tone(matter[id], 4.6), 0]) : [...tone(matter[id], 5.2 - (x % 2)), 0]; }
        const k = (0.86 + g[y * w + x] * 0.16 + ((x + y) & 1) * 0.08) * (f === 'up' || (y === 0 && h > 1) ? 1.24 : y === h - 1 && h > 1 ? 0.66 : f === 'down' ? 0.6 : 1) * (jag ? 1.1 - (0.45 * y) / h : 1);
        return [...base.map((v) => Math.min(255, v * k)), 0];
    };
};
