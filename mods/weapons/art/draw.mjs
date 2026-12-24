// Draws every weapon picture the game uses, from the shapes in shapes.mjs:
//
//   node mods/weapons/art/draw.mjs              writes the game's files
//   node mods/weapons/art/draw.mjs sheet.png    also a sheet of all parts and tiers
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { N, moved, paint, ramp, raster } from './pix.mjs';
import { canvas, encode } from './canvas.mjs';
import { grips, lower, types } from './parts.mjs';
import * as look from './shapes.mjs';

const assets = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources/assets/slop_weapons');
const root = path.join(assets, 'weapon_looks');
fs.rmSync(root, { recursive: true, force: true });
const write = (file, data) => {
    fs.mkdirSync(path.dirname(path.join(root, file)), { recursive: true });
    fs.writeFileSync(path.join(root, file), data);
};

/** The thickness of each pixel as gray, 32 per pixel. Edges of thick shapes are rounded off. */
function depth(cells) {
    const at = (x, y) => (x < 0 || y < 0 || x >= N || y >= N ? null : cells[y * N + x]);
    const out = new Uint8ClampedArray(N * N * 4);
    cells.forEach((c, i) => {
        if (!c) return;
        const x = i % N, y = (i / N) | 0;
        const rim = !at(x - 1, y) || !at(x + 1, y) || !at(x, y - 1) || !at(x, y + 1);
        const d = Math.min(7, rim && c.d > 2 ? c.d - 2 : c.d) * 32;
        out.set([d, d, d, 255], i * 4);
    });
    return out;
}

/**
 * The three pictures of a layer, or of several side by side and one under another: the picture, the
 * small icon and the thickness. rows is a list of lists of shapes.
 */
function save(name, rows) {
    for (const [suffix, size, make] of [
        ['', N, (s) => paint(raster(s))],
        ['_icon', N / 2, (s) => paint(raster(s, N / 2, 6), true)],
        ['_depth', N, (s) => depth(raster(s))],
    ]) {
        const width = size * rows[0].length, height = size * rows.length;
        const out = new Uint8ClampedArray(width * height * 4);
        rows.forEach((row, r) => row.forEach((shapes, c) => {
            const picture = make(shapes);
            for (let y = 0; y < size; y++) {
                out.set(picture.subarray(y * size * 4, (y + 1) * size * 4), ((r * size + y) * width + c * size) * 4);
            }
        }));
        write(`${name}${suffix}.png`, encode(width, height, out));
    }
}

const pixel = (u) => [+(u * Math.SQRT1_2).toFixed(2), +(N - u * Math.SQRT1_2).toFixed(2)];

for (const [item, t] of Object.entries(types)) {
    for (const blade of [...t.blades, 'missing_blade']) {
        const shape = blade === 'missing_blade' ? look.missing.blade(item) : look.blades[blade](item);
        const placed = moved(shape, t.socket);
        save(`${item}/${blade}`, [[placed]]);
        const tiers = [1, 2, 3, 4, 5].map((tier) => look.grow({ type: item, tier, at: t.socket, blade: placed }));
        save(`${item}/growth/${blade}`, [tiers.map((g) => g.under), tiers.map((g) => g.over)]);
    }
    for (const handle of [...t.handles, 'missing_handle']) {
        const shape = handle === 'missing_handle' ? look.missing.handle(item) : look.handles[handle](item);
        const drop = lower[handle] ?? 0;
        const socket = t.socket - drop * Math.SQRT2;
        save(`${item}/${handle}`, [[moved(shape, socket)]]);
        const grip = pixel(socket - (grips[handle] ?? (item === 'hammer' ? 22 : 5)));
        write(`${item}/${handle}.json`, JSON.stringify({ grip, ...(drop ? { blade_offset: [-drop, drop] } : {}) }) + '\n');
    }
}
for (const [name, shapes] of Object.entries(look.named)) {
    save(`hammer/named/${name}`, [[shapes(types.hammer.socket)]]);
}
// The colors of our own materials. Any other takes the color in its data.
write('material/iron.json', '{ "color": "#B4B6C0", "fleck": "#683A28" }\n');
write('material/bone.json', '{ "color": "#E6D8B4" }\n');

// The plain weapon's picture, for what needs one: the particles when a weapon breaks.
const iron = ramp('#B4B6C0');
const colored = (pixels) => {
    const out = new Uint8ClampedArray(pixels);
    for (let i = 0; i < out.length; i += 4) {
        const [r, g, b, a] = out.subarray(i, i + 4);
        if (a && r === g && g === b) out.set(iron[Math.max(0, Math.min(4, Math.round((r - 40) / 50)))], i);
    }
    return out;
};
const whole = (item, blade, handle, tier) => {
    const t = types[item], at = t.socket;
    const placed = moved(look.blades[blade](item), at);
    const g = look.grow({ type: item, tier, at, blade: placed });
    const drop = (lower[handle] ?? 0) * Math.SQRT2;
    return [...moved(g.under, -drop), ...moved(look.handles[handle](item), at - drop), ...moved(placed, -drop), ...moved(g.over, -drop)];
};
for (const [item, t] of Object.entries(types)) {
    fs.writeFileSync(path.join(assets, `textures/item/${item}.png`), encode(N, N, colored(paint(raster(whole(item, t.blades[0], t.handles[0], 1))))));
}
// Solid white, which the game tints to each pixel's color.
fs.writeFileSync(path.join(assets, 'textures/item/weapon_pixel.png'), encode(16, 16, new Uint8ClampedArray(16 * 16 * 4).fill(255)));

if (process.argv[2]) {
    const c = canvas(5 * 300 + 20, 12 * 180);
    let row = 0;
    for (const [item, t] of Object.entries(types)) {
        for (const blade of t.blades) {
            for (const handle of t.handles) {
                [1, 2, 3, 4, 5].forEach((tier, col) => {
                    c.image(colored(paint(raster(whole(item, blade, handle, tier)))), N, N, col * 300 + 20, row * 180 + 10, 5);
                    const icon = colored(paint(raster(whole(item, blade, handle, tier), N / 2, 6), true));
                    c.rect(col * 300 + 190, row * 180 + 40, 68, 68, '#8B8B8B');
                    c.image(icon, 16, 16, col * 300 + 192, row * 180 + 42, 4);
                    c.rect(col * 300 + 260, row * 180 + 120, 18, 18, '#8B8B8B');
                    c.image(icon, 16, 16, col * 300 + 261, row * 180 + 121, 1);
                });
                row++;
            }
        }
    }
    fs.writeFileSync(process.argv[2], c.png());
}
