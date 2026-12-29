// node mods/metals/art/draw.mjs [armor]: writes every picture and model of the metals into the mod. With "armor" also the
// armor, which takes a while. Colors are in metals.mjs, shapes in ores, items, tools, swords, relief (blocks), cuts and armor.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { save } from '../../armor/art/export.mjs';
import { legendary } from './armor.mjs';
import { cuts } from './cuts.mjs';
import { blend, cast, ingot, mined, nugget, raw } from './items.mjs';
import { hexOf, metals, played, trim } from './metals.mjs';
import { homes, ore } from './ores.mjs';
import { block, crater, rubble } from './relief.mjs';
import { fire, flow, screen } from './screen.mjs';
import { hammer, spark } from './smithy.mjs';
import { kinds, tool } from './tools.mjs';
import { workshops } from './workshops.mjs';

const assets = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources/assets/slop_metals/');
const file = (name, data) => {
    const to = path.join(assets, name);
    fs.mkdirSync(path.dirname(to), { recursive: true });
    fs.writeFileSync(to, data);
};
const json = (name, data) => file(name, `${JSON.stringify(data, null, 2)}\n`);
const moves = (name, frametime) => json(`textures/${name}.png.mcmeta`, { animation: { frametime } });
const picture = (name, { png, ticks }) => { file(`textures/${name}.png`, png()); if (ticks) moves(name, ticks); };
const at = (name) => `slop_metals:${name}`;

const item = (name, pic, parent = 'generated') => { picture(`item/${name}`, pic); json(`models/item/${name}.json`, { parent: `minecraft:item/${parent}`, textures: { layer0: at(`item/${name}`) } }); };
const cube = (name, pic) => {
    picture(`block/${name}`, pic);
    json(`models/block/${name}.json`, { parent: 'minecraft:block/cube_all', textures: { all: at(`block/${name}`) } });
    json(`models/item/${name}.json`, { parent: at(`block/${name}`) });
    json(`blockstates/${name}.json`, { variants: { '': { model: at(`block/${name}`) } } });
};

// The rock is the game's own block. The second cube shows the ore on it, with a tint index by which the client knows it
// and lets its pixels shine through.
const faces = (texture, more) => Object.fromEntries(['down', 'up', 'north', 'south', 'west', 'east'].map((side) => [side, { texture: texture(side), cullface: side, ...more }]));
const whole = { from: [0, 0, 0], to: [16, 16, 16] };
json('models/block/ore.json', { parent: 'minecraft:block/block', elements: [
    { ...whole, faces: faces((side) => (side === 'up' || side === 'down' ? '#end' : '#side')) },
    { ...whole, faces: faces(() => '#ore', { tintindex: 1 }) },
] });
for (const id of new Set(homes.map((h) => h.id))) for (const v of [0, 1, 2]) picture(`block/${id}_ore_${v}`, ore(id, v));
for (const { id, name, side, end } of homes) {
    for (const v of [0, 1, 2]) json(`models/block/${name}_${v}.json`, { parent: at('block/ore'), textures: { side, end, ore: at(`block/${id}_ore_${v}`), particle: side } });
    json(`models/item/${name}.json`, { parent: at(`block/${name}_0`) });
    json(`blockstates/${name}.json`, { variants: { '': [0, 1, 2].map((v) => ({ model: at(`block/${name}_${v}`) })) } });
}
cube('crater_rock', crater());
for (const id of cast) { cube(`${id}_block`, block(id)); item(`${id}_ingot`, ingot(id)); item(`${id}_nugget`, nugget(id)); }
for (const id of mined) { cube(`raw_${id}_block`, rubble(id)); item(`raw_${id}`, raw(id)); }
item('bronze_blend', blend(['copper', 0.75], ['tin']));
item('steel_blend', blend(['steel', 0.45], ['netherite']));
for (const id of ['copper', 'steel', ...played]) for (const kind of kinds) if (kind !== 'sword' || played.includes(id)) item(`${id}_${kind}`, tool(id, kind), 'handheld');

workshops(assets);
picture('item/smithing_hammer', hammer());
picture('particle/spark', spark());
// Trims, from light to dark as the game's.
for (const id of ['cobalt', 'bloodiron', 'wraithsteel', 'wrathsteel']) file(`textures/trims/color_palettes/${id}.png`, trim(id));
file('textures/gui/container/nether_fired_furnace.png', screen());
for (const [name, png] of [['lit_progress', fire()], ['burn_progress', flow()]]) { const to = `gui/sprites/container/nether_fired_furnace/${name}`; file(`textures/${to}.png`, png); moves(to, 2); }

// What our own weapons are colored with, once these are materials there.
for (const id of played) json(`weapon_looks/material/${id}.json`, { color: hexOf(metals[id].ramp[3]), fleck: hexOf(metals[id].odd[0]), ...(metals[id].spark ? { light: metals[id].spark } : {}) });

if (process.argv.includes('armor')) for (const id of played) {
    for (const [cut, make] of Object.entries(cuts)) save(`${cut}_${id}`, (_, slim) => make(id, slim), assets, [1]);
    if (legendary[id]) save(`plate_${id}`, (_, slim) => legendary[id](slim), assets, [5]);
}
