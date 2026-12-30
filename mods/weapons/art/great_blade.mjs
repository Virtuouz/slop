// The ultra greatsword's great blades: slabs longer than their bearer is tall, dragged over the ground.
// The Coulter is drawn in steel, bone and arcane, each in five forms. The Lid and the Stump are
// drafts in steel (#360). Same space as pix.mjs, but on a field of 64 units, 64 pixels wide,
// so that its pixels stay about as large as those of the other weapons.
//
// THE JOINT. Head and handle are parts of their own, drawn around u 0, v 0. The handle ends there,
// JOINT.wide across and JOINT.thick deep, and every head begins with a collar or guard that covers it
// from JOINT.from to past 0. So any of the three heads fits the one handle, in any material.
// On the field the joint is at u SOCKET, v SIDE.
import { circ, curve, line, oval, poly } from './pix.mjs';
import { flat, place, stroke } from './kit.mjs';
import { beam, runes, shatter } from './arcane.mjs';

export const FIELD = 64;
/** Where the blade begins, from the pommel's end of the picture. */
export const SOCKET = 20.4;
export const SIDE = 1;
export const JOINT = { from: -1.6, wide: 4.2, thick: 4 };
/** Along the handle, from the joint: the two hands of a two-handed hold. */
export const HANDS = { upper: -3.6, lower: -11.8 };
/** On the coulter's head: the wrapped bar, for one hand close to the weight. */
export const BAR = { u: 5.4, v: 1.4 };
const of = (form, values) => values[form - 1];
const round = (u, v) => (v > 1 ? 4 : v > -0.9 ? 2 : 1);
const erase = (pts) => poly('erase', pts);
/** Steel that the ground has rubbed bright, with a few scratches along it. d is how deep it lies, s how far along. */
const ground = (d, s) => (d > 1.6 && d < 2.5 && s % 11 < 6 ? 2 : 4);

/** Two hands' width of leather with a ring between them, and a pommel heavy enough to matter. */
function steelHandle(form) {
    const { wide } = JOINT, end = -15.2, half = wide / 2 + 0.3, skin = of(form, ['leather', 'leather', 'black', 'oxblood', 'oxblood']);
    const k = form >= 4 ? 'black' : 'm', ring = form === 5 ? 'gold' : 'm';
    const band = (u, w, c = 'm') => stroke(c, [[u, half, w], [u, -half, w]], 5);
    return [
        line(skin, [[end + 1, 0, wide], [0, 0, wide]], JOINT.thick, flat(2)),
        ...[...Array(6)].map((_, i) => stroke(skin, [[end + 2 + i * 2.3, -half, 1], [end + 3.2 + i * 2.3, half, 1]], 4, 1)),
        band(-7.6, 1.7, ring),
        ...(form === 2 ? [band(-9.8, 1.2)] : []),
        ...(form >= 3 ? [poly(k, [[end - 0.6, 1.6], [end - 1.6 - form * 0.1, 0], [end - 0.6, -1.6]], 4, flat(3))] : []),
        line(k, [[end, 0, wide + 1], [end + 1.6, 0, wide + 0.6]], 6, { shade: round }),
        ...(form >= 3 ? [band(end + 3.2, 1.4)] : []),
    ];
}
/** A spine, wound with sinew where the hands are. More of it breaks through with every form. */
function boneHandle(form) {
    const spur = (u, s, long) => line('m', curve([u, 1.8 * s], [u - 0.6, (2.6 + long * 0.5) * s], [u - long, (2.2 + long) * s], 2, 0.8), 3);
    return [
        line('flesh', [[-15, 0, 2.6], [0, 0, JOINT.wide - 1]], 3),
        ...of(form, [[], [1], [1, -1], [1, -1], [1, -1]]).map((s) => spur(-13, s, form >= 4 ? 2 : 1.7)),
        ...[-15.4, -12.6, -7.6, -0.6].map((u, i) => oval('m', u, 0, 1.9, i ? 2.7 : 3.2, 5)),
        ...[-10.2, -4.2].flatMap((c) => [
            line('sinew', [[c - 1.2, 0, 4.3], [c + 1.6, 0, 4.3]], 5),
            ...[-1.4, 0.8].map((d) => stroke('flesh', [[c + d - 0.6, -2.4, 1], [c + d + 0.6, 2.4, 1]], 5, 1)),
        ]),
        ...(form >= 4 ? [line('vein', [[-9, 1, 1.1], [-4, -0.8, 1.1], [0, 0.6, 1.1]], 6)] : []),
    ];
}
/** What was a handle of steel. The cut goes through it too, and from form III on its pommel has let go. */
function arcaneHandle(form) {
    const { wide } = JOINT, half = wide / 2 + 0.3, end = -15.2, loose = form >= 3, from = loose ? -11.6 : end + 1, skin = form === 1 ? 'leather' : 'black';
    return [
        ...(loose ? beam([end, 0], [from + 1, 0], 2) : []),
        line(skin, [[from, 0, wide], [0, 0, wide]], JOINT.thick, flat(2)),
        ...[...Array(loose ? 5 : 6)].map((_, i) => stroke(skin, [[from + 0.8 + i * 2.3, -half, 1], [from + 2 + i * 2.3, half, 1]], 4, 1)),
        ...beam([-7.6, 2.2], [-7.6, -2.2], of(form, [1.6, 1.8, 2, 2.2, 2.4]), 6),
        line('old', [[end, 0, wide + 0.8], [end + (loose ? 0.4 : 1.6), 0, wide + 0.4]], 6, { shade: round }),
        circ('light', end + 0.2, 0, of(form, [1.2, 1.6, 1.4, 1.6, 1.8]), 7, flat(4)),
    ];
}

/** The lid. Broad, square at the end, a slot in it for the hand that leads. */
function lid() {
    const pts = [[0, 4], [1.6, 7], [50, 8.4], [55, 7.2], [58.4, 4.2], [60.4, 0], [60.4, -8.4], [59.4, -9.4], [3, -7], [0, -4]];
    const edge = (u) => -6.9 - (u / 60) * 2.5, back = (u) => 6.9 + (u / 60) * 1.7;
    return [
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
export function coulterLine(form, blade) {
    const g = of(form, [1, 1.08, 1.1, 1.14, 1.2]), dip = of(form, [0, 0.3, 2.4, 2.8, 3.2]), long = of(form, [0, 0.2, 0.4, 0.6, 0.6]);
    // Both finds keep the worn runner. A share carries its weight at the toe.
    // The tine hollows out behind a single hooked point.
    const share = blade === 'ploughshare', tine = blade === 'tine';
    const toe = share
        ? [[59 + long, -10], [48, -14 * g], [39, -13 * g], [25, -8 * g]]
        : [[59 + long, -12.4 - long], [55, -8.8], [50.6, -6.4]];
    const edge = share ? [[18, -8 * g]]
        : tine ? [[47, -2], [39, -0.8], [28, -1.2], [20, -3.2]]
        : [[44, -5.6 * g], [34, -6.4 * g + dip], [22, -8 * g + dip * 0.3]];
    return {
        g,
        pts: [
            [0, 3], [2, 4.6 * g], [22, 5.6 * g - dip * 0.6], [40, 6.6 * g], [47, 6 * g], [51.8, 1.2 + 1.7 * g], [55.8, -1.2], [58.8, -6.2], ...toe,
            ...edge, [12, -9.4 * g], [3.6 - form * 0.4, -10.6 * g],
            [7.4, -7], [10.6, -4.4], [11.4, -1.6], [0, -1.6],
        ],
        edge: (u) => {
            if (blade && u >= 12) {
                const points = [...toe, ...edge, [12, -9.4 * g]];
                const i = points.findIndex(([x]) => x <= u);
                if (i <= 0) return points[0][1];
                const [x, y] = points[i], [end, height] = points[i - 1];
                return y + (u - x) * (height - y) / (end - x);
            }
            return (u > 50 ? -6.4 - (u - 50) * 0.6 : u > 44 ? -5.6 * g - (u - 44) * 0.12 : u > 34 ? -6.4 * g + dip + ((u - 34) / 10) * (0.8 * g - dip) : u > 22 ? -8 * g + dip * 0.3 + ((u - 22) / 12) * (1.6 * g + dip * 0.7) : -9.8 * g + ((u - 8) / 14) * (1.8 * g + dip * 0.3));
        },
        // How far a point lies inside the back.
        deep: (u, v) => (u < 42 ? (4.9 + (u / 40) * 1.7) * g - v : 0.5 + 22 * g - Math.hypot((u - 37.6) * 1.02, v + 15.6 * g)),
    };
}

/**
 * The coulter, named for the knife that a plough drags ahead of its share. It is dragged on its
 * back, edge up. The heel of the edge reaches back over the hand that holds it at the blade.
 */
function coulterSteel(form, blade) {
    const { g, pts, edge, deep } = coulterLine(form, blade), k = form >= 4 ? 'black' : 'm', rivet = form === 5 ? 'gold' : 'm';
    const bar = of(form, ['leather', 'leather', 'black', 'oxblood', 'oxblood']);
    // Teeth lean back to the hand, so that they slide when it is dragged and bite when it is thrust.
    const teeth = of(form, [[], [], [17, 24], [16, 23], [15, 21.6, 28.2]]);
    return [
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
        ...(form === 5 && !blade ? [poly('m', [[42, -5.4 * g], [50, -5.4], [51, -13.6]], 3, flat(4))] : []),
        ...(form === 1 ? [erase([[27.6, -9], [30.6, -9], [28.8, -5.8]])] : []),
        ...(form >= 4 ? [18, 27].slice(0, form - 3).map((u) => poly('erase', [[u - 2.4, 1.2], [u + 3.6, 1.4], [u + 1.8, -2], [u - 4.2, -2.2]])) : []),
        // The bar over the hand's notch.
        poly(bar, [[1.4, 4.7 * g], [9.4, 5.2 * g], [9.4, -1.9], [1.4, -1.9]], 5, { shade: (u, v) => ((u + v * 0.5 + 40) % 2.6 < 0.9 ? 1 : 2) }),
        poly(k, [[JOINT.from, 3.4], [1.8, 5.4 * g], [1.8, -3 - form * 0.5], [JOINT.from, -2.8]], 6, { shade: round }),
        ...(form === 5 ? [circ('gold', 0.2, 0.4, 1.3, 7)] : []),
    ];
}

/** The stump: what is left of a giant's sword. One arm of its guard is sawn off, its end is a break. */
function stump() {
    const w = (u) => 8.6 - (u / 62) * 2.2;
    const pts = [[0, 8.4], [30, 7.6], [58, 6.3], [61.6, 5], [62.6, 2.6], [60.4, 1.4], [57.4, 1.8], [53.6, -1.2], [49.6, -0.4], [46.4, -4], [42.4, -3], [36, -7.4], [20, -8], [0, -8.4]];
    return [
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

/** An eye that opens with form III. Its slit stands upright on the screen. */
const eye = (u, v, r, open) => (open
    ? [oval('flesh', u, v, r + 1.6, r + 1.6, 7), circ('irisEdge', u, v, r, 8), circ('iris', u, v, r * 0.72, 9, { small: 3 }), line('hole', [[u - r * 0.5, v - r * 0.5, 1.2], [u + r * 0.5, v + r * 0.5, 1.2]], 9)]
    : [oval('flesh', u, v, r + 1.2, r + 1.2, 7), line('hole', [[u - r, v + r * 0.7, 1.1], [u, v - r * 0.1, 1.1], [u + r, v - r * 0.5, 1.1]], 7)]);

/**
 * The coulter grown: half the jaw of something large, its tusk the point, its teeth the edge. It wakes
 * as all bone does: II thorns, III the eye, IV veins, V a second eye, a crown and feelers.
 */
function coulterBone(form, blade) {
    const { pts, deep } = coulterLine(1, blade), long = of(form, [0, 0.6, 1.2, 1.8, 2.4]);
    const tooth = (u, v, far, w) => poly('tooth', [[u - w, v + 2], [u + w, v + 2], [u + w * 0.5 - 1, v - far], [u - w * 0.5 - 1, v - far + 0.7]], 3, { shade: (a) => (a > u + w * 0.2 ? 2 : 4) });
    // Level on the screen and towards the hand, so that they slide when it is dragged.
    const thorn = (u, v, far, fat = form === 2 ? 1.7 : 1.1) => poly('tooth', [[u - 1.4 * fat, v - 1.6 * fat], [u + 2.4 * fat, v - 0.6], [u - far * 0.7 + 0.8 * fat, v + far * 0.7 + 0.8 * fat], [u - far * 0.7 - 0.6 * fat, v + far * 0.7 - 0.6 * fat]], 3, { small: 2 });
    return [
        // Feelers trail beside the hand.
        ...(form === 5 ? [
            line('flesh', curve([10, 6], [2, 14], [-5, 9.4], 3, 1), 3), line('flesh', curve([9, -3], [1, -12], [-6, -7], 2.8, 1), 3),
        ] : []),
        ...of(form, [[], [18, 27], [17, 24, 31], [17, 24, 31], [16.4, 21.6, 27, 32.4]]).map((u, i) => thorn(u, 5.2 + u * 0.03, of(form, [0, 7.6, 5.6, 7.8, 8.6]) + (i % 2) * 0.9 - Math.max(0, u - 23) * 0.32)),
        ...(blade === 'tine' ? [14, 19.4] : [14, 19.4, 25, 30.8, 36.8, 42.6]).map((u, i) => tooth(u, -5.2 + i * 0.35, 4 + long + (i % 2) * 0.8 + i * 0.25, 2.1 + i * 0.12)),
        poly('m', pts.map(([u, v]) => (v < -9 && u < 11 ? [6.6, -9] : [u, v < -5 && u > 11 && u < 48 ? v + (blade ? 0 : 3.2) : v])), 5, {
            worn: 0.12, shade: (u, v) => { const d = deep(u, v); return u > 38 && d < 3 ? 3 : d < 1.8 ? 3 : d < 3 ? 1 : 2; },
        }),
        line('flesh', blade === 'tine' ? [[12, -4, 1.8], [22, 0, 1.8], [36, 1, 1.6], [49, -1.8, 1.4]] : [[12, -4.6, 1.8], [24, -4.2, 1.8], [36, -2.6, 1.8], [46, -2.8, 1.4]], 6, { shade: (u) => ((u * 7) % 5 < 2 ? 1 : 2) }),
        line('tooth', curve([49, -2.6], [57.4, -4], [57.8, -12], 5, 1.2), 5, { shade: (u, v) => (u > 56.4 ? 4 : u > 54 ? 3 : v > -5 ? 2 : 3) }),
        circ('hole', 29, 1.8, 1.3, 5), circ('hole', 35, 2.4, 1, 5),
        ...(form >= 4 ? [line('vein', curve([16, 0.6], [26, 4.6], [34, 0], 1.7, 1.4), 6), line('vein', curve([34, 0], [41, -2.6], form === 5 ? [50, 2] : [44, 1], 1.4, 1), 6)] : []),
        // The bar, and the joint: the socket of the jaw closes over the end of the spine.
        poly('sinew', [[2.6, 5], [9.4, 5.4], [9.4, -2.4], [2.6, -2.4]], 6, { shade: (u, v) => ((u + v * 0.6 + 40) % 2.6 < 1 ? 1 : 2) }),
        line('m', [[JOINT.from + 0.6, 0, 6], [1.6, 0.8, 7]], 6, { shade: (u, v) => (v > 2.2 ? 3 : v > -1 ? 2 : 1) }),
        // Its hinge, over the back of the hand.
        oval('m', 11.8, 5.6, 2.8, 2.2, 7),
        ...eye(14.4, -0.6, of(form, [1.9, 2, 2.9, 3, 3.2]), form >= 3),
        ...(form === 5 ? eye(38.6, 1.6, 1.9, true) : []),
    ];
}

/**
 * The coulter cut in pieces by the runes in it, the pieces held by light. I one cut, II two, III the
 * pieces have moved, IV the edge is light, V light is the blade, its back a shell and splinters about.
 */
function coulterArcane(form, blade) {
    const { pts, edge, deep } = coulterLine(1, blade), wide = of(form, [8, 5, 8, 7.4, 8]);
    const steel = (u, v) => (v < edge(u) + 2.4 && u > 5 ? 4 : v < edge(u) + 3.4 && u > 10 ? 1 : deep(u, v) < 1.6 ? 4 : deep(u, v) < 2.6 ? 1 : 2);
    const starts = of(form, [[28], [19, 38], [18, 38], [17, 38], [16, 38]]), open = of(form, [0, 0, 0, 4, 8.6]);
    // One cut leans forward, the next one back: broken, not sliced.
    const slant = (u, v) => (form === 1 || u + v * 0.5 < 32 ? u + v : u - v * 0.7);
    // The white runs down the middle, or along the edge once that is light.
    const white = (u, v) => (open ? v > edge(u) + 1.4 && v < edge(u) + of(form, [0, 0, 0, 3.4, 6]) && u > 9 && u < 56 : Math.abs(v + 0.8 + Math.max(0, u - 46) * 0.45) < 2 && u > 12);
    const splinter = (u, v, long, turn) => {
        const x = Math.cos((turn * Math.PI) / 180), y = Math.sin((turn * Math.PI) / 180);
        return poly('light', [[u, v], [u + x * long * 0.4 - y * 1.7, v + y * long * 0.4 + x * 1.7], [u + x * long, v + y * long], [u + x * long * 0.4 + y * 1.7, v + y * long * 0.4 - x * 1.7]], 3, flat(3));
    };
    return [
        ...shatter([poly('old', pts, 4, { shade: steel })], slant, starts.map((a) => [a, a + wide]), {
            gone: (u, v) => open && u > 12 && v < edge(u) + (blade === 'tine' ? open * 0.45 : open), heart: white, thick: 3, rim: open ? 0.7 : 1.5,
            // The pieces have slipped off the line, but not so far that one drags before the bend.
            push: (i) => (form >= 3 ? [i * 0.6, (form === 3 ? [0, 2, -0.8] : [0, 0.9, 0])[i]] : [0, 0]),
        }),
        ...(form <= 3 ? runes([13, 15.6, 31, 33.6].slice(0, form + 1), 0.6, 5) : []),
        ...(form === 5 ? [splinter(9, 8.6, 7.4, 6), splinter(22, 9.2, 6.4, 2), splinter(26, -11.4, 7.4, 6), splinter(39, -10.6, 6.6, -8)] : []),
        poly(form === 1 ? 'leather' : 'black', [[1.4, 4.7], [9.4, 5.2], [9.4, -1.9], [1.4, -1.9]], 5, { shade: (u, v) => ((u + v * 0.5 + 40) % 2.6 < 0.9 ? 1 : 2) }),
        ...(form >= 3 ? [stroke('light', [[5.2, 4.6, 1.3], [5.2, -1.8, 1.3]], 6, 3)] : []),
        poly('old', [[JOINT.from, 3.4], [1.8, 5.4], [1.8, -3.9], [JOINT.from, -3]], 6, { shade: round }),
        circ('light', 0.2, 0.4, of(form, [1.2, 1.3, 1.5, 1.8, 2.2]), 7, flat(4)),
    ];
}

/** By part and family of material, each a function of the form, I to V. */
// Keep the worn faces close in tone, especially across the thin tine.
const worn = (draw, blade) => (form) => {
    const shapes = draw(form, blade);
    if (!blade) return shapes;
    const tones = blade === 'tine' ? [1, 2, 2, 2, 3] : [1, 1, 2, 3, 3];
    return shapes.map((shape) => ({ ...shape, tones }));
};
const plough = (blade) => ({
    metal: worn(coulterSteel, blade),
    bone: worn(coulterBone, blade),
    arcane: worn(coulterArcane, blade),
});
export const head = {
    coulter: plough(), ploughshare: plough('ploughshare'), tine: plough('tine'),
    lid: { metal: lid }, stump: { metal: stump },
};
export const handle = { metal: steelHandle, bone: boneHandle, arcane: arcaneHandle };

/** Ready to paint on the large field. */
export const placed = (shapes) => place(shapes, { du: SOCKET, dv: SIDE });
/** For a slot: shorter and stouter than it is, or it would be a thin line there. On the common field. */
export const slotted = (shapes, stout = 1.3) => place(shapes, { du: SOCKET / 2 - 0.4, scale: 0.49, across: 0.49 * stout });
