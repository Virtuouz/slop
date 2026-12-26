// The skin of the horse that Bula's trim calls, for the game's own horse model (64 by 64). Everything is
// drawn here, nothing comes from the game's skins. `node pale_horse.mjs` writes it into the mod.
import { writeFileSync } from 'node:fs';
import { png } from '../../mob-affixes/art/scripts/lib.mjs';

const SIZE = 64, skin = new Uint8Array(SIZE * SIZE * 4);
const BONE = [222, 220, 210], SHADE = [150, 148, 146], DARK = [44, 40, 46], GOLD = [214, 168, 72], CLOTH = [58, 44, 62];
const mix = (a, b, t) => a.map((c, i) => c + (b[i] - c) * t);
// The same every time: no chance in it.
const grain = (x, y) => { const n = Math.sin(x * 127.1 + y * 311.7) * 43758.5; return (n - Math.floor(n)) * 2 - 1; };

function dot(x, y, color, alpha = 255) {
    const g = alpha ? grain(x, y) * 7 : 0;
    skin.set([...color.map(c => Math.max(0, Math.min(255, Math.round(c + g)))), alpha], (y * SIZE + x) * 4);
}

/** The six faces of a box as the game unfolds it. paint(face, x, y, w, h) gives a color, or null for a hole. */
function box(u, v, w, h, d, paint) {
    const faces = { right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h], top: [u + d, v, w, d], bottom: [u + d + w, v, w, d] };
    for (const [face, [x0, y0, fw, fh]] of Object.entries(faces))
        for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
            // Both sides alike: x counts from the horse's front.
            const color = paint(face, face === 'right' ? fw - 1 - x : x, y, fw, fh);
            dot(x0 + x, y0 + y, color ?? [0, 0, 0], color ? 255 : 0);
        }
}
const side = face => face === 'left' || face === 'right';
const hide = (y, h) => mix(BONE, SHADE, Math.min(1, y / h) ** 1.6);

// The body: hollow flanks with ribs behind the shoulder.
box(0, 32, 10, 10, 22, (face, x, y, w, h) => {
    if (face === 'bottom') return SHADE;
    if (face === 'top') return x > 3 && x < 6 ? mix(BONE, SHADE, y % 2 ? 0.65 : 0.25) : BONE;
    const rib = side(face) && x > 5 && x < 16 && y > 2 && y < 9 && (x + (y >> 2)) % 3 === 0;
    return rib ? mix(SHADE, DARK, 0.5) : hide(y, h);
});
box(0, 35, 4, 12, 7, (face, x, y, w, h) => side(face) && (x + y) % 5 === 0 ? mix(BONE, SHADE, 0.6) : hide(h - y, h * 1.6));
box(0, 13, 6, 5, 7, (face, x, y) => {
    if (side(face) && x > 0 && x < 4 && y > 0 && y < 4) return x === 2 && y === 2 ? GOLD : DARK;
    if (face === 'top' && y > 2) return x > 1 && x < 4 ? GOLD : BONE;
    return side(face) && y === 4 ? SHADE : BONE;
});
box(0, 25, 4, 5, 5, (face, x, y) => {
    if (face === 'front') return y === 1 && (x === 0 || x === 3) ? DARK : y === 3 ? DARK : BONE;
    // Teeth without lips.
    return side(face) && y === 3 ? (x % 2 ? DARK : BONE) : side(face) && y === 4 ? SHADE : BONE;
});
box(19, 16, 2, 3, 1, face => face === 'front' ? mix(BONE, DARK, 0.6) : BONE);
// Hair in strands that end where they like.
const strand = (x, y, h) => y > h - 1 - Math.floor((grain(x, 3) + 1) * 3) ? null : mix([236, 236, 232], SHADE, (x * 5 + y) % 4 === 0 ? 0.7 : 0.1);
box(56, 36, 2, 16, 2, (face, x, y, w, h) => face === 'top' || face === 'bottom' ? BONE : mix([236, 236, 232], SHADE, (x + y) % 3 === 0 ? 0.7 : 0.1));
box(42, 36, 3, 14, 4, (face, x, y, w, h) => face === 'bottom' ? null : face === 'top' ? BONE : strand(x + (side(face) ? 7 : 0), y, h));
box(48, 21, 4, 11, 4, (face, x, y) => face === 'bottom' ? DARK : face === 'top' ? BONE : y > 8 ? DARK : y === 8 ? GOLD : y > 3 && y < 6 ? SHADE : hide(y, 11));

// A dark cloth with a golden hem, and a thin bridle.
box(26, 0, 10, 9, 9, (face, x, y, w, h) => {
    if (face === 'bottom') return null;
    if (face === 'top') return y === 0 || y === h - 1 ? GOLD : CLOTH;
    if (!side(face)) return y < 3 ? CLOTH : null;
    const end = 6 + (x % 3 === 1 ? 1 : 0);
    return y > end ? null : y === end || x === 0 || x === w - 1 ? GOLD : CLOTH;
});
box(1, 1, 6, 5, 6, (face, x, y) => side(face) && x === 4 || face === 'top' && y === 1 ? GOLD : null);
box(19, 0, 4, 5, 2, (face, x, y) => side(face) || face === 'front' || face === 'top' ? (y === 1 ? GOLD : null) : null);
box(29, 5, 1, 2, 2, () => GOLD);
for (let x = 32; x < 64; x++) for (let y = 18; y < 21; y++) if (y === 19) dot(x, y, GOLD);

const folder = new URL('../src/main/resources/assets/slop_armor/textures/entity/', import.meta.url);
writeFileSync(new URL('pale_horse.png', folder), png(SIZE, SIZE, skin));
