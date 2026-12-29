// A bow's two limbs before they are strung: what an anvil shapes and a bench strings. They lie side
// by side, bent only a little and curved away from each other, with a tang that the grip clamps.
// Nothing here is a string or a grip, so nobody takes it for a bow.
import { circ, line, poly } from './pix.mjs';
import { flat, place, stroke } from './kit.mjs';
import { staves } from './bows.mjs';

const bright = { ...flat(4), keen: true };

// One limb in weapon space: u from the lower left corner to the upper right, v across. side turns
// the second one into the first one's mirror image.
function limb(stave, side, { from, long, apart, bend, wide }) {
    const [root] = stave[0], [tip, brace] = stave.at(-1);
    const at = (u, v) => [from + ((u - root) / (tip - root)) * long, side * (apart + v * bend)];
    const points = stave.map(([u, v, w]) => [...at(u, v), w * wide]);
    const [u0, v0, w0] = points[0];
    const [u1, v1] = points.at(-1);
    const half = w0 * 0.34;
    return [
        // The tang, narrower than the limb, with the two holes of its rivets.
        poly('m', [[u0 - 11, v0 - half], [u0 + 1, v0 - half], [u0 + 1, v0 + half], [u0 - 11, v0 + half]], 3, flat(2)),
        line('m', points, 4, flat(2)),
        stroke('m', points.map(([u, v, w]) => [u, v + 0.24 * w, w * 0.48]), 4, 4),
        stroke('m', points.map(([u, v, w]) => [u, v - 0.3 * w, w * 0.3]), 4, 1),
        // The root is thickened where the grip will hold it.
        line('black', [[u0, v0 - w0 * 0.34, 2.6], [u0, v0 + w0 * 0.34, 2.6]], 5),
        circ('black', u0 - 8, v0, 1.5, 6), circ('black', u0 - 3.5, v0, 1.5, 6),
        // The notch for the string, and the point past it.
        line('m', [[u1, v1, brace > 8 ? 4 : 5], [u1 + 5, v1 + side * 2.5, 2]], 4, bright),
        line('black', [[u1 - 0.4, v1 - 1.5, 1.8], [u1 + 0.4, v1 + 1.5, 1.8]], 6),
    ];
}

/** The pair of a kind of stave, for the big picture or for the slot of 16 pixels. */
export function loosePair(kind, icon = false) {
    const stave = staves[kind];
    const shape = icon
        ? { from: 21, long: 47, apart: 8.5, bend: 0.5, wide: 1.9 }
        : { from: 20, long: 48, apart: 7, bend: 0.75, wide: 1.9 };
    const pair = [-1, 1].flatMap((side) => limb(stave, side, shape));
    return place(pair, {});
}

/** Where a hand takes the pair: around both roots, in pixels of the big picture. */
export function looseGrip(field) {
    const u = 27;
    return [+(u * Math.SQRT1_2).toFixed(2), +(field - u * Math.SQRT1_2).toFixed(2)];
}
