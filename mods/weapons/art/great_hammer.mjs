// Drafts for the large hammer (#864): three heads, each in steel, bone and arcane, and one haft in
// each of the three. Nothing here is in the game. great_hammer_sheet.mjs writes the drafts' files
// and the sheet to choose from.
//
// THE SIZE. 2.5 blocks from butt to crown, 1.75 blocks from face to face, at 16 pixels a block as
// the pose study draws it (mods/combat/art/test/head_study.py): 40 by 28 pixels, the head the last
// 12 of the 40. Same space as pix.mjs on the field of 64 that great_blade.mjs uses, so a unit is a
// pixel.
//
// THE JOINT. Head and haft are parts of their own, drawn around u 0, v 0, where the haft ends,
// JOINT.wide across. Every head begins with langets or a socket from JOINT.from to past 0, so any
// head fits any haft. The front face is at -v, the back face at +v.
import { circ, curve, line, oval, poly } from './pix.mjs';
import { flat, place, stroke } from './kit.mjs';
import { beam, runes, shatter } from './arcane.mjs';

export const FIELD = 64;
/** Where the head begins on the field, from its lower left corner. */
export const SOCKET = 32;
export const LENGTH = 40, ACROSS = 28, HEAD = 12;
export const JOINT = { from: -4, wide: 3, thick: 3 };
/** Along the haft from the joint: where the rear hand rests, and how far the lead hand slides. */
export const HANDS = { rear: -18, lead: [-4, -22] };

const both = (f) => [1, -1].flatMap(f);
const rect = (u0, u1, v0, v1) => [[u0, v0], [u1, v0], [u1, v1], [u0, v1]];
const round = (u, v) => (v > 0.9 ? 4 : v > -0.8 ? 2 : 1);
/** Light on a block that stands on the haft: bright under the crown, dark above the hands. */
const lit = (u) => (u > 10 ? 4 : u > 7.2 ? 3 : u > 2.6 ? 2 : 1);

/** Two straps of steel down the haft, riveted. */
const langets = (k) => [
    line(k, [[JOINT.from + 1, 0, 4.6], [1.4, 0, 5]], 5, { shade: round }),
    circ(k, -2, 0, 0.8, 6, flat(4)),
];

// A. A block as from a pier: lips at both faces, stepped in like corbels, two riveted bands, a
// sunk panel between them and a keystone over the eye.
function block(k = 'm') {
    return [
        ...langets(k),
        poly(k, rect(1, 11, -12, 12), 6, { worn: 0.1, shade: lit }),
        poly(k, rect(2.6, 9.2, -3.4, 3.4), 4, flat(1)),
        stroke(k, [[4.6, -2.4, 0.9], [4.6, 2.4, 0.9]], 4, 0),
        stroke(k, [[7.2, -2.4, 0.9], [7.2, 2.4, 0.9]], 4, 0),
        ...both((s) => [
            poly(k, rect(0.4, 11.6, 4.2 * s, 6.8 * s), 7, { shade: (u) => (u > 10.2 ? 3 : 1) }),
            circ(k, 3, 5.5 * s, 0.9, 7, flat(4)), circ(k, 8.8, 5.5 * s, 0.9, 7, flat(4)),
            poly(k, rect(0.5, 11.5, 9.6 * s, 12 * s), 7, { shade: (u) => (u > 9.8 ? 3 : u > 2 ? 2 : 1) }),
            poly(k, rect(0, 12, 11.6 * s, 14 * s), 7, { shade: (u, v) => (Math.abs(v) > 13 ? (s > 0 ? 4 : 3) : u > 10 ? 4 : u > 2 ? 3 : 1) }),
        ]),
        poly(k, [[9.2, -2], [12, -3], [12, 3], [9.2, 2]], 7, { shade: (u, v) => (v > 1 ? 4 : v > -1.2 ? 3 : 2) }),
    ];
}
const chip = () => [poly('erase', [[12.4, -14.4], [10, -14.4], [12.4, -12]]), poly('erase', [[-0.4, 14.4], [1.6, 14.4], [-0.4, 12.6]])];

/** The upper line of the spike, by how far back. */
const BEAK = [[2.6, 10.8], [6, 10.8], [14, 5.8]];
const outer = (v) => {
    const i = Math.max(1, BEAK.findIndex(([x]) => x >= v)), [v0, u0] = BEAK.at(i - 1), [v1, u1] = BEAK.at(i);
    return u0 + ((v - v0) / (v1 - v0)) * (u1 - u0);
};
const ridge = (u, v) => { const d = outer(v) - u; return d < 1.7 ? 4 : d < 3.4 ? 3 : 2; };
const SPIKE = [...BEAK.map(([v, u]) => [u, v]), [4.4, 14], [2.8, 7], [2.4, 2.6]];
const beak = (k, d) => [
    poly(k, SPIKE, d, { shade: ridge }),
    poly(k, [[10.8, 2.6], [10.8, 6.4], [9, 9.2], [3.1, 9.2], [2.8, 7], [2.4, 2.6]], d + 2, { shade: ridge }),
    stroke(k, [[3.4, 9.2, 1], [8.8, 9.2, 1]], d + 2, 1),
];
// B. One blunt face on a drum in front, and behind it a spike as long as the drum, drooping a little.
function beaked(k = 'm', horn = beak(k, 4)) {
    return [
        ...langets(k),
        poly(k, rect(2.4, 9.8, -4.4, 3), 6, { shade: (u) => (u > 8 ? 3 : u > 4 ? 2 : 1) }),
        ...horn,
        poly(k, [[0.4, -3.8], [11.6, -3.8], [12, -5.4], [12, -14], [0, -14], [0, -5.4]], 7, { worn: 0.1, shade: lit }),
        poly(k, rect(0.2, 11.8, -7.6, -5.2), 7, { shade: (u) => (u > 10.2 ? 3 : 1) }),
        circ(k, 3, -6.4, 0.9, 7, flat(4)), circ(k, 8.8, -6.4, 0.9, 7, flat(4)),
        stroke(k, [[0.8, -10.9, 1], [11.2, -10.9, 1]], 6, 0),
        poly(k, rect(0, 12, -14, -11.8), 7, { shade: (u, v) => (v < -13 ? 3 : u > 9.8 ? 4 : u > 2.4 ? 3 : 1) }),
        poly(k, [[9.8, -2.4], [11.2, -1.6], [11.2, 1.6], [9.8, 2.4]], 6, flat(3)),
    ];
}

/** How high the cage stands between its drums. */
const CAGE = [2.6, 9.4];
const relics = () => [
    // Finger bones in a strip of linen, and a stub of candle that still burns.
    line('tooth', [[4.6, 2.6, 1.5], [5, 8.8, 1.5]], 2, flat(4)), line('tooth', [[6.8, 2.6, 1.5], [6.6, 8.6, 1.5]], 2, flat(3)),
    line('linen', [[4.2, 4.4, 1.8], [7.4, 4.4, 1.8]], 3, flat(2)),
    line('tallow', [[4.4, -4.2, 2.4], [6, -4.2, 2.4]], 3, { shade: (u, v) => (v > -4.2 ? 4 : 2) }),
    circ('flame', 7.2, -4.2, 1.1, 2), circ('flameCore', 6.9, -4.2, 0.5, 2),
    line('tooth', [[5.6, -6.6, 1.5], [5.8, -9, 1.5]], 2, flat(3)),
];
const seal = (k = 'wax') => [
    line('linen', [[2.4, -6.4, 1.7], [-1.6, -7.2, 1.7]], 2, flat(3)),
    circ(k, -3.2, -7.4, 2.1, 3, k === 'wax' ? { shade: (u, v) => (Math.hypot(u + 3.2, v + 7.4) < 1 ? 1 : v > -7.2 ? 3 : 2) } : flat(4)),
];
/** One of the two drums: eight-sided, its face at s * 14. */
const drum = (k, s) => [
    poly(k, [[1.4, 9.4 * s], [10.6, 9.4 * s], [12, 10.8 * s], [12, 14 * s], [0, 14 * s], [0, 10.8 * s]], 7, {
        worn: 0.08, shade: (u, v) => (Math.abs(v) > 13 ? (s > 0 ? 4 : 3) : u > 10 ? 4 : u > 2.4 ? 3 : 1),
    }),
    stroke(k, [[0.8, 11.6 * s, 1], [11.2, 11.6 * s, 1]], 6, 0),
];
// C. A shrine to carry: two heavy drums for faces and a lower cage between them, open from side
// to side, so that what it keeps can be seen. Its seal hangs from the floor.
function cage(k = 'm', kept = relics(), hung = seal()) {
    const [low, high] = CAGE;
    return [
        ...langets(k),
        ...kept,
        ...hung,
        poly(k, rect(low, low + 1.7, -10, 10), 6, flat(1)),
        poly(k, rect(high - 1.7, high, -10, 10), 6, { shade: (u) => (u > high - 0.9 ? 4 : 2) }),
        poly(k, rect(0.6, high + 0.6, -1.8, 1.8), 6, { shade: (u, v) => (v > 0.8 ? 3 : v > -0.8 ? 2 : 1) }),
        ...both((s) => [poly(k, rect(low, high, 5.4 * s, 6.8 * s), 5, { shade: () => (s > 0 ? 3 : 2) }), ...drum(k, s)]),
        poly(k, [[high, -2.6], [11.2, -1.2], [11.2, 1.2], [high, 2.6]], 7, { shade: (u, v) => (v > 0.6 ? 4 : 3) }),
    ];
}

/** A closed lid: all bone sleeps in its first form. */
const lid = (u, v, r) => [oval('flesh', u, v, r + 1.1, r + 1.1, 7), line('hole', [[u - r * 0.6, v + r, 1.1], [u + 0.2, v, 1.1], [u - r * 0.4, v - r, 1.1]], 7)];
const socket = () => [oval('m', -1.2, 0, 3, 3.1, 6, { shade: round })];
const knob = (u, v, ru, rv, d = 7) => oval('m', u, v, ru, rv, d, { shade: (a, b) => (a - u > ru * 0.35 ? 4 : a - u > -ru * 0.3 ? 3 : b > v ? 2 : 1) });

// A in bone: the knuckle of something large, laid across the spine and bound to it with sinew.
function blockBone() {
    return [
        ...socket(),
        poly('m', rect(1.6, 10.4, -10.6, 10.6), 6, { worn: 0.12, shade: (u) => (u > 8.8 ? 3 : u > 3.4 ? 2 : 1) }),
        ...both((s) => [
            knob(3.1, 11 * s, 3.1, 3), knob(8.9, 11 * s, 3.1, 3),
            circ('hole', 6, 12.2 * s, 0.8, 6),
            line('sinew', [[1, 5.4 * s, 2.6], [11, 5.4 * s, 2.6]], 7, { shade: (u) => ((u * 5) % 4 < 1.4 ? 1 : 3) }),
        ]),
        stroke('flesh', [[3.4, 2.4, 1], [5, 3.2, 1], [8.6, 2.2, 1]], 6, 1),
        ...lid(6, -0.6, 1.5),
    ];
}
// B in bone: a skull that strikes with its brow, its tusk behind. Molars along the face.
function beakedBone() {
    const tusk = BEAK.map(([v, u]) => [u, v]);
    return [
        ...socket(),
        line('m', [[6, -5, 6.4], [6, 3, 5.4]], 6, { shade: (u) => (u > 7.4 ? 3 : u > 4.6 ? 2 : 1) }),
        poly('tooth', [...tusk, [1.2, 10.6], [4, 7.6], [3.4, 4], [2.4, 2.6]], 4, { shade: ridge }),
        poly('flesh', [[10.8, 2.2], [11.4, 5.4], [3.4, 5], [2.2, 2.2]], 6, { shade: (u) => ((u * 5) % 4 < 1.4 ? 1 : 2) }),
        poly('m', [[1, -4], [11, -4], [12, -6.6], [12, -11.6], [10.8, -12.8], [1.2, -12.8], [0, -11.6], [0, -6.6]], 7, { worn: 0.12, shade: lit }),
        ...[0.4, 3.3, 6.2, 9.1].map((u, i) => poly('tooth', rect(u, u + 2.5, -14, -12.2), 7, flat(i % 2 ? 3 : 4))),
        circ('hole', 2.6, -9.4, 0.9, 7), circ('hole', 4.6, -10, 0.7, 7),
        ...lid(7.6, -7.6, 1.6),
    ];
}
// C in bone: a piece of rib cage on its spine, a heart still in it. Vertebrae are its faces.
function cageBone() {
    const [low, high] = CAGE;
    const rib = (v, s) => line('m', curve([high - 0.6, v], [6, v + 1.6 * s], [low + 0.6, v - 0.4 * s], 1.8, 1.5), 5, { shade: () => (s > 0 ? 3 : 2) });
    return [
        ...socket(),
        oval('flesh', 5.8, -4.6, 2.3, 2.5, 3, { shade: (u, v) => (u > 6.6 ? 3 : v > -4.4 ? 2 : 1) }),
        line('vein', [[7.4, -5.2, 1], [5.6, -4.2, 1], [4.4, -5.4, 1]], 4),
        line('sinew', [[2.4, -6.4, 1.5], [-1.4, -7.2, 1.5]], 2, flat(2)),
        poly('tooth', [[-0.8, -6.2], [-1.2, -8.4], [-5.2, -7.6]], 3, flat(4)),
        line('m', [[low + 0.8, -9.6, 1.8], [low + 0.8, 9.6, 1.8]], 6, flat(1)),
        line('flesh', [[high - 0.8, -9.6, 1.6], [high - 0.8, 9.6, 1.6]], 5, flat(2)),
        ...[-7.6, -3.8, 0, 3.8, 7.6].map((v) => knob(high - 0.4, v, 1.6, 1.7, 6)),
        ...both((s) => [
            rib(3.6 * s, s), rib(7 * s, s),
            poly('m', [[1.6, 9.4 * s], [10.4, 9.4 * s], [12, 10.8 * s], [12, 13 * s], [11, 14 * s], [1, 14 * s], [0, 13 * s], [0, 10.8 * s]], 7, {
                worn: 0.12, shade: (u, v) => (Math.abs(v) > 13 ? (s > 0 ? 4 : 3) : u > 9.8 ? 4 : u > 2.4 ? 3 : 1),
            }),
            circ('hole', 6, 11.7 * s, 1.1, 7),
        ]),
        line('m', [[1.4, 0, 3.4], [high, 0, 3.2]], 6, { shade: round }),
    ];
}

const old = (shapes) => shapes.map((s) => (s.k === 'm' ? { ...s, k: 'old', worn: 0 } : s));
// A in arcane: one cut through the block, off its middle, and the light that holds the halves.
function blockArcane() {
    return [
        ...shatter(old(block()), (u, v) => v + (u - 6) * 0.4, [[1, 3.6]], { heart: (u, v) => Math.abs(v + (u - 6) * 0.4 - 2.3) < 0.7, thick: 5, rim: 1 }),
        ...runes([3.6, 6, 8.4], -8.3, 7),
        circ('light', 10.6, 0, 1.2, 7, flat(4)),
    ];
}
// B in arcane: the beak has come off the drum and follows it on a beam.
function beakedArcane() {
    const whole = old(beaked());
    return [
        ...beam([6.4, -3], [6.6, 4], 3, 4),
        ...shatter(whole, (u, v) => v, [[-3.4, -1.6]], { gone: (u, v) => v > -1.6 && v < 2.6, thick: 5, rim: 1 }),
        ...runes([3, 5.4, 7.8], -9.2, 7),
        circ('light', 10.4, -1, 1.1, 7, flat(4)),
    ];
}
// C in arcane: what the shrine keeps is light, and one drum has let go of the cage.
function cageArcane() {
    const kept = both((s) => [circ('light', 6, 3.7 * s, 1.7, 4, { small: 3, shade: (u, v) => (Math.hypot(u - 6, v - 3.7 * s) < 0.9 ? 4 : 3) })]);
    return [
        ...beam([CAGE[0] + 0.8, 6.4], [CAGE[0] + 0.8, 10], 1.6, 5), ...beam([CAGE[1] - 0.8, 6.4], [CAGE[1] - 0.8, 10], 1.6, 5),
        ...shatter(old(cage('m', kept, seal('light'))), (u, v) => v, [[7.2, 8.8]], { thick: 5, rim: 1 }),
        circ('light', 10.4, 0, 1, 7, flat(4)),
    ];
}

const END = -LENGTH + HEAD;
/** Ash, a wrap of leather for the rear hand and a shorter one below the head, a ring and a cap. */
function steelHaft() {
    const wrap = (from, to) => line('leather', [[from, 0, 3.7], [to, 0, 3.7]], 4, { shade: (u, v) => ((u + 60) % 2.6 < 0.9 ? 1 : v > 0.4 ? 3 : 2) });
    return [
        line('wood', [[END + 2, 0, JOINT.wide], [0, 0, JOINT.wide]], JOINT.thick, { shade: (u, v) => (v > 0.6 ? 3 : v > -0.6 ? 2 : 1) }),
        wrap(END + 4.4, END + 13), wrap(-9, -5.6),
        stroke('m', [[END + 15, 2, 1.7], [END + 15, -2, 1.7]], 5, 3),
        poly('m', rect(END, END + 2.4, -2.3, 2.3), 5, { shade: round }),
    ];
}
/** A spine, wound with sinew where the rear hand takes it. */
function boneHaft() {
    return [
        line('flesh', [[END + 2, 0, 2.2], [0, 0, 2.6]], 3, flat(2)),
        ...[...Array(8)].map((_, i) => oval('m', END + 1.5 + i * 3.6, 0, i ? 1.4 : 1.5, i ? 2.2 : 2.8, i ? 5 : 6, { shade: round })),
        line('sinew', [[END + 5.4, 0, 3.6], [END + 12, 0, 3.6]], 4, { shade: (u) => ((u + 60) % 2.6 < 0.9 ? 1 : 3) }),
    ];
}
/** What was a haft of blackened steel, cut once below the hands. */
function arcaneHaft() {
    const cut = END + 15;
    return [
        ...beam([cut - 1.6, 0], [cut + 1.6, 0], 1.6, 3),
        line('black', [[END + 2, 0, JOINT.wide], [cut - 1.4, 0, JOINT.wide]], JOINT.thick, { shade: (u, v) => ((u + 60) % 2.6 < 0.9 ? 1 : v > 0.4 ? 3 : 2) }),
        line('black', [[cut + 1.4, 0, JOINT.wide], [0, 0, JOINT.wide]], JOINT.thick, { shade: (u, v) => (v > 0.6 ? 3 : 2) }),
        poly('old', rect(END, END + 2.4, -2.3, 2.3), 5, { shade: round }),
        circ('light', END + 1.2, 0, 1, 6, flat(4)),
    ];
}

/** The drafts by letter, each with what the sheet calls it and its drawing in the three families. */
export const head = {
    a: { words: 'Banded pier block', metal: () => [...block(), ...chip()], bone: blockBone, arcane: blockArcane },
    b: { words: 'Spiked back face', metal: () => beaked(), bone: beakedBone, arcane: beakedArcane },
    c: { words: 'Caged relic drums', metal: () => cage(), bone: cageBone, arcane: cageArcane },
};
export const handle = { metal: steelHaft, bone: boneHaft, arcane: arcaneHaft };

/** Ready to paint on the large field. */
export const placed = (shapes, headPart) => {
    // Expand the head relief to twelve pixels. Keep the haft and slot drawing as they were.
    const full = headPart ? shapes.map(s => ({ ...s, d: Math.round(s.d * HEAD / 7) })) : shapes;
    return place(full, { du: SOCKET });
};
/** For a slot, on the common field: smaller, the haft stouter than it is or it would be lost. */
export const slotted = (shapes, stout = 1) => place(shapes, { du: 27.6, scale: 0.62, across: 0.62 * stout });

/**
 * For a slot, the five forms of head C and of the haft, each family: the plain drawing and, in
 * as few and as bold shapes as 16 pixels carry, what the model of that form adds
 * (model3d/great_hammer.mjs). Each form keeps what the one before it added.
 */
const upTo = (steps) => [1, 2, 3, 4, 5].map((form) => steps.slice(0, form).flat());
const spike = (k, u, v, long, level = 4, wide = 1.5) => poly(k, [[u, v - wide], [u, v + wide], [u + long, v]], 8, { ...flat(level), small: 3 });
const dot = (k, u, v, r, level = 3) => circ(k, u, v, r, 9, { ...flat(level), small: 3 });
export const slots = {
    head: {
        // II the roof. III flames on its corners. IV the spire and the drums' flanges, black. V the nimbus, an arc over the spire, and bells, gold.
        metal: upTo([
            cage(),
            [poly('m', [[11.4, -9.5], [11.4, 9.5], [15.4, 4.5], [15.4, -4.5]], 8, { ...flat(4), small: 2 })],
            [dot('flame', 16.4, -8.6, 1.9), dot('flame', 16.4, 8.6, 1.9)],
            [spike('black', 14.6, 0, 7, 2, 2.4), ...both((s) => [spike('black', 12, 12.6 * s, 5.4, 2, 2), spike('black', 0, 12.6 * s, -5.4, 2, 2)])],
            [line('gold', curve([14.6, -10], [25, 0], [14.6, 10], 2, 2), 9, { ...flat(3), small: 3 }), ...both((s) => [dot('gold', -4.6, 12.6 * s, 2)])],
        ]),
        // II a thorn and horn buds. III the eye, longer horns. IV the heart, horns leaning out. V tails and the heart's eye.
        bone: upTo([
            cageBone(),
            [spike('tooth', 10.6, 0, 4), ...both((s) => [spike('tooth', 11.4, 12 * s, 3.4)])],
            [dot('iris', 6, 11.8, 2.3), ...both((s) => [spike('tooth', 11.4, 12 * s, 6.4)])],
            [dot('flesh', 6, -3.4, 3.6, 2), ...both((s) => [poly('tooth', [[11.4, 10.4 * s], [11.4, 13.6 * s], [20, 17.6 * s]], 8, { ...flat(4), small: 3 })])],
            [dot('iris', 6, -3.4, 2), spike('tooth', 10.6, 0, 8), ...both((s) => [spike('tooth', 0, 12.4 * s, -8, 3, 2)])],
        ]),
        // II a piece stands off. III pieces past the faces. IV splinters of light. V the head is light.
        arcane: upTo([
            cageArcane(),
            [poly('old', rect(14.4, 17.4, 2, 6.4), 8, { ...flat(3), small: 3 })],
            both((s) => [poly('old', rect(7 + s * 2.4, 10.4 + s * 2.4, 16 * s, 19.6 * s), 8, { ...flat(3), small: 3 })]),
            [spike('light', 12.4, -6.4, 8, 4, 1.9), spike('light', 12.4, 5.6, 6.4, 4, 1.9)],
            [circ('light', 6, 0, 6, 8, { shade: (u, v) => (Math.hypot(u - 6, v) < 3.4 ? 4 : 3), small: 2 }), poly('old', rect(18, 21, -2.4, 2.4), 9, { ...flat(3), small: 3 })],
        ]),
    },
    handle: {
        metal: upTo([steelHaft(), [stroke('m', [[END + 5.4, 2, 1.5], [END + 5.4, -2, 1.5]], 5, 3)], [spike('m', END, 0, -3.2, 3)], [stroke('wax', [[END + 4, -2, 1.4], [END - 2, -4.4, 1.4]], 6, 2)], [stroke('gold', [[END + 15, 2, 1.7], [END + 15, -2, 1.7]], 6, 3)]]),
        bone: upTo([boneHaft(), [spike('tooth', END + 1.5, 2.4, 2.4)], [spike('tooth', END + 1.5, -2.4, 2.4)], [line('vein', [[END + 14, 0, 1.1], [-2, 0, 1.1]], 6)], [spike('tooth', END, 0, -3.4)]]),
        arcane: upTo([arcaneHaft(), [...beam([-6.6, 0], [-4.2, 0], 1.6, 3)], [circ('light', END + 1.2, 0, 1.5, 7, flat(4))], [stroke('light', [[END + 15, -2.2, 1.4], [END + 15, 2.2, 1.4]], 6, 4)], [stroke('light', [[END + 3, 0, 1.3], [-1, 0, 1.3]], 6, 4)]]),
    },
};
