// The sheets the owner chooses from: node sheets.mjs <out folder>
import fs from 'node:fs';
import { materials, paint, ramp } from './pix.mjs';
import { canvas } from './draw.mjs';
import { cells, names, types } from './weapons.mjs';
import { boxes, faces, view } from './model.mjs';
import * as grave from './grave.mjs';
import * as alive from './alive.mjs';

const out = process.argv[2];
const INK = '#15121A', SOFT = '#2E2A34', PANEL = '#9A9894';
const directions = {
    A: { look: grave, round: false, title: 'A: GRAVE GOODS', kind: 'FLAT 32 PIXEL PICTURES',
        idea: 'MOURNERS MADE THEM FROM WHAT LIES IN A GRAVE: COFFIN, SPADE, NAIL, BELL, HEADSTONE' },
    B: { look: alive, round: true, title: 'B: STILL ALIVE', kind: '3D ITEM MODELS',
        idea: 'NOBODY MADE THEM. THEY GREW: SPINE, JAW, FANG, TALON, RAM SKULL, RIBS. THEY WAKE UP' },
};

/** A vanilla inventory slot with the picture at the size the game draws it. */
function slot(c, pixels, x, y, size) {
    c.rect(x, y, size + 4, size + 4, '#FFFFFF');
    c.rect(x, y, size + 2, size + 2, '#373737');
    c.rect(x + 2, y + 2, size, size, '#8B8B8B');
    c.image(pixels, 32, 32, x + 2, y + 2, size / 32);
}

function weaponSheet(letter) {
    const { look, round, title, kind, idea } = directions[letter];
    const cell = 430, row = 372, width = cell * 4 + 40;
    const c = canvas(width, 130 + 3 * (60 + 2 * row) + 300 + 450 + 340 + 30);
    c.text(title, 20, 20, 7);
    c.text(kind, width - 20, 30, 4, INK, 1);
    c.text(idea, 20, 90, 3, SOFT);
    let y = 130;
    for (const [type, t] of Object.entries(types)) {
        c.rect(20, y, width - 40, 4, INK);
        c.text(type, 20, y + 18, 5);
        c.text('SLOT: SIZE ON SCREEN AT GUI SCALE 2 (32) AND 1 (16)', width - 20, y + 26, 2, SOFT, 1);
        y += 60;
        for (const material of ['iron', 'bone']) {
            let x = 20;
            for (const blade of t.blades) {
                for (const handle of t.handles) {
                    const pixels = paint(cells(look, type, blade, handle), materials[material]);
                    c.rect(x + 4, y, cell - 8, row - 8, PANEL);
                    c.image(pixels, 32, 32, x + 16, y + 6, 10);
                    slot(c, pixels, x + 362, y + 240, 32);
                    slot(c, pixels, x + 370, y + 284, 16);
                    c.text(`${names[blade]}`, x + 16, y + 332, 2);
                    c.text(`${names[handle]} - ${material}`, x + 16, y + 348, 2, SOFT);
                    x += cell;
                }
            }
            y += row;
        }
    }
    // The outline alone.
    c.rect(20, y, width - 40, 4, INK);
    c.text('OUTLINE ALONE', 20, y + 18, 4);
    let x = 20;
    for (const [type, t] of Object.entries(types)) {
        for (const blade of t.blades) {
            const pixels = paint(cells(look, type, blade, t.handles[0]), materials.iron);
            c.image(pixels, 32, 32, x + 16, y + 56, 7, [18, 14, 20]);
            c.image(pixels, 32, 32, x + 112, y + 284, 1, [18, 14, 20]);
            c.text(names[blade], x + 128, y + 326, 2, INK, 0.5);
            x += 286;
        }
    }
    y += 360;
    // Turned, as a hand or an item frame shows the thickness.
    c.rect(20, y, width - 40, 4, INK);
    c.text(letter === 'A' ? 'TURNED: ONE PIXEL THICK, AS VANILLA ITEMS' : 'TURNED: REAL THICKNESS, ROUND BONE', 20, y + 18, 4);
    x = 20;
    for (const [type, t] of Object.entries(types)) {
        for (const [i, yaw] of [[0, 40], [1, 70]]) {
            view(c, cells(look, type, t.blades[i], t.handles[i]), materials[i ? 'iron' : 'bone'],
                { cx: x + 143, cy: y + 250, scale: 8, yaw, pitch: 18, round });
            x += 286;
        }
    }
    y += 450;
    // What a data pack adds.
    c.rect(20, y, width - 40, 4, INK);
    c.text('FROM A DATA PACK: A NEW PART WITHOUT A PICTURE, AND A NEW MATERIAL WITH ONLY A COLOR', 20, y + 18, 3);
    const extra = [
        ['copper', '#D9825A', 'sword'], ['void ore', '#8E6BD0', 'dagger'], ['swamp steel', '#7FA876', 'hammer'],
    ];
    x = 20;
    for (const [name, color, type] of extra) {
        const material = { ramp: ramp(color) };
        const t = types[type];
        for (const [blade, handle, label] of [
            [t.blades[0], t.handles[0], `${name}, our parts`],
            ['their_blade', 'their_handle', `${name}, their parts`],
        ]) {
            const pixels = paint(cells(look, type, blade, handle), material);
            c.image(pixels, 32, 32, x + 40, y + 50, 7);
            slot(c, pixels, x + 240, y + 232, 32);
            c.text(label, x + 143, y + 290, 2, INK, 0.5);
            x += 286;
        }
    }
    fs.writeFileSync(`${out}/${letter}.png`, c.png());
}

/** A plain blocky figure, two blocks less a little, for scale. */
function figure(c, x, ground, block) {
    const part = (dx, dy, w, h, color) => c.rect(Math.round(x + dx * block), Math.round(ground - (dy + h) * block), Math.round(w * block), Math.round(h * block), color);
    part(-0.22, 0, 0.2, 0.7, '#35313D');
    part(0.02, 0, 0.2, 0.7, '#2D2A35');
    part(-0.25, 0.7, 0.5, 0.65, '#5C5468');
    part(-0.47, 0.7, 0.21, 0.65, '#4B4456');
    part(0.26, 0.7, 0.21, 0.65, '#4B4456');
    part(-0.25, 1.36, 0.5, 0.45, '#B99C86');
    part(-0.25, 1.68, 0.5, 0.13, '#3E302A');
    part(-0.13, 1.54, 0.08, 0.05, '#15121A');
    part(0.07, 1.54, 0.08, 0.05, '#15121A');
}

function tierSheet() {
    const cell = 384, width = cell * 5 + 40;
    const c = canvas(width, 2 * 830 + 20);
    const roman = ['I', 'II', 'III', 'IV', 'V'];
    const words = {
        A: ['BARE', 'BOUND AND SEALED', 'NAILED', 'A CANDLE IS LIT', 'THE DEAD LOOKS OUT'],
        B: ['ASLEEP', 'THORNS COME', 'IT OPENS ITS EYE', 'VEINS CLIMB', 'MORE EYES, FEELERS'],
    };
    // In the hand a flat item is 0.85 of a block; the top tiers are held a little larger.
    const held = [0.85, 0.85, 0.85, 0.93, 1];
    let y = 0;
    for (const [letter, { look, round, title, kind }] of Object.entries(directions)) {
        c.rect(20, y + 10, width - 40, 4, INK);
        c.text(`${title} - ${kind}`, 20, y + 26, 5);
        for (let tier = 1; tier <= 5; tier++) {
            const x = 20 + (tier - 1) * cell;
            const shape = cells(look, 'sword', 'straight_blade', 'short_grip', tier);
            const pixels = paint(shape, materials.iron);
            c.rect(x + 4, y + 80, cell - 8, 390, PANEL);
            c.text(roman[tier - 1], x + 18, y + 94, 5);
            c.image(pixels, 32, 32, x + 32, y + 100, 10);
            slot(c, pixels, x + 326, y + 420, 32);
            c.text(words[letter][tier - 1], x + 18, y + 444, 2);
            // Held by a player, at the right size next to them. 150 pixels are a block.
            const ground = y + 800;
            figure(c, x + 130, ground, 150);
            const size = held[tier - 1] * 150;
            const hand = [x + 130 + 0.37 * 150, ground - 0.76 * 150];
            const left = Math.round(hand[0] - size * 0.17), top = Math.round(hand[1] - size * 0.83);
            if (round) {
                view(c, shape, materials.iron, { cx: left + size / 2, cy: top + size / 2, scale: size / 32, yaw: 30, pitch: 10 });
            } else {
                c.image(pixels, 32, 32, left, top, size / 32);
            }
            c.rect(x + 40, ground, 300, 3, SOFT);
        }
        y += 830;
    }
    fs.writeFileSync(`${out}/tiers.png`, c.png());
}

weaponSheet('A');
weaponSheet('B');
tierSheet();

// What the models would cost, against a flat picture.
for (const [letter, { look, round }] of Object.entries(directions)) {
    const all = [];
    for (const [type, t] of Object.entries(types)) {
        for (const blade of t.blades) for (const handle of t.handles) for (const tier of [1, 5]) {
            const shape = cells(look, type, blade, handle, tier);
            all.push({ tier, ...faces(shape, round), quads: boxes(shape, round).length * 2 + faces(shape, round).sides });
        }
    }
    const range = (key, tier) => {
        const v = all.filter((a) => a.tier === tier).map((a) => a[key]);
        return `${Math.min(...v)}-${Math.max(...v)}`;
    };
    console.log(letter, 'tier I: boxes', range('boxes', 1), 'quads', range('quads', 1), '| tier V: boxes', range('boxes', 5), 'quads', range('quads', 5));
}
