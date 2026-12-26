// Wrap: light. Outline: narrow shoulders, a wound head, and loose ends that trail behind head, elbows and hips.
import { cloth, dark, start, steel, strap, strip, wind } from './plain.mjs';
import { sh } from './suit.mjs';

const CLOTH = { 1: [128, 110, 90], 3: [98, 100, 112], 5: [82, 80, 92] };

/** Common is wound in cloth alone. At Rare thin steel is wound in with it, at Legendary it has wound itself round the face. */
export function metal(form, slim) {
    const { m, sides, t3, t5 } = start('wrap_metal', form, slim);
    const base = CLOTH[form] ?? CLOTH[3], W = strip(base), W2 = strip(sh(base, 0.78)), A2 = strip(strap(form)), S = steel(), h = 'head', c = 'body', T = { trim: 1 };
    const turn = (i) => (i % 2 ? W2 : W);
    const tail = (bn, pts, w, mat) => m.path(bn, pts.map((p) => [...p, [w, 0.5]]), mat);
    m.piece = 'helmet';
    m.box(h, [0, 28.4, 4.3], [9, 8.4, 0.9], W2);
    for (const s of [1, -1]) m.box(h, [4.4 * s, 28.4, 0], [0.9, 8.4, 9], W2);
    // Wound round the brow, each turn over the last.
    m.box(h, [0, 31.4, 0], [9.6, 1.8, 9.7], W, { ...T, rot: [0, 0, 5] }).box(h, [0, 32.8, 0.2], [9.2, 1.7, 9.4], W2, { rot: [3, 0, -7] });
    m.box(h, [0, 33.8, 0.5], [7.4, 1.4, 7.6], W, { rot: [0, 0, 4] });
    if (t3) m.box(h, [0, 34.8, 1], [5.4, 1.2, 5.6], W2, { rot: [-6, 0, -5] });
    // A knot behind, and what is left of the cloth.
    m.box(h, [-1.6, 31, 5.4], [2.4, 2.4, 1.5], W, { rot: [0, 0, 20] });
    tail(h, t5 ? [[-1.6, 30.6, 5.9], [-2.6, 27.4, 7.6], [-3, 24, 8.8], [-4, 20.4, 10.4], [-3.6, 17.4, 11.4]] : t3 ? [[-1.6, 30.4, 5.9], [-2.4, 27.4, 7.4], [-2.8, 24, 8.2], [-3.6, 21.4, 9.4]] : [[-1.6, 30.4, 5.9], [-3, 27.6, 7], [-4.2, 24.6, 7.8], [-4.6, 22.4, 8.2]], 1.9, W);
    tail(h, t5 ? [[-1, 30.4, 5.9], [0.2, 27, 7.2], [0.4, 23.6, 8], [1.4, 20.6, 9]] : [[-1, 30.4, 5.9], [0, 28, 6.8], [0, t3 ? 24.4 : 26, 7.4]], 1.5, A2);
    // Below the brow and over the ears; the eyes lie at 27 to 28.
    m.box(h, [0, 29.9, -4.6], [9, 1.7, 0.7], W2);
    if (t3) {
        // Over mouth and nose as well.
        wind(m, h, [0, 0], t5 ? 27.4 : 27, 23.8, t5 ? 3 : 2, [9.5, 9.5], turn, { tilt: 3, ...T });
        m.box(h, [0, 31.4, -4.95], [5.4, 1.3, 0.5], S, { ...T, rot: [0, 0, 5] });
    }
    if (t5) {
        // Between two turns it is only dark. Steel has wound itself round.
        m.box(h, [0, 28, -4.25], [8.2, 2.6, 0.5], dark());
        m.box(h, [0, 31.6, 0], [10.1, 0.9, 10.1], S, { rot: [-4, 0, 9] }).box(h, [0, 25.8, 0], [10, 0.9, 10], S, { rot: [4, 0, -10] });
    } else if (!t3) m.box(h, [0, 24.5, 0], [9.2, 1.4, 9.2], W, { rot: [4, 0, 0] });

    m.piece = 'chestplate';
    // Round the chest, over one shoulder and under the other arm.
    wind(m, c, [0, 0], 18.4, 13.2, t3 ? 4 : 3, [9, 5], turn, { tilt: 5 });
    for (const z of [-2.75, 2.75]) {
        m.bar(c, [-3.6, 23.6, z], [3.6, 16.6, z], [2.5, 0.6], W, T);
        m.bar(c, [3.4, 23.4, z * 1.08], [-3.4, 17.6, z * 1.08], [2, 0.6], t3 ? A2 : W2);
        if (t3) m.bar(c, [-3.9, 21, z * 1.14], [3.4, 14.4, z * 1.14], [0.9, 0.5], S);
    }
    if (t3) {
        // A shawl that lies round the neck and falls to a point.
        m.box(c, [0, 24, 0], [t5 ? 9.8 : 8.4, 2, t5 ? 9 : 6.6], W, { rot: [5, 0, 3] });
        if (t5) m.box(c, [0.2, 24.2, 0.3], [10.8, 1.5, 10.4], W2, { rot: [7, 0, -5] });
        m.box(c, [-0.4, 22.4, -3.5], [7.4, 1.9, 0.8], W2, T).box(c, [-0.8, 20.8, -3.6], [5.2, 1.7, 0.7], W, T).box(c, [-1.2, 19.4, -3.6], [2.8, 1.5, 0.6], W2);
        m.box(c, [0, 21.6, 3.5], [7.6, 3.4, 0.7], W2);
        if (t5) m.box(c, [-1.4, 18.2, -3.6], [1.2, 1.4, 0.5], S);
    } else m.box(c, [0, 24, 0], [7.6, 1.5, 5.8], W, { rot: [4, 0, -3] });
    for (const { u, f, s, w, A, O } of sides) {
        const bare = s < 0;
        // One shoulder lies under the shawl, the other is only wound. Both slope.
        wind(m, u, [A(0), 0], 23.4, 19, 3, [w + 0.9, 5], turn, { tilt: 9, s, ...T });
        m.box(u, [A(-0.2), 23.9, 0], [w + 0.4, 1.3, 4.9], W2, { rot: [0, 0, -18 * s] });
        if (t3 && bare) {
            // The shawl falls over this arm, ragged, wider the lower it hangs.
            m.box(u, [A(0.1), 23.5, 0], [w + 1.2, 2.2, 5.8], W, { ...T, rot: [0, 0, -17 * s] }).box(u, [A(0.6), 21.4, 0], [w + 1.7, 2.8, 6.2], W2, { ...T, rot: [0, 0, 4 * s] });
            m.box(u, [A(1), t5 ? 18.3 : 19, 0], [w + 2.2, t5 ? 5 : 3.4, 6.7], cloth(base, 0.5), { rot: [0, 0, 7 * s] });
            if (t5) m.box(u, [A(1.1), 20.6, 0], [w + 2.3, 0.7, 6.8], S, { rot: [0, 0, 11 * s] });
        }
        wind(m, f, [A(0), 0], 17.4, 13, t3 ? 4 : 3, [w + 0.95, 4.95], turn, { tilt: 8, s, ...T });
        if (t3) m.box(f, [O(0.55), 15.2, 0], [0.6, 4, 1.8], S, T);
        if (t5) for (const y of [16.6, 14]) m.box(f, [A(0), y, 0], [w + 1.5, 0.7, 5.5], S, { rot: [0, 0, -12 * s] });
        if (t5 && !bare) for (const y of [23, 20.4]) m.box(u, [A(0), y, 0], [w + 1.5, 0.8, 5.5], S, { rot: [0, 0, -14 * s] });
        // Loose ends at the elbow.
        const l = t5 ? 1.9 : t3 ? 1.4 : 1;
        tail(f, [[O(0.2), 17, 2.2], [O(0.4 + l), 15.4, 3 + l], [O(0.6 + l * 1.7), 13.6 - l, 3.4 + l * 1.6], [O(0.5 + l * 2), 11.6 - l * 1.3, 3.6 + l * 1.7]], 1.5, bare ? W : A2);
    }

    m.piece = 'leggings';
    m.box(c, [0, 13.6, 0], [9.3, 1.5, 5.4], W, { rot: [0, 0, 4] }).box(c, [0, 12.6, 0], [9.2, 1.3, 5.3], t3 ? A2 : W2, { rot: [0, 0, -4] });
    m.box(c, [2.6, 13, -3], [2, 2, 1], W, { rot: [0, 0, 20] });
    // The ends of the sash fall over one leg; the longer cloth hangs behind.
    const F = t5 ? 8.6 : t3 ? 7 : 4.6;
    m.box('skirt_front', [2.8, 13 - F / 2, -3.1], [2.1, F, 0.5], cloth(base, 0.25), { rot: [2, 0, 3] }).box('skirt_front', [1.2, 13 - F * 0.36, -2.95], [1.7, F * 0.72, 0.5], cloth(strap(form), 0.25), { rot: [2, 0, -2] });
    m.back = 1;
    for (const [x, k, w, mat] of t5 ? [[-4, 1.2, 3.4, base], [-0.4, 0.92, 3.4, strap(5)], [3.6, 1.1, 3.4, sh(base, 0.8)]] : t3 ? [[-3.2, 1.2, 3.4, base], [2.6, 1, 4, sh(base, 0.8)]] : [[-3, 1.2, 2.6, base], [2.6, 0.9, 2.6, sh(base, 0.8)]]) m.box('skirt_back', [x, 13 - (F * k) / 2, 3 + (x > 0 ? 0.25 : 0)], [w, F * k, 0.5], cloth(mat, 0.4), { rot: [-7, 0, x * 3], pivot: [x, 13, 3] });
    m.back = 0;
    for (const { t, s, L } of sides) {
        // Wide trousers, tied above the knee.
        m.box(t, [L(0.3), 9.6, 0], [5.2, 4.4, 5.3], cloth(sh(base, 0.72)), { soft: 1 });
        m.box(t, [L(0.3), 7.3, 0], [5, 1, 5.1], W, { rot: [0, 0, 5 * s] });
        if (t3) m.box(t, [L(2.95), 9.8, 0], [0.6, 3.4, 2.2], S, T);
        if (t5) m.box(t, [L(0.3), 9.4, 0], [5.6, 0.8, 5.8], S, { rot: [0, 0, 13 * s] });
    }

    m.piece = 'boots';
    for (const { b, s, L } of sides) {
        wind(m, b, [L(0.2), 0], 5.4, 1.4, t3 ? 4 : 3, [5, 5], turn, { tilt: 6, s, ...T });
        m.box(b, [L(0.12), 1.1, -1.4], [5.3, 1, 3.6], W, { rot: [0, 0, 5 * s] });
        if (t3) m.box(b, [L(0.1), 3.6, -2.75], [1.8, 3.8, 0.6], S, T);
        if (t5) m.box(b, [L(0.2), 3.4, 0], [5.6, 0.7, 5.6], S, { rot: [0, 0, -12 * s] });
        if (t3) tail(b, [[L(1.8), 5, 2.4], [L(2.2), 3.6, 3.8], [L(2.4), 2 - (t5 ? 0.6 : 0), t5 ? 5.2 : 4.6]], 1.1, W);
    }
    return m.pack();
}
