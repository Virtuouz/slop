// What moves in items and blocks: embers that breathe and small flames. Used by the scripts that draw the items. The game reads the
// frames, one under another, and assets/<mod>/moving/<model>.json, which says how long each shows (see the README).
import fs from 'node:fs';
import path from 'node:path';
import { encode } from '../../mods/weapons/art/canvas.mjs';

/** Two breaths, the second weaker and longer, so that it isn't a clock. */
export const BREATH = { frames: 32, millis: 180 };
// A pixel that isn't quite solid shines in the dark. Nobody can see the difference.
const SHINES = 250;
/** From nearly out to white hot. */
export const COAL = ['#5a1812', '#7c2212', '#a43216', '#cc4c1a', '#ee7626', '#ffa646', '#ffd68c'];
const rgb = (hex) => [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));

/** How hot coal is, 0 to 1, in quickly and out slowly. at is a part of the whole loop. */
export function breath(at) {
    const t = ((at % 1) + 1) % 1, first = t < 0.45, p = first ? t / 0.45 : (t - 0.45) / 0.55;
    const swell = p < 0.36 ? 0.5 - 0.5 * Math.cos((p / 0.36) * Math.PI) : 0.5 + 0.5 * Math.cos(((p - 0.36) / 0.64) * Math.PI);
    return swell * (first ? 1 : 0.66);
}

/**
 * Embers in a picture.
 *
 * @param spots [x, y, hot, later]: how hot each gets, up to 1, and how much later it breathes, a part of the loop.
 *     One that gets no warmer than nothing at some moment lets the picture behind it show
 * @param low how hot they are at the end of a breath, a part of their hottest
 */
export function embers(size, spots, { low = 0.3, ramp = COAL } = {}) {
    const { frames } = BREATH, out = new Uint8ClampedArray(size * size * frames * 4), colors = ramp.map(rgb);
    const step = (hot) => Math.min(colors.length - 1, Math.floor(hot * colors.length));
    for (const [x, y, hot, later = 0, least = low] of spots) {
        let before = null;
        for (let f = 0; f <= frames; f++) {
            const heat = hot * (least + (1 - least) * breath(f / frames - later)), now = heat > 0 ? step(heat) : -1;
            // More than two steps at once would look like a lamp that is switched.
            if (before !== null && Math.abs(now - before) > 2) throw new Error(`the ember at ${x}, ${y} blinks: ${before} to ${now}`);
            before = now;
            if (now >= 0 && f < frames) out.set([...colors[now], SHINES], ((f * size + y) * size + x) * 4);
        }
    }
    return { size, frames, pixels: out };
}

/**
 * Writes the frames as textures/item/<name>_moving.png and what the game needs to know as moving/item/<name>.json.
 *
 * @param assets the folder of a mod's assets, whose name is its ID
 */
export function save(assets, name, { size, frames, pixels }) {
    const id = `${path.basename(assets)}:item/${name}`;
    const write = (file, data) => {
        fs.mkdirSync(path.dirname(path.join(assets, file)), { recursive: true });
        fs.writeFileSync(path.join(assets, file), data);
    };
    write(`textures/item/${name}_moving.png`, encode(size, size * frames, pixels));
    write(`moving/item/${name}.json`, JSON.stringify({ still: id, loops: [{ frames: `${id}_moving`, millis: BREATH.millis }] }, null, 2) + '\n');
}

/**
 * A small flame on a wick, for blocks: frames for the game's own .mcmeta, one under another, the flame in the upper
 * left corner of each. It leans, stretches and now and then lets its tip go. The end joins the beginning.
 *
 * @param wide an odd number of pixels
 */
export function flame(wide, high, frames = 40, size = 16) {
    const out = new Uint8ClampedArray(size * size * frames * 4);
    const colors = ['#b43a14', '#ee7626', '#ffb04a', '#fff0b8'].map(rgb), middle = (wide - 1) / 2;
    for (let f = 0; f < frames; f++) {
        const t = (f / frames) * 2 * Math.PI, set = (x, y, c) => out.set([...colors[c], 255], ((f * size + y) * size + x) * 4);
        const tall = high * (0.85 + 0.08 * Math.sin(2 * t) + 0.06 * Math.sin(5 * t + 1) + 0.04 * Math.sin(9 * t + 4));
        const lean = 0.8 * Math.sin(3 * t + 2) + 0.45 * Math.sin(7 * t);
        for (let y = 0; y < high; y++) {
            for (let x = 0; x < wide; x++) {
                // Up from the wick, 0 to 1, and out from the flame's middle line.
                const up = (y + 0.5) / tall, off = Math.abs(x - middle - lean * up * up);
                const half = (wide / 2) * (up < 0.34 ? 0.5 + 1.1 * up : 0.88 * Math.max(0, (1 - up) / 0.66) ** 0.8);
                if (up > 1 || off > half) continue;
                const heat = (1 - (off / (half + 0.35)) ** 2) * (1.12 - 0.72 * up);
                set(x, high - 1 - y, y === 0 ? (off < 0.6 ? 2 : 0) : heat > 0.7 ? 3 : heat > 0.42 ? 2 : heat > 0.14 ? 1 : 0);
            }
        }
        // Twice in a loop, at no regular distance, the tip tears off, rises and goes out.
        for (const [from, side] of [[0.18, 1], [0.61, -1]]) {
            const p = (f / frames - from) * 6;
            const y = Math.round(high * (0.86 + 0.3 * p)) - 1, x = Math.round(middle + side * (0.4 + p));
            if (p >= 0 && p < 0.75 && y < high) set(x, high - 1 - y, p < 0.35 ? 1 : 0);
        }
    }
    return { size, frames, pixels: out };
}

/** Writes a block's frames, which the game itself moves on every so many ticks. */
export function saveBlock(assets, name, { size, frames, pixels }, ticks) {
    const file = path.join(assets, `textures/block/${name}.png`);
    fs.writeFileSync(file, encode(size, size * frames, pixels));
    fs.writeFileSync(`${file}.mcmeta`, `${JSON.stringify({ animation: { frametime: ticks } })}\n`);
}

/** Faces with these textures shine in the dark, in the block and in its item. */
export function saveShines(assets, name, textures) {
    for (const kind of ['block', 'item']) {
        const file = path.join(assets, `moving/${kind}/${name}.json`);
        fs.mkdirSync(path.dirname(file), { recursive: true });
        fs.writeFileSync(file, `${JSON.stringify({ shines: textures }, null, 2)}\n`);
    }
}
