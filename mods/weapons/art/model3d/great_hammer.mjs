// The large hammer, head C "caged relic drums" (../great_hammer.mjs), as a real model in all five
// forms and three families (#873, #889). No shipped weapon selects it yet.
//
// THE SIZE. 2.5 blocks from butt to crown, 1.75 from face to face and 0.75 deep: 80 by 56 by 24
// texels at 32 a block. The head is the last 24 of the 80. The joint is at y 0: the haft ends
// there, 6 across and 6 through, and every head begins with a socket around it.
//
// THE FORMS. Every form is C: two drums, the open cage between them with what it keeps, and what
// hangs from its floor. A form never moves a face, so sockets and sections are the same in all
// five, and what a form adds stands outside the faces' reach: on the crown, around the drums,
// past the faces and below the cage, up to half a block; nothing of it strikes. One model holds all five; `p.form(3, 5)`
// says which forms show what follows.
//
//   Metal, from reliquary to shrine: I plain. II a house roof with eaves, hoops on the drums, a
//   second seal. III pinnacles on the roof's corners, two of them candles; chained and padlocked;
//   a skull inside. IV black iron, a spire, flanges that make stars of the drums, a censer, and
//   an arm of bone reaching out between the bars. V the bars forced and the chain broken, a nimbus
//   of gold, a thin round ring, floating about the spire, bells under the drums.
//   Bone, a thing that wakes: I three ribs shut, asleep. II a thorn on each vertebra, horn buds.
//   III the eye opens, the ribs stand ajar on talons. IV the ribs open, the heart fills them,
//   horns lean out past the faces, a tail. V ribs spread like wings about a heart with an eye
//   of its own, horns before and behind, two tails.
//   Arcane, coming apart: I one drum has let go. II the keystone floats, first pieces stand off.
//   III both drums float, bars drift, pieces circle past the faces. IV bars of light, a split
//   roof, tall splinters. V light from drum to drum is the head, and the frame floats about it.
import { Part, skin } from './kit.mjs';

export const LENGTH = 80, ACROSS = 56, DEEP = 24, HEAD = 24;
const END = HEAD - LENGTH;
/** Along the haft: where the rear hand rests, and between where the lead hand slides. */
export const HANDS = { rear: -36, lead: [-8, -44] };

const both = (f) => [1, -1].forEach(f);
const stripes = (every, dark = 1, lit = 3) => ({ rim: false, level: (t) => ((Math.floor(t.y) % every) + every) % every === 0 ? dark : t.x + t.z > 0 ? lit : lit - 1 });
const ends = (t) => t.f === 'east' || t.f === 'west';
const sides = (t) => t.f === 'south' || t.f === 'north';
const plain = (k, level = 2) => skin(k, { rim: false, level });
/** Lit from above: its top a step lighter, its underside a step darker. */
const lump = (k, level = 2, o = {}) => skin(k, { rim: false, level: (t) => (t.f === 'up' ? level + 1 : t.f === 'down' ? level - 1 : level), ...o });
/** How far a texel is from the border of its face. */
const inset = (t) => Math.min(t.i, t.j, t.w - 1 - t.i, t.h - 1 - t.j);

/** The eight-sided section of a drum, `out` texels proud of it: [y0, y1, z0, z1], the last three on both sides. */
const octagon = (out = 0) => [[-out, 24 + out, -5 - out, 5 + out], [2 - out, 22 + out, 5 + out, 7 + out], [4 - out, 20 + out, 7 + out, 9 + out], [7 - out, 17 + out, 9 + out, 12 + out]];
function ring(p, x, long, out, paint, dy = 0) {
    octagon(out).forEach(([y0, y1, z0, z1], i) => {
        if (!i) p.box([x, y0 + dy, z0], [long, y1 - y0, z1 - z0], paint);
        else both((z) => p.box([x, y0 + dy, z > 0 ? z0 : -z1], [long, y1 - y0, z1 - z0], paint));
    });
}
/**
 * One of the two drums, eight-sided as far as boxes go, its face at s * 28 and `long` behind it.
 * The face is lit at its rim, with a ring turned into it; a groove runs around the drum.
 * dy: how far it has slipped. groove: what the groove is painted with. vein: veins over it.
 * heart: a light in the middle of the face.
 */
function drum(p, k, s, { long = 7, worn = 0.08, hole = false, dy = 0, groove = null, vein = false, heart = false } = {}) {
    const face = (t) => {
        const a = Math.abs(t.y - dy - 12), b = Math.abs(t.z), d = Math.max(a, b, (a + b) / 1.42);
        return d > 10 ? 4 : d > 8 ? 2 : d > 7 ? 1 : d > 3 ? 2 : 3;
    };
    const side = (t) => {
        const far = Math.abs(t.x), y = t.y - dy;
        if (far > 27) return 4;
        if (far > 24 && far < 25) return 0;
        return t.f === 'up' || y > 20 ? 3 : y < 4 ? 1 : 2;
    };
    const flat = (t) => ends(t) && Math.abs(t.x) > 27.9, middle = (t) => Math.max(Math.abs(t.y - dy - 12), Math.abs(t.z));
    const paint = skin(k, {
        rim: false, worn, level: (t) => (ends(t) ? (flat(t) ? face(t) : 1) : side(t)),
        over: (t) => {
            if (flat(t)) return hole && middle(t) < 2 ? ['hole'] : heart && middle(t) < 3 ? ['light', middle(t) < 2 ? 4 : 2] : null;
            if (ends(t)) return null;
            if (groove && Math.abs(t.x) > 24 && Math.abs(t.x) < 25) return [groove, 3];
            // A vein climbs around the drum and forks.
            const turn = ((Math.floor(t.y + t.z + 40) % 9) + 9) % 9;
            if (vein && Math.abs(t.x) < 27 && (Math.abs(Math.abs(t.x) - 21.5 - turn * 0.5) < 0.5 || (Math.abs(t.x) > 25 && turn > 6))) return ['vein'];
            return null;
        },
    });
    ring(p, s > 0 ? 28 - long : -28, long, 0, paint, dy);
}
/**
 * A hoop shrunk onto a drum over its groove: four lugs, on the crown, below, before and behind.
 * tooth: each lug carries a pointed leaf of that color, `long` texels, so that the drum is a
 * star from its face. below: whether the lower one does.
 */
function hoop(p, k, s, tooth, long = 6, below = true) {
    const x = s > 0 ? 22 : -25, lug = lump(k, 2), fin = tooth && lump(tooth, tooth === k ? 2 : 3);
    p.box([x, 24, -3], [3, 3, 6], lug).box([x, -3, -3], [3, 3, 6], lug);
    both((z) => p.box([x, 9, z > 0 ? 12 : -15], [3, 6, 3], lug));
    if (!tooth) return;
    // Each is a leaf: broad for its first half, then a point. Not a bar, which would make a gear of the drum.
    const half = long >> 1, rest = long - half;
    p.box([x, 27, -2], [3, half, 4], fin).box([x + 0.5, 27 + half, -1], [2, rest, 2], fin);
    if (below) p.box([x, -3 - half, -2], [3, half, 4], fin).box([x + 0.5, -3 - long, -1], [2, rest, 2], fin);
    both((z) => p.box([x, 10, z > 0 ? 15 : -15 - half], [3, 4, half], fin).box([x + 0.5, 11, z > 0 ? 15 + half : -15 - long], [2, 2, rest], fin));
}
const struck = (p, neck) => p.form().socket('tip', [0, HEAD, 0]).socket('face_front', [28, 12, 0]).socket('face_back', [-28, 12, 0])
    // Both faces strike, whichever leads; the cage between them only stops against walls.
    .section('face', [[-28, 12, 0], [-neck, 12, 0], [neck, 12, 0], [28, 12, 0]], 12)
    .section('head', [[-neck, 12, 0], [neck, 12, 0]], 9);

const LOW = 5, HIGH = 16;
/**
 * The cage without its drums: socket, post, floor and roof from `from` to `to`, bars, keystone.
 * An end that has let go of its drum (`cut`: -1, 1 or both) is lit. stud: the color of the
 * rivets. lift: how far the keystone floats. bar: what the bars are made of. split: the roof is
 * two plates with light between.
 */
function frame(p, k, { from = -19, to = 19, cut = [], bars = [-19, -13, 11, 17], stud = k, lift = 0, light = false, bar = k, split = false, gable = false, spire = false, open = [] } = {}) {
    p.mid(-1, 8, 6, 8, skin(k, { level: 2 }));
    p.mid(LOW + 3, 6, HIGH - LOW - 3, 6, skin(k, { rim: false, level: 1 }));
    const lit = (t) => ((t.f === 'east' && cut.includes(1) && t.x > to - 0.1) || (t.f === 'west' && cut.includes(-1) && t.x < from + 0.1) ? ['light', inset(t) ? 4 : 2] : null);
    p.box([from, LOW, -8], [to - from, 3, 16], skin(k, { level: (t) => (t.f === 'up' ? 0 : 1), over: lit }));
    // The roof is two plates riveted to a band over the post.
    const plates = (t) => (t.f !== 'up' ? null
        : Math.abs(Math.abs(t.x) - 6.5) < 0.6 ? [k, 1]
        : Math.abs(t.x) < 6 && Math.abs(Math.abs(t.z) - 6.5) < 0.6 && Math.floor(t.x + 6) % 4 === 1 ? [stud, 4]
        : Math.abs(t.x) > 7 && Math.abs(Math.abs(t.z) - 5.5) < 0.6 && Math.floor(Math.abs(t.x)) % 5 === 0 ? (stud === k ? [k, 1] : [stud, 3]) : null);
    const roof = skin(k, { level: (t) => (t.f === 'down' ? 0 : 3), over: (t) => lit(t) ?? plates(t) });
    if (split) {
        p.box([from, HIGH, -8], [-2 - from, 3, 16], roof).box([2, HIGH, -8], [to - 2, 3, 16], roof);
        p.box([-2, HIGH + 1, -6], [4, 1, 12], plain('light', 3));
    } else p.box([from, HIGH, -8], [to - from, 3, 16], roof);
    // Bars at the front and the back.
    const iron = bar === 'light' ? skin('light', { rim: false, level: (t) => (sides(t) ? 4 : 2) }) : skin(bar, { rim: false, level: (t) => (sides(t) ? 3 : 1) });
    for (const x of bars) both((z) => {
        if (z < 0 || !open.includes(x)) p.box([x, LOW + 3, z > 0 ? 6 : -8], [2, HIGH - LOW - 3, 2], iron);
        // A bar that was forced lies bent outward over the floor's edge.
        else p.box([x, LOW + 1, 8], [2, 2, 7], iron);
    });
    // Over the post a keystone. On the arcane one a light is set in it, and it comes to float.
    // From II the reliquary has a roof like a house: two steps of tiles and a ridge.
    if (gable) {
        const tiles = skin(k, {
            rim: false, level: (t) => (t.f === 'up' ? 3 : t.f === 'down' ? 0 : sides(t) && Math.floor(t.x + 40) % 4 === 0 ? 1 : 2),
            over: (t) => (stud !== k && sides(t) && t.j === t.h - 1 && Math.floor(t.x + 40) % 4 === 2 ? [stud, 3] : null),
        });
        p.box([-17, HIGH + 3, -10], [34, 3, 20], tiles).box([-11, HIGH + 6, -6], [22, 3, 12], tiles);
        // Its ridge, and from IV a spire on it.
        if (!spire) p.mid(HIGH + 9, 10, 2, 6, skin(k, { level: 3 }));
        else {
            p.mid(HIGH + 9, 8, 4, 8, skin(k, { level: 2, over: (t) => (t.f !== 'up' && t.j > 0 && t.j < 3 && (t.i === 2 || t.i === 5) ? ['hole'] : null) }));
            p.mid(HIGH + 13, 6, 4, 6, lump(k, 2)).mid(HIGH + 17, 2, 4, 2, lump(stud === k ? k : stud, 3));
        }
    } else {
        if (lift) p.mid(HIGH + 3, 4, lift, 4, plain('light', 3));
        p.mid(HIGH + 3 + lift, 10, 2, 10, skin(k, { level: 3 }));
        p.mid(HIGH + 5 + lift, 6, 3, 6, skin(k, { level: 3, over: (t) => (light && t.i > 1 && t.i < t.w - 2 && (t.f === 'up' ? t.j > 1 && t.j < t.h - 2 : t.j === 1) ? ['light', 4] : null) }));
    }
    // The necks the drums sit on.
    if (!cut.includes(-1)) p.box([-21, 3, -8], [2, 18, 16], skin(k, { rim: false, level: 1 }));
    if (!cut.includes(1)) p.box([19, 3, -8], [2, 18, 16], skin(k, { rim: false, level: 1 }));
}

// ---- Metal: a reliquary to carry.

/** A finger bone in the cage, along x. */
function finger(p, z, level) {
    p.box([6, 8, z], [9, 2, 2], plain('tooth', level));
    for (const x of [4, 15]) p.box([x, 8, z - 1], [2, 3, 4], skin('tooth', { rim: false, level: (t) => (t.f === 'up' ? 4 : level) }));
}
/** A candle with its flame: `high` of tallow from y. */
function candle(p, x, y, z, high, wide = 2) {
    p.box([x, y, z], [wide, high, wide], skin('tallow', { rim: false, level: (t) => (t.f === 'up' ? 4 : t.y > y + high - 2 ? 3 : 2) }));
    p.box([x + wide / 2 - 1, y + high, z + wide / 2 - 1], [2, 2, 2], plain('flame'));
    p.box([x + wide / 2 - 0.5, y + high + 2, z + wide / 2 - 0.5], [1, 1, 1], plain('flameCore'));
}
/** A ribbon from the floor of the cage and the seal on it, at the front (side 1) or the back. */
function seal(p, x, side = 1, k = 'wax', long = 7) {
    const z = side > 0 ? 8 : -9, deep = side > 0 ? 8 : -10, top = 5 - long;
    p.box([x + 1, top, z], [2, long, 1], skin('linen', { rim: false, level: (t) => (Math.floor(t.y + 40) % 2 ? 3 : 2) }));
    const stamp = (t) => {
        if (k !== 'wax') return 4;
        if (!sides(t)) return 2;
        const a = Math.abs(t.x - x - 2), b = Math.abs(t.y - top + 3);
        return (a < 1 && b < 2) || (a < 2 && b < 1) ? 1 : 3;
    };
    p.box([x, top - 6, deep], [4, 6, 2], skin(k, { rim: false, level: stamp }));
    both((s) => p.box([s > 0 ? x + 4 : x - 1, top - 5, deep], [1, 4, 2], skin(k, { rim: false, level: stamp })));
}
/** A chain from x0 to x1 across the cage at depth z, sagging by `sag`; links are two texels. */
function chain(p, k, x0, x1, y, sag, z) {
    const mid = (x0 + x1) / 2, half = (x1 - x0) / 2, link = skin(k, { rim: false, level: (t) => (Math.floor((t.x + 60) / 2) % 2 ? 4 : 1) });
    let run = null;
    for (let x = x0; x < x1; x += 2) {
        const at = Math.round(y - sag * (1 - ((x + 1 - mid) / half) ** 2));
        if (run && run.y === at) run.long += 2;
        else { if (run) p.box([run.x, run.y, z], [run.long, 2, 1], link); run = { x, y: at, long: 2 }; }
    }
    p.box([run.x, run.y, z], [run.long, 2, 1], link);
}
/** A chain straight down from y, `long` texels. */
const hang = (p, k, x, y, z, long) => p.box([x, y - long, z], [1, long, 1], skin(k, { rim: false, level: (t) => (Math.floor(t.y + 60) % 2 ? 4 : 1) }));

/**
 * The nimbus of form V: a thin ring of gold, round as far as one-texel steps go, nothing holding
 * it. It floats level about the spire, so that it is a whole circle from behind when the head is
 * carried at the hip; `upright` stands it behind the spire instead.
 */
function nimbus(p, upright) {
    const OUT = 14, IN = 12, gold = lump('gold', 3), runs = [];
    // Column by column across the ring: from where to where it is gold, on the far side of the middle.
    for (let a = -OUT; a < OUT; a++) {
        const m = Math.abs(a + 0.5), far = Math.round(Math.sqrt(OUT * OUT - m * m)), near = m >= IN ? 0 : Math.round(Math.sqrt(IN * IN - m * m));
        const last = runs.at(-1);
        if (last && last.far === far && last.near === near) last.long++;
        else runs.push({ a, long: 1, far, near });
    }
    for (const { a, long, far, near } of runs) {
        if (far <= near) continue;
        const piece = (b, n) => (upright ? p.box([a, 33 + b, -5], [long, n, 2], gold) : p.box([a, 33, b], [long, 2, n], gold));
        if (!near) piece(-far, 2 * far);
        else { piece(near, far - near); piece(-far, far - near); }
    }
}
function steelHead() {
    const p = new Part('great_hammer_c');
    // Fittings: steel, from II under a roof, from IV black iron with a spire, in V with gold and forced open.
    for (const [a, b, k, stud] of [[1, 1, 'm', 'm'], [2, 3, 'm', 'm'], [4, 4, 'black', 'black'], [5, 5, 'black', 'gold']]) {
        p.form(a, b);
        both((z) => p.box([-2, -9, z > 0 ? 3 : -4], [4, 8, 1], skin(k, { rim: false, level: (t) => (Math.abs(t.x) < 1 && Math.abs(t.y + 6) < 1 ? 4 : 3), over: (t) => (stud === 'gold' && Math.abs(t.x) < 1 && Math.abs(t.y + 6) < 1 ? ['gold', 4] : null) })));
        frame(p, k, { stud, gable: a > 1, spire: a > 3, open: a === 5 ? [11, 17] : [] });
    }
    p.form();
    both((s) => drum(p, 'm', s));
    // What it keeps: a stub of candle, and finger bones in a strip of linen. A tooth, later a skull.
    candle(p, -10, 8, -2, 4, 4);
    p.form(1, 3);
    finger(p, -5, 3);
    finger(p, 2, 4);
    p.box([9, 8, -7], [3, 4, 14], skin('linen', { rim: false, level: (t) => (t.f === 'up' ? 3 : Math.floor(t.z + 8) % 3 ? 2 : 1) }));
    p.form(1, 2).box([-17, 8, 2], [2, 5, 2], skin('tooth', { rim: false, level: (t) => (t.y > 11 ? 4 : 3) }));
    p.form(3, 5).box([-18, 8, -4], [6, 7, 8], skin('tooth', {
        rim: false, level: (t) => (t.f === 'up' ? 4 : t.y > 12 ? 3 : 2),
        over: (t) => (sides(t) && (((t.j === 2 || t.j === 3) && (t.i === 1 || t.i === 4)) || (t.j === 6 && t.i % 2 === 1)) ? ['hole'] : null),
    }));
    // IV: the relic has outgrown its cage. An arm reaches out between the bars.
    p.form(4, 5);
    p.box([5, 9, -2], [3, 3, 18], skin('tooth', { rim: false, level: (t) => (t.f === 'up' ? 4 : 3) }));
    p.box([4, 8, 16], [5, 5, 3], lump('tooth', 3));
    for (const x of [4, 6, 8]) p.box([x, 12, 19], [1, 1, 3], plain('tooth', 4));
    // The seal on its ribbon. From II a second hangs behind, longer.
    p.form();
    seal(p, -15);
    p.form(2, 5);
    seal(p, 11, -1, 'wax', 10);
    // II: a hoop shrunk onto each drum, with flanges that grow form by form. From IV black iron, in V gold.
    p.form(2, 2);
    both((s) => hoop(p, 'm', s, 'm', 5));
    p.form(3, 3);
    both((s) => hoop(p, 'm', s, 'm', 7));
    p.form(4, 4);
    both((s) => hoop(p, 'black', s, 'black', 10));
    p.form(5, 5);
    both((s) => hoop(p, 'black', s, 'gold', 11, false));
    // III: pinnacles on the four corners of the roof, two of them candles. Chained shut and padlocked.
    p.form(3, 5);
    for (const x of [-17, 13]) both((z) => {
        p.box([x, 22, z > 0 ? 6 : -10], [4, 5, 4], lump('m', 2));
        if ((x < 0) === (z > 0)) p.box([x + 1, 27, z > 0 ? 7 : -9], [2, 3, 2], plain('tallow', 3)).box([x + 1, 30, z > 0 ? 7 : -9], [2, 2, 2], plain('flame'));
        else p.box([x + 1, 27, z > 0 ? 7 : -9], [2, 3, 2], lump('m', 3));
    });
    p.form(3, 4);
    chain(p, 'm', -18, 18, 17, 7, 8);
    p.box([-2, 6, 8], [4, 4, 2], skin('m', { level: 2, over: (t) => (t.f === 'south' && inset(t) ? ['hole'] : null) }));
    // IV: a censer swings below the floor, its coals alive.
    p.form(4, 5);
    hang(p, 'm', 12, 5, 0, 7);
    p.box([9, -8, -3], [6, 6, 6], skin('black', { level: 2, over: (t) => (t.f !== 'up' && t.f !== 'down' && (t.j === 2 || t.j === 3) && t.i > 0 && t.i < 5 ? ['flame'] : null) }));
    // V: the chain hangs broken, a nimbus of gold floats about the spire, and bells under the drums.
    p.form(5, 5);
    for (const x of [-18, 16]) p.box([x, 7, 8], [2, 10, 1], skin('m', { rim: false, level: (t) => (Math.floor(t.y + 60) % 2 ? 4 : 1) }));
    nimbus(p, false);
    both((s) => {
        const x = s > 0 ? 23 : -24;
        hang(p, 'm', x, -3, -0.5, 4);
        p.box([x - 1.5, -11, -2], [4, 4, 4], lump('gold', 3));
    });
    return struck(p, 21);
}

// ---- Bone: a piece of rib cage on its spine, a heart still in it. Vertebrae are its faces.

/** An eye on a plate of flesh, looking out of the front (side 1) or the back. Shut, it is a lid. */
function eye(p, x, y, side, open) {
    p.box([x, y, side > 0 ? 12 : -13], [6, 6, 1], skin('flesh', {
        rim: false, level: (t) => (t.f === 'up' ? 3 : 2),
        over: (t) => {
            if (!sides(t)) return null;
            const a = t.i - 2.5, b = t.j - 2.5, d = Math.max(Math.abs(a), Math.abs(b));
            if (!open) return Math.abs(b - a * 0.3) < 0.6 ? ['hole'] : null;
            return d > 2 ? null : Math.abs(a) < 1 && Math.abs(b) < 2 ? ['hole'] : d < 2 ? ['iris'] : ['irisEdge'];
        },
    }));
}
/**
 * A horn from a drum in one to three pieces, each a step further out. On the crown it leans out
 * past the face; `fore` (1 or -1) grows it from the drum's shoulder to the front or the back instead.
 */
function horn(p, s, pieces, fore = 0) {
    const k = skin('tooth', { rim: false, level: (t) => (t.f === 'up' ? 4 : 3) }), root = lump('m', 2);
    const at = (x, w) => (s > 0 ? x : -x - w), deep = (z, d) => (fore > 0 ? z : -z - d);
    if (!fore) {
        p.box([at(22, 5), 24, -2.5], [5, 4, 5], root);
        if (pieces > 1) p.box([at(25, 4), 28, -2], [4, 4, 4], k);
        if (pieces > 2) p.box([at(28, 3), 32, -1.5], [3, 5, 3], k);
    } else {
        p.box([at(22, 5), 15, deep(9, 5)], [5, 5, 5], root);
        if (pieces > 1) p.box([at(23, 4), 18, deep(14, 4)], [4, 4, 4], k);
        if (pieces > 2) p.box([at(24, 3), 21, deep(18, 4)], [3, 3, 4], k);
    }
}
/**
 * Three ribs, each a hoop from spine to breastbone around both sides. `open`: 0 shut, 1 ajar
 * with a talon at each end, 2 open, 3 spread like wings.
 */
function ribs(p, open) {
    const bone = skin('m', { rim: false, level: (t) => (sides(t) ? 3 : t.f === 'up' ? 3 : t.f === 'down' ? 1 : 2) });
    const claw = skin('tooth', { rim: false, level: (t) => (t.j > t.h - 3 ? 4 : 3) });
    for (const x of [-15, -1.5, 12]) both((s) => {
        const z = (from, d) => (s > 0 ? from : -from - d);
        if (!open) {
            p.box([x, 17, z(5, 5)], [3, 2, 5], bone).box([x, 7, z(8, 2)], [3, 10, 2], bone).box([x, 5, z(3, 7)], [3, 2, 7], bone);
        } else if (open === 1) {
            p.box([x, 17, z(5, 8)], [3, 2, 8], bone).box([x, 6, z(11, 2)], [3, 11, 2], bone).box([x + 0.5, 2, z(11, 2)], [2, 4, 2], claw);
        } else if (open === 2) {
            p.box([x, 17, z(5, 10)], [3, 2, 10], bone).box([x, 12, z(12, 3)], [3, 5, 3], bone).box([x, 7, z(15, 3)], [3, 5, 3], bone).box([x + 0.5, 3, z(16, 2)], [2, 4, 2], claw);
        } else {
            p.box([x, 18, z(5, 12)], [3, 2, 12], bone).box([x, 14, z(14, 4)], [3, 4, 4], bone).box([x, 10, z(18, 3)], [3, 4, 3], bone).box([x + 0.5, 5, z(19, 2)], [2, 5, 2], claw);
        }
    });
}
function boneHead() {
    const p = new Part('great_hammer_c'), bone = (o = {}) => skin('m', { worn: 0.12, ...o });
    // The socket: the last, largest vertebra of the haft.
    p.mid(-5, 8, 6, 8, bone({ level: 2 }));
    p.mid(1, 6, 15, 6, bone({ rim: false, level: (t) => (t.x + t.z > 1 ? 3 : 2) }));
    // The breastbone below, and above it a spine of three vertebrae on a strip of flesh.
    p.box([-18, 5, -3], [36, 3, 6], bone({ level: 1 }));
    p.box([-18, 16, -2], [36, 2, 4], plain('flesh', 2));
    for (const x of [-13.5, 0, 13.5]) p.box([x - 4, 16, -5], [8, x ? 4 : 5, 10], bone({ level: 3 }));
    // The faces: two vertebrae, a marrow hole in each. From IV veined.
    for (const [a, b, vein] of [[1, 3, false], [4, 5, true]]) {
        p.form(a, b);
        both((s) => drum(p, 'm', s, { long: 8, worn: 0.12, hole: true, vein }));
    }
    p.form();
    both((s) => p.box([s > 0 ? 18 : -20, 4, -7], [2, 16, 14], bone({ rim: false, level: 1 })));
    // What hangs where the shrine has its seal: a fang on a sinew.
    p.box([-10, -1, 3], [1, 6, 1], plain('sinew', 2)).box([-11, -6, 2], [3, 5, 3], plain('tooth', 4)).box([-10.5, -10, 2.5], [2, 4, 2], plain('tooth', 3));
    // The ribs open form by form, and the heart in them grows until it holds them apart.
    const heart = (n, high, deep, eyed) => p.box([-11, 8, -deep / 2], [n, high, deep], skin('flesh', {
        rim: false, level: (t) => (t.f === 'up' ? 3 : t.y > 8 + high / 2 ? 2 : 1),
        over: (t) => {
            if (eyed && sides(t)) {
                const a = Math.abs(t.i - (t.w - 1) / 2), b = Math.abs(t.j - (t.h - 1) / 2);
                if (a < 1 && b < 3) return ['hole'];
                if (Math.max(a, b) < 3) return ['iris'];
                if (Math.max(a, b) < 4) return ['irisEdge'];
            }
            return t.f !== 'up' && Math.abs(t.y - 8 - high / 2 - (t.x + t.z + 7) * 0.5) < 0.6 ? ['vein'] : null;
        },
    }));
    p.form(1, 2); ribs(p, 0); heart(5, 5, 5);
    p.form(3, 3); ribs(p, 1); heart(6, 6, 8);
    p.form(4, 4); ribs(p, 2); heart(8, 8, 14);
    p.form(5, 5); ribs(p, 3); heart(8, 9, 20, true);
    // All bone sleeps in its first forms: a lid on the drum, and from III the eye behind it.
    p.form(1, 2);
    eye(p, 21, 9, 1, false);
    p.form(3, 5);
    eye(p, 21, 9, 1, true);
    // A thorn on each vertebra from II, taller with every form, and horns on the drums: on the
    // crown, leaning out past the faces, and before and behind.
    const thorn = (x, high) => p.box([x - 1.5, x ? 20 : 21, -1.5], [3, high, 3], skin('tooth', { rim: false, level: (t) => (t.j < 2 ? 4 : 3) }));
    [2, 3, 4, 5].forEach((form) => {
        p.form(form, form);
        for (const x of [-13.5, 0, 13.5]) thorn(x, form * 2 + (x ? 0 : 2));
        both((s) => { horn(p, s, Math.min(3, form)); both((z) => horn(p, s, Math.min(3, form - 1), z)); });
    });
    // IV: flesh creeps over the drum that has no eye, and a tail of vertebrae hangs from it.
    const tail = (x, long) => {
        p.box([x + 2, -2, -0.5], [1, 2, 1], plain('sinew', 2)).box([x, -6, -2.5], [5, 4, 5], lump('m', 2));
        p.box([x + 2, -8, -0.5], [1, 2, 1], plain('sinew', 2)).box([x + 0.5, -12, -2], [4, 4, 4], lump('m', 2));
        if (long) p.box([x + 2, -14, -0.5], [1, 2, 1], plain('sinew', 2)).box([x + 1, -17, -1.5], [3, 3, 3], lump('m', 2));
        p.box([x + 1.5, long ? -22 : -17, -1], [2, 5, 2], skin('tooth', { rim: false, level: (t) => (t.j > 2 ? 4 : 3) }));
    };
    p.form(4, 5);
    p.box([-27, 22, -6], [7, 3, 9], skin('flesh', { rim: false, level: (t) => (t.f === 'up' ? 3 : 2), over: (t) => (t.f === 'up' && Math.abs(t.z + 1 - (t.x + 23) * 0.6) < 0.6 ? ['vein'] : null) }));
    p.form(4, 4);
    tail(-27, false);
    // V: a second, longer tail.
    p.form(5, 5);
    tail(-27, true);
    tail(22, false);
    return struck(p, 20);
}

// ---- Arcane: what the shrine keeps is light, and it lets go piece by piece.

const orb = (p, x, y = 10, n = 4) => p.box([x - n / 2, y, -n / 2], [n, n, n], skin('light', { rim: false, level: (t) => (inset(t) ? 4 : 2) }));
/** Light between the cage's end and a drum that has let go: four rails and a pane. */
function gap(p, s, from, dy = 0) {
    const x = s > 0 ? from : -22, long = 22 - from;
    both((z) => [LOW + 1, HIGH + 1].forEach((y) => p.box([x, y + dy / 2, z > 0 ? 3 : -5], [long, 1, 2], plain('light', 3))));
    p.box([s > 0 ? 21 : -22, 4 + dy, -7], [1, 16, 14], skin('light', { rim: false, level: (t) => (Math.max(Math.abs(t.y - dy - 12), Math.abs(t.z)) < 5 ? 4 : 2) }));
}
/** A splinter of light standing at a place, `high` tall. */
const splinter = (p, x, y, z, high, wide = 2) => p.box([x, y, z], [wide, high, wide], skin('light', { rim: false, level: (t) => (t.f === 'up' || t.y > y + high - 1.5 ? 4 : t.y < y + 1 ? 2 : 3) }));

/** A piece of the old steel that has come away and keeps its distance. */
const chunk = (p, x, y, z, w, h = w, d = w) => p.box([x, y, z], [w, h, d], skin('old', { level: 2, over: (t) => (t.f === 'down' ? ['light', 3] : null) }));

function arcaneHead() {
    const p = new Part('great_hammer_c'), old = 'old';
    both((z) => p.box([-2, -9, z > 0 ? 3 : -4], [4, 8, 1], skin(old, { rim: false, level: (t) => (Math.abs(t.x) < 1 && Math.abs(t.y + 6) < 1 ? 4 : 3) })));
    seal(p, -15, 1, 'light');
    // The drum that stays longest, and the one that lets go first.
    p.form(1, 1);
    drum(p, old, -1);
    p.form(2, 2);
    drum(p, old, -1, { groove: 'light' });
    p.form(3, 5);
    drum(p, old, -1, { long: 6, groove: 'light' });
    p.form(1, 2);
    drum(p, old, 1, { long: 6 });
    p.form(3, 3);
    drum(p, old, 1, { long: 6, dy: 2 });
    p.form(4, 5);
    drum(p, old, 1, { long: 6, dy: 2, heart: true });
    // I: one drum has let go of the cage.
    p.form(1, 1);
    frame(p, old, { to: 15, cut: [1], bars: [-19, -13, 11], light: true });
    p.form(1, 2);
    gap(p, 1, 15);
    p.form(1, 4);
    orb(p, 8); orb(p, -8);
    // II: the keystone floats, a cut of light runs around the other drum, and the first pieces stand off.
    p.form(2, 2);
    frame(p, old, { to: 15, cut: [1], bars: [-19, -13, 11], light: true, lift: 4 });
    p.form(2, 5);
    chunk(p, 9, 22, -3, 7, 3, 7);
    chunk(p, -7, 11, 14, 6);
    chunk(p, 6, 9, -20, 6);
    // III: both drums float, one has slipped up; bars drift off, and pieces circle past the faces.
    p.form(3, 3);
    frame(p, old, { from: -15, to: 15, cut: [-1, 1], bars: [-13, 11], light: true, lift: 5 });
    both((z) => p.box([z > 0 ? -18 : 15, z > 0 ? 9 : 11, z > 0 ? 11 : -14], [3, 9, 3], skin(old, { rim: false, level: (t) => (sides(t) ? 3 : 1) })));
    p.form(3, 4);
    gap(p, 1, 15, 2);
    gap(p, -1, 15);
    p.form(3, 5);
    chunk(p, 31, 17, -2, 5);
    chunk(p, -37, 3, -3, 5);
    chunk(p, -22, 14, -19, 5);
    // IV: the bars are light, the roof is split, tall splinters stand over it, and more has come away.
    p.form(4, 4);
    frame(p, old, { from: -15, to: 15, cut: [-1, 1], bars: [-13, -7, 5, 11], bar: 'light', light: true, lift: 7, split: true });
    for (const [x, z, high] of [[-14, -2, 10], [10, 1, 8]]) splinter(p, x, 19, z, high, 3);
    both((z) => p.box([z > 0 ? 6 : -10, 13, z > 0 ? 9 : -18], [3, 3, 9], plain('light', 4)));
    p.form(4, 5);
    chunk(p, -24, 8, 16, 4);
    chunk(p, 22, 14, -20, 4);
    chunk(p, -35, 22, 1, 4);
    chunk(p, 32, -4, 0, 4);
    // V: the cage is gone. Light from drum to drum is the head now, and what is left of the frame floats about it.
    p.form(5, 5);
    p.mid(-1, 8, 6, 8, skin(old, { level: 2 }));
    const glow = skin('light', { rim: false, level: (t) => (inset(t) === 0 ? 2 : inset(t) === 1 ? 3 : 4) });
    p.mid(5, 20, 14, 14, glow);
    p.box([10, 8, -5], [12, 10, 10], glow).box([-22, 7, -5], [12, 10, 10], glow);
    // Two pieces of roof and two of floor, each on its own, and the keystone high over the heart.
    const plate = (x, y, z, w, d) => p.box([x, y, z], [w, 2, d], skin(old, { level: (t) => (t.f === 'down' ? 0 : 3) }));
    plate(-19, 22, -9, 11, 13); plate(6, 24, -4, 13, 13); plate(-18, 0, -4, 10, 12); plate(8, 1, -9, 10, 12);
    p.mid(19, 4, 10, 4, plain('light', 3));
    p.mid(29, 10, 2, 10, skin(old, { level: 3 }));
    p.mid(31, 6, 3, 6, skin(old, { level: 3, over: (t) => (t.i > 1 && t.i < t.w - 2 && (t.f === 'up' ? t.j > 1 && t.j < t.h - 2 : t.j === 1) ? ['light', 4] : null) }));
    // A crown of splinters, and one out of the heart before and behind.
    for (const [x, y, z, high] of [[-15, 24, -2, 12], [11, 26, 1, 10], [-8, 24, 4, 6], [5, 26, -5, 5]]) splinter(p, x, y, z, high, 3);
    both((z) => p.box([z > 0 ? 3 : -6, 10, z > 0 ? 7 : -20], [3, 3, 13], plain('light', 4)));
    both((z) => p.box([z > 0 ? -14 : 12, 13, z > 0 ? 5 : -14], [3, 3, 9], plain('light', 3)));
    return struck(p, 21);
}

// ---- The hafts. Their wraps stay narrower than a fist, so that the hands show (#883).

const hands = (p) => p.form().socket('grip', [0, HANDS.rear, 0]).socket('lead_near', [0, HANDS.lead[0], 0]).socket('lead_far', [0, HANDS.lead[1], 0])
    .section('haft', [[0, END, 0], [0, 0, 0]], 3);

/**
 * Ash, a wrap of leather for the rear hand and a shorter one below the head, a ring and a cap.
 * II a second ring. III black leather, a spike under the cap and a collar. IV oxblood and black
 * iron, a ribbon tied at the butt. V rings of gold and a second ribbon.
 */
function steelHaft() {
    const p = new Part('great_haft');
    p.mid(-9, 6, 8, 6, plain('wood', 2));
    p.mid(END + 4, 4, -END - 13, 4, skin('wood', { rim: false, level: (t) => (t.n < 0.12 ? 1 : t.x + t.z > 1 ? 3 : 2) }));
    for (const [a, b, wrap] of [[1, 2, 'leather'], [3, 3, 'black'], [4, 5, 'oxblood']]) {
        p.form(a, b);
        p.mid(END + 9, 5, 17, 5, skin(wrap, stripes(3)));
        p.mid(-28, 5, 15, 5, skin(wrap, stripes(3)));
    }
    for (const [a, b, k, band] of [[1, 3, 'm', 'm'], [4, 4, 'black', 'm'], [5, 5, 'black', 'gold']]) {
        p.form(a, b);
        p.mid(END + 26, 6, 2, 6, plain(band, 3));
        p.mid(END, 8, 5, 8, skin(k, { level: 2 }));
        p.form(Math.max(a, 2), b).mid(END + 6, 6, 2, 6, plain(band, 3));
        p.form(Math.max(a, 3), b);
        p.mid(END - 2, 4, 2, 4, lump(k, 2));
        p.mid(END - 5, 2, 3, 2, lump(band === 'gold' ? 'gold' : k, 3));
        p.mid(-12, 6, 2, 6, plain(band, 3));
    }
    const ribbon = (side, long, k) => {
        p.box([-1, END + 6, side > 0 ? 3 : -4], [2, 2, 1], plain(k, 3));
        p.box([-1, END + 6 - long, side > 0 ? 4 : -5], [2, long, 1], skin(k, { rim: false, level: (t) => (Math.floor(t.y + 80) % 3 ? 3 : 2) }));
    };
    p.form(4, 5);
    ribbon(1, 14, 'wax');
    p.form(5, 5);
    ribbon(-1, 10, 'linen');
    return hands(p);
}
/**
 * A spine, wound with sinew where the rear hand takes it. II a spur at the butt. III one on
 * either side, and the vertebra below the head grows a thorn. IV longer, a vein along the
 * marrow. V talons under the butt.
 */
function boneHaft() {
    const p = new Part('great_haft');
    for (const [a, b, vein] of [[1, 3, false], [4, 5, true]]) {
        p.form(a, b).mid(END + 2, 4, -END - 7, 4, skin('flesh', { rim: false, level: 2, over: (t) => (vein && sides(t) && Math.abs(t.x - Math.sin(t.y * 0.4)) < 0.6 ? ['vein'] : null) }));
    }
    p.form();
    for (let i = 0; i < 7; i++) {
        const y = END + i * 7;
        p.mid(y, i ? 6 : 8, i ? 4 : 5, 8, skin('m', { level: 2, worn: 0.1 }));
        // The spur at the back of each vertebra.
        if (i) p.box([-1, y + 1, -6], [2, 2, 2], plain('m', 3));
    }
    p.mid(END + 12, 6, 16, 6, skin('sinew', stripes(3)));
    const spur = (s, long) => {
        p.box([s > 0 ? 4 : -7, END + 1, -1], [3, 2, 2], plain('m', 3));
        p.box([s > 0 ? 6 : -8, END + 3, -1], [2, long, 2], skin('tooth', { rim: false, level: (t) => (t.y > END + 1 + long ? 4 : 3) }));
    };
    p.form(2, 3); spur(1, 3);
    p.form(3, 3); spur(-1, 2);
    p.form(4, 5); spur(1, 5); spur(-1, 4);
    p.form(3, 5).box([-1, -13, -9], [2, 2, 3], plain('tooth', 4));
    p.form(4, 5).box([-1, -20, -8], [2, 2, 2], plain('tooth', 4));
    p.form(5, 5);
    for (const [x, z, long] of [[-3, -3, 4], [1, -2, 6], [-2, 1, 3]]) p.box([x, END - long, z], [2, long, 2], skin('tooth', { rim: false, level: (t) => (t.y < END - long + 2 ? 4 : 3) }));
    return hands(p);
}
/**
 * What was a haft of blackened steel. I cut once below the hands. II twice. III its cap has let
 * go. IV the piece between the cuts has slipped aside. V a rod of light with sleeves of steel
 * on it for the hands.
 */
function arcaneHaft() {
    const p = new Part('great_haft');
    const black = (wound) => skin('black', { rim: false, level: (t) => (wound && Math.floor(t.y + 60) % 3 === 0 ? 1 : t.x + t.z > 1 ? 3 : 2), over: (t) => (t.f === 'up' || t.f === 'down' ? ['light', 3] : null) });
    const cap = (y) => p.mid(y, 8, 5, 8, skin('old', { level: 2, over: (t) => (t.f !== 'up' && t.f !== 'down' && t.j === 2 && t.i > 2 && t.i < 5 ? ['light', 4] : null) }));
    const piece = (y0, y1, wound, dx = 0) => p.mid(y0, 6, y1 - y0, 6, black(wound), { dx });
    const light = (y0, y1, n = 2) => p.mid(y0, n, y1 - y0, n, plain('light', 4));
    const A = END + 29, B = -13;
    p.form(1, 1);
    cap(END); piece(END + 4, A, true); light(A, A + 3); piece(A + 3, -1, false);
    p.form(2, 2);
    cap(END); piece(END + 4, A, true); light(A, A + 3); piece(A + 3, B, false); light(B, B + 3); piece(B + 3, -1, false);
    p.form(3, 3);
    cap(END - 3); light(END + 2, END + 5); piece(END + 5, A, true); light(A, A + 3); piece(A + 3, B, false); light(B, B + 3); piece(B + 3, -1, false);
    p.form(4, 4);
    cap(END - 3); light(END + 2, END + 5); piece(END + 5, A, true); light(A, A + 3, 4); piece(A + 3, B, false, 1); light(B, B + 3, 4); piece(B + 3, -1, false);
    // V: the hands hold sleeves; between them the haft is light.
    p.form(5, 5);
    cap(END - 4);
    light(END + 1, -6);
    piece(END + 6, END + 24, true); piece(-27, -14, true, 1); piece(-7, -1, false);
    p.mid(-11, 4, 2, 4, plain('light', 3));
    return hands(p);
}

export const words = 'Large hammer C, caged relic drums';
export const head = { metal: steelHead, bone: boneHead, arcane: arcaneHead };
export const handle = { metal: steelHaft, bone: boneHaft, arcane: arcaneHaft };
