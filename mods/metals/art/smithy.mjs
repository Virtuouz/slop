// Placeholders for the smithing hammer and the sparks at the anvil, until both are drawn. Run by draw.mjs.
import { encode } from '../../weapons/art/canvas.mjs';

// From dark to shine.
const COLORS = {
    wood: ['#1f140c', '#3f2a18', '#5d4126', '#7b5936', '#97724a'],
    steel: ['#0f151b', '#2e3a45', '#4c5c69', '#738794', '#a9bcc4'],
    silver: ['#1d2036', '#565d86', '#8d97bf', '#c5cee8', '#ffffff'],
};

function picture() {
    const pixels = new Uint8ClampedArray(16 * 16 * 4);
    const set = (x, y, color, shade) => pixels.set([...[1, 3, 5].map((i) => parseInt(COLORS[color][shade].slice(i, i + 2), 16)), 255], (y * 16 + x) * 4);
    return { set, png: () => encode(16, 16, pixels) };
}

/** The sides of a small model: the handle, a side of the head, and one of its two faces. */
export function hammer() {
    const p = picture();
    for (let y = 0; y < 12; y++) for (let x = 0; x < 2; x++) p.set(x, y, 'wood', y > 7 ? 1 + ((x + y) % 2) : 3 - x);
    for (let y = 0; y < 5; y++) for (let x = 0; x < 9; x++) {
        const rim = x < 2 || x > 6;
        p.set(3 + x, y, 'steel', y === 0 ? 4 : y === 4 ? 1 : rim ? 3 : 2);
    }
    for (let y = 0; y < 5; y++) for (let x = 0; x < 5; x++) {
        p.set(3 + x, 6 + y, 'steel', x % 4 === 0 || y % 4 === 0 ? 2 : (x + y) % 3 ? 4 : 3);
    }
    return p;
}

export function spark() {
    const p = picture();
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) if (Math.hypot(x - 7.5, y - 7.5) < 6) p.set(x, y, 'silver', 4);
    return p;
}
