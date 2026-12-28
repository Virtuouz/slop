// Draws the loot bags: one sack for all, with a color, a mark and a hem for each kind.
// Run: node core/art/bags.mjs
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import zlib from 'node:zlib';
import { embers, save } from './moving.mjs';

const root = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../..');
const rgb = (s) => [1, 3, 5].map((i) => parseInt(s.slice(i, i + 2), 16));

// o outline, s shadow, m cloth, l light; q dark cord, c cord, w its shine; k bone, h bone in shadow.
const SACK = [
    '................',
    '....oo..oo.oo...',
    '...olmoolmomso..',
    '...olmmolmmmso..',
    '....omlmsmmso...',
    '.....qwccccq....',
    '....qqcwcccqqo..',
    '...olmsmsmsmokh.',
    '..olmmmmmmmmsokh',
    '..olmmmmmmmmsoh.',
    '.olmmmmmmmmmmso.',
    '.olmmmmmmmmmmso.',
    '.olmmmmmmmmmsso.',
    '.osmmmmmmmmssso.',
    '..osssmssssssoo.',
    '...oooooooooo...',
];

// cloth: outline, shadow, cloth, light. cord: dark, middle, shine. mark: from (4, 7) on. hem: from the top.
// embers: what glows and never stands still, from where the letters are.
const KINDS = {
    'core/slop_core/plain': {
        cloth: ['#120d14', '#2e2329', '#4a3a3c', '#6b5650'], cord: ['#2c2018', '#6e5438', '#a5875c'],
        colors: { x: '#b7ac93', y: '#8a7d68' },
        mark: ['........', '.x....x.', '..x..y..', '...xy...', '...yx...', '..y..x..', '.y....y.'],
    },
    // Cut from her red banner, with its pale hem, and her scythe.
    'mods/bosses/slop_bosses/aveline': {
        cloth: ['#2c0a14', '#5c1624', '#8c2232', '#b83644'], cord: ['#5c5248', '#a8987c', '#ecdcb8'],
        colors: { t: '#86ede0', g: '#3e3a52', b: '#4a3028', w: '#ecdcb8', e: '#5ce6d0', d: '#2c968e' },
        mark: ['..ggww..', '.ttttgb.', '.t...b..', 't...b..e', '...b..d.', '..b..e..', '.b..d...'],
        hem: ['', '', '....w', '...........w'],
        // The light runs along the edge of the blade, and a few sparks of it come loose.
        embers: (at) => embers(16, [...at('t'), ...at('e'), ...at('d')].map(([x, y]) => [x, y, y < 9 ? 0.9 : 0.7, y < 9 ? x * 0.09 : (13 - y) * 0.07]), { low: 0.35 }),
    },
    // The eclipse, under a crown of spikes.
    'mods/bosses/slop_bosses/morwenna': {
        cloth: ['#0d090c', '#1e171c', '#322930', '#4c4048'], cord: ['#3d0a12', '#8a1722', '#d0303a'],
        colors: { r: '#e23c1e', y: '#ffb27a', n: '#030203', o: '#0d090c', l: '#5a4d56', d: '#8a1722' },
        mark: ['..yyrr..', '.ynnnnr.', '.ynnnnr.', '.rnnnnr.', '.rnnnnr.', '..rrrd..', '........'],
        hem: ['....o..o....o...', '...olooloo.olo..'],
        // The rim burns: the heat wanders round it, and where it is hottest it licks outwards.
        embers: (at) => {
            const rim = [...at('y'), ...at('r'), ...at('d')], round = ([x, y]) => Math.atan2(y - 9.5, x - 6.5) / (2 * Math.PI);
            const outside = [[4, 7], [5, 6], [7, 6], [9, 7], [10, 9], [10, 11], [8, 13], [6, 13], [3, 12], [2, 10], [2, 8]];
            return embers(16, [
                ...rim.map((p) => [...p, 1, round(p), 0.4]),
                ...outside.map((p, i) => [...p, 0.42, round(p) + 0.03 + (i % 3) * 0.04, -0.9 - (i % 2) * 0.5]),
            ]);
        },
    },
    // The night sky with a golden edge.
    'mods/bosses/slop_bosses/celophane': {
        cloth: ['#130c2c', '#22165a', '#33218a', '#5a3fb8'], cord: ['#7a4c14', '#cf9430', '#ffdf8a'],
        colors: { w: '#f4efff', v: '#b08cff', g: '#f3b93e', d: '#a86c1c' },
        mark: ['..w....g', '...v..g.', 'v.vwv...', '...v..w.', '.g......', 'g...w..v', '..w.....'],
        hem: ['.....g...g..g...', '....gg..gg.gg...'],
    },
    // The eye in the moth's wing.
    'mods/bosses/slop_bosses/ondine': {
        cloth: ['#150a1c', '#2c1838', '#472a56', '#6b437c'], cord: ['#5c5238', '#a8996e', '#dccfa4'],
        colors: { p: '#d6c9a0', g: '#b0cc34', k: '#7a8f20', n: '#0c0812', w: '#f0f6c8', a: '#93875f' },
        mark: ['........', '..pppp..', '.pggggp.', 'pgwnnggp', 'pggnnkkp', '.pkkkkp.', '..pppp..'],
        hem: ['..a..a....a..a..', '...aa......aa...'],
    },
    // A monk's cloth with a light that no candle gives.
    'mods/bosses/slop_bosses/frater': {
        cloth: ['#0c0a10', '#231f2c', '#383244', '#564e64'], cord: ['#5a4d14', '#96862c', '#cbbc58'],
        colors: { c: '#8cf4ff', d: '#2f87a0', b: '#c9b896' },
        mark: ['...cc...', '..d..d..', '.c.bb.c.', '.c.bb.c.', '..d..d..', '...cc...', '........'],
        hem: ['', '', '', '', '', '', '', '', '...........d', '', '............d', '', '...........d'],
    },
    // Red and gold, with horns and an eye that stays open.
    'mods/bosses/slop_bosses/bula': {
        cloth: ['#1c090c', '#4a0e14', '#7c1a1e', '#a83428'], cord: ['#80501a', '#dda436', '#ffdf86'],
        colors: { e: '#ddd4be', g: '#6cc45c', k: '#367a38', n: '#0c0a0c', y: '#dda436', t: '#5cdcb2', h: '#a89a80' },
        mark: ['........', '..yyyy..', '.eegkee.', 'yegnnkey', '.eegkee.', '..yyyy..', '..t..t..'],
        hem: ['..e..........e..', '..eh........he..', '...e........h...'],
    },
    // Scrap and soot, closed with a skull.
    'mods/mob-affixes/slop_mob_affixes/netherite': {
        cloth: ['#0e0c0e', '#272326', '#3d383c', '#5a5358'], cord: ['#33261e', '#6b5240', '#987a5e'],
        colors: { b: '#d2c6a8', h: '#8f8268', n: '#0e0c0e', r: '#c23c22' },
        mark: ['........', '..bbbb..', '.bbbbbh.', '.bnbbnh.', '.brbbrh.', '..bnnh..', '..b.bh..'],
        // Coals at the bottom of the sockets, and their light on the dark above.
        embers: (at) => embers(16, at('r').flatMap(([x, y], i) => [[x, y, 0.85, i * 0.05, 0.4], [x, y - 1, 0.28, i * 0.05 + 0.02, -0.6]])),
    },
    // The same skull, with the star burning in it.
    'mods/mob-affixes/slop_mob_affixes/nether_star': {
        cloth: ['#0c0a12', '#221d30', '#373049', '#574d70'], cord: ['#5e5a48', '#b8b28e', '#f4f0d2'],
        colors: { w: '#ffffff', y: '#f2ecb8', b: '#a9d8dc', d: '#6a86a0' },
        mark: ['...y....', '...yb...', '.d.ww.d.', 'yywwwwyb', '..bwwb..', '.d.yb.d.', '...b....'],
    },
};

const crc = (bytes) => {
    let c = ~0 >>> 0;
    for (const x of bytes) {
        c ^= x;
        for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    }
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
function png(size, colour) {
    const raw = Buffer.alloc((size * 4 + 1) * size);
    for (let y = 0; y < size; y++) {
        for (let x = 0; x < size; x++) {
            const c = colour(x, y);
            if (c) raw.set([...c, 255], y * (size * 4 + 1) + 1 + x * 4);
        }
    }
    const header = Buffer.alloc(13);
    header.writeUInt32BE(size);
    header.writeUInt32BE(size, 4);
    header[8] = 8;
    header[9] = 6;
    return Buffer.concat([
        Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
        chunk('IHDR', header),
        chunk('IDAT', zlib.deflateSync(raw)),
        chunk('IEND', Buffer.alloc(0)),
    ]);
}

for (const [kind, { cloth, cord, colors, mark, hem = [], embers: glow }] of Object.entries(KINDS)) {
    const palette = { o: cloth[0], s: cloth[1], m: cloth[2], l: cloth[3], q: cord[0], c: cord[1], w: cord[2], k: '#cdbf9e', h: '#85775c' };
    const pixels = SACK.map((row) => [...row].map((k) => palette[k]));
    const lay = (rows, dx, dy) => rows.forEach((row, y) => [...row].forEach((k, x) => {
        if (k !== '.') pixels[y + dy][x + dx] = colors[k];
    }));
    lay(mark, 3, 7);
    lay(hem, 0, 0);
    const at = (letter) => [[mark, 3, 7], [hem, 0, 0]].flatMap(([rows, dx, dy]) => rows.flatMap((row, y) =>
        [...row].flatMap((k, x) => (k === letter ? [[x + dx, y + dy]] : []))));
    const [folder, mod, name] = [kind.split('/').slice(0, -2).join('/'), ...kind.split('/').slice(-2)];
    const file = path.join(root, folder, 'src/main/resources/assets', mod, 'textures/item/loot_bag', `${name}.png`);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, png(16, (x, y) => pixels[y][x] && rgb(pixels[y][x])));
    if (glow) save(path.join(root, folder, 'src/main/resources/assets', mod), `loot_bag/${name}`, glow(at));
}
