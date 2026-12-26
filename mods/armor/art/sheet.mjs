// node sheet.mjs <folder>: draws bone.png and rift.png. node sheet.mjs <folder> <family> quick: forms only, small.
// node sheet.mjs <folder> forms: both families in all five forms side by side, by rarity, and pieces of mixed rarities.
import fs from 'node:fs';
import { png } from '../../mob-affixes/art/scripts/lib.mjs';
import { scene, text } from '../../mob-affixes/art/scripts/skeleton_lib.mjs';
import { Suit, poses } from './suit.mjs';
import { bone } from './bone.mjs';
import { rift } from './rift.mjs';

const [dir = '.', only, quick] = process.argv.slice(2);
const families = { bone, rift };
const ink = [236, 230, 218], soft = [176, 178, 186];

/** One picture of one suit. */
function shot(m, W, H, yaw, o = {}) {
    const b = new Uint8ClampedArray(W * H * 4), scale = o.scale ?? 8;
    scene(b, W, H, [{ m, x: W / 2 / scale + (o.dx ?? 0), pose: o.pose ?? {} }], { yaw, pitch: o.pitch ?? 6, scale, base: o.base ?? H - 40, bg: [84, 90, 101], floor: [66, 68, 70], ...o.scene });
    if (o.black) for (let i = 0; i < b.length; i += 4) { const v = [0, 1, 2].every((k) => Math.abs(b[i + k] - 200) < 3) ? 200 : 20; b[i] = b[i + 1] = b[i + 2] = v; }
    return { b, W, H };
}
function sheet(file, W, rows) {
    const H = rows.reduce((n, r) => n + r.h, 0), out = new Uint8ClampedArray(W * H * 4);
    for (let i = 0; i < out.length; i += 4) out.set([38, 40, 46, 255], i);
    let y = 0;
    for (const r of rows) {
        let x = 0;
        for (const p of r.shots ?? []) { for (let j = 0; j < p.H; j++) out.set(p.b.subarray(j * p.W * 4, (j + 1) * p.W * 4), ((y + (r.top ?? 0) + j) * W + x) * 4); if (p.label) text(out, W, p.label, x + p.W / 2, y + (r.top ?? 0) + p.H - 24, 3, soft); x += p.W + 4; }
        if (r.title) text(out, W, r.title, r.x ?? W / 2, y + 14, r.size ?? 5, ink);
        y += r.h;
    }
    fs.writeFileSync(file, png(W, H, out));
}
/** Made up for the sketch, to show where any trim would lie: a band with hooks, and lines beside the middle. */
const pattern = (b, side, x, y) => {
    const a = Math.abs(x), q = Math.round(y);
    if (b === 'body') return a > 3 && a < 3.9 ? 1 : (q === 22 || q === 17) ? 1.1 : q === 21 && Math.round(a) % 2 === 0 ? 0.8 : 0;
    if (b === 'head') return (q === 33 || q === 31) ? 1.05 : a < 0.7 ? 0.9 : 0;
    return q % 5 === 0 ? 1.05 : a < 0.6 ? 0.85 : 0;
};

const RARITIES = ['COMMON', 'UNCOMMON', 'RARE', 'EPIC', 'LEGENDARY'], PIECES = ['helmet', 'chestplate', 'leggings', 'boots'];
/** Some pieces, each [family, form] or nothing, on a wearer or alone. */
function outfit(pieces, bare) {
    const from = PIECES.map((piece, i) => pieces[i] && families[pieces[i][0]](pieces[i][1], false)), any = from.find(Boolean);
    const m = new Suit('outfit', 256, 512, 7);
    m.bones = any.bones.map((b, n) => ({ ...b, cubes: [
        ...(bare ? [] : b.cubes.filter((c) => !c.piece)),
        ...from.flatMap((s, i) => (s ? s.bones[n].cubes.filter((c) => c.piece === PIECES[i]) : [])),
    ].map((c) => ({ ...c })) }));
    return m.pack();
}
if (only === 'forms') {
    const W = 330, H = 460, S = 120, forms = [1, 2, 3, 4, 5];
    const rows = [];
    for (const name of Object.keys(families)) {
        rows.push({ h: 0, title: `${name.toUpperCase()} ARMOR` });
        for (const yaw of [205, 20]) rows.push({ h: H + 50, top: 50, shots: forms.map((f) => ({ ...shot(outfit(PIECES.map(() => [name, f])), W, H, yaw, { scale: 8.4 }), label: RARITIES[f - 1] })) });
        // Every piece alone, about as large as in a slot at a large interface size.
        rows.push({ h: S + 20, top: 10, shots: PIECES.flatMap((_, i) => forms.map((f) =>
            shot(outfit(PIECES.map((__, k) => (k === i ? [name, f] : null)), true), 79, S, 205, { scale: 3, base: [142, 113, 86, 68][i], scene: { floor: [84, 90, 101] } }))) });
    }
    const mixes = [['bone', [1, 5, 3, 2]], ['bone', [4, 2, 1, 5]], ['rift', [5, 1, 4, 3]], ['rift', [2, 4, 1, 5]], ['both', [5, 3, 1, 4]]];
    rows.push({ h: 0, title: 'SEVERAL RARITIES, FROM HEAD TO FEET' });
    rows.push({ h: H + 50, top: 50, shots: mixes.map(([name, of]) => ({ ...shot(outfit(of.map((f, i) => [name === 'both' ? ['bone', 'rift'][i % 2] : name, f])), W, H, 205, { scale: 8.4 }), label: of.join(' ') })) });
    sheet(`${dir}/forms.png`, (W + 4) * 5, rows);
    process.exit();
}

for (const [name, make] of Object.entries(families)) {
    if (only && only !== 'all' && only !== name) continue;
    const forms = quick ? [1, 2, 3, 4, 5].map((t) => [t]) : [[1, 'FORM I'], [3, 'FORM III'], [5, 'FORM V']];
    const views = [['FRONT', 180], ['HALF SIDE', 215], ['SIDE', 270], ['BACK', 0]];
    if (quick) {
        const W = 300, H = 430;
        sheet(`${dir}/${name}_quick.png`, (W + 4) * 5, forms.map(([t]) => ({ h: H + 4, shots: [...views, ['', 35]].map(([, y]) => shot(make(t, false), W, H, y, { scale: 7.4 })) })));
        sheet(`${dir}/${name}_poses.png`, (W + 4) * 5, forms.map(([t]) => ({ h: H + 4, shots: [['walk', 270], ['sneak', 270], ['swing', 215], ['swing', 300], ['block', 220]].map(([p, y]) => shot(make(t, false), W, H, y, { scale: 7.4, pose: poses[p] })) })));
        continue;
    }
    const W = 330, H = 500, wide = forms.map(([t]) => make(t, false)), thin = forms.map(([t]) => make(t, true));
    const rows = [{ h: 60, title: `${name.toUpperCase()} ARMOR`, size: 8 }];
    forms.forEach(([, label], i) => {
        const o = { scale: 8.4 };
        rows.push({ h: 46, title: `${label}    WIDE ARMS`, x: (W + 4) * 2 }, { h: 0, title: '' });
        rows.at(-2).h = 0;
        rows.push({ h: 0, title: `${label}    SLIM ARMS`, x: (W + 4) * 5.5 });
        rows.push({ h: H + 54, top: 46, shots: [
            ...views.map(([l, y]) => ({ ...shot(wide[i], W, H, y, o), label: l })),
            ...[views[0], views[2], views[3]].map(([l, y]) => ({ ...shot(thin[i], W, H, y, o), label: l })),
        ] });
    });
    const full = wide[2], P = (p, y, label, o = {}) => ({ ...shot(full, W, H, y, { scale: 7.6, pose: poses[p], ...o }), label });
    rows.push({ h: H + 54, top: 46, title: 'FORM V    MOVING, ELBOWS AND KNEES BENT', shots: [
        P('walk', 270, 'WALK'), P('walk', 205, 'WALK'), P('sneak', 270, 'SNEAK'), P('sneak', 210, 'SNEAK'), P('swing', 215, 'SWING'), P('swing', 320, 'SWING'), P('block', 215, 'BLOCK'),
    ] });
    const night = { scene: { dark: 1, bg: [16, 18, 28], floor: [10, 11, 14] } }, black = { black: 1, scene: { bg: [200, 200, 200], floor: [200, 200, 200] } };
    const trimmed = make(3, false).trim(pattern, name === 'bone' ? [92, 190, 170] : [226, 176, 74]);
    rows.push({ h: H + 54, top: 46, title: 'NIGHT        OUTLINES        A TRIM ON FORM III', shots: [
        ...wide.map((m, i) => ({ ...shot(m, W, H, 200, { scale: 7.6, ...night }), label: forms[i][1] })).slice(1),
        ...wide.map((m, i) => ({ ...shot(m, W, H, 180, { scale: 7.6, ...black }), label: '' })),
        ...[180, 0].map((y) => ({ ...shot(trimmed, W, H, y, { scale: 8.4 }), label: 'TRIM' })),
    ] });
    sheet(`${dir}/${name}.png`, (W + 4) * 7, rows);
}
