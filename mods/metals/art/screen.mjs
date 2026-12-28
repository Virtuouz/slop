// The screen of the furnace that is fired from the Nether: the background, and the two pictures that show how far it is.
// Where the slots lie is the game's furnace. The space under the arrow stays empty, as the hint about a hotter furnace is written there.
import { encode } from '../../weapons/art/canvas.mjs';
import { metals } from './metals.mjs';
import { seeded, tone } from './matter.mjs';
import { noise } from './relief.mjs';

const W = 176, H = 166;
const PLATE = { ramp: [[62, 54, 54], [96, 86, 83], [138, 127, 121], [171, 160, 152], [189, 179, 170], [203, 194, 185], [226, 219, 210]] };
const STONE = { ramp: [[12, 8, 11], [26, 18, 23], [42, 30, 37], [60, 45, 52], [80, 64, 70], [104, 88, 92]] };
const HEAT = [[78, 18, 16], [134, 32, 15], [194, 65, 15], [238, 122, 30], [255, 179, 72], [255, 227, 154]];

export function screen() {
    const p = new Uint8ClampedArray(256 * 256 * 4), n = noise(seeded(3, 3), 4), k = noise(seeded(4, 3), 8), set = (x, y, c) => p.set([...c, 255], (y * 256 + x) * 4);
    const rect = (x, y, w, h, c) => { for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) set(i, j, typeof c === 'function' ? c(i, j) : c); };
    // A frame of dark stones, bound with bronze at the corners, and in it a plate, pale as ash.
    const frame = (x, y) => { const d = Math.min(x, y, W - 1 - x, H - 1 - y), along = d === y || d === H - 1 - y ? x : y; return tone(STONE, d === 0 ? 0 : (along % 13 === 0 ? 0.6 : 2.6 + (n(x, y) - 0.5) * 1.6) + (d === 1 && (d === y || d === x) ? 1.4 : 0) - (d === 4 ? 1.4 : 0)); };
    rect(0, 0, W, H, (x, y) => (Math.min(x, y, W - 1 - x, H - 1 - y) < 5 ? frame(x, y) : tone(PLATE, 4 + (k(x >> 1, y >> 1) - 0.5) * 0.9 - (Math.min(x, y) === 5 ? 1.5 : 0) + (x === W - 6 || y === H - 6 ? 1 : 0))));
    const bronze = (x, y, w, h) => rect(x, y, w, h, (i, j) => tone(metals.bronze, (i === x || j === y ? 5 : i === x + w - 1 || j === y + h - 1 ? 1 : 3.2) + (n(i, j) - 0.5) * 1.2));
    for (const x of [0, W - 9]) for (const y of [0, H - 9]) { bronze(x, y, 9, 9); set(x + 4, y + 4, metals.bronze.ramp[6]); set(x + 5, y + 5, metals.bronze.ramp[1]); }
    // Between the hearth and what one carries.
    rect(7, 80, W - 14, 1, PLATE.ramp[2]); rect(7, 81, W - 14, 1, PLATE.ramp[6]);
    const slot = (x, y, s = 16, m = 1) => { rect(x - m, y - m, s + 2 * m, s + 2 * m, (i, j) => (i < x || j < y ? tone(STONE, 1) : i >= x + s || j >= y + s ? PLATE.ramp[6] : tone(STONE, 4.4 + (n(i, j) - 0.5) * 0.5 - (j === y || i === x ? 0.8 : 0)))); };
    slot(56, 17); slot(56, 53);
    // What comes out lies in a bowl bound with bronze.
    bronze(109, 28, 30, 30); slot(112, 31, 24);
    for (let r = 0; r < 3; r++) for (let c = 0; c < 9; c++) slot(8 + c * 18, 84 + r * 18);
    for (let c = 0; c < 9; c++) slot(8 + c * 18, 142);
    // Where the fire will be, and the way from it.
    for (let y = 0; y < 14; y++) for (let x = 0; x < 14; x++) if (flame(x, y, 0)) set(56 + x, 36 + y, PLATE.ramp[2]);
    for (let y = 0; y < 16; y++) for (let x = 0; x < 24; x++) if (way(x, y)) set(79 + x, 34 + y, way(x - 1, y) && way(x, y - 1) ? PLATE.ramp[2] : PLATE.ramp[1]);
    return encode(256, 256, p);
}
/** Three tongues over one mouth. t: 0 to 1, as they lick. */
function flame(x, y, t) {
    const tongues = [[2.6, 7, 0], [7, 0.6, 0.35], [11.2, 5, 0.7]];
    if (y > 12) return x > 1 && x < 12;
    return tongues.some(([a, top, p]) => { const s = Math.sin((t + p) * 6.283), h = top + s * 1.3, k = (y - h) / (13 - h); return k >= 0 && Math.abs(x + 0.5 - a - 0.3 - s * (1 - k) * 1.2) < 0.5 + 2.4 * Math.sin(Math.min(1, k * 1.15) * 1.9); });
}
/** A channel that metal runs through, with a point at its end. */
const way = (x, y) => x >= 0 && y >= 0 && (x < 17 ? y > 5 && y < 10 : x < 23 && Math.abs(y - 7.5) < 23.5 - x + 0.1);

export function fire(frames = 12) {
    const p = new Uint8ClampedArray(14 * 14 * frames * 4);
    for (let f = 0; f < frames; f++) for (let y = 0; y < 14; y++) for (let x = 0; x < 14; x++) {
        if (!flame(x, y, f / frames)) continue;
        const edge = [[1, 0], [-1, 0], [0, -1]].some(([a, b]) => !flame(x + a, y + b, f / frames)), v = 2.2 + y * 0.2 - (edge ? 1.8 : 0) + 0.7 * Math.sin(x * 1.1 + y * 0.8 + (f / frames) * 6.283);
        p.set([...HEAT[Math.max(0, Math.min(5, Math.round(v)))], 255], ((f * 14 + y) * 14 + x) * 4);
    }
    return encode(14, 14 * frames, p);
}
/** The channel filled: it runs, so it never looks like something that has cooled. */
export function flow(frames = 12) {
    const p = new Uint8ClampedArray(24 * 16 * frames * 4);
    for (let f = 0; f < frames; f++) for (let y = 0; y < 16; y++) for (let x = 0; x < 24; x++) if (way(x, y)) {
        const edge = !way(x, y - 1) || !way(x, y + 1), v = 3.4 + 1.2 * Math.sin((x / 12 - f / frames) * 6.283 + y * 0.7) - (edge ? 1.5 : 0);
        p.set([...HEAT[Math.max(1, Math.min(5, Math.round(v)))], 255], ((f * 16 + y) * 24 + x) * 4);
    }
    return encode(24, 16 * frames, p);
}
