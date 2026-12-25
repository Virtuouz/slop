// Draws the armor workbench: its model, block textures and screen. Run: node mods/armor/art/workbench.mjs
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { encode } from '../../weapons/art/canvas.mjs';

const assets = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources/assets/slop_armor');
const write = (name, data) => {
    const file = path.join(assets, name);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, data);
};

// The same noise every run, so the files don't change without a reason.
let seed = 298;
const random = () => {
    seed = (seed * 1103515245 + 12345) % 2147483648;
    return seed / 2147483648;
};

function image(width, height) {
    const pixels = new Uint8ClampedArray(width * height * 4);
    const set = (x, y, [r, g, b]) => pixels.set([r, g, b, 255], (y * width + x) * 4);
    const rect = (x, y, w, h, color, noise = 0) => {
        for (let j = y; j < y + h; j++) {
            for (let i = x; i < x + w; i++) {
                const n = Math.round((random() - 0.5) * noise);
                set(i, j, color.map((c) => c + n));
            }
        }
    };
    return { set, rect, save: (name) => write(`textures/${name}.png`, encode(width, height, pixels)) };
}

// Grave slate, black iron, bone, tanned hide and an ember.
const slate = [48, 52, 60], slateDark = [28, 30, 37], slateLight = [76, 82, 92];
const iron = [62, 60, 68], ironDark = [34, 32, 39], ironLight = [122, 120, 132];
const bone = [200, 188, 154], boneDark = [150, 134, 100], boneLight = [222, 214, 186];
const hide = [104, 66, 44], hideDark = [70, 42, 29], ember = [214, 70, 34], emberLight = [255, 168, 84];

{
    // Cracked slate.
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, slate, 12);
    for (const y of [5, 11]) t.rect(0, y, 16, 1, slateDark, 6);
    for (const [x, y] of [[4, 0], [11, 0], [7, 6], [14, 6], [2, 12], [9, 12]]) t.rect(x, y, 1, y === 12 ? 4 : 5, slateDark, 6);
    for (const [x, y] of [[5, 1], [12, 1], [8, 7], [3, 13], [10, 13], [1, 6]]) t.rect(x, y, 2, 1, slateLight, 8);
    t.save('block/armor_workbench_slate');
}
{
    // The faces of the slab's edge use rows 7 to 9.
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, slate, 10);
    t.rect(0, 7, 16, 1, slateLight, 8);
    t.rect(0, 9, 16, 1, slateDark, 6);
    for (const x of [0, 13]) {
        t.rect(x, 7, 3, 3, ironDark, 8);
        t.set(x + 1, 8, ironLight);
    }
    // Teeth, set into the stone.
    for (const x of [5, 7, 9]) {
        t.set(x, 8, boneLight);
        t.set(x, 9, boneDark);
        t.set(x + 1, 8, bone);
    }
    t.save('block/armor_workbench_side');
}
{
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, slateDark, 8);
    t.rect(1, 1, 14, 14, slate, 12);
    // A ring cut into the stone around the torso.
    for (let a = 0; a < 64; a++) {
        const x = Math.round(7.5 + 6 * Math.cos(a / 64 * Math.PI * 2)), y = Math.round(7.5 + 6 * Math.sin(a / 64 * Math.PI * 2));
        t.set(x, y, a % 8 < 2 ? [120, 40, 28] : slateDark);
    }
    for (const [x, y] of [[0, 0], [13, 0], [0, 13], [13, 13]]) {
        t.rect(x, y, 3, 3, ironDark, 8);
        t.set(x + 1, y + 1, ironLight);
    }
    t.save('block/armor_workbench_top');
}
{
    const t = image(16, 16);
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
        const r = random();
        t.set(x, y, r < 0.12 ? boneDark : r < 0.3 ? boneLight : bone);
    }
    t.save('block/armor_workbench_bone');
}
{
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, iron, 10);
    for (const y of [0, 8]) t.rect(0, y, 16, 1, ironLight, 10);
    for (const y of [7, 15]) t.rect(0, y, 16, 1, ironDark, 6);
    for (const [x, y] of [[3, 4], [11, 4], [3, 12], [11, 12]]) t.set(x, y, ironLight);
    t.save('block/armor_workbench_iron');
}
{
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, hide, 12);
    for (let x = 1; x < 16; x += 3) for (const y of [1, 14]) t.set(x, y, boneDark);
    t.rect(0, 0, 16, 1, hideDark, 6);
    t.rect(0, 15, 16, 1, hideDark, 6);
    t.save('block/armor_workbench_hide');
}
{
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, ember, 40);
    for (let i = 0; i < 16; i += 2) t.set(i, (i * 5) % 16, emberLight);
    t.save('block/armor_workbench_ember');
}

// The model: a slab on a pillar, and a dead man's ribs as the stand for the armor.
const elements = [];
const box = (texture, from, to, more = {}) => {
    const [x0, y0, z0] = from, [x1, y1, z1] = to;
    const wrap = (a, b) => (b > 16 ? [16 - (b - a), 16] : a < 0 ? [0, b - a] : [a, b]);
    const uv = (u0, u1, v0, v1) => {
        const [a, b] = wrap(u0, u1), [c, d] = wrap(v0, v1);
        return [a, c, b, d];
    };
    const face = (u0, u1, v0, v1, t = texture) => ({ uv: uv(u0, u1, v0, v1), texture: `#${t}` });
    elements.push({
        from, to, ...(more.rotation ? { rotation: more.rotation } : {}), ...(more.bright ? { shade: false } : {}),
        faces: {
            north: face(16 - x1, 16 - x0, 16 - y1, 16 - y0),
            south: face(x0, x1, 16 - y1, 16 - y0),
            west: face(z0, z1, 16 - y1, 16 - y0),
            east: face(16 - z1, 16 - z0, 16 - y1, 16 - y0),
            up: face(x0, x1, z0, z1, more.up ?? texture),
            down: face(x0, x1, 16 - z1, 16 - z0, more.down ?? texture),
        },
    });
};
box('slate', [1, 0, 1], [15, 2, 15]);
box('slate', [3, 2, 3], [13, 6, 13]);
for (const [x, z] of [[2, 2], [12, 2], [2, 12], [12, 12]]) box('iron', [x, 2, z], [x + 2, 6, z + 2]);
box('side', [0, 6, 0], [16, 9, 16], { up: 'top', down: 'slate' });
// Spine and breastbone.
box('bone', [7.25, 9, 10], [8.75, 16, 11.25]);
box('bone', [7.4, 10.5, 4.6], [8.6, 14.5, 5.4]);
// Ribs, the lowest pair open at the front.
[[9.75, 4.5, false], [11.25, 4, true], [12.75, 4, true], [14.25, 4.5, true]].forEach(([y, x, closed]) => {
    for (const left of [true, false]) {
        const side = (a, b) => (left ? [a, b] : [16 - b, 16 - a]);
        const put = (a, b, z0, z1) => {
            const [x0, x1] = side(a, b);
            box('bone', [x0, y, z0], [x1, y + 0.75, z1]);
        };
        put(x + 0.75, 7.25, 10, 10.75);
        put(x, x + 0.75, closed ? 5.4 : 7, 10.5);
        if (closed) put(x + 0.5, 7.4, 4.75, 5.5);
    }
});
// What glows where the heart was.
box('ember', [7.1, 11.8, 7], [8.9, 13.6, 8.8], { bright: true });
// One shoulder plate is done, the other isn't.
box('iron', [2.75, 14.75, 5], [6, 16, 11]);
box('iron', [2.5, 12.5, 5.5], [3.25, 15, 10.5]);
// Hide, a needle and two rivets on the slab.
box('hide', [10, 9, 1], [15, 9.4, 4]);
box('bone', [9, 9.4, 2.2], [14, 9.7, 2.5], { rotation: { origin: [12, 9.5, 2.5], axis: 'y', angle: 22.5 } });
box('iron', [2, 9, 2], [3, 9.6, 3]);
box('iron', [4, 9, 1.4], [5, 9.6, 2.4]);
const round = (value) => (typeof value === 'number' ? Math.round(value * 1000) / 1000 : value);
write('models/block/armor_workbench.json', `${JSON.stringify({
    parent: 'minecraft:block/block',
    textures: Object.fromEntries([['particle', 'slate'], ...['slate', 'side', 'top', 'bone', 'iron', 'hide', 'ember'].map((n) => [n, n])]
        .map(([key, name]) => [key, `slop_armor:block/armor_workbench_${name}`])),
    elements,
}, (key, value) => round(value), 2)}\n`);

{
    // The screen, 176 by 214 in the corner of a 256 square. Places are those of every bench.
    const t = image(256, 256);
    const w = 176, h = 214;
    t.rect(0, 0, w, h, [9, 10, 13]);
    t.rect(1, 1, w - 2, h - 2, slateDark, 5);
    t.rect(3, 3, w - 6, h - 6, [33, 36, 43], 5);
    // Cracks in the slate.
    for (const [x, y, n, d] of [[150, 4, 12, 1], [10, 118, 10, -1], [160, 206, 9, -1]]) {
        for (let i = 0; i < n; i++) t.set(x + d * i, y + Math.floor(i * 0.7), [20, 22, 27]);
    }
    // Rib ends hold the frame on both sides.
    for (let y = 14; y < h - 10; y += 14) {
        for (const [x, d] of [[0, 1], [w - 1, -1]]) {
            for (let i = 0; i < 5; i++) {
                t.set(x + d * i, y + (i > 2 ? 1 : 0), i === 4 ? boneDark : bone);
                t.set(x + d * i, y + 1 + (i > 2 ? 1 : 0), boneDark);
            }
        }
    }
    // An ember seam under the upper half.
    for (let x = 8; x < w - 8; x++) t.set(x, 117, random() < 0.15 ? ember : [104, 40, 26]);
    const slot = (x, y) => {
        t.rect(x - 1, y - 1, 18, 18, [12, 13, 17]);
        t.rect(x, y, 17, 17, slateLight);
        t.rect(x, y, 16, 16, [50, 54, 62], 4);
    };
    // The item, the material, a part or gem, the inventory and the hotbar.
    slot(15, 20);
    slot(15, 40);
    slot(15, 60);
    const mark = [84, 90, 102];
    // A breastplate, a scrap of hide and a gem show what goes where.
    const draw = (x0, y0, rows) => rows.forEach((row, y) => [...row].forEach((c, x) => c === '#' && t.set(x0 + x, y0 + y, mark)));
    draw(18, 23, ['##......##', '#.#....#.#', '#..####..#', '#........#', '.#......#.', '..#....#..', '..#....#..', '..#....#..', '..#....#..', '..######..']);
    draw(18, 43, ['..#..##...', '.#.##..#..', '#.......#.', '#........#', '.#.......#', '#.......#.', '#........#', '.#..#...#.', '..##.###..']);
    draw(18, 63, ['...####...', '..#....#..', '.#......#.', '#...##...#', '#..#.....#', '.#......#.', '..#....#..', '...#..#...', '....##....']);
    for (let row = 0; row < 3; row++) for (let c = 0; c < 9; c++) slot(8 + c * 18, 132 + row * 18);
    for (let c = 0; c < 9; c++) slot(8 + c * 18, 190);
    // The list and the line that says what will happen.
    t.rect(41, 33, 129, 58, [15, 16, 20], 3);
    t.rect(7, 93, w - 14, 22, [17, 18, 23], 3);
    t.save('gui/armor_workbench');
}
