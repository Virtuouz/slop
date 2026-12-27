// Pictures of several figures side by side at true scale, straight view, a sun with a cast shadow; and pages of them
// with labels, put together by a headless browser (CHROME, and CHROME_LIBS if its libraries aren't installed).
import fs from 'node:fs';
import os from 'node:os';
import { execFileSync } from 'node:child_process';
import { png } from '../../mob-affixes/art/scripts/lib.mjs';

const D = Math.PI / 180, DAY = [218, 217, 212], NIGHT = [13, 14, 20];
export const OUT = process.env.OUT || new URL('./out/', import.meta.url).pathname;
fs.mkdirSync(OUT, { recursive: true });
const TMP = fs.mkdtempSync((process.env.WORK || os.tmpdir()) + '/occ-') + '/';
process.on('exit', () => fs.rmSync(TMP, { recursive: true, force: true }));

const view = (yaw, pitch) => {
    const c = Math.cos(yaw * D), s = Math.sin(yaw * D), C = Math.cos(pitch * D), S = Math.sin(pitch * D);
    return ([x, y, z]) => { const X = c * x + s * z, Z = -s * x + c * z; return [X, C * y - S * Z, S * y + C * Z]; };
};
const extent = (m, yaw, pitch) => {
    const V = view(yaw, pitch), P = m.quads().flatMap((q) => q.p.map(V));
    return [0, 1].flatMap((i) => [P.reduce((a, p) => Math.min(a, p[i]), 1e9), P.reduce((a, p) => Math.max(a, p[i]), -1e9)]);
};
const T = [[0, 1, 2], [0, 2, 3]];
/** items: { m, pose, x, y } with x, y where the figure's feet are on the picture. mode: day, night or black. */
export function scene(W, H, items, { pitch = 6, scale = 6, mode = 'day', q = 2, bg = mode === 'night' ? NIGHT : DAY } = {}) {
    const w = W * q, h = H * q, im = new Float32Array(w * h * 3), z = new Float32Array(w * h).fill(-1e9);
    for (let i = 0; i < w * h; i++) im.set(bg, i * 3);
    for (const { m, pose, x: ox, y: oy, yaw = 212, k: own = 1, fly } of items) {
        m.pose = pose;
        const V = view(yaw, pitch), sun = view(yaw + 38, 52), sc = scale * own * q, Q = m.quads();
        const N = 700, sm = new Float32Array(N * N).fill(-1e9), all = Q.flatMap((f) => f.p.map(sun));
        const lo = [0, 1].map((i) => all.reduce((a, p) => Math.min(a, p[i]), 1e9)), hi = [0, 1].map((i) => all.reduce((a, p) => Math.max(a, p[i]), -1e9));
        const k0 = (N - 6) / Math.max(hi[0] - lo[0], hi[1] - lo[1]), sp = (p) => { const r = sun(p); return [(r[0] - lo[0]) * k0 + 2, (r[1] - lo[1]) * k0 + 2, r[2]]; };
        const tri = (a, b, c, ww, hh, fn) => {
            const d = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
            if (Math.abs(d) < 1e-6) return;
            for (let y = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))); y <= Math.min(hh - 1, Math.max(a[1], b[1], c[1])); y++) for (let x = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))); x <= Math.min(ww - 1, Math.max(a[0], b[0], c[0])); x++) {
                const X = x + 0.5, Y = y + 0.5, e1 = ((X - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (Y - a[1])) / d, e2 = ((b[0] - a[0]) * (Y - a[1]) - (X - a[0]) * (b[1] - a[1])) / d, e0 = 1 - e1 - e2;
                if (e0 >= 0 && e1 >= 0 && e2 >= 0) fn(y * ww + x, e0, e1, e2);
            }
        };
        const texel = ({ uv, v }, t, e0, e1, e2) => {
            const U = [[0, v[0]], [1, v[0]], [1, v[1]], [0, v[1]]], [a, b, c] = t.map((i) => U[i]);
            const x = uv[0] + Math.min(uv[2] - 1, Math.floor((e0 * a[0] + e1 * b[0] + e2 * c[0]) * uv[2])), y = uv[1] + Math.min(uv[3] - 1, Math.floor((e0 * a[1] + e1 * b[1] + e2 * c[1]) * uv[3]));
            return (y * m.tw + x) * 4;
        };
        if (mode === 'day') for (const f of Q) { const s = f.p.map(sp); for (const t of T) { const [a, b, c] = t.map((i) => s[i]); tri(a, b, c, N, N, (k, e0, e1, e2) => { if (m.tex[texel(f, t, e0, e1, e2) + 3] < 128) return; const d = e0 * a[2] + e1 * b[2] + e2 * c[2]; if (d > sm[k]) sm[k] = d; }); } }
        const lit = (P) => { const r = sp(P), x = r[0] | 0, y = r[1] | 0; let n = 0; for (const [i, j] of [[0, 0], [2, 0], [0, 2], [-2, 0], [0, -2]]) { const X = x + i, Y = y + j; if (X < 0 || Y < 0 || X >= N || Y >= N || sm[Y * N + X] < r[2] + 0.7) n++; } return n / 5; };
        if (mode === 'day' && !fly) {
            const C = Math.cos(yaw * D), S = Math.sin(yaw * D), SP = Math.sin(pitch * D);
            for (let y = 0; y < h; y++) { const Z = -(oy * q - y) / sc / SP; if (Math.abs(Z) > 90) continue; for (let x = 0; x < w; x++) { const X = (x - ox * q) / sc; if (Math.abs(X) > 90) continue; const l = lit([C * X - S * Z, 0.02, S * X + C * Z]); if (l < 1) for (let i = 0; i < 3; i++) im[(y * w + x) * 3 + i] = Math.min(im[(y * w + x) * 3 + i], bg[i] * (0.78 + 0.22 * l)); } }
        }
        for (const f of Q) {
            if (V(f.n)[2] <= 0) continue;
            const s = f.p.map((v) => { const r = V(v); return [ox * q + r[0] * sc, oy * q - r[1] * sc, r[2]]; }), nv = sun(f.n)[2], up = f.n[1];
            for (const t of T) {
                const [a, b, c] = t.map((i) => s[i]), P = t.map((i) => f.p[i]);
                tri(a, b, c, w, h, (k, e0, e1, e2) => {
                    const d = e0 * a[2] + e1 * b[2] + e2 * c[2];
                    if (d <= z[k]) return;
                    const o = texel(f, t, e0, e1, e2);
                    if (m.tex[o + 3] < 128) return;
                    z[k] = d;
                    if (mode === 'black') { im[k * 3] = im[k * 3 + 1] = im[k * 3 + 2] = 18; return; }
                    const G = m.glow[o + 3] / 255;
                    let L = 0.62 + 0.12 * up;
                    if (mode === 'night') L = 0.2 + 0.06 * up + 0.05 * Math.max(0, nv);
                    else if (nv > 0) L += 0.46 * nv * lit([0, 1, 2].map((i) => e0 * P[0][i] + e1 * P[1][i] + e2 * P[2][i] + f.n[i] * 0.3));
                    for (let i = 0; i < 3; i++) im[k * 3 + i] = m.tex[o + i] * (L * (1 - G) + 1.06 * G);
                });
            }
        }
        m.pose = null;
    }
    const o = new Uint8ClampedArray(W * H * 4);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const k = (y * W + x) * 4; for (let i = 0; i < 3; i++) { let s = 0; for (let a = 0; a < q; a++) for (let b = 0; b < q; b++) s += im[((y * q + a) * w + x * q + b) * 3 + i]; o[k + i] = s / q / q; } o[k + 3] = 255; }
    return o;
}
let n = 0;
/** A row of figures on one ground line. items: { m, pose, yaw, label, gap, lift } */
export function row(items, { scale = 6, pitch = 6, gap = 10, top = 3, foot = 5, mode = 'day', yaw = 212, min = 0, show = 1, H: fixed, bg } = {}) {
    let x = gap, T0 = 0;
    const list = [], labels = [];
    for (const i of items) {
        const y = i.yaw ?? yaw;
        i.m.pose = i.pose;
        const e = extent(i.m, y, pitch);
        i.m.pose = null;
        const w = Math.max(e[1] - e[0], i.min ?? min), c = x + w / 2;
        list.push({ ...i, yaw: y, at: c - (i.mid ?? (e[0] + e[1]) / 2) });
        labels.push([i.label ?? '', c]);
        x += w + (i.gap ?? gap);
        T0 = Math.max(T0, e[3] + (i.lift ?? 0));
    }
    x += 6;
    const W = Math.ceil(x * scale), H = Math.ceil((fixed ?? T0 + top + foot) * scale);
    for (const i of list) { i.x = i.at * scale; i.y = H - (foot + (i.lift ?? 0)) * scale; }
    return save(scene(W, H, list, { pitch, scale, mode, bg }), W, H, labels.map(([t, c]) => [t, c * scale * show]), show);
}
/** One figure close up: a window around a point of it. */
export function close(m, at, { W = 420, H = 420, scale = 16, yaw = 205, pitch = 5, label = '', mode = 'day', pose } = {}) {
    const c = view(yaw, pitch)(at);
    return save(scene(W, H, [{ m, pose, yaw, x: W / 2 - c[0] * scale, y: H / 2 + c[1] * scale, fly: true }], { pitch, scale, mode }), W, H, [[label, W / 2]], 1);
}
const save = (px, W, H, lab, show) => { const f = `${TMP}${n++}.png`; fs.writeFileSync(f, png(W, H, px)); return { f, W: W * show, H: H * show, lab, px, w: W, h: H }; };
/** rows: { head, note, strips } from top to bottom. A strip may have a cap: text below it, cap of the row its height. */
export function page(name, title, note, rows, { night = false, font = 26, pad = 18 } = {}) {
    const wide = Math.max(1200, ...rows.map((r) => (r.strips ?? []).reduce((s, p) => s + p.W + pad, pad)));
    let y = 84 + note.length * 34 + 10, html = note.map((t, i) => `<p style="left:28px;top:${84 + i * 34}px">${t}</p>`).join('');
    for (const r of rows) {
        if (r.head) { html += `<h2 style="left:28px;top:${y + 14}px">${r.head}</h2>`; y += 62; }
        for (const t of r.note ?? []) { html += `<p style="left:28px;top:${y}px">${t}</p>`; y += 34; }
        if (!r.strips) continue;
        const sum = r.strips.reduce((s, p) => s + p.W + pad, -pad), h = Math.max(...r.strips.map((p) => p.H)), lines = Math.max(...r.strips.flatMap((p) => p.lab.map((l) => (l[0] ? l[0].split('<br>').length : 0))));
        let x = Math.round((wide - sum) / 2);
        for (const p of r.strips) {
            html += `<img src="file://${p.f}" style="left:${x}px;top:${y + h - p.H}px;width:${p.W}px;height:${p.H}px">`;
            for (const [t, c] of p.lab) html += `<div style="left:${x + c - 300}px;top:${y + h + 6}px">${t}</div>`;
            x += p.W + pad;
        }
        y += h + lines * font * 1.25 + 14;
        if (r.strips.some((p) => p.cap)) {
            x = Math.round((wide - sum) / 2);
            for (const p of r.strips) { if (p.cap) html += `<section style="left:${x + 6}px;top:${y}px;width:${p.W - 12}px">${p.cap}</section>`; x += p.W + pad; }
            y += r.cap ?? 190;
        }
        y += 8;
    }
    const H = Math.ceil(y + 10), css = (c) => `rgb(${c})`;
    fs.writeFileSync(TMP + 'page.html', `<!DOCTYPE html><meta charset=utf-8><style>body{margin:0;background:${css(night ? NIGHT : DAY)};color:${night ? '#e8e4da' : '#1c1a1c'};font:600 ${font}px/1.25 "DejaVu Sans",Arial,sans-serif}img{image-rendering:pixelated}img,div,h1,h2,p{position:absolute;margin:0;white-space:nowrap}section{position:absolute;font-size:23px;font-weight:400;line-height:1.3}section i{font-style:italic;font-size:1em}section b{display:block;font-size:34px;margin-bottom:4px}div{width:600px;text-align:center}h1{left:26px;top:18px;font-size:46px}h2{font-size:34px}p{font-size:25px;font-weight:400}b{font-weight:700}i{font-style:normal;font-weight:400;font-size:.86em}</style><h1>${title}</h1>${html}`);
    execFileSync(process.env.CHROME || 'chrome-headless-shell', ['--no-sandbox', '--disable-gpu', '--hide-scrollbars', '--allow-file-access-from-files', `--user-data-dir=${TMP}chrome`, `--window-size=${Math.ceil(wide)},${H}`, '--screenshot=' + OUT + name, 'file://' + TMP + 'page.html'], { stdio: 'ignore', env: { ...process.env, ...(process.env.CHROME_LIBS ? { LD_LIBRARY_PATH: process.env.CHROME_LIBS } : {}) } });
    console.log(OUT + name, Math.ceil(wide), H);
}
