// Draws the weapon workbench's block textures and screen. Run: node mods/weapons/art/workbench.mjs
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import zlib from 'node:zlib';

const assets = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources/assets/slop_weapons/textures');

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

// The same noise every run, so the files don't change without a reason.
let seed = 76;
const random = () => {
    seed = (seed * 1103515245 + 12345) % 2147483648;
    return seed / 2147483648;
};

function image(width, height) {
    const pixels = Buffer.alloc(width * height * 4);
    const set = (x, y, [r, g, b]) => pixels.set([r, g, b, 255], (y * width + x) * 4);
    const rect = (x, y, w, h, color, noise = 0) => {
        for (let j = y; j < y + h; j++) {
            for (let i = x; i < x + w; i++) {
                const n = Math.round((random() - 0.5) * noise);
                set(i, j, color.map((c) => Math.max(0, Math.min(255, c + n))));
            }
        }
    };
    const save = (name) => {
        const header = Buffer.alloc(13);
        header.writeUInt32BE(width);
        header.writeUInt32BE(height, 4);
        header[8] = 8;
        header[9] = 6;
        const raw = Buffer.alloc((width * 4 + 1) * height);
        for (let y = 0; y < height; y++) {
            pixels.copy(raw, y * (width * 4 + 1) + 1, y * width * 4, (y + 1) * width * 4);
        }
        const file = path.join(assets, name);
        fs.mkdirSync(path.dirname(file), { recursive: true });
        fs.writeFileSync(file, Buffer.concat([
            Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
            chunk('IHDR', header),
            chunk('IDAT', zlib.deflateSync(raw)),
            chunk('IEND', Buffer.alloc(0)),
        ]));
    };
    return { rect, set, save };
}

// Charred wood, cold iron, old blood and bone.
const wood = [58, 42, 34], woodDark = [32, 23, 19], woodLight = [82, 61, 47];
const iron = [78, 80, 88], ironDark = [42, 43, 50], ironLight = [128, 132, 142];
const blood = [112, 24, 26], bone = [196, 184, 150];

{
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, wood, 14);
    for (const x of [3, 8, 12]) t.rect(x, 0, 1, 16, woodDark, 8);
    for (const x of [4, 9, 13]) t.rect(x, 0, 1, 16, woodLight, 8);
    t.save('block/workbench_wood.png');
}
{
    // The faces of the top slab use rows 2 to 5.
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, wood, 14);
    t.rect(0, 2, 16, 1, woodLight, 8);
    t.rect(0, 5, 16, 1, woodDark, 6);
    for (const x of [1, 14]) {
        t.rect(x - 1, 2, 3, 4, ironDark, 10);
        t.set(x, 3, ironLight);
    }
    for (const [x, y] of [[5, 3], [6, 3], [6, 4], [7, 3], [9, 3], [10, 3], [10, 4]]) t.set(x, y, bone);
    t.save('block/workbench_side.png');
}
{
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, woodDark, 12);
    t.rect(1, 1, 14, 14, wood, 16);
    for (const y of [5, 10]) t.rect(1, y, 14, 1, woodDark, 8);
    for (const [x, y] of [[0, 0], [13, 0], [0, 13], [13, 13]]) {
        t.rect(x, y, 3, 3, ironDark, 10);
        t.set(x + 1, y + 1, ironLight);
    }
    // Old stains and the scars of many blades.
    for (const [x, y] of [[3, 8], [4, 8], [4, 9], [5, 9], [3, 9], [6, 12], [7, 12], [7, 13]]) t.set(x, y, blood);
    for (let i = 0; i < 4; i++) t.set(5 + i, 11 - i, woodLight);
    for (let i = 0; i < 3; i++) t.set(9 + i, 8 - i, woodLight);
    t.save('block/workbench_top.png');
}
{
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, iron, 14);
    for (const y of [0, 14]) t.rect(0, y, 16, 1, ironLight, 8);
    for (const y of [1, 15]) t.rect(0, y, 16, 1, ironDark, 8);
    t.rect(0, 8, 16, 1, ironDark, 8);
    t.save('block/workbench_iron.png');
}
{
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, ironLight, 20);
    for (let x = 0; x < 16; x += 2) t.rect(x, 0, 1, 16, [168, 172, 182], 12);
    t.save('block/workbench_blade.png');
}
{
    // The screen, 176 by 214 in the corner of a 256 square.
    const t = image(256, 256);
    const w = 176, h = 214;
    t.rect(0, 0, w, h, [12, 10, 12]);
    t.rect(1, 1, w - 2, h - 2, ironDark, 6);
    t.rect(3, 3, w - 6, h - 6, [38, 34, 38], 5);
    for (const [x, y] of [[4, 4], [w - 7, 4], [4, h - 7], [w - 7, h - 7]]) {
        t.rect(x, y, 3, 3, iron, 6);
        t.set(x + 1, y + 1, ironLight);
    }
    // A blood-red seam under the upper half.
    t.rect(8, 117, w - 16, 1, blood, 12);
    const slot = (x, y) => {
        t.rect(x - 1, y - 1, 18, 18, [14, 12, 14]);
        t.rect(x, y, 17, 17, ironLight);
        t.rect(x, y, 16, 16, [58, 54, 60], 4);
    };
    // Where the items go: the weapon, the material, a gem, the inventory and the hotbar.
    slot(15, 20);
    slot(15, 40);
    slot(15, 60);
    // A dim socket shows which of them takes the gem.
    for (const [y, x0, x1] of [[63, 7, 8], [64, 6, 9], [65, 5, 10], [66, 4, 11], [67, 4, 11], [68, 5, 10], [69, 6, 9], [70, 7, 8]]) {
        t.rect(15 + x0, y, 1, 1, [96, 56, 66]);
        t.rect(15 + x1, y, 1, 1, [96, 56, 66]);
    }
    t.rect(22, 62, 2, 1, [96, 56, 66]);
    t.rect(22, 71, 2, 1, [96, 56, 66]);
    for (let row = 0; row < 3; row++) for (let c = 0; c < 9; c++) slot(8 + c * 18, 132 + row * 18);
    for (let c = 0; c < 9; c++) slot(8 + c * 18, 190);
    // The list of parts and the line that says what will happen.
    t.rect(41, 33, 129, 58, [18, 16, 18], 3);
    t.rect(7, 93, w - 14, 22, [20, 18, 21], 3);
    t.save('gui/weapon_workbench.png');
}
