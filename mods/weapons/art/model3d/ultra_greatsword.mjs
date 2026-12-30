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
const FORM = 1, line = great.coulterLine(FORM);

/** The blade's section: thin at the edge, thick along the back. */
function section(u, v, back = 8) {
    const fromEdge = v - line.edge(u), fromBack = line.deep(u, v);
    if (u > 5 && fromEdge < 1.5) return 2;
    if (u > 8 && fromEdge < 3.2) return 4;
    return fromBack < 1.7 ? back : 6;
}
/** The body of the blade is the one large shape of the material itself. */
const body = { metal: (s) => s.k === 'm' && s.d === 4, bone: (s) => s.k === 'm' && s.worn, arcane: (s) => s.k === 'old' && s.d === 4 };

function head(family) {
    const p = new Part('coulter'), shapes = great.head.coulter[family](FORM);
    plate(p, shapes, {
        scale: SCALE, field: [-22, -4, 16, 72],
        deep: (s, u, v) => (body[family](s) ? (family === 'bone' ? (line.deep(u, v) < 1.8 ? 8 : 6) : section(u, v)) : Math.min(10, thick(s.d) + (s.d >= 5 ? 2 : 0))),
    });
    const tip = [-12.4 * SCALE, 59 * SCALE, 0];
    p.socket('tip', tip).socket('bar', [great.BAR.v * SCALE, great.BAR.u * SCALE, 0]);
    // The edge from its heel to the point, and the whole slab for walls.
    p.section('edge', [[-9 * SCALE, 12 * SCALE, 0], [-6 * SCALE, 34 * SCALE, 0], [-6.5 * SCALE, 50 * SCALE, 0], tip], 2);
    p.section('blade', [[0, 2 * SCALE, 0], [0, 40 * SCALE, 0], [-5 * SCALE, 56 * SCALE, 0]], 7);
    return p;
}
function handle(family) {
    const p = new Part('long_handle'), shapes = great.handle[family](FORM);
    // As deep as it is broad: a grip is round, a pommel a knob.
    plate(p, shapes, { scale: SCALE, field: [-6, -21, 6, 0], deep: (s) => (s.d >= 6 ? 8 : s.d === 5 ? 6 : 4) });
    p.socket('grip', [0, great.HANDS.upper * SCALE, 0]).socket('second', [0, great.HANDS.lower * SCALE, 0]);
    p.section('haft', [[0, -15.2 * SCALE, 0], [0, 0, 0]], 2.5);
    return p;
}

export const words = 'Ultra greatsword, the Coulter';
const each = (f) => Object.fromEntries(['metal', 'bone', 'arcane'].map((family) => [family, () => f(family)]));
export const heads = each(head);
export const handles = each(handle);
