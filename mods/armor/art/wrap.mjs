// Wrap: light. Outline: narrow shoulders, a wound head, and loose ends that trail behind head, elbows and hips.
// Common is cloth alone. From Uncommon on the mouth is covered, from Rare on a shawl lies over one shoulder, Epic hangs
// longer, and at Legendary only a dark slit is left of the face.
import { cloth, dark, light, old, rim, sinew, slab, start, steel, strap, strip, wind } from './plain.mjs';
import { sh } from './suit.mjs';

const CLOTH = {
    metal: [[112, 106, 102], [106, 102, 102], [98, 100, 112], [90, 89, 101], [82, 80, 92]],
    // Old linen, bleached with the bones.
    bone: [[168, 148, 114], [162, 146, 118], [156, 144, 120], [150, 137, 116], [166, 154, 130]],
    arcane: [[106, 98, 108], [96, 94, 114], [80, 82, 108], [72, 74, 102], [64, 66, 96]],
};

const wound = (material) => (form, slim) => {
    const { m, sides, t2, t3, t4, t5 } = start('wrap_' + material, form, slim), metal = material === 'metal', bone = material === 'bone', arcane = material === 'arcane';
    const base = CLOTH[material][form - 1], W = strip(base), W2 = strip(sh(base, bone ? 0.68 : 0.78)), A2 = strip(strap(form)), S = metal ? steel() : bone ? slab() : old();
    // What is wound in between the cloth: thin steel, cords of sinew, or a line of light.
    const band = metal ? S : bone ? sinew : rim(), thin = metal ? 0.8 : 0.5, h = 'head', c = 'body', T = { trim: 1 };
    // In arcane the turns don't touch any more, and light stands between them.
    const over = arcane ? -[0.12, 0.2, 0.28, 0.34, 0.42][form - 1] : 0.35, turn = (i) => (i % 2 ? W2 : W);
    const tail = (bn, pts, w, mat) => {
        m.path(bn, pts.map((p) => [...p, [w, 0.5]]), mat);
        // The ends of arcane cloth are about to turn to light.
        if (arcane && t2) m.box(bn, pts.at(-1), [w + 0.1, 0.8, 0.6], rim());
    };
    m.piece = 'helmet';
    m.box(h, [0, 28.4, 4.3], [9, 8.4, 0.9], W2);
    for (const s of [1, -1]) m.box(h, [4.4 * s, 28.4, 0], [0.9, 8.4, 9], W2);
    // Wound round the brow, each turn over the last.
    m.box(h, [0, 31.4, 0], [9.6, 1.8, 9.7], W, { ...T, rot: [0, 0, 5] }).box(h, [0, 32.8, 0.2], [9.2, 1.7, 9.4], W2, { rot: [3, 0, -7] });
    m.box(h, [0, 33.8, 0.5], [7.4, 1.4, 7.6], W, { rot: [0, 0, 4] });
    if (t3) m.box(h, [0, 34.8, 1], [5.4, 1.2, 5.6], W2, { rot: [-6, 0, -5] });
    // A knot behind, and what is left of the cloth.
    m.box(h, [-1.6, 31, 5.4], [2.4, 2.4, 1.5], W, { rot: [0, 0, 20] });
    tail(h, [[-1.6, 30.4, 5.9], ...[
        [[-3, 27.6, 7], [-4.2, 24.6, 7.8], [-4.6, 22.4, 8.2]],
        [[-2.8, 27.6, 7.2], [-3.8, 24.4, 8], [-4.4, 21.8, 8.8]],
        [[-2.4, 27.4, 7.4], [-2.8, 24, 8.2], [-3.6, 21.4, 9.4]],
        [[-2.5, 27.4, 7.5], [-3, 24, 8.5], [-3.8, 20.8, 9.9]],
        [[-2.6, 27.4, 7.6], [-3, 24, 8.8], [-4, 20.4, 10.4], [-3.6, 17.4, 11.4]],
    ][form - 1]], 1.9, W);
    tail(h, t4 ? [[-1, 30.4, 5.9], [0.2, 27, 7.2], [0.4, 23.6, 8], ...(t5 ? [[1.4, 20.6, 9]] : [])] : [[-1, 30.4, 5.9], [0, 28, 6.8], [0, t3 ? 24.4 : 26, 7.4]], 1.5, A2);
    // Below the brow and over the ears; the eyes lie at 27 to 28.
    m.box(h, [0, 29.9, -4.6], [9, 1.7, 0.7], W2);
    if (t2) {
        // Over mouth and nose as well.
        wind(m, h, [0, 0], t5 ? 27.4 : t3 ? 27 : 26.4, 23.8, t5 ? 3 : 2, [9.5, 9.5], turn, { tilt: 3, ...T });
    } else m.box(h, [0, 24.5, 0], [9.2, 1.4, 9.2], W, { rot: [4, 0, 0] });
    // From the start each says what it is of: strips of dull iron on brow and forearms, or a needle and toggles.
    if (metal && !t3) for (const x of [-2.7, 0, 2.7]) m.box(h, [x, 31.4 - x * 0.09, -4.95], [2.3, 1.2, 0.5], old(), { ...T, rot: [0, 0, 5] });
    if (bone && !t2) m.box(h, [-0.4, 31, 6.1], [0.6, 8, 0.5], S, { rot: [0, 0, 62] });
    if (t3 || (bone && t2)) m.box(h, [0, 31.4, -4.95], [bone ? 6.4 : 5.4, 1.3, 0.5], S, { ...T, rot: [0, 0, 5] });
    if (arcane) m.box(h, [0, 32.1, 0.1], [9.5, 0.5, 9.7], rim(), { rot: [0, 0, 1] });
    if (t4) m.box(h, [0, 31.6, 0], [10.1, thin + 0.1, 10.1], band, { rot: [-4, 0, 9] });
    if (t5) {
        // Between two turns it is only dark.
        m.box(h, [0, 28, -4.25], [8.2, 2.6, 0.5], arcane ? light : dark());
        m.box(h, [0, 25.8, 0], [10, thin + 0.1, 10], band, { rot: [4, 0, -10] });
    }
    // Long pins of bone hold the knot, crossed like hairpins: a knuckle at one end, a point at the other.
    if (bone && t2) for (const [y, z, a, l] of [[31.4, 5.5, 62, 13], [31.2, 6.2, -56, 13], [31.6, 4.9, 84, 13.6]].slice(0, [1, 2, 2, 3][form - 2])) {
        const o = { rot: [0, 0, a], pivot: [-0.6, y, z] };
        m.box(h, [-0.6, y, z], [0.7, l, 0.6], S, o).box(h, [-0.6, y + l / 2, z], [1.4, 1.2, 1], S, o);
    }

    m.piece = 'chestplate';
    if (arcane) m.box(c, [0, 18.4, 0], [8.8, 10.6, 4.85], light);
    // Round the chest, over one shoulder and under the other arm.
    wind(m, c, [0, 0], arcane ? 23.8 : 18.4, 13.2, arcane ? 6 : t3 ? 4 : 3, [9, 5], turn, { tilt: arcane ? 3 : 5, over });
    for (const z of [-2.75, 2.75]) {
        m.bar(c, [-3.6, 23.6, z], [3.6, 16.6, z], [2.5, 0.6], W, T);
        m.bar(c, [3.4, 23.4, z * 1.08], [-3.4, 17.6, z * 1.08], [2, 0.6], t3 ? A2 : W2);
        if (t3) m.bar(c, [-3.9, 21, z * 1.14], [3.4, 14.4, z * 1.14], [arcane ? 0.5 : 0.9, 0.5], bone ? sinew : band);
    }
    if (!t3 && metal) for (const [x, y] of [[-2.7, 22.6], [2.7, 22.6], [-2.4, 17.6], [2.4, 17.6]]) m.box(c, [x, y, -3.25], [1, 1, 0.5], old());
    if (!t2 && bone) m.box(c, [0, 20.4, -3.5], [3, 0.9, 0.8], S, { rot: [0, 0, -18] }).box(c, [2.6, 14.8, -3.2], [0.8, 2.4, 0.7], S);
    // A string of finger bones across the breast.
    if (bone && t2) for (let i = 0; i < 5; i++) m.box(c, [-2.8 + i * 1.4, 19.2 - Math.sin((i + 0.5) * 0.63) * 1.4, -3.55], [0.8, t4 ? 2.4 : 1.8, 0.6], S);
    if (t3) {
        // A shawl that lies round the neck and falls to a point.
        m.box(c, [0, 24, 0], [[8.4, 9, 9.8][form - 3], 2, [6.6, 7.6, 9][form - 3]], W, { rot: [5, 0, 3] });
        if (t5) m.box(c, [0.2, 24.2, 0.3], [10.8, 1.5, 10.4], W2, { rot: [7, 0, -5] });
        m.box(c, [-0.4, 22.4, -3.5], [7.4, 1.9, 0.8], W2, T).box(c, [-0.8, 20.8, -3.6], [5.2, 1.7, 0.7], W, T);
        if (!bone) m.box(c, [-1.2, 19.4, -3.6], [2.8, 1.5, 0.6], W2);
        m.box(c, [0, 21.6, 3.5], [7.6, 3.4, 0.7], W2);
        if (t5 && !bone) m.box(c, [-1.4, 18.2, -3.6], [1.2, 1.4, 0.5], S);
    } else if (t2) {
        // A thick cowl lies in rolls round the neck, as wide as the head.
        m.box(c, [0, 24.6, 0.2], [13.6, 2.7, 10.8], W, { rot: [4, 0, -2] }).box(c, [0.3, 22.5, -0.1], [11, 1.9, 8.4], W2, { ...T, rot: [5, 0, 5] });
    } else m.box(c, [0, 24, 0], [7.6, 1.5, 5.8], W, { rot: [4, 0, -3] });
    for (const { u, f, s, w, A, O } of sides) {
        const covered = s < 0;
        // One shoulder lies under the shawl, the other is only wound. Both slope.
        wind(m, u, [A(0), 0], 23.4, 19, 3, [w + 0.9, 5], turn, { tilt: 9, s, ...T });
        m.box(u, [A(-0.2), 23.9, 0], [w + 0.4, 1.3, 4.9], W2, { rot: [0, 0, -18 * s] });
        if (t3 && covered) {
            // The shawl falls over this arm, ragged, wider the lower it hangs.
            const l = [3.4, 4.2, 5][form - 3];
            m.box(u, [A(0.1), 23.5, 0], [w + 1.2, 2.2, 5.8], W, { ...T, rot: [0, 0, -17 * s] }).box(u, [A(0.6), 21.4, 0], [w + 1.7, 2.8, 6.2], W2, { ...T, rot: [0, 0, 4 * s] });
            m.box(u, [A(1), 20.7 - l / 2, 0], [w + 2.2, l, 6.7], cloth(base, 0.5), { rot: [0, 0, 7 * s] });
            if (t5) m.box(u, [A(1.1), 20.6, 0], [w + 2.3, thin, 6.8], band, { rot: [0, 0, 11 * s] });
        }
        if (arcane && t2) m.box(f, [A(0), 15.2, 0], [w + 0.72, 4.5, 4.72], light, { soft: 1 });
        wind(m, f, [A(0), 0], 17.4, 13, t3 ? 4 : 3, [w + 0.95, 4.95], turn, { tilt: 8, s, ...T, over: t2 ? over : 0.35 });
        if (bone && t2) for (const z of [-0.9, 0.9]) m.box(f, [O(0.55), 15.2, z], [0.8, 4.4, 0.9], S, T).box(f, [O(0.6), 17.3, z], [1, 0.8, 1.2], S);
        else if (t3) m.box(f, [O(0.55), 15.2, 0], [0.6, 4, 1.8], S, T);
        if (t4 && !arcane) for (const y of [16.6, 14]) m.box(f, [A(0), y, 0], [w + 1.5, thin - 0.1, 5.5], band, { rot: [0, 0, -12 * s] });
        if (t5 && !covered) for (const y of [23, 20.4]) m.box(u, [A(0), y, 0], [w + 1.5, thin, 5.5], band, { rot: [0, 0, -14 * s] });
        if (metal && !t3) for (const y of [16.3, 14.1]) m.box(f, [O(0.55), y, 0], [0.6, 1.1, 3.4], old(), T);
        // Loose ends at the elbow.
        const l = [1, 1.2, 1.4, 1.7, 1.9][form - 1];
        tail(f, [[O(0.2), 17, 2.2], [O(0.4 + l), 15.4, 3 + l], [O(0.6 + l * 1.7), 13.6 - l, 3.4 + l * 1.6], [O(0.5 + l * 2), 11.6 - l * 1.3, 3.6 + l * 1.7]], 1.5, covered ? W : A2);
    }

    m.piece = 'leggings';
    m.box(c, [0, 13.6, 0], [9.3, 1.5, 5.4], W, { rot: [0, 0, 4] }).box(c, [0, 12.6, 0], [9.2, 1.3, 5.3], t3 ? A2 : W2, { rot: [0, 0, -4] });
    m.box(c, [2.6, 13, -3], [2, 2, 1], W, { rot: [0, 0, 20] });
    if (bone && t3) for (const x of t5 ? [-3.4, -2.2, -1] : [-3, -1.6]) m.box(c, [x, 11.8, -3.2], [0.8, 2.6, 0.7], S);
    // The ends of the sash fall over one leg; the longer cloth hangs behind.
    const F = [4.6, 5.8, 7, 7.8, 8.6][form - 1];
    m.box('skirt_front', [2.8, 13 - F / 2, -3.1], [2.1, F, 0.5], cloth(base, 0.25), { rot: [2, 0, 3] }).box('skirt_front', [1.2, 13 - F * 0.36, -2.95], [1.7, F * 0.72, 0.5], cloth(strap(form), 0.25), { rot: [2, 0, -2] });
    m.back = 1;
    const low = sh(base, 0.8);
    for (const [x, k, w, mat] of [
        [[-3, 1.2, 2.6, base], [2.6, 0.9, 2.6, low]],
        [[-3.2, 1.2, 3, base], [2.6, 0.95, 3, low]],
        [[-3.2, 1.2, 3.4, base], [2.6, 1, 4, low]],
        [[-3.8, 1.2, 3.4, base], [-0.2, 0.8, 3.2, strap(4)], [3.4, 1.05, 3.4, low]],
        [[-4, 1.2, 3.4, base], [-0.4, 0.92, 3.4, strap(5)], [3.6, 1.1, 3.4, low]],
    ][form - 1]) m.box('skirt_back', [x, 13 - (F * k) / 2, 3 + (x > 0 ? 0.25 : 0)], [w, F * k, 0.5], cloth(mat, 0.4), { rot: [-7, 0, x * 3], pivot: [x, 13, 3] });
    m.back = 0;
    for (const { t, s, L } of sides) {
        // Wide trousers, tied above the knee.
        m.box(t, [L(0.3), 9.6, 0], [5.2, 4.4, 5.3], cloth(sh(base, bone ? 0.6 : 0.72)), { soft: 1, ...T });
        m.box(t, [L(0.3), 7.3, 0], [5, 1, 5.1], W, { ...T, rot: [0, 0, 5 * s] });
        if (arcane) m.box(t, [L(0.3), 8.1, 0], [5.3, 0.4, 5.4], rim(), { rot: [0, 0, 5 * s] });
        if (t3) m.box(t, [L(2.95), 9.8, 0], [0.6, 3.4, bone ? 1.4 : 2.2], S, T);
        if (t4 && !arcane) m.box(t, [L(0.3), 9.4, 0], [5.6, thin, 5.8], band, { rot: [0, 0, 13 * s] });
    }

    // From Epic on long cloth hangs from both hips to the ankles, and spreads; at Legendary it is slit in two.
    if (t4) for (const { t, s, L } of sides) for (const [z, l, a] of t5 ? [[-1.4, 9.4, 13], [1.5, 10.2, 17]] : [[0, 9, 13]]) {
        m.box(t, [L(3.1), 12.6 - l / 2, z], [0.5, l, t5 ? 2.8 : 5], cloth(z < 0 ? low : base, 0.4), { rot: [0, 0, a * s], pivot: [L(3.1), 12.6, z] });
    }

    m.piece = 'boots';
    for (const { b, s, L } of sides) {
        if (arcane && t3) m.box(b, [L(0.2), 3.4, 0], [4.98, 3.9, 4.9], light, { soft: 1 });
        wind(m, b, [L(0.2), 0], 5.4, 1.4, t3 ? 4 : 3, [5.05, 5], turn, { tilt: 6, s, ...T, over: t3 ? over : 0.35 });
        m.box(b, [L(0.12), 1.1, -1.4], [5.3, 1, 3.6], W, { rot: [0, 0, 5 * s] });
        if (bone && t2) for (const x of [-0.8, 0.9]) m.box(b, [L(x), 3.6, -2.75], [0.9, 4, 0.8], S, T);
        else if (t3) m.box(b, [L(0.1), 3.6, -2.75], [1.8, 3.8, 0.6], S, T);
        if (t4 && !arcane) m.box(b, [L(0.2), 3.4, 0], [5.6, thin - 0.1, 5.6], band, { rot: [0, 0, -12 * s] });
        if (t2) tail(b, [[L(1.8), 5, 2.4], [L(2.2), 3.6, 3.8], [L(2.4), 2 - (t5 ? 0.6 : 0), t5 ? 5.2 : 4.6]], 1.1, W);
    }
    return m.pack();
};
export const metal = wound('metal'), bone = wound('bone'), arcane = wound('arcane');
