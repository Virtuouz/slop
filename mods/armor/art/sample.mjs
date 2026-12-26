// node sample.mjs <folder> [quick]: sheets of the ordinary shells. quick: every shell small, from four sides; or one of them, such as mail_bone.
import fs from 'node:fs';
import { png } from '../../mob-affixes/art/scripts/lib.mjs';
import { scene, text } from '../../mob-affixes/art/scripts/skeleton_lib.mjs';
import * as mailcoat from './mailcoat.mjs';
import * as plate from './plate.mjs';
import { Suit, poses } from './suit.mjs';
import * as wrap from './wrap.mjs';

const [dir = '.', quick] = process.argv.slice(2);
const CUTS = { wrap, mail: mailcoat, plate }, PIECES = ['helmet', 'chestplate', 'leggings', 'boots'], NAMES = [, 'COMMON', 'UNCOMMON', 'RARE', 'EPIC', 'LEGENDARY'];
const ink = [236, 230, 218], soft = [176, 178, 186];

/** Four pieces, each [cut, material, form], on one wearer. only: those alone, without a wearer. */
function outfit(pieces, slim = false, only) {
    const from = pieces.map(([cut, material, form]) => CUTS[cut][material](form, slim)), m = new Suit('outfit', 256, 512, 7);
    m.arm = from[0].arm;
    m.bones = from[0].bones.map((b, n) => ({ ...b, cubes: [...(only ? [] : b.cubes.filter((c) => !c.piece)), ...from.flatMap((s, i) => (only && !only.includes(i) ? [] : s.bones[n].cubes.filter((c) => c.piece === PIECES[i])))].map((c) => ({ ...c })) }));
    return m.pack();
}
const suit = (cut, material, form, slim) => outfit(PIECES.map(() => [cut, material, form]), slim);
function shot(m, W, H, yaw, { scale = 8.4, pose = 'stand', base = H - 36, black, label, air, dx = 0 } = {}) {
    const b = new Uint8ClampedArray(W * H * 4), flat = [200, 200, 200];
    scene(b, W, H, [{ m, x: W / 2 / scale + dx, pose: poses[pose] ?? {} }], { yaw, pitch: 6, scale, base, bg: black ? flat : [84, 90, 101], floor: black ? flat : air ? [84, 90, 101] : [66, 68, 70] });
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

const MATERIALS = ['metal', 'bone', 'arcane'], ALL = Object.keys(CUTS).flatMap((c) => MATERIALS.map((k) => [c, k])), FORMS = [1, 2, 3, 4, 5];
if (quick) {
    for (const [cut, material] of ALL) if (quick === 'quick' || quick === `${cut}_${material}`) sheet(`${cut}_${material}`, [205, 25, 270].map((y) => ({ shots: FORMS.map((f) => shot(suit(cut, material, f), 330, 430, y, { scale: 9, label: NAMES[f] })) })));
    process.exit();
}
const W = 320, H = 440;
/** Every piece alone, about as large as in a slot at a large interface size. */
const pieces = (cut, material) => PIECES.flatMap((_, i) => FORMS.map((f) => shot(outfit(PIECES.map(() => [cut, material, f]), false, [i]), 77, 110, 205, { scale: 3, base: [136, 107, 80, 62][i], air: 1 })));
for (const cut of Object.keys(CUTS)) sheet('full_' + cut, MATERIALS.flatMap((k) => [
    ...[205, 25].map((y, i) => ({ title: i ? '' : `${cut.toUpperCase()}   ${k.toUpperCase()}`, shots: FORMS.map((f) => shot(suit(cut, k, f), W, H, y, { label: i ? '' : NAMES[f] })) })), { shots: pieces(cut, k) },
]));
const MIXES = [
    [['mail', 'metal', 3], ['plate', 'metal', 5], ['wrap', 'metal', 3], ['plate', 'metal', 1]],
    [['wrap', 'metal', 5], ['mail', 'metal', 3], ['mail', 'metal', 1], ['wrap', 'metal', 3]],
    [['plate', 'bone', 3], ['wrap', 'metal', 3], ['plate', 'metal', 3], ['plate', 'bone', 5]],
    [['plate', 'metal', 5], ['plate', 'arcane', 3], ['mail', 'metal', 5], ['plate', 'arcane', 5]],
];
MIXES.push(
    [['mail', 'arcane', 4], ['wrap', 'arcane', 3], ['plate', 'metal', 2], ['mail', 'arcane', 3]],
    [['wrap', 'bone', 5], ['mail', 'bone', 4], ['wrap', 'bone', 2], ['mail', 'metal', 3]],
    [['mail', 'bone', 2], ['plate', 'bone', 4], ['mail', 'bone', 5], ['wrap', 'metal', 4]],
    [['wrap', 'arcane', 4], ['mail', 'metal', 2], ['wrap', 'metal', 5], ['plate', 'metal', 4]],
);
sheet('full_mixed', [MIXES.slice(0, 4), MIXES.slice(4)].flatMap((l, n) => [205, 25].map((y, i) => ({ title: i || n ? '' : 'MIXED OUTFITS', shots: l.map((p) => shot(outfit(p), 420, 500, y, { scale: 10.5 })) }))));
sheet('full_outlines', [{ title: 'OUTLINES', shots: Object.keys(CUTS).flatMap((c) => FORMS.map((f) => shot(suit(c, 'metal', f), 150, 262, 180, { scale: 4.6, black: 1, label: c.toUpperCase() }))) },
    ...MATERIALS.slice(1).map((k) => ({ shots: Object.keys(CUTS).flatMap((c) => FORMS.map((f) => shot(suit(c, k, f), 150, 240, 180, { scale: 4.6, black: 1, base: 226 }))) })),
    ...MATERIALS.map((k) => ({ shots: Object.keys(CUTS).flatMap((c) => FORMS.map((f) => shot(suit(c, k, f), 150, 90, 205, { scale: 1.7, base: 74 }))) }))]);
sheet('full_bent', ['walk', 'block', 'sneak'].map((p) => ({ title: p.toUpperCase(), shots: ALL.map(([c, k]) => shot(suit(c, k, 5), 300, 400, 270, { scale: 7.6, pose: p, label: `${c} ${k}`.toUpperCase() })) })));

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
sheet('full_fits', [{ title: 'TRIM AND CAPE', shots: ALL.map(([c, k]) => shot(suit(c, k, 3).trim(pattern, [62, 170, 150]), W, H, 205, { label: 'TRIM' })) }, { shots: ALL.map(([c, k]) => shot(caped(suit(c, k, 5)), W, H, 25, { label: 'CAPE' })) }]);
