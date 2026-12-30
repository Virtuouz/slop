// The large hammer, draft C "caged relic drums" (../great_hammer.mjs), as a real model (#873).
// Nothing here is in the game.
//
// THE SIZE. 2.5 blocks from butt to crown, 1.75 from face to face and 0.75 deep: 80 by 56 by 24
// texels at 32 a block. The head is the last 24 of the 80. The joint is at y 0: the haft ends
// there, 6 across and 6 through, and every head begins with a socket around it.
import { Part, skin } from './kit.mjs';

export const LENGTH = 80, ACROSS = 56, DEEP = 24, HEAD = 24;
const END = HEAD - LENGTH;
/** Along the haft: where the rear hand rests, and between where the lead hand slides. */
export const HANDS = { rear: -36, lead: [-8, -44] };

const both = (f) => [1, -1].forEach(f);
const stripes = (every, dark = 1, lit = 3) => ({ rim: false, level: (t) => ((Math.floor(t.y) % every) + every) % every === 0 ? dark : t.x + t.z > 0 ? lit : lit - 1 });
const ends = (t) => t.f === 'east' || t.f === 'west';

/**
 * One of the two drums, eight-sided as far as boxes go, its face at s * 28 and `long` behind it.
 * The face is lit at its rim, with a ring turned into it; a groove runs around the drum.
 */
function drum(p, k, s, long = 7, worn = 0.08, hole = false) {
    const face = (t) => {
        const a = Math.abs(t.y - 12), b = Math.abs(t.z), d = Math.max(a, b, (a + b) / 1.42);
        return d > 10 ? 4 : d > 8 ? 2 : d > 7 ? 1 : d > 3 ? 2 : 3;
    };
    const side = (t) => {
        const far = Math.abs(t.x);
        if (far > 27) return 4;
        if (far > 24 && far < 25) return 0;
        return t.f === 'up' || t.y > 20 ? 3 : t.y < 4 ? 1 : 2;
    };
    const paint = skin(k, {
        rim: false, worn, level: (t) => (ends(t) ? (Math.abs(t.x) > 27.9 ? face(t) : 1) : side(t)),
        over: (t) => (hole && ends(t) && Math.abs(t.x) > 27.9 && Math.max(Math.abs(t.y - 12), Math.abs(t.z)) < 2 ? ['hole'] : null),
    });
    const x = s > 0 ? 28 - long : -28;
    p.box([x, 0, -5], [long, 24, 10], paint);
    for (const [y0, y1, z0, z1] of [[2, 22, 5, 7], [4, 20, 7, 9], [7, 17, 9, 12]]) {
        both((z) => p.box([x, y0, z > 0 ? z0 : -z1], [long, y1 - y0, z1 - z0], paint));
    }
}
const struck = (p, neck) => p.socket('tip', [0, HEAD, 0]).socket('face_front', [28, 12, 0]).socket('face_back', [-28, 12, 0])
    // Both faces strike, whichever leads; the cage between them only stops against walls.
    .section('face', [[-28, 12, 0], [-neck, 12, 0], [neck, 12, 0], [28, 12, 0]], 12)
    .section('head', [[-neck, 12, 0], [neck, 12, 0]], 9);

// A shrine to carry: two heavy drums for faces and a lower cage between them, open from front to
// back, so that what it keeps can be seen. Its seal hangs from the floor.
function cage(p, k, { kept, hung, loose = false }) {
    const low = 5, high = 16;
    // The socket, and the post through the cage.
    p.mid(-1, 8, 6, 8, skin(k, { level: 2 }));
    p.mid(low + 3, 6, high - low - 3, 6, skin(k, { rim: false, level: 1 }));
    // Floor and roof. A drum that has let go leaves them short, their ends lit.
    const to = loose ? 15 : 19;
    const cut = (t) => (loose && t.f === 'east' && t.x > to - 0.1 ? ['light', t.i && t.j && t.i < t.w - 1 && t.j < t.h - 1 ? 4 : 2] : null);
    p.box([-19, low, -8], [19 + to, 3, 16], skin(k, { level: (t) => (t.f === 'up' ? 0 : 1), over: cut }));
    // The roof is two plates riveted to a band over the post.
    const plates = (t) => (t.f !== 'up' ? null : Math.abs(Math.abs(t.x) - 6.5) < 0.6 ? [k, 1] : Math.abs(t.x) < 6 && Math.abs(Math.abs(t.z) - 6.5) < 0.6 && Math.floor(t.x + 6) % 4 === 1 ? [k, 4] : Math.abs(t.x) > 7 && Math.abs(Math.abs(t.z) - 5.5) < 0.6 && Math.floor(Math.abs(t.x)) % 5 === 0 ? [k, 1] : null);
    p.box([-19, high, -8], [19 + to, 3, 16], skin(k, { level: (t) => (t.f === 'down' ? 0 : 3), over: (t) => cut(t) ?? plates(t) }));
    // Bars at the front and the back.
    const bar = skin(k, { rim: false, level: (t) => (t.f === 'south' || t.f === 'north' ? 3 : 1) });
    for (const x of loose ? [-19, -13, 11] : [-19, -13, 11, 17]) both((z) => p.box([x, low + 3, z > 0 ? 6 : -8], [2, high - low - 3, 2], bar));
    // The keystone over the post. On the arcane one a light is set in it.
    p.mid(high + 3, 10, 2, 10, skin(k, { level: 3 }));
    p.mid(high + 5, 6, 3, 6, skin(k, { level: 3, over: (t) => (loose && t.i > 1 && t.i < t.w - 2 && (t.f === 'up' ? t.j > 1 && t.j < t.h - 2 : t.j === 1) ? ['light', 4] : null) }));
    // The drums, each on a narrower neck.
    drum(p, k, -1);
    p.box([-21, 3, -8], [2, 18, 16], skin(k, { rim: false, level: 1 }));
    if (loose) {
        drum(p, k, 1, 6);
        both((z) => [low + 1, high + 1].forEach((y) => p.box([to, y, z > 0 ? 3 : -5], [22 - to, 1, 2], skin('light', { rim: false, level: 3 }))));
        p.box([21, 4, -7], [1, 16, 14], skin('light', { rim: false, level: (t) => (Math.max(Math.abs(t.y - 12), Math.abs(t.z)) < 5 ? 4 : 2) }));
    } else {
        drum(p, k, 1);
        p.box([19, 3, -8], [2, 18, 16], skin(k, { rim: false, level: 1 }));
    }
    kept(p);
    hung(p);
    return struck(p, 21);
}

/** Finger bones in a strip of linen, a stub of candle that still burns, and a tooth. */
function relics(p) {
    const bone = (z, level) => {
        p.box([6, 8, z], [9, 2, 2], skin('tooth', { rim: false, level }));
        for (const x of [4, 15]) p.box([x, 8, z - 1], [2, 3, 4], skin('tooth', { rim: false, level: (t) => (t.f === 'up' ? 4 : level) }));
    };
    bone(-5, 3);
    bone(2, 4);
    p.box([9, 8, -7], [3, 4, 14], skin('linen', { rim: false, level: (t) => (t.f === 'up' ? 3 : Math.floor(t.z + 8) % 3 ? 2 : 1) }));
    p.box([-10, 8, -2], [4, 4, 4], skin('tallow', { rim: false, level: (t) => (t.f === 'up' ? 4 : t.y > 10 ? 3 : 2) }));
    p.box([-9, 12, -1], [2, 1, 2], skin('tallow', { rim: false, level: 4 }));
    p.box([-9, 13, -1], [2, 2, 2], skin('flame', { rim: false }));
    p.box([-8.5, 15, -0.5], [1, 1, 1], skin('flameCore', { rim: false }));
    p.box([-17, 8, 2], [2, 5, 2], skin('tooth', { rim: false, level: (t) => (t.y > 11 ? 4 : 3) }));
}
/** A ribbon from the floor of the cage and the seal on it. */
function seal(p, k = 'wax') {
    p.box([-14, -2, 8], [2, 7, 1], skin('linen', { rim: false, level: (t) => (Math.floor(t.y + 8) % 2 ? 3 : 2) }));
    const stamp = (t) => {
        if (k !== 'wax') return 4;
        if (t.f !== 'south') return 2;
        const a = Math.abs(t.x + 13), b = Math.abs(t.y + 5);
        return (a < 1 && b < 2) || (a < 2 && b < 1) ? 1 : 3;
    };
    p.box([-15, -8, 8], [4, 6, 2], skin(k, { rim: false, level: stamp }));
    both((s) => p.box([s > 0 ? -11 : -16, -7, 8], [1, 4, 2], skin(k, { rim: false, level: stamp })));
}

/** Two straps of steel down the haft, riveted. */
function langets(p, k) {
    both((z) => p.box([-2, -9, z > 0 ? 3 : -4], [4, 8, 1], skin(k, { rim: false, level: (t) => (Math.abs(t.x) < 1 && Math.abs(t.y + 6) < 1 ? 4 : 3) })));
}

function steelHead() {
    const p = new Part('great_hammer_c');
    langets(p, 'm');
    return cage(p, 'm', { kept: relics, hung: seal });
}
// What the shrine keeps is light, and one drum has let go of the cage.
function arcaneHead() {
    const p = new Part('great_hammer_c');
    langets(p, 'old');
    const orb = (x) => p.box([x - 2, 10, -2], [4, 4, 4], skin('light', {
        rim: false, level: (t) => (t.i === 0 || t.j === 0 || t.i === t.w - 1 || t.j === t.h - 1 ? 2 : t.i === 0 || t.i === 3 || t.j === 0 || t.j === 3 ? 3 : 4),
    }));
    return cage(p, 'old', { kept: () => { orb(8); orb(-8); }, hung: (q) => seal(q, 'light'), loose: true });
}
// A piece of rib cage on its spine, a heart still in it. Vertebrae are its faces.
function boneHead() {
    const p = new Part('great_hammer_c'), bone = (o = {}) => skin('m', { worn: 0.12, ...o });
    // The socket: the last, largest vertebra of the haft.
    p.mid(-5, 8, 6, 8, bone({ level: 2 }));
    p.mid(1, 6, 15, 6, bone({ rim: false, level: (t) => (t.x + t.z > 1 ? 3 : 2) }));
    // The breastbone below, and above it a spine of five vertebrae on a strip of flesh.
    p.box([-18, 5, -3], [36, 3, 6], bone({ level: 1 }));
    p.box([-18, 16, -2], [36, 2, 4], skin('flesh', { rim: false, level: 2 }));
    for (const x of [-15, -8, 0, 8, 15]) {
        if (x) p.box([x - 3, 16, -5], [6, 4, 10], bone({ level: 3 }));
        else p.mid(16, 8, 5, 10, bone({ level: 3 }));
        p.box([x - 1, x ? 20 : 21, -2], [2, 2, 4], bone({ rim: false, level: 4 }));
    }
    // Four ribs, each a hoop from spine to breastbone around both sides.
    for (const x of [-12.5, -5.5, 3.5, 10.5]) {
        both((z) => {
            const rib = bone({ rim: false, worn: 0, level: (t) => (t.f === 'south' || t.f === 'north' ? (z > 0 ? 3 : 2) : t.f === 'up' ? 3 : 1) });
            p.box([x, 7, z > 0 ? 8 : -10], [2, 10, 2], rib);
            p.box([x, 17, z > 0 ? 5 : -10], [2, 2, 5], rib);
            p.box([x, 5, z > 0 ? 3 : -10], [2, 2, 7], rib);
        });
    }
    // The heart, and what hangs where the shrine has its seal: a fang on a sinew.
    p.box([-12, 9, -3], [5, 5, 5], skin('flesh', {
        rim: false, level: (t) => (t.f === 'up' ? 3 : t.y > 11 ? 2 : 1),
        over: (t) => (t.f !== 'up' && Math.abs(t.y - 11.5 - (t.x + t.z + 9.5) * 0.5) < 0.6 ? ['vein'] : null),
    }));
    p.box([-11, 14, -2], [3, 2, 3], skin('flesh', { rim: false, level: 2 }));
    p.box([-14, -1, 3], [1, 6, 1], skin('sinew', { rim: false, level: 2 }));
    p.box([-15, -5, 2], [3, 4, 3], skin('tooth', { rim: false, level: 4 }));
    p.box([-14.5, -8, 2.5], [2, 3, 2], skin('tooth', { rim: false, level: 3 }));
    p.box([-14, -10, 3], [1, 2, 1], skin('tooth', { rim: false, level: 4 }));
    // The faces: two vertebrae, a marrow hole in each.
    both((s) => {
        drum(p, 'm', s, 8, 0.12, true);
        p.box([s > 0 ? 18 : -20, 4, -7], [2, 16, 14], bone({ rim: false, level: 1 }));
    });
    return struck(p, 20);
}

const hands = (p) => p.socket('grip', [0, HANDS.rear, 0]).socket('lead_near', [0, HANDS.lead[0], 0]).socket('lead_far', [0, HANDS.lead[1], 0])
    .section('haft', [[0, END, 0], [0, 0, 0]], 3);

/** Ash, a wrap of leather for the rear hand and a shorter one below the head, a ring and a cap. */
function steelHaft() {
    const p = new Part('great_haft');
    // Leave the fists visible around the wraps. Only the joint needs the full six texels.
    p.mid(-9, 6, 8, 6, skin('wood', { rim: false, level: 2 }));
    p.mid(END + 4, 4, -END - 13, 4, skin('wood', { rim: false, level: (t) => (t.n < 0.12 ? 1 : t.x + t.z > 1 ? 3 : 2) }));
    p.mid(END + 9, 5, 17, 5, skin('leather', stripes(3)));
    p.mid(-28, 5, 15, 5, skin('leather', stripes(3)));
    p.mid(END + 26, 6, 2, 6, skin('m', { rim: false, level: 3 }));
    p.mid(END, 8, 5, 8, skin('m', { level: 2 }));
    return hands(p);
}
/** A spine, wound with sinew where the rear hand takes it. */
function boneHaft() {
    const p = new Part('great_haft');
    p.mid(END + 2, 4, -END - 7, 4, skin('flesh', { rim: false, level: 2 }));
    for (let i = 0; i < 7; i++) {
        const y = END + i * 7;
        p.mid(y, i ? 6 : 8, i ? 4 : 5, 8, skin('m', { level: 2, worn: 0.1 }));
        // The spur at the back of each vertebra.
        if (i) p.box([-1, y + 1, -6], [2, 2, 2], skin('m', { rim: false, level: 3 }));
    }
    p.mid(END + 12, 6, 16, 6, skin('sinew', stripes(3)));
    return hands(p);
}
/** What was a haft of blackened steel, cut once below the hands. */
function arcaneHaft() {
    const p = new Part('great_haft'), cut = END + 29;
    const black = (wound) => skin('black', {
        rim: false, level: (t) => (wound && Math.floor(t.y + 60) % 3 === 0 ? 1 : t.x + t.z > 1 ? 3 : 2),
        over: (t) => (Math.abs(t.y - cut - 1.5) < 1.6 && (t.f === 'up' || t.f === 'down') ? ['light', 3] : null),
    });
    p.mid(END + 4, 6, cut - END - 4, 6, black(true));
    p.mid(cut + 3, 6, -cut - 4, 6, black(false));
    p.mid(cut, 2, 3, 2, skin('light', { rim: false, level: 4 }));
    p.mid(END, 8, 5, 8, skin('old', { level: 2, over: (t) => (t.f !== 'up' && t.f !== 'down' && t.j === 2 && t.i > 2 && t.i < 5 ? ['light', 4] : null) }));
    return hands(p);
}

export const words = 'Large hammer C, caged relic drums';
export const head = { metal: steelHead, bone: boneHead, arcane: arcaneHead };
export const handle = { metal: steelHaft, bone: boneHaft, arcane: arcaneHaft };
