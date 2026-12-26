// Rift: the armor stays, the wearer is going. At I a peaked hood and
// tall shards of black glass. At II a mask covers half the face. At III a gray mask without
// a face, and gaps with the night behind them. At IV its arms and shins are sky. At V the mask and the chest stand open, the body is sky, and the glass
// only hovers where it should be. Outline: tall and narrow, straight upright shards, nothing curved, one side missing.
import { wearer } from './suit.mjs';
import { rift as R } from './looks.mjs';

export function rift(form, slim) {
    const m = wearer(slim), t2 = form >= 2, t3 = form >= 3, t4 = form >= 4, t5 = form >= 5, under = t5 ? R.sky : R.wrap, ends = t4 ? R.sky : R.wrap;
    // How far the glass stands off the body.
    const off = [0.2, 0.35, 0.6, 0.85, 1.1][form - 1];
    m.id = 'rift_' + form;
    helmet(); chest();
    for (const [n, s] of [['r', 1], ['l', -1]]) { arm(n, s); leg(n, s); }
    return m.pack();

    /** A shard: a slab with a point at one or both ends. dir 1 points up, -1 down, 0 both. */
    function shard(bn, [x, y, z], [w, h, d], { rot = [0, 0, 0], dir = 1, cut = 0, trim = 1, axis = 0 } = {}) {
        const o = { rot, pivot: [x, y, z] }, slim_ = (k) => (axis ? [w, 0, d * k] : [w * k, 0, d]);
        const part = (dy, hh, k, side) => {
            const s = slim_(k); s[1] = hh;
            const shift = (1 - k) * (axis ? d : w) * 0.5 * (cut ? 1 : -1) * side;
            m.box(bn, [x + (axis ? 0 : shift), y + dy, z + (axis ? shift : 0)], s, R.glass(cut, k < 1), { ...o, trim });
        };
        const up = dir >= 0, down = dir <= 0, tip = h * 0.2, mid = h - (up ? 2 * tip : 0) - (down ? 2 * tip : 0), at = ((down ? 1 : 0) - (up ? 1 : 0)) * tip;
        part(at, mid + 0.05, 1, 1);
        if (up) { part(at + mid / 2 + tip / 2, tip + 0.05, 0.66, 1); part(at + mid / 2 + tip * 1.5, tip, 0.33, 1); }
        if (down) { part(at - mid / 2 - tip / 2, tip + 0.05, 0.66, -1); part(at - mid / 2 - tip * 1.5, tip, 0.33, -1); }
    }

    function splinter(bn, from, dir, len, th) {
        const l = Math.hypot(...dir), at = (k) => from.map((v, i) => v + (dir[i] / l) * len * k);
        m.bar(bn, at(0), at(0.42), th, R.splinter(0)).bar(bn, at(0.42), at(0.75), th * 0.7, R.splinter(0.4)).bar(bn, at(0.75), at(1), th * 0.4, R.splinter(0.8));
    }

    function helmet() {
        const h = 'head';
        m.piece = 'helmet';
        // The hood: narrow, and drawn up to a point that falls back.
        m.box(h, [0, 32.4, 0.3], [9.2, 1.6, 9], R.hood).box(h, [0, 28.6, 4.5], [9.2, 9, 1.2], R.hood);
        for (const s of [1, -1]) {
            m.box(h, [4.5 * s, 28.4, 0.2], [1, 8.8, 8.8], R.hood);
            m.box(h, [3.5 * s, 31.4, -4.5], [2, 1.6, 0.9], R.hood);
        }
        m.box(h, [0, 33.6, 1.2], [6.6, 1.4, 6.6], R.hood).box(h, [0, 34.8, 2.4], [4, 1.6, 4.4], R.hood).box(h, [0, 35.8, 3.8], [2, 1.6, 3], R.hood);
        // Tall blades beside the hood: they make its outline at every form.
        if (!t5) for (const s of [1, -1]) shard(h, [5.2 * s, t2 ? 33 : 32.6, 0.4], [0.9, t3 ? 10 : t2 ? 9 : 8, 3.4], { dir: 1, axis: 1, cut: 1, rot: [0, 0, -7 * s] });
        // At IV splinters rise from the hood as well.
        if (t4 && !t5) for (const [x, len] of [[2.6, 7], [-2.2, 9], [0.4, 5.5]]) splinter(h, [x, 33.6, 4], [x * 0.09, 1, 0.3], len, 1.2);
        if (!t3) {
            // A band of glass across the brow, and one great shard that stands up from it.
            m.box(h, [0, 32, -5], [8.8, 1.4, 0.8], R.glass(0), { trim: 1 });
            shard(h, [0, 35, -5.4], [3.2, 8.4, 0.9], { dir: 1 });
            for (const s of [1, -1]) shard(h, [2.7 * s, 34, -5.2], [2, 5, 0.8], { dir: 1, cut: s > 0 ? 1 : 0, rot: [0, 0, -10 * s] });
            m.box(h, [0, 33, -6], [0.6, 3, 0.3], R.rim());
            if (t2) {
                // The mask has grown over one eye.
                m.box(h, [-2, 28.6, -4.9], [3.8, 6.4, 0.9], R.mask, { trim: 1 }).box(h, [-1.6, 24.8, -4.9], [2.4, 1.6, 0.8], R.mask);
                m.box(h, [-2, 28.8, -5.42], [0.5, 3.4, 0.12], R.rim());
            }
            return;
        }
        m.box(h, [0, 28.4, -4.3], [8, 8, 0.7], R.pit());
        if (!t5) {
            // Three steps in and out make it round; the slit is the only thing on it.
            m.box(h, [0, 29, -4.9], [6.6, 8.4, 1], R.mask, { trim: 1 });
            m.box(h, [0, 29.4, -5.5], [4.8, 8.8, 1], R.mask, { trim: 1 });
            m.box(h, [0, 24.4, -5.1], [4, 1.6, 1], R.mask).box(h, [0, 23.4, -5.2], [2, 1, 0.9], R.mask);
            m.box(h, [0, 29.2, -6.02], [0.8, 6, 0.12], R.rim()).box(h, [0, 29.2, -6.1], [0.35, 4.4, 0.12], R.pit());
            // At IV it is cracked right through.
            if (t4) m.path(h, [[0, 32.4, -6.05, 0.35], [-0.9, 33.4, -6.05, 0.35], [-0.5, 34.6, -6.05]], R.rim()).path(h, [[0, 26.4, -6.05, 0.35], [0.9, 25.4, -6.05, 0.35], [0.3, 23.8, -5.75]], R.rim());
            return;
        }
        // Split from brow to chin. Behind it there is no face any more.
        m.box(h, [0, 28.8, -4.8], [5.4, 9.4, 0.6], R.sky);
        for (const s of [1, -1]) {
            const o = { rot: [0, 0, -6 * s], pivot: [1.4 * s, 23, -5.4] };
            m.box(h, [3 * s, 29.4, -5.2], [2.6, 9.6, 1.4], R.mask, { ...o, trim: 1 });
            m.box(h, [1.9 * s, 29.8, -5.9], [2, 10.6, 1.1], R.mask, { ...o, trim: 1 });
            m.box(h, [1.8 * s, 24, -5.6], [1.9, 2, 1], R.mask, o).box(h, [1.4 * s, 22.6, -5.7], [1.2, 1.4, 0.9], R.mask, o);
            m.box(h, [0.8 * s, 29.4, -5.9], [0.35, 10.4, 0.9], R.rim(), o);
            m.box(h, [2.1 * s, 35.8, -5.7], [1.4, 2, 0.9], R.mask, o);
            shard(h, [5.7 * s, 33.4, 1], [0.8, 11, 3.4], { dir: 1, axis: 1, rot: [0, 0, -3 * s] });
        }
        // One pale point, where the eyes would meet.
        m.box(h, [0, 30.6, -5.3], [0.9, 0.9, 0.6], R.star()).box(h, [0, 30.6, -5.2], [0.35, 3.4, 0.4], R.star());
    }

    function chest() {
        const c = 'body', z = -2.7 - off;
        m.piece = 'chestplate';
        m.shirt(under);
        if (!t3) {
            // One large shard across, two small ones, and a crack of light in the seam.
            shard(c, [-1.4, 19.4, z], [4.4, 9.4, 0.9], { dir: -1, rot: [0, 0, 8] });
            shard(c, [2.4, 20.6, z + 0.1], [3, 6.4, 0.8], { dir: -1, cut: 1, rot: [0, 0, 8] });
            m.bar(c, [0.8, 23.2, z - 0.1], [1.5, 17.4, z - 0.1], [0.4, 0.5], R.rim());
            shard(c, [2, 15.2, z + 0.1], [2.2, 3.6, 0.7], { dir: 0, rot: [0, 0, 8] });
            for (const s of [1, -1]) {
                shard(c, [2.2 * s, 19.6, 3], [3.6, 7.4, 0.9], { dir: -1, cut: s > 0 ? 0 : 1 });
                // A high collar, open in front.
                shard(c, [3 * s, 25.6, 4.8], [3, t2 ? 7 : 5.4, 0.8], { dir: 1, cut: s > 0 ? 1 : 0, rot: [22, 0, -8 * s] });
            }
        } else {
            for (const s of [1, -1]) {
                const g = t5 ? 1 : 0.4, cut = s > 0 ? 1 : 0;
                shard(c, [(2.6 + g * 0.2) * s, 19.8, z], [3.6, 9, 1], { dir: -1, cut, rot: [0, 0, 6 * s] });
                shard(c, [(2.7 + g * 0.3) * s, 14.8, z + 0.6], [2.8, 4.6, 0.8], { dir: -1, cut, rot: [0, 0, 3 * s] });
                shard(c, [2.6 * s, 20.4, 3 + off], [2.8, 7.4, 0.9], { dir: 0, cut: 1 - cut });
                shard(c, [2 * s, 15.4, 2.8 + off], [2.2, 5, 0.8], { dir: 0, cut: 1 - cut });
                // The collar: upright shards beside and behind the neck, behind the turning head.
                shard(c, [3.4 * s, 26, 4.8 + off * 0.6], [2.4, t5 ? 9 : t4 ? 8 : 7, 0.8], { dir: 1, cut, rot: [24, 0, -5 * s] });
            }
            shard(c, [0, 26.6, 5.6 + off * 0.6], [2.6, t5 ? 11 : t4 ? 10 : 9, 0.8], { dir: 1, rot: [24, 0, 0] });
            if (t5) {
                // The tear itself, tall and narrow, its edge alight.
                m.box(c, [0, 18.8, -2.9], [2, 9.4, 0.6], R.sky);
                for (const s of [1, -1]) m.path(c, [[0.15 * s, 24, -3.2, 0.5], [1.3 * s, 21, -3.3, 0.5], [1 * s, 17.4, -3.3, 0.5], [0.1 * s, 13.4, -3.2]], R.rim());
                m.box(c, [0, 20, -3.4], [0.8, 0.8, 0.5], R.star()).box(c, [0, 20, -3.35], [0.35, 4.6, 0.35], R.star()).box(c, [0, 20, -3.35], [2.6, 0.35, 0.35], R.star());
            } else m.box(c, [0, 18.6, z + 0.2], [0.6, 8.6, 0.5], R.rim());
        }
        m.back = 1;
        if (t5) {
            // Splinters behind the back, in a tall narrow fan. They touch nothing and lean back with it.
            for (const [a, len, y, th] of [[0, 21, 22, 2.2], [15, 17, 21, 1.9], [-13, 18, 21, 1.9], [30, 11.5, 19.5, 1.6], [-28, 14, 19.5, 1.7], [-46, 8, 17.5, 1.4]]) {
                const k = (a * Math.PI) / 180;
                splinter(c, [Math.sin(k) * 7, y + Math.cos(k) * 2, 7], [Math.sin(k), Math.cos(k), 0.55], len, th);
            }
        } else if (t4) {
            for (const [a, len, y] of [[10, 14, 21], [-12, 15, 21], [30, 10, 19.5], [-32, 8, 19.5]]) {
                const k = (a * Math.PI) / 180;
                splinter(c, [Math.sin(k) * 7, y + Math.cos(k) * 2, 6.6], [Math.sin(k), Math.cos(k), 0.55], len, 1.6);
            }
        } else if (t3) for (const s of [1, -1]) splinter(c, [2.8 * s, 20.5, 5.2], [0.42 * s, 1, 0.8], s > 0 ? 9 : 6.5, 1.3);
        m.back = 0;
        m.piece = 'leggings';
        m.box(c, [0, 12.9, 0], [9, 1.4, 5], R.shroud(0));
        // A clasp of glass with light in its crack.
        if (t2) {
            for (const s of [1, -1]) shard(c, [1.7 * s, 12.6, -2.9], [2.6, 3, 0.7], { dir: -1, cut: s > 0 ? 1 : 0, rot: [0, 0, 12 * s] });
            m.box(c, [0, 12.7, -3], [0.6, 2.8, 0.5], R.rim());
        }
        // The shroud: strips, not a cape. They hang from the hips behind and leave the legs free in front.
        m.back = 1;
        const L = t5 ? 11.5 : t4 ? 10 : t3 ? 9 : t2 ? 7 : 6;
        for (const [x, k] of t3 ? [[-3.5, 0.74], [-1.3, 1], [1, 0.62], [3.3, 0.9]] : [[-2.6, 0.8], [0.2, 1], [2.8, 0.7]]) m.box('skirt_back', [x, 13.2 - (L * k) / 2, 2.9 + (x > 0 ? 0.3 : 0)], [2.1, L * k, 0.5], R.shroud(0.5));
        m.back = 0;
        if (t3) m.box('skirt_front', [-2.8, 10.4, -3.1], [2.6, 5.6, 0.5], R.shroud(0.5));
    }

    function arm(n, s) {
        const u = 'arm_' + n, f = 'forearm_' + n, { w, x, out } = m.arm, X = (v) => (x + v) * s, O = (v) => (out + v) * s;
        m.piece = 'chestplate';
        // At V one arm is sky down to the fingers.
        m.sleeve(n, s, under, ends, t5 && s < 0 ? 11.7 : undefined);
        const e = off + 0.6;
        if (s > 0 || t2) {
            shard(u, [O(e - 0.1), 22.2 + (t3 ? 1 : 0), 0], [0.9, t5 ? 10 : t3 ? 8 : 6.4, 4.4], { dir: t3 ? 0 : -1, axis: 1, cut: s > 0 ? 0 : 1, rot: [0, 0, -4 * s] });
            m.box(u, [X(0.4), 24.5 + off * 0.6, 0], [w - 0.4, 0.9, 4.4], R.glass(s > 0 ? 1 : 0), { trim: 1 });
        }
        // The right shoulder stands high; the left one is broken off.
        if (s > 0) {
            shard(u, [O(e + 0.9), 26.2, 0.4], [0.9, [7, 8.5, 10, 12, 14][form - 1], 3.2], { dir: 0, axis: 1, rot: [0, 0, -7] });
            if (t4) shard(u, [O(e + 1.8), 23, -0.6], [0.8, 8.4, 2.2], { dir: 0, axis: 1, rot: [0, 0, -11] });
        } else if (t4) for (const [dx, y, z, a] of [[2.6, 25.6, -1, 30], [3.6, 23.2, 1.2, -20], [1.8, 27.6, 1.6, 12]]) shard(u, [O(dx), y, z], [1.2, 2.4, 0.8], { dir: 0, rot: [a, 0, a] });
        if (s > 0 || t2) {
            shard(f, [O(e - 0.1), 15, 0], [0.9, t3 ? 6 : 4.8, 3.8], { dir: 0, axis: 1, cut: s > 0 ? 1 : 0 });
            if (t3) shard(f, [X(0.2), 14.8, -2.7 - off * 0.7], [w - 0.8, 4.8, 0.8], { dir: 0 });
        }
        if (t4) for (const z of [-1.4, 0, 1.4]) m.bar(f, [O(0.2), 12.6, z], [O(0.5), 9.4 + Math.abs(z) * 0.4, z * 1.15], 0.8, R.glass(0)).bar(f, [O(0.5), 9.6 + Math.abs(z) * 0.4, z * 1.15], [O(0.3), 8.4 + Math.abs(z) * 0.4, z * 1.2], 0.5, R.splinter(0.8));
    }

    function leg(n, s) {
        const u = 'leg_' + n, f = 'shin_' + n, X = (v) => (2 + v) * s, z = -2.7 - off * 0.7, cut = s > 0 ? 1 : 0;
        m.piece = 'leggings';
        m.trouser(n, s, under, ends);
        shard(u, [X(0.3), 9.5, z], [2.8, 4.8, 0.8], { dir: -1, cut });
        if (t2) shard(u, [X(2.35 + off * 0.45), 9.4, 0], [0.7, t5 ? 7 : t3 ? 5.6 : 4.8, t3 ? 3.4 : 2.6], { dir: t3 ? 0 : -1, axis: 1, rot: [0, 0, 4 * s] });
        // From III on two of them stand out at the hip like broken wings.
        if (t3) shard(u, [X(3.1 + off * 0.45), 11, 0.6], [0.7, t5 ? 6.4 : t4 ? 5.6 : 4.6, 2.2], { dir: 1, axis: 1, cut, rot: [0, 0, -16 * s] });
        m.piece = 'boots';
        // Knee and shin are one long shard on the shin; it ends high enough for a bent knee.
        shard(f, [X(0.1), t3 ? 4.6 : 3.8, z - 0.1], [2.8, t3 ? (t5 ? 7 : 6.2) : 4.6, 0.9], { dir: t3 ? 0 : -1, cut });
        if (t2) shard(f, [X(2.4 + off * 0.5), t3 ? 3.4 : 2.8, 0.4], [0.8, t3 ? 5.4 : 4.4, t3 ? 3 : 2.4], { dir: t3 ? 0 : 1, axis: 1 });
        // A splinter at each heel.
        if (t4) splinter(f, [X(1.6), 1.6, 2.9], [0.25 * s, 1, 0.6], t5 ? 6 : 4.6, 1.1);
        m.shoe(n, s, t4 ? R.sky : R.shroud(0));
        shard(f, [X(0), 1.1, -3.4 - off * 0.3], [3, 2, 0.8], { dir: 1, cut });
        // A cuff of glass at the ankle, then shards beside the knee, then light in the toes.
        if (t2) m.box(f, [X(0.15), 2.7, -3.2 - off * 0.3], [5.2, 1.1, 0.7], R.glass(cut), { trim: 1 }).box(f, [X(0.15), 2, -3.45 - off * 0.3], [4.4, 0.6, 0.5], R.rim());
        if (t3) for (const o of [-1.7, 2]) shard(f, [X(o), 5.4, z + 0.1], [1.3, 3.4, 0.8], { dir: 1, cut: o > 0 ? 1 : 0, rot: [0, 0, (o > 0 ? -14 : 10) * s] });
        if (t4 && !t5) for (const x of [-1, 1.2]) splinter(f, [X(x), 0.6, -3.4], [0.1 * s, 0.1, -1], 2.4, 0.9);
        if (t5) for (const x of [-1.2, 0.1, 1.4]) splinter(f, [X(x), 0.6, -3], [0.1 * x * s, 0.12, -1], 4.4, 1.1);
    }
}
