// A small renderer for review pictures of weapon models (#873): quads with a texture or one
// color, a depth buffer, with or without perspective. Sizes are in blocks.
//
// A quad is {p: four corners (upper left, upper right, lower right, lower left as seen from
// outside), n: its normal, and either color: [r, g, b] with glow, or uv: [u, v, w, h] with
// tex: {tw, data, glow}}.

// 3 by 4 matrices, row by row.
export const mul = (a, b) => {
    const r = [];
    for (let i = 0; i < 3; i++) for (let j = 0; j < 4; j++) r.push(a[i * 4] * b[j] + a[i * 4 + 1] * b[4 + j] + a[i * 4 + 2] * b[8 + j] + (j === 3 ? a[i * 4 + 3] : 0));
    return r;
};
export const chain = (...ms) => ms.reduce(mul);
export const move = (x, y, z) => [1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z];
export const size = (k) => [k, 0, 0, 0, 0, k, 0, 0, 0, 0, k, 0];
const rad = (deg) => (deg * Math.PI) / 180;
export const rx = (deg) => { const c = Math.cos(rad(deg)), s = Math.sin(rad(deg)); return [1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0]; };
export const ry = (deg) => { const c = Math.cos(rad(deg)), s = Math.sin(rad(deg)); return [c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0]; };
export const rz = (deg) => { const c = Math.cos(rad(deg)), s = Math.sin(rad(deg)); return [c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0]; };
export const app = (m, v) => [0, 1, 2].map((i) => m[i * 4] * v[0] + m[i * 4 + 1] * v[1] + m[i * 4 + 2] * v[2] + m[i * 4 + 3]);
export const turn = (m, v) => [0, 1, 2].map((i) => m[i * 4] * v[0] + m[i * 4 + 1] * v[1] + m[i * 4 + 2] * v[2]);
export const norm = (v) => { const l = Math.hypot(...v) || 1; return v.map((x) => x / l); };
export const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];

export const moved = (quads, m) => quads.map((q) => ({ ...q, p: q.p.map((p) => app(m, p)), n: norm(turn(m, q.n)) }));

/**
 * Carries a weapon's own space into the world: `grip` (in its units) comes to lie at `at`, its
 * length points along `to`, its front faces `face`, and a unit is `unit` blocks.
 */
export function held(grip, unit, at, to, face) {
    const y = norm(to), x = norm(cross(y, face)), z = cross(x, y);
    const basis = [x[0], y[0], z[0], at[0], x[1], y[1], z[1], at[1], x[2], y[2], z[2], at[2]];
    return chain(basis, size(unit), move(-grip[0], -grip[1], -grip[2]));
}

const CORNERS = [[0, 0], [1, 0], [1, 1], [0, 1]];
/** A box of one color between two corners, as quads. */
export function box(lo, hi, color, m = move(0, 0, 0)) {
    const at = (bits) => [0, 1, 2].map((a) => (bits[a] ? hi[a] : lo[a]));
    const out = [];
    for (let a = 0; a < 3; a++) for (const side of [0, 1]) {
        const b = (a + 1) % 3, c = (a + 2) % 3, n = [0, 0, 0];
        n[a] = side ? 1 : -1;
        const p = CORNERS.map(([s, t]) => { const bits = [0, 0, 0]; bits[a] = side; bits[b] = s; bits[c] = t; return at(bits); });
        out.push({ p, n, color });
    }
    return moved(out, m);
}

/**
 * A flat picture as the game builds a held weapon today: every pixel a box as thick as `thick`
 * says. In the weapon's space, in pixels: y along it from the grip, x across, z through. The
 * picture is drawn corner to corner, the grip at `grip` (pixels from the left and from the top).
 */
export function stack({ size: n, rgba, thick, glow, grip }) {
    const h = Math.SQRT1_2, quads = [];
    const d = (x, y) => (x < 0 || y < 0 || x >= n || y >= n ? 0 : thick[y * n + x]);
    for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
        const t = d(x, y), i = y * n + x;
        if (!t || !rgba[i * 4 + 3]) continue;
        // Right and up on the picture, from the grip.
        const corner = (px, py, z) => { const a = px - grip[0], b = grip[1] - py; return [(a - b) * h, (a + b) * h, z]; };
        const color = [...rgba.subarray(i * 4, i * 4 + 3)], lit = glow?.[i];
        const face = (pts, normal) => quads.push({ p: pts, n: normal, color, glow: lit });
        face([corner(x, y, t / 2), corner(x + 1, y, t / 2), corner(x + 1, y + 1, t / 2), corner(x, y + 1, t / 2)], [0, 0, 1]);
        face([corner(x, y, -t / 2), corner(x + 1, y, -t / 2), corner(x + 1, y + 1, -t / 2), corner(x, y + 1, -t / 2)], [0, 0, -1]);
        // Sides only where the neighbour is thinner.
        for (const [dx, dy, a, b, normal] of [
            [-1, 0, [x, y], [x, y + 1], [-h, -h, 0]], [1, 0, [x + 1, y], [x + 1, y + 1], [h, h, 0]],
            [0, -1, [x, y], [x + 1, y], [-h, h, 0]], [0, 1, [x, y + 1], [x + 1, y + 1], [h, -h, 0]],
        ]) {
            if (d(x + dx, y + dy) >= t) continue;
            face([corner(...a, t / 2), corner(...b, t / 2), corner(...b, -t / 2), corner(...a, -t / 2)], normal);
        }
    }
    return quads;
}

const SUN = norm([-0.45, 0.62, 0.72]);

/**
 * A picture of quads, RGBA with a see-through background. `view` carries the world to the camera,
 * which looks along -z. Without `lens` there is no perspective and a block is `scale` pixels. With
 * it the camera is at the view's origin and `scale` is how many pixels a block is one block away.
 * The view's origin is drawn at cx, cy.
 */
export function shot(quads, { width, height, view, scale, cx = width / 2, cy = height / 2, lens = false, fine = 3, ink = null }) {
    const w = width * fine, h = height * fine, s = scale * fine;
    const rgb = new Float32Array(w * h * 3), deep = new Float32Array(w * h).fill(-1e9), hit = new Uint8Array(w * h);
    for (const q of quads) {
        const pts = q.p.map((p) => app(view, p));
        if (lens && pts.some((p) => p[2] > -0.08)) continue;
        const n = norm(turn(view, q.n));
        // Seen from behind: lit as its other side would be.
        const towards = lens ? -(n[0] * pts[0][0] + n[1] * pts[0][1] + n[2] * pts[0][2]) : n[2];
        const flip = towards < 0 ? -1 : 1;
        const light = Math.min(1.08, 0.5 + 0.58 * Math.max(0, flip * (n[0] * SUN[0] + n[1] * SUN[1] + n[2] * SUN[2])));
        const on = pts.map((p) => {
            const k = lens ? 1 / -p[2] : 1;
            return [cx * fine + p[0] * k * s, cy * fine - p[1] * k * s, lens ? k : p[2], k];
        });
        for (const tri of [[0, 1, 2], [0, 2, 3]]) {
            const [a, b, c] = tri.map((i) => on[i]), [ua, ub, uc] = tri.map((i) => CORNERS[i]);
            const area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
            if (Math.abs(area) < 1e-9) continue;
            const y0 = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))), y1 = Math.min(h - 1, Math.ceil(Math.max(a[1], b[1], c[1])));
            const x0 = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))), x1 = Math.min(w - 1, Math.ceil(Math.max(a[0], b[0], c[0])));
            for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
                const X = x + 0.5, Y = y + 0.5;
                const e1 = ((X - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (Y - a[1])) / area;
                const e2 = ((b[0] - a[0]) * (Y - a[1]) - (X - a[0]) * (b[1] - a[1])) / area, e0 = 1 - e1 - e2;
                if (e0 < -1e-6 || e1 < -1e-6 || e2 < -1e-6) continue;
                const z = e0 * a[2] + e1 * b[2] + e2 * c[2], k = y * w + x;
                if (z <= deep[k]) continue;
                let color = q.color, glow = q.glow ? 1 : 0;
                if (q.uv) {
                    // Straight in the world, not on the screen.
                    const w0 = e0 * a[3], w1 = e1 * b[3], w2 = e2 * c[3], sum = w0 + w1 + w2;
                    const gu = (w0 * ua[0] + w1 * ub[0] + w2 * uc[0]) / sum, gv = (w0 * ua[1] + w1 * ub[1] + w2 * uc[1]) / sum;
                    const tx = q.uv[0] + Math.max(0, Math.min(q.uv[2] - 1, Math.floor(gu * q.uv[2])));
                    const ty = q.uv[1] + Math.max(0, Math.min(q.uv[3] - 1, Math.floor(gv * q.uv[3])));
                    const o = (ty * q.tex.tw + tx) * 4;
                    if (q.tex.data[o + 3] < 128) continue;
                    color = q.tex.data.subarray(o, o + 3);
                    glow = q.tex.glow[o + 3] / 255;
                }
                deep[k] = z; hit[k] = 1;
                const lit = light * (1 - glow) + 1.05 * glow;
                for (let i = 0; i < 3; i++) rgb[k * 3 + i] = Math.min(255, color[i] * lit);
            }
        }
    }
    const out = new Uint8ClampedArray(width * height * 4);
    for (let y = 0; y < height; y++) for (let x = 0; x < width; x++) {
        let n = 0; const sum = [0, 0, 0];
        for (let j = 0; j < fine; j++) for (let i = 0; i < fine; i++) {
            const k = (y * fine + j) * w + x * fine + i;
            if (!hit[k]) continue;
            n++;
            for (let c = 0; c < 3; c++) sum[c] += rgb[k * 3 + c];
        }
        if (n) out.set(ink ? [...ink, n * 2 > fine * fine ? 255 : 0] : [sum[0] / n, sum[1] / n, sum[2] / n, (n * 255) / (fine * fine)], (y * width + x) * 4);
    }
    return out;
}

/** A figure as tall as a player (1.8 blocks), its feet at the origin, facing +z. Each arm points at its hand. */
export function figure(hands) {
    const p = 1.8 / 32, skin = [186, 160, 138], cloth = [96, 100, 128], hose = [62, 60, 80];
    const part = (lo, hi, color) => box(lo.map((v) => v * p), hi.map((v) => v * p), color);
    const arm = (side, hand) => {
        const from = [6 * side * p, 22 * p, 0];
        const y = norm(from.map((v, i) => v - hand[i])), x = norm(cross(y, [0, 0, 1])), z = cross(x, y);
        const m = [x[0] * p, y[0] * p, z[0] * p, from[0], x[1] * p, y[1] * p, z[1] * p, from[1], x[2] * p, y[2] * p, z[2] * p, from[2]];
        const reach = Math.hypot(...from.map((v, i) => v - hand[i])) / p;
        return [...box([-2, -reach + 2, -2], [2, 2, 2], cloth, m), ...box([-2, -reach - 1.6, -2], [2, -reach + 2, 2], skin, m)];
    };
    return [
        part([-4, 0, -2], [-0.1, 12, 2], hose), part([0.1, 0, -2], [4, 12, 2], hose), part([-4, 12, -2], [4, 24, 2], cloth),
        part([-4, 24, -4], [4, 32, 4], skin), arm(-1, hands[0]), arm(1, hands[1]),
    ].flat();
}
