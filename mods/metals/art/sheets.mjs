// Sheets to look at, big enough to judge single pixels:
//
//   node mods/metals/art/sheets.mjs <folder> <folder with the game's rocks>
//
// The rocks are the game's own pictures (stone.png and so on), taken from your own copy of the game. They aren't in this repository.
import fs from 'node:fs';
import path from 'node:path';
import { readPng } from '../../../wiki/lib/png.mjs';
import { scene } from '../../mob-affixes/art/scripts/skeleton_lib.mjs';
import { canvas } from '../../weapons/art/canvas.mjs';
import { armor } from './armor.mjs';
import { block, ingot, nugget, raw } from './items.mjs';
import { crater, craterColors, ores, places } from './ores.mjs';
import { sword } from './swords.mjs';

const [dir, rocks] = process.argv.slice(2), ink = '#F0ECE4', soft = '#B8B2AA', ground = '#4A484D', slot = '#8B8B8B';
const LINES = [['steady', ['diamond', 'netherite', 'enderite']], ['quick', ['cobalt', 'wraithsteel', 'starmetal']], ['reckless', ['bloodiron', 'wrathsteel', 'eclipse']]];
const save = (name, c) => fs.writeFileSync(path.join(dir, name), c.png());
const rock = (n) => (n === 'crater_rock' ? crater().pixels(craterColors) : new Uint8ClampedArray(readPng(fs.readFileSync(path.join(rocks, `${n}.png`)), n).data));
const through = (px, f) => { const out = new Uint8ClampedArray(px); for (let i = 0; i < out.length; i += 4) if (out[i + 3]) out.set(f(out[i], out[i + 1], out[i + 2]), i); return out; };
const gray = (r, g, b) => { const v = 0.2126 * r + 0.7152 * g + 0.0722 * b; return [v, v, v]; };
// About what a torch six blocks away leaves of a color.
const cave = (r, g, b) => [r * 0.36, g * 0.32, b * 0.27];

function grays() {
    const S = 11, w = 16 * S, list = Object.entries(places).flatMap(([m, r]) => r.map((q) => [m, q])), W = w + 26, H = 3 * (w + 10) + 70, c = canvas(5 * W + 26, 2 * H + 60, ground);
    c.text('Ores: color, gray, far from the torch', 20, 18, 4, ink);
    list.forEach(([m, q], i) => {
        const x = 20 + (i % 5) * W, y = 66 + Math.floor(i / 5) * H, base = rock(q), on = ores[m]()[0].pixels(m), all = base.map((_, k) => (on[k | 3] ? on[k] : base[k]));
        c.text(m, x, y, 2, ink);
        c.text(`in ${q.replace('_', ' ')}`, x, y + 18, 1, soft);
        [(r, g, b) => [r, g, b], gray, cave].forEach((f, k) => c.image(through(all, f), 16, 16, x, y + 32 + k * (w + 10), S));
    });
    save('2_ores_grey.png', c);
}
function all() {
    const S = 8, w = 16 * S, names = ['tin', 'bronze', 'silver', 'steel', 'enderite', 'cobalt', 'wraithsteel', 'starmetal', 'bloodiron', 'wrathsteel', 'eclipse'], W = w + 40, H = w + 14, half = 170 + 4 * W;
    const c = canvas(half * 2 + 10, 90 + 6 * H, ground);
    c.text('All items, large and at the size of a slot', 20, 18, 4, ink);
    names.forEach((m, i) => {
        const x = 20 + (i > 5 ? half : 0), y = 90 + (i % 6) * H;
        c.text(m, x, y + w / 2 - 8, 2, ink);
        [raw, ingot, nugget, block].forEach((set, k) => {
            if (i % 6 === 0) c.text(['raw', 'ingot', 'nugget', 'block'][k], x + 150 + k * W, 66, 2, soft);
            if (!set[m]) return c.text('alloy', x + 150 + k * W, y + w / 2, 1, soft);
            const px = [set[m]()].flat()[0].pixels(m);
            c.image(px, 16, 16, x + 150 + k * W, y, S);
            c.rect(x + 150 + k * W + w + 4, y, 18, 18, slot);
            c.image(px, 16, 16, x + 150 + k * W + w + 5, y + 1, 1);
        });
    });
    save('3_items.png', c);
}
function swords() {
    const S = 7, w = 32 * S, W = w + 50, c = canvas(150 + 6 * W, 90 + 3 * (w + 50), ground);
    c.text('Swords by line, common and legendary', 20, 18, 4, ink);
    LINES.forEach(([line, ms], j) => {
        const y = 84 + j * (w + 50);
        c.text(line, 16, y + w / 2, 2, ink);
        ms.forEach((m, i) => [1, 5].forEach((form, k) => {
            const x = 150 + (i * 2 + k) * W;
            c.image(sword(m, form), 32, 32, x, y, S);
            c.rect(x + w + 4, y + w - 36, 36, 36, slot);
            c.image(sword(m, form, true), 16, 16, x + w + 6, y + w - 34, 2);
            c.text(`${m} ${form === 1 ? 'common' : 'legendary'}`, x, y + w + 8, 1, soft);
        }));
    });
    save('5_swords.png', c);
}
function suits() {
    const W = 236, H = 350, c = canvas(120 + 12 * W, 90 + 3 * (H + 34), ground);
    c.text('Armor by line, front and back, common and legendary', 20, 18, 4, ink);
    LINES.forEach(([line, ms], j) => {
        const y = 80 + j * (H + 34);
        c.text(line, 8, y + H / 2, 2, ink);
        ms.forEach((m, i) => [[1, 205], [1, 20], [5, 205], [5, 20]].forEach(([form, yaw], k) => {
            const b = new Uint8ClampedArray(W * H * 4), x = 120 + (i * 4 + k) * W;
            scene(b, W, H, [{ m: armor(m, form), x: W / 2 / 7.2, pose: {} }], { yaw, pitch: 6, scale: 7.2, base: H - 14, bg: [84, 90, 101], floor: [66, 68, 70] });
            c.image(b, W, H, x, y, 1);
            if (k % 2 === 0) c.text(`${m} ${form === 1 ? 'common' : 'legendary'}`, x + 8, y + H + 6, 2, ink);
        }));
    });
    save('6_armor.png', c);
}
fs.mkdirSync(dir, { recursive: true });
grays();
all();
swords();
suits();
