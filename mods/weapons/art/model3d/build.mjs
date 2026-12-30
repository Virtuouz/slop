// Writes the draft weapon models (#873) and a quick picture of each. From the root:
//
//   node mods/weapons/art/model3d/build.mjs                  all of them
//   node mods/weapons/art/model3d/build.mjs great_hammer     one, in under a second
//
// It writes mods/weapons/art/drafts/models3d/<weapon>/ (steel in the folder itself, bone and
// arcane in folders of their own, as weapon_looks has them) and build/review/model3d-<weapon>.png.
// Nothing here is in the game.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { canvas } from '../canvas.mjs';
import { UNIT, bounds, calibration, count } from './kit.mjs';
import { chain, held, moved, rx, ry, shot } from './scene.mjs';
import * as hammer from './great_hammer.mjs';
import * as ultra from './ultra_greatsword.mjs';

const here = path.dirname(url.fileURLToPath(import.meta.url));
export const drafts = path.join(here, '../drafts/models3d');
export const families = ['metal', 'bone', 'arcane'];
export const weapons = {
    great_hammer: { words: hammer.words, head: hammer.head, handle: hammer.handle },
    ultra_greatsword: { words: ultra.words, head: ultra.heads, handle: ultra.handles },
};

const made = new Map();
/** Handle and head of a weapon in one family, built once. */
export function parts(name, family) {
    const key = `${name}/${family}`;
    if (!made.has(key)) made.set(key, [weapons[name].handle[family](), weapons[name].head[family]()].map((p) => p.built()));
    return made.get(key);
}
/** The whole weapon as quads, in blocks, its middle at the origin and its length along +x. */
export function lying(name, family) {
    const all = parts(name, family), [[x0, x1], [y0, y1]] = bounds(all);
    return moved(all.flatMap((p) => p.quads(family)), held([(x0 + x1) / 2, (y0 + y1) / 2, 0], UNIT, [0, 0, 0], [1, 0, 0], [0, 0, 1]));
}
export const VIEWS = { side: rx(0), quarter: chain(rx(14), ry(-34), rx(40)), edge: rx(90), end: ry(-90) };

function write(name) {
    fs.rmSync(path.join(drafts, name), { recursive: true, force: true });
    const c = canvas(1500, 3 * 330, '#555768');
    families.forEach((family, row) => {
        const all = parts(name, family), folder = path.join(drafts, name, family === 'metal' ? '' : family);
        // The drafts already include their held scale. Undo it in picture space.
        for (const p of all) {
            p.pictureWidth = name === 'great_hammer' ? 4 : 0.85 * 2.685;
            p.write(folder);
        }
        const grip = all[0].sockets.grip;
        fs.writeFileSync(path.join(folder, 'calibration.json'), JSON.stringify(calibration(all, grip)) + '\n');
        const n = count(all), quads = lying(name, family);
        [['side', 300, 170], ['quarter', 820, 170], ['edge', 1260, 100], ['end', 1260, 240]].forEach(([view, x, y]) => {
            const w = view === 'end' ? 200 : 520;
            c.image(shot(quads, { width: w, height: view === 'side' || view === 'quarter' ? 300 : 130, view: VIEWS[view], scale: 150 }), w, view === 'side' || view === 'quarter' ? 300 : 130, x - w / 2, row * 330 + y - (view === 'side' || view === 'quarter' ? 150 : 65), 1);
        });
        c.text(`${name} / ${family} / ${n.boxes} boxes / ${n.seen} quads seen`, 16, row * 330 + 8, 2, '#F1E8D7');
        console.log(name.padEnd(17), family.padEnd(7), `${n.boxes} boxes, ${n.quads} quads, ${n.seen} seen;`, all.map((p) => `${p.id} ${p.model.tw}x${p.model.th}`).join(', '));
    });
    const out = path.resolve('build/review');
    fs.mkdirSync(out, { recursive: true });
    fs.writeFileSync(path.join(out, `model3d-${name}.png`), c.png());
}

if (process.argv[1] === url.fileURLToPath(import.meta.url)) {
    const asked = process.argv.slice(2);
    for (const name of asked.length ? asked : Object.keys(weapons)) {
        if (!weapons[name]) throw Error(`no weapon ${name}: ${Object.keys(weapons).join(', ')}`);
        write(name);
    }
}
