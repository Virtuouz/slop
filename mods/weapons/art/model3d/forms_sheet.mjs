// The review sheet of every form and family of the weapons that are models (#889):
// build/review/889.png. build.mjs without a weapon's name writes the models, the large hammer's
// slot icons and this sheet. Nothing here is in the game.
//
// For each weapon: the forms I to V across and the families down, from three quarters; today's
// flat pictures where the game has them; the five forms in steel held by a figure, seen from
// behind as the third-person camera does; edge on; as filled outlines; and the slot icons.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { readPng } from '../../../../wiki/lib/png.mjs';
import { canvas } from '../canvas.mjs';
import { tinted } from '../kit.mjs';
import { SHOWN, UNIT } from './kit.mjs';
import { FORMS, NUMERALS, VIEWS, drafts, families, lying, parts, write } from './build.mjs';
import { chain, cross, figure, held, move, moved, norm, rx, ry, shot } from './scene.mjs';
import { write as hammerDrafts } from '../great_hammer_sheet.mjs';

const here = path.dirname(url.fileURLToPath(import.meta.url));
const looks = path.join(here, '../../src/main/resources/assets/slop_weapons/weapon_looks');
const night = '#1D1B26', paper = '#F1E8D7', brass = '#E8BC84', ground = '#555768', other = '#4C4E5E', band = '#38333F', dim = '#B4B0C0', slot = '#8B8B8B', pale = '#C9C6CF';
const along = (at, to, far) => at.map((v, i) => v + norm(to)[i] * far);

const list = [
    {
        name: 'ultra_greatsword', title: 'Ultra greatsword, the Coulter on the long handle', scale: 165, quarter: chain(rx(20), ry(-24)),
        size: '2.23 blocks hand to point in every form, as today. Converted from the drawings of each form.',
        icons: { folder: path.join(looks, 'ultra_greatsword'), head: 'coulter', handle: 'long_handle', field: 64 },
        // Dragged behind on its back, the edge up, as the weapon is carried.
        carry: (() => { const to = [-0.2, -0.36, -0.9], at = [-0.3, 0.84, -0.06]; return { at, to, face: [1, 0, 0.2], hands: [at, along(at, to, -8.2 * 1.141 * UNIT)] }; })(),
        edge: 150,
    },
    {
        name: 'great_hammer', title: 'Large hammer C, caged relic drums, on the great haft', scale: 138, quarter: chain(rx(24), ry(-36)),
        size: '2.5 blocks long, 1.75 from face to face, in every form. What a form adds stands outside the faces\' reach.',
        icons: { folder: path.join(here, '../drafts/great_hammer'), head: 'great_hammer_c', handle: 'great_haft', field: 64 },
        // Both fists at the weapon-side hip, the haft back along the side, the head behind at hip
        // height, its faces across: how it is carried, and where every first blow starts.
        carry: (() => { const to = [0, 0.04, -1], at = [-0.36, 0.84, 0.2]; return { at, to, face: [0, 1, 0], hands: [at, along(at, to, 14 * UNIT)] }; })(),
        edge: 150,
    },
];

/** A weapon's own space in the world, its grip at `at`. */
function inWorld(w, family, form, { at, to, face }) {
    const all = parts(w.name, family);
    return moved(all.flatMap((p) => p.quads(family, form)), held(all[0].sockets.grip, UNIT, at, to, face));
}

/** The slot icon of a form: handle, then head over it, in the family's colors. Or nothing. */
function icon({ folder, head, handle }, family, form, suffix = '_icon', n = 16) {
    const out = new Uint8ClampedArray(n * n * 4), dir = family === 'metal' ? folder : path.join(folder, family);
    for (const part of [handle, head]) {
        const file = path.join(dir, `${part}${suffix}.png`);
        if (!fs.existsSync(file)) return null;
        const image = readPng(fs.readFileSync(file), file), col = image.width >= 5 * n ? form - 1 : 0;
        for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
            const from = (y * image.width + col * n + x) * 4;
            if (image.data[from + 3] >= 128) out.set(image.data.subarray(from, from + 4), (y * n + x) * 4);
        }
    }
    return tinted(out, ...SHOWN[family]);
}

export function sheet(counts) {
    const W = 2640, LEFT = 130, CELL = 500, GRID = 300, HELD = 400, BACK = 300, EDGE = 150, DARK = 190, TODAY = 216, ICONS = 250;
    const section = (w) => 64 + 3 * GRID + (w.name === 'ultra_greatsword' ? 40 + TODAY * 3 : 0) + 40 + HELD + 40 + 3 * BACK + 40 + EDGE + 40 + 3 * DARK + 40 + ICONS;
    const c = canvas(W, 96 + list.reduce((n, w) => n + section(w), 0) + 30, night);
    c.text('Every form and family, as models', 28, 24, 6, paper);
    c.text('issue 889  /  forms I to V across  /  metal, bone, arcane down', W - 28, 36, 3, brass, 1);
    c.rect(0, 92, W, 3, brass);
    const paste = (px, w, h, x, y) => c.image(px, w, h, Math.round(x), Math.round(y), 1);
    const strip = (y, words, note) => { c.rect(0, y, W, 40, band); c.text(words, 28, y + 10, 3, brass); if (note) c.text(note, W - 28, y + 13, 2, paper, 1); return y + 40; };
    const heads = (y) => FORMS.forEach((_, i) => c.text(NUMERALS[i], LEFT + i * CELL + CELL / 2, y + 8, 3, brass, 0.5));

    let y = 96;
    for (const w of list) {
        c.rect(0, y, W, 64, band);
        c.text(w.title, 28, y + 20, 4, brass);
        c.text(w.size, W - 28, y + 24, 2, paper, 1);
        y += 64;
        // The grid.
        families.forEach((family, row) => {
            c.rect(0, y, W, GRID, row % 2 ? other : ground);
            c.text(family, 20, y + 20, 3, paper);
            FORMS.forEach((form, i) => {
                paste(shot(lying(w.name, family, form), { width: CELL, height: GRID, view: w.quarter, scale: w.scale }), CELL, GRID, LEFT + i * CELL, y);
                const n = counts[w.name][family][i];
                c.text(`${NUMERALS[i]}  /  ${n.boxes} boxes, ${n.quads} quads`, LEFT + i * CELL + CELL / 2, y + GRID - 18, 2, dim, 0.5);
            });
            if (!row) heads(y);
            y += GRID;
        });
        // What the game shows today, for the weapon that is in it.
        if (w.name === 'ultra_greatsword') {
            y = strip(y, 'As shipped today: the flat pictures these were converted from', '64 pixels, three times enlarged');
            families.forEach((family, row) => {
                c.rect(0, y, W, TODAY, row % 2 ? other : ground);
                c.text(family, 20, y + 20, 3, paper);
                FORMS.forEach((form, i) => {
                    const px = icon(w.icons, family, form, '', 64);
                    if (px) c.image(px, 64, 64, LEFT + i * CELL + (CELL - 192) / 2, y + 12, 3);
                });
                y += TODAY;
            });
        }
        // Held, from behind.
        y = strip(y, 'Held, from behind and a little above, in steel', 'about 100 pixels a block: the third-person camera on a small window');
        c.rect(0, y, W, HELD, ground);
        heads(y);
        const behind = chain(rx(12), ry(204), move(0, -1.0, 0));
        FORMS.forEach((form, i) => {
            c.rect(LEFT + i * CELL + 30, y + HELD - 40, CELL - 60, 2, night);
            paste(shot([...figure(w.carry.hands), ...inWorld(w, 'metal', form, w.carry)], { width: CELL, height: HELD, view: behind, scale: 104, cy: HELD / 2 + 40, cx: CELL / 2 - 30 }), CELL, HELD, LEFT + i * CELL, y);
        });
        y += HELD;
        // The same view as outlines, the bearer pale: what tells the forms apart from behind.
        y = strip(y, 'Held, from behind, as outlines', 'the weapon black, its bearer pale');
        families.forEach((family) => {
            c.rect(0, y, W, BACK, pale);
            c.text(family, 20, y + 20, 3, night);
            FORMS.forEach((form, i) => {
                const at = { width: CELL, height: BACK, view: behind, scale: 104, cy: BACK / 2 + 70, cx: CELL / 2 - 30 };
                paste(shot(figure(w.carry.hands), { ...at, ink: [168, 164, 176] }), CELL, BACK, LEFT + i * CELL, y);
                paste(shot(inWorld(w, family, form, w.carry), { ...at, ink: [20, 16, 26] }), CELL, BACK, LEFT + i * CELL, y);
            });
            y += BACK;
        });
        // Edge on.
        y = strip(y, 'Edge on, in steel', w.name === 'great_hammer' ? 'looking down on the crown' : 'looking down on the edge');
        c.rect(0, y, W, EDGE, other);
        FORMS.forEach((form, i) => paste(shot(lying(w.name, 'metal', form), { width: CELL, height: EDGE, view: VIEWS.edge, scale: w.edge }), CELL, EDGE, LEFT + i * CELL, y));
        y += EDGE;
        // Outlines.
        y = strip(y, 'Outlines, from the side', 'what a form adds to the shape, without color');
        families.forEach((family) => {
            c.rect(0, y, W, DARK, pale);
            c.text(family, 20, y + 20, 3, night);
            FORMS.forEach((form, i) => paste(shot(lying(w.name, family, form), { width: CELL, height: DARK, view: VIEWS.side, scale: w.name === 'great_hammer' ? 96 : 150, ink: [20, 16, 26] }), CELL, DARK, LEFT + i * CELL, y));
            y += DARK;
        });
        // Slots.
        y = strip(y, 'In a slot: drawn by hand at 16 pixels', 'four times enlarged, and as it is');
        c.rect(0, y, W, ICONS, ground);
        families.forEach((family, row) => {
            c.text(family, 20, y + 30 + row * 78, 3, paper);
            FORMS.forEach((form, i) => {
                const px = icon(w.icons, family, form), x = LEFT + i * CELL + 150, top = y + 10 + row * 78;
                if (!px) return;
                c.rect(x, top, 72, 72, slot);
                c.image(px, 16, 16, x + 4, top + 4, 4);
                c.rect(x + 100, top + 26, 20, 20, slot);
                c.image(px, 16, 16, x + 102, top + 28, 1);
            });
        });
        y += ICONS;
    }
    const out = path.resolve('build/review');
    fs.mkdirSync(out, { recursive: true });
    fs.writeFileSync(path.join(out, '889.png'), c.png());
}

/** The models, the hammer's icons and the sheet. */
export function everything() {
    // The flat drafts of the large hammer, with its slot icons for the five forms.
    hammerDrafts();
    const counts = {};
    for (const w of list) counts[w.name] = write(w.name, false);
    sheet(counts);
}
