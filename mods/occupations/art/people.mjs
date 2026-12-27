// The bodies: an illager in two variants, a piglin, and what the game's own shapes do in armor today (shapes only, in
// colors of our own). make(fit) draws one for the armor it wears.
import { wearer } from '../../armor/art/suit.mjs';
import { skeleton } from './figure.mjs';
import { bone, cloth, flat, GOLD, horn, leather, mark, metal, skin, split } from './paint.mjs';

const SIDES = [['r', 1], ['l', -1]];
const ASH = [162, 166, 154], TALLOW = [206, 188, 150], HIDE = [178, 114, 96];
const COAT = [62, 68, 82], TROUSERS = [58, 50, 50], BOOTS = [62, 46, 40];

/** The boxes of the player, dressed. Everything inside a vanilla or our own shell is painted on these, not laid over. */
function frame(m, { torso, upper, lower, hand, thigh, shin, boot, wrist = 4, thin = 0 }) {
    m.box('body', [0, 18, 0], [8, 12, 4], torso, { soft: 1 });
    for (const [n, s] of SIDES) {
        const w = 4 - thin;
        m.box('arm_' + n, [6 * s, 21, 0], [w, 6, w], upper, { soft: 1 }).box('forearm_' + n, [6 * s, 15, 0], [w, 6, w], split(lower, wrist, hand), { soft: 1 });
        m.box('leg_' + n, [2 * s, 9, 0], [w, 6, w], thigh, { soft: 1 }).box('shin_' + n, [2 * s, 3, 0], [w, 6, w], split(shin, 2, boot), { soft: 1 });
    }
}

/**
 * The Long Coat. The high forehead is a part of its own that gives way to a helmet, so the skull below it is exactly the
 * player's. The long face goes down instead: a drooping nose and a chin that hang in front of any collar.
 */
export function longCoat(fit) {
    const m = skeleton('illager_long_coat'), S = skin(ASH, { vein: [92, 96, 118], crease: 0.8 }), C = cloth(COAT, { mend: 0.7 }), [helmet, chest, legs] = fit.has;
    frame(m, { torso: mark(cloth(COAT, { fold: 0.8 }), ['..c..c..', '..cvvc..', '...cb...', '...ck...', '...cb...', '...ck...', '...cb...', '...ck...', '...cb...', '...ck...', 'wwwggwww', 'wwwggwww'], { c: 0.5, v: [180, 172, 156], b: [190, 178, 146], k: 0.62, w: [70, 46, 38], g: [150, 134, 100] }), upper: C, lower: C, hand: S, thigh: cloth(TROUSERS), shin: cloth(TROUSERS), boot: leather(BOOTS, { seam: false }) });
    // Head. Two eyes far back under one long brow. He never shuts them.
    const H = skin(ASH, { crease: 0.4, even: 0.4 }), N = skin([172, 172, 160], { crease: 0, even: 0.7 }), face = ['.1....1.', '1.1111.1', 'bbbbbbbb', 'lkewwekl', 'lkkvvkkl', 'v.l..l.v', 'v.mmmm.v', '.v....v.'];
    m.box('head', [0, 28, 0], [8, 8, 8], mark(H, face, { 1: 0.84, b: 0.4, l: 0.78, k: [30, 24, 34], e: [222, 226, 196], w: 0.8, v: [104, 100, 116], m: [56, 40, 48], d: 0.7 }), { soft: 1 });
    if (!helmet) m.box('head', [0, 32.9, 0.1], [7.8, 1.9, 7.6], mark(H, ['..1..1..', '.1.11.1.'], { 1: 0.82 }));
    if (!fit.closed) {
        m.box('head', [0, 29.7, -4.15], [helmet ? 6.6 : 7.4, 0.9, 0.8], skin([84, 84, 86], { crease: 0 }));
        m.box('head', [0, 26.5, -4.7], [1.7, 2.6, 1.5], N).box('head', [0, 24.4, -5.05], [2, 2.4, 1.9], mark(N, ['..', 'dd'], { d: 0.6 }));
        m.box('head', [0, 24, -3.1], [4.6, 1.6, 2.3], H);
    }
    // A closed helmet gets a slot for the nose, sawed by hand. It is what tells an illager in full plate.
    if (fit.closed) {
        const z = fit.snout, saw = metal([104, 94, 92], { rust: 0.6 });
        m.box('head', [0, 25.4, z + 0.1], [1.8, 3.6, 2.4], N).box('head', [0, 23.7, z - 0.4], [2.1, 2.2, 2.6], mark(N, ['..', 'dd'], { d: 0.6 }));
        for (const s of [1, -1]) m.box('head', [1.25 * s, 25.6, z - 0.05], [0.6, 3.8, 0.7], saw, { rot: [0, 0, -4 * s] });
        m.box('head', [0, 27.5, z - 0.05], [2.6, 0.6, 0.7], saw);
    }
    // Hands a joint too long.
    for (const [n, s] of SIDES) for (const [i, l] of [1.5, 2.1, 1.8].entries()) m.box('forearm_' + n, [(6.9 - i * 0.2) * s, 12 - l / 2, -1.2 + i * 1.2], [0.9, l, 0.9], S, { rot: [0, 0, -7 * s] });
    // The coat's own thickness is only where nothing is worn over it.
    if (!chest) {
        m.box('body', [0, 24.4, 2.4], [7.6, 2.4, 0.8], C, { rot: [10, 0, 0] });
        for (const [n, s] of SIDES) {
            m.box('body', [3.9 * s, 24.3, 0.4], [0.8, 2, 4.4], C, { rot: [0, 0, -10 * s] });
            m.box('forearm_' + n, [6 * s, 14.1, 0], [4.9, 1.8, 4.9], cloth([84, 88, 100], { mend: 0 }));
            m.box('arm_' + n, [6.1 * s, 23.6, 0], [4.7, 1.6, 4.8], C, { rot: [0, 0, -5 * s] });
        }
        m.box('body', [0, 12.7, 0], [8.7, 1.5, 4.7], mark(leather([84, 56, 42], { seam: false }), ['...gg...'], { g: [176, 158, 116] }));
    }
    tails(m, fit, cloth(COAT, { hem: [104, 96, 92], tear: 0.16 }));
    return m;
}
/** Four tails instead of one tube: the front ones ride on their own leg and give way to leggings, the rest stays outside. */
function tails(m, { has: [, chest, legs], skirt }, mat) {
    const out = legs ? 0.75 : 0;
    if (!legs) for (const [n, s] of SIDES) m.box('tail_' + n, [2.2 * s, 7.4, -2.6], [4.1, 10.4, 0.6], mat).box('tail_' + n, [4.4 * s, 7.6, -1.1], [0.6, 10, 2.6], mat);
    if (skirt) return;
    m.box('tail_back', [0, 6.9, 2.75 + out], [chest || legs ? 8.4 : 8.9, 11.4, 0.6], mat);
    if (!legs) for (const s of [1, -1]) m.box('tail_back', [4.5 * s, 7.2, 1.3], [0.6, 10.8, 2.6], mat);
}

/** The Borrowed Face: a hooded, narrow body, and a face of tallow that belonged to somebody else, sewn on. */
export function borrowedFace(fit) {
    const m = skeleton('illager_borrowed_face'), S = skin([96, 92, 100], { vein: [64, 58, 84] }), R = [84, 64, 62], C = cloth(R, { mend: 0.9 }), [helmet, chest, legs] = fit.has;
    frame(m, { thin: 0.5, torso: mark(C, ['', '', '', '', '', '', '', '', '', 'rrrrrrrr', 'rrrrrrrr'], { r: [120, 100, 70] }), upper: C, lower: cloth([92, 84, 78]), hand: S, thigh: cloth([52, 46, 54]), shin: cloth([70, 62, 60]), boot: leather([48, 38, 36], { seam: false }) });
    m.box('head', [0, 28, 0], [8, 8, 8], mark(S, ['', '', 'dddddddd', 'dddddddd'], { d: 0.5 }), { soft: 1 });
    // A closed helmet doesn't hide it: then the face is laced on outside, over the visor.
    {
        const Z = fit.closed ? fit.snout + 3.65 : 0, wax = skin(TALLOW, { crease: 0.4 }), t = [66, 40, 44], face = ['t.t..t', '......', 'bbbbbb', '.kk.kk', 'tkkwkk', '.w..w.', 't.mm.t', 't.t.t.'];
        m.box('head', [0, 28, -4.25 + Z], [6.4, 7.6, 0.7], mark(wax, face, { t, b: [104, 82, 66], k: [18, 12, 18], w: 0.72, m: [92, 58, 56] }));
        m.box('head', [0, 26.6, -5 + Z], [1.7, 2.8, 1.4], wax).box('head', [0, 24.7, -5.2 + Z], [2, 2, 1.8], wax);
        if (fit.closed) for (const y of [30.6, 25.4]) m.box('head', [0, y, (fit.snout + 4.4) / 2 - 0.2], [10.6, 0.6, 4.4 - fit.snout], leather([70, 44, 42], { seam: false }));
        // Whoever looks out of it is a little behind the holes.
        for (const s of [1, -1]) m.box('head', [1.5 * s, 28.2, -4.62 + Z], [0.5, 0.5, 0.12], flat([236, 226, 190], 0.5));
    }
    if (!helmet) {
        m.box('head', [0, 32.7, 0.2], [9.2, 1.5, 9], C).box('head', [0, 29, 4.5], [9.2, 9, 1], C).box('head', [0, 33.6, 2.2], [6.4, 1.4, 5], C, { rot: [14, 0, 0] });
        for (const s of [1, -1]) m.box('head', [4.5 * s, 28.4, 0], [0.9, 8.4, 8.6], C);
    }
    if (!chest) {
        m.box('body', [0, 23.4, 0], [10.4, 3.4, 6.4], cloth([98, 74, 68], { hem: [58, 42, 44] })).box('body', [0, 20.8, -2.4], [7, 5, 0.8], cloth([98, 74, 68], { tear: 0.4 })).box('body', [0, 20.4, 2.5], [9, 6.4, 0.8], cloth([98, 74, 68], { tear: 0.35 }));
        for (const [n, s] of SIDES) m.box('arm_' + n, [6.3 * s, 22.9, 0], [5.4, 3.6, 5.4], cloth([98, 74, 68], { tear: 0.3 }), { rot: [0, 0, 7 * s] }).box('forearm_' + n, [6.1 * s, 12.8, 0], [5, 4.4, 5], cloth([92, 84, 78], { tear: 0.3 }));
        m.box('body', [0, 13.6, 0], [8.5, 1.3, 4.5], cloth([128, 108, 76], { mend: 0 }));
    }
    if (!legs) for (const [n, s] of SIDES) m.box('tail_' + n, [2.2 * s, 10, -2.5], [4.2, 5.6, 0.6], cloth(R, { tear: 0.45 }));
    if (!legs) m.box('tail_back', [0, 10, 2.6], [8.8, 5.8, 0.6], cloth(R, { tear: 0.45 }));
    return m;
}

/**
 * The piglin. The skull is the player's, so every helmet closes. What makes the head broad is laid on it and gives way:
 * jowls go, ears and snout come through holes that somebody sawed. fit.snout says how far the snout has to reach.
 */
export function piglin(fit, { ears = true, coin = false } = {}) {
    const m = skeleton('piglin'), S = skin(HIDE, { bristle: 0.7 }), J = [92, 62, 48], [helmet, chest, legs, boots] = fit.has;
    frame(m, { torso: mark(leather(J), ['ss....ss', '.ss..ss.', '..ssss..', '...ss...', '........', '........', '........', '........', '........', 'dddggddd', 'dddggddd'], { s: [172, 108, 92], d: [48, 34, 32], g: GOLD }), upper: S, lower: S, hand: S, wrist: 4, thigh: leather([74, 54, 46], { seam: false }), shin: S, boot: horn });
    const eye = ['........', '........', 'bbb..bbb', 'dkeddekd', '.kk..kk.', '.dd..dd.', '........', '.mmmmmm.'];
    m.box('head', [0, 28, 0], [8, 8, 8], mark(S, eye, { b: 0.55, d: 0.72, k: [34, 18, 22], e: [226, 214, 176], m: [66, 32, 36] }), { soft: 1 });
    const hole = metal([104, 94, 92], { bright: 1.2, rust: 0.6 });
    if (!helmet) {
        // Broad: jowls, a flat crown, a brow that hangs over the eyes.
        for (const s of [1, -1]) m.box('head', [4.4 * s, 27.4, -0.4], [1.3, 6.2, 6.6], S).box('head', [4 * s, 24.6, -1.6], [2.4, 2, 4.4], S, { rot: [0, 0, 8 * s] });
        m.box('head', [0, 32.1, 0.4], [8.8, 1, 7], S).box('head', [0, 30.4, -4.2], [8.4, 1.2, 0.9], skin([150, 92, 80]));
        for (const [i, l] of [2, 3, 2.4, 1.6].entries()) m.box('head', [(i % 2 ? 0.4 : -0.4), 32.6 + l / 2, -2 + i * 1.7], [0.7, l, 1], horn, { rot: [-18, 0, i % 2 ? 6 : -6] });
    }
    const z = fit.closed ? Math.min(-5.2, fit.snout - 0.9) : -5.3, y = fit.closed ? 25.7 : 26, long = Math.max(1.4, -3.9 - z);
    m.box('head', [0, y, z + long / 2], [4.4, 3.6, long], S);
    m.box('head', [0, y, z - 0.3], [4.9, 3.9, 1], mark(skin([196, 130, 112], { crease: 0 }), ['.....', '.k.k.', '.k.k.', 'ddddd'], { k: [38, 18, 24], d: 0.7 }));
    if (fit.closed) for (const [p, q] of [[[0, y + 2.4], [6.2, 0.8]], [[0, y - 2.3], [5.6, 0.7]], [[2.8, y], [0.8, 4.4]], [[-2.8, y], [0.8, 4.6]]]) m.box('head', [...p, fit.snout - 0.1], [...q, 0.7], hole, { rot: [0, 0, p[0] * 1.5 + 2] });
    for (const s of [1, -1]) m.path('head', [[2.7 * s, y - 1.2, z + 0.7, 1.2], [3.7 * s, y - 0.2, z + 0.1, 1], [3.9 * s, y + (s > 0 ? 2.2 : 1.3), z + 0.3]], bone());
    if (ears) for (const [n, s] of SIDES) {
        const b = m.bones.find((q) => q.name === 'ear_' + n), x = helmet ? 5.2 : 4.7;
        b.pivot = [x * s, helmet ? 30 : 30.6, 0.4];
        b.rotation = [0, 0, (helmet ? 24 : 34) * s];
        m.box('ear_' + n, [(x + 0.5) * s, b.pivot[1] - 2.7, 0.4], [1.1, 5.6, 4.2], mark(S, ['', '', '.kk.', '.kk.', '', '.d..'], { k: [128, 66, 62], d: 0.6 }, s > 0 ? 'east' : 'west'));
        m.box('ear_' + n, [(x + 0.5) * s, b.pivot[1] - 5.8, 0.9], [0.9, 1.6, 2.6], S);
        if (helmet) for (const d of [-2.5, 2.5]) m.box('ear_' + n, [(x + 0.3) * s, b.pivot[1] - 0.6, 0.4 + d], [0.9, 2.6, 0.7], hole);
        if (helmet) m.box('ear_' + n, [(x + 0.3) * s, b.pivot[1] + 0.6, 0.4], [1, 0.7, 5.6], hole);
    }
    if (!chest) {
        m.box('body', [0, 23.2, 1.7], [7.4, 3.2, 2.6], S, { rot: [14, 0, 0] });
        for (const [n, s] of SIDES) m.box('arm_' + n, [6.1 * s, 23.5, 0], [4.6, 2, 4.6], s > 0 ? leather(J) : S, { rot: [0, 0, -6 * s] }).box('forearm_' + n, [6 * s, 14.4, 0], [4.6, 1.6, 4.6], leather([70, 48, 40], { seam: false }));
        m.box('body', [0, 13.4, 0], [8.6, 1.6, 4.6], mark(leather([66, 46, 40], { seam: false }), ['...gg...', '...gg...'], { g: GOLD }));
    }
    if (!legs) m.box('skirt_front', [0, 9.6, -2.5], [6.6, 6, 0.6], leather([110, 74, 52], { seam: false })).box('skirt_back', [0, 9.4, 2.5], [7.4, 6.4, 0.6], leather([92, 62, 46], { seam: false }));
    if (!boots) for (const [n, s] of SIDES) for (const d of [-1, 1]) m.box('shin_' + n, [(2 + d * 0.95) * s, 0.8, -2.2], [1.7, 1.6, 1.8], horn);
    return m;
}

/** The player that armor is made for, to compare with. */
export function player() {
    const m = skeleton('player');
    for (const b of wearer(false).bones) m.bones.find((q) => q.name === b.name).cubes.push(...b.cubes.map((c) => ({ ...c, soft: 1 })));
    return m;
}

// Today: the shapes of the game's own models, with the armor laid on them unchanged.
export function illagerToday() {
    const m = skeleton('illager_today'), S = skin(ASH, { crease: 0.5 }), C = cloth(COAT, { mend: 0 }), face = ['', '', '', '', '.bbbbbb.', '.ke..ek.', '', '', '..mmmm..'];
    frame(m, { torso: C, upper: C, lower: C, hand: S, thigh: cloth(TROUSERS), shin: cloth(TROUSERS), boot: leather(BOOTS, { seam: false }) });
    m.box('body', [0, 18, 0], [8, 12, 6], C).box('body', [0, 14, 0], [9, 21, 7], cloth(COAT, { hem: [104, 96, 92], mend: 0.3 }));
    m.box('head', [0, 29, 0], [8, 10, 8], mark(S, face, { b: 0.4, k: [30, 24, 34], e: [222, 226, 196], m: [56, 40, 48] })).box('head', [0, 25, -5], [2, 4, 2], S);
    return m;
}
export function piglinToday() {
    const m = skeleton('piglin_today'), S = skin(HIDE, { bristle: 0.5 }), eye = ['', '', '', '.ek....ke.', '.kk....kk.'];
    frame(m, { torso: leather([92, 62, 48]), upper: S, lower: S, hand: S, thigh: leather([74, 54, 46], { seam: false }), shin: S, boot: horn });
    m.box('head', [0, 28, 0], [10, 8, 8], mark(S, eye, { k: [34, 18, 22], e: [226, 214, 176] })).box('head', [0, 26, -4.5], [4, 4, 1], mark(S, ['', '.kk.', '.kk.'], { k: 0.4 }));
    for (const s of [1, -1]) m.box('head', [2.5 * s, 25, -4.5], [1, 2, 1], bone()).box('head', [(4.5 + 0.5) * s, 27.5, 0], [1, 5, 4], S, { rot: [0, 0, 30 * s], });
    for (const c of m.bones.find((b) => b.name === 'head').cubes.slice(-3)) if (c.rotation[2]) c.pivot = [Math.sign(c.rotation[2]) * 4.5, 30, 0];
    return m;
}
