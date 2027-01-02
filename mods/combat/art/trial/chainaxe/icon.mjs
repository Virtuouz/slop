import {writeFileSync, mkdirSync} from 'node:fs';
import {circ, line, oval, paint, poly, raster} from '../../../../weapons/art/pix.mjs';
import {encode} from '../../../../weapons/art/canvas.mjs';

const out = new URL('../../../../weapons/src/main/resources/assets/slop_weapons/weapon_looks/chain_axe/metal/', import.meta.url);
mkdirSync(out, {recursive:true});
const grip = [
    line('leather', [[4, 0, 4], [15, 0, 4]]),
    circ('m', 4, 0, 2.6), circ('m', 15, 0, 2.6)
];
for (const [u,v] of [[18,-1],[21,-3],[24,-3],[27,-1]]) {
    grip.push(oval('m', u, v, 2.7, 2), oval('hole', u, v, 1.2, .6));
}
const head = [
    line('wood', [[28,0,4],[39,0,4]]),
    poly('m', [[32,4],[37,4],[38,-3],[40,-6],[36,-9],[31,-11],[26,-11],[31,-6]]),
    poly('m', [[26,-11],[32,-9],[39,-5],[40,-6],[36,-10],[31,-12]]),
    circ('dark',34,0,2.5), circ('m',34,0,1.3)
];
for (const [name, shapes] of [['axe_head',head], ['chain_grip',grip]]) {
    for (const size of [16,32]) {
        const icon = size === 16;
        const pixels = paint(raster(shapes, size, icon ? 4 : 7), icon);
        writeFileSync(new URL(name + (icon ? '_icon' : '') + '.png', out), encode(size,size,pixels));
    }
}
