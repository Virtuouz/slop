// The review sheet of the greatsword drafts (#865). From the root:
//
//   node mods/weapons/art/greatsword_sheet.mjs      writes build/review/greatsword-models.png
//
// Everything on it is made from models: the drafts from greatswords.mjs, the sword and the ultra
// greatsword from the files the game reads. A model is a picture and its thickness, pixel by pixel,
// as the game builds a held weapon; here each pixel becomes a small box, seen without perspective.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { readPng } from '../../../wiki/lib/png.mjs';
import { canvas } from './canvas.mjs';
import { cells, paint, tinted } from './kit.mjs';
import * as gs from './greatswords.mjs';

const here = path.dirname(url.fileURLToPath(import.meta.url));
const looks = path.join(here, '../src/main/resources/assets/slop_weapons/weapon_looks');
const night = '#1D1B26', paper = '#F1E8D7', brass = '#E8BC84', ground = '#555768', band = '#38333F', dim = '#9A97A8';
const colors = { metal: ['#B4B6C0', '#683A28'], bone: ['#E6D8B4'], arcane: ['#3F63C8'] };
/** Blocks per pixel of a held weapon: models/item/held_weapon.json shows 16 pixels as 0.85 blocks. */
const HELD = 0.85 / 16;
const PLAYER = 1.8;

// ---- Models

/** The thickness of each pixel, as draw.mjs writes it: edges of thick shapes are rounded off. */
function thickness(grid, size) {
    const at = (x, y) => (x < 0 || y < 0 || x >= size || y >= size ? null : grid[y * size + x]);
    return grid.map((c, i) => {
        if (!c) return 0;
        const x = i % size, y = (i / size) | 0;
        const rim = !at(x - 1, y) || !at(x + 1, y) || !at(x, y - 1) || !at(x, y + 1);
        return Math.min(7, rim && c.d > 2 ? c.d - 2 : c.d);
    });
}
const made = new Map();
/** A draft as the game would hold it. */
function draft(id, blade = 'metal', haft = blade) {
    const key = `${id}/${blade}/${haft}`;
    if (!made.has(key)) {
        const shapes = gs.whole(id, blade, haft), F = gs.FIELD;
        const px = tinted(paint(shapes, F, F), ...colors[blade]);
        made.set(key, { size: F, px, deep: thickness(cells(shapes, F, F), F), grip: gs.grip(), unit: (HELD * 16 * gs.HELD_SIZE) / F });
    }
    return made.get(key);
}
const icon = (id, family) => tinted(paint(gs.slotted([...gs.handle[family](), ...gs.drafts[id].head[family]()]), 16), ...colors[family]);

/** A weapon of the game in plain steel, from its files: the handle, and the head over it. */
function game(folder, head, handle, heldSize) {
    const file = (name) => { const f = path.join(looks, folder, name); return readPng(fs.readFileSync(f), f); };
    const size = file(`${handle}.png`).height, px = new Uint8ClampedArray(size * size * 4), deep = new Array(size * size).fill(0);
    for (const part of [handle, head]) {
        const image = file(`${part}.png`), d = file(`${part}_depth.png`);
        for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
            const from = (y * image.width + x) * 4;
            if (image.data[from + 3] < 128) continue;
            px.set(image.data.subarray(from, from + 4), (y * size + x) * 4);
            deep[y * size + x] = d.data[from] / 32;
        }
    }
    const { grip } = JSON.parse(fs.readFileSync(path.join(looks, folder, `${handle}.json`)));
    return { size, px: tinted(px, ...colors.metal), deep, grip, unit: (HELD * 16 * heldSize) / size };
}
const sword = game('sword/metal', 'straight_blade', 'short_grip', 1);
const ultra = game('ultra_greatsword', 'coulter', 'long_handle', 2.685);

/** How far the point and the pommel are from the hand, and how broad it is, in blocks. */
function measure(m) {
    let far = 0, near = 0, lo = 0, hi = 0;
    const [gx, gy] = m.grip;
    for (let y = 0; y < m.size; y++) for (let x = 0; x < m.size; x++) {
        if (!m.px[(y * m.size + x) * 4 + 3]) continue;
        const dx = x + 0.5 - gx, dy = gy - (y + 0.5), u = (dx + dy) * Math.SQRT1_2, v = (dy - dx) * Math.SQRT1_2;
        far = Math.max(far, u); near = Math.min(near, u); lo = Math.min(lo, v); hi = Math.max(hi, v);
    }
    return { reach: far * m.unit, whole: (far - near) * m.unit, broad: (hi - lo) * m.unit, below: -near * m.unit };
}

// ---- A small renderer: boxes, no perspective, the camera looks along -z.

const mul = (a, b) => a.map((row) => [0, 1, 2].map((j) => row[0] * b[0][j] + row[1] * b[1][j] + row[2] * b[2][j]));
const app = (m, v) => m.map((row) => row[0] * v[0] + row[1] * v[1] + row[2] * v[2]);
const rad = (d) => (d * Math.PI) / 180;
const rx = (d) => { const c = Math.cos(rad(d)), s = Math.sin(rad(d)); return [[1, 0, 0], [0, c, -s], [0, s, c]]; };
const ry = (d) => { const c = Math.cos(rad(d)), s = Math.sin(rad(d)); return [[c, 0, s], [0, 1, 0], [-s, 0, c]]; };
const rz = (d) => { const c = Math.cos(rad(d)), s = Math.sin(rad(d)); return [[c, -s, 0], [s, c, 0], [0, 0, 1]]; };
const scale = (m, k) => m.map((row) => row.map((x) => x * k));
const add = (a, b) => a.map((x, i) => x + b[i]);
const norm = (v) => { const l = Math.hypot(...v); return v.map((x) => x / l); };
const crossed = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const SUN = norm([-0.45, 0.6, 0.75]);

function scene(width, height, ppb, ox, oy) {
    const px = new Uint8ClampedArray(width * height * 4), far = new Float32Array(width * height).fill(-1e9);
    /** A box [x0, x1, y0, y1, z0, z1] of its own space, which m and o carry to the camera's, in blocks. */
    function box(b, m, o, color, skip = 0) {
        for (let k = 0; k < 3; k++) for (let side = 0; side < 2; side++) {
            if (skip & (1 << (k * 2 + side))) continue;
            const col = (j) => [m[0][j], m[1][j], m[2][j]];
            const n = norm(col(k)).map((x) => (side ? x : -x));
            if (n[2] <= 0.01) continue;
            const i = (k + 1) % 3, j = (k + 2) % 3, at = [0, 0, 0];
            at[k] = b[k * 2 + side]; at[i] = b[i * 2]; at[j] = b[j * 2];
            const p0 = add(app(m, at), o), eu = col(i).map((x) => x * (b[i * 2 + 1] - b[i * 2])), ev = col(j).map((x) => x * (b[j * 2 + 1] - b[j * 2]));
            const nu = Math.ceil(Math.hypot(...eu) * ppb * 1.6) + 1, nv = Math.ceil(Math.hypot(...ev) * ppb * 1.6) + 1;
            const light = Math.min(1, 0.56 + 0.5 * Math.max(0, n[0] * SUN[0] + n[1] * SUN[1] + n[2] * SUN[2]));
            for (let a = 0; a < nu; a++) for (let c = 0; c < nv; c++) {
                const s = (a + 0.5) / nu, t = (c + 0.5) / nv;
                const X = Math.floor(ox + (p0[0] + eu[0] * s + ev[0] * t) * ppb), Y = Math.floor(oy - (p0[1] + eu[1] * s + ev[1] * t) * ppb);
                if (X < 0 || Y < 0 || X >= width || Y >= height) continue;
                const z = p0[2] + eu[2] * s + ev[2] * t, q = Y * width + X;
                if (z <= far[q]) continue;
                far[q] = z;
                px.set([color[0] * light, color[1] * light, color[2] * light, 255], q * 4);
            }
        }
    }
    /**
     * A weapon: its hand at `at`, its point towards `to`, its flat facing `face` (all in the world),
     * seen by `cam`. Mirrored for the off hand: the other face shows, the edge keeps its side.
     */
    function weapon(m, cam, at, to, face, mirror = false) {
        const y = norm(to), x = norm(crossed(y, face)), z = crossed(x, y);
        // From the picture's pixels to the weapon's own axes: across (the edge at +x), along, through.
        const h = Math.SQRT1_2, own = [[mirror ? -h : h, mirror ? h : -h, 0], [h, h, 0], [0, 0, 1]];
        const world = [[x[0], y[0], z[0]], [x[1], y[1], z[1]], [x[2], y[2], z[2]]];
        const M = scale(mul(cam, mul(world, own)), m.unit), o = app(cam, at), S = m.size;
        const deep = (px, py) => (px < 0 || py < 0 || px >= S || py >= S ? 0 : m.deep[py * S + px]);
        for (let py = 0; py < S; py++) for (let px_ = 0; px_ < S; px_++) {
            const d = deep(px_, py), i = (py * S + px_) * 4;
            if (!m.px[i + 3] || !d) continue;
            const X = px_ - m.grip[0], Y = m.grip[1] - py - 1;
            // Sides that a neighbour as thick covers are left out.
            const skip = (deep(px_ - 1, py) >= d ? 1 : 0) | (deep(px_ + 1, py) >= d ? 2 : 0) | (deep(px_, py + 1) >= d ? 4 : 0) | (deep(px_, py - 1) >= d ? 8 : 0);
            box([X, X + 1, Y, Y + 1, -d / 2, d / 2], M, o, m.px.subarray(i, i + 3), skip);
        }
    }
    /** A figure as tall as a player, its feet at the origin, facing +z. Returns where its hands are. */
    function figure(cam, arms = [[0, 0], [0, 0]]) {
        const p = PLAYER / 32, hands = [];
        const part = (b, color, turn = [[1, 0, 0], [0, 1, 0], [0, 0, 1]], pivot = [0, 0, 0]) => {
            const o = add(scale([pivot], p)[0], app(turn, pivot.map((x) => -x * p)));
            box(b, scale(mul(cam, turn), p), app(cam, o), color);
            return (v) => add(o, app(turn, v.map((x) => x * p)));
        };
        part([-4, 0, 0, 12, -2, 2], [58, 54, 70]); part([0, 4, 0, 12, -2, 2], [52, 48, 64]);
        part([-4, 4, 12, 24, -2, 2], [86, 80, 100]);
        part([-4, 4, 24, 32, -4, 4], [150, 140, 150]);
        [-1, 1].forEach((s, i) => {
            const [out, back] = arms[i], hand = part(s < 0 ? [-8, -4, 12, 24, -2, 2] : [4, 8, 12, 24, -2, 2], [112, 104, 124], mul(rz(s * out), rx(back)), [s * 6, 22, 0]);
            hands.push(hand([s * 6, 13.4, 0]));
        });
        return hands;
    }
    return { px, width, height, box, weapon, figure };
}

// ---- The sheet

const W = 2560, ids = Object.keys(gs.drafts);
const models = [['Sword', sword], ...ids.map((id) => [id, draft(id)]), ['Ultra', ultra]];
const sizes = Object.fromEntries(models.map(([name, m]) => [name, measure(m)]));
const n2 = (x) => x.toFixed(2);

const rows = { head: 96, design: 500, scale: 980, pair: 720, look: 440 };
const total = rows.head + 64 + 3 * rows.design + 64 + rows.scale + 64 + rows.pair + 64 + rows.look + 40;
const c = canvas(W, total, night);
c.text('Greatsword drafts', 28, 24, 6, paper);
c.text('issue 865  /  between sword and ultra greatsword  /  every picture is a model', W - 28, 36, 3, brass, 1);
c.rect(0, rows.head - 4, W, 3, brass);
let y = rows.head;
const title = (text, note = '') => {
    c.rect(0, y, W, 64, band);
    c.text(text, 28, y + 18, 4, brass);
    if (note) c.text(note, W - 28, y + 22, 3, paper, 1);
    y += 64;
};
const show = (s, x, top) => c.image(s.px, s.width, s.height, x, top, 1);

// 1. Each draft from the side and from three quarters, with its outline.
title('The three drafts', 'side  /  three quarters  /  outline  /  point to the right, edge down');
ids.forEach((id, i) => {
    const m = draft(id), top = y + i * rows.design, size = sizes[id];
    c.rect(0, top, W, rows.design, i % 2 ? '#4C4E5E' : ground);
    c.text(id, 36, top + 40, 14, paper);
    c.text(gs.drafts[id].words, 36, top + 160, 3, brass);
    c.text(`hand to point ${n2(size.reach)}`, 36, top + 210, 2, paper);
    c.text(`pommel to point ${n2(size.whole)}`, 36, top + 234, 2, paper);
    c.text(`broadest ${n2(size.broad)} blocks`, 36, top + 258, 2, paper);
    const ppb = 560, flat = scene(1040, rows.design - 20, ppb, 150, 225), turned = scene(900, rows.design - 20, 420, 200, 120);
    flat.weapon(m, rx(0), [0, 0, 0], [1, 0, 0], [0, 0, 1]);
    show(flat, 330, top + 10);
    turned.weapon(m, mul(rx(22), mul(ry(-42), rz(-12))), [0, 0, 0], [1, 0, 0], [0, 0, 1]);
    show(turned, 1300, top + 10);
    c.image(m.px, m.size, m.size, W - 330, top + 90, 6, [16, 13, 20]);
});
y += 3 * rows.design;

// 2. To scale beside a player.
title('To scale', `player ${PLAYER} blocks  /  lines every half block  /  lengths in blocks, hand to point and whole`);
{
    const ppb = 300, floor = y + rows.scale - 110;
    c.rect(0, y, W, rows.scale, ground);
    for (let h = 0; h <= 5; h++) {
        c.rect(0, floor - h * ppb / 2, W, h ? 1 : 3, h ? '#6D6C7A' : night);
        if (h) c.text(`${h / 2}`, 12, floor - h * ppb / 2 - 18, 2, dim);
    }
    const s = scene(W, rows.scale, ppb, 0, rows.scale - 110);
    const columns = [330, 760, 1180, 1600, 2130];
    models.forEach(([name, m], i) => {
        const x = columns[i] / ppb + (i ? 0.25 : 0.55), size = sizes[name];
        // Upright on its pommel.
        s.weapon(m, mul(rx(4), ry(-24)), app(ry(24), [x, size.below + 0.01, 0]), [0, 1, 0], [0, 0, 1]);
        c.text(name === 'Sword' || name === 'Ultra' ? `${name}${name === 'Ultra' ? ' greatsword' : ''}` : `Draft ${name}`, columns[i] + 110, floor + 22, 3, brass, 0.5);
        c.text(`${n2(size.reach)}  /  ${n2(size.whole)}`, columns[i] + 110, floor + 56, 3, paper, 0.5);
    });
    // The figure stands at the left.
    const f = scene(420, rows.scale, ppb, 150, rows.scale - 110);
    f.figure(mul(rx(4), ry(-24)));
    show(f, 40, y);
    show(s, 0, y);
    c.text('Player', 190, floor + 22, 3, brass, 0.5);
    c.text(`${PLAYER}`, 190, floor + 56, 3, paper, 0.5);
}
y += rows.scale;

// 3. Pairs, seen from behind as the player sees them, held up with the flats to the camera: the
// most a pair can hide. Then the chosen pose of a runner.
title('A pair, from behind', 'flats to the camera, the most a pair can hide  /  off hand mirrored  /  last: trailing at a run');
{
    c.rect(0, y, W, rows.pair, ground);
    const ppb = 185, behind = mul(rx(6), ry(180));
    const cast = [...ids.map((id) => [`Draft ${id}`, draft(id)]), ['Ultra greatsword', ultra]];
    cast.forEach(([name, m], i) => {
        const wide = i === 3 ? 640 : 450, s = scene(wide, rows.pair - 60, ppb, wide / 2, rows.pair - 90);
        const hands = s.figure(behind, [[16, -24], [16, -24]]);
        [-1, 1].forEach((side, h) => s.weapon(m, behind, hands[h], [side * 0.42, 0.9, 0.12], [0, 0, -1], side > 0));
        show(s, 20 + i * 450, y + 8);
        c.text(name, 20 + i * 450 + wide / 2, y + rows.pair - 44, 3, brass, 0.5);
    });
    ids.slice(0, 1).forEach((id) => {
        const s = scene(520, rows.pair - 60, ppb, 330, rows.pair - 90), view = mul(rx(10), ry(138));
        const hands = s.figure(view, [[14, 26], [14, 26]]);
        [-1, 1].forEach((side, h) => s.weapon(draft(id), view, hands[h], [side * 0.34, -0.42, -0.84], [side, 0.25, 0], side > 0));
        show(s, 2030, y + 8);
        c.text(`Draft ${id}, trailing`, 2300, y + rows.pair - 44, 3, brass, 0.5);
    });
}
y += rows.pair;

// 4. The three looks, and the slot.
title('Metal, bone, arcane, and in a slot', 'the item picture, 48 pixels  /  slot at 16 pixels, enlarged and at its real size');
{
    c.rect(0, y, W, rows.look, ground);
    const each = W / 3, s = 5;
    ids.forEach((id, i) => {
        const x = i * each;
        if (i) c.rect(x, y + 20, 2, rows.look - 40, '#6D6C7A');
        c.text(id, x + 28, y + 24, 6, paper);
        ['metal', 'bone', 'arcane'].forEach((family, k) => {
            const left = x + 80 + k * 252;
            c.image(draft(id, family).px, gs.FIELD, gs.FIELD, left, y + 26, s);
            c.text(family, left + 120, y + 282, 2, brass, 0.5);
            const small = icon(id, family);
            c.rect(left + 40, y + 312, 76, 76, '#8B8B8B');
            c.image(small, 16, 16, left + 46, y + 318, 4);
            c.rect(left + 140, y + 340, 18, 18, '#8B8B8B');
            c.image(small, 16, 16, left + 141, y + 341, 1);
        });
    });
}

const out = path.resolve('build/review');
fs.mkdirSync(out, { recursive: true });
fs.writeFileSync(path.join(out, 'greatsword-models.png'), c.png());
for (const [name, size] of Object.entries(sizes)) console.log(name.padEnd(6), 'hand to point', n2(size.reach), ' whole', n2(size.whole), ' broad', n2(size.broad));
