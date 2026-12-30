// The ultra greatsword as the game has it today, the Coulter on its long handle
// (../great_blade.mjs), as a real model (#873). Nothing here is in the game.
//
// It is not drawn anew. The flat drawing is laid along the weapon and given the thickness that
// its shading only pretends: an edge ground thin, a thick back, a collar,
// a bar and a pommel that are as deep as they are broad. A pixel of the drawing is 0.0357 blocks
// when the weapon is held (64 of them over 0.85 * 2.685 blocks), so the drawing is 1.14 texels to
// its unit: 2.23 blocks from the leading hand to the point, as today.
import { Part, plate, thick } from './kit.mjs';
import * as great from '../great_blade.mjs';

export const SCALE = (0.85 * 2.685 / great.FIELD) * 32;
export const FORMS = [1, 2, 3, 4, 5];
/** Where a place of the drawing is on the model: [x, y]. */
const at = (u, v) => [v * SCALE, u * SCALE];

/** The blade's section: thin at the edge, thick along the back. */
function section(line, u, v, back = 8) {
    const fromEdge = v - line.edge(u), fromBack = line.deep(u, v);
    // What stands out over the back (a tooth) is a plate, not the spine.
    if (fromBack < -0.4 && u > 10) return 4;
    if (u > 5 && fromEdge < 1.5) return 2;
    if (u > 8 && fromEdge < 3.2) return 4;
    return fromBack < 1.7 ? back : 6;
}
/** The body of the blade is the one large shape of the material itself. */
const body = { metal: (s) => s.k === 'm' && s.d === 4, bone: (s) => s.k === 'm' && s.worn, arcane: (s) => s.k === 'old' && s.d === 4 };

/**
 * Every form is the drawing of that form, converted: I to V lie in the one model as boxes of
 * their own (`f11_` to `f55_`), since a form changes the outline itself (the blade broadens, its
 * back dips, pieces move apart). The sockets are those of the plain form for all five; the point
 * of V lies 0.7 texels beyond.
 */
function head(family) {
    const p = new Part('coulter');
    for (const form of FORMS) {
        // Only steel changes its outline with the form. Bone and arcane grow on the plain one.
        const line = great.coulterLine(family === 'metal' ? form : 1);
        plate(p.form(form, form), great.head.coulter[family](form), {
            scale: SCALE, field: [-24, -9, 22, 74],
            deep: (s, u, v) => (body[family](s) ? (family === 'bone' ? (line.deep(u, v) < 1.8 ? 8 : 6) : section(line, u, v)) : Math.min(10, thick(s.d) + (s.d >= 5 ? 2 : 0))),
        });
    }
    const tip = [...at(59, -12.4), 0];
    p.socket('tip', tip).socket('bar', [...at(great.BAR.u, great.BAR.v), 0]);
    // The edge from its heel to the point, and the whole slab for walls.
    p.section('edge', [[...at(12, -9), 0], [...at(34, -6), 0], [...at(50, -6.5), 0], tip], 2);
    p.section('blade', [[0, 2 * SCALE, 0], [0, 40 * SCALE, 0], [...at(56, -5), 0]], 7);
    return p.form();
}
function handle(family) {
    const p = new Part('long_handle');
    // As deep as it is broad: a grip is round, a pommel a knob.
    for (const form of FORMS) plate(p.form(form, form), great.handle[family](form), { scale: SCALE, field: [-8, -23, 8, 0], deep: (s) => (s.d >= 6 ? 8 : s.d === 5 ? 6 : 4) });
    p.socket('grip', [0, great.HANDS.upper * SCALE, 0]).socket('second', [0, great.HANDS.lower * SCALE, 0]);
    p.section('haft', [[0, -15.2 * SCALE, 0], [0, 0, 0]], 2.5);
    return p.form();
}

export const words = 'Ultra greatsword, the Coulter';
const each = (f) => Object.fromEntries(['metal', 'bone', 'arcane'].map((family) => [family, () => f(family)]));
export const heads = each(head);
export const handles = each(handle);
