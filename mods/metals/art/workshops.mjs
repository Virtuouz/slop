// The three workshops as block models: the furnace fired from the Nether, cold and working, and two anvils.
// Run by draw.mjs. The front is north, as in the game's own furnace.
import fs from 'node:fs';
import path from 'node:path';
import { bench } from '../../weapons/art/bench.mjs';
import { encode } from '../../weapons/art/canvas.mjs';
import { metals } from './metals.mjs';
import { seeded, tone } from './matter.mjs';
import { noise, out, picture } from './relief.mjs';

const TAU = 2 * Math.PI;
const hex = (list) => ({ ramp: list.map((h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16))) });
const masonry = hex(['#0E090D', '#1C1419', '#2C2027', '#3D2E35', '#504047', '#66545A', '#837075']), brick = hex(['#100607', '#220C0F', '#36151A', '#4B1F23', '#62302F', '#7D4641', '#9C625A']);
const wood = hex(['#140D09', '#251911', '#3A2719', '#503824', '#694B30', '#846242', '#A27E5A']), ash = hex(['#0B090C', '#18151A', '#2C282E', '#4A454B', '#6E686D', '#938C90']);
const chain = hex(['#08080C', '#15141B', '#27262F', '#3E3D49', '#5C5B68', '#7F7E8B', '#A9A8B3']);
const heat = hex(['#2A0C10', '#4E1210', '#86200F', '#C2410F', '#EE7A1E', '#FFB348', '#FFE39A']).ramp;

/** Stones in courses, hewn by hand: each with its own height, its chips, soot in the joints. */
const courses = (m, tall, wide, seed) => {
    const r = seeded(seed, 4), n = noise(r, 4), fine = [...Array(256)].map(() => r()), own = [...Array(40)].map(() => r() - 0.5);
    return out([picture((x, y) => {
        const row = Math.floor(y / tall), at = (x + (row % 2) * (wide >> 1)) % wide, i = Math.floor(((x + (row % 2) * (wide >> 1)) % 16) / wide), j = y % tall, chip = n(x, y);
        const joint = j === tall - 1 || at === wide - 1;
        if (joint) return tone(m, 0.3 + chip * 0.9);
        return tone(m, 2.9 + own[row * 5 + i] * 1.3 + (j === 0 ? 0.9 : 0) + (at === 0 ? 0.5 : 0) - (at === wide - 2 || j === tall - 2 ? 0.7 : 0) + (chip - 0.5) * 1.8 + (fine[y * 16 + x] - 0.5) * 0.9 - (chip < 0.24 ? 1 : 0));
    })]);
};
/** Forged metal, drawn out along x: long marks of the hammer, and pits. */
const wrought = (m, seed, rest = 3) => {
    const r = seeded(seed, 7), n = noise(r, 8), k = noise(r, 4), pit = [...Array(256)].map(() => r());
    return out([picture((x, y) => { const q = (y + n(x, y) * 5) % 4; return tone(m, rest + (q < 1 ? 0.8 : q < 2 ? 0.2 : q < 3 ? -0.6 : -0.1) + (k(x, y) - 0.5) * 1.3 - (pit[y * 16 + x] < 0.05 ? 1.4 : 0)); })]);
};
/** A face that ten thousand blows have polished in the middle, with their marks. */
const worn = (m, seed) => {
    const r = seeded(seed, 9), n = noise(r, 4), marks = [...Array(9)].map(() => [3 + r() * 10, 2 + r() * 12, 1 + r() * 1.1]);
    return out([picture((x, y) => {
        const d = Math.hypot((x - 7.5) / 1.2, y - 7.5), hit = marks.reduce((v, [a, b, s]) => { const u = Math.hypot(x + 0.5 - a, y + 0.5 - b); return u < s ? (x - a + y - b < 0 ? -0.7 : 0.5) : v; }, 0);
        return tone(m, 4.7 - d * 0.2 + (n(x, y) - 0.5) * 1.1 + hit);
    })]);
};
/** Two thick courses of metal, welded, with a seam that never closed. */
const slabs = (m) => { const f = noise(seeded(5, 5), 4), g = noise(seeded(6, 5), 8); return out([picture((x, y) => { const j = y % 8, s = y < 8 ? 5 : 11, w = Math.round((g(x, y) - 0.5) * 2); return tone(m, j === 7 ? 0.5 : x === s + w ? 0.8 : 2.8 + (j === 0 ? 1.5 : 0) + (x === s + w + 1 ? 0.8 : 0) + (f(x, y) - 0.5) * 2.2 - j * 0.12); })]); };
const grain = () => { const n = noise(seeded(2, 6), 4), k = noise(seeded(3, 6), 8); return out([picture((x, y) => { const q = (x + (k(x, y) - 0.5) * 3 + 16) % 4; return tone(wood, 2.9 + (q < 1 ? -1.7 : q < 2 ? 0.9 : 0) + (n(x, y) - 0.5) * 1.6); })]); };
const endGrain = () => { const n = noise(seeded(4, 6), 4); return out([picture((x, y) => { const d = Math.hypot(x - 7.2, y - 7.8) + (n(x, y) - 0.5) * 1.2; return tone(wood, d > 6.8 ? 1 : 3.6 + 1.1 * Math.sin(d * 2.4) - d * 0.12); })]); };

/** What is behind the bars when it works. It never stands still: it rises, turns over and sinks. The end joins the beginning. */
function churn(frames = 32) {
    const out = new Uint8ClampedArray(16 * 16 * 4 * frames);
    for (let f = 0; f < frames; f++) for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
        const t = (f / frames) * TAU, a = (x / 16) * TAU, b = (y / 16) * TAU;
        const v = Math.sin(2 * a + 1.3 * Math.sin(b + t) + 0.6) * 0.5 + Math.sin(2 * b + 2 * t + 1.5 * Math.sin(a - t)) * 0.6 + 0.35 * Math.sin(3 * a - 3 * b - t) + (y - 7) * 0.05;
        out.set([...heat[Math.max(0, Math.min(6, Math.floor(3 + v * 2.5)))], 255], ((f * 16 + y) * 16 + x) * 4);
    }
    return { width: 16, height: 16 * frames, pixels: out, png: () => encode(16, 16 * frames, out) };
}
/** The cold hearth: a heap of ash, and bones that didn't burn. */
const cold = () => { const n = noise(seeded(7, 7), 4), bone = [[3, 11, 7, 12], [9, 13, 13, 11]]; return out([picture((x, y) => {
    for (const [a, b, c, d] of bone) { const t = (x - a) / (c - a), v = b + (d - b) * t; if (t >= 0 && t <= 1 && Math.abs(y - v) < (t < 0.2 || t > 0.8 ? 1 : 0.6)) return y < v ? [186, 174, 152] : [128, 116, 100]; }
    const top = 8.5 + n(x, 3) * 3; return tone(ash, y < top - 1 ? 0.4 + y * 0.06 : y < top ? 3.4 : 2.4 + (n(x, y) - 0.5) * 2.6);
})]); };

export function workshops(assets) {
    const put = (name, png, ticks) => {
        const file = path.join(assets, `textures/block/${name}.png`);
        fs.mkdirSync(path.dirname(file), { recursive: true });
        fs.writeFileSync(file, png);
        if (ticks) fs.writeFileSync(`${file}.mcmeta`, `${JSON.stringify({ animation: { frametime: ticks } })}\n`);
    };
    for (const [name, p] of Object.entries({
        kiln_stone: courses(masonry, 5, 8, 1), kiln_brick: courses(brick, 4, 8, 2), kiln_bronze: wrought(metals.bronze, 3, 2.7), kiln_iron: wrought(chain, 4, 2.5), kiln_cold: cold(),
        steel_anvil_side: wrought(metals.steel, 5, 2.7), steel_anvil_top: worn(metals.steel, 6), anvil_wood: grain(), anvil_wood_end: endGrain(),
        netherite_anvil_side: slabs(metals.netherite), netherite_anvil_top: worn(metals.netherite, 8), anvil_chain: wrought(chain, 9, 3.2),
    })) put(name, p.png());
    put('kiln_lit', churn().png(), 3);
    const tex = (names) => Object.fromEntries(Object.entries(names).map(([k, v]) => [k, `slop_metals:block/${v}`]));

    for (const lit of [false, true]) {
        const { box, model, turn } = bench(assets, 1), bright = lit ? { bright: 1 } : {};
        // A foot, a belly and a shoulder of masonry: it leans in towards the top like something that crouches.
        box('stone', [0, 0, 0], [16, 3, 16]);
        box('stone', [1, 3, 3], [3.5, 11, 15]);
        box('stone', [12.5, 3, 3], [15, 11, 15]);
        box('stone', [3.5, 3, 12], [12.5, 11, 15]);
        box('brick', [1, 11, 2], [15, 14, 15]);
        box('brick', [3, 14, 4], [13, 16, 14]);
        // The hearth goes deep into it.
        box('fire', [3.5, 3, 11.5], [12.5, 11, 12], bright);
        box('fire', [3.5, 3, 4], [12.5, 3.6, 11.5], bright);
        box('fire', [3.5, 3, 4.2], [3.7, 11, 11.5], bright);
        box('fire', [12.3, 3, 4.2], [12.5, 11, 11.5], bright);
        // An arch, and bars like ribs that keep in what is behind them.
        for (const s of [0, 1]) {
            const X = (a, b) => (s ? [16 - b, 16 - a] : [a, b]), at = (a, b, y0, y1, z0, z1) => { const [p, q] = X(a, b); return [[p, y0, z0], [q, y1, z1]]; };
            box('brick', ...at(1, 3.6, 3, 9.5, 1.5, 3.4));
            box('brick', ...at(2, 5, 9, 11.2, 1.5, 3.4));
            box('brick', ...at(4.4, 8, 10.2, 11.2, 1.5, 3.4));
            for (const [x, tall] of [[4.6, 9.4], [6.6, 10.2]]) box('iron', ...at(x, x + 0.9, 3, tall, 2, 2.9));
            // Teeth that hang from the arch, between the bars.
            for (const [x, low] of [[3.7, 8.2], [5.7, 7.9]]) { box('iron', ...at(x, x + 0.8, low + 1, 10.4, 1.3, 2.1)); box('iron', ...at(x + 0.2, x + 0.6, low, low + 1, 1.5, 1.9)); }
            // Bronze feet and bands that hold the stones together.
            box('bronze', ...at(-0.4, 2.2, 0, 4, -0.4, 2.2));
            box('bronze', ...at(-0.4, 2.2, 0, 4, 13.8, 16.4));
            box('bronze', ...at(0.6, 1.4, 5.6, 7, 3.2, 15.4));
            // Horns of iron beside the flue.
            const [p, q] = X(1.6, 3.4);
            box('iron', [p, 13.4, 6.4], [q, 18, 8.2], turn('z', s ? -22.5 : 22.5, [s ? 13.5 : 2.5, 14, 7.3]));
        }
        box('bronze', [2.4, 5.2, 1.7], [13.6, 6, 2.4]);
        // A heavy brow over it.
        box('stone', [2.6, 11.2, 0.4], [13.4, 12.2, 2.4]);
        box('stone', [1.6, 11.8, 0.9], [14.4, 13.2, 2.4]);
        box('bronze', [0.6, 12, 1.6], [15.4, 13, 15.4]);
        // The flue, open on top.
        for (const [a, b] of [[[4.5, 16, 5.5], [11.5, 19.5, 7]], [[4.5, 16, 11], [11.5, 19.5, 12.5]], [[4.5, 16, 7], [6, 19.5, 11]], [[10, 16, 7], [11.5, 19.5, 11]]]) box('stone', a, b);
        box('fire', [6, 16, 7], [10, 17, 11], bright);
        box('bronze', [4, 18, 5], [12, 18.8, 5.6]);
        box('bronze', [4, 18, 12.4], [12, 18.8, 13]);
        box('bronze', [4, 18, 5.6], [4.6, 18.8, 12.4]);
        box('bronze', [11.4, 18, 5.6], [12, 18.8, 12.4]);
        model(`nether_fired_furnace${lit ? '_on' : ''}`, tex({ stone: 'kiln_stone', brick: 'kiln_brick', bronze: 'kiln_bronze', iron: 'kiln_iron', fire: lit ? 'kiln_lit' : 'kiln_cold' }), 'stone');
    }
    {
        const { box, model } = bench(assets, 2);
        // A stump bound with steel, and on it an anvil with one long horn.
        box('wood', [2.5, 0, 2.5], [13.5, 6, 13.5], { up: 'end', down: 'end' });
        for (const y of [0.8, 4]) box('steel', [2, y, 2], [14, y + 1.2, 14]);
        box('steel', [4, 6, 3.5], [12, 7.5, 12.5]);
        box('steel', [5.5, 7.5, 4.5], [10.5, 12, 11.5]);
        box('steel', [4.5, 12, 1.5], [11.5, 13, 13]);
        // Its face is as high as the block, as whatever is forged lies on top of that.
        box('steel', [4, 13, 0.5], [12, 16, 13.5], { up: 'top' });
        // The horn runs out to a point.
        box('steel', [4.8, 13.4, 13.5], [11.2, 15.8, 15.2], { up: 'top' });
        box('steel', [5.8, 13.9, 15.2], [10.2, 15.6, 16.8], { up: 'top' });
        box('steel', [6.9, 14.5, 16.8], [9.1, 15.5, 18.4], { up: 'top' });
        // The heel, a step lower, and a hole for a chisel.
        box('steel', [5, 13.5, -1], [11, 15.2, 0.5], { up: 'top' });
        box('dark', [7, 15.9, 1.6], [8.6, 16.03, 3.2]);
        model('steel_anvil', tex({ steel: 'steel_anvil_side', top: 'steel_anvil_top', wood: 'anvil_wood', end: 'anvil_wood_end', dark: 'anvil_chain' }), 'steel');
    }
    {
        const { box, model } = bench(assets, 3);
        // One block on another, square and far too heavy, chained down to a stone so that it stays in this world.
        box('stone', [0, 0, 0], [16, 3, 16]);
        box('metal', [2, 3, 1.5], [14, 5.5, 14.5]);
        box('metal', [4.5, 5.5, 3], [11.5, 10, 13]);
        box('metal', [3, 10, 0.5], [13, 11.5, 15.5]);
        // In three parts: a side longer than 16 would read past the edge of its texture.
        for (const [a, b] of [[-1, 0], [0, 16], [16, 17]]) box('metal', [2, 11.5, a], [14, 16, b], a ? {} : { up: 'top' });
        // Two square horns, turned down at the ends like the head of a ram.
        for (const s of [0, 1]) {
            const Z = (a, b) => (s ? [16 - b, 16 - a] : [a, b]), at = (x0, x1, y0, y1, a, b) => { const [p, q] = Z(a, b); return [[x0, y0, p], [x1, y1, q]]; };
            box('metal', ...at(4, 12, 12, 15.4, -2.6, -1), { up: 'top' });
            box('metal', ...at(5.2, 10.8, 10.6, 14.2, -4, -2.6), { up: 'top' });
            box('metal', ...at(6.4, 9.6, 9, 11.6, -4.6, -3.2));
            // Chains over the waist, down to rings in the stone.
            const X = (a, b) => (s ? [16 - b, 16 - a] : [a, b]);
            for (const z of [4.4, 10]) {
                for (let i = 0; i < 4; i++) { const [p, q] = X(1 + i * 0.95 - (i % 2 ? 0.15 : 0), 2 + i * 0.95 + (i % 2 ? 0.15 : 0)); box('chain', [p, 3 + i * 1.7, z + (i % 2 ? 0.55 : 0)], [q, 5 + i * 1.7, z + (i % 2 ? 1.05 : 1.6)]); }
                const [p, q] = X(0.2, 2.4);
                box('chain', [p, 3, z - 0.5], [q, 3.6, z + 2.1]);
            }
        }
        model('netherite_anvil', tex({ metal: 'netherite_anvil_side', top: 'netherite_anvil_top', stone: 'kiln_stone', chain: 'anvil_chain' }), 'metal');
    }
}
