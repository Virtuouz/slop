// Draws the armor workbench: its model, block textures and screen. Run: node mods/armor/art/workbench.mjs
import path from 'node:path';
import url from 'node:url';
import { flame, saveBlock, saveShines } from '../../../core/art/moving.mjs';
import { bench, brass, brassDark, brassLight, gem, ingot, ironDark, leather, leatherDark, leatherLight, stone, stoneDark, stoneLight, woodDark, woodLight } from '../../weapons/art/bench.mjs';

const assets = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources/assets/slop_armor');
const { image, materials, box, cross, turn, model, screen } = bench(assets, 298);

materials('armor_workbench');
{
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, stone, 14);
    for (const y of [1, 5, 9, 13]) t.rect(0, y, 16, 1, stoneDark, 6);
    for (const y of [2, 6, 10, 14]) t.rect(0, y, 16, 1, stoneLight, 10);
    for (const [y, joints] of [[2, [4, 11]], [6, [1, 8]], [10, [5, 12]], [14, [2, 9]]]) {
        for (const x of joints) t.rect(x, y, 1, Math.min(3, 16 - y), stoneDark, 6);
    }
    t.save('block/armor_workbench_stone');
}
{
    // The faces of the table's edge use rows 7 to 9: leather nailed around the wood.
    const t = image(16, 16);
    t.boards(0, 0, 16, 16, 16);
    t.rect(0, 7, 16, 1, woodLight, 8);
    t.rect(0, 8, 16, 1, leather, 10);
    t.rect(0, 9, 16, 1, leatherDark, 8);
    for (let x = 5; x < 12; x += 5) t.set(x, 8, brass);
    t.plate(0, 7, 3, 3, [[1, 1]]);
    t.plate(13, 7, 3, 3, [[1, 1]]);
    t.save('block/armor_workbench_side');
}
{
    // A leather mat keeps plates from being scratched.
    const t = image(16, 16);
    t.boards(0, 0, 16, 16, 4);
    t.rect(2, 2, 12, 12, leatherDark, 8);
    t.rect(3, 3, 10, 10, leather, 12);
    for (let i = 3; i < 13; i += 2) for (const [x, y] of [[i, 2], [i, 13], [2, i], [13, i]]) t.set(x, y, leatherLight);
    for (const x of [0, 13]) for (const y of [0, 13]) t.plate(x, y, 3, 3, [[1, 1]]);
    t.save('block/armor_workbench_top');
}
saveBlock(assets, 'armor_workbench_flame', flame(5, 7), 2);
saveShines(assets, 'armor_workbench', ['slop_armor:block/armor_workbench_flame']);
{
    const t = image(16, 16);
    t.rect(0, 0, 16, 16, [44, 122, 116], 26);
    for (let i = 0; i < 16; i += 2) t.set(i, (i * 5) % 16, [142, 222, 208]);
    t.save('block/armor_workbench_gem');
}

// A heavy table top on a foot of masonry, so that nothing gives way under the hammer.
box('stone', [1, 0, 1], [15, 2, 15]);
box('stone', [3, 2, 3], [13, 6, 13]);
for (const x of [2, 12]) for (const z of [2, 12]) box('post', [x, 2, z], [x + 2, 6, z + 2]);
box('side', [0, 6, 0], [16, 9, 16], { up: 'top', down: 'wood' });
// The stand: a leather-covered body on a post, with a neck to lift it by.
box('iron', [6, 9, 7.5], [10, 9.5, 11.5]);
box('post', [7.25, 9.5, 8.75], [8.75, 10.5, 10.25]);
box('leather', [5.5, 10.5, 7.5], [10.5, 12, 11.5]);
box('leather', [4.75, 12, 7], [11.25, 15.5, 12]);
box('leather', [4, 14, 7.75], [12, 15.75, 11.25]);
box('post', [7, 15.5, 8.5], [9, 17, 10.5]);
box('brass', [6.75, 17, 8.25], [9.25, 17.5, 10.75]);
// A breastplate, strapped on to be fitted, and one shoulder that is done.
box('steel', [5, 12.25, 6.25], [11, 14, 7]);
for (const x of [5, 9]) box('steel', [x, 14, 6.4], [x + 2, 15.25, 7]);
box('iron', [5.5, 10.4, 6.35], [10.5, 10.9, 7.5]);
box('steel', [5.75, 10.75, 6.5], [10.25, 12.25, 7.5]);
box('steel', [7.6, 11, 5.9], [8.4, 13.75, 6.5]);
box('leather', [4.6, 12.75, 6.6], [11.4, 13.25, 12.2]);
box('steel', [3.4, 14.5, 7.25], [5.5, 16.25, 11.75]);
box('steel', [3, 13.25, 7.5], [3.75, 15.25, 11.5]);
// The jeweler's lamp, and under it a gem in a brass cup.
box('brass', [12.25, 9, 4.75], [15, 9.5, 7.5]);
box('brass', [13.25, 9.5, 5.75], [14, 10.5, 6.5]);
box('brass', [12.1, 10.5, 4.6], [15.15, 11, 7.65]);
for (const x of [12.1, 14.8]) for (const z of [4.6, 7.3]) box('iron', [x, 11, z], [x + 0.35, 14.75, z + 0.35]);
cross('flame', [13.625, 11, 6.125], [2.5, 3.5], [5, 7]);
box('brass', [12.1, 14.75, 4.6], [15.15, 15.25, 7.65]);
box('brass', [12.95, 15.25, 5.45], [14.3, 15.85, 6.8]);
box('brass', [11.5, 9, 1.75], [13.5, 9.75, 3.75]);
box('gem', [12, 9.75, 2.25], [13, 10.75, 3.25], turn('y', 45, [12.5, 10, 2.75]));
// The plate stake: a mushroom of iron, for beating plates round.
box('iron', [1.25, 9, 3], [3.75, 9.75, 5.5]);
box('iron', [2, 9.75, 3.75], [3, 11.75, 4.75]);
box('steel', [1, 11.75, 2.75], [4, 12.5, 5.75]);
box('steel', [1.5, 12.5, 3.25], [3.5, 13, 5.25]);
// A hammer on the mat and rivets beside it.
box('post', [5.5, 9, 2.4], [9.75, 9.6, 3.1], turn('y', -22.5, [7, 9, 2.75]));
box('iron', [4.4, 9, 1.75], [5.6, 10.1, 3.75], turn('y', -22.5, [7, 9, 2.75]));
for (const [x, z] of [[9.5, 1], [10.4, 1.6], [9.6, 4.6], [10.6, 4.9]]) box('brass', [x, 9, z], [x + 0.6, 9.4, z + 0.6]);
model('armor_workbench', Object.fromEntries(['stone', 'wood', 'post', 'side', 'top', 'iron', 'steel', 'leather', 'brass', 'flame', 'gem']
    .map((name) => [name, `slop_armor:block/armor_workbench_${name}`])), 'wood');

const breastplate = ['##......##', '#.#....#.#', '#..####..#', '#........#', '.#......#.', '..#....#..', '..#....#..', '..#....#..', '..#....#..', '..######..'];
screen('armor_workbench', { edge: [128, 104, 72], slot: [58, 48, 42], mark: [104, 88, 74] }, (t, w, h) => {
    // A leather apron stitched to an iron rim, with brass at the corners.
    t.rect(0, 0, w, h, [14, 11, 10]);
    t.rect(1, 1, w - 2, h - 2, ironDark, 8);
    t.rect(2, 2, w - 4, h - 4, leatherDark, 10);
    t.rect(6, 6, w - 12, h - 12, [48, 34, 27], 6);
    for (let x = 6; x < w - 6; x++) for (const y of [4, h - 5]) if (x % 4 < 2) t.set(x, y, leatherLight);
    for (let y = 6; y < h - 6; y++) for (const x of [4, w - 5]) if (y % 4 < 2) t.set(x, y, leatherLight);
    for (const x of [1, w - 8]) for (const y of [1, h - 8]) {
        t.rect(x, y, 7, 7, brassDark, 8);
        t.rect(x + 1, y + 1, 5, 5, brass, 12);
        t.rect(x + 2, y + 2, 3, 3, brassLight, 8);
        t.set(x + 3, y + 3, woodDark);
    }
    t.stitches(8, 117, w - 16);
}, [breastplate, ingot, gem]);
