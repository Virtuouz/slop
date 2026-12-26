// What the benches of all gear mods are drawn with: colors, materials, boxes and the screen's
// layout. They are plain smith's benches, whatever kind of gear lies on them.
import fs from 'node:fs';
import path from 'node:path';
import { encode } from './canvas.mjs';

export const wood = [66, 46, 33], woodDark = [37, 26, 20], woodLight = [92, 66, 46];
export const iron = [66, 68, 75], ironDark = [38, 39, 45], ironLight = [112, 115, 124];
export const steel = [142, 147, 156], steelDark = [98, 102, 112], steelLight = [190, 195, 202];
export const leather = [112, 70, 42], leatherDark = [72, 44, 28], leatherLight = [146, 98, 60];
export const brass = [168, 128, 62], brassDark = [112, 82, 40], brassLight = [214, 178, 100];
export const stone = [84, 84, 86], stoneDark = [54, 54, 58], stoneLight = [108, 108, 110];
const thread = [178, 146, 102];

/** A bench's files under a mod's assets. The noise is the same every run. */
export function bench(assets, seed) {
    const random = () => {
        seed = (seed * 1103515245 + 12345) % 2147483648;
        return seed / 2147483648;
    };
    const write = (name, data) => {
        const file = path.join(assets, name);
        fs.mkdirSync(path.dirname(file), { recursive: true });
        fs.writeFileSync(file, data);
    };

    function image(width, height) {
        const pixels = new Uint8ClampedArray(width * height * 4);
        const set = (x, y, [r, g, b]) => pixels.set([r, g, b, 255], (y * width + x) * 4);
        const rect = (x, y, w, h, color, noise = 0) => {
            for (let j = y; j < y + h; j++) {
                for (let i = x; i < x + w; i++) {
                    const n = Math.round((random() - 0.5) * noise);
                    set(i, j, color.map((c) => c + n));
                }
            }
        };
        /** Boards along x, each a little different, with long grain. */
        const boards = (x, y, w, h, tall) => {
            for (let top = y; top < y + h; top += tall) {
                const shade = Math.round((random() - 0.5) * 12);
                const board = wood.map((c) => c + shade);
                const rows = Math.min(tall, y + h - top);
                rect(x, top, w, rows, board, 6);
                for (let n = 0; n < (w * rows) / 14; n++) {
                    const from = Math.floor(random() * w), length = 2 + Math.floor(random() * 5);
                    const row = top + Math.floor(random() * rows);
                    const grain = random() < 0.6 ? [-13, -11, -9] : [12, 9, 7];
                    for (let i = from; i < Math.min(w, from + length); i++) set(x + i, row, board.map((c, k) => c + grain[k]));
                }
                rect(x, top + rows - 1, w, 1, woodDark, 6);
            }
        };
        /** An iron plate with a rivet in it. */
        const plate = (x, y, w, h, rivets) => {
            rect(x, y, w, h, iron, 8);
            rect(x, y, w, 1, ironLight, 8);
            rect(x, y + h - 1, w, 1, ironDark, 6);
            for (const [i, j] of rivets) set(x + i, y + j, steel);
        };
        const stitches = (x, y, w) => {
            for (let i = 0; i < w; i++) set(x + i, y, i % 4 < 2 ? thread : leatherDark);
        };
        return { set, rect, boards, plate, stitches, save: (name) => write(`textures/${name}.png`, encode(width, height, pixels)) };
    }

    /** The textures both benches have. */
    function materials(prefix) {
        const plain = (name, paint) => {
            const t = image(16, 16);
            paint(t);
            t.save(`block/${prefix}_${name}`);
        };
        plain('wood', (t) => t.boards(0, 0, 16, 16, 4));
        // Upright grain, for legs and posts.
        plain('post', (t) => {
            t.rect(0, 0, 16, 16, wood, 8);
            for (let x = 0; x < 16; x++) {
                const from = Math.floor(random() * 10), color = x % 3 === 0 ? woodDark : x % 3 === 1 ? woodLight : wood;
                t.rect(x, from, 1, 6, color, 8);
            }
        });
        plain('iron', (t) => {
            t.rect(0, 0, 16, 16, iron, 12);
            for (let n = 0; n < 14; n++) t.set(Math.floor(random() * 16), Math.floor(random() * 16), n % 2 ? ironLight : ironDark);
        });
        plain('steel', (t) => {
            t.rect(0, 0, 16, 16, steel, 10);
            for (let i = 0; i < 16; i++) if (i % 4 !== 3) t.set(i, (i * 5) % 16, steelLight);
            for (let i = 0; i < 16; i += 2) t.set(i, (i * 7 + 3) % 16, steelDark);
        });
        plain('leather', (t) => {
            t.rect(0, 0, 16, 16, leather, 12);
            for (let n = 0; n < 18; n++) t.set(Math.floor(random() * 16), Math.floor(random() * 16), n % 3 ? leatherDark : leatherLight);
        });
        plain('brass', (t) => {
            t.rect(0, 0, 16, 16, brass, 14);
            for (let i = 0; i < 16; i++) t.set(i, (i * 5) % 16, i % 2 ? brassLight : brassDark);
        });
    }

    const elements = [];
    /** A box whose faces show the part of the texture they lie on. */
    const box = (texture, from, to, more = {}) => {
        const [x0, y0, z0] = from, [x1, y1, z1] = to;
        const wrap = (a, b) => (b > 16 ? [16 - (b - a), 16] : a < 0 ? [0, b - a] : [a, b]);
        const face = (u0, u1, v0, v1, t = texture) => {
            const [a, b] = wrap(u0, u1), [c, d] = wrap(v0, v1);
            return { uv: [a, c, b, d], texture: `#${t}` };
        };
        elements.push({
            from, to, ...(more.rotation ? { rotation: more.rotation } : {}), ...(more.bright ? { shade: false } : {}),
            faces: {
                north: face(16 - x1, 16 - x0, 16 - y1, 16 - y0),
                south: face(x0, x1, 16 - y1, 16 - y0),
                west: face(z0, z1, 16 - y1, 16 - y0),
                east: face(16 - z1, 16 - z0, 16 - y1, 16 - y0),
                up: face(x0, x1, z0, z1, more.up ?? texture),
                down: face(x0, x1, 16 - z1, 16 - z0, more.down ?? texture),
            },
        });
    };
    /** Two upright panes that cross, for what is no box, such as a flame. They show the texture's corner from 0, 0. */
    const cross = (texture, [x, y, z], [wide, high], [u, v]) => {
        const side = { uv: [0, 0, u, v], texture: `#${texture}` };
        for (const angle of [45, -45]) elements.push({
            from: [x - wide / 2, y, z], to: [x + wide / 2, y + high, z], rotation: { origin: [x, y, z], axis: 'y', angle }, shade: false,
            faces: { north: side, south: side },
        });
    };
    const turn = (axis, angle, origin) => ({ rotation: { origin, axis, angle } });
    const model = (name, textures, particle) => {
        const round = (key, value) => (typeof value === 'number' ? Math.round(value * 1000) / 1000 : value);
        write(`models/block/${name}.json`, `${JSON.stringify({
            parent: 'minecraft:block/block',
            textures: { particle: textures[particle], ...textures },
            elements,
        }, round, 2)}\n`);
    };

    /**
     * The screen, 176 by 214 in the corner of a 256 square. Places are those of every bench.
     *
     * @param frame paints the frame and the ground, before the slots
     * @param marks pictures for the item, the material and the part slot, ten wide
     */
    function screen(name, colors, frame, marks) {
        const t = image(256, 256);
        const w = 176, h = 214;
        frame(t, w, h);
        const slot = (x, y) => {
            t.rect(x - 1, y - 1, 18, 18, [16, 14, 14]);
            t.rect(x, y, 17, 17, colors.edge);
            t.rect(x, y, 16, 16, colors.slot, 4);
        };
        [20, 40, 60].forEach((y, i) => {
            slot(15, y);
            marks[i].forEach((row, j) => [...row].forEach((c, k) => c === '#' && t.set(18 + k, y + 3 + j, colors.mark)));
        });
        for (let row = 0; row < 3; row++) for (let c = 0; c < 9; c++) slot(8 + c * 18, 132 + row * 18);
        for (let c = 0; c < 9; c++) slot(8 + c * 18, 190);
        // The list and the line that says what will happen.
        t.rect(41, 33, 129, 58, [19, 16, 15], 3);
        t.rect(7, 93, w - 14, 22, [21, 18, 17], 3);
        t.save(`gui/${name}`);
    }
    return { image, materials, box, cross, turn, model, screen };
}

export const ingot = ['..........', '..........', '..######..', '.#......#.', '.#......#.', '#........#', '#........#', '##########', '..........'];
export const gem = ['..######..', '.#..##..#.', '#..#..#..#', '##########', '.#..##..#.', '..#.##.#..', '...####...', '....##....'];
