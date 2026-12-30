// Run from the repository root with node mods/weapons/art/arrows.mjs
import fs from 'node:fs';
import { encode } from './canvas.mjs';
import { ramp } from './pix.mjs';
import { colors } from './kit.mjs';

const steps = (list, letters) => Object.fromEntries([...letters].map((c, i) => [c, list[i]]));
const bamboo = ramp('#A9A45C'), iron = ramp('#B4B6C0');
export const legend = {
    ...Object.fromEntries([40, 90, 140, 190, 240].map((g, i) => [String(i), [g, g, g]])),
    f: [115, 115, 115],
    ...steps(colors.wood, 'ohwWV'),
    ...steps(bamboo, 'njbBJ'),
    ...steps(colors.black, 'OrRST'),
    ...steps(colors.linen, 'DmlLM'),
    ...steps(colors.oxblood, 'CcxXE'),
    ...steps(colors.leather, 'FpPQU'),
    ...steps(colors.tallow, 'vutyY'),
    ...steps(colors.gold, 'dgGHI'),
    ...steps(colors.tooth, 'eqzZA'),
    ...steps(iron, 'aikKN'),
    ...steps(colors.garnet, '!?*%$'),
    '#': [14, 10, 18],
};

/** RGBA of rows of letters, 16 wide unless the rows are longer. */
export function grid(rows, width = 16) {
    const out = new Uint8ClampedArray(width * rows.length * 4);
    rows.forEach((row, y) => {
        if (row.length !== width) throw Error(`row ${y} is ${row.length} wide: ${row}`);
        [...row].forEach((c, x) => {
            if (c === '.') return;
            if (!legend[c]) throw Error(`no color for ${c}`);
            out.set([...legend[c], 255], (y * width + x) * 4);
        });
    });
    return out;
}
/** One picture over another. */
export function over(...layers) {
    const out = new Uint8ClampedArray(layers[0]);
    for (const layer of layers.slice(1)) {
        for (let i = 0; i < out.length; i += 4) if (layer[i + 3]) out.set(layer.subarray(i, i + 4), i);
    }
    return out;
}
/** A picture moved by whole pixels. */
export function shift(px, dx, dy, width = 16) {
    const height = px.length / 4 / width, out = new Uint8ClampedArray(px.length);
    for (let y = 0; y < height; y++) for (let x = 0; x < width; x++) {
        const a = x - dx, b = y - dy;
        if (a < 0 || b < 0 || a >= width || b >= height) continue;
        out.set(px.subarray((b * width + a) * 4, (b * width + a) * 4 + 4), (y * width + x) * 4);
    }
    return out;
}
const swap = (rows, pairs) => rows.map((row) => [...row].map((c) => pairs[c] ?? c).join(''));

// The arrow lies as the game's own does: nock at the lower left, point at the upper right.
// The head is its own layer, so the game can color it; the shaft carries the feathers.
export const heads = {
    // Wide, with two swept barbs: a chevron.
    broadhead: [
        '................',
        '.............44.',
        '..........44442.',
        '........222243..',
        '...........232..',
        '............32..',
        '............3...',
        '............2...',
        ...Array(8).fill('................'),
    ],
    // A needle with one barb that comes back around: a J with a hole in it.
    hook: [
        '................',
        '................',
        '.............4..',
        '............44..',
        '...........4324.',
        '..........32..4.',
        '..............4.',
        '............4.4.',
        '............344.',
        ...Array(7).fill('................'),
    ],
};
const wood = [
    ...Array(5).fill('................'),
    '..........Wh....',
    '.........Wh.....',
    '........Wh......',
    '.......Wh.......',
    '......xc........',
    '....SWhR........',
    '..STWhRr........',
    '.SRWhR.r........',
    '.RWhRr..........',
    '.Whr............',
    '................',
];
export const shafts = {
    wood,
    // Paler, with two knots, pale feathers and a tallow thread.
    bamboo: swap(wood, { W: 'B', h: 'j', S: 'L', T: 'M', R: 'l', r: 'm', x: 't', c: 'u' })
        .map((row, y) => (y === 6 || y === 8 ? row.replace('B', 'n') : row)),
};

/** Eight heads on a cord: the head four times down the diagonal, the nearest on top, and a knot. */
export function bundle(head) {
    const step = head === 'hook' ? 3 : 2, count = head === 'hook' ? 3 : 4;
    const one = grid(heads[head]);
    const stack = [...Array(count)].map((_, i) => shift(one, -step * (count - 1 - i), step * (count - 1 - i)));
    const last = step * (count - 1);
    const cord = Array.from({ length: 16 }, () => Array(16).fill('.'));
    // The cord runs through the sockets, is knotted behind the last head and ends in two tails.
    for (let i = 0; i <= last + 1; i++) cord[4 + i][11 - i] = i % 2 ? 't' : 'y';
    const [x, y] = [11 - last - 2, 4 + last + 2];
    [[0, 0, 'Y'], [1, 0, 'y'], [0, -1, 'y'], [-1, 1, 't'], [-2, 2, 'u'], [1, 1, 'u'], [2, 1, 't'], [-1, -1, 't']]
        .forEach(([dx, dy, c]) => { if (cord[y + dy]?.[x + dx]) cord[y + dy][x + dx] = c; });
    return over(grid(cord.map((r) => r.join(''))), ...stack);
}

// The quiver: one leaning body, and what each rarity adds to it. The feathers in its mouth are its
// pockets, one to five. A strap hangs loose from the mouth and ends in something different each time.
const body = [[4, 7, 12], [5, 7, 12], [6, 6, 11], [7, 6, 11], [8, 5, 10], [9, 5, 10], [10, 4, 9], [11, 4, 9], [12, 4, 8], [13, 3, 7], [14, 3, 6]];
const strap = [[13, 5], [14, 6], [14, 7], [14, 8], [14, 9]];
// bands: a row of the body repainted from its left edge (a space keeps the hide). marks: single pixels.
export const quivers = {
    common: {
        // Rough hide laced shut with thick thread, a frayed mouth, a rope with a frayed end.
        hide: 'FpPQ', feathers: ['S'], strap: 'yt',
        bands: { 6: '  LL', 8: '  LL', 10: '  LL', 12: '  LL' },
        marks: [[7, 4, '.'], [10, 4, '.'], [12, 4, '.'], [9, 4, 'U'], [14, 10, 'u'], [13, 10, 'u'], [15, 10, 't']],
    },
    uncommon: {
        // A rolled mouth, a fine seam, a patch, and a leather strap with a bone toggle.
        hide: 'FpPQ', feathers: ['S', 'S'], strap: 'Pp',
        bands: { 4: 'UUUQQP', 5: 'FFFFFF', 7: '    L', 9: '    L', 11: '    L', 13: '   L' },
        marks: [[5, 9, 'l'], [6, 9, 'x'], [7, 9, 'x'], [5, 10, 'x'], [6, 10, 'c'], [7, 11, 'l'], [14, 10, 'Z'], [13, 10, 'Z'], [15, 10, 'z']],
    },
    rare: {
        // Oxblood hide between an iron mouth and an iron foot, a buckled belt, an iron ring on the strap.
        hide: 'CcxX', feathers: ['S', 'S', 'S'], strap: 'Pp',
        bands: { 4: 'NNKKki', 5: 'iKkkia', 9: 'FQNiPF', 13: 'iNKka', 14: 'akia' },
        marks: [[13, 10, 'K'], [14, 10, 'N'], [15, 10, 'k'], [13, 11, 'k'], [15, 11, 'i'], [14, 12, 'i']],
    },
    epic: {
        // Black hide in two riveted bands, a ragged fur collar, a chain with a tooth.
        hide: 'OrRS', feathers: ['X', 'X', 'X', 'X'], strap: 'Ki',
        bands: { 4: 'MLMMLM', 5: 'LlLlml', 8: 'iNkKNi', 11: 'iNkKNa', 14: 'ikia' },
        marks: [[6, 4, 'l'], [13, 4, 'l'], [6, 5, 'm'], [13, 5, 'D'], [6, 6, 'm'], [8, 6, 'l'], [11, 6, 'D'], [14, 10, 'Z'], [14, 11, 'Z'], [14, 12, 'z'], [13, 10, 'A']],
    },
    legendary: {
        // Gold at the mouth and the foot, a gold lozenge around a garnet, a gold chain with a garnet drop.
        hide: 'OrRS', feathers: ['S', 'M', 'X', 'M', 'S'], strap: 'Hg',
        bands: { 4: 'IIHHGg', 5: 'gHGGgd', 6: 'g H  d', 13: 'gIHGg', 14: 'dGgd' },
        marks: [[7, 8, 'I'], [8, 8, 'H'], [6, 9, 'H'], [7, 9, '%'], [8, 9, '*'], [9, 9, 'G'], [6, 10, 'G'], [7, 10, 'g'], [5, 11, 'g'],
            [2, 15, 'g'], [3, 15, 'd'], [14, 10, 'H'], [14, 11, '%'], [14, 12, '*']],
    },
};
export function quiver(rarity) {
    const { hide, feathers, bands, marks, strap: cord } = quivers[rarity];
    const rows = Array.from({ length: 16 }, () => Array(16).fill('.'));
    for (const [y, from, to] of body) {
        for (let x = from; x <= to; x++) {
            rows[y][x] = x === from || x === to || y === 14 ? hide[0] : x === from + 1 ? hide[3] : x >= to - 2 ? hide[1] : hide[2];
        }
        [...(bands[y] ?? '')].forEach((c, i) => { if (c !== ' ') rows[y][from + i] = c; });
    }
    strap.forEach(([x, y], i) => { rows[y][x] = cord[i % 2]; });
    // Feathers fan out of the mouth, a pixel apart so they can be counted, every second one lower.
    feathers.forEach((c, i) => {
        const x = 10 - feathers.length + 2 * i, top = i % 2;
        const [tip, dark] = { S: ['T', 'R'], M: ['M', 'l'], X: ['E', 'c'] }[c];
        rows[top][x] = tip;
        for (let y = top + 1; y < 3; y++) rows[y][x] = y === 2 ? dark : c;
        rows[3][x + Math.sign(9 - x)] = 'h';
    });
    for (const [x, y, c] of marks) rows[y][x] = c;
    return grid(rows.map((r) => r.join('')));
}

const dir = 'mods/weapons/src/main/resources/assets/slop_weapons/textures/item/archery';
fs.mkdirSync(dir, { recursive: true });
const write = (name, px) => fs.writeFileSync(dir + '/' + name + '.png', encode(16, 16, px));

// A generated item model can tint each layer once. Separate the three shades of metal
// so the hook keeps its bright edge even when the metal itself is nearly black.
function masks(name, px) {
    const cord = new Uint8ClampedArray(px);
    for (const gray of [140, 190, 240]) {
        const layer = new Uint8ClampedArray(px.length);
        for (let i = 0; i < px.length; i += 4) {
            if (px[i] === gray && px[i+1] === gray && px[i+2] === gray) {
                layer.fill(255, i, i+4);
                cord.fill(0, i, i+4);
            }
        }
        write(name + '_' + gray, layer);
    }
    if (cord.some(Boolean)) write(name + '_cord', cord);
}

for (const head of Object.keys(heads)) {
    masks('head_' + head, grid(heads[head]));
    masks('bundle_' + head, bundle(head));
}
for (const [name, rows] of Object.entries(shafts)) write('shaft_' + name, grid(rows));
for (const rarity of Object.keys(quivers)) write('quiver_' + rarity, quiver(rarity));
