// Draws the tooltip frames of rolled weapons and writes the styles that use them:
//
//   node mods/weapons/art/tooltips.mjs
//
// The frames are Slop Tooltips' own ornaments, so its art script draws them. Nothing of that is
// needed to run either mod.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { CHOSEN, directions, draw } from '../../tooltips/art/draw.mjs';

const resources = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources');

// The names say when a weapon wears one: see TooltipFrames. Ornaments grow with the grade, so the
// rarity reads without color. From grade 6 on they move.
const styles = {
    'rarity/common': { grade: 1, accent: '#a8a8a8', picture: true },
    'rarity/uncommon': { grade: 2, accent: '#5bae4a', picture: true },
    'rarity/rare': { grade: 3, accent: '#4f7bd9', picture: true },
    'rarity/epic': { grade: 4, accent: '#9b59d0', picture: true },
    'rarity/legendary': { grade: 5, accent: '#e0902f', picture: true },
    'tier/5': { grade: 6, accent: '#e0602f', picture: true },
    'named/gravemaker': { grade: 6, accent: '#7fd8b0', picture: true, named: true },
};

for (const folder of ['tooltip_styles', 'textures/tooltip']) {
    fs.rmSync(path.join(resources, 'assets/slop_weapons', folder), { recursive: true, force: true });
}
draw(resources, directions[CHOSEN], 'slop_weapons', styles);
