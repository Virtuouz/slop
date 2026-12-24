// Draws the gem items and the gems' particles. Run: node mods/weapons/art/gems.mjs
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

// colour(x, y) gives [r, g, b, a], or nothing for a clear pixel.
function save(name, size, colour) {
    const raw = Buffer.alloc((size * 4 + 1) * size);
    for (let y = 0; y < size; y++) {
        for (let x = 0; x < size; x++) {
            const c = colour(x, y);
            if (c) raw.set([c[0], c[1], c[2], c[3] ?? 255], y * (size * 4 + 1) + 1 + x * 4);
        }
    }
    const header = Buffer.alloc(13);
    header.writeUInt32BE(size);
    header.writeUInt32BE(size, 4);
    header[8] = 8;
    header[9] = 6;
    const file = path.join(assets, name);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, Buffer.concat([
        Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
        chunk('IHDR', header),
        chunk('IDAT', zlib.deflateSync(raw)),
        chunk('IEND', Buffer.alloc(0)),
    ]));
}

// One letter a pixel; a dot is clear.
const map = (name, palette, rows) => {
    if (rows.some((row) => row.length !== rows.length)) throw new Error(`${name} isn't square`);
    save(name, rows.length, (x, y) => palette[rows[y][x]]);
};

const outline = [14, 10, 12];

// A dull stone held in an iron claw: a gem from a data pack without a look of its own.
map('item/gem.png', {
    o: outline, d: [62, 60, 68], m: [98, 96, 106], l: [146, 144, 154], w: [204, 202, 210],
    i: [78, 80, 88], j: [128, 132, 142],
}, [
    '................',
    '................',
    '......oooo......',
    '....oowwllo.....',
    '...ojwllmmmjo...',
    '..ojwllmmmmdjo..',
    '..oillmmmmmddo..',
    '..olmmmmmmdddo..',
    '..ommmmmmddddo..',
    '..oimmmmddddio..',
    '...oimmddddio...',
    '....oiddddio....',
    '.....oiiiio.....',
    '......ojjo......',
    '.......oo.......',
    '................',
]);

// A heavy drop of old blood in bone claws.
map('item/gem_blood_debt.png', {
    o: outline, d: [70, 8, 14], m: [128, 18, 26], l: [190, 36, 40], w: [255, 140, 120],
    b: [214, 204, 170], s: [146, 134, 104],
}, [
    '.......oo.......',
    '.......omo......',
    '......omlo......',
    '......olmmo.....',
    '.....olmmmo.....',
    '....olwmmmdo....',
    '.oo.olwlmmddo.o.',
    'obbolwlmmmmddobo',
    'obsolllmmmmddobo',
    'osbolmmmmmdddbso',
    '.obsommmmddddbo.',
    '.osbbommdddobbo.',
    '..osbboooobbso..',
    '...ossbbbbsso...',
    '....oossssoo....',
    '......oooo......',
]);

// Night violet with a pale hooded figure caught inside.
map('item/gem_left_behind_shade.png', {
    o: outline, d: [30, 22, 48], m: [58, 44, 90], l: [98, 78, 140], w: [220, 214, 240],
    p: [172, 160, 210], e: [16, 10, 26], i: [78, 80, 88], j: [128, 132, 142],
}, [
    '................',
    '.....oooooo.....',
    '....ojjllmmo....',
    '...ojllpplmmo...',
    '..ojllpwwplmmo..',
    '..ollpweewpmdo..',
    '..olmpwwwwpmdo..',
    '..olmmppppmmdo..',
    '..ommpwppwpmdo..',
    '..ommpppppppdo..',
    '..ommdpppppddo..',
    '...omdpdpdpdo...',
    '...oidddddddo...',
    '....oiiddiio....',
    '.....oooooo.....',
    '................',
]);

map('particle/debt_drip.png', {
    o: [40, 0, 6], m: [150, 14, 24], l: [216, 46, 46], w: [255, 170, 150],
}, [
    '...oo...',
    '...mo...',
    '..omlo..',
    '..ommo..',
    '.owlmmo.',
    '.olmmmo.',
    '.ommmmo.',
    '..oooo..',
]);

// A mark struck through: that much is paid.
map('particle/debt_paid.png', {
    o: [40, 16, 8], g: [222, 188, 112], w: [255, 240, 196], r: [170, 26, 30],
}, [
    '..oooo..',
    '.ogwwgo.',
    'ogwoogrr',
    'owogrroo',
    'owrrgowo',
    'rrgoogwo',
    '.ogwwgo.',
    '..oooo..',
]);

map('particle/shade_wisp.png', {
    a: [58, 44, 90, 110], b: [98, 78, 140, 190], c: [172, 160, 210, 230], w: [232, 228, 250, 255],
}, [
    '........',
    '..a.....',
    '.abca...',
    '.acwca..',
    '..bccba.',
    '...abba.',
    '.....aba',
    '......a.',
]);

// The shade itself, as tall as a player: a hood with two pale eyes over a torn cloak.
let seed = 74;
const random = () => {
    seed = (seed * 1103515245 + 12345) % 2147483648;
    return seed / 2147483648;
};
// Half widths of each row, from the top of the hood to the rags.
const half = [0, 2, 3, 4, 5, 5, 5, 5, 4, 3, 5, 6, 7, 7, 7, 6, 6, 5, 5, 5, 5, 5, 6, 6, 6, 6, 7, 7, 7, 7, 7, 6];
const figure = (x, y) => {
    const from = x < 16 ? 15 - x : x - 16;
    return from < (half[y] ?? 0);
};
const rags = Array.from({ length: 32 }, () => Math.floor(random() * 6));
save('particle/shade.png', 32, (x, y) => {
    if (!figure(x, y) || (y > 25 && y - 26 >= rags[x])) return null;
    // Eyes deep in the hood.
    if (y === 6 && (x === 13 || x === 14 || x === 17 || x === 18)) return [238, 232, 255, 255];
    const edge = !figure(x - 1, y) || !figure(x + 1, y) || !figure(x, y - 1) || (y > 25 && y - 25 >= rags[x]);
    if (edge) return [184, 168, 232, 230];
    if (y >= 4 && y <= 8 && x >= 12 && x <= 19) return [8, 4, 16, 235];
    const fold = x === 13 || x === 19 || (x === 16 && y > 13);
    const fade = Math.round(215 - Math.max(0, y - 18) * 7);
    const n = Math.round((random() - 0.5) * 14);
    return (fold && y > 11 ? [34, 24, 58] : [66, 50, 104]).map((c) => c + n).concat(fade);
});
