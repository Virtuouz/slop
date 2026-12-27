// Plate: heavy. Outline: broad shoulders that stand away from the arms, a closed head without a neck, thick shins.
import { broken, cloth, dark, dim, gold, light, old, rim, sinew, slab, start, steel, strap, strip, tiles } from './plain.mjs';

/**
 * Clean forged steel. Common covers what must be covered, Rare closes it, Legendary edges it in black and crests it.
 *
 * @param of another metal: its steel, its dark one, its own crest and what else it adds. See mods/metals/art/armor.mjs
 */
export function metal(form, slim, of = {}) {
    const all = start(of.id ?? 'plate_metal', form, slim), { m, sides, t2, t3, t4, t5 } = all, metal = of.steel ?? steel;
    const S = metal(), R = metal({ rivets: 1 }), D = (of.dim ?? dim)(), E = t4 ? D : S, F = t5 ? metal({ flute: 1 }) : S, h = 'head', c = 'body', T = { trim: 1 };
    m.piece = 'helmet';
    m.box(h, [0, 28.4, 4.5], [9.2, 8.6, 1], S).box(h, [0, 24.4, 5], [9, 1.6, 1.8], S, { rot: [-18, 0, 0] });
    for (const s of [1, -1]) m.box(h, [4.5 * s, 28.4, 0.2], [1, 8.8, 9], R, T);
    m.box(h, [0, 32.7, 0], [9.6, 1.8, 9.8], S, T).box(h, [0, 33.9, 0.1], [7.6, 1, 7.8], S);
    if (!t3) {
        // Open for the eyes and the mouth, with cheeks that reach round.
        m.box(h, [0, 31.2, -4.7], [9.2, 1.6, 0.9], S, T).box(h, [0, 29.2, -4.95], [1.1, 4, 0.7], S);
        for (const s of [1, -1]) m.box(h, [3.2 * s, 25.4, -4.6], [2.6, 2.8, 0.9], S, T).box(h, [4 * s, 28.2, -4.55], [1, 3, 0.8], S);
        // Uncommon guards the chin, and has a ridge.
        if (t2) m.box(h, [0, 34.6, 0], [1.4, 0.9, 8], S).box(h, [0, 24.5, -5.1], [6, 1.7, 0.9], S, T);
    } else {
        // Closed: a dark slit under a heavy brow, and a face that is one bent sheet, drawn out like a ship's bow.
        m.box(h, [0, 28.4, -4.3], [8.4, 8, 0.5], dark());
        m.box(h, [0, 31.2, -4.9], [9.2, 2.7, 1.1], S, T).box(h, [0, 30.4, -5.6], [t4 ? 7 : 5, 1, 0.8], E);
        const p = t5 ? 1 : t4 ? 0.65 : 0.3;
        m.box(h, [0, 25.9, -4.8], [8.8, 4.6, 1], S, T).box(h, [0, 25.6, -5.4 - p * 0.3], [5.8, 4.4, 0.9], S, T).box(h, [0, 25.3, -5.9 - p * 0.7], [2.6, 4.2, 0.9 + p * 0.4], S);
        if (t5) m.box(h, [0, 25, -7.4], [1, 3.2, 0.8], S);
        for (const s of [1, -1]) for (const x of t4 ? [1.75, 2.5, 3.3, 3.95] : [1.9, 3.2]) m.box(h, [x * s, 25.6, x > 2.8 ? -5.33 : -5.9 - p * 0.3], [0.35, 2.4, 0.14], dark());
        for (const s of [1, -1]) m.box(h, [5.1 * s, 29.4, -0.6], [0.6, 2, 2], D);
        // A ridge from brow to neck; at Legendary a comb of steel that sweeps back.
        if (of.crest) of.crest(m, form, S);
        else if (!t4) m.box(h, [0, 34.6, 0], [1.4, 0.9, 8], S);
        else if (!t5) for (const [z, y, l] of [[-2.8, 34.6, 1.4], [0, 35.1, 2.2], [2.8, 35.2, 2.4]]) m.box(h, [0, y, z], [0.9, l, 3], S, { rot: [-10, 0, 0] });
        else {
            m.box(h, [0, 34.3, -5.2], [1.4, 1.4, 0.8], gold());
            for (const [z, y, l, a] of [[-3.4, 34.8, 2, -20], [-1, 35.7, 2.8, -20], [1.6, 36.5, 3.6, -20], [4, 36.3, 4, -8], [5.7, 34.4, 3.6, 24]]) m.box(h, [0, y, z], [0.9, l, 2.7], S, { rot: [a, 0, 0] });
        }
    }

    m.piece = 'chestplate';
    const z = [-2.9, -3, -3.2, -3.35, -3.5][form - 1];
    m.box(c, [0, 20.2, z], [8.8, 7, 1.5], R, T).box(c, [0, 15.4, z + 0.5], [8, 3.6, 1.2], F, T);
    if (t3) m.box(c, [0, 19.6, z - 0.8], [6.4, 5.2, 0.8], S, T);
    if (t2) m.box(c, [0, 13.4, z + 0.3], [8.8, 1.3, 1.2], E);
    if (t5) m.box(c, [0, 18.6, z - 1.4], [2.2, 6.2, 0.9], S, T).box(c, [0, 22.9, z - 0.85], [8.4, 0.9, 0.5], D).box(c, [0, 16.8, z - 0.5], [7, 0.8, 0.8], D);
    else if (t4) m.box(c, [0, 18.8, z - 1.3], [1.6, 5.8, 0.7], S, T).box(c, [0, 22.9, z - 0.85], [7.4, 0.8, 0.5], D);
    else m.box(c, [0, 19, z - (t3 ? 1.3 : 0.8)], [1, 5.4, 0.5], S);
    m.box(c, [0, 19.4, 3], [8.6, 8.4, 1.2], R, T).box(c, [0, 14.2, 2.8], [7.8, 2.6, 0.9], F);
    if (t5) m.box(c, [0, 18.8, 3.7], [1.6, 8.6, 0.6], D);
    // The collar stands round the neck and leaves room for the turning head.
    if (t2) m.box(c, [0, 24, -3.7], [7.4, 1.5, 1.2], E).box(c, [0, 24.4, 3.6], [8, 1.8, 1], E);
    for (const { u, f, s, w, A, O } of sides) {
        // Shoulders: a cap and sheets below it, each round the whole arm and wider than the last.
        const k = [0.5, 0.75, 1, 1.3, 1.6][form - 1];
        m.box(u, [A(0.8 + k * 0.5), 24 + k * 0.4, 0], [w + 1.6 + k, 2.8 + k * 0.4, 6 + k], t5 ? S : R, { ...T, rot: [0, 0, -9 * s] });
        m.box(u, [A(0.5 + k * 0.4), 25.6 + k * 0.6, 0], [w + k * 0.4, 0.9, 4.8 + k], S, { rot: [0, 0, -9 * s] });
        for (let i = 0; i < [1, 2, 2, 3, 3][form - 1]; i++) {
            m.box(u, [A(0.7 + k * 0.7 + i * 0.12), 21.9 - i * 1.4, 0], [w + 1.3 + k * 0.6 - i * 0.2, 1.7, 5.7 + k * 0.8 - i * 0.3], S, { ...T, rot: [0, 0, 5 * s] });
            if (t5 || (t4 && i === 2)) m.box(u, [A(0.7 + k * 0.7 + i * 0.12), 21.2 - i * 1.4, 0], [w + 2.3 - i * 0.2, 0.5, 7 - i * 0.3], D, { rot: [0, 0, 5 * s] });
        }
        // A standing rim keeps blows from the neck.
        const up = t5 ? 2.2 : t4 ? 2 : t3 && s > 0 ? 1.8 : 0;
        if (up) m.box(u, [A(1.3), 25.8 + k * 0.4 + up / 2, 0], [0.9, up, 5.6 + k], S, { rot: [0, 0, -6 * s] });
        if (t5) m.box(u, [A(1.45), 26.5 + up, 0], [1.1, 0.5, 7.5], D, { rot: [0, 0, -6 * s] });
        if (t2) m.box(f, [O(0.1), 17.8, 0], [1.6, 2.4, 3.6], S, T);
        if (t3) {
            m.box(f, [O(0.9), 17.8, 0], [0.8, 1.2, 1.8], D);
            if (t4) m.box(f, [O(0.5), 18.2, 1.8], [0.8, 3.4, 3.4], S, { rot: [24, 0, 0] });
        }
        m.box(f, [A(0.1), 14.9, 0], [w + 1.2, t3 ? 3.4 : 2.8, 5.2], R, T);
        if (t3) m.box(f, [A(0.1), 13.2, 0], [w + (t5 ? 2.4 : 1.8), 1.2, t5 ? 6.3 : 5.8], E).box(f, [O(0.45), 12, 0], [0.7, 1.7, 4.2], S);
    }

    m.piece = 'leggings';
    m.box(c, [0, 12.8, -2.8], [t5 ? 2.6 : 2, 1.8, 0.7], t5 ? gold() : E);
    if (t3) m.box(c, [0, 13.1, 0], [9.6, 1.1, 5.7], E);
    for (const { t, s, L } of sides) {
        const k = t5 ? 1 : 0;
        // Sheets hang from the belt over the hips, wider with each row.
        m.box(t, [L(0.35), 11, -2.9 - k * 0.2], [3.9, 2.2, 0.9], S, { ...T, rot: [-5, 0, 0] });
        m.box(t, [L(2.7 + k * 0.2), 10.8, 0], [0.9, 2.6, 4.6], S, { ...T, rot: [0, 0, 9 * s] });
        if (t2) m.box(t, [L(0.5), 10.6, 2.8], [4, 3, 0.8], S, { rot: [5, 0, 0] });
        if (t3) {
            m.box(t, [L(0.5), 9.3, -3.2 - k * 0.4], [4.1, 2, 0.9], S, { ...T, rot: [-7, 0, 0] });
            m.box(t, [L(3 + k * 0.4), 9, 0], [0.9, 2.3, 5 + k * 0.4], S, { ...T, rot: [0, 0, 12 * s] });
        }
        if (t5) m.box(t, [L(3.8), 7.5, 0], [0.8, 1.6, 5.2], D, { rot: [0, 0, 16 * s] }).box(t, [L(0.6), 8.1, -3.75], [4.2, 0.6, 0.9], D);
        m.box(t, [L(0.2), 7.6, -2.6], [3.6, 2, 0.7], S, T);
    }
    if (t4) m.box('skirt_front', [0, 9.4, -3.9], [2.6, 7, 0.4], cloth(strap(form), 0.2));
    if (t5) {
        m.back = 1;
        m.box('skirt_back', [0, 8.6, 3.2], [7.6, 8.6, 0.5], cloth(strap(5), 0.3));
        m.back = 0;
    }

    m.piece = 'boots';
    for (const { b, s, L } of sides) {
        const k = t5 ? 0.5 : t3 ? 0.25 : 0;
        m.box(b, [L(0.1), 3.4, -2.6 - k * 0.6], [4 + k, 3.6, 1.1], R, T);
        if (t2) m.box(b, [L(0.25), 3.5, 0.2], [5.1 + k, 3.3, 5.1], F, T);
        if (t3) m.box(b, [L(0.1), 3.6, -3.3 - k], [1.2, 3.8, 0.7], E);
        m.box(b, [L(0.1), 5.9, -3 - k * 0.5], [t3 ? 3.8 : 3.2, t3 ? 2.5 : 2, 1.2], S, T);
        if (t3) m.box(b, [L(0.1), 5.9, -3.8 - k], [1.8, 1.4, 0.8], E).box(b, [L(2.8 + k * 0.3), 5.9, -0.6], [0.7, t5 ? 3.4 : 2.4, t5 ? 3.6 : 2.6], S, { rot: [0, 0, -8 * s] });
        // The foot: caps in steps. At Legendary they run out to a point.
        m.box(b, [L(0.12), 1, -2.5], [5.3, 1.9, 2], S);
        if (t3) m.box(b, [L(0.12), 0.8, -3.7], [4.4, 1.5, 1.3], E);
        if (t5) m.box(b, [L(0.12), 0.6, -4.7], [3, 1.1, 1.2], S).box(b, [L(0.12), 0.5, -5.6], [1.4, 0.8, 1], S);
    }
    of.add?.(all, S, D);
    return m.pack();
}

/**
 * Broad flat bones: shoulder blades, hips and knee caps, scraped, cut and laced with sinew over tiles. No skull, no ribs,
 * no horns and no eye: those are the dead king's.
 */
export function bone(form, slim) {
    const { m, sides, t2, t3, t4, t5 } = start('plate_bone', form, slim);
    const B = slab(), O2 = slab(1), h = 'head', c = 'body', T = { trim: 1 };
    /** Two short threads that cross. */
    const lace = (bn, x, y, z, k = 1) => { for (const a of [35, -35]) m.box(bn, [x, y, z], [0.4, 2.2 * k, 0.35], sinew, { rot: [0, 0, a] }); };
    m.piece = 'helmet';
    m.box(h, [0, 28.05, 4.4], [9, 9.3, 0.9], t2 ? tiles : strip(strap(form)));
    for (const s of [1, -1]) m.box(h, [4.45 * s, 28.6, t3 ? -0.1 : 0.6], [0.9, 8.4, t3 ? 9.2 : 7.8], t2 ? tiles : strip(strap(form)));
    // A dome of three plates, the middle one on top.
    m.box(h, [0, 33.2, 0], [4, 1.6, 9.6], B, T);
    for (const s of [1, -1]) m.box(h, [3.2 * s, 32.8, 0], [3.8, 1.4, 9.3], O2, { ...T, rot: [0, 0, -14 * s] }).box(h, [2 * s, 33.7, -2.4], [0.5, 0.6, 0.7], sinew).box(h, [2 * s, 33.7, 2.4], [0.5, 0.6, 0.7], sinew);
    if (!t3) {
        m.box(h, [0, 31.4, -4.8], [7.4, 1.8, 0.9], B, T);
        for (const s of [1, -1]) m.box(h, [4.4 * s, 28, -3.6], [1.1, 5.6, 2.2], B, T).box(h, [4.6 * s, 25, -2.2], [0.6, 2.4, 0.8], sinew);
    } else {
        // Two halves of a hip, turned upside down: they meet on the nose and flare at the temples.
        m.box(h, [0, 28.4, -4.3], [8.2, 8.2, 0.5], dark());
        for (const s of [1, -1]) {
            m.box(h, [2.5 * s, 31, -5], [4.8, 2.6, 1.1], B, { ...T, rot: [0, 0, 8 * s] });
            m.box(h, [2.1 * s, 25.8, -5], [3.9, 4.6, 1.1], B, { ...T, rot: [0, 6 * s, 0] });
            m.box(h, [3.9 * s, 24.6, -4.6], [2, 2.6, 1.3], O2, { rot: [0, 0, 14 * s] });
            // The wings of the hip lie back along the head and widen it, as a snake widens its own.
            m.box(h, [5.4 * s, 30, -1.2], [1, 6, 4.4], B, { ...T, rot: [0, 24 * s, -6 * s] });
            if (t4 && !t5) m.box(h, [6.4 * s, 30, 1.4], [0.9, 5.4, 2.8], O2, { ...T, rot: [0, 36 * s, -7 * s] });
            if (t5) m.box(h, [6.8 * s, 30.4, 1.6], [1, 7.6, 3.2], O2, { ...T, rot: [0, 40 * s, -9 * s] }).box(h, [6.4 * s, 25.8, 1.2], [0.9, 2.6, 2.6], B, { rot: [0, 34 * s, 16 * s] });
        }
        for (const y of t4 ? [27, 25.4, 23.9] : [26.8, 24.8]) lace(h, 0, y, -5.75, 0.8);
        if (t5) for (let i = 0; i < 6; i++) m.box(h, [0, [33.8, 34.8, 35.1, 34.9, 33.4, 31][i], [-5, -3.2, -1, 1.4, 3.8, 5.3][i]], [1.9 - i * 0.1, 1.6, 1.5], B, { rot: [[-30, -12, 0, 10, 40, 80][i], 0, 0] });
    }

    m.piece = 'chestplate';
    const z = t5 ? -3.4 : t3 ? -3.2 : -2.9;
    if (t3) m.box(c, [0, 15.6, -2.6], [8.6, 5, 0.9], tiles);
    /** A shoulder blade: broad above, narrow below, with its ridge. */
    const scapula = (bn, [x, y, zz], [w, l, d], s, rot, k = B) => {
        const o = { rot, pivot: [x, y, zz] };
        m.box(bn, [x, y + l * 0.3, zz], [w, l * 0.42, d], k, { ...o, ...T }).box(bn, [x - w * 0.06 * s, y - l * 0.08, zz], [w * 0.76, l * 0.4, d * 0.92], k, { ...o, ...T }).box(bn, [x - w * 0.12 * s, y - l * 0.38, zz], [w * 0.46, l * 0.3, d * 0.86], k, o);
        m.box(bn, [x, y + l * 0.2, zz - d * 0.6], [w * 0.9, 0.7, 0.6], O2, { rot: [rot[0], rot[1], rot[2] + 10 * s], pivot: [x, y, zz] });
    };
    for (const s of [1, -1]) scapula(c, [2.3 * s, 19.6, z], [4.3, t3 ? 8 : 7, 1.1], s, [0, 0, 5 * s]);
    for (const y of t3 ? [22, 19.8, 17.6] : [21, 18.6]) lace(c, 0, y, z - 0.75);
    if (t5) m.box(c, [0, 14.4, z + 0.1], [3.4, 3, 0.9], B, T).box(c, [0, 12.9, z + 0.2], [1.9, 1.4, 0.8], O2);
    m.box(c, [0, 18.4, 2.7], [8.4, t3 ? 10.4 : 8, 0.8], tiles);
    if (t2) for (const s of [1, -1]) m.box(c, [2.4 * s, 20.8, 3.3], [3.6, 5, 0.9], O2, { ...T, rot: [0, 0, 8 * s] });
    if (t3) for (const s of [1, -1]) m.box(c, [2.2 * s, 24.1, -3.5], [3.8, 1.3, 1.1], B, { rot: [0, 0, 10 * s] });
    for (const { u, f, s, w, A, O } of sides) {
        const k = [0, 0.5, 1, 1.15, 1.3][form - 1];
        m.box(u, [A(0.5), 24.6, 0], [w + 0.4, 1.3, 5], O2, T);
        if (t2) m.box(u, [A(0.1), t3 ? 21 : 22, 0], [w + 1, t3 ? 5.4 : 3.4, 5.1], tiles, T);
        // The blade lies over the shoulder with its broad side out.
        const o = { rot: [0, 0, -20 * s], pivot: [O(0.4), 23.4, 0] };
        m.box(u, [O(1), 24 + k * 0.4, 0], [1.4, 3.4, 5.4 + k * 1.2], B, { ...o, ...T }).box(u, [O(1), 21.5 + k * 0.2, 0], [1.3, 2.4, 4.2 + k * 0.7], O2, { ...o, ...T });
        if (t3) m.box(u, [O(1.05), 19.8, 0], [1.2, 1.8, 2.8], B, o).box(u, [O(1.9), 23.6, 0], [0.7, 0.8, 5.6 + k], O2, { rot: [10, 0, -20 * s], pivot: [O(0.4), 23.4, 0] });
        if (t4 && !t5) m.box(u, [O(1.6), 26.2, 1], [1, 2.6, 4.4], B, { rot: [18, 0, -30 * s] });
        if (t5) {
            // A second one stands behind it, no higher than the chin.
            m.box(u, [O(1.7), 26.8, 1.2], [1, 3.6, 5.2], B, { rot: [18, 0, -30 * s] }).box(u, [O(2.6), 28.6, 2], [0.9, 1.8, 3.2], O2, { rot: [18, 0, -36 * s] });
            // Threads stretched from the shoulder to the elbow.
            for (const zz of [-1.7, 0, 1.7]) m.bar(u, [O(1.5), 21, zz], [O(0.6), 18.4, zz * 0.7], 0.45, sinew);
        }
        m.box(f, [O(0.4), 15, 0], [1.1, t3 ? 5 : 4, 3.8], B, T);
        if (t2) m.box(f, [A(0), 15, -2.5], [w - 0.6, 4, 0.9], O2, T);
        if (t3) m.box(f, [O(0.6), 17.9, 0], [1.4, 2, 2.6], B);
        for (const y of [16.4, 13.8]) m.box(f, [A(0), y, 0], [w + 1, 0.6, 5], sinew);
        if (t5) for (const zz of [-1.4, 0, 1.4]) m.box(f, [O(0.35), 12.2, zz], [0.8, 1.9, 1.1], B);
    }

    m.piece = 'leggings';
    if (t3) for (const s of [1, -1]) m.box(c, [2 * s, 12.7, -3], [3.6, 1.9, 1], B, { rot: [0, 0, 14 * s] });
    else m.box(c, [0, 12.8, -2.8], [2, 1.7, 0.7], B);
    for (const { t, s, L } of sides) {
        m.box(t, [L(0.3), t3 ? 9.6 : 10.2, -2.7], [4, t3 ? 4.6 : 3, 0.8], t3 ? tiles : O2, T);
        m.box(t, [L(2.8), t3 ? 10.2 : 10.6, 0], [1, t3 ? 4 : 3, t3 ? 4.8 : 4], B, { ...T, rot: [0, 0, 8 * s] });
        if (t3) m.box(t, [L(0.2), 10.2, 2.7], [4, 3.4, 0.8], tiles);
        if (t4) m.box(t, [L(0.6), 10.4, -3.4], [3, 3.4, 0.8], B, { ...T, rot: [-6, 0, 5 * s] });
        if (t5) m.box(t, [L(3.5), 11.2, 0.4], [0.9, 3, 5.4], O2, { rot: [0, 0, 20 * s] });
        m.box(t, [L(0.41), 8, 0], [5, 0.6, 5], sinew);
    }
    m.piece = 'boots';
    for (const { b, s, L } of sides) {
        // A knee cap on the knee.
        m.box(b, [L(0.1), 5.7, -3], [t3 ? 3.8 : 3, t3 ? 2.8 : 2.2, 1.1], B, T);
        if (t3) m.box(b, [L(0.1), 5.8, -3.7], [2.2, 1.6, 0.7], O2);
        m.box(b, [L(0.1), 3, -2.7], [3.4, 3.4, 0.9], O2, T);
        if (t2) m.box(b, [L(2.6), 3.6, 0], [0.9, 4, 3.8], B, { ...T, rot: [0, 0, -4 * s] });
        if (t5) m.box(b, [L(3), 5.8, 0.6], [0.8, 2.8, 3.2], O2, { rot: [12, 0, -18 * s] });
        for (const y of t3 ? [4, 2.2] : [3]) m.box(b, [L(0.41), y, 0], [5.1, 0.6, 5.1], sinew);
        for (const x of [-1.6, 0.1, 1.8]) m.box(b, [L(x), 1, -3.3], [1.5, 1.6, t3 ? 2 : 1.4], x === 0.1 ? B : O2);
        if (t5) for (const x of [-1.6, 0.1, 1.8]) m.box(b, [L(x), 0.6, -4.7], [1.2, 1, 1.2], B);
    }
    return m.pack();
}

/**
 * Steel plate that broke and never fell. Common: one crack. Rare: it is in pieces, and light holds them. Legendary: the
 * pieces drift, some have left. Bright and heavy where The Absent is black and upright; no mask, no shards, no night sky.
 */
export function arcane(form, slim) {
    const { m, sides, t2, t3, t4, t5 } = start('plate_arcane', form, slim);
    const S = old(), R = old({ rivets: 1 }), h = 'head', c = 'body', T = { trim: 1 };
    // How far the pieces stand apart, and off the body.
    const gap = [0.8, 0.9, 1.1, 1.3, 1.5][form - 1], off = [0, 0, 0.25, 0.4, 0.55][form - 1];
    const br = (bn, at, size, o = {}) => broken(m, bn, at, size, S, { gap, pull: 0.3 + off * 0.5, ...T, ...o });
    /** A piece on its own in the air, with light on its lower side. */
    const drift = (bn, [x, y, z], [w, hh, d], rot) => m.box(bn, [x, y, z], [w, hh, d], S, { rot }).box(bn, [x, y - hh / 2 - 0.2, z], [w * 0.6, 0.45, d * 0.6], rim(), { rot });
    m.piece = 'helmet';
    if (!t3) {
        m.box(h, [0, 28.4, 4.5], [9.2, 8.6, 1], S);
        for (const s of [1, -1]) m.box(h, [4.5 * s, 28.4, 0.2], [1, 8.8, 9], S, T).box(h, [3.2 * s, 25.4, -4.6], [2.6, 2.8, 0.9], S, T).box(h, [4 * s, 28.2, -4.55], [1, 3, 0.8], S);
        m.box(h, [0, 31.2, -4.7], [9.2, 1.6, 0.9], S, T);
        // The crown has been cut off, and sits askew.
        m.box(h, [0, 32.6, 0], [8.8, 0.9, 9], light);
        m.box(h, [0.4, 33.7, 0.2], [9.4, 1.4, 9.6], S, { ...T, rot: [0, 0, -4] }).box(h, [0.6, 34.6, 0.3], [7.2, 0.9, 7.4], S, { rot: [0, 0, -4] });
    } else {
        // Closed, but the crack runs right across it, and something bright looks out.
        m.box(h, [0, 28.4, 0], [8.7, 8.6, 8.7], light);
        const jaw = { rot: [0, 0, [1.5, 3, 5][form - 3]] };
        m.box(h, [0, 31.4 + off * 0.5, -4.8 - off], [9.4, 3.4, 1.1], R, T).box(h, [0, 30.4 + off * 0.5, -5.5 - off], [6, 1, 0.8], S);
        m.box(h, [0, 25.6 - off * 0.5, -4.8 - off], [9.4, 3.8, 1.1], S, { ...T, ...jaw }).box(h, [0, 25.3 - off * 0.5, -5.6 - off], [4.8, 3.4, 0.9], S, { ...T, ...jaw });
        br(h, [0, 28.4, 4.8 + off], [9.2, 9, 1], { cuts: [-0.4], slope: 0.4 });
        for (const s of [1, -1]) br(h, [(4.8 + off) * s, 28.4, 0], [8.8, 9, 1], { axis: 1, cuts: [0.8], slope: 0.35 });
        m.box(h, [0.3, 33.6 + off, 0], [9.4 + off, 1.4, 9.8 + off], S, { ...T, rot: [0, 0, -3] }).box(h, [0.4, 34.6 + off, 0.2], [7, 1, 7.4], S, { rot: [0, 0, -3] });
    // Its comb broke in three, and the pieces kept their places.
    if (t5) for (const [z, y, l, r] of [[-3, 36.2, 2.2, -14], [0.3, 37.5, 2.8, -8], [3.8, 37.2, 2.6, 16]]) m.box(h, [0, y, z], [1.1, l, 3], S, { rot: [r, 0, 0] }).box(h, [0, y - l / 2 - 0.2, z], [0.7, 0.5, 2.6], rim(), { rot: [r, 0, 0] });
    }

    m.piece = 'chestplate';
    const z = -3 - off;
    m.box(c, [0, 18.4, 0], t3 ? [8.96, 11, 5.4 + off] : [8.5, 9, 5.2], light);
    br(c, [0, 18.8, z], [8.8, 9.8, 1.3], { cuts: [0], slope: 0.7, pull: t5 ? 0.9 : 0.35, gap: t5 ? 1.9 : gap });
    br(c, [0, 18.8, -z], [8.6, 10, 1.1], { cuts: t2 ? [0.6] : [], slope: -0.45, gap: t5 ? 1.9 : gap });
    m.box(c, [0.2, 22, z - 0.85], [5.4, 2, 0.7], S, T);
    if (t3) m.box(c, [0, 24, -3.7], [7.4, 1.3, 1.1], S).box(c, [0, 24.3, 3.7], [8, 1.6, 1], S);
    for (const { u, f, s, w, A, O } of sides) {
        // Shoulders as broad as in steel, but nothing joins the sheets.
        const k = [0.5, 0.75, 1, 1.3, 1.6][form - 1];
        m.box(u, [A(0.8 + k * 0.5), 24.2 + off * 1.6, 0], [w + 1.6 + k, 2.4, 6 + k], t5 ? S : R, { ...T, rot: [0, 0, -9 * s] });
        m.box(u, [A(0.5 + k * 0.4), 25.6 + off * 1.8, 0], [w + k * 0.4, 0.9, 4.8 + k], S, { rot: [0, 0, -9 * s] });
        m.box(u, [A(0.4), t3 ? 22.4 : 22.6, 0], [w + 0.9, t5 ? 4.6 : t3 ? 3.4 : t2 ? 2 : 1.2, 5.1], light);
        // From Epic on a broken rim stands over each shoulder, higher at Legendary.
        if (t4) m.box(u, [O(1.3), t5 ? 28 : 27.4, 0.4], [1, t5 ? 4.2 : 3, 4.8], S, { rot: [0, 0, -22 * s] }).box(u, [O(1), 25.8, 0.4], [0.8, 0.5, 4.2], rim(), { rot: [0, 0, -22 * s] });
        for (let i = 0; i < (t2 ? 2 : 1); i++) m.box(u, [A(0.8 + k * 0.7 + i * 0.2), 21.5 - off * 0.8 - i * (1.5 + gap * 0.6), 0], [w + 1.3 + k * 0.6 - i * 0.3, 1.6, 5.8 + k * 0.8 - i * 0.4], S, { ...T, rot: [0, 0, (5 + off * 6) * s] });
        // From Uncommon on the elbow stands off the arm, with light behind it.
        if (t2) m.box(f, [O(1.7 + off * 0.5), 17.9, 0.3], [1.1, 3.4, 4], S, { ...T, rot: [0, 0, -14 * s] }).box(f, [O(0.9), 17.7, 0.3], [0.8, 2.2, 2.8], light);
        // The forearm: a tube that burst.
        if (t3) {
            m.box(f, [A(0), 15.4, 0], [w + 0.9, 4.8, 4.9], light, { soft: 1 });
            br(f, [O(0.6 + off * 0.5), 15.2, 0], [5.6, 4.6, 0.9], { axis: 1, cuts: [0], slope: 0.45, step: 1.9 });
            for (const q of [-1, 1]) br(f, [A(0), 15.2, (2.7 + off * 0.5) * q], [w + 0.6, 4.6, 0.8], { cuts: [0], slope: 0.4 * q * s, step: 1.6 });
            m.box(f, [A(0.1), 13 - off * 0.2, 0], [w + 1.9, 1, 5.9], S);
        } else m.box(f, [A(0.1), 14.9, 0], [w + 1.2, 2.8, 5.2], S, T).box(f, [A(0), 16.6, 0], [w + 0.8, 0.6, 4.8], rim());
    }

    m.piece = 'leggings';
    m.box(c, [0, 12.8, -2.8], [2, 1.8, 0.7], t3 ? light : S);
    if (t3) m.box(c, [0, 13.1, 0], [9.6, 1, 5.8], S);
    for (const { t, s, L } of sides) {
        m.box(t, [L(0.35), 11, -2.9 - off * 0.6], [3.9, 2.2, 0.9], S, { ...T, rot: [-5, 0, 0] });
        m.box(t, [L(2.7 + off * 0.6), 10.8, 0], [0.9, 2.5, 4.8], S, { ...T, rot: [0, 0, 9 * s] });
        if (t3) {
            m.box(t, [L(0.3), 9.2, 0], [5.06, 3.6, 5.1], light, { soft: 1 });
            m.box(t, [L(0.5), 8.7 - off, -3.1 - off * 0.6], [4.1, 1.8, 0.9], S, { ...T, rot: [-6, 0, 4 * s] });
            m.box(t, [L(3 + off * 0.8), 8.4 - off * 0.6, 0], [0.9, 2, 5.1], S, { ...T, rot: [0, 0, 13 * s] });
            m.box(t, [L(0.4), 10.7, 2.8 + off * 0.4], [4.2, 2.8, 0.8], S).box(t, [L(0.5), 7.9 - off * 0.4, 2.8 + off * 0.4], [4.2, 1.6, 0.8], S, { rot: [0, 0, 4 * s] });
        } else m.box(t, [L(0.2), 9.5, -2.55], [3.5, 0.7, 0.5], rim());
    }
    // Epic: sheets as long as the thigh hang beside the hips and touch nothing.
    if (t4) for (const { t, s, L } of sides) m.box(t, [L(4.3), 9.4, 0], [0.9, 5, 4.6], S, { ...T, rot: [0, 0, 16 * s] }).box(t, [L(3.7), 9.6, 0], [0.5, 3, 3], light, { rot: [0, 0, 16 * s] });
    m.piece = 'boots';
    for (const { b, s, L } of sides) {
        if (t3) {
            m.box(b, [L(0.2), 3.6, 0], [5.1, 4.4, 5.1], light, { soft: 1 });
            for (const q of [-1, 1]) br(b, [L(0.2), 3.6, (2.8 + off * 0.4) * q], [4.9, 4, 0.9], { cuts: [-0.2], slope: 0.4 * s, step: 1.7, gap: gap * 0.8 });
            br(b, [L(2.9 + off * 0.4), 3.6, 0], [5, 4, 0.8], { axis: 1, cuts: [0], slope: -0.35, step: 1.7, gap: gap * 0.8 });
        } else m.box(b, [L(0.1), 3.3, -2.5], [3.8, 3.4, 0.7], light), br(b, [L(0.1), 3.4, -2.75], [4, 3.8, 0.9], { slope: 0.5 * s, step: 1.4 });
        m.box(b, [L(0.1), 5.9 + off * 0.5, -3.2 - off * 0.6], [3.6, 2.3, 1.2], S, T);
        if (t3) m.box(b, [L(3 + off * 0.5), 6 + off * 0.4, -0.4], [0.7, 2.6, 3], S, { rot: [0, 0, -8 * s] });
        m.box(b, [L(0.12), 1, -2.6], [5.3, 1.8, 2], S);
        if (t3) m.box(b, [L(0.12), 0.8, -4.2 - off * 0.3], [4.4, 1.4, 1], S).box(b, [L(0.12), 0.8, -3.6], [3.8, 1, 0.8], rim());
    }
    return m.pack();
}
