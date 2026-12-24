// Puts the two drafts on the mod's sword for one picture in the real game. It writes into the
// mod's resources, so put them back afterwards: node ingame.mjs && ... && git checkout -- ../../src
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { N, materials, paint } from './pix.mjs';
import { encode } from './draw.mjs';
import { cells } from './weapons.mjs';
import { boxes } from './model.mjs';
import * as grave from './grave.mjs';
import * as alive from './alive.mjs';

const assets = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../../src/main/resources/assets/slop_weapons');
const write = (file, data) => fs.writeFileSync(path.join(assets, file), data);
const model = (name, extra) => write(`models/item/${name}.json`, JSON.stringify({
    parent: 'minecraft:item/handheld',
    textures: { layer0: `slop_weapons:item/${name}`, particle: `slop_weapons:item/${name}` },
    // Vanilla's first person cuts a 32 pixel blade off at the screen's edge: smaller and further in.
    display: { firstperson_righthand: { rotation: [0, -90, 25], translation: [-0.6, 2.6, 0.6], scale: [0.5, 0.5, 0.5] } },
    ...extra,
}));

/** Vanilla item model boxes: the picture spans 16 units, a pixel is half a unit. */
function elements(shape) {
    return boxes(shape, true).map(([x, y, w, h, d]) => {
        const uv = (x1, y1, x2, y2) => ({ uv: [x1 / 2, y1 / 2, x2 / 2, y2 / 2], texture: '#layer0' });
        return {
            from: [x / 2, 16 - (y + h) / 2, 8 - d / 4],
            to: [(x + w) / 2, 16 - y / 2, 8 + d / 4],
            faces: {
                south: uv(x, y, x + w, y + h),
                north: uv(x + w, y, x, y + h),
                west: uv(x, y, x + 1, y + h),
                east: uv(x + w - 1, y, x + w, y + h),
                up: uv(x, y, x + w, y + 1),
                down: uv(x, y + h - 1, x + w, y + h),
            },
        };
    });
}

// 1 and 2 are A at tiers I and V, 3 and 4 are B.
const drafts = [[grave, 1, false], [grave, 5, false], [alive, 1, true], [alive, 5, true]];
const overrides = drafts.map(([look, tier, solid], i) => {
    const name = `draft${i + 1}`, shape = cells(look, 'sword', 'straight_blade', 'short_grip', tier);
    write(`textures/item/${name}.png`, encode(N, N, paint(shape, materials.iron)));
    model(name, solid ? { elements: elements(shape) } : {});
    return { predicate: { custom_model_data: i + 1 }, model: `slop_weapons:item/${name}` };
});
write('models/item/sword.json', JSON.stringify({ parent: 'minecraft:item/handheld', textures: { layer0: 'slop_weapons:item/sword' }, overrides }));
