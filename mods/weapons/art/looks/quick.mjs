// Every combination at 8 times its size, to look at while drawing: node quick.mjs <out folder>
import fs from 'node:fs';
import { materials, paint } from './pix.mjs';
import { canvas } from './draw.mjs';
import { cells, types } from './weapons.mjs';
import * as grave from './grave.mjs';
import * as alive from './alive.mjs';

for (const [name, look] of [['grave', grave], ['alive', alive]]) {
    const c = canvas(8 * 272, 3 * 272);
    Object.entries(types).forEach(([type, t], row) => {
        let col = 0;
        for (const blade of t.blades) for (const handle of t.handles) for (const m of ['iron', 'bone']) {
            c.image(paint(cells(look, type, blade, handle), materials[m]), 32, 32, col++ * 272 + 8, row * 272 + 8, 8);
        }
    });
    fs.writeFileSync(`${process.argv[2]}/quick_${name}.png`, c.png());
}
