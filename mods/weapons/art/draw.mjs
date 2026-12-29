// Draws every weapon picture the game uses, from the shapes in shapes.mjs, metal.mjs and arcane.mjs:
//
//   node mods/weapons/art/draw.mjs              writes the game's files
//   node mods/weapons/art/draw.mjs sheet.png    also a sheet of all bone parts and forms
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { N, moved, paint, ramp, raster } from './pix.mjs';
import { canvas, encode } from './canvas.mjs';
import { grips, hafts, heads, kinds, lower, types } from './parts.mjs';
import * as look from './shapes.mjs';
import { cells, paint as forge, place } from './kit.mjs';
import * as arcane from './arcane.mjs';
import * as great from './great_blade.mjs';
import { built, gameBow } from './bows.mjs';
import { looseGrip, loosePair } from './limbs.mjs';
import * as metal from './metal.mjs';
import { compose } from './sheets.mjs';

const assets = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources/assets/slop_weapons');
const root = path.join(assets, 'weapon_looks');
fs.rmSync(root, { recursive: true, force: true });
const write = (file, data) => {
    fs.mkdirSync(path.dirname(path.join(root, file)), { recursive: true });
    fs.writeFileSync(path.join(root, file), data);
};

/** The thickness of each pixel as gray, 32 per pixel. Edges of thick shapes are rounded off. */
function depth(cells, size = N) {
    const at = (x, y) => (x < 0 || y < 0 || x >= size || y >= size ? null : cells[y * size + x]);
    const out = new Uint8ClampedArray(size * size * 4);
    cells.forEach((c, i) => {
        if (!c) return;
        const x = i % size, y = (i / size) | 0;
        const rim = !at(x - 1, y) || !at(x + 1, y) || !at(x, y - 1) || !at(x, y + 1);
        const d = Math.min(7, rim && c.d > 2 ? c.d - 2 : c.d) * 32;
        out.set([d, d, d, 255], i * 4);
    });
    return out;
}

// How the picture, the small icon and the thickness are made: of what grew, and of what was forged.
const grown = [
    ['', N, (s) => paint(raster(s))],
    ['_icon', N / 2, (s) => paint(raster(s, N / 2, 6), true)],
    ['_depth', N, (s) => depth(raster(s))],
];
const made = [['', N, (s) => forge(s)], ['_icon', N / 2, (s) => forge(s, N / 2)], ['_depth', N, (s) => depth(cells(s))]];
/**
 * The three pictures of a layer, or of several side by side and one under another: the picture, the
 * small icon and the thickness. rows is a list of lists of shapes.
 */
function save(name, rows, how = grown) {
    for (const [suffix, size, make] of how) {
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
        const forms = [1, 2, 3, 4, 5].map((form) => look.grow({ type: item, form, at: t.socket, blade: placed }));
        save(`${item}/growth/${blade}`, [forms.map((g) => g.under), forms.map((g) => g.over)]);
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
// Metal and arcane parts are drawn whole for each of the five forms, side by side. Their growth is
// there but empty, or the blank's would grow on them.
for (const [family, { head, handle }] of Object.entries({ metal, arcane })) {
    for (const [kind, k] of Object.entries(kinds)) {
        const at = { du: k.socket, dv: k.side ?? 0 };
        const all = (name, draw) => save(`${kind}/${family}/${name}`, [[1, 2, 3, 4, 5].map(draw)], made);
        for (const name of heads[k.head]) {
            all(name, (n) => place(head[name](n, kind), at));
            save(`${kind}/${family}/growth/${name}`, [Array(5).fill([]), Array(5).fill([])], made.slice(0, 1));
        }
        for (const name of hafts[k.handle]) {
            const drop = lower[name] ?? 0, down = drop * Math.SQRT2;
            all(name, (n) => place(handle(n, kind, name), { ...at, du: at.du - down }));
            const u = k.socket - down - k.grip + (drop ? 2 : 0), grip = [(u - at.dv) * Math.SQRT1_2, N - (u + at.dv) * Math.SQRT1_2].map((x) => +x.toFixed(2));
            write(`${kind}/${family}/${name}.json`, JSON.stringify({ grip, ...(drop ? { blade_offset: [-drop, drop] } : {}) }) + '\n');
        }
    }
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
const whole = (item, blade, handle, form) => {
    const t = types[item], at = t.socket;
    const placed = moved(look.blades[blade](item), at);
    const g = look.grow({ type: item, form, at, blade: placed });
    const drop = (lower[handle] ?? 0) * Math.SQRT2;
    return [...moved(g.under, -drop), ...moved(look.handles[handle](item), at - drop), ...moved(placed, -drop), ...moved(g.over, -drop)];
};
for (const [item, t] of Object.entries(types)) {
    // A plain one of iron, for its particles and wherever a pack shows only the texture.
    const plain = compose({ kind: item, head: t.blades[0], handle: t.handles[0], form: 1, blade: 'iron' });
    fs.writeFileSync(path.join(assets, `textures/item/${item}.png`), encode(N, N, plain));
}
// Great blades keep their full field in the hand and use the stouter drawing in a small slot.
const big = [
    ['', great.FIELD, (s) => forge(great.placed(s), great.FIELD, great.FIELD)],
    ['_icon', N / 2, (s) => forge(great.slotted(s), N / 2)],
    ['_depth', great.FIELD, (s) => depth(cells(great.placed(s), great.FIELD, great.FIELD), great.FIELD)],
];
const kind = 'ultra_greatsword';
for (const [family, handle] of Object.entries(great.handle)) {
    const folder = family === 'metal' ? kind : `${kind}/${family}`;
    const all = (name, draw) => save(`${folder}/${name}`, [[1, 2, 3, 4, 5].map(draw)], big);
    for (const [name, blade] of Object.entries(great.head)) {
        if (blade.metal && blade.bone && blade.arcane) all(name, blade[family]);
    }
    for (const name of hafts.long) {
        all(name, handle);
        const u = great.SOCKET + great.HANDS.upper;
        const grip = [(u - great.SIDE) * Math.SQRT1_2, great.FIELD - (u + great.SIDE) * Math.SQRT1_2];
        write(`${folder}/${name}.json`, JSON.stringify({ grip: grip.map((x) => +x.toFixed(2)) }) + '\n');
    }
}
const plainGreat = great.placed([...great.handle.metal(1), ...great.head.coulter.metal(1)]);
// Each row shows one more pixel of draw. The grip never moves.
const bowPaint = [
    ['', 64, s => forge(s, 64, 64)],
    ['_depth', 64, s => depth(cells(s, 64, 64), 64)],
];
for (const [id, { kind: item, limbs, travel, x }] of Object.entries(built)) {
    const plain = limbs === `${item.slice(0, -4)}_limbs`;
    for (const family of ['metal', 'arcane', 'bone']) {
        const folder = `${item}/${family === 'metal' ? '' : family + '/'}`;
        const row = (i, part, icon = false) => [1, 2, 3, 4, 5].map((form) => gameBow(id, family, form, i, icon)[part]);
        const icons = [['_icon', 16, (s) => forge(s, 16, 64)]];
        save(folder + limbs, Array.from({ length: travel + 2 }, (_, i) => row(i, 0)), bowPaint);
        save(folder + limbs, [row(0, 0, true)], icons);
        if (!plain) continue;
        save(folder + 'bow_grip', [row(0, 1)], bowPaint);
        save(folder + 'bow_grip', [row(0, 1, true)], icons);
        write(folder + 'bow_grip.json', `{"grip":[${x},32]}\n`);
    }
    if (plain) write(`../textures/item/${item}.png`, encode(64, 64, colored(forge(gameBow(id, 'metal', 1, 0).flat(), 64, 64))));
}
// Limbs that aren't strung yet have pictures of their own, in the folder loose of their weapon.
for (const [item, name, kind] of [['short_bow', 'short_limbs', 'short'], ['long_bow', 'long_limbs', 'long']]) {
    const file = `${item}/loose/${name}`;
    save(file, [[loosePair(kind)]], bowPaint);
    save(file, [[loosePair(kind, true)]], [['_icon', 16, (s) => forge(s, 16, 64)]]);
    write(`${file}.json`, JSON.stringify({ grip: looseGrip(64) }) + '\n');
}
write(`../textures/item/${kind}.png`, encode(great.FIELD, great.FIELD, colored(forge(plainGreat, great.FIELD, great.FIELD))));

// Solid white, which the game tints to each pixel's color.
fs.writeFileSync(path.join(assets, 'textures/item/weapon_pixel.png'), encode(16, 16, new Uint8ClampedArray(16 * 16 * 4).fill(255)));

if (process.argv[2]) {
    const c = canvas(5 * 300 + 20, 12 * 180);
    let row = 0;
    for (const [item, t] of Object.entries(types)) {
        for (const blade of t.blades) {
            for (const handle of t.handles) {
                [1, 2, 3, 4, 5].forEach((form, col) => {
                    c.image(colored(paint(raster(whole(item, blade, handle, form)))), N, N, col * 300 + 20, row * 180 + 10, 5);
                    const icon = colored(paint(raster(whole(item, blade, handle, form), N / 2, 6), true));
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
