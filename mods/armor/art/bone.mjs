// Bone: somebody holds you from behind. At I it is a dead animal's ribs and skull cap, tied on. At III two hands have
// come over the shoulders and the eye is open. At IV the arms have reached the waist. At V the dead king's arms are closed round the wearer, and his long
// skull rests on the wearer's head. Outline: wide and hunched, horns and hooks, all of it curved.
import { wearer } from './suit.mjs';
import { bone as B, stamp } from './looks.mjs';

const EYE = { '#': [16, 10, 16, 0.2], o: [236, 172, 40, 1], d: [150, 84, 24, 0.7], w: [255, 240, 196, 1], '-': [30, 16, 20, 0] };
const eye = {
    shut: stamp(B.flesh, ['...', '---', '...'], EYE),
    slit: stamp(B.flesh, ['.-.', 'do#', '.-.'], EYE),
    open: stamp(B.flesh, ['d#w', 'o#o', 'd#d'], EYE),
    wide: stamp(B.flesh, ['.d#d.', 'do#wd', 'oo#oo', 'do#od', '.d#d.'], EYE),
};

export function bone(form, slim) {
    const m = wearer(slim), t2 = form >= 2, t3 = form >= 3, t4 = form >= 4, t5 = form >= 5, b = t4 ? B.marrow : t3 ? B.old : B.raw;
    m.id = 'bone_' + form;
    helmet(m, form, b);
    chest(m, form, b);
    for (const [n, s] of [['r', 1], ['l', -1]]) { arm(m, form, b, n, s); leg(m, form, b, n, s); }
    return m.pack();

    function helmet() {
        const h = 'head';
        m.piece = 'helmet';
        // The hood under the skull, open at the face.
        m.box(h, [0, 28.6, 4.3], [9, 8, 1], B.hide);
        for (const s of [1, -1]) m.box(h, [4.2 * s, 28.4, 1], [0.8, 7.6, 6.4], B.hide);
        if (!t3) {
            m.box(h, [0, 31.6, 0.2], [9.4, 2.6, 9], b, { trim: 1 });
            m.box(h, [0, 33.1, 0.8], [6.4, 1, 6.6], b);
            m.box(h, [0, 31.1, -4.7], [8, 2.6, 1.4], stamp(b, ['', '.##..##.', '.#....#.'], { '#': [20, 13, 16, 0] }), { trim: 1 });
            m.box(h, [0, 30.9, -5.6], [2.4, 1.8, 1], b);
            for (const x of [-3, -1.8, 1.8, 3]) m.box(h, [x, 29.3, -4.9], [0.8, 1.3, 0.7], B.tooth);
            for (const s of [1, -1]) {
                m.path(h, [[4.4 * s, 32.4, 0.6, 1.8], [6 * s, 33.4, 1, 1.4], [6.8 * s, 35, 1.4, 1], ...(t2 ? [[6.9 * s, 36.8, 0.9, 0.8], [6.4 * s, 38.2, 0]] : [[6.7 * s, 35.6, 1.4]])], B.horn);
                if (t2) m.bar(h, [2.4 * s, 30, -5], [2.4 * s, 27.6, -5.1], 0.8, B.tooth);
                m.box(h, [4.8 * s, 27.4, -2.4], [0.5, 5, 1], B.sinew);
            }
            return;
        }
        // Between skull and hood it is dark too, not the wearer's hair.
        for (const s of [1, -1]) m.box(h, [4.1 * s, 28.3, -3.1], [0.8, 7.8, 2.2], B.pit());
        if (!t5) {
            // A skull worn as a face, its sockets empty. Under the long upper teeth it is only dark.
            m.box(h, [0, 32, 0.2], [9.6, 2.6, 9.4], b, { trim: 1 });
            m.box(h, [0, 33.7, 1], [7, 1.2, 7], b);
            m.box(h, [0, 31.3, -5.1], [8.6, 1.8, 1.8], b, { trim: 1 });
            m.box(h, [0, 28, -4.4], [7.8, 7.6, 0.8], B.pit());
            m.box(h, [0, 28.7, -5.5], [2, 4.2, 1.4], b).box(h, [0, 27.3, -6.25], [1, 1.4, 0.2], B.pit());
            for (const s of [1, -1]) {
                m.box(h, [4 * s, 28.6, -4.6], [1.4, 4.4, 1.8], b, { rot: [0, 0, 6 * s] });
                m.box(h, [2.5 * s, 27.1, -5.1], [2.8, 1.4, 1.3], b);
                for (const [x, l] of [[0.6, 0.9], [1.6, 1.3], [2.8, 2.6]]) m.path(h, [[x * s, 26.5, -5.3, 0.9], [x * s, 26.5 - l, -5.2]], B.tooth);
                // What is left of the jaw hangs down beside the chin.
                m.path(h, [[4.6 * s, 28.4, -1.4, 1.5], [4.4 * s, 25, -3.2, 1.3], [3.8 * s, 23.6, -4.8]], b);
                // Horns with one prong.
                m.path(h, [[4 * s, 33, 0.4, 2], [6.6 * s, 34.6, 0.8, 1.7], [8 * s, 37, 0.4, 1.3], [7.8 * s, 39.4, -0.8, 0.8], [7.2 * s, 40.8, -1.6]], B.horn);
                m.path(h, [[7 * s, 35.2, 0.8, 1.1], [9.2 * s, 36.2, 1.8, 0.8], [10.2 * s, 37.8, 2]], B.horn);
                if (t4) {
                    m.path(h, [[7.2 * s, 40.6, -1.5, 1], [7.4 * s, 43, -1.6, 0.8], [8.2 * s, 45, -1.2]], B.horn);
                    m.path(h, [[10 * s, 37.4, 2, 1], [11.6 * s, 39, 2, 0.8], [12 * s, 41.4, 1.4]], B.horn);
                    m.box(h, [2.3 * s, 29.2, -4.85], [0.7, 0.7, 0.2], B.glow);
                }
            }
            return;
        }
        // The king's own skull, long and narrow, laid on the wearer's crown and reaching down over the face.
        m.box(h, [0, 33, 0], [9.8, 4, 9.8], b, { trim: 1 }).box(h, [0, 35.3, 1], [7.4, 1.4, 7.6], b);
        for (const y of [30, 27.8, 25.6]) m.box(h, [0, y, 5], [2.6 + (y - 25) * 0.4, 1.5, 1.4], b);
        m.box(h, [0, 28, -4.4], [8, 7.6, 0.8], B.pit());
        m.box(h, [0, 33.2, -5.4], [8.6, 2.6, 2.4], b, { trim: 1, rot: [-12, 0, 0] });
        const o = { rot: [20, 0, 0], pivot: [0, 32, -5.6] };
        m.box(h, [0, 29.6, -5.8], [3.4, 5.4, 2.6], b, { ...o, trim: 1 });
        m.box(h, [0, 25.6, -5.7], [3.8, 4.4, 2.4], b, o).box(h, [0, 22.6, -5.6], [2.8, 2, 2], B.pale, o);
        for (const [x, y, l] of [[0.2, 31, 1.8], [-0.3, 29.4, 1.8], [0.2, 27.8, 1.6]]) m.box(h, [x, y, -7.08], [0.5, l, 0.2], B.glow, o);
        for (const s of [1, -1]) {
            m.box(h, [0.8 * s, 23.9, -6.9], [0.7, 2.6, 0.3], B.pit(), o);
            // Deep sockets with one ember far inside.
            m.box(h, [2.9 * s, 30.4, -5], [2.4, 3, 0.6], B.pit()).box(h, [2.6 * s, 30.2, -5.35], [0.8, 0.8, 0.2], B.glow);
            m.box(h, [4.5 * s, 30.2, -5], [1.2, 4.8, 2.6], b, { rot: [0, 0, 5 * s] });
            m.box(h, [3 * s, 28.1, -5.8], [2.8, 1.5, 2.2], b, { rot: [0, 16 * s, 0] });
            for (let i = 0; i < 4; i++) m.box(h, [1.7 * s, 26.6 - i * 1.2, -6.2], [1.1, 0.75, 0.8], B.tooth, o);
            m.path(h, [[4.7 * s, 29.4, -1.2, 1.5], [4.4 * s, 25.4, -3.2, 1.3], [3.4 * s, 23.6, -5.4]], b);
            // Antlers: out, then up, tines on the outer edge.
            const a = [[4 * s, 34.4, 1.4, 2.6], [8 * s, 35.8, 2.6, 2.3], [11.4 * s, 38.6, 2.6, 2], [12.8 * s, 42.6, 1.2, 1.6], [12 * s, 46.4, -0.6, 1], [10.8 * s, 48.8, -1.8]];
            m.path(h, a, B.horn);
            m.path(h, [[8 * s, 35.8, 2.6, 1.6], [8.4 * s, 39, 1, 1.2], [7.6 * s, 42, -0.4, 0.8], [7 * s, 43.6, -1.2]], B.horn);
            m.path(h, [[11.4 * s, 38.6, 2.6, 1.4], [14.6 * s, 39.6, 3.2, 1.1], [16.4 * s, 41.8, 2.8, 0.7], [16.8 * s, 43.6, 2.2]], B.horn);
            m.path(h, [[12.8 * s, 42.6, 1.2, 1.2], [15 * s, 44.4, 1, 0.9], [15.8 * s, 46.8, 0.4]], B.horn);
        }
    }

    function chest() {
        const c = 'body';
        m.piece = 'chestplate';
        m.shirt(B.hide);
        // Spine
        const n = 6;
        for (let i = 0; i < n; i++) {
            const y = 22.8 - i * 1.9, w = t5 ? 2.8 : t3 ? 2.4 : 2;
            m.back = t3;
            m.box(c, [0, y, 3], [w, 1.4, t3 ? 1.8 : 1.3], b);
            if (t3) m.box(c, [0, y - 0.95, 2.9], [1.3, 0.7, 1.2], t4 ? B.glow : B.flesh);
            const L = t5 ? [6.4, 7, 6, 4.6, 3.2, 2][i] : t4 ? [4, 4.8, 4, 3, 2, 1][i] : t3 ? [2, 3, 2.6, 2, 1.4, 0][i] : t2 ? [0, 1.4, 1.4, 1.2, 0, 0][i] : 0;
            // Thorns lean well back, so that a sneaking wearer's head stays clear of them.
            if (L) m.path(c, [[0, y, 3.6, 1.5], [0, y + L * 0.28, 3.6 + L * 0.6, 1.1], [0, y + L * 0.75, 3.6 + L]], t4 ? B.horn : b);
        }
        m.back = 0;
        // Ribs: the lower ones lie close, the upper ones open at V.
        const rows = t5 ? [22.6, 20.6, 18.6] : t3 ? [22.2, 19.9, 17.6, 15.4] : [21.8, 19.4, 17];
        for (const s of [1, -1]) {
            rows.forEach((y, i) => {
                const th = t5 ? 1.7 : t3 ? 1.5 : 1.15, z = t3 ? 3.2 : 2.9;
                m.path(c, [[0.8 * s, y + 0.8, 3, th], [3.6 * s, y + 0.7, 3.1, th], [4.5 * s, y, 1.4, th], [4.5 * s, y - 0.5, -1.6]], b, { trim: 1 });
                if (t5) m.path(c, [[4.4 * s, y - 0.5, -1.8, th], [4 * s, y - 0.8, -4.2, th - 0.2], [3 * s, y - 1.2, -5.6, 1], [1.9 * s, y - 1.6, -6]], b, { trim: 1 });
                else m.path(c, [[4.4 * s, y - 0.5, -1.7, th], [3.4 * s, y - 1, -z, th], [1 * s, y - 0.7 - (t3 ? i * 0.1 : 0), -z - 0.2]], b, { trim: 1 });
            });
            // Collar bones
            m.path(c, [[0.6 * s, 23, -2.9, t3 ? 1.5 : 1.2], [3.8 * s, 23.9, -2.4]], b, { trim: 1 });
        }
        if (t5) {
            m.box(c, [0, 20.2, -2.7], [6.4, 6.6, 0.7], B.flesh);
            for (const s of [1, -1]) m.path(c, [[1.2 * s, 23, -3, 0.7], [2.6 * s, 21.6, -3.1, 0.7], [2.4 * s, 18.6, -3.1, 0.7], [1 * s, 17.4, -3.1]], B.glow);
            m.box(c, [0, 20.2, -3.5], [4.8, 4.8, 1.8], eye.wide);
            // The arms that hold on: out of the back, under the wearer's arms, the hands closed over the belly.
            for (const s of [1, -1]) {
                behind(s);
                m.path(c, [[4.4 * s, 16.6, 2.4, 1.6], [4.5 * s, 15.8, -1.6, 1.5], [3.4 * s, 15.2, -3.7, 1.4], [1.8 * s, 14.7, -4.2]], B.pale);
                m.box(c, [2.3 * s, 14.7, s > 0 ? -4.3 : -3.8], [2.4, 2.8, 1], B.pale);
                for (let i = 0; i < 4; i++) {
                    const y = 16 - i * 1.05 - (s > 0 ? 0 : 0.5), z = s > 0 ? -4.9 : -4.2;
                    m.path(c, [[1.4 * s, y - 0.2, z, 0.8], [-0.8 * s, y, z - 0.4, 0.7], [-(3 - Math.abs(i - 1.5) * 0.4) * s, y - 0.5, z + 0.2]], s > 0 ? B.pale : B.old);
                }
            }
        } else {
            m.box(c, [0, 19.6, -3.2], [t3 ? 2.4 : 1.8, 7, 0.9], b, { trim: 1 });
            m.box(c, [0, 20.6, -3.8], t3 ? [3.4, 3.2, 1.2] : [2.8, 2.6, 0.9], t3 ? eye.open : t2 ? eye.slit : eye.shut);
            if (t4) for (const s of [1, -1]) m.path(c, [[1.6 * s, 19.6, -4, 0.45], [2.4 * s, 18, -3.9, 0.45], [1.7 * s, 16.4, -3.9, 0.45], [2.6 * s, 14.8, -3.7]], B.vein);
            if (t4) for (const s of [1, -1]) {
                // The arms have come round, but the hands don't meet yet.
                behind(s);
                m.path(c, [[4.4 * s, 16.6, 2.4, 1.6], [4.6 * s, 15.8, -1.6, 1.5], [3.9 * s, 15.3, -3.4]], B.pale);
                m.box(c, [3.5 * s, 15, -3.8], [1.8, 2.6, 1], B.pale);
                for (let i = 0; i < 4; i++) m.path(c, [[3 * s, 16.2 - i * 0.95, -4.3, 0.75], [1.4 * s, 16 - i * 0.95, -4.5]], B.pale);
            } else if (t3) for (const s of [1, -1]) {
                // Two hands from behind, their fingers hooked over the collar.
                m.path(c, [[4.1 * s, 21, 3.4, 1.4], [3.8 * s, 23.6, 3.6]], B.pale);
                for (const [x, l] of [[2.5, 2.2], [3.4, 2.8], [4.3, 2.2]]) m.path(c, [[x * s, 23.8, -2.5, 0.85], [x * s, 23.2, -3.9, 0.75], [(x - 0.2) * s, 23.2 - l, -4.1]], B.pale);
            }
        }
        // Belt and what hangs from it
        m.piece = 'leggings';
        m.box(c, [0, 12.9, 0], [9, 1.6, 5], B.sinew);
        // The hip bones of whoever wore it before, spread like wings, and from IV on a horn on each.
        if (t2) for (const s of [1, -1]) {
            m.box(c, [3.3 * s, 12.9, -2.9], [2.6, 2.4, 0.9], B.pale, { rot: [0, 0, 18 * s], trim: 1 });
            m.box(c, [4.7 * s, 13, 0], [0.9, 2.2, 4.4], B.pale, { rot: [0, 0, 8 * s] });
            if (t4) m.path(c, [[4.8 * s, 12.8, -1.6, 1.2], [6.2 * s, 13.2, -2.2, 0.9], [6.8 * s, 14.6, -2.4]], B.horn);
        }
        if (t3) {
            m.box(c, [0, 13, -2.8], [t5 ? 4.4 : 3.4, 2, 1], b, { trim: 1 });
            const L = t5 ? 9 : 6;
            m.back = 1;
            m.box('skirt_back', [0, 13 - L * 0.55, 3.1], [t5 ? 8 : 6, L * 1.1, 0.5], B.cloth(0.5));
            m.back = 0;
            m.box('skirt_front', [0, 13 - L / 2, -2.9], [t5 ? 4 : 3, L, 0.5], B.cloth(0.45));
        }
    }

    /** The part of the dead arms that is behind the wearer. */
    function behind(s) {
        m.back = 1;
        m.path('body', [[1.6 * s, 22, 3.4, 1.8], [4.2 * s, 18.4, 5.4, 1.8], [4.4 * s, 16.6, 2.4]], B.pale);
        m.box('body', [4.2 * s, 18.3, 5.5], [2.1, 2.1, 2.1], B.pale);
        m.back = 0;
    }

    function arm(_, __, ___, n, s) {
        const u = 'arm_' + n, f = 'forearm_' + n, { w, x, out } = m.arm, X = (v) => (x + v) * s, O = (v) => (out + v) * s;
        m.piece = 'chestplate';
        m.sleeve(n, s, B.hide, B.wrap);
        m.bar(u, [X(0), 22.6, -2.7], [X(0), 18.8, -2.7], t3 ? 1.5 : 1.2, b, { trim: 1 }).bar(u, [X(0), 22.6, 2.7], [X(0), 18.8, 2.7], 1.2, b);
        for (const y of [21.4, 19.4]) m.box(u, [X(0), y, 0], [w + 1, 0.6, 5], B.sinew);
        m.bar(f, [X(0), 17, -2.7], [X(0), 13.2, -2.6], 1.1, b);
        // Forearm: two long bones with the gap between them, clear of the elbow.
        for (const z of [-1.1, 1.1]) m.bar(f, [O(0.6), 17.2, z], [O(0.5), 12.9, z * 0.8], t3 ? 1.3 : 1.1, b, { trim: 1 });
        if (t3) {
            m.box(f, [O(0.5), 17.1, 0], [1.4, 1.2, 3.6], b);
            for (const [y, l] of t4 ? [[16.6, t5 ? 4 : 3], [15, t5 ? 3.4 : 2.4], [13.4, t5 ? 2.6 : 1.8]] : [[16.4, 2], [14.4, 1.6]]) m.path(f, [[O(0.6), y, 0.6, 1.1], [O(0.7 + l * 0.7), y + 0.3, 1.2 + l * 0.3, 0.7], [O(0.7 + l), y + 1.4, 1.6 + l * 0.4]], B.horn);
            // Finger bones over the back of the hand.
            for (const z of [-1.5, -0.5, 0.5, 1.5]) m.bar(f, [O(0.35), 13, z], [O(0.3), t5 ? 10.6 : 11.8, z], 0.7, B.pale);
        }
        // Shoulder
        if (!t3) {
            if (s < 0 || t2) {
                m.box(u, [O(0.1), 23.2, 0], [2.6, 3.6, 5], b, { rot: [0, 0, -14 * s], trim: 1 });
                m.box(u, [X(0.2), 24.7, 0], [w, 1, 4.4], b, { trim: 1 });
                m.box(u, [O(0.9), 22.4, 0], [0.8, 3.4, 1], b, { rot: [0, 0, -14 * s] });
                if (t2) for (const z of [-1.4, 1.4]) m.path(u, [[X(1.4), 25, z, 1.2], [O(0.6), 26.6, z * 1.5]], B.horn);
            } else m.box(u, [X(0.3), 24.1, 0], [w + 0.8, 1.2, 5], B.hide);
            return;
        }
        const k = t5 ? 1.25 : t4 ? 1.12 : 1;
        // An animal's skull on each shoulder, looking outwards and down.
        m.box(u, [X(1.2), 24.4 + (k - 1) * 3, 0], [w + 0.6, 3.6 * k, 5.4 * k], b, { trim: 1 });
        m.box(u, [O(1.7 * k), 23.4 + (k - 1) * 2, 0], [2.6 * k, 3 * k, 3.8 * k], b, { rot: [0, 0, 24 * s], trim: 1 });
        m.box(u, [O(2.9 * k), 21.2, 0], [1.9 * k, 3 * k, 2.6 * k], b, { rot: [0, 0, 24 * s] });
        for (const z of [-1, 1]) {
            m.box(u, [O(1.9 * k), 23.8, z * 1.75 * k], [1.5, 1.3, 0.8], t4 ? B.glow : B.pit());
            for (const i of [0, 1]) m.bar(u, [O(2.2 * k + i * 0.7), 20.6 - i * 0.5, z * 1.1], [O(2.2 * k + i * 0.7), 19.3 - i * 0.5, z * 1.1], 0.6, B.tooth);
            const g = t5 ? [[X(1.6), 26.6, z * 2.8, 1.7], [O(1.4), 28.4, z * 4.6, 1.4], [O(3.4), 29.4, z * 4.4, 1], [O(4.8), 31.4, z * 3.4]] : [[X(1.6), 25.8, z * 2.4, 1.3], [O(0.8), 27, z * 3.6, 1], [O(2), 28.4, z * 3.4]];
            m.path(u, g, B.horn);
        }
    }

    function leg(_, __, ___, n, s) {
        const u = 'leg_' + n, f = 'shin_' + n, X = (v) => (2 + v) * s;
        m.piece = 'leggings';
        m.trouser(n, s, B.hide, B.hide);
        // Thigh: a long bone in front, a plate outside. Both end above the knee.
        m.bar(u, [X(0.3), 11.4, -2.7], [X(0.2), 7.6, -2.8], t3 ? 1.7 : 1.4, b, { trim: 1 });
        m.box(u, [X(0.3), 7.5, -2.8], [2.4, 1, 1.2], b);
        m.box(u, [X(2.3), 9.8, 0], [0.7, t3 ? 4 : 3, t3 ? 4 : 3.2], b, { rot: [0, 0, 6 * s], trim: 1 });
        if (t3) m.box(u, [X(2.45), 11, 0], [0.8, 2, t5 ? 4.8 : 4.4], b, { rot: [0, 0, 14 * s], trim: 1 });
        // Knee cap, on the shin
        m.piece = 'boots';
        m.box(f, [X(0), 5.8, -3], [t3 ? 3.4 : 2.8, t3 ? 2.6 : 2, 1.2], b, { trim: 1 });
        if (t3) m.path(f, [[X(0), 6, -3.5, 1.2], [X(0), t5 ? 8.6 : 6.8, t5 ? -6 : -4.8]], B.horn);
        // Shin: two bones, and the foot's own
        m.bar(f, [X(-0.5), 4.9, -2.8], [X(-0.4), 1.4, -2.7], 1.2, b, { trim: 1 }).bar(f, [X(1), 4.9, -2.7], [X(0.9), 1.4, -2.6], 1, b, { trim: 1 });
        m.bar(f, [X(0), 5, 2.6], [X(0), 2, 2.5], 1.3, b);
        m.box(f, [X(0.41), 4, 0], [4.8, 0.6, 5], B.sinew).box(u, [X(0.41), 8.6, 0], [4.8, 0.6, 5], B.sinew, { piece: 'leggings' });
        m.shoe(n, s, B.wrap);
        for (const x of [-1.4, 0, 1.4]) {
            m.bar(f, [X(x), 1.5, -2.6], [X(x * 1.1), 0.6, -4.2], 1, b);
            if (t4) m.path(f, [[X(x * 1.1), 0.9, -4, 1.1], [X(x * 1.3), t5 ? 1.7 : 1.3, t5 ? -5.8 : -5.2, 0.8], [X(x * 1.4), 0.3, t5 ? -7.2 : -6.2]], B.horn);
            else if (t2) m.bar(f, [X(x * 1.1), 0.7, -4], [X(x * 1.2), 0.4, t3 ? -5.4 : -4.7], 0.8, B.tooth);
        }
        // The boot closes and climbs: a ring of bone at the ankle, plates beside the knee, embers in the cap.
        if (t2) m.box(f, [X(0.15), 2.9, -0.1], [5.5, 1, 5.8], B.pale, { trim: 1 });
        if (t3) for (const o of [-2.1, 2.5]) m.box(f, [X(o), 5.2, -1.4], [0.9, 3, 3], b, { rot: [0, 0, (o > 0 ? 8 : -4) * s], trim: 1 });
        if (t4) for (const x of [-0.9, 0.9]) m.box(f, [X(x), 5.3, -3.6], [0.8, 0.8, 0.3], B.glow);
        if (t5) for (const x of [-1.4, 0, 1.4]) m.box(f, [X(x), 1.7, -3.7], [0.8, 0.7, 0.8], B.glow);
        // A shoulder blade outside the calf.
        if (t2) m.box(f, [X(2.55), 3.9, 0], [0.7, 3.4, t3 ? 3.8 : 3.2], B.pale, { rot: [0, 0, 5 * s], trim: 1 });
        if (t4) for (const [y, l] of t5 ? [[4.8, 3.4], [2.8, 2.6]] : [[4.4, 2.2]]) m.path(f, [[X(2.3), y, 0.6, 1.1], [X(2.6 + l * 0.6), y + 0.5, 1.4, 0.7], [X(2.6 + l * 0.8), y + 1.8, 2]], B.horn);
    }
}
