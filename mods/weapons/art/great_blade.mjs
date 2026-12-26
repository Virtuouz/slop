// The ultra greatsword's great blade: a slab longer than its bearer is tall, dragged over the ground.
// Drafts for #360; the game has none of this yet. Same space as pix.mjs, but on a field of 64 units,
// 64 pixels wide, so that its pixels stay about as large as those of the other weapons.
import { circ, curve, line, oval, poly } from './pix.mjs';
import { flat, place, stroke } from './kit.mjs';
import { beam, runes, shatter } from './arcane.mjs';

export const FIELD = 64;
/** Where the blade begins, from the pommel's end of the picture. */
export const SOCKET = 20.4;
const of = (form, values) => values[form - 1];
const round = (u, v) => (v > 1 ? 4 : v > -0.9 ? 2 : 1);
const erase = (pts) => poly('erase', pts);
/** Steel that the ground has rubbed bright, with a few scratches along it. d is how deep it lies, s how far along. */
const ground = (d, s) => (d > 1.6 && d < 2.5 && s % 11 < 6 ? 2 : 4);

/** Two hands' width of leather with a ring between them, and a pommel heavy enough to matter. */
function grip(form, { wide = 4.2, wrap } = {}) {
    const end = -15.2, skin = wrap ?? of(form, ['leather', 'leather', 'black', 'oxblood', 'oxblood']);
    const k = form >= 4 ? 'black' : 'm', ring = form === 5 ? 'gold' : 'm', half = wide / 2 + 0.3;
    return [
        line(skin, [[end + 1, 0, wide], [0, 0, wide]], 4, flat(2)),
        ...[...Array(6)].map((_, i) => stroke(skin, [[end + 2 + i * 2.3, -half, 1], [end + 3.2 + i * 2.3, half, 1]], 4, 1)),
        stroke(ring, [[-7.2, half, 1.7], [-7.2, -half, 1.7]], 5),
        ...(form >= 3 ? [poly(k, [[end - 0.6, 1.6], [end - 1.6 - form * 0.2, 0], [end - 0.6, -1.6]], 4, flat(3))] : []),
        line(k, [[end, 0, wide + 1], [end + 1.6, 0, wide + 0.6]], 6, { shade: round }),
        ...(form >= 3 ? [stroke('m', [[end + 3.2, half, 1.4], [end + 3.2, -half, 1.4]], 5)] : []),
    ];
}

/** I: the slab. Broad, square at the end, a slot in it for the hand that leads. */
export function slab(form) {
    const pts = [[0, 4], [1.6, 7], [50, 8.4], [55, 7.2], [58.4, 4.2], [60.4, 0], [60.4, -8.4], [59.4, -9.4], [3, -7], [0, -4]];
    const edge = (u) => -6.9 - (u / 60) * 2.5, back = (u) => 6.9 + (u / 60) * 1.7;
    return [
        ...grip(form),
        poly('m', pts, 5, {
            shade: (u, v) => {
                // The end's back corner has been ground round on the road, and shines.
                const worn = Math.hypot(u - 47, v + 3) - 12.6;
                if (u > 46 && v > -1 && worn > -1.6) return ground(13.4 - worn * 1.4 - 9, u + v);
                if (v < edge(u) + 2.6) return 4;
                if (v < edge(u) + 3.7) return 1;
                return v > back(u) - 1.6 ? 3 : v > back(u) - 2.7 ? 1 : 2;
            },
        }),
        // Chips in the edge.
        erase([[24, -9], [26.6, -9], [25.4, -7]]), erase([[43, -10], [46.4, -10], [44.4, -7.4]]),
        // The slot, its bar wrapped in leather.
        poly('leather', [[4.4, 7.8], [15.6, 8.2], [15.6, 3.4], [4.4, 3.4]], 6, { shade: (u) => ((u + 40) % 2.4 < 0.9 ? 1 : 2) }),
        erase([[4.6, 3.8], [15.4, 3.8], [16.2, 2], [15.4, -0.6], [4.6, -0.6], [3.8, 2]]),
        ...[[2.4, -3.6], [18.6, 2], [18.6, -3.6]].map(([u, v]) => circ('m', u, v, 1.15, 6, flat(4))),
    ];
}

/** The outline of the coulter, for all its materials: back straight, then bent round like a runner. */
function coulterLine(form) {
    const g = of(form, [1, 1.08, 1.1, 1.14, 1.2]), dip = of(form, [0, 0.3, 2.4, 2.8, 3.2]), long = of(form, [0, 0.2, 0.4, 0.6, 0.6]);
    return {
        g,
        pts: [
            [0, 3], [2, 4.6 * g], [22, 5.6 * g - dip * 0.6], [40, 6.6 * g], [47, 6 * g], [51.8, 1.2 + 1.7 * g], [55.8, -1.2], [58.8, -6.2], [59 + long, -12.4 - long],
            [55, -8.8], [50.6, -6.4], [44, -5.6 * g], [34, -6.4 * g + dip], [22, -8 * g + dip * 0.3], [12, -9.4 * g], [3.6 - form * 0.4, -10.6 * g],
            [7.4, -7], [10.6, -4.4], [11.4, -1.6], [0, -1.6],
        ],
        edge: (u) => (u > 50 ? -6.4 - (u - 50) * 0.6 : u > 44 ? -5.6 * g - (u - 44) * 0.12 : u > 34 ? -6.4 * g + dip + ((u - 34) / 10) * (0.8 * g - dip) : u > 22 ? -8 * g + dip * 0.3 + ((u - 22) / 12) * (1.6 * g + dip * 0.7) : -9.8 * g + ((u - 8) / 14) * (1.8 * g + dip * 0.3)),
        // How far a point lies inside the back.
        deep: (u, v) => (u < 42 ? (4.9 + (u / 40) * 1.7) * g - v : 0.5 + 22 * g - Math.hypot((u - 37.6) * 1.02, v + 15.6 * g)),
    };
}

/**
 * II: the coulter, named for the knife that a plough drags ahead of its share. It is dragged on its
 * back, edge up. The heel of the edge reaches back over the hand that holds it at the blade.
 */
export function coulter(form) {
    const { g, pts, edge, deep } = coulterLine(form), k = form >= 4 ? 'black' : 'm', rivet = form === 5 ? 'gold' : 'm';
    const bar = of(form, ['leather', 'leather', 'black', 'oxblood', 'oxblood']);
    // Teeth lean back to the hand, so that they slide when it is dragged and bite when it is thrust.
    const teeth = of(form, [[], [], [17, 24], [16, 23], [15, 21.6, 28.2]]);
    return [
        ...grip(form),
        ...teeth.map((u, i) => poly(k, [[u - 2.4 - form * 0.3, 7 + form * 0.8 + i * 0.5], [u + 4, 4.4 * g], [u - 0.8, 4 * g]], 4, flat(3))),
        poly('m', pts, 4, {
            shade: (u, v) => {
                const d = deep(u, v);
                if (v < edge(u) + 2.5 && u > 5) return 4;
                if (v < edge(u) + 3.6 && u > 10) return 1;
                // Where it runs over the ground the back is ground flat and bright.
                if (u > 37 && d < 3.6) return ground(d, u - v);
                return d < 1.6 ? 3 : d < 2.8 ? 1 : 2;
            },
        }),
        // From II on a runner is riveted over the back, to be replaced when it is worn through.
        ...(form >= 2 ? [
            line(k, [[30, 5.6 * g, 4], [40, 6.2 * g, 4.8], [46.4, 5 * g, 4.8], [51, 1.8 * g, 4.6], [54.4, -2.6, 3.4]], 6, {
                shade: (u, v) => (deep(u, v) < 2.4 ? 4 : deep(u, v) < 3.6 ? 3 : 1),
            }),
            ...[[33, 3.9 * g], [40.6, 3.9 * g], [47.6, 2.4 * g], [52.6, -1.4]].map(([u, v]) => circ(rivet, u, v, form === 5 ? 1.2 : 1.05, 7, flat(form >= 4 ? 4 : 0))),
        ] : []),
        // The grandest has a second beak behind the first.
        ...(form === 5 ? [poly('m', [[42, -5.4 * g], [50, -5.4], [51, -13.6]], 3, flat(4))] : []),
        ...(form === 1 ? [erase([[27.6, -9], [30.6, -9], [28.8, -5.8]])] : []),
        ...(form >= 4 ? [18, 27].slice(0, form - 3).map((u) => poly('erase', [[u - 2.4, 1.2], [u + 3.6, 1.4], [u + 1.8, -2], [u - 4.2, -2.2]])) : []),
        // The bar over the hand's notch.
        poly(bar, [[1.4, 4.7 * g], [9.4, 5.2 * g], [9.4, -1.9], [1.4, -1.9]], 5, { shade: (u, v) => ((u + v * 0.5 + 40) % 2.6 < 0.9 ? 1 : 2) }),
        poly(k, [[-1.6, 3.4], [1.8, 5.4 * g], [1.8, -3 - form * 0.5], [-1.6, -2.8]], 6, { shade: round }),
        ...(form === 5 ? [circ('gold', 0.2, 0.4, 1.3, 7)] : []),
    ];
}

/** III: what is left of a giant's sword. One arm of its guard is sawn off, its end is a break. */
export function stump(form) {
    const w = (u) => 8.6 - (u / 62) * 2.2;
    const pts = [[0, 8.4], [30, 7.6], [58, 6.3], [61.6, 5], [62.6, 2.6], [60.4, 1.4], [57.4, 1.8], [53.6, -1.2], [49.6, -0.4], [46.4, -4], [42.4, -3], [36, -7.4], [20, -8], [0, -8.4]];
    return [
        ...grip(form, { wide: 5 }),
        poly('m', pts, 5, {
            shade: (u, v) => {
                const s = Math.abs(v);
                // The point of the break is worn blunt, the rest of it is raw and dark.
                if (u > 53 && v > 1.2 + (62 - u) * 0.25) return ground(w(u) - v, u);
                if (u > 36 && v < (u - 36) * 0.42 - 6) return 1;
                if (s > w(u) - 1.9) return v > 0 ? 4 : 3;
                if (s > w(u) - 2.9) return 1;
                // A fuller as broad as another sword.
                return s < 2.3 ? 1 : s < 3.3 ? (v > 0 ? 2 : 4) : v > 0 ? 3 : 2;
            },
        }),
        erase([[31, 9], [34.4, 9], [32.4, 5.9]]), erase([[21, -9], [23.4, -9], [22, -6.6]]), erase([[13, 10], [15.4, 10], [14.6, 7]]),
        // A crack runs down from the break.
        stroke('m', [[46, -3, 1.1], [41, 0.4, 1.1], [35, -0.4, 1.1], [30, 2, 0.8]], 5, 0),
        poly('m', [[-2.4, 4], [-2.4, 11], [-4.4, 13.6], [-1.6, 14.6], [2.6, 11.4], [2.8, -9.4], [-1.8, -9.4], [-2.4, -4]], 7, {
            shade: (u, v) => (v < -8 ? 4 : v > 9 ? 3 : u > 1.2 ? 4 : u > -0.6 ? 3 : 1),
        }),
    ];
}

/** The coulter grown: half the jaw of something large, its tusk the point, its teeth the edge. */
export function coulterBone(form) {
    const { pts, deep } = coulterLine(1), awake = form >= 3;
    const tooth = (u, v, long, w = 2.3) => poly('tooth', [[u - w, v + 2], [u + w, v + 2], [u + w * 0.5 - 1, v - long], [u - w * 0.5 - 1, v - long + 0.7]], 3, { shade: (a) => (a > u + w * 0.2 ? 2 : 4) });
    const eye = (u, v, r) => (awake
        ? [oval('flesh', u, v, r + 1.6, r + 1.6, 7), circ('irisEdge', u, v, r, 8), circ('iris', u, v, r * 0.72, 9), line('hole', [[u - r * 0.5, v - r * 0.5, 1.2], [u + r * 0.5, v + r * 0.5, 1.2]], 9)]
        : [oval('flesh', u, v, r + 1.2, r + 1.2, 7), line('hole', [[u - r, v + r * 0.7, 1.1], [u, v - r * 0.1, 1.1], [u + r, v - r * 0.5, 1.1]], 7)]);
    return [
        line('flesh', [[-15, 0, 2.4], [0, 0, 2.8]], 3),
        ...[-15.6, -12.6, -3, 0.4].map((u, i) => oval('m', u, 0, 1.9, i ? 2.8 : 3.3, 5)),
        line('sinew', [[-11, 0, 4.4], [-5, 0, 4.4]], 5),
        ...[-10.4, -7.8, -5.2].map((u) => stroke('flesh', [[u - 0.7, -2.4, 1], [u + 0.7, 2.4, 1]], 5, 1)),
        // Teeth, larger towards the tusk.
        ...[14, 19.4, 25, 30.8, 36.8, 42.6].map((u, i) => tooth(u, -5.2 + i * 0.35, 4 + (i % 2) * 0.8 + i * 0.25, 2.1 + i * 0.12)),
        poly('m', pts.map(([u, v]) => (v < -9 && u < 11 ? [6.6, -9] : [u, v < -5 && u > 11 && u < 48 ? v + 3.2 : v])), 5, {
            worn: 0.12, shade: (u, v) => { const d = deep(u, v); return u > 38 && d < 3 ? 3 : d < 1.8 ? 3 : d < 3 ? 1 : 2; },
        }),
        line('flesh', [[12, -4.6, 1.8], [24, -4.2, 1.8], [36, -2.6, 1.8], [46, -2.8, 1.4]], 6, { shade: (u) => ((u * 7) % 5 < 2 ? 1 : 2) }),
        line('tooth', curve([49, -2.6], [57.4, -4], [57.8, -12], 5, 1.2), 5, { shade: (u, v) => (u > 56.4 ? 4 : u > 54 ? 3 : v > -5 ? 2 : 3) }),
        circ('hole', 29, 1.8, 1.3, 5), circ('hole', 35, 2.4, 1, 5),
        poly('sinew', [[2.6, 5], [9.4, 5.4], [9.4, -2.4], [2.6, -2.4]], 6, { shade: (u, v) => ((u + v * 0.6 + 40) % 2.6 < 1 ? 1 : 2) }),
        // Its hinge, over the back of the hand.
        oval('m', 11.8, 5.6, 2.8, 2.2, 7),
        ...eye(14.4, -0.6, 2.2),
    ];
}

/** The coulter cut in pieces by the runes in it. More light with every form, as on every arcane weapon. */
export function coulterArcane(form) {
    const { pts, edge, deep } = coulterLine(1), wide = of(form, [7, 5.4, 6, 7, 8]);
    const steel = (u, v) => (v < edge(u) + 2.4 && u > 5 ? 4 : v < edge(u) + 3.4 && u > 10 ? 1 : deep(u, v) < 1.6 ? 4 : deep(u, v) < 2.6 ? 1 : 2);
    const starts = of(form, [[28], [19, 39], [18, 38], [17, 38], [16, 38]]), open = of(form, [0, 0, 0, 2.2, 3.2]);
    // One cut leans forward, the next one back: broken, not sliced.
    const slant = (u, v) => (form === 1 || u + v * 0.5 < 32 ? u + v : u - v * 0.7) ;
    return [
        ...grip(3, { wrap: form === 1 ? 'leather' : 'black' }).map((s) => (s.k === 'm' ? { ...s, k: 'old' } : s)),
        ...beam([-7.2, 2.2], [-7.2, -2.2], 1.6, 6),
        circ('light', -15.2, 0, 1.4, 7, flat(4)),
        ...shatter([poly('old', pts, 4, { shade: steel })], slant, starts.map((a) => [a, a + wide]), {
            gone: (u, v) => open && u > 14 && v < edge(u) + open,
            heart: (u, v) => Math.abs(v + 0.8 + Math.max(0, u - 46) * 0.45) < 2 && u > 12, thick: 3, rim: 1.5,
            // The pieces have slipped off the line, each its own way.
            push: (i) => (form >= 2 ? [i * 0.6, [0, 1.7, -0.4][i]] : [0, 0]),
        }),
        ...(form <= 3 ? runes([13, 15.6, 31, 33.6].slice(0, form + 1), 0.6, 5) : []),
        poly(form === 1 ? 'leather' : 'black', [[1.4, 4.7], [9.4, 5.2], [9.4, -1.9], [1.4, -1.9]], 5, { shade: (u, v) => ((u + v * 0.5 + 40) % 2.6 < 0.9 ? 1 : 2) }),
        poly('old', [[-1.6, 3.4], [1.8, 5.4], [1.8, -3.9], [-1.6, -3]], 6, { shade: round }),
        circ('light', 0.2, 0.4, 1.3, 7, flat(4)),
    ];
}

/** Ready to paint on the large field. */
export const placed = (shapes) => place(shapes, { du: SOCKET, dv: 1 });
/** For a slot: shorter and stouter than it is, or it would be a thin line there. On the common field. */
export const slotted = (shapes, stout = 1.3) => place(shapes, { du: SOCKET / 2 - 0.4, scale: 0.49, across: 0.49 * stout });
