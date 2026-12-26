// How gem items look, for weapons and for armor: a cut stone in dark metal, 16 by 16. Used by gems.mjs
// here and in the armor's art folder.

const bright = [1.3, 1.1, 0.8, 0.55, 0.5, 0.6, 0.95, 1.45];
// Light on a warm stone is warm.
const light = ([r, , b]) => r > b ? [255, 232, 176] : [255, 255, 255];
const shade = (color, by) => color.map((c, i) => Math.round(Math.min(255, by <= 1 ? c * by : c + (light(color)[i] - c) * (by - 1))));
// What shows inside, from dark to light.
const tones = { 1: 0.42, 2: 0.72, 3: 0.9, 4: 1.2, 5: 1.65 };

/**
 * @param hex the stone's color, as in its file
 * @param right the right half of its outline: four corners from the top down, from -1 to 1
 * @param inside eight rows of eight numbers, 1 to 5
 * @param claws the sides that have one, from 0 at the top round to the right. Armor's gems are held
 *     at the corners, weapons' at the top, the bottom and both sides
 * @return [r, g, b, a] for 16 times 16 pixels
 */
export function stone(hex, right, inside, claws) {
    const color = [1, 3, 5].map((at) => parseInt(hex.slice(at, at + 2), 16));
    const left = right.map(([x, y]) => [-x, y]);
    const ring = [left[0], ...right, ...left.slice(1).reverse()];
    // How far out a point is, 1 on the edge, and the side it belongs to.
    const where = (x, y) => {
        let far = 0, side = 0;
        for (let i = 0; i < 8; i++) {
            const [ax, ay] = ring[i], [bx, by] = ring[(i + 1) % 8];
            const nx = by - ay, ny = ax - bx;
            const at = (x * nx + y * ny) / (ax * nx + ay * ny);
            if (at > far) [far, side] = [at, i];
        }
        return { far, side };
    };
    const colors = Buffer.alloc(16 * 16 * 4);
    const set = (x, y, c) => colors.set([...c, 255], (y * 16 + x) * 4);
    for (let y = 0; y < 16; y++) {
        for (let x = 0; x < 16; x++) {
            const at = (dx, dy) => where((x + dx - 7.5) / 7.9, (y + dy - 7.5) / 7.9);
            const { far, side } = at(0, 0);
            if (far > 1) continue;
            const edge = [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([dx, dy]) => at(dx, dy).far > 1);
            if (edge) set(x, y, side === 0 || side === 7 ? [84, 82, 94] : [40, 38, 46]);
            else if (far > 0.56) set(x, y, shade(color, bright[side] + ((side + (far > 0.76)) % 2 ? 0.1 : -0.06)));
            else set(x, y, shade(color, tones[inside[y - 4]?.[x - 4] || 2]));
        }
    }
    for (const i of claws) {
        const [ax, ay] = ring[i], [bx, by] = ring[(i + 1) % 8];
        // A flat side's middle lies between two pixels, so its claw is two wide.
        const wide = i % 2 ? [0] : i % 4 ? [[0, -0.5], [0, 0.5]] : [[-0.5, 0], [0.5, 0]];
        for (const part of [0.94, 0.8]) {
            for (const w of wide) {
                const [dx, dy] = w || [0, 0];
                const x = Math.round(7.5 + (ax + bx) / 2 * part * 7.9 + dx), y = Math.round(7.5 + (ay + by) / 2 * part * 7.9 + dy);
                set(x, y, part > 0.9 ? [118, 118, 128] : [176, 176, 188]);
            }
        }
    }
    return colors;
}
