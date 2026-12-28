// Aveline's sparks and ash, 8x8 each: slivers of her cold light, and flakes of what she was. Run with node; writes them.
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import { png } from '../../../mob-affixes/art/scripts/lib.mjs';

const COLORS = { w: [226, 255, 250], t: [124, 240, 226], d: [44, 158, 156], g: [196, 194, 188], m: [138, 134, 134], k: [74, 68, 76], b: [40, 34, 44] };
const PICTURES = {
    aveline_spark_0: ['........', '.....d..', '....td..', '....t...', '...wt...', '...t....', '..d.....', '........'],
    aveline_spark_1: ['........', '........', '...d....', '...wt...', '....td..', '........', '........', '........'],
    aveline_spark_2: ['........', '..d.....', '..tt....', '...w....', '....t...', '....d...', '........', '........'],
    aveline_ash_0: ['........', '...mm...', '..mggm..', '.kmgmk..', '..kmmmk.', '...kk...', '........', '........'],
    aveline_ash_1: ['........', '........', '..km....', '..mgmk..', '...mmgk.', '....kb..', '........', '........'],
    aveline_ash_2: ['........', '....k...', '...mm...', '..kmgm..', '...bmk..', '....b...', '........', '........'],
    aveline_ash_3: ['........', '........', '...bk...', '..bkmk..', '..kkb...', '...b....', '........', '........'],
};
const out = fileURLToPath(new URL('../../src/main/resources/assets/slop_bosses/', import.meta.url));
fs.mkdirSync(out + 'textures/particle', { recursive: true });
fs.mkdirSync(out + 'particles', { recursive: true });
for (const [name, rows] of Object.entries(PICTURES)) {
    const px = new Uint8ClampedArray(8 * 8 * 4);
    rows.forEach((row, y) => [...row].forEach((c, x) => c !== '.' && px.set([...COLORS[c], 255], (y * 8 + x) * 4)));
    fs.writeFileSync(`${out}textures/particle/${name}.png`, png(8, 8, px));
}
for (const kind of ['aveline_spark', 'aveline_ash']) {
    const textures = Object.keys(PICTURES).filter((n) => n.startsWith(kind)).map((n) => `slop_bosses:${n}`);
    fs.writeFileSync(`${out}particles/${kind}.json`, JSON.stringify({ textures }, null, 2) + '\n');
}
