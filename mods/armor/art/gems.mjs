// Draws the gems and their settings on worn armor, and the gem items. Run: node mods/armor/art/gems.mjs
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import zlib from 'node:zlib';
import { embers, save as saveMoving } from '../../../core/art/moving.mjs';
import { stone } from '../../weapons/art/stone.mjs';

const textures = path.join(
    path.dirname(url.fileURLToPath(import.meta.url)),
    '../src/main/resources/assets/slop_armor/textures');
const SIZE = 64;
const pixels = Buffer.alloc(SIZE * SIZE * 4);
const set = (x, y, [r, g, b, a = 255]) => pixels.set([r, g, b, a], (y * SIZE + x) * 4);

let seed = 209;
const random = () => {
    seed = (seed * 1103515245 + 12345) % 2147483648;
    return seed / 2147483648;
};
const pick = (list) => list[Math.floor(random() * list.length)];

// 0, 0: blackened metal, 16 by 16, with worn spots and a little rust.
const metal = [[38, 36, 42], [46, 44, 51], [54, 52, 60], [32, 30, 36]];
for (let y = 0; y < 16; y++) {
    for (let x = 0; x < 16; x++) {
        const roll = random();
        set(x, y, roll < 0.05 ? [96, 94, 104] : roll < 0.1 ? [74, 48, 38] : pick(metal));
    }
}
// 16, 0: the steel of the claws, 16 by 16.
const steel = [[118, 118, 128], [132, 132, 142], [106, 106, 116], [146, 146, 156]];
for (let y = 0; y < 16; y++) {
    for (let x = 0; x < 16; x++) set(16 + x, y, pick(steel));
}
// 32, 0: a slanted side of the stone, 8 by 8, brighter towards the top. The game gives the color.
for (let y = 0; y < 8; y++) {
    for (let x = 0; x < 8; x++) {
        const v = 176 + y * 9 + Math.floor(random() * 3) * 6;
        set(32 + x, y, [v, v, v]);
    }
}
// 40, 0: its flat top, 8 by 8: a glint above, depth below.
const top = [
    '22344332',
    '23554322',
    '24543221',
    '33432211',
    '33322112',
    '23221123',
    '22112334',
    '21122343',
];
const tones = { 1: 150, 2: 186, 3: 214, 4: 238, 5: 255 };
top.forEach((row, y) => [...row].forEach((c, x) => set(40 + x, y, Array(3).fill(tones[c]))));
// 32, 16: the tops of the mod's own gems, two rows of four. The gem's color tints them. What shows
// inside a stone hints at what it does.
const inside = [
    // Dead Man's Leap: two strokes upwards.
    ['22255222', '22555522', '25522552', '55255255', '22555522', '25522552', '55222255', '32222223'],
    // Patient Shell: plates in one another.
    ['32444423', '24111142', '41333314', '41355314', '41355314', '41333314', '24111142', '32444423'],
    // Old Grudge: an ember that never went out.
    ['31133113', '11311311', '13155131', '31555513', '31555513', '13155131', '11311311', '31133113'],
    // Coffin Sleep: a thin moon.
    ['22255122', '22551222', '25512222', '25512222', '25512222', '25551225', '22555552', '22255522'],
    // Spider's Patience: a web.
    ['51144115', '15455451', '14511541', '45155154', '45155154', '14511541', '15455451', '51144115'],
    // Swallowed Arrow: an arrow, on its way back out.
    ['22255222', '22555522', '25555552', '52255225', '22255222', '22255222', '22155122', '22111122'],
    // Gallows Thread: a thread with a noose.
    ['22255222', '22215222', '22155122', '21511512', '21511512', '22155122', '22215222', '22255222'],
    // Shared Vein: two rings that hold each other.
    ['22222222', '25554442', '51154114', '51145114', '51145114', '51154114', '25554442', '22222222'],
];
inside.forEach((rows, n) => rows.forEach((row, y) => [...row].forEach((c, x) => {
    const tone = { 1: 88, 2: 150, 3: 184, 4: 214, 5: 255 }[c];
    set(32 + n % 4 * 8 + x, 16 + Math.floor(n / 4) * 8 + y, [tone, tone, tone]);
})));

// 0, 32: the light on the armor, 32 by 32. It is added to what is there, so black is nothing.
for (let y = 0; y < 32; y++) {
    for (let x = 0; x < 32; x++) {
        // In steps, as everything here has pixels.
        const at = (n) => (Math.floor(n / 2) * 2 + 1 - 16) / 16;
        const far = Math.hypot(at(x), at(y));
        const v = Math.round(Math.max(0, 1 - far) ** 1.3 * 255);
        set(x, 32 + y, [v, v, v]);
    }
}

const crcTable = Array.from({ length: 256 }, (_, n) => {
    for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1;
    return n >>> 0;
});
const crc = (bytes) => {
    let c = ~0 >>> 0;
    for (const x of bytes) c = crcTable[(c ^ x) & 255] ^ (c >>> 8);
    return ~c >>> 0;
};
const chunk = (type, data) => {
    const body = Buffer.concat([Buffer.from(type), data]);
    const out = Buffer.alloc(body.length + 8);
    out.writeUInt32BE(data.length);
    body.copy(out, 4);
    out.writeUInt32BE(crc(body), body.length + 4);
    return out;
};
function save(name, size, colors) {
    const raw = Buffer.alloc((size * 4 + 1) * size);
    for (let y = 0; y < size; y++) {
        colors.copy(raw, y * (size * 4 + 1) + 1, y * size * 4, (y + 1) * size * 4);
    }
    const header = Buffer.alloc(13);
    header.writeUInt32BE(size);
    header.writeUInt32BE(size, 4);
    header[8] = 8;
    header[9] = 6;
    const file = path.join(textures, name);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, Buffer.concat([
        Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
        chunk('IHDR', header),
        chunk('IDAT', zlib.deflateSync(raw)),
        chunk('IEND', Buffer.alloc(0)),
    ]));
}
save('entity/gem_setting.png', SIZE, pixels);

// The items, 16 by 16: the same stones in the same metal. The outlines are those of GemCut.java, the
// right half from the top down.
const cuts = {
    gem: [[0.65, -1], [1, -0.7], [1, 0.7], [0.65, 1]],
    gem_dead_mans_leap: [[0.18, -1], [0.72, -0.2], [0.88, 0.4], [0.45, 1]],
    gem_patient_shell: [[0.55, -0.92], [1, -0.08], [1, 0.08], [0.55, 0.92]],
    gem_old_grudge: [[0.12, -1], [1, -0.12], [1, 0.12], [0.12, 1]],
    gem_coffin_sleep: [[0.45, -1], [0.85, -0.4], [0.68, 0.35], [0.48, 1]],
    gem_spiders_patience: [[0.41, -1], [1, -0.41], [1, 0.41], [0.41, 1]],
    gem_swallowed_arrow: [[0.15, -1], [0.72, -0.05], [1, 0.65], [0.8, 0.92]],
    gem_gallows_thread: [[0.42, -1], [0.7, -0.74], [0.7, 0.74], [0.42, 1]],
    gem_shared_vein: [[0.55, -0.66], [1, -0.26], [1, 0.26], [0.55, 0.66]],
};
const gems = path.join(textures, '../../../data/slop_armor/slop_armor/gem');
// At the corners; weapons' gems are held at the sides.
const claws = [1, 3, 5, 7];
Object.entries(cuts).forEach(([name, right], number) => {
    const file = path.join(gems, `${name.slice(4)}.json`);
    const hex = number ? JSON.parse(fs.readFileSync(file, 'utf8')).color : '#8E8C96';
    save(`item/${name}.png`, 16, stone(hex, right, number ? inside[number - 1] : top, claws));
});

// Old Grudge breathes: hottest in its heart, and only a glow in the dark ring around it.
const heart = [];
for (let y = 4; y < 12; y++) {
    for (let x = 4; x < 12; x++) {
        const far = Math.abs(x - 7.5) + Math.abs(y - 7.5);
        // The heat takes a moment on its way out.
        if (far <= 4) heart.push([x, y, far < 2 ? 1 : far < 3 ? 0.86 : 0.4, far * 0.012 + (x - y) * 0.004, 0.36]);
    }
}
saveMoving(path.join(textures, '..'), 'gem_old_grudge', embers(16, heart));
