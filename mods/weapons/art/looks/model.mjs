// A weapon as a block model: every pixel a box as deep as its shape says, and a viewer for it.
import { N, paint } from './pix.mjs';

/** Thickness of each pixel. Flat pictures are one deep, as the game draws item textures. */
export function depths(cells, round) {
    const at = (x, y) => (x < 0 || y < 0 || x >= N || y >= N ? null : cells[y * N + x]);
    return cells.map((c, i) => {
        if (!c) return 0;
        if (!round) return 1;
        const x = i % N, y = (i / N) | 0;
        const rim = !at(x - 1, y) || !at(x + 1, y) || !at(x, y - 1) || !at(x, y + 1);
        return rim && c.d > 2 ? c.d - 2 : c.d;
    });
}

/** Draws it turned by yaw and then tipped by pitch, centred on (cx, cy), one pixel scale wide. */
export function view(target, cells, material, { cx, cy, scale, yaw = 35, pitch = 15, round = true }) {
    const rgba = paint(cells, material), deep = depths(cells, round);
    const [a, b] = [yaw, pitch].map((v) => (v * Math.PI) / 180);
    const turn = ([x, y, z]) => {
        const x1 = x * Math.cos(a) + z * Math.sin(a), z1 = -x * Math.sin(a) + z * Math.cos(a);
        return [x1, y * Math.cos(b) - z1 * Math.sin(b), y * Math.sin(b) + z1 * Math.cos(b)];
    };
    const buffer = new Map();
    const quad = (points, color) => {
        const p = points.map(turn).map(([x, y, z]) => [cx + x * scale, cy - y * scale, z]);
        for (const [i, j, k] of [[0, 1, 2], [0, 2, 3]]) {
            const [A, B, C] = [p[i], p[j], p[k]];
            const area = (B[0] - A[0]) * (C[1] - A[1]) - (C[0] - A[0]) * (B[1] - A[1]);
            if (Math.abs(area) < 1e-6) continue;
            for (let y = Math.floor(Math.min(A[1], B[1], C[1])); y <= Math.max(A[1], B[1], C[1]); y++) {
                for (let x = Math.floor(Math.min(A[0], B[0], C[0])); x <= Math.max(A[0], B[0], C[0]); x++) {
                    const s = ((x + 0.5 - A[0]) * (C[1] - A[1]) - (C[0] - A[0]) * (y + 0.5 - A[1])) / area;
                    const t = ((B[0] - A[0]) * (y + 0.5 - A[1]) - (x + 0.5 - A[0]) * (B[1] - A[1])) / area;
                    if (s < -0.001 || t < -0.001 || s + t > 1.001) continue;
                    const z = A[2] + s * (B[2] - A[2]) + t * (C[2] - A[2]), key = y * target.width + x;
                    if (z <= (buffer.get(key) ?? -Infinity)) continue;
                    buffer.set(key, z);
                    target.put(x, y, color);
                }
            }
        }
    };
    const at = (x, y) => (x < 0 || y < 0 || x >= N || y >= N ? 0 : deep[y * N + x]);
    for (let y = 0; y < N; y++) {
        for (let x = 0; x < N; x++) {
            const d = at(x, y);
            if (!d) continue;
            const c = [...rgba.slice((y * N + x) * 4, (y * N + x) * 4 + 3)];
            const lit = (f) => c.map((v) => Math.min(255, v * f));
            const [l, r, t, u, h] = [x - 16, x - 15, 16 - y, 15 - y, d / 2];
            quad([[l, t, h], [r, t, h], [r, u, h], [l, u, h]], c);
            quad([[r, t, -h], [l, t, -h], [l, u, -h], [r, u, -h]], lit(0.6));
            if (at(x - 1, y) < d) quad([[l, t, -h], [l, t, h], [l, u, h], [l, u, -h]], lit(0.72));
            if (at(x + 1, y) < d) quad([[r, t, h], [r, t, -h], [r, u, -h], [r, u, h]], lit(0.55));
            if (at(x, y - 1) < d) quad([[l, t, -h], [r, t, -h], [r, t, h], [l, t, h]], lit(1.15));
            if (at(x, y + 1) < d) quad([[l, u, h], [r, u, h], [r, u, -h], [l, u, -h]], lit(0.45));
        }
    }
}

/** The visible faces of the model once neighbouring faces of one color rectangle are merged. */
export function faces(cells, round) {
    const deep = depths(cells, round);
    const at = (x, y) => (x < 0 || y < 0 || x >= N || y >= N ? 0 : deep[y * N + x]);
    let sides = 0;
    for (let y = 0; y < N; y++) {
        for (let x = 0; x < N; x++) {
            const d = at(x, y);
            if (d) sides += [at(x - 1, y), at(x + 1, y), at(x, y - 1), at(x, y + 1)].filter((o) => o < d).length;
        }
    }
    return { boxes: boxes(cells, round).length, sides };
}

/** Pixels of one depth merged into rectangles: [x, y, width, height, depth]. */
export function boxes(cells, round) {
    const deep = depths(cells, round), used = new Set(), out = [];
    for (let y = 0; y < N; y++) {
        for (let x = 0; x < N; x++) {
            const d = deep[y * N + x];
            const free = (i, j) => i < N && j < N && deep[j * N + i] === d && !used.has(j * N + i);
            if (!d || !free(x, y)) continue;
            let w = 1, h = 1;
            while (free(x + w, y)) w++;
            while ([...Array(w)].every((_, i) => free(x + i, y + h))) h++;
            for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) used.add((y + j) * N + x + i);
            out.push([x, y, w, h, d]);
        }
    }
    return out;
}
