// Writes the weapon models (#873, #889): every form and family of each. From the root:
//
//   node mods/weapons/art/model3d/build.mjs                  everything: the models, the large
//                                                            hammer's slot icons, and the sheet
//                                                            build/review/889.png
//   node mods/weapons/art/model3d/build.mjs great_hammer     one weapon and a quick picture of it,
//                                                            build/review/model3d-great_hammer.png
//
// It writes mods/weapons/art/drafts/models3d/<weapon>/ (steel in the folder itself, bone and
// arcane in folders of their own, as weapon_looks has them). A part is one model for all five
// forms: a bone's name says which forms show its boxes. No shipped weapon selects them yet.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { canvas } from '../canvas.mjs';
import { UNIT, bounds, calibration, mesh } from './kit.mjs';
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
export const FORMS = [1, 2, 3, 4, 5], NUMERALS = ['I', 'II', 'III', 'IV', 'V'];
/** The whole weapon in one form as quads, in blocks, its middle at the origin and its length along +x. */
export function lying(name, family, form = 1) {
    // Every form lies about the middle of the plain one, so that a row of them shows what grows.
    const all = parts(name, family), [[x0, x1], [y0, y1]] = bounds(all, 1);
    return moved(all.flatMap((p) => p.quads(family, form)), held([(x0 + x1) / 2, (y0 + y1) / 2, 0], UNIT, [0, 0, 0], [1, 0, 0], [0, 0, 1]));
}
export const VIEWS = { side: rx(0), quarter: chain(rx(14), ry(-34), rx(40)), edge: rx(90), end: ry(-90) };
/** What each weapon is held at, in blocks across its flat picture, as #883 reads it. */
const PICTURE = { great_hammer: 4, ultra_greatsword: 0.85 * 2.685 };

/** Writes a weapon's files and a quick picture: forms across, families down. Returns its counts. */
export function write(name, picture = true) {
    fs.rmSync(path.join(drafts, name), { recursive: true, force: true });
    const c = canvas(5 * 420, 3 * 330, '#555768'), counts = {};
    families.forEach((family, row) => {
        const all = parts(name, family), folder = path.join(drafts, name, family === 'metal' ? '' : family);
        // The drafts already include their held scale. Undo it in picture space.
        for (const p of all) {
            p.pictureWidth = PICTURE[name];
            p.write(folder);
        }
        // Sockets and sections are the same in every form, so one calibration serves all five.
        fs.writeFileSync(path.join(folder, 'calibration.json'), JSON.stringify(calibration(all, all[0].sockets.grip)) + '\n');
        counts[family] = FORMS.map((form) => mesh(all, form));
        FORMS.forEach((form, col) => {
            if (picture) c.image(shot(lying(name, family, form), { width: 420, height: 300, view: VIEWS.quarter, scale: name === 'great_hammer' ? 150 : 165 }), 420, 300, col * 420, row * 330 + 28, 1);
            c.text(`${family} ${NUMERALS[col]} / ${counts[family][col].boxes} boxes / ${counts[family][col].quads} quads`, col * 420 + 10, row * 330 + 8, 2, '#F1E8D7');
        });
        console.log(name.padEnd(17), family.padEnd(7), counts[family].map((n, i) => `${NUMERALS[i]} ${n.boxes}b ${n.quads}q`).join(', ') + ';', all.map((p) => `${p.id} ${p.model.tw}x${p.model.th}`).join(', '));
    });
    if (picture) {
        const out = path.resolve('build/review');
        fs.mkdirSync(out, { recursive: true });
        fs.writeFileSync(path.join(out, `model3d-${name}.png`), c.png());
    }
    return counts;
}

if (process.argv[1] === url.fileURLToPath(import.meta.url)) {
    const asked = process.argv.slice(2);
    for (const name of asked) if (!weapons[name]) throw Error(`no weapon ${name}: ${Object.keys(weapons).join(', ')}`);
    if (asked.length) asked.forEach((name) => write(name));
    else import('./forms_sheet.mjs').then((m) => m.everything());
}
