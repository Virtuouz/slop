// From the root: node mods/weapons/art/bow_sheets.mjs
// With a folder of BossShots captures as argument, assemble just the in-hand sheet.
import fs from 'node:fs';
import { readPng } from '../../../wiki/lib/png.mjs';
import { canvas } from './canvas.mjs';
import { flat, paint, place, stroke, tinted } from './kit.mjs';
import { poly } from './pix.mjs';
import { bow, FIELD, layers, staves } from './bows.mjs';

const designs = {
    short: ['Plain short', 'Loose quick shots on the move at close range.'],
    horn: ['Black horn', 'Draw faster as you come out of a roll.'],
    sickle: ['Sickle', 'A perfect release cuts a bleeding wound.'],
    wish: ['Wishbone', 'Split one arrow in two just before impact.'],
    jaw: ['Lockjaw', 'Hit the same target twice to slow it.'],
    long: ['Plain long', 'Trade draw speed for a flatter shot at range.'],
    ribs: ['Ribcage', 'Loose three arrows in a fan.'],
    harp: ['Harp', 'Each string sends an arrow after the last.'],
    spine: ['Spine', 'Pierce a line of enemies at full draw.'],
    gallows: ['Gallows', 'The heaviest draw knocks even large foes back.'],
    arbalest: ['Arbalest', 'Crank back one heavy bolt and hold it in reserve.'],
    repeater: ['Repeater', 'Fire three light bolts before reloading.'],
};
const colors = { metal: '#B4B6C0', bone: '#E6D8B4', arcane: '#9A6FD6' };
const night = '#1D1B26', paper = '#F1E8D7', brass = '#E8BC84', ground = '#555768';
const ids = Object.keys(staves);
const folder = 'build/review';
fs.mkdirSync(folder, { recursive: true });
const save = (name, c) => fs.writeFileSync(`${folder}/${name}.png`, c.png());

// Show how the three arrows leave the Ribcage. Ammunition stays out of the parts.
function fan(nock) {
    return [-11, 0, 11].flatMap((turn) => place([
        stroke('wood', [[0, -15, 1.6], [0, nock, 1.4]], 2, 3),
        poly('oxblood', [[0, 20], [2, 23], [2, 28], [0, 26], [-2, 28], [-2, 23]], 2, flat(3)),
        poly('m', [[0, -18], [3, -11], [0, -12], [-3, -11]], 2, { shade: (u) => u > 0 ? 4 : 2 }),
    ], { turn, pv: nock }));
}

const seen = new Map();
function picture(id, draw = 0, family = 'metal', mount, icon = false) {
    const key = [id, draw, family, mount, icon].join('/');
    if (!seen.has(key)) {
        const model = bow(id, draw, family, mount);
        if (id === 'ribs' && draw === 1) model.cover = fan(model.strings[0][1][1]);
        const px = paint(layers(model, icon).flat(), icon ? 16 : FIELD, FIELD);
        seen.set(key, tinted(px, colors[family]));
    }
    return seen.get(key);
}

function center(c, text, x, y, size = 3, color = paper) {
    c.text(text, x, y, size, color, 0.5);
}

function studies(name, title, rows, materials = false) {
    const cross = name === 'crossbows', scale = cross || materials ? 8 : 9;
    const column = cross ? 552 : 504, width = column * 3 + (materials ? 0 : 182);
    const row = name === 'bows_short' ? 544 : cross ? 564 : 660;
    const c = canvas(width, 128 + rows.length * row, night);
    c.text(title, 28, 20, 5, paper);
    c.text('Ranged drafts  /  ' + (materials ? 'at rest' : 'steel'), width - 28, 30, 3, brass, 1);
    c.rect(0, 72, width, 2, brass);
    const cols = materials ? ['Metal', 'Bone', 'Arcane'] : ['At rest', 'Half draw', 'Full draw', '16 px'];
    cols.forEach((label, i) => center(c, label, i === 3 ? width - 91 : (i + 0.5) * column, 92));
    rows.forEach(([id, mount], r) => {
        const [label, play] = designs[id], y = 128 + r * row, middle = y + (row + 64) / 2;
        c.rect(0, y, width, 64, '#38333F');
        const stock = mount ? ' / ' + mount : '';
        c.text(label + stock, 28, y + 18, 4, brass);
        if (!materials) c.text(play, width - 28, y + 22, 3, paper, 1);
        c.rect(0, y + 64, width, row - 64, ground);
        for (let i = 0; i < 3; i++) {
            const pixels = materials ? picture(id, 0, cols[i].toLowerCase()) : picture(id, i / 2, 'metal', mount);
            const x = (i + 0.5) * column;
            if (i) c.rect(x - column / 2, y + 84, 2, row - 104, '#6D6C7A');
            c.image(pixels, FIELD, FIELD, x - (id === 'arbalest' || id === 'repeater' ? 32 : 29) * scale,
                middle - 32 * scale, scale);
        }
        if (!materials) {
            const x = width - 91, small = picture(id, 0, 'metal', mount, true);
            c.rect(width - 182, y + 64, 182, row - 64, '#414151');
            for (const [s, offset] of [[7, -25], [1, 68]]) {
                c.rect(x - 9 * s, middle - 9 * s + offset, 18 * s, 18 * s, '#98969A');
                c.image(small, 16, 16, x - 8 * s, middle - 8 * s + offset, s);
            }
        }
    });
    save(name, c);
}

function outlines() {
    const w = 148, c = canvas(w * ids.length, 204, paper);
    ids.forEach((id, i) => {
        const x = (i + 0.5) * w;
        c.image(picture(id), FIELD, FIELD, x - (i < 10 ? 54 : 64), 20, 2, [0, 0, 0]);
        center(c, designs[id][0], x, 168, 2, night);
    });
    save('outlines', c);
}

// Keep the player's entire view. Crop the empty space either side of the player in profile.
function inHand(folder) {
    const rows = [['horn', 'Short bow'], ['gallows', 'Longbow'], ['repeater', 'Crossbow']];
    const width = 1960, c = canvas(width, 88 + rows.length * 784, night);
    c.text('In hand', 28, 24, 5, paper);
    c.text('BossShots  /  temporary models', width - 28, 32, 3, brass, 1);
    c.rect(0, 84, width, 3, brass);
    rows.forEach(([id, kind], i) => {
        const y = 88 + i * 784;
        c.rect(0, y, width, 64, '#38333F');
        c.text(designs[id][0], 28, y + 18, 4, brass);
        c.text(kind + '  /  side', 648, y + 22, 3, paper, 1);
        c.text('First person', 708, y + 22, 3, paper);
        c.text(id === 'repeater' ? 'Loaded' : 'Half draw', width - 28, y + 22, 3, brass, 1);
        const shot = (view, x, dy = 0, crop = 0, rows = 720) => {
            const file = `${folder}/${id}_${view}.png`;
            const { data, width, height } = readPng(fs.readFileSync(file), file);
            if (width !== 1280 || height !== 720) throw Error(`Expected a 1280 by 720 capture in ${file}`);
            c.image(data.subarray(crop * width * 4), width, rows, x, y + 64 + dy, 1);
        };
        if (id === 'repeater') {
            // Edge on, then high enough to see the magazine and the span.
            shot('level', -365, 0, 125, 358);
            shot('side', -328, 362, 146, 358);
        } else shot('side', -288);
        shot('eyes', 680);
        c.rect(676, y + 64, 4, 720, night);
    });
    save('in_hand', c);
}

if (process.argv[2]) {
    inHand(process.argv[2]);
} else {
    outlines();
    studies('bows_short', 'Short bows', ids.slice(0, 5).map((id) => [id]));
    studies('bows_long', 'Longbows', ids.slice(5, 10).map((id) => [id]));
    studies('crossbows', 'Crossbows', [['arbalest', 'tiller'], ['repeater', 'fork'], ['arbalest', 'fork'], ['repeater', 'tiller']]);
    studies('materials', 'Materials', [['horn'], ['jaw'], ['ribs'], ['arbalest']], true);
}
