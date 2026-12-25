// Draws the texture of the gems and their settings on worn armor. Run: node mods/armor/art/gems.mjs
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import zlib from 'node:zlib';

const file = path.join(
    path.dirname(url.fileURLToPath(import.meta.url)),
    '../src/main/resources/assets/slop_armor/textures/entity/gem_setting.png');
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
// 16, 0: old bone, 16 by 16, with cracks that run along it.
const bone = [[206, 194, 160], [192, 178, 142], [216, 206, 176], [178, 162, 126]];
const cracks = [3, 8, 13];
for (let y = 0; y < 16; y++) {
    for (let x = 0; x < 16; x++) {
        const crack = cracks.includes(x) && random() < 0.55;
        set(16 + x, y, crack ? [116, 94, 66] : random() < 0.06 ? [138, 116, 84] : pick(bone));
    }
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
const raw = Buffer.alloc((SIZE * 4 + 1) * SIZE);
for (let y = 0; y < SIZE; y++) {
    pixels.copy(raw, y * (SIZE * 4 + 1) + 1, y * SIZE * 4, (y + 1) * SIZE * 4);
}
const header = Buffer.alloc(13);
header.writeUInt32BE(SIZE);
header.writeUInt32BE(SIZE, 4);
header[8] = 8;
header[9] = 6;
fs.mkdirSync(path.dirname(file), { recursive: true });
fs.writeFileSync(file, Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    chunk('IHDR', header),
    chunk('IDAT', zlib.deflateSync(raw)),
    chunk('IEND', Buffer.alloc(0)),
]));
