// What people, their clothes and their tools are made of. A material is (face, width, height, random) =>
// (x, y) => [r, g, b, glow, opacity]. Structure is drawn, never plain noise.
export const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const DARK = [26, 20, 28], LIGHT = [250, 240, 214];
export const tone = (c, k) => (k < 1 ? mix(DARK, c, Math.max(0, k)) : mix(c, LIGHT, Math.min(1, (k - 1) * 0.8)));

/** A face as a small canvas that draw fills. */
export const paint = (draw) => (f, w, h, r) => {
    const px = Array.from({ length: w * h }, () => [0, 0, 0, 0, 1]);
    const P = {
        f, w, h, r, side: f !== 'up' && f !== 'down',
        in: (x, y) => x >= 0 && y >= 0 && x < w && y < h,
        set(x, y, c, glow = 0, a = 1) { x = Math.round(x); y = Math.round(y); if (P.in(x, y)) px[y * w + x] = [...c.slice(0, 3), glow, a]; },
        mul(x, y, k) { x = Math.round(x); y = Math.round(y); if (P.in(x, y)) { const v = px[y * w + x]; px[y * w + x] = [...tone(v.slice(0, 3), k), v[3], v[4]]; } },
        fill(g) { for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) P.set(x, y, g(x, y)); },
        /** A line that wanders. */
        walk(x, y, dx, dy, n, put, turn = 0.3) { for (let i = 0; i < n && P.in(Math.round(x), Math.round(y)); i++) { put(Math.round(x), Math.round(y), i / n); const s = r() < turn ? (r() < 0.5 ? -1 : 1) : 0; x += dx + s * Math.abs(dy); y += dy + s * Math.abs(dx); } },
        edge(lit = 1.3, low = 0.6) { if (h > 1 && P.side) for (let x = 0; x < w; x++) { P.mul(x, 0, lit); if (h > 2) P.mul(x, h - 1, low); } if (f === 'down') for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) P.mul(x, y, 0.6); },
    };
    draw(P);
    return (x, y) => px[y * w + x];
};
const patches = (P, n, lo, hi) => { const W = Math.ceil(P.w / n) + 2, g = Array.from({ length: W * (Math.ceil(P.h / n) + 2) }, () => P.r()), o = Math.floor(P.r() * n); return (x, y) => lo + (hi - lo) * g[Math.floor((y + o) / n) * W + Math.floor((x + o) / n)]; };

/** Skin: broad patches, creases with a lit lip, a few veins or bristles. */
export const skin = (base, { crease = 1, vein, bristle = 0, even = 0 } = {}) => paint((P) => {
    const { w, h, r } = P, p = patches(P, 2, 0.8, 1.12);
    P.fill((x, y) => tone(base, mix([p(x, y)], [1], even)[0] * ((x + y) & 1 ? 0.95 : 1.04)));
    for (let i = 0; i < (w * h / 30) * crease; i++) P.walk(Math.floor(r() * w), 1 + Math.floor(r() * (h - 1)), 1, 0, 2 + r() * w * 0.6, (x, y) => { P.mul(x, y, 0.64); P.mul(x, y + 1, 1.16); }, 0.2);
    if (vein) for (let i = 0; i < w * h / 60; i++) P.walk(Math.floor(r() * w), Math.floor(r() * h * 0.4), 0, 1, h * 0.6, (x, y) => P.set(x, y, mix(tone(base, 0.8), vein, 0.55)), 0.45);
    for (let i = 0; i < (w * h / 26) * bristle; i++) { const x = Math.floor(r() * w), y = Math.floor(r() * h); P.mul(x, y, 0.5); P.mul(x, y + 1, 0.72); }
    P.edge(1.12, 0.72);
});
/**
 * Heavy cloth: deep folds that lean, a seam, mended places, a stitched hem.
 * tear: how much of its height the lower edge may lose. hem: its color.
 */
export const cloth = (base, { tear = 0, hem, mend = 0.5, seam = false, fold = 1 } = {}) => paint((P) => {
    const { w, h, r } = P, ph = r() * 6, K = [1.18, 1.06, 0.88, 0.7, 0.88];
    P.fill((x, y) => tone(base, 1 + (K[((Math.floor(x + ph + y * 0.16 + Math.sin(x * 0.8 + ph) * 0.7) % 5) + 5) % 5] - 1) * fold * (P.side ? 1 : 0.5)) .map((v) => v * ((x + y) & 1 ? 0.95 : 1.04)));
    if (w > 4 && h > 5) for (let i = 0; i < (w * h / 90) * mend; i++) { const x = Math.floor(r() * (w - 3)), y = Math.floor(1 + r() * (h - 5)), k = r() < 0.5 ? 0.72 : 1.22; for (let a = 0; a < 3; a++) for (let b = 0; b < 3; b++) P.mul(x + a, y + b, k); P.set(x, y - 1, tone(base, 1.7)); P.set(x + 2, y - 1, tone(base, 1.7)); P.set(x + 3, y + 1, tone(base, 1.7)); }
    if (seam && P.side && w > 3) for (let y = 0; y < h; y++) { P.mul(w >> 1, y, 0.55); if (y % 3 === 1) P.set((w >> 1) + 1, y, tone(base, 1.6)); }
    P.edge(1.25, 0.7);
    const ends = [];
    let a = r() * tear * h;
    while (ends.length < w) { const b = r() * tear * h * (r() < 0.3 ? 0.3 : 1), k = 1 + Math.floor(r() * 3); for (let i = 1; i <= k; i++) ends.push(a + ((b - a) * i) / k); a = b; }
    if (P.side) for (let x = 0; x < w; x++) { const e = Math.floor(h - ends[x]); if (hem && h > 4) { P.set(x, e - 1, tone(hem, x % 3 ? 0.94 : 1.12)); P.mul(x, e - 2, 0.7); } if (tear) for (let y = Math.max(1, e); y < h; y++) P.set(x, y, [0, 0, 0], 0, 0); }
    if (tear && P.f === 'down') P.fill(() => [0, 0, 0]), px0(P);
});
const px0 = (P) => { for (let y = 0; y < P.h; y++) for (let x = 0; x < P.w; x++) P.set(x, y, [0, 0, 0], 0, 0); };
/** Worn leather: scuffs along the edges, a stitched seam. */
export const leather = (base = [98, 64, 44], { seam = true, stain } = {}) => paint((P) => {
    const { w, h, r } = P, p = patches(P, 3, 0.8, 1.14);
    P.fill((x, y) => tone(base, p(x, y) * ((x + 2 * y) % 3 ? 1.02 : 0.88)));
    for (let i = 0; i < w * h / 32; i++) P.walk(Math.floor(r() * w), Math.floor(r() * h), r() < 0.5 ? 1 : 0, 1, 2 + r() * 4, (x, y) => { P.mul(x, y, 0.66); P.mul(x + 1, y, 1.18); });
    if (stain) for (let i = 0; i < w * h / 34; i++) { const x = Math.floor(r() * w), y = Math.floor(h * 0.2 + r() * h * 0.6); P.walk(x, y, 0, 1, 2 + r() * h * 0.4, (a, b) => P.set(a, b, mix(tone(base, 0.8), stain, 0.6)), 0.15); }
    if (seam && w > 5 && h > 4 && P.side) for (const x of [1, w - 2]) for (let y = 0; y < h; y++) if (y % 2) P.set(x, y, tone(base, 1.55)); else P.mul(x, y, 0.6);
    P.edge(1.3, 0.58);
});
/** Metal: lit from above, scratched, rust in the low corners. */
export const metal = (base, { rust = 0, rivet = 0, bright = 1 } = {}) => paint((P) => {
    const { w, h, r } = P, p = patches(P, 3, 0.86, 1.08);
    P.fill((x, y) => tone(base, p(x, y) * (P.side ? 1.12 - 0.34 * (y / Math.max(1, h - 1)) : 1.05) * (w > 3 && x === Math.floor(w * 0.3) ? 1 + 0.2 * bright : 1)));
    for (let i = 0; i < w * h / 34; i++) P.walk(Math.floor(r() * w), Math.floor(r() * h), 1, 1, 2 + r() * 3, (x, y) => { P.mul(x, y, 1.24); P.mul(x, y + 1, 0.72); }, 0.1);
    for (let i = 0; i < (w * h / 20) * rust; i++) { const x = Math.floor(r() * w), y = Math.floor(h * 0.3 + r() * h * 0.7); P.walk(x, y, 0, 1, 1 + r() * 3, (a, b) => P.set(a, b, mix(tone(base, 0.7), [122, 66, 40], 0.7))); }
    P.edge(1.4 * bright, 0.55);
    if (P.side && w > 4) for (let y = 0; y < h; y++) { P.mul(0, y, 1.08); P.mul(w - 1, y, 0.82); }
    if (rivet && P.side && w > 4 && h > 3) for (const x of [1, w - 2]) { P.set(x, 1, tone(base, 0.45)); P.set(x, 2, tone(base, 1.4)); }
});
export const IRON = [150, 150, 156], DULL = [96, 94, 98], BLACK = [58, 54, 62], GOLD = [204, 150, 62], DIAMOND = [82, 186, 182], NETHERITE = [78, 68, 74];
export const wood = (base = [104, 74, 50], { boards = 0 } = {}) => paint((P) => {
    const { w, h, r } = P, grain = Array.from({ length: w }, () => 0.86 + r() * 0.26), n = boards || 99, k = Array.from({ length: 9 }, () => 0.86 + r() * 0.28);
    P.fill((x, y) => tone(base, grain[x] * k[Math.floor(x / n)] * ((y * 3 + x * 5) % 11 === 0 ? 0.76 : 1)));
    for (let i = 0; i < w * h / 50; i++) { const x = Math.floor(r() * w); P.walk(x, r() * h * 0.7, 0, 1, h * 0.4, (a, b) => P.mul(a, b, 0.72), 0.08); }
    if (boards && P.side) for (let x = boards; x < w; x += boards) for (let y = 0; y < h; y++) { P.mul(x, y, 0.62); P.mul(x + 1, y, 1.08); }
    P.edge(1.2, 0.6);
});
export const flat = (c, glow = 0) => paint((P) => { P.fill((x, y) => tone(c, (x + y) & 1 ? 0.93 : 1.05)); if (glow) for (let y = 0; y < P.h; y++) for (let x = 0; x < P.w; x++) P.set(x, y, tone(c, (x + y) & 1 ? 0.95 : 1.06), glow); });
export const pit = flat([20, 14, 18]);
export const bone = (base = [196, 182, 150]) => paint((P) => { P.fill((x, y) => tone(base, (x === 0 && P.w > 1 ? 1.12 : x === P.w - 1 && P.w > 1 ? 0.76 : 1) * (y % 4 === 3 ? 0.8 : 1) * (1.05 - 0.3 * (y / P.h)))); });
export const horn = paint((P) => P.fill((x, y) => tone([74, 60, 56], (y % 2 ? 0.78 : 1.12) * (x % 3 ? 1 : 1.2))));
export const rope = (base = [138, 114, 80]) => paint((P) => P.fill((x, y) => tone(base, [1.14, 0.94, 0.74][(x + y) % 3])));
/** Links seen as light and dark in turn. */
export const chain = (base = DULL) => paint((P) => P.fill((x, y) => tone(base, y % 3 === 2 ? 0.5 : (x + y) % 2 ? 1.18 : 0.92)));
/** A bottle: a pale shoulder, what is in it below, its light weak and steady. */
export const bottle = (c, glow = 0.5) => paint((P) => { const { w, h } = P; for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const full = P.f !== 'up' && y >= h * 0.34; P.set(x, y, full ? tone(c, x === 0 ? 1.4 : x === w - 1 ? 0.7 : 1.05 - 0.2 * (y / h)) : [122, 126, 120], full ? glow : 0); } if (w > 1 && P.side) P.set(0, 1, [226, 230, 214]); });
/** Letters laid over a material on one face; colors by letter: a color, or a number that lightens or darkens. */
export const mark = (mat, rows, colors, face = 'north') => (f, w, h, r) => {
    const b = mat(f, w, h, r);
    return f !== face ? b : (x, y) => { const v = b(x, y), q = colors[rows[y]?.[x]]; return q === undefined ? v : typeof q === 'number' ? [...tone(v.slice(0, 3), q), v[3] ?? 0, v[4] ?? 1] : [q[0], q[1], q[2], q[3] ?? 0, q[4] ?? 1]; };
};
/** One material above a height given in pixels from the top, another below. */
export const split = (a, at, b) => (f, w, h, r) => { const p = a(f, w, h, r), q = b(f, w, h, r); return (x, y) => (f === 'down' || (f !== 'up' && y >= at) ? q : p)(x, y); };
