// node sample.mjs <folder> [quick]: the sample of the ordinary shells for the owner (#315). quick: every shell small, from four sides.
import fs from 'node:fs';
import { png } from '../../mob-affixes/art/scripts/lib.mjs';
import { scene, text } from '../../mob-affixes/art/scripts/skeleton_lib.mjs';
import * as mailcoat from './mailcoat.mjs';
import * as plate from './plate.mjs';
import { Suit, poses } from './suit.mjs';
import * as wrap from './wrap.mjs';

const [dir = '.', quick] = process.argv.slice(2);
const CUTS = { wrap, mail: mailcoat, plate }, PIECES = ['helmet', 'chestplate', 'leggings', 'boots'], NAMES = { 1: 'COMMON', 3: 'RARE', 5: 'LEGENDARY' };
const ink = [236, 230, 218], soft = [176, 178, 186];

/** Four pieces, each [cut, material, form], on one wearer. */
function outfit(pieces, slim = false) {
    const from = pieces.map(([cut, material, form]) => CUTS[cut][material](form, slim)), m = new Suit('outfit', 256, 512, 7);
    m.arm = from[0].arm;
    m.bones = from[0].bones.map((b, n) => ({ ...b, cubes: [...b.cubes.filter((c) => !c.piece), ...from.flatMap((s, i) => s.bones[n].cubes.filter((c) => c.piece === PIECES[i]))].map((c) => ({ ...c })) }));
    return m.pack();
}
const suit = (cut, material, form, slim) => outfit(PIECES.map(() => [cut, material, form]), slim);
function shot(m, W, H, yaw, { scale = 8.4, pose = 'stand', base = H - 36, black, label, dx = 0 } = {}) {
    const b = new Uint8ClampedArray(W * H * 4), flat = [200, 200, 200];
    scene(b, W, H, [{ m, x: W / 2 / scale + dx, pose: poses[pose] ?? {} }], { yaw, pitch: 6, scale, base, bg: black ? flat : [84, 90, 101], floor: black ? flat : [66, 68, 70] });
    if (black) for (let i = 0; i < b.length; i += 4) { const v = [0, 1, 2].every((k) => Math.abs(b[i + k] - 200) < 3) ? 200 : 20; b[i] = b[i + 1] = b[i + 2] = v; }
    return { b, W, H, label, black };
}
function sheet(name, rows) {
    const W = Math.max(...rows.map((r) => r.shots.reduce((n, s) => n + s.W + 4, -4))), H = rows.reduce((n, r) => n + (r.title ? 50 : 4) + r.shots[0].H, 0), out = new Uint8ClampedArray(W * H * 4);
    for (let i = 0; i < out.length; i += 4) out.set([38, 40, 46, 255], i);
    let y = 0;
    for (const r of rows) {
        if (r.title) text(out, W, r.title, W / 2, y + 14, 5, ink);
        y += r.title ? 50 : 4;
        let x = 0;
        for (const p of r.shots) {
            for (let j = 0; j < p.H; j++) out.set(p.b.subarray(j * p.W * 4, (j + 1) * p.W * 4), ((y + j) * W + x) * 4);
            if (p.label) text(out, W, p.label, x + p.W / 2, y + p.H - 22, 3, p.black ? [60, 60, 60] : soft);
            x += p.W + 4;
        }
        y += r.shots[0].H;
    }
    fs.writeFileSync(`${dir}/${name}.png`, png(W, H, out));
}

const ALL = [['wrap', 'metal'], ['mail', 'metal'], ['plate', 'metal'], ['plate', 'bone'], ['plate', 'arcane']], FORMS = [1, 3, 5];
if (quick) {
    for (const [cut, material] of ALL) if (quick === 'quick' || quick === `${cut}_${material}`) sheet(`${cut}_${material}`, FORMS.map((f) => { const m = suit(cut, material, f); return { shots: [205, 180, 270, 25].map((y) => shot(m, 330, 450, y, { scale: 9.2 })) }; }));
    process.exit();
}
const W = 320, H = 440;
const pair = (list, title, words) => sheet(title, list.map(([cut, material], i) => ({
    title: words[i], shots: FORMS.flatMap((f) => { const m = suit(cut, material, f); return [shot(m, W, H, 205, { label: NAMES[f] }), shot(m, W, H, 25)]; }),
})));
pair(ALL.slice(0, 3), 'cuts', ['WRAP   METAL', 'MAIL   METAL', 'PLATE   METAL']);
pair(ALL.slice(2), 'materials', ['PLATE   METAL', 'PLATE   BONE', 'PLATE   ARCANE']);
const MIXES = [
    [['mail', 'metal', 3], ['plate', 'metal', 5], ['wrap', 'metal', 3], ['plate', 'metal', 1]],
    [['wrap', 'metal', 5], ['mail', 'metal', 3], ['mail', 'metal', 1], ['wrap', 'metal', 3]],
    [['plate', 'bone', 3], ['wrap', 'metal', 3], ['plate', 'metal', 3], ['plate', 'bone', 5]],
    [['plate', 'metal', 5], ['plate', 'arcane', 3], ['mail', 'metal', 5], ['plate', 'arcane', 5]],
];
sheet('mixes', [205, 25].map((y, i) => ({ title: i ? '' : 'MIXED OUTFITS', shots: MIXES.map((p, k) => shot(outfit(p), 420, 520, y, { scale: 10.5, label: i ? '' : ['ONE', 'TWO', 'THREE', 'FOUR'][k] })) })));
const row = ALL.slice(0, 3).flatMap(([c, k]) => FORMS.map((f) => [suit(c, k, f), `${c.toUpperCase()}`]));
sheet('outlines', [{ title: 'OUTLINES', shots: row.map(([m, l]) => shot(m, 210, 330, 180, { scale: 6.4, black: 1, label: l })) }, { shots: row.map(([m]) => shot(m, 210, 90, 205, { scale: 1.7, black: 1, base: 74 })) }]);
sheet('bent', ALL.map(([c, k]) => { const m = suit(c, k, 5), r = suit(c, k, 3); return { title: `${c.toUpperCase()}   ${k.toUpperCase()}`, shots: [['walk', m], ['block', m], ['sneak', m], ['walk', r], ['block', r]].map(([p, q], i) => shot(q, W, H, 270, { scale: 8, pose: p, label: i < 3 ? 'LEGENDARY' : 'RARE' })) }; }));

// Whether a trim lies on every plate, and a cape on every back. Pattern and cape are only stand-ins.
const pattern = (b, side, x, y) => {
    const a = Math.abs(x), q = Math.round(y);
    if (b === 'body') return a > 3 && a < 3.9 ? 1 : q === 22 || q === 17 ? 1.1 : 0;
    if (b === 'head') return q === 33 || q === 31 ? 1.05 : a < 0.7 ? 0.9 : 0;
    return q % 5 === 0 ? 1.05 : a < 0.6 ? 0.85 : 0;
};
const caped = (m) => {
    for (const b of m.bones) b.cubes = b.cubes.filter((c) => !c.back);
    return m.box('body', [0, 16, 4.6], [10, 16, 1], () => (x, y) => [70, 92, 84 - y, 0], { rot: [-10, 0, 0], pivot: [0, 24, 3.6] }).pack();
};
sheet('fits', [{ title: 'TRIM   AND   CAPE', shots: ALL.map(([c, k]) => shot(suit(c, k, 3).trim(pattern, [62, 170, 150]), W, H, 205, { label: 'TRIM' })) }, { shots: ALL.map(([c, k]) => shot(caped(suit(c, k, 5)), W, H, 25, { label: 'CAPE' })) }]);
