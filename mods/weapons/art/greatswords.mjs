// Greatsword drafts (#865): three blades for the kind between the sword and the ultra greatsword.
// Nothing here is in the game. greatsword_sheet.mjs draws them for review.
//
// The greatsword is the heavy blade that moves: every swing carries a dash step, and with
// Featherweight two are held as a pair. So each draft has to look heavy and quick at once.
//
// Same space as pix.mjs, on a field of its own: 48 units, 48 pixels wide, between the sword's 32 and
// the great blades' 64. Held at HELD_SIZE a pixel is 0.0301 blocks (sword 0.0266, ultra 0.0357), the
// plain steel one is about 1.5 blocks from the leading hand to the point and 1.87 from pommel to point.
//
// THE JOINT. As on the great blades: handle and head are drawn around u 0, v 0. The handle ends
// there, JOINT.wide across, and every head begins with a guard or shoulder that covers it from
// JOINT.from on. On the field the joint is at u SOCKET, v 0.
import { circ, curve, line, oval, poly } from './pix.mjs';
import { flat, place, stroke } from './kit.mjs';
import { beam, runes, shatter } from './arcane.mjs';

export const FIELD = 48;
export const SOCKET = 17.5;
export const HELD_SIZE = 1.7;
export const JOINT = { from: -1.4, wide: 3.2 };
/** Along the handle, from the joint: the leading hand, and the other when both hold it. */
export const HANDS = { upper: -3.4, lower: -9.8 };
/** The length of every head, from the joint to the point. */
export const LONG = 47;

const round = (u, v) => (v > 0.9 ? 4 : v > -0.7 ? 2 : 1);
const both = (f) => [1, -1].flatMap(f);
const wraps = (k, from, n, half, step = 2.4, d = 3) => [...Array(n)].map((_, i) => stroke(k, [[from + i * step, -half, 1], [from + 1.1 + i * step, half, 1]], d, 1));
/** Cuts level on the screen, as on every arcane blade. */
const level = (u, v) => u + v;

// ---- The handle, a hand and a half long: one hand for a pair, two for one alone.

function steelHandle() {
    const end = -13.6, w = JOINT.wide, half = w / 2 + 0.3;
    return [
        line('leather', [[end + 1, 0, w], [0, 0, w]], 3, flat(2)),
        ...wraps('leather', end + 2, 5, half),
        stroke('m', [[-6.6, half, 1.5], [-6.6, -half, 1.5]], 4),
        line('m', [[end - 0.5, 0, w + 1.5], [end + 1.2, 0, w + 0.9]], 5, { shade: round }),
    ];
}
/** A spine wound with sinew, as on every weapon of bone. */
function boneHandle() {
    return [
        line('flesh', [[-13.4, 0, 2.2], [0, 0, 2.6]], 3),
        ...[-13.6, -10.2, -6.6, -0.6].map((u, i) => oval('m', u, 0, 1.5, i ? 2.1 : 2.5, 4)),
        ...[-8.4, -3.6].flatMap((c) => [
            line('sinew', [[c - 1, 0, 3.4], [c + 1.2, 0, 3.4]], 4),
            stroke('flesh', [[c - 0.4, -1.9, 1], [c + 0.6, 1.9, 1]], 4, 1),
        ]),
    ];
}
function arcaneHandle() {
    const end = -13.6, w = JOINT.wide, half = w / 2 + 0.3;
    return [
        line('leather', [[end + 1, 0, w], [0, 0, w]], 3, flat(2)),
        ...wraps('leather', end + 2, 5, half),
        ...beam([-6.6, 1.9], [-6.6, -1.9], 1.5, 4),
        line('old', [[end - 0.5, 0, w + 1.3], [end + 1.2, 0, w + 0.8]], 5, { shade: round }),
        circ('light', end + 0.2, 0, 1.1, 6, flat(4)),
    ];
}

// ---- A. The swept blade: one edge, bent like a wing, broadest at the hand and drawn out to a long
// point. Its weight lies by the guard, so the point is quick. A choil in the heel of the edge takes
// the first finger; a tail on the guard runs back over the hand.

const A = {
    // The back, from the joint to the point: it sinks towards the edge and rises again.
    t: (u) => (-44 + Math.sqrt(1936 + 12 * Math.max(0, u))) / 6,
    back: (u) => { const t = Math.min(1, A.t(u)), s = 1 - t; return s * s * 2.4 - 2 * s * t * 6 + t * t * 2; },
    wide: (u) => 8.6 * Math.max(0, 1 - A.t(u)) ** 0.55,
    edge: (u) => A.back(u) - A.wide(u),
};
function sweptLine() {
    const at = [...Array(25)].map((_, i) => (i / 24) * LONG);
    return [...at.map((u) => [u, A.back(u)]), ...at.slice(0, -1).reverse().map((u) => [u, A.edge(u)])];
}
const sweptShade = (u, v) => {
    const d = A.back(u) - v, e = v - A.edge(u);
    if (e < 1.7) return 4;
    if (e < 2.6 && u < 36) return 1;
    return d < 1.2 ? 3 : 2;
};
const choil = () => circ('erase', 2.9, -6.3, 2.1);
function sweptSteel() {
    return [
        poly('m', sweptLine(), 2, { shade: sweptShade }),
        choil(),
        // The guard: a short bar, and a tail that trails back along the grip.
        line('m', [[0.2, 3.4, 2.4], [0.2, -3.6, 2.4]], 4),
        line('m', curve([0.2, 3], [-0.6, 6.4], [-5.4, 6.2], 2.2, 1.1), 4, { shade: (u, v) => (v > 5.6 ? 4 : 2) }),
        poly('m', [[JOINT.from, 2.1], [1.8, 2.4], [1.8, -2.4], [JOINT.from, -2.1]], 5, { shade: round }),
    ];
}
/** A sabre tooth: the long fang of something large, its root bound to the spine. */
function sweptBone() {
    return [
        poly('m', sweptLine(), 3, { worn: 0.1, shade: (u, v) => { const d = A.back(u) - v; return d < 1.3 ? 3 : d < 2.3 && u < 30 ? 1 : 2; } }),
        // The enamel of the edge, bright all the way to the point.
        poly('tooth', [...[...Array(21)].map((_, i) => [6 + i * 2.05, A.edge(6 + i * 2.05)]), ...[...Array(21)].map((_, i) => [47 - i * 2.05, A.edge(47 - i * 2.05) + 1.9])], 3, flat(4)),
        choil(),
        line('flesh', [[10, A.back(10) - 2.6, 1.3], [20, A.back(20) - 2.6, 1.3], [29, A.back(29) - 2.2, 1]], 4, { shade: (u) => ((u * 7) % 5 < 2 ? 1 : 2) }),
        line('sinew', [[0.6, 3.6, 2.6], [0.6, -3.8, 2.6]], 5, { shade: (u, v) => ((v + 9) % 2.2 < 0.8 ? 1 : 2) }),
        line('m', curve([0.2, 3], [-0.6, 6.4], [-5, 6.4], 2.4, 1), 4),
        oval('m', 0.2, 0, 1.8, 2.6, 5),
        // A closed eye in the root.
        oval('flesh', 6.4, 0.2, 1.8, 1.5, 4), line('hole', [[5.2, 0.6, 1], [6.4, -0.1, 1], [7.6, -0.3, 1]], 4),
    ];
}
function sweptArcane() {
    const body = [poly('old', sweptLine(), 2, { shade: sweptShade })];
    return [
        ...shatter(body, level, [[12, 18.5], [28.5, 34.5]], {
            heart: (u, v) => Math.abs(v - A.back(u) + A.wide(u) * 0.5) < 1.2 && u > 4 && u < 43,
            push: (i) => [i * 0.5, [0, 0.9, -0.3][i]], rim: 1.2,
        }),
        choil(),
        ...runes([5.4, 8, 22, 24.6], -1.6, 3),
        line('old', [[0.2, 3.4, 2.4], [0.2, -3.6, 2.4]], 4),
        line('old', curve([0.2, 3], [-0.6, 6.4], [-5.4, 6.2], 2.2, 1.1), 4, { shade: (u, v) => (v > 5.6 ? 4 : 2) }),
        circ('light', 0.2, 0, 1.2, 5, flat(4)),
    ];
}

// ---- B. The frame: two rails that meet in a spear point, with windows between them. The outline
// of a slab at half its weight. The tang runs on into the first window as a second grip, inside
// the blade, where the rails guard the hand.

const RAIL = { at: 5.1, wide: 2.5, bridge: [21, 23.8], point: 35.5 };
const frameShade = (u, v) => (Math.abs(v) > RAIL.at + 0.45 ? 4 : v > 0 ? 3 : 2);
function frameBody(k) {
    const out = RAIL.at + RAIL.wide / 2, [b0, b1] = RAIL.bridge, p = RAIL.point;
    return [
        ...both((s) => [line(k, [[2.6, s * RAIL.at, RAIL.wide], [p + 1, s * RAIL.at, RAIL.wide]], 2, { shade: frameShade })]),
        poly(k, [[b0, out - 0.6], [b1, out - 0.6], [b1, -out + 0.6], [b0, -out + 0.6]], 3, { shade: (u, v) => (u < b0 + 0.9 ? 4 : v > 0 ? 3 : 2) }),
        // The point, swallow-tailed towards the window.
        poly(k, [[p - 1, out], [p + 3.4, out + 0.5], [LONG, 0], [p + 3.4, -out - 0.5], [p - 1, -out], [p + 2.6, 0]], 2, {
            shade: (u, v) => (Math.abs(v) > (LONG - u) * 0.56 - 0.2 ? 4 : Math.abs(v) < 0.7 ? 1 : v > 0 ? 3 : 2),
        }),
        // The shoulders the rails spring from.
        poly(k, [[JOINT.from, 2], [0.4, out + 0.9], [3.4, out + 0.3], [4.4, 0], [3.4, -out - 0.3], [0.4, -out - 0.9], [JOINT.from, -2]], 4, { shade: (u, v) => (v > 3.4 ? 4 : u > 2.6 ? 1 : v > -3.4 ? 2 : 3) }),
    ];
}
function frameSteel() {
    return [
        ...frameBody('m'),
        line('leather', [[3, 0, 2.6], [13.4, 0, 2.6]], 3, flat(2)),
        ...wraps('leather', 4.6, 4, 1.6, 2.3),
        circ('m', 14.2, 0, 1.7, 4, flat(4)),
    ];
}
/** The two bones of a forearm, grown together at the wrist into one talon. */
function frameBone() {
    const p = RAIL.point, [b0, b1] = RAIL.bridge;
    return [
        ...both((s) => [
            line('m', [[2, s * 4.6, 3.2], [8, s * 5.3, 2.3], [30, s * 5.2, 2.3], [p + 2, s * 4.4, 3]], 3, { worn: 0.1, shade: (u, v) => (v * s > 5.4 ? 3 : v > 0 ? 2 : 1) }),
            oval('m', 2.4, s * 4.8, 2.3, 2.3, 4),
        ]),
        poly('tooth', [[p, 5.6], [p + 3.4, 6.2], [LONG, 0], [p + 3.4, -6.2], [p, -5.6], [p + 3, 0]], 3, { shade: (u, v) => (Math.abs(v) > (LONG - u) * 0.56 - 0.4 ? 4 : v > 0 ? 3 : 2) }),
        // Bound where a smith would have welded a bridge.
        poly('sinew', [[b0, 6.6], [b1, 6.6], [b1, -6.6], [b0, -6.6]], 4, { shade: (u, v) => ((v + 9) % 2.4 < 0.9 ? 1 : 2) }),
        line('sinew', [[1.6, 0, 2.6], [13.2, 0, 2.4]], 3, { shade: (u) => ((u + 9) % 2.3 < 0.8 ? 1 : 2) }),
        circ('m', 14, 0, 1.8, 4),
        oval('m', 0.2, 0, 1.9, 3, 5),
    ];
}
function frameArcane() {
    return [
        ...shatter(frameBody('old'), level, [[14.5, 19], [29, 33.5]], {
            heart: (u, v) => Math.abs(Math.abs(v) - RAIL.at) < 0.6 && u > 5 && u < 38, rim: 0.8,
            push: (i) => [i * 0.5, 0],
        }),
        // The second grip is a bar of light.
        ...beam([3.6, 0], [13.6, 0], 2, 3),
        circ('old', 14.4, 0, 1.6, 4, flat(3)),
        circ('light', 0.6, 0, 1.3, 5, flat(4)),
    ];
}

// ---- C. The necked blade: a long wrapped neck between a guard and a broad chopping head that
// carries all the weight at the far end. The beard of the head hangs back over the hand that takes
// the neck. Short of grip it is a sword, long of grip nearly a polearm.

const HEAD = [[14, 1.6], [17, 3], [40, 3.7], [LONG, -1], [44.2, -5.2], [40, -8.6], [31, -9.6], [22, -8.4], [13.2, -10.6], [16.6, -4.6], [17.6, -1.6], [14, -1.6]];
const belly = (u) => {
    const pts = HEAD.slice(3, 9);
    const i = pts.findIndex(([x]) => x <= u);
    if (i <= 0) return pts[0][1];
    const [x, y] = pts[i], [x1, y1] = pts[i - 1];
    return y + ((u - x) * (y1 - y)) / (x1 - x);
};
const headShade = (u, v) => {
    const e = v - belly(u);
    if (u > 40 && v > 3.4 - (u - 40) * 0.63 - 1.3) return 3;
    if (e < 2.1 && u > 17.5) return 4;
    if (e < 3.1 && u > 19) return 1;
    return v > 2.2 ? 3 : v > 1 ? 1 : 2;
};
const cross = (k) => [
    line(k, [[0.6, 4.6, 2.5], [0, 0, 2.6], [0.2, -4.6, 2.5]], 4),
    circ(k, 0.7, 4.7, 1.5, 5), circ(k, 0.3, -4.7, 1.5, 5),
    poly(k, [[JOINT.from, 2.1], [1.8, 2.2], [1.8, -2.2], [JOINT.from, -2.1]], 5, { shade: round }),
];
function neckedSteel() {
    return [
        line('leather', [[1.6, 0, 2.8], [14.6, 0, 2.8]], 3, flat(2)),
        ...wraps('leather', 2.8, 5, 1.7, 2.4),
        poly('m', HEAD, 3, { shade: headShade }),
        line('m', [[14.6, 2.3, 1.6], [14.6, -2.3, 1.6]], 5, flat(4)),
        ...cross('m'),
    ];
}
/** A shoulder blade on its long bone. */
function neckedBone() {
    return [
        line('m', [[0.6, 0, 3.6], [3.4, 0, 2.4], [12.6, 0, 2.4], [16, 0, 3.8]], 4, { shade: round }),
        ...[5.4, 10].flatMap((c) => [line('sinew', [[c - 1, 0, 3.3], [c + 1.3, 0, 3.3]], 5), stroke('flesh', [[c - 0.3, -1.8, 1], [c + 0.7, 1.8, 1]], 5, 1)]),
        poly('m', HEAD, 3, { worn: 0.1, shade: (u, v) => { const e = v - belly(u); return e < 1.9 && u > 17.5 ? 4 : v > 2.3 ? 3 : v > 0.9 && u < 40 ? 1 : 2; } }),
        // The ridge of the shoulder blade, and where it has worn through.
        line('flesh', [[19, -1, 1.3], [30, -3.2, 1.3], [39, -3, 1]], 4, { shade: (u) => ((u * 7) % 5 < 2 ? 1 : 2) }),
        circ('hole', 26, -5.6, 1.1, 3), circ('hole', 33, 0.4, 0.9, 3),
        ...both((s) => [circ('m', 0.4, s * 2.6, 2.1, 5)]),
    ];
}
function neckedArcane() {
    const body = [poly('old', HEAD, 3, { shade: headShade })];
    return [
        line('leather', [[1.6, 0, 2.8], [6.4, 0, 2.8]], 3, flat(2)),
        ...beam([6.4, 0], [10.4, 0], 2, 3),
        line('leather', [[10.4, 0, 2.8], [14.6, 0, 2.8]], 3, flat(2)),
        ...shatter(body, level, [[23, 27.5], [35.5, 39.5]], {
            heart: (u, v) => Math.abs(v + 2.8) < 0.9 && u > 18 && u < 42, rim: 1.3,
            push: (i) => [i * 0.6, [0, -0.8, 0.4][i]],
        }),
        ...runes([19, 21.4, 30.4, 32.8], 1.4, 4),
        line('old', [[14.6, 2.3, 1.6], [14.6, -2.3, 1.6]], 5, flat(4)),
        ...cross('old'),
        circ('light', 0.2, 0, 1.2, 6, flat(4)),
    ];
}

export const handle = { metal: steelHandle, bone: boneHandle, arcane: arcaneHandle };
/** The drafts by letter: three neutral words each, and the head by family of material. */
export const drafts = {
    A: { words: 'Swept single edge', head: { metal: sweptSteel, bone: sweptBone, arcane: sweptArcane } },
    B: { words: 'Hollow twin rail', head: { metal: frameSteel, bone: frameBone, arcane: frameArcane } },
    C: { words: 'Necked chopping head', head: { metal: neckedSteel, bone: neckedBone, arcane: neckedArcane } },
};

/** Ready to paint on the field. */
export const placed = (shapes) => place(shapes, { du: SOCKET });
/** Handle and head together, of one family or of two. */
export const whole = (id, blade = 'metal', haft = blade) => placed([...handle[haft](), ...drafts[id].head[blade]()]);
/** For a slot: shorter and stouter than it is, on the common field of 32 units. */
export const slotted = (shapes, stout = 1.25) => place(shapes, { du: SOCKET * 0.66, scale: 0.66, across: 0.66 * stout });
/** Where the leading hand is, in pixels of the picture. */
export const grip = () => { const u = SOCKET + HANDS.upper; return [u * Math.SQRT1_2, FIELD - u * Math.SQRT1_2]; };
