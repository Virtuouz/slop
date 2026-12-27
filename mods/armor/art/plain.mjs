// The ordinary shells: what they are made of, and what all of them share. Whatever the cut and the material, the same
// dark cloth lies underneath from seam to seam, over the same soles, so any mix looks like one outfit.
import { cloth } from './looks.mjs';
import { mix, sh, wearer } from './suit.mjs';

export const UNDER = [57, 54, 60], SOLE = [58, 46, 42], VIOLET = [168, 76, 244], LILAC = [206, 150, 255], HOT = [248, 236, 255];
// Straps and cloth by rarity, as on the grips of weapons: leather, then black, then oxblood.
export const strap = (form) => [[104, 66, 46], [80, 56, 50], [47, 44, 58], [84, 34, 42], [104, 34, 38]][form - 1];

/** Forged metal: clean, lit from above, with a rolled edge. rivets: at the corners. flute: ridges. */
export const forged = (light, dark, bright) => ({ rivets = 0, flute = 0 } = {}) => (f, w, h, r) => {
    const worn = [...Array(w * h)].map(() => r());
    return (x, y) => {
        const wide = f !== 'up' && f !== 'down';
        let c = mix(light, dark, wide && h > 1 ? 0.75 * (y / (h - 1)) ** 1.3 : 0.12);
        if (wide && w > 3 && x === Math.floor(w * 0.3)) c = mix(c, bright, 0.28);
        if (flute && wide && w > 3 && x % 2) c = sh(c, 0.84);
        if (worn[y * w + x] < 0.06) c = sh(c, 0.9);
        if (wide && w > 3 && (x === 0 || x === w - 1)) c = sh(c, 0.9);
        if (wide && y === 0 && h > 1) c = mix(c, bright, 0.7);
        if (wide && y === h - 1 && h > 2) c = sh(c, 0.68);
        if (rivets && wide && w > 4 && h > 3 && y === 1 && (x === 1 || x === w - 2)) c = sh(dark, 0.62);
        if (f === 'down') c = sh(c, 0.55);
        return [...c, 0];
    };
};
export const steel = forged([164, 167, 178], [90, 93, 106], [216, 218, 226]);
/** Blackened, for the edges of the best pieces. */
export const dim = forged([74, 73, 88], [40, 38, 50], [124, 122, 146]);
/** The steel of what an arcane piece once was, as on arcane weapons. */
export const old = forged([128, 132, 154], [66, 69, 92], [184, 190, 208]);
export const gold = () => forged([216, 174, 88], [146, 102, 44], [246, 227, 160])();

// Of rings: lit side, shaded side, what lies between them, and the hole. Close to each other: from a few blocks away it
// is heavy cloth of metal, and the rings only show up close.
export const IRON = [[158, 161, 173], [146, 149, 161], [134, 137, 149], [108, 110, 123]];
export const HUSK = [[126, 130, 154], [116, 120, 144], [105, 109, 133], [80, 83, 107]];
const RING = ['###.', '#o#.', '.###', '.#o#'];
/** Light from above that rounds a piece, so that the body shows and not the pattern. */
const round = (f, x, y, w, h) => {
    if (f === 'up') return 1.1;
    if (f === 'down') return 0.55;
    const side = w > 2 ? Math.abs((x + 0.5) / w - 0.45) * 2 : 0;
    return 1.12 - 0.24 * (h > 1 ? y / (h - 1) : 0.4) - 0.2 * side * side;
};
/**
 * Rings three pixels wide round a small hole, each row moved by half a ring.
 *
 * @param hem the lower edge, where the piece ends and isn't only covered by the next
 * @param points the lower edge is ragged
 * @param lit for how many rows above the lower edge light stands in the holes, and the edge itself is light
 */
export const mail = ({ of = IRON, hem = 0, points = 0, k = 1, lit = 0 } = {}) => (f, w, h) => (x, y) => {
    const wide = f !== 'up' && f !== 'down', gap = points && x % 4 > 1, low = h - (gap ? 2 : 1), at = RING[y % 4][(x + 1) % 4];
    if (gap && wide && y > low) return [0, 0, 0, 0, 0];
    if (wide && lit && (y === low || (at === 'o' && y > low - lit))) return [...(y === low && x % 3 ? LILAC : VIOLET), 1];
    const c = wide && hem && y === low ? of[0] : at === 'o' ? of[3] : at === '#' ? (y % 2 ? of[1] : of[0]) : of[2];
    return [...sh(c, k * round(f, x, y, w, h)), 0];
};

/** One turn of a strip of cloth: a lit upper edge, a dark lower one, a weave. */
export const strip = (base) => (f, w, h, r) => {
    const g = [...Array(w * h)].map(() => r());
    return (x, y) => {
        let c = sh(base, 0.9 + g[y * w + x] * 0.14 + ((x + y) & 1) * 0.05);
        if (f === 'up' || (y === 0 && h > 1)) c = sh(c, 1.22);
        if (y === h - 1 && h > 1 && f !== 'up') c = sh(c, 0.68);
        if (f === 'down') c = sh(c, 0.6);
        return [...c, 0];
    };
};
/** Stitched in long pads, as cloth under armor is. */
export const quilt = (base) => (f, w, h, r) => {
    const b = cloth(base, 0, 0.12)(f, w, h, r);
    return (x, y) => { const c = b(x, y); return w > 3 && x % 3 === 0 ? [...sh(c.slice(0, 3), 0.76), 0] : c; };
};
export { cloth };

// Bone that somebody chose, scraped clean and cut to shape. Paler than the king's, and without a crack of light.
const IVORY = [220, 209, 181], HORN = [160, 144, 116];
export const slab = (dull = 0) => (f, w, h, r) => {
    const g = [...Array(w * h)].map(() => r()), vein = Math.floor(r() * w);
    return (x, y) => {
        const wide = f !== 'up' && f !== 'down';
        let c = mix(sh(IVORY, 1 - dull * 0.25), HORN, wide && h > 1 ? 0.7 * (y / (h - 1)) ** 1.5 : 0.15);
        // Pores where the bone is cut, near its edge.
        if (wide && h > 3 && y >= h - 2 && g[y * w + x] < 0.3) c = sh(c, 0.66);
        if (wide && w > 3 && h > 3 && x === vein && y > 0 && y < h - 1) c = sh(c, 0.86);
        if (wide && y === 0 && h > 1) c = sh(c, 1.1);
        if (wide && y === h - 1 && h > 2) c = sh(c, 0.74);
        if (f === 'down') c = sh(c, 0.6);
        return [...c, 0];
    };
};
/** Small tiles of bone in rows, laced with sinew. */
export const tiles = (f, w, h, r) => {
    const g = [...Array((w + 4) * (h + 4))].map(() => r());
    return (x, y) => {
        const row = Math.floor(y / 3), shift = row & 1, col = (x + shift) % 3, tile = Math.floor((x + shift) / 3);
        if (y % 3 === 2) return [...(col === 1 ? [138, 72, 66] : [66, 50, 50]), 0];
        if (col === 2) return [84, 70, 62, 0];
        const c = sh(mix(IVORY, HORN, 0.2 + g[row * w + tile] * 0.5), y % 3 ? 0.88 : 1.04);
        return [...sh(c, f === 'down' ? 0.6 : 1), 0];
    };
};
/** Strings of knucklebones beside each other. loose: how many rows above the lower edge they hang apart. */
export const beads = ({ k = 1, loose = 0 } = {}) => (f, w, h, r) => {
    const g = [...Array(w)].map(() => 0.93 + r() * 0.1), end = [...Array(w)].map(() => (loose ? Math.floor(r() * 2) : 0));
    return (x, y) => {
        const wide = f !== 'up' && f !== 'down', odd = x % 2, at = (y + 2 * odd) % 4;
        if (wide && loose && (y >= h - end[x] || (odd && y >= h - loose))) return [0, 0, 0, 0, 0];
        // The thread between two beads is only a little darker.
        return [...sh(at === 3 ? [164, 142, 114] : mix(IVORY, HORN, (odd ? 0.42 : 0.2) + at * 0.08), k * g[x] * round(f, x, y, w, h)), 0];
    };
};
const SINEW = [156, 84, 78];
export const sinew = strip(SINEW);
export const dark = () => () => () => [15, 13, 19, 0];

/** Light that has weight: it drifts, pale at heart, violet where it thins. */
export const light = (f, w, h, r) => {
    const a = r() * 6, b = r() * 6;
    return (x, y) => {
        const v = 0.5 + 0.5 * Math.sin(x * 0.42 + a + Math.sin(y * 0.4 + b));
        return [...(v > 0.985 ? mix(LILAC, HOT, 0.3) : mix([128, 52, 214], LILAC, v * v * 0.8)), 1];
    };
};
export const rim = () => () => () => [...VIOLET, 1];

/** A wearer with the cloth that all ordinary shells share, and names for where things are. */
export function start(id, form, slim, { under = quilt(UNDER) } = {}) {
    const m = wearer(slim), { w, x, out } = m.arm;
    m.id = `${id}_${form}`;
    const sides = [['r', 1], ['l', -1]].map(([n, s]) => ({
        n, s, w, u: 'arm_' + n, f: 'forearm_' + n, t: 'leg_' + n, b: 'shin_' + n,
        /** From the middle of the arm, from its outside, from the middle of the leg: outwards. */
        A: (v) => (x + v) * s, O: (v) => (out + v) * s, L: (v) => (2 + v) * s,
    }));
    m.piece = 'chestplate';
    m.shirt(under);
    for (const { n, s } of sides) m.sleeve(n, s, under, under);
    m.piece = 'leggings';
    // The same belt for all of them.
    m.box('body', [0, 12.9, 0], [9, 1.4, 5], strip(strap(form)));
    for (const { n, s } of sides) m.trouser(n, s, under, under);
    m.piece = 'boots';
    for (const { n, s } of sides) m.shoe(n, s, strip(SOLE));
    return { m, sides, t2: form >= 2, t3: form >= 3, t4: form >= 4, t5: form >= 5 };
}

/** Strips wound around a limb or the body from one height to another, never quite level. mat(i) is the i-th turn's. */
export function wind(m, bone, [x, z], from, to, turns, [w, d], mat, { tilt = 7, s = 1, over = 0.35, ...o } = {}) {
    const h = (from - to) / turns;
    for (let i = 0; i < turns; i++) {
        const k = i % 2 ? 0.16 : 0;
        m.box(bone, [x, from - h * (i + 0.5), z], [w + k, h + over, d + k], mat(i), { rot: [i % 2 ? 3 : -2, 0, (i % 3 === 1 ? -0.5 : 1) * tilt * s], ...o });
    }
}

/**
 * A sheet that broke along steps and stayed where it was, more or less. cuts: height of each break at the middle, slope:
 * how it climbs across the sheet, pull: how far what lies below each break has slipped sideways. axis 1: a sheet on the side.
 */
export function broken(m, bone, [x, y, z], [w, h, d], mat, { cuts = [0], slope = 0.5, gap = 0.9, pull = 0.3, axis = 0, step = 2.2, ...o } = {}) {
    const n = Math.max(1, Math.round(w / step)), cw = w / n;
    for (let i = 0; i < n; i++) {
        const u = -w / 2 + cw * (i + 0.5), at = cuts.map((c, k) => c + u * slope * (k % 2 ? -0.7 : 1) + (i % 2 ? 0.35 : -0.25)), ends = [h / 2, ...at, -h / 2];
        for (let k = 0; k + 1 < ends.length; k++) {
            const top = ends[k] - (k ? gap / 2 : 0), low = ends[k + 1] + (k + 2 < ends.length ? gap / 2 : 0), hh = top - low;
            if (hh < 0.5) continue;
            const v = u + (k % 2 ? pull : 0), out = (i % 2) * 0.08 + (k % 2) * 0.12;
            m.box(bone, axis ? [x + Math.sign(x) * out, y + (top + low) / 2, z + v] : [x + v, y + (top + low) / 2, z + Math.sign(z) * out], axis ? [d, hh, cw + 0.05] : [cw + 0.05, hh, d], mat, o);
        }
    }
}
