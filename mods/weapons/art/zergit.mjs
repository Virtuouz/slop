// Feeder. Run node mods/weapons/art/zergit.mjs to bake the three fills and both ticks.
import fs from 'node:fs';
import { encode } from './canvas.mjs';
import { cells, colors, paint, tinted, flat, stroke } from './kit.mjs';
import { circ, curve, line, hex } from './pix.mjs';

const assets = new URL('../src/main/resources/assets/slop_weapons/', import.meta.url);
function save(name, size, pixels) {
    const file = new URL(name + '.png', assets);
    fs.mkdirSync(new URL('.', file), { recursive: true });
    fs.writeFileSync(file, encode(size, size, pixels));
}

const N = 32, H = Math.SQRT1_2;
const rgb = (list) => list.map(hex);
Object.assign(colors, {
    glass: rgb(['#161A28', '#39445A', '#66768E', '#A6B8CA', '#EEF6FA']),
    wine: rgb(['#22050C', '#5C0E1E', '#96182C', '#C8344A', '#F08C92']),
    crystal: rgb(['#3A0612', '#8E1226', '#D62A40', '#FF6E78', '#FFD6D2']),
});
const wraps = (k, from, to, w) => [
    line(k, [[from, 0, w], [to, 0, w]], 4, flat(2)),
    ...[...Array(Math.floor((to - from) / 2.2) + 1)].map((_, i) => stroke(k, [[from + i * 2.2, -w / 2, 0.9], [from + 0.9 + i * 2.2, w / 2, 0.9]], 4, 1)),
];
const steel = { shade: (u, v) => (v > 0.5 ? 3 : v < -0.7 ? 1 : 2) };
function feeder({ n = 0, icon = false, cord = true, down = [-H, -H] } = {}) {
    const c = [17.4, -0.2], r = (3.4 + 0.2 * n) * (icon ? 1.2 : 1), full = n >= 5;
    const depth = (u, v) => (u - c[0]) * down[0] + (v - c[1]) * down[1];     // how far below the middle
    const level = r - 0.4 - (2 * r - 0.8) * (n / 5);
    const inBelly = (u, v, by = 0.55) => (u - c[0]) ** 2 + (v - c[1]) ** 2 <= (r - by) ** 2;
    return [
        ...(cord ? [
            line('sinew', curve([6.2, -1.2], [6.6, -6.2], [11.6, -6.4], 1.35, 1.25), 1, flat(3)),
            circ('m', 12.5, -6.5, 1.15, 1, flat(4)),
        ] : []),
        circ('m', 6.4, 0, 2, 3, steel),
        line('m', [[7.6, 0, 2], [14.6, 0, 2]], 3, steel),
        ...wraps('oxblood', 8.6, 13.6, 3.2),
        line('m', [[18, 0, 3], [27, 0, 2.1], [36, 0, 1.3], [41.4, 0, 0.6]], 2, { shade: (u, v) => (v > 0.15 ? 4 : v < -0.45 ? 1 : 2) }),
        circ('glass', c[0], c[1], r, 6, { shade: (u, v) => (Math.hypot(u - c[0], v - c[1]) > r - 1 ? (v - c[1] > 0.3 ? 3 : 2) : 1) }),
        ...(n ? [{ k: full ? 'crystal' : 'wine', d: 6, test: (u, v) => inBelly(u, v) && depth(u, v) >= level, shade: (u, v) => (full ? (inBelly(u, v, 1.5) ? 3 : 2) : depth(u, v) < level + 0.9 ? 3 : 2) }] : []),
        circ(full ? 'crystal' : 'glass', c[0] + 0.5, c[1] + r * 0.48, 0.7, 6, flat(4)),
    ];
}
function depthOf(grid) {
    const at = (x, y) => (x < 0 || y < 0 || x >= N || y >= N ? null : grid[y * N + x]);
    return grid.map((c, i) => { if (!c) return 0; const x = i % N, y = (i / N) | 0; const rim = !at(x - 1, y) || !at(x + 1, y) || !at(x, y - 1) || !at(x, y + 1); return Math.min(7, rim && c.d > 2 ? c.d - 2 : c.d); });
}
const pal = { l: '#241A20', k: '#3A2A2E', h: '#5E4648', t: '#8E8478', s: '#B8AE9C', r: '#96182C', R: '#D62A40', W: '#FFD6D2', x: '#5C0E1E' };
const tick = (r) => (r ? [
    '..l...l.l...l..',
    '...l..lkl..l...',
    '.l..lkkhkkl..l.',
    '..llxrrrrrxll..',
    '...xrRRRRRrx...',
    'lllrRRWWRRRrlll',
    '...rRRWRRRRr...',
    '.llrRRRRRRRrll.',
    'l..xrRRRRRrx..l',
    '....xrrrrrx....',
    '.....xxxxx.....',
] : [
    '...............',
    '..l...l.l...l..',
    '...l..lkl..l...',
    '.l..lkkhkkl..l.',
    '..lllttsttlll..',
    '...ktssssstk...',
    'lllktsssttxklll',
    '...kttsttxxk...',
    '.ll.kkkkkkk.ll.',
    'l.............l',
    '...............',
]);

for (const [step, n] of [0, 3, 5].entries()) {
    const name = 'weapon_looks/dagger/named/zergit' + (step || '');
    fs.writeFileSync(new URL(name + ".json", assets), JSON.stringify({ grip: [8.13, 23.87] }) + "\n");
    for (const size of [N, 16]) {
        const shapes = feeder({ n, icon: size === 16 });
        const px = tinted(paint(shapes, size, N), '#C2C6D2', '#6E5A58');
        save(name + (size === 16 ? '_icon' : ''), size, px);
        if (size === N) {
            const depth = depthOf(cells(shapes, N, N));
            save(name + '_depth', N, Uint8Array.from(depth.flatMap(d => [0, 0, 32 * d, 255])));
        }
    }
}

for (const fed of [false, true]) {
    const pixels = new Uint8Array(16 * 16 * 4);
    tick(fed).forEach((row, y) => [...row].forEach((ch, x) => {
        if (pal[ch]) pixels.set([...hex(pal[ch]), 255], ((y + 2) * 16 + x) * 4);
    }));
    save('textures/entity/' + (fed ? 'fed_biter' : 'biter'), 16, pixels);
    if (fed) save('textures/ability/overrun', 16, pixels);
}

// A pair of punctures after the brood has been spent.
const marks = new Uint8Array(16 * 16 * 4);
for (const x of [4, 10]) {
    for (let y = 4; y < 12; y++) {
        for (let dx = -1; dx <= 1; dx++) {
            if (dx && (y === 4 || y === 11)) continue;
            marks.set([...hex(dx || y > 8 ? '#AE1933' : '#FFAF99'), 255], (16 * y + x + dx) * 4);
        }
    }
}
save('textures/entity/bite_marks', 16, marks);

// A blood seed clasped in blue iron. The same reservoir crosses the dagger guard.
function reservoir(n, stage, stone) {
    const pixels = new Uint8Array(n*n*4);
    const inks = ['120f1b','444756','9299ad','efe0b5','35202e','831633','db243b','ff8481'];
    for(let y=0;y<n;y++) for(let x=0;x<n;x++){
        const dx=x-(stone?7.5:n*.42), dy=y-(stone?7.5:n*.58);
        const u=(dx+dy)/(stone?1:n/32), v=(dy-dx)/(stone?1:n/32);
        const r=Math.abs(u)*.82+Math.abs(v)*.7;
        const edge=stone?10:6;
        if(r>edge)continue;
        let k=r>edge-1.3?0:r>edge-2.6?dy<0?2:1:r>edge-3.5?0:4;
        if(k===4&&v>(1-stage)*(stone?4:2)-.3)k=dx<0?6:5;
        if(r<edge-2.5&&dx<=0&&dy<0&&dx>=-2&&dy>=-2)k=stage?7:3;
        if(Math.abs(v)<1&&Math.abs(u)>edge-2)k=3;
        pixels.set([...hex('#'+inks[k]).slice(0,3),255],(y*n+x)*4);
    }
    return pixels;
}
save('textures/item/gem_hungerseed',16,reservoir(16,2,true));
for(let i=0;i<3;i++)for(const n of [16,32])
    save('weapon_looks/dagger/named/hungerseed'+i+(n===16?'_icon':''),n,reservoir(n,i,false));
