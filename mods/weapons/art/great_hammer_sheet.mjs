// The drafts of the large hammer (#864), as files of the kind the game reads, and a sheet of them:
//
//   node mods/weapons/art/great_hammer_sheet.mjs
//
// It writes mods/weapons/art/drafts/great_hammer/ (steel in the folder itself, bone and arcane in
// folders of their own, as weapon_looks has them) and build/review/hammer-models.png. The sheet is
// made from the written files alone: every pixel a box as thick as the thickness file says, which
// is how WeaponModel.java builds a weapon.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { readPng } from '../../../wiki/lib/png.mjs';
import { canvas, encode } from './canvas.mjs';
import { cells, paint, tinted } from './kit.mjs';
import * as great from './great_hammer.mjs';

const here = path.dirname(url.fileURLToPath(import.meta.url));
const drafts = path.join(here, 'drafts/great_hammer');
const review = path.join(here, '../../../build/review');
const F = great.FIELD, families = ['metal', 'bone', 'arcane'];
const folder = (family) => (family === 'metal' ? '' : family + '/');

/** Deep maps use 16 gray levels per pixel, the rim of thick shapes rounded. */
function depth(grid, size) {
    const at = (x, y) => (x < 0 || y < 0 || x >= size || y >= size ? null : grid[y * size + x]);
    const out = new Uint8ClampedArray(size * size * 4);
    grid.forEach((c, i) => {
        if (!c) return;
        const x = i % size, y = (i / size) | 0;
        const rim = !at(x - 1, y) || !at(x + 1, y) || !at(x, y - 1) || !at(x, y + 1);
        const d = (rim && c.d > 2 ? c.d - 2 : c.d) * 16;
        out.set([d, d, d, 255], i * 4);
    });
    return out;
}

export function write() {
    fs.rmSync(drafts, { recursive: true, force: true });
    const save = (file, size, pixels) => {
        fs.mkdirSync(path.dirname(path.join(drafts, file)), { recursive: true });
        fs.writeFileSync(path.join(drafts, file), encode(size, size, pixels));
    };
    const part = (name, shapes, head) => {
        const big = great.placed(shapes, head), small = great.slotted(shapes, head ? 1 : 1.5);
        save(`${name}.png`, F, paint(big, F, F));
        save(`${name}_depth.png`, F, depth(cells(big, F, F), F));
        save(`${name}_icon.png`, 16, paint(small, 16));
    };
    // The chosen head and the haft have a slot icon for each of the five forms, side by side.
    const icons = (name, forms) => {
        const strip = new Uint8ClampedArray(80 * 16 * 4);
        forms.forEach((shapes, form) => {
            const px = paint(great.slotted(shapes, name.endsWith('haft') ? 1.5 : 1), 16);
            for (let y = 0; y < 16; y++) strip.set(px.subarray(y * 64, y * 64 + 64), (y * 80 + form * 16) * 4);
        });
        fs.writeFileSync(path.join(drafts, `${name}_icon.png`), encode(80, 16, strip));
    };
    for (const family of families) {
        for (const [letter, draft] of Object.entries(great.head)) part(`${folder(family)}great_hammer_${letter}`, draft[family](), true);
        part(`${folder(family)}great_haft`, great.handle[family](), false);
        icons(`${folder(family)}great_hammer_c`, great.slots.head[family]);
        icons(`${folder(family)}great_haft`, great.slots.handle[family]);
        // Where the rear hand rests.
        const grip = +((great.SOCKET + great.HANDS.rear) * Math.SQRT1_2).toFixed(2);
        fs.writeFileSync(path.join(drafts, `${folder(family)}great_haft.json`), JSON.stringify({ grip: [grip, F - grip], deep: true }) + '\n');
    }
}

// From here on only the written files are read.
const colors = { metal: ['#B4B6C0', '#683A28'], bone: ['#E6D8B4'], arcane: ['#3F63C8'] };
const file = (name) => readPng(fs.readFileSync(path.join(drafts, name)), name);
/** Haft, then head on top, in a material's colors: {size, rgba, thick, glow}. */
function weapon(letter, family, end = '') {
    const layers = [`great_haft`, `great_hammer_${letter}`].map((name) => folder(family) + name);
    const size = end ? 16 : F, rgba = new Uint8ClampedArray(size * size * 4), thick = new Uint8Array(size * size), glow = new Uint8Array(size * size);
    for (const name of layers) {
        // An icon may hold the five forms side by side. The first is the plain one.
        const read = file(`${name}${end}.png`), raw = new Uint8ClampedArray(size * size * 4);
        for (let y = 0; y < size; y++) raw.set(read.data.subarray(y * read.width * 4, (y * read.width + size) * 4), y * size * 4);
        const picture = tinted(raw, ...colors[family]);
        const deep = end ? null : file(`${name}_depth.png`).data;
        for (let i = 0; i < size * size; i++) {
            if (raw[i * 4 + 3] < 128) continue;
            rgba.set(picture.subarray(i * 4, i * 4 + 4), i * 4);
            thick[i] = deep ? Math.max(1, deep[i * 4] >> 4) : 2;
            glow[i] = raw[i * 4] === raw[i * 4 + 2] && !raw[i * 4 + 1] ? 1 : 0;
        }
    }
    return { size, rgba, thick, glow };
}

// A small renderer: flat quads, no perspective, a depth buffer, light from the upper left.
const mul = (m, [x, y, z]) => [m[0] * x + m[1] * y + m[2] * z, m[3] * x + m[4] * y + m[5] * z, m[6] * x + m[7] * y + m[8] * z];
const times = (a, b) => [0, 1, 2].flatMap((r) => [0, 1, 2].map((c) => a[r * 3] * b[c] + a[r * 3 + 1] * b[c + 3] + a[r * 3 + 2] * b[c + 6]));
const rad = (deg) => (deg * Math.PI) / 180;
const turnY = (deg) => { const c = Math.cos(rad(deg)), s = Math.sin(rad(deg)); return [c, 0, s, 0, 1, 0, -s, 0, c]; };
const turnX = (deg) => { const c = Math.cos(rad(deg)), s = Math.sin(rad(deg)); return [1, 0, 0, 0, c, -s, 0, s, c]; };
const LIGHT = [-0.36, 0.6, 0.715];

/** Boxes from eight corners: [x0 or x1][y0 or y1][z0 or z1] as bits 4, 2, 1. */
const FACES = [[0, 1, 3, 2], [4, 6, 7, 5], [0, 4, 5, 1], [2, 3, 7, 6], [0, 2, 6, 4], [1, 5, 7, 3]];
const box = (corners, color, glow = 0, faces = FACES) => faces.map((f) => ({ p: f.map((i) => corners[i]), color, glow }));
const corners = (lo, hi, to = (p) => p) => [...Array(8)].map((_, i) => to([i & 4 ? hi[0] : lo[0], i & 2 ? hi[1] : lo[1], i & 1 ? hi[2] : lo[2]]));

/**
 * The weapon as quads in its own space, in pixels: x across (the front face at +x), y from the
 * butt up the haft, z its thickness.
 */
function model({ size, rgba, thick, glow }) {
    const quads = [], butt = great.SOCKET - great.LENGTH + great.HEAD, h = Math.SQRT1_2;
    const d = (x, y) => (x < 0 || y < 0 || x >= size || y >= size ? 0 : thick[y * size + x]);
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
        const t = d(x, y);
        if (!t) continue;
        const i = y * size + x, color = [...rgba.subarray(i * 4, i * 4 + 3)];
        const to = ([px, py, z]) => [(px - py) * h, (px + py) * h - butt, z];
        const c = corners([x, size - y - 1, -t / 2], [x + 1, size - y, t / 2], to);
        // Sides only where the neighbour is thinner. In corner bits: x is 4, y is 2.
        const sides = [[d(x - 1, y), 4, 0], [d(x + 1, y), 4, 4], [d(x, y + 1), 2, 0], [d(x, y - 1), 2, 2]];
        const shown = FACES.filter((f) => {
            const same = (bit) => f.every((n) => (n & bit) === (f[0] & bit));
            if (same(1)) return true;
            return sides.some(([near, bit, value]) => near < t && same(bit) && (f[0] & bit) === value);
        });
        quads.push(...box(c, color, glow[i], shown));
    }
    return quads;
}
const moved = (quads, m, [x, y, z] = [0, 0, 0]) => quads.map((q) => ({ ...q, p: q.p.map((p) => { const r = mul(m, p); return [r[0] + x, r[1] + y, r[2] + z]; }) }));

/** Draws quads on the canvas so that the world's origin lies at x, y. Twice as fine, then halved. */
function render(c, quads, view, scale, x, y, ink) {
    const s = scale * 2, pts = quads.map((q) => q.p.map((p) => mul(view, p)));
    let x0 = 1e9, x1 = -1e9, y0 = 1e9, y1 = -1e9;
    for (const q of pts) for (const p of q) { x0 = Math.min(x0, p[0]); x1 = Math.max(x1, p[0]); y0 = Math.min(y0, -p[1]); y1 = Math.max(y1, -p[1]); }
    const left = Math.floor(x0 * scale) * 2 - 2, top = Math.floor(y0 * scale) * 2 - 2;
    const w = (Math.ceil((x1 - x0) * scale) + 4) * 2, h = (Math.ceil((y1 - y0) * scale) + 4) * 2;
    const rgb = new Float32Array(w * h * 3), far = new Float32Array(w * h).fill(-1e9), hit = new Uint8Array(w * h);
    pts.forEach((q, n) => {
        const a = q[0], b = q[1], e = q[3];
        const ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = e[0] - a[0], vy = e[1] - a[1], vz = e[2] - a[2];
        let nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
        const len = Math.hypot(nx, ny, nz) || 1, flip = nz < 0 ? -1 : 1;
        nx *= flip / len; ny *= flip / len; nz *= flip / len;
        const lit = quads[n].glow ? 1.05 : Math.min(1.1, (0.56 + 0.44 * Math.max(0, nx * LIGHT[0] + ny * LIGHT[1] + nz * LIGHT[2])) / 0.875);
        const color = quads[n].color.map((v) => Math.min(255, v * lit));
        for (const tri of [[q[0], q[1], q[2]], [q[0], q[2], q[3]]]) {
            const [[ax, ay, az], [bx, by, bz], [cx, cy, cz]] = tri.map((p) => [p[0] * s - left, -p[1] * s - top, p[2]]);
            const area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
            if (Math.abs(area) < 1e-9) continue;
            for (let py = Math.max(0, Math.floor(Math.min(ay, by, cy))); py <= Math.min(h - 1, Math.ceil(Math.max(ay, by, cy))); py++) {
                for (let px = Math.max(0, Math.floor(Math.min(ax, bx, cx))); px <= Math.min(w - 1, Math.ceil(Math.max(ax, bx, cx))); px++) {
                    const fx = px + 0.5, fy = py + 0.5;
                    const w0 = ((bx - fx) * (cy - fy) - (by - fy) * (cx - fx)) / area, w1 = ((cx - fx) * (ay - fy) - (cy - fy) * (ax - fx)) / area, w2 = 1 - w0 - w1;
                    if (w0 < -1e-6 || w1 < -1e-6 || w2 < -1e-6) continue;
                    const z = w0 * az + w1 * bz + w2 * cz, k = py * w + px;
                    if (z <= far[k]) continue;
                    far[k] = z; hit[k] = 1;
                    rgb.set(color, k * 3);
                }
            }
        }
    });
    for (let py = 0; py < h; py += 2) for (let px = 0; px < w; px += 2) {
        let n = 0; const sum = [0, 0, 0];
        for (const k of [py * w + px, py * w + px + 1, (py + 1) * w + px, (py + 1) * w + px + 1]) {
            if (!hit[k]) continue;
            n++;
            for (let i = 0; i < 3; i++) sum[i] += rgb[k * 3 + i];
        }
        if (n) c.put(x + (left + px) / 2, y + (top + py) / 2, ink ?? sum.map((v) => v / n), ink ? (n > 1 ? 255 : 0) : n * 63.75);
    }
}

// A figure the size of a player, 30 pixels tall as the game draws one. x is its left, z its front.
const P = 0.9375, skin = [186, 160, 138], cloth = [108, 112, 140], hose = [70, 68, 88];
function figure(hands) {
    const part = (lo, hi, color) => box(corners(lo.map((v) => v * P), hi.map((v) => v * P)), color);
    const arm = (side, hand) => {
        // The arm hangs from its shoulder and points at its hand.
        const from = [6 * side * P, 22 * P, 0], down = hand.map((v, i) => v - from[i]), len = Math.hypot(...down);
        const y = down.map((v) => -v / len), xr = [y[1], -y[0], 0], xl = Math.hypot(...xr) || 1, x = xr.map((v) => v / xl);
        const z = [x[1] * y[2] - x[2] * y[1], x[2] * y[0] - x[0] * y[2], x[0] * y[1] - x[1] * y[0]];
        const to = (p) => [0, 1, 2].map((i) => from[i] + (x[i] * p[0] + y[i] * p[1] + z[i] * p[2]) * P);
        return [...box(corners([-2, -8, -2], [2, 2, 2], to), cloth), ...box(corners([-2, -10.4, -2], [2, -8, 2], to), skin)];
    };
    return [
        part([-4, 0, -2], [-0.1, 12, 2], hose), part([0.1, 0, -2], [4, 12, 2], hose), part([-4, 12, -2], [4, 24, 2], cloth),
        part([-4, 24, -4], [4, 32, 4], skin), arm(1, hands[0]), arm(-1, hands[1]),
    ].flat();
}

// Upright before the figure, the faces fore and aft: the weapon's x to the front, its z to the right.
const UPRIGHT = [0, 0, -1, 0, 1, 0, 1, 0, 0], FRONT = [0, 5, 9];
// Across the body, the butt at the left hip and the head over the right shoulder.
const LEAN = 35, sl = Math.sin(rad(LEAN)), cl = Math.cos(rad(LEAN));
const PORT = [-cl, -sl, 0, -sl, cl, 0, 0, 0, -1], HIP = [6, 9, 5];
const along = (at, d) => [at[0] - sl * d, at[1] + cl * d, at[2]];

const night = '#221F28', ground = '#5F5D66', panel = '#4A4853', paper = '#F0ECE4', brass = '#D7B56D', dim = '#B9B4C2', slot = '#8B8B8B';
// Right hand at rest, standard 70 degree vertical field of view. The hammer model rotates
// about the grip after WeaponModel moves it to (-.28, -.28). No third-person multiplier.
function firstPerson(c, steel, top) {
    const { grip } = JSON.parse(fs.readFileSync(path.join(drafts, 'great_haft.json')));
    const { rotation, translation, scale } = JSON.parse(fs.readFileSync(
        path.join(here, '../src/main/resources/assets/slop_weapons/models/item/hammer.json'),
    )).display.firstperson_righthand;
    const a = rad(rotation[2]), co = Math.cos(a), si = Math.sin(a);
    const turn = times(turnY(rotation[1]), [co, -si, 0, si, co, 0, 0, 0, 1]);
    const butt = great.SOCKET - great.LENGTH + great.HEAD;
    const project = ([across, along, z]) => {
        const x = (along + butt + across) * Math.SQRT1_2 - grip[0];
        const y = (along + butt - across) * Math.SQRT1_2 - (F - grip[1]);
        const local = [x / F - 0.28, y / F - 0.28, z / F].map((v, i) => v * scale[i]);
        const [u, v, w] = mul(turn, local).map((v, i) => v + translation[i] / 16 + [0.56, -0.52, -0.72][i]);
        return [-u / w, -v / w, -1 / w];
    };
    const frame = canvas(512, 288, '#82909C');
    frame.rect(0, 144, 512, 144, '#545A55');
    frame.rect(250, 144, 13, 1, paper);
    frame.rect(256, 138, 1, 13, paper);
    render(frame, steel.map(q => ({ ...q, p: q.p.map(project) })), turnY(0), 144 / Math.tan(rad(35)), 256, 144);
    c.image(readPng(frame.png(), 'view').data, 512, 288, 2580, top, 1);
}

function sheet() {
    const W = 3112, TOP = 96, BAND = 500, c = canvas(W, TOP + 3 * BAND, ground);
    c.rect(0, 0, W, TOP, night);
    c.text('Large hammer  /  three heads to choose from', 28, 18, 5, paper);
    c.text('2.5 blocks butt to crown, 1.75 blocks face to face, 40 x 28 pixels at 16 a block. Rendered from the draft files, each pixel a box as thick as its thickness file says.', 28, 68, 2, dim);
    const quarter = times(turnX(18), turnY(-42)), above = turnX(90);
    const profile = turnY(90), behind = times(turnX(14), turnY(180));
    // The part of the picture that is drawn on, the grip at its lower left.
    const CUT = 46;
    const drawn = ({ rgba }) => {
        const out = new Uint8ClampedArray(CUT * CUT * 4);
        for (let j = 0; j < CUT; j++) out.set(rgba.subarray(((F - CUT + j) * F) * 4, ((F - CUT + j) * F + CUT) * 4), j * CUT * 4);
        return out;
    };
    Object.entries(great.head).forEach(([letter, draft], row) => {
        const y = TOP + row * BAND;
        c.rect(0, y, W, 52, '#38333F');
        c.text(`${letter}  /  ${draft.words}`, 28, y + 12, 4, brass);
        const steel = model(weapon(letter, 'metal')), S = 7, base = y + 452, label = y + 68;
        const head = (words, x) => c.text(words, x, label, 2, paper, 0.5);

        head('Steel, side, as it is drawn', 190);
        c.image(drawn(weapon(letter, 'metal')), CUT, CUT, 28, y + 108, 7);
        head('Three-quarter', 520);
        render(c, steel, quarter, S, 520, base - 20);
        head('From above', 780);
        render(c, steel, above, S, 780, y + 148);
        c.text('Edge on', 780, y + 215, 2, paper, 0.5);
        render(c, steel, profile, 5, 780, base);
        head('First person / at rest / 70 degrees', 2836);
        firstPerson(c, steel, y + 120);

        // Held upright, seen from the figure's right, with the frame of the decided size.
        const X = 1010, s = 5;
        head('Held, frame 2.5 x 1.75 blocks', X + 50);
        c.rect(X - 70, base, 280, 2, night);
        for (let block = 1; block <= 3; block++) {
            c.rect(X - 70, base - block * 16 * s, 12, 1, dim);
            c.text(`${block}`, X - 86, base - block * 16 * s - 3, 1, dim);
        }
        const hands = [[0.6, 15, 8], [-0.6, 22, 8]];
        render(c, [...figure(hands), ...moved(steel, UPRIGHT, FRONT)], profile, s, X, base);
        const fx = X + (FRONT[2] - great.ACROSS / 2) * s, fy = base - (FRONT[1] + great.LENGTH) * s, fw = great.ACROSS * s, fh = great.LENGTH * s;
        for (const [a, b, w, h] of [[fx, fy, fw, 1], [fx, fy + fh, fw, 1], [fx, fy, 1, fh], [fx + fw, fy, 1, fh + 1]]) c.rect(a, b, w, h, brass);

        // From behind and a little above, as the third-person camera sees it, and its outline alone.
        const B = 1400;
        head('From behind, and its outline', B + 50);
        const carried = [...figure([along(HIP, 6), along(HIP, 22)]), ...moved(steel, PORT, HIP)];
        c.rect(B - 150, base, 260, 2, night);
        render(c, carried, behind, s, B - 20, base);
        c.rect(B + 150, y + 300, 120, 130, dim);
        render(c, carried, behind, 2, B + 222, y + 420, [20, 17, 26]);

        // Bone and arcane.
        families.slice(1).forEach((family, i) => {
            const x = 1700 + i * 370, w = weapon(letter, family);
            head(family, x + 170);
            c.image(drawn(w), CUT, CUT, x, y + 150, 4);
            render(c, model(w), quarter, 4, x + 270, base - 90);
        });

        // In a slot: three times its size and as it is.
        head('16 pixels', 2480);
        families.forEach((family, i) => {
            const small = weapon(letter, family, '_icon').rgba, top = y + 104 + i * 124;
            c.rect(2430, top, 52, 52, slot);
            c.image(small, 16, 16, 2432, top + 2, 3);
            c.rect(2500, top + 17, 18, 18, slot);
            c.image(small, 16, 16, 2501, top + 18, 1);
            c.text(family, 2476, top + 60, 1, dim, 0.5);
        });
    });
    fs.mkdirSync(review, { recursive: true });
    fs.writeFileSync(path.join(review, 'hammer-models.png'), c.png());
}

if (process.argv[1] === url.fileURLToPath(import.meta.url)) {
    write();
    sheet();
}
