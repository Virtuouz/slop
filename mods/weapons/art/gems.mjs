// Draws the gem items, the gems' particles and the bones that weapons are made of. Run: node mods/weapons/art/gems.mjs
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import zlib from 'node:zlib';
import { stone } from './stone.mjs';
import { embers, save as saveMoving } from '../../../core/art/moving.mjs';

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

// The items: name, color as in the gem's file, the right half of its outline, what shows inside.
const gems = {
    // A gem from a data pack without a look of its own: a glint above, depth below.
    gem: ['#8E8C96', [[0.65, -1], [1, -0.7], [1, 0.7], [0.65, 1]],
        ['22344332', '23554322', '24543221', '33432211', '33322112', '23221123', '22112334', '21122343']],
    // A shield on its point with a coin, half of it dark: half is still owed.
    gem_blood_debt: ['#C4343A', [[0.5, -1], [0.95, -0.6], [0.7, 0.25], [0.12, 1]],
        ['22555122', '25555112', '55555111', '55555111', '55555111', '55555111', '25555112', '22555122']],
    // An arch with someone standing in it.
    gem_left_behind_shade: ['#8F7FC4', [[0.4, -1], [0.85, -0.5], [0.85, 0.7], [0.75, 1]],
        ['11144111', '11455411', '11455411', '11144111', '14555541', '15555551', '15555551', '14444441']],
    // A heavy square with a hammer.
    gem_giants_grip: ['#D89A3C', [[0.86, -1], [1, -0.86], [1, 0.86], [0.86, 1]],
        ['22222222', '15555551', '15555551', '15555551', '21155112', '22155122', '22155122', '22155122']],
};
for (const [name, [color, outline, inside]] of Object.entries(gems)) {
    const pixels = stone(color, outline, inside, [0, 2, 4, 6]);
    save(`item/${name}.png`, 16, (x, y) => [...pixels.subarray((y * 16 + x) * 4, (y * 16 + x) * 4 + 4)]);
}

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

// A wither skeleton's bone: charred, snapped off into a splinter, embers still in its cracks.
const witherBone = [
    '..............o.',
    '.............oho',
    '............ohlo',
    '..........o.olo.',
    '.........ohomo..',
    '.........olmdo..',
    '........olrmo...',
    '.......ohlgdo...',
    '.......olrmo....',
    '......olmgdo....',
    '...oo.olmdo.....',
    '..ohlollrdo.....',
    '..olmmlgdo......',
    '...odmmrdoo.....',
    '..ohlmdodmlo....',
    '...ooo..ooo.....',
];
map('item/wither_bone.png', {
    o: [24, 20, 24], d: [44, 39, 44], m: [66, 59, 63], l: [94, 86, 86], h: [130, 120, 114], r: [142, 48, 22], g: [236, 128, 44],
}, witherBone);
// The glow runs down through the marrow. Wide cracks get hot, narrow ones only smolder.
const inCracks = (letter, hot) =>
    witherBone.flatMap((row, y) => [...row].flatMap((c, x) => (c === letter ? [[x, y, hot, y * 0.045]] : [])));
saveMoving(path.join(assets, '..'), 'wither_bone', embers(16, [...inCracks('r', 0.6), ...inCracks('g', 0.95)]));

// A boss's bone: a thick knuckled joint, grown over with thorns and torn sinew.
map('item/boss_bone.png', {
    o: [50, 34, 28], d: [104, 82, 58], m: [152, 128, 94], l: [194, 172, 132], h: [230, 214, 178], r: [92, 20, 24], s: [156, 40, 38],
}, [
    '.........ooo.oo.',
    '........ohhloho.',
    '..o.....ohllllmo',
    '.oho....osllmmdo',
    '..olo..osrsmmdo.',
    '...ollolrsmmdo..',
    '....ollllrmdolo.',
    '.....ollmmdo.oho',
    '..oooolmmdlo..o.',
    '.ohhlllmsd.olo..',
    'ohlllmmsrdo.oho.',
    'ollllmsrdo...o..',
    'olmmsrmdo.......',
    '.odmmmmdo.......',
    '..oohlmmo.......',
    '....oooo........',
]);
