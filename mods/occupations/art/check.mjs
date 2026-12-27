// node check.mjs: how much of a body shows through what it wears, beside the player under the same armor, and how strong
// the contrast between neighboring pixels is.
import { dress } from './figure.mjs';
import { ours, vanilla } from './gear.mjs';
import { borrowedFace, illagerToday, longCoat, piglin, piglinToday, player } from './people.mjs';
import { pose } from './poses.mjs';
import { member, NAMES } from './cast.mjs';

/** Pixels where the body lies less than two pixels before a worn surface. own: which of its boxes count. */
function through(m, own) {
    const S = 4, W = 240, H = 220;
    let n = 0, all = 0;
    for (const p of [pose.stand, pose.walk, pose.strike]) for (let yaw = 0; yaw < 360; yaw += 60) {
        m.pose = p;
        const c = Math.cos((yaw * Math.PI) / 180), s = Math.sin((yaw * Math.PI) / 180), Z = [new Float32Array(W * H).fill(-1e9), new Float32Array(W * H).fill(-1e9)];
        for (const q of m.quads()) {
            if (!q.c.piece && !own(q.c)) continue;
            if (-s * q.n[0] + c * q.n[2] <= 0) continue;
            const v = q.p.map(([x, y, z]) => [W / 2 + (c * x + s * z) * S, H - 20 - y * S, -s * x + c * z]), z = Z[q.c.piece ? 0 : 1];
            for (const t of [[0, 1, 2], [0, 2, 3]]) {
                const [a, b, d] = t.map((i) => v[i]), D = (b[0] - a[0]) * (d[1] - a[1]) - (d[0] - a[0]) * (b[1] - a[1]), U = [[0, q.v[0]], [1, q.v[0]], [1, q.v[1]], [0, q.v[1]]];
                if (Math.abs(D) < 1e-6) continue;
                for (let y = Math.max(0, Math.floor(Math.min(a[1], b[1], d[1]))); y <= Math.min(H - 1, Math.max(a[1], b[1], d[1])); y++) for (let x = Math.max(0, Math.floor(Math.min(a[0], b[0], d[0]))); x <= Math.min(W - 1, Math.max(a[0], b[0], d[0])); x++) {
                    const X = x + 0.5, Y = y + 0.5, e1 = ((X - a[0]) * (d[1] - a[1]) - (d[0] - a[0]) * (Y - a[1])) / D, e2 = ((b[0] - a[0]) * (Y - a[1]) - (X - a[0]) * (b[1] - a[1])) / D, e0 = 1 - e1 - e2;
                    if (e0 < 0 || e1 < 0 || e2 < 0) continue;
                    const uv = [0, 1].map((k) => e0 * U[t[0]][k] + e1 * U[t[1]][k] + e2 * U[t[2]][k]), tx = q.uv[0] + Math.min(q.uv[2] - 1, Math.floor(uv[0] * q.uv[2])), ty = q.uv[1] + Math.min(q.uv[3] - 1, Math.floor(uv[1] * q.uv[3]));
                    if (m.tex[(ty * m.tw + tx) * 4 + 3] < 128) continue;
                    const deep = e0 * a[2] + e1 * b[2] + e2 * d[2];
                    if (deep > z[y * W + x]) z[y * W + x] = deep;
                }
            }
        }
        for (let i = 0; i < W * H; i++) if (Z[0][i] > -1e8) { all++; if (Z[1][i] > Z[0][i] + 0.02 && Z[1][i] < Z[0][i] + 2) n++; }
    }
    m.pose = null;
    return (100 * n) / all;
}
const sets = { ...Object.fromEntries(['leather', 'iron', 'diamond', 'netherite'].map((t) => [t, vanilla(t)])) };
for (const c of ['wrap', 'mail', 'plate']) for (const k of ['metal', 'bone', 'arcane']) for (const f of [2, 5]) sets[`${c}_${k} ${f}`] = ours(`${c}_${k}`, f);
const bodies = { player, 'illager today': illagerToday, 'long coat': longCoat, 'borrowed face': borrowedFace, 'piglin today': piglinToday, piglin };
const table = Object.fromEntries(Object.entries(bodies).map(([name, make]) => [name, Object.entries(sets).map(([k, s]) => [k, through(dress(make, [s, s, s, s]), () => true)])]));
console.log('share of the armor that something of the body comes through, in percent (what is meant to come through counts too)');
for (const [name, rows] of Object.entries(table)) {
    const v = rows.map((r) => r[1]), worst = rows.reduce((a, b) => (b[1] > a[1] ? b : a));
    console.log(name.padEnd(16), 'mean', (v.reduce((a, b) => a + b) / v.length).toFixed(1).padStart(5), ' worst', worst[1].toFixed(1).padStart(5), worst[0]);
}
// Only the boxes a player has too: head, chest, arms and legs.
for (const [name, make] of Object.entries(bodies)) {
    if (name.endsWith('today')) continue;
    const v = Object.values(sets).map((s) => { const m = dress(make, [s, s, s, s]), first = new Set(m.bones.flatMap((b) => b.cubes.filter((c) => !c.piece && c.soft))); return through(m, (c) => first.has(c)); });
    console.log('  the plain boxes', name.padEnd(16), (v.reduce((a, b) => a + b) / v.length).toFixed(2));
}
console.log('contrast between neighboring pixels, own boxes only');
function contrast(m) {
    let n = 0, sum = 0;
    for (const b of m.bones) for (const c of b.cubes) {
        if (c.piece) continue;
        const [x, y, z] = c.size, X = c.uv[0] + z, Y = c.uv[1] + z;
        for (let j = 0; j < y; j++) for (let i = 0; i + 1 < x; i++) { const p = ((Y + j) * m.tw + X + i) * 4; if (m.tex[p + 3] && m.tex[p + 7]) { sum += [0, 1, 2].reduce((s, k) => s + Math.abs(m.tex[p + k] - m.tex[p + 4 + k]), 0) / 3; n++; } }
    }
    return `${(sum / n).toFixed(1)}  ${m.bones.reduce((s, b) => s + b.cubes.filter((c) => !c.piece).length, 0)} boxes`;
}
for (const [name, make] of Object.entries({ 'long coat': longCoat, 'borrowed face': borrowedFace, piglin })) console.log(name.padEnd(16), contrast(dress(make)));
for (const n of NAMES) console.log(n.padEnd(16), contrast(member(n, 'poor').m));
