// node mods/metals/art/draw.mjs: writes every picture and model of the metals into the mod.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { encode } from '../../weapons/art/canvas.mjs';
import { block, blockPace, ingot, nugget, raw } from './items.mjs';
import { metals } from './metals.mjs';
import { crater, craterColors, ores, pace } from './ores.mjs';
import { strip } from './pic.mjs';
import { forged, sword } from './swords.mjs';
import { workshops } from './workshops.mjs';

export const assets = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources/assets/slop_metals');
const file = (name, data) => {
    const to = path.join(assets, name);
    fs.mkdirSync(path.dirname(to), { recursive: true });
    fs.writeFileSync(to, data);
};
const moving = (name, frames, metal, ticks) => {
    file(`textures/block/${name}.png`, strip(frames, metal).png());
    if (frames.length > 1) file(`textures/block/${name}.png.mcmeta`, `${JSON.stringify({ animation: { frametime: ticks } })}\n`);
};
if (process.argv[1] === url.fileURLToPath(import.meta.url)) {
    // Only what lies in the rock, for a model that shows the game's own rock below it.
    for (const [name, draw] of Object.entries(ores)) moving(`${name}_ore_overlay`, draw(), name, pace[name]);
    moving('crater_rock', [crater()], craterColors);
    for (const [name, draw] of Object.entries(block)) moving(`${name}_block`, draw(), name, blockPace[name]);
    for (const [prefix, suffix, set] of [['raw_', '', raw], ['', '_ingot', ingot], ['', '_nugget', nugget]]) for (const [name, draw] of Object.entries(set)) file(`textures/item/${prefix}${name}${suffix}.png`, strip([draw()], name).png());
    workshops(assets);
    // Swords are drafts: common and legendary, for the hand and for a slot.
    for (const name of forged) for (const [form, rarity] of [[1, 'common'], [5, 'legendary']]) for (const icon of [false, true]) {
        const n = icon ? 16 : 32;
        file(`textures/item/draft/${name}_sword_${rarity}${icon ? '_icon' : ''}.png`, encode(n, n, sword(name, form, icon)));
    }
    console.log(Object.keys(metals).join(', '));
}
