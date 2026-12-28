// Draws the placeholder pictures of Slop Metals until the ones of issue #533 are chosen:
//   node mods/metals/art/draw.mjs
// Each metal has a sign of its own besides its color: tin is round grains, silver thin veins.
import { mkdirSync, writeFileSync } from 'node:fs';
import { deflateSync, crc32 } from 'node:zlib';
import { fileURLToPath } from 'node:url';

const OUT = fileURLToPath(new URL('../src/main/resources/assets/slop_metals/textures/', import.meta.url));
const N = 16;
// From outline to shine.
const COLORS = {
    copper: ['#3a1a12', '#7d3a24', '#b45a37', '#d9835a', '#f3b48c'],
    tin: ['#2b3136', '#6d7880', '#9aa7ad', '#c3cfd0', '#eef4ee'],
    silver: ['#1d2036', '#565d86', '#8d97bf', '#c5cee8', '#ffffff'],
    bronze: ['#2c1c08', '#6b4a18', '#9c7427', '#c79f43', '#ecd07a'],
    steel: ['#0f151b', '#2e3a45', '#4c5c69', '#738794', '#a9bcc4'],
    wood: ['#1f140c', '#3f2a18', '#5d4126', '#7b5936', '#97724a'],
    brick: ['#140609', '#2a0f14', '#3f1a20', '#57282d', '#703a3c'],
    ember: ['#2b0705', '#7a1a08', '#c8420c', '#f58a1f', '#ffd972'],
    coal: ['#0b0a0d', '#17161b', '#26242b', '#38353f', '#4d4955'],
};
const rgb = (hex) => [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16));

class Picture {
    /** Several frames lie below each other. */
    constructor(frames = 1) {
        this.height = N * frames;
        this.data = Buffer.alloc(N * this.height * 4);
    }
    set(x, y, color, shade) {
        if (x < 0 || y < 0 || x >= N || y >= this.height) return;
        this.data.set([...rgb(COLORS[color][Math.max(0, Math.min(4, shade))]), 255], (y * N + x) * 4);
    }
    has(x, y) {
        return x >= 0 && y >= 0 && x < N && y < N && this.data[(y * N + x) * 4 + 3] > 0;
    }
    /** Rows of digits for shades, a dot for nothing. */
    rows(left, top, color, rows) {
        rows.forEach((row, y) => [...row].forEach((c, x) => c !== '.' && this.set(left + x, top + y, color, +c)));
        return this;
    }
    outline(color) {
        const edge = [];
        for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
            if (!this.has(x, y) && (this.has(x - 1, y) || this.has(x + 1, y) || this.has(x, y - 1) || this.has(x, y + 1))) edge.push([x, y]);
        }
        edge.forEach(([x, y]) => this.set(x, y, color, 0));
        return this;
    }
    save(name) {
        const raw = Buffer.concat(Array.from({ length: this.height }, (_, y) => Buffer.concat([Buffer.from([0]), this.data.subarray(y * N * 4, (y + 1) * N * 4)])));
        const chunk = (type, body) => {
            const head = Buffer.concat([Buffer.from(type), body]), size = Buffer.alloc(4), sum = Buffer.alloc(4);
            size.writeUInt32BE(body.length);
            sum.writeUInt32BE(crc32(head));
            return Buffer.concat([size, head, sum]);
        };
        const header = Buffer.from([0, 0, 0, N, 0, 0, 0, this.height, 8, 6, 0, 0, 0]);
        mkdirSync(OUT + name.split('/')[0], { recursive: true });
        writeFileSync(OUT + name + '.png', Buffer.concat([Buffer.from('89504e470d0a1a0a', 'hex'), chunk('IHDR', header), chunk('IDAT', deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]));
    }
}

// Ores lie over the game's own stone, so only the metal is drawn.
const GRAIN = ['.33.', '3432', '2321', '.11.'], SEED = ['33', '21'];
new Picture().rows(2, 2, 'tin', GRAIN).rows(9, 1, 'tin', SEED).rows(10, 5, 'tin', GRAIN).rows(4, 9, 'tin', GRAIN)
    .rows(1, 7, 'tin', SEED).rows(11, 11, 'tin', GRAIN).rows(8, 13, 'tin', SEED).rows(2, 14, 'tin', SEED).save('block/tin_ore');
new Picture().rows(1, 1, 'silver', ['4......', '341....', '.231...', '..241..', '...341.', '....21.'])
    .rows(8, 3, 'silver', ['.....43', '...342.', '..341..', '.231...', '.41....'])
    .rows(3, 9, 'silver', ['....43', '..342.', '.231..', '341...', '21....'])
    .rows(10, 10, 'silver', ['41...', '.341.', '..231', '...21']).save('block/silver_ore');

// Blocks: plates with a frame, and a pattern that differs from metal to metal.
const PATTERNS = {
    tin: (x, y) => ((x - 7.5) ** 2 + (y - 7.5) ** 2 < 14 ? 4 : 3),
    silver: (x, y) => ((x + y) % 5 === 0 ? 4 : 3),
    bronze: (x, y) => (y % 5 === 2 ? 1 : 3 - (y % 5 === 1)),
    steel: (x, y) => ((x < 8) === (y < 8) ? 3 : 2),
};
for (const [metal, pattern] of Object.entries(PATTERNS)) {
    const block = new Picture();
    for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
        const edge = Math.min(x, y, N - 1 - x, N - 1 - y);
        block.set(x, y, metal, edge === 0 ? (x === 0 || y === 0 ? 2 : 0) : edge === 1 ? (x === 1 || y === 1 ? 4 : 1) : pattern(x, y));
    }
    block.save(`block/${metal}_block`);
}
for (const metal of ['tin', 'silver']) {
    const block = new Picture();
    for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
        // Lumps in rows that are shifted against each other.
        const row = y >> 2, u = (x + (row % 2) * 2) % 4, v = y % 4;
        block.set(x, y, metal, v === 3 || u === 3 ? 0 + (row + x) % 2 : 3 - u + (v === 0 ? 1 : 0) - (v === 2 ? 1 : 0));
    }
    block.save(`block/raw_${metal}_block`);
    new Picture().rows(3, 3, metal, metal === 'tin'
        ? ['...33.....', '..3443.33.', '.334323443', '.323213432', '..21123321', '.33..12211', '34432..11.', '333213....', '.2211.....']
        : ['.......43.', '.....4432.', '...443321.', '..4333211.', '.43332211.', '433221143.', '32211.4321', '211..43211', '.....2211.']).outline(metal).save(`item/raw_${metal}`);
}

for (const metal of ['tin', 'silver', 'bronze', 'steel']) {
    new Picture().rows(1, 5, metal, ['.....4444443..', '...444333332..', '.4443333332211', '43333333322111', '33222222211111', '2211111111111.', '.11111111.....']).outline(metal).save(`item/${metal}_ingot`);
    new Picture().rows(5, 6, metal, ['..443.', '.43332', '433221', '32211.']).outline(metal).save(`item/${metal}_nugget`);
}
// A blend is a heap of both that aren't one yet.
for (const [blend, a, b] of [['bronze', 'copper', 'tin'], ['steel', 'steel', 'coal']]) {
    const heap = new Picture();
    for (let y = 0; y < 8; y++) for (let x = 8 - y; x <= 7 + y; x++) {
        heap.set(x, y + 5, (x * 7 + y * 5) % 3 === 0 ? b : a, 2 + ((x * 3 + y * 11) % 3) - (x > 8 + y / 2 ? 1 : 0));
    }
    heap.outline(blend === 'bronze' ? 'copper' : 'coal').save(`item/${blend}_blend`);
}

const HEADS = {
    pickaxe: [4, 1, ['.4443......', '..333343...', '.....23342.', '.......332.', '........332', '........232', '.........32', '.........32', '.........21', '.........2.']],
    axe: [4, 1, ['...44...', '..43333.', '.4333332', '43333322', '4333..2.', '4332....', '.32.....']],
    shovel: [9, 1, ['..443.', '.43332', '433332', '333321', '.3321.', '..1...']],
    hoe: [5, 1, ['.44433..', '4333332.', '21..2332', '.....221']],
};
for (const metal of ['copper', 'steel']) for (const [tool, [left, top, head]] of Object.entries(HEADS)) {
    const picture = new Picture();
    for (let i = 0; i < 10; i++) {
        picture.set(2 + i, 13 - i, 'wood', 3);
        picture.set(3 + i, 13 - i, 'wood', 1);
    }
    picture.rows(left, top, metal, head).outline('coal').save(`item/${metal}_${tool}`);
}

// The Nether-fired furnace: dark bricks held by bands of steel. Its embers move while it burns.
const bricks = (picture, top = 0) => {
    for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
        const joint = y % 4 === 3 || (x + ((y >> 2) % 2) * 4) % 8 === 7;
        picture.set(x, top + y, 'brick', joint ? 0 : y % 4 === 0 ? 3 : 2);
        if (y < 2 || y > 13) picture.set(x, top + y, 'steel', y === 0 || y === 14 ? 3 : 1);
        if ((y === 1 || y === 14) && x % 5 === 2) picture.set(x, top + y, 'steel', 4);
    }
    return picture;
};
const mouth = (picture, top, inside) => {
    for (let y = 6; y < 13; y++) for (let x = 3; x < 13; x++) {
        const corner = y === 6 && (x === 3 || x === 12), frame = y === 6 || x === 3 || x === 12;
        if (corner) continue;
        if (frame) picture.set(x, top + y, 'steel', x === 12 ? 1 : 3);
        else inside(x, y);
    }
    // Bars before the fire.
    for (let y = 7; y < 13; y++) for (const x of [6, 9]) picture.set(x, top + y, 'steel', 1);
    return picture;
};
bricks(new Picture()).save('block/nether_fired_furnace_side');
const roof = new Picture();
for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
    const edge = Math.min(x, y, N - 1 - x, N - 1 - y);
    roof.set(x, y, edge < 2 ? 'steel' : 'brick', edge === 0 ? 3 : edge === 1 ? 1 : edge === 5 ? 0 : edge > 5 ? 1 : 2);
}
roof.save('block/nether_fired_furnace_top');
const cold = bricks(new Picture());
mouth(cold, 0, (x, y) => cold.set(x, y, 'coal', y > 10 ? 2 : 0)).save('block/nether_fired_furnace_front');
const FRAMES = 8, lit = new Picture(FRAMES);
for (let f = 0; f < FRAMES; f++) {
    mouth(bricks(lit, f * N), f * N, (x, y) => {
        const height = 2.5 + 1.6 * Math.sin((x * 1.7) + (f * Math.PI * 2) / FRAMES) + 0.9 * Math.sin(x * 3.1 - (f * Math.PI * 4) / FRAMES);
        const heat = height - (12 - y) + 2;
        lit.set(x, f * N + y, 'ember', Math.max(0, Math.min(4, Math.round(heat))));
    });
}
lit.save('block/nether_fired_furnace_front_on');
writeFileSync(OUT + 'block/nether_fired_furnace_front_on.png.mcmeta', JSON.stringify({ animation: { frametime: 3, interpolate: true } }) + '\n');

// Anvils. The netherite one is nearly black, with a rim of bronze.
COLORS.netherite = ['#0d0a0c', '#231d22', '#352d33', '#4b4148', '#6d6068'];
for (const [metal, rim] of [['steel', 'steel'], ['netherite', 'bronze']]) {
    const body = new Picture(), top = new Picture();
    for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
        const grain = (x * 5 + y * 11 + ((x * y) % 3)) % 7 === 0 ? 1 : 0;
        body.set(x, y, metal, y === 0 || y === 12 ? 4 : y === 5 || y === 15 ? 1 : 3 - grain - (y > 5 && y < 11 ? 1 : 0));
        if (y === 13 && x % 4 === 1) body.set(x, y, rim, 4);
        const edge = Math.min(x - 3, 12 - x, y, 15 - y);
        top.set(x, y, edge === 0 ? rim : metal, edge === 0 ? (rim === metal ? 4 : 2) : 3 - grain);
    }
    // Marks of the hammer.
    for (const [x, y] of [[6, 5], [9, 7], [7, 9], [8, 11]]) {
        top.set(x, y, metal, 1);
        top.set(x + 1, y, metal, 4);
    }
    // The hole that a smith's tools stand in.
    top.set(10, 13, 'coal', 0);
    body.save(`block/${metal}_anvil`);
    top.save(`block/${metal}_anvil_top`);
}
// The sides of a small model: the handle, a side of the head, and one of its two faces.
const hammer = new Picture();
for (let y = 0; y < 12; y++) for (let x = 0; x < 2; x++) hammer.set(x, y, 'wood', y > 7 ? 1 + ((x + y) % 2) : 3 - x);
for (let y = 0; y < 5; y++) for (let x = 0; x < 9; x++) {
    const rim = x < 2 || x > 6;
    hammer.set(3 + x, y, 'steel', y === 0 ? 4 : y === 4 ? 1 : rim ? 3 : 2);
}
for (let y = 0; y < 5; y++) for (let x = 0; x < 5; x++) {
    hammer.set(3 + x, 6 + y, 'steel', x % 4 === 0 || y % 4 === 0 ? 2 : (x + y) % 3 ? 4 : 3);
}
hammer.save('item/smithing_hammer');
const spark = new Picture();
for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) if (Math.hypot(x - 7.5, y - 7.5) < 6) spark.set(x, y, 'silver', 4);
spark.save('particle/spark');
