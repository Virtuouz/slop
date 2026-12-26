// Mail: medium. Outline: a pointed helmet, shoulders that slope away, a narrow waist and a coat that widens to the knee.
import { cloth, dim, gold, mail, start, steel, strap, strip } from './plain.mjs';

/** Common is a shirt and a hood of rings. Rare is a coat under a pointed helmet. At Legendary the rings hang before the face. */
export function metal(form, slim) {
    const { m, sides, t3, t5 } = start('mail_metal', form, slim);
    const hem = [160, 163, 175], M = mail(), H = mail({ hem }), P = mail({ hem, points: t3 ? 1 : 0 }), N = t3 ? mail({ k: 0.62 }) : M, S = steel(), E = S, D = dim();
    const h = 'head', c = 'body', T = { trim: 1 }, belt = strip(strap(form));
    m.piece = 'helmet';
    // The hood of rings, wider below, where it lies on the shoulders.
    m.box(h, [0, 28.6, 4.4], [9.2, 8.4, 0.9], M).box(h, [0, 24.6, 4.7], [9.6, 2.4, 1.1], H, { rot: [-10, 0, 0] });
    for (const s of [1, -1]) {
        m.box(h, [4.5 * s, 28.6, 0.1], [0.9, 8.4, 8.8], M).box(h, [4.8 * s, 24.7, 0.1], [1, 2.3, 9.2], H, { rot: [0, 0, 9 * s] });
        if (!t5) m.box(h, [3.6 * s, 27.9, -4.5], [1.7, 7.4, 0.8], M);
    }
    if (!t3) {
        // A small round cap over it.
        m.box(h, [0, 31.8, 0], [9.7, 1.2, 9.7], S, T).box(h, [0, 33, 0], [8.4, 1.4, 8.4], S, T).box(h, [0, 34.2, 0], [5.6, 1.1, 5.6], S);
        m.box(h, [0, 24.9, -4.6], [6, 1.6, 0.9], M);
    } else {
        // The helmet: steps that draw in to a point.
        m.box(h, [0, 31.7, 0], [10, 1.4, 10], t5 ? gold() : D, T);
        for (const [y, w, hh] of t5 ? [[33, 9.5, 1.6], [34.3, 7.4, 1.4], [35.5, 5.2, 1.3], [36.8, 3.6, 1.6], [38.2, 2.2, 1.6]] : [[33, 9.2, 1.6], [34.5, 7.2, 1.5], [35.8, 4.8, 1.3]]) m.box(h, [0, y, 0], [w, hh, w], S, T);
        if (t5) m.box(h, [0, 39.6, 0], [1.1, 1.8, 1.1], S);
        else m.box(h, [0, 36.8, 0], [1.8, 1, 1.8], D);
        if (!t5) m.box(h, [0, 29.2, -5.2], [1.1, 4.2, 0.8], S).box(h, [0, 25.3, -4.8], [7.6, 2.6, 0.9], M).box(h, [0, 23.7, -4.9], [6, 1.4, 0.8], H);
        else {
            // A curtain of rings without an opening. Nobody can tell where it looks.
            m.box(h, [0, 28, -4.9], [9.4, 6.6, 0.8], N).box(h, [0, 24.2, -5.2], [8, 2, 0.8], N, { rot: [6, 0, 0] }).box(h, [0, 22.7, -5.2], [4.6, 1.8, 0.7], mail({ k: 0.62, hem }));
        }
    }

    m.piece = 'chestplate';
    m.box(c, [0, 18.4, 0], [9.1, 11.4, 5.2], N, T);
    if (t3) {
        // A cape of rings over the coat, to the breast.
        m.box(c, [0, 22.2, 0], [9.8, 3.6, 6.2], H, T);
        for (const s of [1, -1]) m.box(c, [3.3 * s, 20, -3.4], [2.6, 2.6, 0.7], S, T).box(c, [3.3 * s, 20, -3.9], [1.2, 1.2, 0.5], D);
        if (t5) m.box(c, [0, 19.6, 0], [9.5, 3.4, 5.8], N);
    } else m.bar(c, [-3.8, 23.4, -2.8], [3.6, 14, -2.8], [1.5, 0.5], belt).bar(c, [-3.8, 23.4, 2.8], [3.6, 14, 2.8], [1.5, 0.5], belt).box(c, [-1, 19.7, -3.1], [1.9, 1.9, 0.4], S, { rot: [0, 0, 38] });
    m.box(c, [0, 14.6, 0], [9.4, 1.5, 5.5], belt).box(c, [t3 ? 0 : -1.6, 14.6, -2.9], [t3 ? 2.6 : 1.8, 2, 0.6], t5 ? gold() : S);
    for (const { u, f, s, w, A, O } of sides) {
        // Rings hang from the shoulder: it slopes, and the sleeve widens to the elbow.
        const k = t5 ? 0.9 : t3 ? 0.5 : 0;
        m.box(u, [A(0.2), 24, 0], [w + 0.8, 1.5, 5.2], M, { ...T, rot: [0, 0, -16 * s] });
        m.box(u, [A(0.2), 21.8, 0], [w + 1, 4, 5.1], N, T);
        if (t3) m.box(u, [A(0.5), 22.6, 0], [w + 1.6, 2.8, 5.8 + k * 0.4], H, { ...T, rot: [0, 0, -4 * s] });
        m.box(u, [A(0.3), 19.6, 0], [w + 1.5 + k, 2.4, 5.6 + k], t5 ? N : H, T);
        if (t5) {
            // Behind the forearm the sleeve hangs open.
            m.box(f, [A(0.2), 16.4, 0.3], [w + 1.7, 2.6, 5.8], H).box(f, [A(0.2), 14.2, 2.4], [w + 0.9, 4.4, 1.6], H, { rot: [14, 0, 0] }).box(f, [A(0.2), 11.6, 3.3], [w - 0.4, 2.4, 1.2], H, { rot: [14, 0, 0] });
        }
        if (t3) {
            m.box(f, [O(0.4), 14.9, 0], [0.8, 3.6, 3.8], E, T);
            for (const y of [16, 13.6]) m.box(f, [A(0), y, 0], [w + 1.1, 0.8, 5], belt);
        } else m.box(f, [A(0), 14.6, 0], [w + 1, 2.8, 5], belt);
    }

    m.piece = 'leggings';
    // The coat, split in front and behind for the legs. The sides go with the thighs.
    const L0 = t5 ? 10 : t3 ? 7.8 : 5.4, flare = t5 ? 2.6 : t3 ? 2 : 1;
    for (const [bn, z, a] of [['skirt_front', -2.7, -1], ['skirt_back', 2.7, 1]]) {
        if (a > 0) m.back = 1;
        for (const s of [1, -1]) {
            const o = { rot: [-a * (t3 ? 7 : 4), 0, 3 * s], pivot: [2 * s, 13, z] };
            m.box(bn, [2.4 * s, 13 - L0 * 0.25, z], [4.5, L0 * 0.5 + 0.3, 0.7], M, { ...o, ...T });
            m.box(bn, [(2.4 + flare * 0.25) * s, 13 - L0 * 0.75, z], [4.7 + flare * 0.5, L0 * 0.5, 0.8], P, { ...o, ...T });
        }
        if (t5) m.box(bn, [0, 9.4, z * 0.92], [3.4, 7, 0.4], cloth(strap(5), 0.1), { rot: [-a * 6, 0, 0], pivot: [0, 13, z] });
        m.back = 0;
    }
    for (const { t, s, L } of sides) {
        const l = Math.min(L0, 6.4);
        m.box(t, [L(1.3 + flare * 0.15), 12.4 - l / 4, 0], [3.3 + flare * 0.3, l / 2 + 0.2, 5.8], M, { ...T, rot: [0, 0, 5 * s] });
        m.box(t, [L(1.5 + flare * 0.5), 12.4 - l * 0.72, 0], [3.6 + flare, l * 0.5, 6.4 + flare * 0.7], P, { ...T, rot: [0, 0, 7 * s] });
    }
    if (t3) m.box(c, [0, 12.8, -2.9], [2.2, 1.8, 0.6], S);

    m.piece = 'boots';
    for (const { b, L } of sides) {
        m.box(b, [L(0.2), 3.6, 0], [5, t3 ? 4.4 : 3, 5], t3 ? N : belt);
        if (t3) {
            for (const x of [-1.5, 0.1, 1.7]) m.box(b, [L(x), 3.5, -2.7], [1.1, 4, 0.7], E, T);
            for (const y of [4.7, 2.4]) m.box(b, [L(0.2), y, 0], [5.2, 0.7, 5.3], belt);
            m.box(b, [L(0.12), 1, -2.4], [5.3, 1.8, 2.2], H);
            if (t5) m.box(b, [L(0.1), 5.9, -2.9], [3.2, 2.2, 1], S, T).box(b, [L(0.1), 5.9, -3.5], [1.4, 1.1, 0.5], D).box(b, [L(0.12), 0.8, -3.7], [3.8, 1.4, 1.2], S);
        } else m.box(b, [L(0.1), 1.2, -2.5], [5.2, 1, 1.8], S);
    }
    return m.pack();
}
