// Sheets of the metal and arcane weapons, put together from the files draw.mjs wrote by the rules of
// the game, to look at and to compare:
//
//   node mods/weapons/art/sheets.mjs <folder>
//
// It also prints how much of each small icon is light, as that is what tells arcane from metal.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { readPng } from '../../../wiki/lib/png.mjs';
import { canvas } from './canvas.mjs';
import { tinted } from './kit.mjs';
import { hafts, heads, kinds } from './parts.mjs';

const root = path.join(path.dirname(url.fileURLToPath(import.meta.url)), '../src/main/resources/assets/slop_weapons/weapon_looks');
const seen = new Map();
const read = (file) => {
    if (!seen.has(file)) seen.set(file, fs.existsSync(path.join(root, file)) ? readPng(fs.readFileSync(path.join(root, file)), file) : null);
    return seen.get(file);
};
const colors = { iron: ['metal', '#B4B6C0', '#683A28'], bone: ['bone', '#E6D8B4'], lapis: ['arcane', '#3F63C8'] };

/** @param of {kind, head, handle, form, blade, haft}, the last two being materials */
export function compose({ kind, head, handle, form, blade, haft = blade }, icon = false) {
    const size = icon ? 16 : 32, end = icon ? '_icon.png' : '.png', out = new Uint8ClampedArray(size * size * 4);
    const find = (name, family) => [`${kind}/${family}`, kind].find((dir) => read(`${dir}/${name}.png`));
    const top = find(head, colors[blade][0]), low = find(handle, colors[haft][0]);
    const [dx, dy] = (JSON.parse(fs.readFileSync(path.join(root, `${low}/${handle}.json`))).blade_offset ?? [0, 0]).map((x) => (x * size) / 32);
    const lay = (file, color, column, row, x0, y0) => {
        const image = read(file);
        if (!image) return;
        const part = new Uint8ClampedArray(size * size * 4);
        for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
            const from = ((row * size + y) * image.width + (image.width > size ? column * size : 0) + x) * 4, tx = x + x0, ty = y + y0;
            if (image.data[from + 3] > 127 && tx >= 0 && ty >= 0 && tx < size && ty < size) part.set(image.data.subarray(from, from + 4), (ty * size + tx) * 4);
        }
        tinted(part, ...color).forEach((v, i, all) => { if (all[i | 3]) out[i] = v; });
    };
    lay(`${top}/growth/${head}${end}`, colors[blade].slice(1), form - 1, 0, dx, dy);
    lay(`${low}/growth/${handle}${end}`, colors[haft].slice(1), form - 1, 0, 0, 0);
    lay(`${low}/${handle}${end}`, colors[haft].slice(1), form - 1, 0, 0, 0);
    lay(`${low}/growth/${handle}${end}`, colors[haft].slice(1), form - 1, 1, 0, 0);
    lay(`${top}/${head}${end}`, colors[blade].slice(1), form - 1, 0, dx, dy);
    lay(`${top}/growth/${head}${end}`, colors[blade].slice(1), form - 1, 1, dx, dy);
    return out;
}

const ink = '#F0ECE4', ground = '#6C6A6F', slot = '#8B8B8B';
const words = (id) => id.replaceAll('_', ' ');
/** One weapon large, its outline, and its icon enlarged and at real size. */
function card(c, of, x, y, s) {
    const big = compose(of), small = compose(of, true), right = x + 32 * s + 6;
    c.image(big, 32, 32, x, y, s);
    c.image(big, 32, 32, right, y, 1.5, [16, 13, 20]);
    c.rect(right, y + 52, 52, 52, slot);
    c.image(small, 16, 16, right + 2, y + 54, 3);
    c.rect(right, y + 110, 18, 18, slot);
    c.image(small, 16, 16, right + 1, y + 111, 1);
}
const every = Object.entries(kinds).flatMap(([kind, k]) => heads[k.head].flatMap((head) => hafts[k.handle].map((handle) => ({ kind, head, handle, form: 1 }))));
const S = 6, W = 32 * S + 72, H = 32 * S + 34, LEFT = 190;

/** Every kind in a row, with each of its heads on each of its handles. */
function family(material, title) {
    const rows = Object.keys(kinds), c = canvas(LEFT + 4 * W, 60 + rows.length * H, ground);
    c.text(title, 16, 14, 4, ink);
    rows.forEach((kind, row) => {
        const y = 60 + row * H;
        c.text(words(kind), 16, y + 80, 3, ink);
        every.filter((of) => of.kind === kind).forEach((of, i) => {
            card(c, { ...of, blade: material }, LEFT + i * W, y, S);
            c.text(`${words(of.head)}, ${words(of.handle)}`, LEFT + i * W, y + 32 * S + 6, 1, ink);
        });
    });
    return c.png();
}

function mixed() {
    const pairs = [['iron', 'bone'], ['bone', 'iron'], ['iron', 'lapis'], ['lapis', 'iron'], ['lapis', 'bone'], ['bone', 'lapis']];
    const names = { iron: 'metal', bone: 'bone', lapis: 'arcane' };
    // Bone has no pictures for the kinds that aren't in the game yet.
    const grown = ({ kind }) => ['sword', 'dagger', 'hammer'].includes(kind);
    const rows = [...every.filter(grown), ...every.filter((of, i) => !grown(of) && i % 4 % 3 === 0)];
    const c = canvas(LEFT + 6 * W, 100 + rows.length * H, ground);
    c.text('Head and handle of different materials', 16, 14, 4, ink);
    pairs.forEach(([a, b], i) => { c.text(`${names[a]} head`, LEFT + i * W, 50, 2, ink); c.text(`${names[b]} handle`, LEFT + i * W, 70, 2, ink); });
    rows.forEach((of, row) => {
        const y = 100 + row * H;
        c.text(words(of.kind), 16, y + 70, 3, ink);
        c.text(words(of.head), 16, y + 98, 1, ink);
        c.text(words(of.handle), 16, y + 114, 1, ink);
        pairs.forEach(([blade, haft], i) => {
            if (grown(of) || ![blade, haft].includes('bone')) card(c, { ...of, blade, haft }, LEFT + i * W, y, S);
        });
    });
    return c.png();
}

/** The five forms of some weapons side by side, by the rarity that picks them. */
function forms(title, rows) {
    const c = canvas(LEFT + 5 * W, 80 + rows.length * H, ground);
    c.text(title, 16, 14, 4, ink);
    ['Common', 'Uncommon', 'Rare', 'Epic', 'Legendary'].forEach((rarity, i) => c.text(rarity, LEFT + i * W, 56, 2, ink));
    rows.forEach((of, row) => {
        const y = 80 + row * H, made = { iron: 'metal', bone: 'bone', lapis: 'arcane' };
        c.text(words(of.kind), 16, y + 70, 3, ink);
        c.text(words(of.head), 16, y + 98, 1, ink);
        c.text(of.haft ? `${made[of.blade]} on ${made[of.haft]}` : made[of.blade], 16, y + 114, 1, ink);
        for (let i = 0; i < 5; i++) card(c, { ...of, form: i + 1 }, LEFT + i * W, y, S);
    });
    return c.png();
}
const plain = (kind, blade, haft, n = 0) => ({ kind, head: heads[kinds[kind].head][n], handle: hafts[kinds[kind].handle][0], blade, haft });

if (process.argv[1] === url.fileURLToPath(import.meta.url) && process.argv[2]) {
    fs.mkdirSync(process.argv[2], { recursive: true });
    const save = (name, png) => fs.writeFileSync(path.join(process.argv[2], name), png);
    save('all_metal.png', family('iron', 'Metal'));
    save('all_arcane.png', family('lapis', 'Arcane'));
    save('all_mixed.png', mixed());
    save('forms.png', forms('Five forms', [
        plain('sword', 'iron'), plain('hammer', 'iron'), plain('sword', 'lapis'), plain('hammer', 'lapis'), plain('sword', 'bone'), plain('hammer', 'bone'),
        plain('sword', 'iron', 'lapis'), plain('hammer', 'bone', 'iron'),
    ]));
    for (const material of ['iron', 'lapis']) {
        save(`forms_${colors[material][0]}.png`, forms(colors[material][0], Object.keys(kinds).flatMap((kind) => [0, 1].map((n) => plain(kind, material, undefined, n)))));
    }
    for (const of of every) for (let form = 1; form <= 5; form++) {
        const px = compose({ ...of, blade: 'lapis', form }, true);
        let all = 0, light = 0;
        for (let i = 0; i < px.length; i += 4) {
            if (!px[i + 3]) continue;
            all++;
            if (px[i] - px[i + 1] > 8 && px[i + 2] - px[i + 1] > 16) light++;
        }
        console.log(of.kind.padEnd(11), of.head.padEnd(15), of.handle.padEnd(12), form, `${Math.round((light / all) * 100)}%`);
    }
}
