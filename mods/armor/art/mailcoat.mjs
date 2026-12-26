// Mail: medium. Outline: a pointed helmet, shoulders that slope away, a narrow waist and a coat that widens to the knee.
// Common is a shirt and a hood, Uncommon has a helmet, Rare a cape and a long coat, Epic covers the mouth and the
// forearms, and at Legendary a curtain hangs before the face, with a narrow gap for the eyes.
import { HUSK, beads, cloth, dark, dim, gold, light, mail, old, rim, sinew, slab, start, steel, strap, strip } from './plain.mjs';

/** What hangs, from light to dark, with and without a ragged edge, and what is hard. */
const KITS = {
    metal: () => ({ M: mail(), H: mail({ hem: 1 }), P: mail({ points: 1 }), N: mail({ k: 0.74 }), S: steel(), D: dim() }),
    // Strings of knucklebones, helmets of bone rings.
    bone: () => ({ M: beads(), H: beads({ loose: 1 }), P: beads({ loose: 2 }), N: beads({ k: 0.78 }), S: slab(), D: slab(1) }),
    // Rings of old steel that turn to light towards the hem.
    arcane: (form) => {
        const lit = [1, 2, 3, 4, 5][form - 1];
        return { M: mail({ of: HUSK }), H: mail({ of: HUSK, hem: 1 }), L: mail({ of: HUSK, lit: Math.min(lit, 3) }), P: mail({ of: HUSK, points: form > 2, lit }), N: mail({ of: HUSK, k: 0.76 }), S: old(), D: dim() };
    },
};

const coat = (material) => (form, slim) => {
    const { m, sides, t2, t3, t4, t5 } = start('mail_' + material, form, slim), metal = material === 'metal', bone = material === 'bone', arcane = material === 'arcane';
    const { M, H, P, N: under, S, D, L: E = H } = KITS[material](form), N = t3 ? under : M, h = 'head', c = 'body', T = { trim: 1 };
    const belt = strip(strap(form)), best = t5 && metal ? gold() : arcane && t3 ? light : S;
    m.piece = 'helmet';
    // The hood, wider below, where it lies on the shoulders.
    m.box(h, [0, 28.2, 4.4], [9.2, 7.8, 0.9], M).box(h, [0, 24.6, 4.7], [9.6, 2.4, 1.1], M, { rot: [-10, 0, 0] });
    for (const s of [1, -1]) {
        m.box(h, [4.5 * s, 28.2, 0.1], [0.9, 7.8, 8.8], M).box(h, [4.8 * s, 24.7, 0.1], [1, 2.3, 9.2], M, { rot: [0, 0, 9 * s] });
        if (!t5) m.box(h, [3.6 * s, 27.9, -4.5], [1.7, 7.4, 0.8], M);
    }
    helmet();
    if (t5) {
        // A curtain with a narrow gap for the eyes, and nothing behind it but the dark, or the light. The face stays hidden.
        m.box(h, [0, 28, -4.35], [8.4, 6.6, 0.5], arcane ? light : dark());
        m.box(h, [0, 29.95, -4.9], [9.4, 2.7, 0.8], N).box(h, [0, 25.8, -4.9], [9.4, 2.2, 0.8], N);
        for (const s of [1, -1]) m.box(h, [4.1 * s, 27.75, -4.9], [1.2, 1.7, 0.8], N);
        m.box(h, [0, 24.2, -5], [9.6, 2, 1.2], N, { rot: [6, 0, 0] }).box(h, [0, 22.7, -5.2], [4.6, 1.8, 0.7], P);
        // The nose guard of the helmet parts the gap. In bone it would make a skull of it.
        if (!bone) m.box(h, [0, 29, -5.4], [1, 4.4, 0.5], S);
    } else if (t3) m.box(h, [0, 25.3, -4.8], [7.6, 2.6, 0.9], t4 ? N : M).box(h, [0, 23.7, -4.9], [6, 1.4, 0.8], H);
    else m.box(h, [0, 24.9, -4.6], [6, 1.6, 0.9], M);

    function helmet() {
        if (!t2) {
            // A small round cap over it.
            m.box(h, [0, 31.8, 0], [10.1, 1.2, 10.1], S, T).box(h, [0, 33, 0], [8.4, 1.4, 8.4], S, T).box(h, [0, 34.2, 0], [5.6, 1.1, 5.6], S);
            return;
        }
        // Steps that draw in to a point, higher with every rarity. In bone they are rings, in arcane they come apart.
        const steps = [
            [[33, 9.2, 1.6], [34.4, 7, 1.4], [35.5, 4, 1]],
            [[33, 9.2, 1.6], [34.5, 7.2, 1.5], [35.8, 4.8, 1.3], [36.8, 1.8, 1]],
            [[33, 9.4, 1.6], [34.4, 7.3, 1.5], [35.7, 5, 1.4], [37, 3, 1.5], [38.2, 1.4, 1.2]],
            [[33, 9.5, 1.6], [34.3, 7.4, 1.4], [35.5, 5.2, 1.3], [36.8, 3.6, 1.6], [38.2, 2.2, 1.6], [39.6, 1.1, 1.8]],
        ][form - 2];
        m.box(h, [0, 31.7, 0], [10, 1.4, 10], t5 && metal ? gold() : bone ? S : D, T);
        steps.forEach(([y, w, hh], i) => {
            const lift = arcane ? i * [0, 0.15, 0.3, 0.45][form - 2] : 0, a = bone || (arcane && t3) ? (i % 2 ? 3 : -3) : 0;
            m.box(h, [0, y + lift, 0], [w, hh - (bone ? 0.35 : 0), w], bone && i % 2 ? D : S, { ...T, rot: [a, 0, a] });
            if (bone && i) m.box(h, [0, y - hh / 2, 0], [w - 0.6, 0.6, w - 0.6], sinew);
            if (arcane && t3 && i) m.box(h, [0, y + lift - hh / 2 - 0.1, 0], [w - 0.8, 0.6, w - 0.8], rim());
        });
        if (!t5) m.box(h, [0, 29.2, -5.2], [1.1, 4.2, 0.8], bone ? D : S);
    }

    m.piece = 'chestplate';
    m.box(c, [0, 18.4, 0], [9.1, 11.4, 5.2], N, T);
    if (t2) {
        // A cape over the coat, to the breast.
        m.box(c, [0, t3 ? 22.2 : 22.8, 0], [9.8, t3 ? 3.6 : 2.4, 6.2], E, T);
        if (t4) m.box(c, [0, 19.8, 0], [9.5, 3.2, 5.74], N);
    }
    if (t3) for (const s of [1, -1]) m.box(c, [3.3 * s, 20, -3.4], [2.6, 2.6, 0.7], S, T).box(c, [3.3 * s, 20, -3.9], [1.2, 1.2, 0.5], arcane ? light : D);
    else {
        for (const z of [-2.8, 2.8]) m.bar(c, [-3.8, 23.4, z], [3.6, 14, z], [1.5, 0.5], belt);
        m.box(c, [-1, 19.7, -3.1], [1.9, 1.9, 0.4], S, { rot: [0, 0, 38] });
    }
    m.box(c, [0, 14.6, 0], [9.4, 1.5, 5.5], belt).box(c, [t3 ? 0 : -1.6, 14.6, -2.9], [t3 ? 2.6 : 1.8, 2, 0.6], best);
    // Teeth of nobody in particular: long knuckles on the belt.
    if (bone && t3) for (const x of t4 ? [-3.8, -2.6, 2.6, 3.8] : [-3.2, 3.2]) m.box(c, [x, 13.4, -3], [0.8, 2.6, 0.7], S);
    for (const { u, f, s, w, A, O } of sides) {
        // It hangs from the shoulder: it slopes, and the sleeve widens to the elbow.
        const k = [0, 0.2, 0.5, 0.7, 0.9][form - 1];
        m.box(u, [A(0.2), 24, 0], [w + 0.8, 1.5, 5.2], M, { ...T, rot: [0, 0, -16 * s] });
        m.box(u, [A(0.2), 21.8, 0], [w + 1, 4, 5.1], N, T);
        if (t2) m.box(u, [A(0.5), t3 ? 22.6 : 23, 0], [w + 1.6, t3 ? 2.8 : 2, 5.8 + k * 0.4], H, { ...T, rot: [0, 0, -4 * s] });
        m.box(u, [A(0.3), 19.6, 0], [w + 1.5 + k, 2.4, 5.6 + k], t5 ? N : H, T);
        if (t4) m.box(f, [A(0.24), 16.4, 0.3], [w + 1.7, 2.6, 5.94], E);
        // Behind the forearm the sleeve hangs open.
        if (t5) m.box(f, [A(0.2), 14.2, 2.4], [w + 0.9, 4.4, 1.6], H, { rot: [14, 0, 0] }).box(f, [A(0.2), 11.6, 3.3], [w - 0.4, 2.4, 1.2], P, { rot: [14, 0, 0] });
        if (t2) {
            if (bone) for (const z of [-1.2, 0, 1.2]) m.box(f, [O(0.4), 14.9, z], [0.8, 3.8, 0.9], z ? S : D, T);
            else m.box(f, [O(0.4), 14.9, 0], [0.8, 3.6, 3.8], S, T);
            for (const y of [16, 13.6]) m.box(f, [A(0), y, 0], [w + 1.1, 0.8, 5], bone ? sinew : belt);
        } else m.box(f, [A(0), 14.6, 0], [w + 1, 2.8, 5], belt);
    }

    m.piece = 'leggings';
    // The coat, split in front and behind for the legs. The sides go with the thighs.
    const L0 = [5.4, 6.4, 7.8, 9, 10][form - 1], flare = [1, 1.5, 2, 2.3, 2.6][form - 1];
    for (const [bn, z, a] of [['skirt_front', -2.7, -1], ['skirt_back', 2.7, 1]]) {
        if (a > 0) m.back = 1;
        for (const s of [1, -1]) {
            const o = { rot: [-a * (t3 ? 7 : 4), 0, 3 * s], pivot: [2 * s, 13, z] };
            m.box(bn, [2.4 * s, 13 - L0 * 0.25, z], [4.5, L0 * 0.5 + 0.3, 0.7], M, { ...o, ...T });
            m.box(bn, [(2.4 + flare * 0.25) * s, 13 - L0 * 0.75, z], [4.7 + flare * 0.5, L0 * 0.5, 0.8], t3 ? P : E, { ...o, ...T });
        }
        if (t4) m.box(bn, [0, 9.4, z * 0.92], [3.4, 7, 0.4], cloth(strap(form), 0.1), { rot: [-a * 6, 0, 0], pivot: [0, 13, z] });
        m.back = 0;
    }
    // No loose strings of bone there: the leg would show between them.
    for (const { t, s, L } of sides) {
        const l = Math.min(L0, 6.4);
        m.box(t, [L(1.3 + flare * 0.15), 12.4 - l / 4, 0], [3.3 + flare * 0.3, l / 2 + 0.2, 5.8], M, { ...T, rot: [0, 0, 5 * s] });
        m.box(t, [L(1.5 + flare * 0.5), 12.4 - l * 0.72, 0], [3.6 + flare, l * 0.5, 6.4 + flare * 0.7], bone ? M : t3 ? P : E, { ...T, rot: [0, 0, 7 * s] });
    }
    if (t3) m.box(c, [0, 12.8, -2.9], [2.2, 1.8, 0.6], S);

    m.piece = 'boots';
    for (const { b, s, L } of sides) {
        m.box(b, [L(0.2), 3.6, 0], [5, t2 ? 4.4 : 3, 5], t2 ? N : belt, t2 ? {} : T);
        if (t2) {
            for (const x of t3 ? [-1.5, 0.1, 1.7] : [-0.9, 1.1]) m.box(b, [L(x), 3.5, -2.7], [1.1, 4, 0.7], S, T);
            for (const y of [4.7, 2.4]) m.box(b, [L(0.2), y, 0], [5.2, 0.7, 5.3], bone ? sinew : belt);
            m.box(b, [L(0.12), 1, -2.4], [5.3, 1.8, 2.2], S);
        } else m.box(b, [L(0.1), 1.2, -2.5], [5.2, 1, 1.8], S);
        if (t4) m.box(b, [L(0.1), 5.9, -2.9], [3.2, 2.2, 1], S, T).box(b, [L(0.1), 5.9, -3.5], [1.4, 1.1, 0.5], arcane ? light : D);
        if (t5) m.box(b, [L(0.12), 0.8, -3.7], [3.8, 1.4, 1.2], S);
    }
    return m.pack();
};
export const metal = coat('metal'), bone = coat('bone'), arcane = coat('arcane');
