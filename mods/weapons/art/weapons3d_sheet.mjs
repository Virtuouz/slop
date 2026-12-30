// The review sheet of weapons as real models (#873). From the root:
//
//   node mods/weapons/art/weapons3d_sheet.mjs      writes build/review/weapons-3d.png
//
// For the large hammer (draft C) and the ultra greatsword (the Coulter, as the game has it): the
// weapon as it is built today, every pixel of a flat picture a box as thick as its thickness file
// says, beside the model of model3d/, from the same cameras. Nothing here is in the game.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { readPng } from '../../../wiki/lib/png.mjs';
import { canvas } from './canvas.mjs';
import { tinted } from './kit.mjs';
import { SHOWN, UNIT, bounds, count } from './model3d/kit.mjs';
import { VIEWS, families, lying, parts } from './model3d/build.mjs';
import { box, chain, cross, figure, held, move, moved, norm, rx, ry, shot, size, stack } from './model3d/scene.mjs';

const here = path.dirname(url.fileURLToPath(import.meta.url));
const looks = path.join(here, '../src/main/resources/assets/slop_weapons/weapon_looks');
const night = '#1D1B26', paper = '#F1E8D7', brass = '#E8BC84', ground = '#555768', other = '#4C4E5E', band = '#38333F', dim = '#B4B0C0', slot = '#8B8B8B';

// ---- The weapons as they are built today, from their files.

/** Handle, then head over it, in plain steel: {size, rgba, thick, glow, grip, unit, icon}. */
function flat(folder, head, handle, unit) {
    const file = (name) => readPng(fs.readFileSync(path.join(folder, name)), name);
    const n = file(`${handle}.png`).height, raw = new Uint8ClampedArray(n * n * 4), thick = new Uint8Array(n * n), glow = new Uint8Array(n * n);
    const icon = new Uint8ClampedArray(16 * 16 * 4);
    for (const part of [handle, head]) {
        // A file may hold the five forms side by side. The first is the plain one.
        const image = file(`${part}.png`), deep = file(`${part}_depth.png`), small = file(`${part}_icon.png`);
        for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
            const from = (y * image.width + x) * 4, to = y * n + x;
            if (image.data[from + 3] < 128) continue;
            raw.set(image.data.subarray(from, from + 4), to * 4);
            thick[to] = Math.max(1, Math.round(deep.data[from] / 32));
            glow[to] = image.data[from] === image.data[from + 2] && !image.data[from + 1] ? 1 : 0;
        }
        for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
            const from = (y * small.width + x) * 4;
            if (small.data[from + 3] >= 128) icon.set(small.data.subarray(from, from + 4), (y * 16 + x) * 4);
        }
    }
    const { grip } = JSON.parse(fs.readFileSync(path.join(folder, `${handle}.json`)));
    return { size: n, rgba: tinted(raw, ...SHOWN.metal), thick, glow, grip, unit, icon: tinted(icon, ...SHOWN.metal) };
}

/**
 * How many quads the game makes of a picture, as PixelMesh.java does: front and back as
 * rectangles of one color and thickness, and the rims wherever a neighbour is thinner, as strips.
 */
function meshed({ size: n, rgba, thick, glow }) {
    const d = (x, y) => (x < 0 || y < 0 || x >= n || y >= n ? 0 : thick[y * n + x]);
    const color = (i) => (rgba[i * 4] << 16) | (rgba[i * 4 + 1] << 8) | rgba[i * 4 + 2];
    const same = (a, b) => thick[a] === thick[b] && glow[a] === glow[b] && color(a) === color(b);
    const done = new Uint8Array(n * n);
    let quads = 0, pixels = 0;
    for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
        const i = y * n + x;
        if (!thick[i]) continue;
        pixels++;
        if (done[i]) continue;
        let w = 1;
        while (x + w < n && !done[i + w] && thick[i + w] && same(i, i + w)) w++;
        let h = 1;
        const row = (at) => { for (let k = x; k < x + w; k++) if (done[at * n + k] || !thick[at * n + k] || !same(i, at * n + k)) return false; return true; };
        while (y + h < n && row(y + h)) h++;
        for (let j = y; j < y + h; j++) for (let k = x; k < x + w; k++) done[j * n + k] = 1;
        quads += 2;
    }
    for (const [dx, dy] of [[-1, 0], [1, 0], [0, -1], [0, 1]]) {
        for (let line = 0; line < n; line++) {
            let last = -1;
            for (let at = 0; at < n; at++) {
                const x = dx ? line : at, y = dx ? at : line, i = y * n + x;
                const open = thick[i] && thick[i] > d(x + dx, y + dy);
                if (open && !(last >= 0 && same(last, i))) quads++;
                last = open ? i : -1;
            }
        }
    }
    return { pixels, quads };
}

// ---- The two weapons.

const hammerOld = flat(path.join(here, 'drafts/great_hammer'), 'great_hammer_c', 'great_haft', 1 / 16);
// The draft's grip file has its height wrong (35 for 54). The rear hand is 14 pixels up the diagonal.
hammerOld.grip = [14 * Math.SQRT1_2, 64 - 14 * Math.SQRT1_2];
const ultraOld = flat(path.join(looks, 'ultra_greatsword'), 'coulter', 'long_handle', (0.85 * 2.685) / 64);
const swordOld = flat(path.join(looks, 'sword/metal'), 'straight_blade', 'short_grip', 0.85 / 32);
const hammerNow = flat(path.join(looks, 'hammer/metal'), 'maul_head', 'long_handle', (0.85 * 1.5) / 32);

/** Quads in blocks, the middle of their box at the origin. */
function centred(quads) {
    const lo = [1e9, 1e9, 1e9], hi = [-1e9, -1e9, -1e9];
    for (const q of quads) for (const p of q.p) for (let a = 0; a < 3; a++) { lo[a] = Math.min(lo[a], p[a]); hi[a] = Math.max(hi[a], p[a]); }
    return moved(quads, move(...lo.map((v, a) => -(v + hi[a]) / 2)));
}
/** A picture's stack of boxes, lying as model3d's `lying` does. `turned` shows its other face, so that the same side of both is up. */
const lyingOld = (m, turned) => centred(moved(stack(m), held([0, 0, 0], m.unit, [0, 0, 0], [1, 0, 0], [0, 0, turned ? -1 : 1])));

/**
 * The weapon in the world, one hand at `at`: `model` is 'old' or a family.
 * The old picture's grip is the model's grip socket.
 */
function inWorld(w, model, at, to, face) {
    if (model === 'old') return moved(stack(w.old), held([0, 0, 0], w.old.unit, at, to, w.turned ? face.map((v) => -v) : face));
    const all = parts(w.name, model);
    return moved(all.flatMap((p) => p.quads(model)), held(all[0].sockets.grip, UNIT, at, to, face));
}
const along = (at, to, far) => at.map((v, i) => v + norm(to)[i] * far);

const list = [
    {
        name: 'great_hammer', title: 'Large hammer, draft C: caged relic drums', old: hammerOld, turned: false, scale: 185,
        size: '2.5 blocks long, head 1.75 across. Flat: 7 pixels (0.44 blocks) thick at most. Model: head 0.75 deep, 32 texels a block',
        // Across the body, the rear hand low at the left, the head over the right shoulder, the faces fore and aft.
        carry: (() => { const to = [-0.5, 0.82, 0.12], at = [0.2, 0.86, 0.34]; return { at, to, face: cross([0, 0, 1], norm(to)), hands: [at, along(at, to, 26 * UNIT)] }; })(),
        first: { at: [0.44, -0.5, -0.85], to: [-0.3, 0.74, -0.6], face: [1, 0.1, 0.5], scale: 0.62 },
    },
    {
        name: 'ultra_greatsword', title: 'Ultra greatsword, the Coulter, as the game has it', old: ultraOld, turned: true, scale: 168,
        size: '2.23 blocks hand to point, as today. Flat: 4 pixels (0.14 blocks) thick. Model: back 0.25, edge 0.06, 32 texels a block',
        // Before the body in both hands, the point up over the right shoulder, the edge ahead.
        carry: (() => { const to = [-0.62, 0.72, 0.3], at = [-0.06, 0.95, 0.36]; return { at, to, face: [0.8, 0.1, -0.6], hands: [along(at, to, -8.2 * 1.141 * UNIT), at] }; })(),
        first: { at: [0.44, -0.5, -0.85], to: [-0.34, 0.7, -0.62], face: [-0.5, 0.2, 0.84], scale: 0.62 },
    },
];

// ---- The sheet.

const W = 2560, ROW = 430, LOOK = 470, HEAD = 96;
const c = canvas(W, HEAD + list.length * (64 + 2 * ROW + 44 + LOOK) + 40, night);
c.text('Weapons as real models', 28, 24, 6, paper);
c.text('issue 873  /  today against a model  /  same cameras', W - 28, 36, 3, brass, 1);
c.rect(0, HEAD - 4, W, 3, brass);
const paste = (px, w, h, x, y) => c.image(px, w, h, Math.round(x), Math.round(y), 1);
const cells = [['Side', 190, 560], ['Three quarters', 750, 500], ['Edge on, and from the point', 1250, 430], ['Held, from behind', 1680, 300], ['First person', 1980, 360], ['In a slot', 2340, 220]];

/** One row of pictures: `quads` lying, `world(at, to, face)` held, and its slot pictures. */
function row(w, y, label, note, quads, world, slots) {
    c.text(label, 24, y + 20, 4, paper);
    note.forEach((line, i) => c.text(line, 24, y + 64 + i * 22, 2, dim));
    const [side, quarter, edge, heldAt, first] = cells.map(([, x, wide]) => [x, wide]);
    paste(shot(quads, { width: side[1], height: ROW - 40, view: VIEWS.side, scale: w.scale }), side[1], ROW - 40, side[0], y + 30);
    paste(shot(quads, { width: quarter[1], height: ROW - 40, view: VIEWS.quarter, scale: w.scale * 0.92 }), quarter[1], ROW - 40, quarter[0], y + 30);
    paste(shot(quads, { width: edge[1], height: 170, view: VIEWS.edge, scale: w.scale * 0.76 }), edge[1], 170, edge[0], y + 34);
    paste(shot(quads, { width: edge[1], height: 210, view: VIEWS.end, scale: w.scale * (w.name === 'great_hammer' ? 0.76 : 1.5) }), edge[1], 210, edge[0], y + 204);
    // From behind and a little above, off to the right, as the third-person camera sees a player.
    const { at, to, face, hands } = w.carry, ppb = 104;
    c.rect(heldAt[0] + 10, y + ROW - 38, heldAt[1] - 20, 2, night);
    const behind = chain(rx(12), ry(204), move(0, -1.18, 0));
    paste(shot([...figure(hands), ...world(at, to, face)], { width: heldAt[1], height: ROW - 20, view: behind, scale: ppb, cy: (ROW - 20) / 2 + 26 }), heldAt[1], ROW - 20, heldAt[0], y + 10);
    // Through the player's eyes: 70 degrees up and down, the hand at the lower right.
    const fw = first[1] - 20, fh = Math.round(fw * 0.62), fx = first[0] + 10, fy = y + 84, f = w.first;
    c.rect(fx - 2, fy - 2, fw + 4, fh + 4, night);
    c.rect(fx, fy, fw, Math.round(fh * 0.56), '#8FA3BF');
    c.rect(fx, fy + Math.round(fh * 0.56), fw, fh - Math.round(fh * 0.56), '#5E7A52');
    const arm = (() => {
        const from = [0.62, -0.95, -0.35], y2 = norm(f.at.map((v, i) => v - from[i])), x2 = norm(cross(y2, [0, 0, 1])), z2 = cross(x2, y2), p = 1.8 / 32;
        const m = [x2[0] * p, y2[0] * p, z2[0] * p, f.at[0], x2[1] * p, y2[1] * p, z2[1] * p, f.at[1], x2[2] * p, y2[2] * p, z2[2] * p, f.at[2]];
        return [...box([-2, -14, -2], [2, -1.6, 2], [96, 100, 128], m), ...box([-2, -1.6, -2], [2, 2, 2], [186, 160, 138], m)];
    })();
    // The game shows a long weapon smaller in the first person. So does this, about the hand.
    const near = moved(world([0, 0, 0], f.to, f.face), chain(move(...f.at), size(f.scale)));
    paste(shot([...arm, ...near], { width: fw, height: fh, view: move(0, 0, 0), scale: fh / 2 / Math.tan((35 * Math.PI) / 180), lens: true }), fw, fh, fx, fy);
    // In a slot: enlarged and as it is.
    slots.forEach(([words, px, n, zoom], i) => {
        const x = cells[5][1] + 6, top = y + 44 + i * 124;
        c.rect(x, top, n * zoom + 8, n * zoom + 8, slot);
        c.image(px, n, n, x + 4, top + 4, zoom);
        c.rect(x + n * zoom + 24, top + (n * zoom - 18) / 2, n > 16 ? 36 : 20, n > 16 ? 36 : 20, slot);
        c.image(px, n, n, x + n * zoom + 26, top + (n * zoom - 18) / 2 + 2, 1);
        c.text(words, x, top + n * zoom + 14, 2, dim);
    });
}

/**
 * The slot picture of a model: seen from the side, corner to corner, in whole pixels, with the
 * dark rim at the lower right that every slot picture has. Shorter and stouter than it is, as the
 * drawn ones are, or a haft would be half a pixel.
 */
function baked(w, family, n, stout) {
    const all = parts(w.name, family), [[x0, x1], [y0, y1]] = bounds(all), short = 1 / stout ** 0.5;
    const mid = [(x0 + x1) / 2, (y0 + y1) / 2, 0];
    const fit = (n - 2.5) / ((((y1 - y0) * short + (x1 - x0) * stout) * UNIT) / Math.SQRT2);
    const lie = chain(held([0, 0, 0], UNIT, [0, 0, 0], [1, 1, 0], [0, 0, w.turned ? -1 : 1]), [stout, 0, 0, 0, 0, short, 0, 0, 0, 0, 1, 0], move(-mid[0], -mid[1], 0));
    const px = shot(moved(all.flatMap((p) => p.quads(family)), lie), { width: n, height: n, view: move(0, 0, 0), scale: fit, cx: n / 2 - 0.5, cy: n / 2 - 0.5, fine: 4 });
    const out = new Uint8ClampedArray(n * n * 4), on = (x, y) => x >= 0 && y >= 0 && px[(y * n + x) * 4 + 3] > 110;
    for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) {
        const i = (y * n + x) * 4;
        if (on(x, y)) out.set([px[i], px[i + 1], px[i + 2], 255], i);
        else if (on(x - 1, y) || on(x, y - 1)) out.set([14, 10, 18, 255], i);
    }
    return out;
}

let y = HEAD;
const counts = [];
for (const w of list) {
    c.rect(0, y, W, 64, band);
    c.text(w.title, 28, y + 22, 3, brass);
    c.text(w.size, W - 28, y + 24, 2, paper, 1);
    y += 64;
    c.rect(0, y, W, ROW, ground);
    c.rect(0, y + ROW, W, ROW, other);
    cells.forEach(([words, x, wide]) => c.text(words, x + wide / 2, y + 8, 2, brass, 0.5));
    const before = meshed(w.old), after = count(parts(w.name, 'metal'));
    counts.push([w.name, before, after]);
    row(w, y, 'Today', ['flat picture,', 'each pixel a box', `${before.pixels} pixels`, `${before.quads} quads`], lyingOld(w.old, w.turned), (...a) => inWorld(w, 'old', ...a), [['drawn, 16', w.old.icon, 16, 4]]);
    row(w, y + ROW, 'Model', ['boxes with', 'a texture', `${after.boxes} boxes`, `${after.seen} quads`], lying(w.name, 'metal'), (...a) => inWorld(w, 'metal', ...a),
        [['model, 16', baked(w, 'metal', 16, 1.7), 16, 4], ['model, 32', baked(w, 'metal', 32, 1.25), 32, 3]]);
    y += 2 * ROW;
    c.rect(0, y, W, 44, band);
    c.text('The model in metal, bone and arcane', 28, y + 10, 3, brass);
    c.text('plain form  /  gray in the texture takes the material\'s color, as in the flat pictures', W - 28, y + 14, 2, paper, 1);
    y += 44;
    c.rect(0, y, W, LOOK, ground);
    families.forEach((family, i) => {
        const x = 20 + i * 840, n = count(parts(w.name, family));
        paste(shot(lying(w.name, family), { width: 820, height: LOOK - 50, view: VIEWS.quarter, scale: w.scale * (w.name === 'great_hammer' ? 1.12 : 1.6) }), 820, LOOK - 50, x, y + 6);
        c.text(`${family}  /  ${n.boxes} boxes, ${n.seen} quads`, x + 410, y + LOOK - 34, 3, paper, 0.5);
    });
    y += LOOK;
}

const out = path.resolve('build/review');
fs.mkdirSync(out, { recursive: true });
fs.writeFileSync(path.join(out, 'weapons-3d.png'), c.png());
for (const [name, m] of [['sword, in the game', swordOld], ['hammer, in the game', hammerNow], ['ultra greatsword, in the game', ultraOld], ['large hammer C, flat draft', hammerOld]]) {
    const n = meshed(m);
    console.log(name.padEnd(30), `${n.pixels} pixels, ${n.quads} quads`);
}
for (const [name, , after] of counts) console.log(`${name}, model`.padEnd(30), `${after.boxes} boxes, ${after.quads} quads, ${after.seen} seen`);
