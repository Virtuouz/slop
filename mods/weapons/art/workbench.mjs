// Draws the weapon workbench: its model, block textures and screen. Run: node mods/weapons/art/workbench.mjs
import path from 'node:path';
import url from 'node:url';
import { bench, gem, ingot, iron, ironDark, ironLight, leatherDark, steel, woodDark, woodLight } from './bench.mjs';

const assets = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources/assets/slop_weapons');
const { image, materials, box, turn, model, screen } = bench(assets, 76);

materials('workbench');
{
    // The faces of the table's edge use rows 2 to 5.
    const t = image(16, 16);
    t.boards(0, 0, 16, 16, 16);
    t.rect(0, 2, 16, 1, woodLight, 8);
    t.rect(0, 5, 16, 1, woodDark, 6);
    t.plate(0, 2, 3, 4, [[1, 1]]);
    t.plate(13, 2, 3, 4, [[1, 1]]);
    t.save('block/workbench_side');
}
{
    const t = image(16, 16);
    t.boards(0, 0, 16, 16, 4);
    for (const x of [0, 13]) for (const y of [0, 13]) t.plate(x, y, 3, 3, [[1, 1]]);
    // The scars of many blades.
    for (let i = 0; i < 4; i++) t.set(5 + i, 7 - i, woodLight);
    for (let i = 0; i < 3; i++) t.set(10 + i, 9 - i, woodDark);
    t.save('block/workbench_top');
}
{
    // A whetstone, worn pale along its middle.
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, [94, 106, 112], 12);
    for (let y = 2; y < 16; y += 4) t.rect(0, y, 16, 1, [126, 138, 142], 8);
    t.save('block/workbench_whetstone');
}

// A table on four legs, with a shelf for stock.
for (const x of [1, 12]) for (const z of [1, 12]) {
    box('post', [x, 1, z], [x + 3, 10, z + 3]);
    box('iron', [x - 0.25, 0, z - 0.25], [x + 3.25, 1.5, z + 3.25]);
}
box('wood', [2, 3, 2], [14, 4, 14]);
box('side', [0, 10, 0], [16, 14, 16], { up: 'top', down: 'wood' });
// Bars and a roll of grip leather on the shelf.
box('iron', [4.5, 4, 3], [5.75, 5.25, 13]);
box('steel', [6.25, 4, 3.5], [7.5, 5.25, 13.5]);
box('iron', [5.4, 5.25, 3.2], [6.65, 6.5, 12.6]);
box('leather', [9, 4, 4], [11.5, 6.5, 12]);
// The vise, bolted over the front edge, with its screw and handle.
box('iron', [10, 9, -0.75], [14, 14.5, 0]);
box('iron', [10, 14, 0], [14, 15, 4]);
box('iron', [10.25, 15, 2.75], [13.75, 17, 4]);
box('iron', [10.25, 11.5, -2], [13.75, 17, -0.75]);
box('steel', [10.25, 16, 2.25], [13.75, 17, 2.75]);
box('steel', [10.25, 16, -0.75], [13.75, 17, -0.25]);
box('steel', [11.5, 12.5, -3.25], [12.5, 13.5, -2]);
box('steel', [9.75, 12.75, -3], [14.25, 13.25, -2.5]);
// The grip jig: two notched blocks that hold a plain sword while its grip is wound.
for (const x of [3, 11]) {
    box('post', [x, 14, 10.5], [x + 1.5, 15, 14.5]);
    box('post', [x, 15, 10.5], [x + 1.5, 16.25, 11.5]);
    box('post', [x, 15, 13.5], [x + 1.5, 16.25, 14.5]);
}
box('steel', [0.5, 15, 11.9], [10, 15.5, 13.1]);
box('iron', [9.75, 14.75, 10.9], [10.6, 15.75, 14.1]);
box('leather', [10.6, 14.9, 12], [14.4, 15.7, 13]);
box('brass', [14.4, 14.75, 11.9], [15.4, 15.85, 13.1]);
// A whetstone in its tray.
box('post', [1, 14, 5.5], [8, 14.5, 8.75]);
box('whetstone', [1.5, 14.5, 6], [7.5, 15.5, 8.25]);
// Two files next to it, one a little askew.
box('steel', [3.5, 14, 3.6], [8, 14.4, 4.2]);
box('post', [1.25, 14, 3.4], [3.5, 14.7, 4.4]);
box('steel', [3.75, 14, 1.6], [8.25, 14.4, 2.2], turn('y', 22.5, [3.5, 14, 2]));
box('post', [1.5, 14, 1.4], [3.75, 14.7, 2.4], turn('y', 22.5, [3.5, 14, 2]));
model('weapon_workbench', Object.fromEntries(['wood', 'post', 'side', 'top', 'iron', 'steel', 'leather', 'brass', 'whetstone']
    .map((name) => [name, `slop_weapons:block/workbench_${name}`])), 'wood');

const sword = ['.........#', '........#.', '.......#..', '......#...', '.....#....', '.#..#.....', '..##......', '..##......', '.#..#.....', '#.........'];
screen('weapon_workbench', { edge: ironLight, slot: [56, 52, 52], mark: [98, 92, 90] }, (t, w, h) => {
    // A wooden frame with iron corners around a dark plate.
    t.rect(0, 0, w, h, [14, 11, 10]);
    t.boards(1, 1, w - 2, h - 2, 9);
    t.rect(4, 4, w - 8, h - 8, [16, 14, 14]);
    t.rect(5, 5, w - 10, h - 10, [42, 38, 38], 5);
    for (const x of [1, w - 13]) for (const y of [1, h - 13]) {
        const left = x === 1, top = y === 1;
        t.rect(x, top ? y : y + 8, 12, 4, iron, 8);
        t.rect(left ? x : x + 8, y, 4, 12, iron, 8);
        t.rect(x, top ? y : y + 11, 12, 1, top ? ironLight : ironDark, 6);
        for (const [i, j] of [[1, 1], [9, 1], [1, 9]]) t.set(left ? x + 1 + i : x + 10 - i, top ? y + 1 + j : y + 10 - j, steel);
    }
    // A strip of iron under the upper half, held by rivets.
    t.rect(8, 117, w - 16, 1, ironLight, 10);
    t.rect(8, 118, w - 16, 1, leatherDark, 6);
    for (let x = 12; x < w - 8; x += 19) t.set(x, 117, steel);
}, [sword, ingot, gem]);
