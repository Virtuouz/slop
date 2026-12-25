// The sample sheets for the owner (#307), without touching what the game shows:
//
//   node mods/weapons/art/looks/samples.mjs <folder>          metal, arcane_a, arcane_b, mixed
//   node mods/weapons/art/looks/samples.mjs <folder> <pack>   also a resource pack for a test game
import fs from 'node:fs';
import path from 'node:path';
import { N } from '../pix.mjs';
import * as bone from '../shapes.mjs';
import { canvas, encode } from '../canvas.mjs';
import { cells, kinds, paint, place, tinted } from './kit.mjs';
import * as metal from './metal.mjs';
import * as arcaneA from './arcane_a.mjs';
import * as arcaneB from './arcane_b.mjs';

const looks = { metal, arcane_a: arcaneA, arcane_b: arcaneB };
const steel = { 1: '#938A80', 3: '#B9C0CC', 5: '#8C90A4' };
const names = { sword: 'Sword', greatsword: 'Greatsword', sickle: 'Sickle', scythe: 'Scythe', mace: 'Mace', hammer: 'Hammer' };
const title = {
    metal: 'Metal: made by a smith',
    arcane_a: 'Arcane A: crystal grown through a broken weapon',
    arcane_b: 'Arcane B: a weapon in pieces, held by light',
};

const whole = (look, kind, tier) => ({
    shapes: [...looks[look].handle(tier, kind), ...looks[look].head[kinds[kind].head](tier, kind)],
    kind, color: steel[tier],
});
const picture = ({ shapes, kind, color }, size = N) => tinted(paint(place(shapes, { du: kinds[kind].socket }), size), color);

const ground = '#6C6A6F', slot = '#8B8B8B', ink = '#F0ECE4';
/** One weapon: large, as a dark outline, as the small icon enlarged, and both at their real size. */
function card(c, weapon, x, y, s) {
    const big = picture(weapon), small = picture(weapon, N / 2);
    c.image(big, N, N, x, y, s);
    const right = x + N * s + 14;
    c.image(big, N, N, right, y, 2, [16, 13, 20]);
    c.rect(right, y + 72, 68, 68, '#8B8B8B');
    c.image(small, 16, 16, right + 2, y + 74, 4);
    c.rect(right, y + 150, 36, 36, slot);
    c.image(big, N, N, right + 2, y + 152, 1);
    c.rect(right + 44, y + 150, 20, 20, slot);
    c.image(small, 16, 16, right + 46, y + 152, 1);
}
function sheet(look, tiers = [1, 3, 5]) {
    const s = 9, w = N * s + 150, h = N * s + 34;
    const c = canvas(tiers.length * w + 40, 6 * h + 110, ground);
    c.text(title[look], 24, 18, 4, ink);
    tiers.forEach((tier, i) => c.text(`Tier ${['', 'I', 'II', 'III', 'IV', 'V'][tier]}`, 24 + i * w, 64, 3, ink));
    Object.keys(kinds).forEach((kind, row) => tiers.forEach((tier, col) => {
        const x = 24 + col * w, y = 100 + row * h;
        card(c, whole(look, kind, tier), x, y, s);
        c.text(names[kind], x + N * s + 14, y + 200, 2, ink);
    }));
    return c.png();
}

// Mixed weapons: the head of one look on the handle of another. A bone part keeps its own color.
const boned = (shapes) => shapes.map((s) => (s.k === 'm' ? { ...s, k: 'bone' } : s));
const boneHead = (blade, type, tier) => {
    const g = bone.grow({ type, tier, at: 0, blade });
    return boned([...g.under, ...blade, ...g.over]);
};
const mixed = [
    // The bone handle's claws give way to the steel blade's own guard.
    { name: 'mixed_sword', label: ['Steel blade,', 'bone handle'], kind: 'sword', tier: 3,
        shapes: [...boned(bone.handles.short_grip().filter((_, i) => i !== 4 && i !== 5)), ...metal.head.straight(3, 'sword')] },
    { name: 'mixed_scythe', label: ['Crystal blade (A),', 'metal handle'], kind: 'scythe', tier: 3,
        shapes: [...metal.handle(3, 'scythe'), ...arcaneA.head.scythe(3, 'scythe')] },
    { name: 'mixed_hammer', label: ['Bone hammer head,', 'arcane handle (B)'], kind: 'hammer', tier: 3,
        shapes: [...arcaneB.handle(3, 'hammer'), ...place(boneHead(bone.blades.maul_head(), 'hammer', 3), { du: 4.8 })] },
    { name: 'mixed_jaw', label: ['Bone jaw blade,', 'metal handle'], kind: 'sword', tier: 3,
        shapes: [...metal.handle(3, 'sword'), ...boneHead(bone.blades.cleaver_blade(), 'sword', 3)] },
].map((m) => ({ ...m, color: steel[m.tier] }));
function mixedSheet() {
    const s = 14, w = N * s + 250, h = N * s + 40;
    const c = canvas(2 * w + 30, 2 * h + 80, ground);
    c.text('Mixed: head and handle of different looks, tier III', 24, 18, 3, ink);
    mixed.forEach((m, i) => {
        const x = 24 + (i % 2) * w, y = 70 + (i >> 1) * h;
        card(c, m, x, y, s);
        m.label.forEach((line, n) => c.text(line, x + N * s + 14, y + 200 + n * 22, 2, ink));
    });
    return c.png();
}

const out = process.argv[2];
fs.mkdirSync(out, { recursive: true });
for (const look of Object.keys(looks)) fs.writeFileSync(path.join(out, `${look}.png`), sheet(look));
fs.writeFileSync(path.join(out, 'mixed.png'), mixedSheet());

// The game knows three items and no looks yet, so in the test pack a whole weapon is one "blade"
// with its colors in it, on an empty "handle" that only says where the hand goes.
if (process.argv[3]) {
    const root = path.join(process.argv[3], 'assets/looks/weapon_looks');
    const write = (file, data) => {
        fs.mkdirSync(path.dirname(path.join(root, file)), { recursive: true });
        fs.writeFileSync(path.join(root, file), data);
    };
    fs.rmSync(process.argv[3], { recursive: true, force: true });
    const empty = (w, h) => encode(w, h, new Uint8ClampedArray(w * h * 4));
    // Gray would be tinted again.
    const own = (px) => px.map((x, i) => (i % 4 === 2 && px[i - 1] === x && px[i - 2] === x ? x + 1 : x));
    const depth = (weapon) => {
        const grid = cells(place(weapon.shapes, { du: kinds[weapon.kind].socket })), px = new Uint8ClampedArray(N * N * 4);
        grid.forEach((c, i) => {
            if (!c) return;
            const rim = [[-1, 0], [1, 0], [0, -1], [0, 1]].some(([x, y]) => {
                const a = (i % N) + x, b = ((i / N) | 0) + y;
                return a < 0 || b < 0 || a >= N || b >= N || !grid[b * N + a];
            });
            const d = Math.min(7, rim && c.d > 2 ? c.d - 2 : c.d) * 32;
            px.set([d, d, d, 255], i * 4);
        });
        return encode(N, N, px);
    };
    const all = [...mixed];
    for (const look of Object.keys(looks)) {
        for (const kind of Object.keys(kinds)) for (const tier of [1, 3, 5]) all.push({ name: `${look}_${kind}_${tier}`, ...whole(look, kind, tier) });
    }
    for (const item of ['sword', 'hammer']) {
        for (const weapon of all) {
            write(`${item}/${weapon.name}.png`, encode(N, N, own(picture(weapon))));
            write(`${item}/${weapon.name}_icon.png`, encode(16, 16, own(picture(weapon, 16))));
            write(`${item}/${weapon.name}_depth.png`, depth(weapon));
            write(`${item}/growth/${weapon.name}.png`, empty(N * 5, N * 2));
            write(`${item}/growth/${weapon.name}_icon.png`, empty(N * 2.5, N));
        }
        for (const [kind, { socket, grip }] of Object.entries(kinds)) {
            const along = (socket - grip) * Math.SQRT1_2;
            write(`${item}/${kind}.png`, empty(N, N));
            write(`${item}/${kind}_icon.png`, empty(16, 16));
            write(`${item}/${kind}.json`, JSON.stringify({ grip: [+along.toFixed(2), +(N - along).toFixed(2)] }));
        }
    }
    fs.writeFileSync(path.join(process.argv[3], 'pack.mcmeta'), '{"pack":{"pack_format":34,"description":"Weapon look samples"}}\n');
}
