// Pictures of the trims in trims.mjs, worn. node trims_sheet.mjs <out folder> <textures folder> [all, icons or a name]
// The textures folder is assets/minecraft/textures out of the game's own jar: the plain armor and the colors of the
// materials are only read from there for the picture and never kept here.
import fs from 'node:fs';
import { FACES, png } from '../../../mob-affixes/art/scripts/lib.mjs';
import { turn } from '../../../mob-affixes/art/scripts/skeleton_lib.mjs';
import { wearer } from '../../../armor/art/suit.mjs';
import { bone } from '../../../armor/art/bone.mjs';
import { canvas } from '../../../weapons/art/canvas.mjs';
import { readPng } from '../../../../wiki/lib/png.mjs';
import { TRIMS, inner, outer } from './trims.mjs';
import { template } from './trim_templates.mjs';

const [dir, assets, only] = process.argv.slice(2);
const read = (n) => { const p = readPng(fs.readFileSync(`${assets}/${n}.png`), n); return { w: p.width, h: p.height, px: p.data }; };
const palette = read('trims/color_palettes/trim_palette');

/** A trim's picture in a material, as the game mixes it. */
function dyed(px, material) {
    const to = read(`trims/color_palettes/${material}`), out = px.slice();
    for (let i = 0; i < out.length; i += 4) for (let k = 0; k < 8; k++) {
        if (out[i + 3] && [0, 1, 2].every((c) => px[i + c] === palette.px[k * 4 + c])) out.set(to.px.subarray(k * 4, k * 4 + 3), i);
    }
    return { w: 64, h: 32, px: out };
}

/** A box of the game's armor. mirrored: the left limbs use the right one's picture the other way round. */
function box(out, tex, [x, y, z], [w, h, d], grow, [u0, v0], mirrored) {
    for (const [side, f] of Object.entries(FACES)) {
        const [u, v, fw, fh] = FACES[mirrored ? { east: 'west', west: 'east' }[side] ?? side : side].r(w, h, d);
        const [a, b] = mirrored ? [u0 + u + fw, u0 + u] : [u0 + u, u0 + u + fw], c = v0 + v;
        const at = [x, y, z], size = [w, h, d];
        out.push({ tex, n: f.n, p: f.c.map((q) => q.map((t, i) => at[i] + (t - 0.5) * (size[i] + 2 * grow))), uv: [[a, c], [b, c], [b, c + fh], [a, c + fh]] });
    }
}
/** lift: how far a trim lies above the armor, so that the picture shows one of them and not a mix. */
function plain(out, one, two, lift = 0) {
    for (const s of [1, -1]) box(out, two, [2 * s, 6, 0], [4, 12, 4], 0.45 + lift, [0, 16], s < 0);
    box(out, two, [0, 18, 0], [8, 12, 4], 0.5 + lift, [16, 16]);
    for (const s of [1, -1]) box(out, one, [2 * s, 6, 0], [4, 12, 4], 0.9 + lift, [0, 16], s < 0);
    box(out, one, [0, 18, 0], [8, 12, 4], 1.01 + lift, [16, 16]);
    for (const s of [1, -1]) box(out, one, [6 * s, 18, 0], [4, 12, 4], 1 + lift, [40, 16], s < 0);
    box(out, one, [0, 28, 0], [8, 8, 8], 1 + lift, [0, 0]);
}

/** A suit of ours with the trim laid over it the way TrimMap.java does. */
function shell(out, m, one, two) {
    const tex = { w: m.tw, h: m.th, px: m.tex, glow: m.glow };
    const inside = (v, size) => Math.min(size - 0.001, Math.max(0.001, v));
    for (const { p, n, uv: [u, v, w, h], b, c } of m.quads()) {
        out.push({ tex, n, p, uv: [[u, v], [u + w, v], [u + w, v + h], [u, v + h]] });
        if (!c.trim) continue;
        const arm = b.includes('arm'), leg = /leg|shin/.test(b), head = b === 'head', left = b.endsWith('_l');
        const [bw, bh, bd, bu, bv, top] = head ? [8, 8, 8, 0, 0, 32] : arm ? [4, 12, 4, 40, 16, 24] : leg ? [4, 12, 4, 0, 16, 12] : [8, 12, 4, 16, 16, 24];
        const at = p.map((q) => {
            const s = left ? -1 : 1, x = inside((arm ? 8 : 4) - q[0] * s, bw), y = inside(top - q[1], bh), z = inside(q[2] + bd / 2, bd);
            if (Math.abs(n[1]) > 0.8 && head) return [bu + bd + x, bv + bd - z];
            if (Math.abs(n[0]) > Math.abs(n[2])) return [bu + (n[0] * s > 0 ? bd - z : bd + bw + z), bv + bd + y];
            return [bu + (n[2] < 0 ? bd + x : 2 * bd + 2 * bw - x), bv + bd + y];
        });
        out.push({ tex: c.piece === 'leggings' ? two : one, n, p: p.map((q) => q.map((t, i) => t + n[i] * 0.03)), uv: at });
    }
}

function render(quads, W, H, { yaw, pitch = 8, scale, base, bg = [84, 90, 101], dark = 0 }) {
    const q = 2, w = W * q, h = H * q, deep = new Float32Array(w * h).fill(-1e9), im = new Float32Array(w * h * 3);
    for (let i = 0; i < w * h; i++) im.set(bg, i * 3);
    const L = [0.35, 0.8, 0.5], ln = Math.hypot(...L);
    for (const { tex, n, p, uv } of quads) {
        const s = p.map((v) => { const r = turn([pitch, yaw], v); return [w / 2 + r[0] * scale * q, (base - r[1] * scale) * q, r[2]]; });
        const nv = turn([pitch, yaw], n), light = (0.5 + 0.5 * Math.max(0, (nv[0] * L[0] + nv[1] * L[1] + nv[2] * L[2]) / ln)) * (dark ? 0.35 : 1.15);
        for (const tri of [[0, 1, 2], [0, 2, 3]]) {
            const [a, b, c] = tri.map((i) => s[i]), [ua, ub, uc] = tri.map((i) => uv[i]);
            const D = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
            if (Math.abs(D) < 1e-6) continue;
            // Seen from behind too: the game doesn't cull armor, so the far side of a helmet shows through its gaps.
            for (let y = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))); y <= Math.min(h - 1, Math.max(a[1], b[1], c[1])); y++) for (let x = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))); x <= Math.min(w - 1, Math.max(a[0], b[0], c[0])); x++) {
                const X = x + 0.5, Y = y + 0.5, e1 = ((X - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (Y - a[1])) / D, e2 = ((b[0] - a[0]) * (Y - a[1]) - (X - a[0]) * (b[1] - a[1])) / D, e0 = 1 - e1 - e2;
                if (e0 < 0 || e1 < 0 || e2 < 0) continue;
                const z = e0 * a[2] + e1 * b[2] + e2 * c[2], k = y * w + x;
                if (z < deep[k]) continue;
                const o = (Math.floor(e0 * ua[1] + e1 * ub[1] + e2 * uc[1]) * tex.w + Math.floor(e0 * ua[0] + e1 * ub[0] + e2 * uc[0])) * 4;
                if (!(tex.px[o + 3] > 25)) continue;
                deep[k] = z;
                const g = tex.glow ? tex.glow[o + 3] / 255 : 0;
                for (let i = 0; i < 3; i++) im[k * 3 + i] = tex.px[o + i] * (light * (1 - g) + g * 1.05);
            }
        }
    }
    const out = new Uint8ClampedArray(W * H * 4);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
        const k = (y * W + x) * 4;
        for (let i = 0; i < 3; i++) { let sum = 0; for (let a = 0; a < q; a++) for (let b = 0; b < q; b++) sum += im[((y * q + a) * w + x * q + b) * 3 + i]; out[k + i] = sum / (q * q); }
        out[k + 3] = 255;
    }
    return out;
}

const skin = wearer(false);
skin.pack();
const own = bone(3, false);
if (!own.used) own.pack();
const plainly = Object.fromEntries(['iron', 'netherite'].map((n) => [n, [1, 2].map((l) => read(`models/armor/${n}_layer_${l}`))]));

function figure(name, armor, material) {
    const out = [], one = dyed(outer(name), armor === material ? material + '_darker' : material), two = dyed(inner(name), armor === material ? material + '_darker' : material);
    if (armor === 'own') { shell(out, own, one, two); return out; }
    const tex = { w: skin.tw, h: skin.th, px: skin.tex };
    for (const { p, n, uv: [u, v, w, h] } of skin.quads()) out.push({ tex, n, p, uv: [[u, v], [u + w, v], [u + w, v + h], [u, v + h]] });
    plain(out, ...plainly[armor]);
    plain(out, one, two, 0.04);
    return out;
}

/** The material that suits each best comes first. */
const MATERIALS = {
    morwenna: ['netherite', 'quartz', 'redstone'], celophane: ['gold', 'amethyst', 'quartz'], aveline: ['copper', 'iron', 'diamond'],
    ondine: ['quartz', 'amethyst', 'emerald'], frater: ['gold', 'iron', 'lapis'], bula: ['gold', 'quartz', 'redstone'],
};
const TITLES = { morwenna: 'Morwenna', celophane: 'Celophane', aveline: 'Aveline', ondine: 'Ondine', frater: 'Frater 474', bula: 'Bula' };
const ARMORS = [['iron', 'Iron'], ['netherite', 'Netherite'], ['own', 'Own set']];
const ink = '#ECE6DA', soft = '#B0B2BA', ground = '#26282E';
const names = Object.keys(TRIMS);

if (!only || names.includes(only)) for (const name of only ? [only] : names) {
    const W = 230, H = 420, m = MATERIALS[name], c = canvas(6 * (W + 4) + 4, 70 + m.length * (H + 34), ground);
    c.text(TITLES[name], 14, 18, 5, ink);
    m.forEach((material, i) => ARMORS.forEach(([armor, label], j) => [205, 25].forEach((yaw, k) => {
        const x = 4 + (j * 2 + k) * (W + 4), y = 70 + i * (H + 34);
        c.image(render(figure(name, armor, material), W, H, { yaw, scale: 11, base: 400 }), W, H, x, y, 1);
        c.text(`${label}, ${material}`.replace('Netherite,', 'Neth,'), x + 4, y + H + 8, 2, soft);
    })));
    fs.writeFileSync(`${dir}/trim_${name}.png`, c.png());
}
if (!only || only === 'all') {
    const W = 200, H = 370, c = canvas(names.length * (2 * W + 14) + 90, 76 + 3 * (H + 8) + 130, ground);
    names.forEach((name, i) => {
        const x = 90 + i * (2 * W + 14), material = MATERIALS[name][0];
        c.text(TITLES[name], x + W, 14, 5, ink, 0.5);
        c.text(ARMORS.some(([a]) => a === material) ? `with ${material}, on ${material} ${MATERIALS[name][1]}` : `with ${material}`, x + W, 56, 2, soft, 0.5);
        ARMORS.forEach(([armor], j) => {
            const worn = armor === material ? MATERIALS[name][1] : material;
            [205, 25].forEach((yaw, k) => c.image(render(figure(name, armor, worn), W, H, { yaw, scale: 9.7, base: 352 }), W, H, x + k * W, 76 + j * (H + 8), 1));
        });
        // As small as somebody a good few blocks away.
        ARMORS.forEach(([armor], j) => [205, 25].forEach((yaw, k) => c.image(render(figure(name, armor, armor === material ? MATERIALS[name][1] : material), 66, 116, { yaw, scale: 3, base: 110 }), 66, 116, x + (j * 2 + k) * 66, 76 + 3 * (H + 8), 1)));
    });
    ARMORS.forEach(([, label], j) => [...label.split(' ')].forEach((word, k) => c.text(word.slice(0, 9), 4, 250 + j * (H + 8) + k * 18, word.length > 7 ? 1.5 : 2, soft)));
    c.text('Far', 4, 76 + 3 * (H + 8) + 50, 2, soft);
    fs.writeFileSync(`${dir}/trims_all.png`, c.png());
}
if (!only || only === 'icons') {
    const c = canvas(names.length * 250 + 20, 420, ground);
    names.forEach((name, i) => {
        const x = 20 + i * 250, px = template(name);
        c.text(TITLES[name], x + 115, 14, 3, ink, 0.5);
        c.rect(x, 50, 230, 230, '#8B8B8B');
        c.image(px, 16, 16, x + 3, 53, 14);
        [['#8B8B8B', 0], ['#C6C6C6', 76], ['#1B1B20', 152]].forEach(([bg, at]) => { c.rect(x + at, 296, 72, 72, bg); c.image(px, 16, 16, x + at + 4, 300, 4); });
        ['#8B8B8B', '#C6C6C6', '#1B1B20'].forEach((bg, k) => { c.rect(x + k * 40, 380, 36, 36, bg); c.image(px, 16, 16, x + k * 40 + 2, 382, 2); });
    });
    fs.writeFileSync(`${dir}/trim_icons.png`, c.png());
}
