// The three workshops as block models: the furnace fired from the Nether, cold and working, and two anvils.
// Run by draw.mjs. The front is north, as in the game's own furnace.
import fs from 'node:fs';
import path from 'node:path';
import { bench } from '../../weapons/art/bench.mjs';
import { encode } from '../../weapons/art/canvas.mjs';
import { Pic, strip } from './pic.mjs';
import { colorOf, metals } from './metals.mjs';

const TAU = 2 * Math.PI;
const masonry = { ramp: ['#120C10', '#241A20', '#382A31', '#4C3B42', '#665158'] }, brick = { ramp: ['#14080A', '#2C1114', '#451C20', '#5F2A2C', '#7E3F3C'] };
const wood = { ramp: ['#1A110C', '#2E1F16', '#46301F', '#5E432C', '#7A5A3C'] }, ash = { ramp: ['#0B090C', '#18151A', '#2C282E', '#4A454B', '#6E686D'] };
const chain = { ramp: ['#0C0B10', '#1D1C24', '#33323E', '#53525F', '#83828F'] };
const heat = ['#2A0C10', '#4E1210', '#86200F', '#C2410F', '#EE7A1E', '#FFB348', '#FFE39A'].map((h) => [1, 3, 5].map((i) => parseInt(h.slice(i, i + 2), 16)));

/** Masonry in courses. No two stones are equally worn. */
const courses = (tall, wide, seed) => new Pic(null, { wrap: true }).each((x, y) => {
    const row = Math.floor(y / tall), at = (x + (row % 2) * Math.floor(wide / 2)) % wide, stone = Math.floor((x + (row % 2) * Math.floor(wide / 2)) / wide) % (16 / wide), n = (row * 7 + stone * 5 + seed) % 4, j = y % tall;
    if (j === tall - 1 || at === wide - 1) return '0';
    if (j === 0) return at === wide - 2 ? '2' : n === 1 ? '4' : '3';
    return at === 0 ? '3' : j === tall - 2 && n === 2 ? '1' : (x * 5 + y * 11 + n) % 9 === 0 ? '1' : n === 3 ? '1' : '2';
});
const steelSide = () => new Pic().each((x, y) => { const v = (y + Math.round(1.3 * Math.sin(x * 0.7))) % 4; return y % 8 === 0 ? '4' : v === 0 ? '3' : v === 2 ? '1' : '2'; });
/** A face that ten thousand blows have polished in the middle, with their marks. */
const worn = () => new Pic().each((x, y) => { const d = Math.hypot((x - 7.5) / 1.3, y - 7.5); return (x * 7 + y * 13) % 23 === 0 ? '1' : d < 3.2 ? '4' : d < 6.4 ? '3' : '2'; });
const slabs = () => new Pic().each((x, y) => (y % 8 === 7 ? '0' : y % 8 === 0 ? '4' : (y < 8 ? x === 5 : x === 11) ? '0' : (y < 8 ? x === 6 : x === 12) ? '3' : (x * 5 + y * 3) % 13 === 0 ? '1' : (x * 3 + y * 7) % 17 === 0 ? '3' : '2'));
const grain = () => new Pic().each((x, y) => (x % 5 === 4 ? '0' : x % 5 === 0 ? '3' : (x * 3 + (y >> 2) * 5) % 7 === 0 ? '1' : '2'));
const endGrain = () => new Pic().each((x, y) => ['3', '2', '1', '2', '3', '1', '2', '1', '0', '0', '0', '0'][Math.floor(Math.hypot(x - 7.2, y - 7.8))]);
const metalPlain = (n = 0) => new Pic().each((x, y) => (y === 0 ? '4' : (x * 5 + y * 3 + n) % 11 === 0 ? '1' : (x + y * 5 + n) % 13 === 0 ? '3' : '2'));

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
const cold = () => new Pic(null).each((x, y) => (y < 9 ? (y < 4 ? '0' : '1') : y === 9 ? ((x * 3) % 5 < 2 ? '3' : '1') : (x * 7 + y * 5) % 11 === 0 ? '4' : (x + y * 3) % 7 === 0 ? '1' : y < 12 ? '3' : '2'));

export function workshops(assets) {
    const put = (name, png, ticks) => {
        const file = path.join(assets, `textures/block/${name}.png`);
        fs.mkdirSync(path.dirname(file), { recursive: true });
        fs.writeFileSync(file, png);
        if (ticks) fs.writeFileSync(`${file}.mcmeta`, `${JSON.stringify({ animation: { frametime: ticks } })}\n`);
    };
    const one = (name, pic, metal) => put(name, strip([pic], metal).png());
    one('kiln_stone', courses(5, 8, 1), masonry);
    one('kiln_brick', courses(4, 8, 2), brick);
    one('kiln_bronze', metalPlain(), metals.bronze);
    one('kiln_iron', metalPlain(4), chain);
    one('kiln_cold', cold(), ash);
    put('kiln_lit', churn().png(), 3);
    one('steel_anvil_side', steelSide(), metals.steel);
    one('steel_anvil_top', worn(), metals.steel);
    one('anvil_wood', grain(), wood);
    one('anvil_wood_end', endGrain(), wood);
    one('netherite_anvil_side', slabs(), metals.netherite);
    one('netherite_anvil_top', worn(), metals.netherite);
    one('anvil_chain', metalPlain(2), chain);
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
            // Bronze feet and bands that hold the stones together.
            box('bronze', ...at(-0.4, 2.2, 0, 4, -0.4, 2.2));
            box('bronze', ...at(-0.4, 2.2, 0, 4, 13.8, 16.4));
            box('bronze', ...at(0.6, 1.4, 5.6, 7, 3.2, 15.4));
            // Horns of iron beside the flue.
            const [p, q] = X(1.6, 3.4);
            box('iron', [p, 13.4, 6.4], [q, 18, 8.2], turn('z', s ? -22.5 : 22.5, [s ? 13.5 : 2.5, 14, 7.3]));
        }
        box('bronze', [2.4, 6.2, 1.7], [13.6, 7.2, 2.4]);
        box('bronze', [0.6, 12, 1.6], [15.4, 13, 15.4]);
        // The flue, open on top.
        for (const [a, b] of [[[4.5, 16, 5.5], [11.5, 19.5, 7]], [[4.5, 16, 11], [11.5, 19.5, 12.5]], [[4.5, 16, 7], [6, 19.5, 11]], [[10, 16, 7], [11.5, 19.5, 11]]]) box('stone', a, b);
        box('fire', [6, 16, 7], [10, 17, 11], bright);
        box('bronze', [4, 18, 5], [12, 18.8, 5.6]);
        box('bronze', [4, 18, 12.4], [12, 18.8, 13]);
        box('bronze', [4, 18, 5.6], [4.6, 18.8, 12.4]);
        box('bronze', [11.4, 18, 5.6], [12, 18.8, 12.4]);
        model(`nether_fired_furnace${lit ? '_lit' : ''}`, tex({ stone: 'kiln_stone', brick: 'kiln_brick', bronze: 'kiln_bronze', iron: 'kiln_iron', fire: lit ? 'kiln_lit' : 'kiln_cold' }), 'stone');
    }
    {
        const { box, model } = bench(assets, 2);
        // A stump bound with steel, and on it an anvil with one long horn.
        box('wood', [2.5, 0, 2.5], [13.5, 6, 13.5], { up: 'end', down: 'end' });
        for (const y of [0.8, 4]) box('steel', [2, y, 2], [14, y + 1.2, 14]);
        box('steel', [4, 6, 3.5], [12, 7.5, 12.5]);
        box('steel', [5.5, 7.5, 4.5], [10.5, 10, 11.5]);
        box('steel', [4.5, 10, 1.5], [11.5, 11, 13]);
        box('steel', [4, 11, 0.5], [12, 14, 13.5], { up: 'top' });
        // The horn runs out to a point.
        box('steel', [4.8, 11.4, 13.5], [11.2, 13.8, 15.2], { up: 'top' });
        box('steel', [5.8, 11.9, 15.2], [10.2, 13.6, 16.8], { up: 'top' });
        box('steel', [6.9, 12.5, 16.8], [9.1, 13.5, 18.4], { up: 'top' });
        // The heel, a step lower, and a chisel in its hole.
        box('steel', [5, 11.5, -1], [11, 13.2, 0.5], { up: 'top' });
        box('dark', [7, 13.9, 2], [9, 14.05, 4]);
        box('steel', [7.5, 14, 2.4], [8.5, 15.6, 3.6]);
        model('steel_anvil', tex({ steel: 'steel_anvil_side', top: 'steel_anvil_top', wood: 'anvil_wood', end: 'anvil_wood_end', dark: 'anvil_chain' }), 'steel');
    }
    {
        const { box, model } = bench(assets, 3);
        // One block on another, square and far too heavy, chained down to a stone so that it stays in this world.
        box('stone', [0, 0, 0], [16, 3, 16]);
        box('metal', [2, 3, 1.5], [14, 5.5, 14.5]);
        box('metal', [4.5, 5.5, 3], [11.5, 9, 13]);
        box('metal', [3, 9, 0.5], [13, 10.5, 15.5]);
        // In three parts: a side longer than 16 would read past the edge of its texture.
        for (const [a, b] of [[-1, 0], [0, 16], [16, 17]]) box('metal', [2, 10.5, a], [14, 15, b], a ? {} : { up: 'top' });
        // Two square horns, turned down at the ends like the head of a ram.
        for (const s of [0, 1]) {
            const Z = (a, b) => (s ? [16 - b, 16 - a] : [a, b]), at = (x0, x1, y0, y1, a, b) => { const [p, q] = Z(a, b); return [[x0, y0, p], [x1, y1, q]]; };
            box('metal', ...at(4, 12, 11, 14.4, -2.6, -1), { up: 'top' });
            box('metal', ...at(5.2, 10.8, 9.6, 13.2, -4, -2.6), { up: 'top' });
            box('metal', ...at(6.4, 9.6, 8, 10.6, -4.6, -3.2));
            // Chains over the waist, down to rings in the stone.
            const X = (a, b) => (s ? [16 - b, 16 - a] : [a, b]);
            for (const z of [4.4, 10]) {
                for (let i = 0; i < 4; i++) { const [p, q] = X(1 + i * 0.95 - (i % 2 ? 0.15 : 0), 2 + i * 0.95 + (i % 2 ? 0.15 : 0)); box('chain', [p, 3 + i * 1.45, z + (i % 2 ? 0.55 : 0)], [q, 4.7 + i * 1.45, z + (i % 2 ? 1.05 : 1.6)]); }
                const [p, q] = X(0.2, 2.4);
                box('chain', [p, 3, z - 0.5], [q, 3.6, z + 2.1]);
            }
        }
        model('netherite_anvil', tex({ metal: 'netherite_anvil_side', top: 'netherite_anvil_top', stone: 'kiln_stone', chain: 'anvil_chain' }), 'metal');
    }
}
export { colorOf };
