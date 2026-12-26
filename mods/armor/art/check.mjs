// node check.mjs: finds armor that goes through another part of the wearer when moving, more than it does standing still.
// Parts next to each other always touch a little, as vanilla's do; deep is how far in the deepest point lies, in pixels.
import { poses } from './suit.mjs';
import { bone } from './bone.mjs';
import * as mailcoat from './mailcoat.mjs';
import * as plate from './plate.mjs';
import { rift } from './rift.mjs';
import * as wrap from './wrap.mjs';

const skin = { head: [[-4, 24, -4], [4, 32, 4]], body: [[-4, 12, -2], [4, 24, 2]] };
const limb = (b) => b.replace('fore', '').replace('shin', 'leg').replace(/skirt_\w+/, 'skirt');
const inverse = (m, p) => { const d = [0, 1, 2].map((i) => p[i] - m[i * 4 + 3]); return [0, 1, 2].map((j) => d[0] * m[j] + d[1] * m[4 + j] + d[2] * m[8 + j]); };

function deepest(m, pose) {
    m.pose = pose || {};
    const own = { ...skin };
    for (const [n, s] of [['r', 1], ['l', -1]]) {
        const x = [m.arm.x * s - m.arm.w / 2, m.arm.x * s + m.arm.w / 2];
        own['arm_' + n] = [[x[0], 18, -2], [x[1], 24, 2]]; own['forearm_' + n] = [[x[0], 12, -2], [x[1], 18, 2]];
        own['leg_' + n] = [[2 * s - 2, 6, -2], [2 * s + 2, 12, 2]]; own['shin_' + n] = [[2 * s - 2, 0, -2], [2 * s + 2, 6, 2]];
    }
    const M = Object.fromEntries(Object.keys(own).map((b) => [b, m.matrix(m.bones.find((q) => q.name === b))])), found = {};
    for (const { p, b } of m.quads()) for (let i = 0; i <= 4; i++) for (let j = 0; j <= 4; j++) {
        const at = [0, 1, 2].map((k) => (p[0][k] * (4 - i) + p[1][k] * i) / 4 * (4 - j) / 4 + (p[3][k] * (4 - i) + p[2][k] * i) / 4 * j / 4);
        for (const [o, [lo, hi]] of Object.entries(own)) {
            if (limb(o) === limb(b)) continue;
            const q = inverse(M[o], at), d = Math.min(...q.flatMap((v, k) => [v - lo[k], hi[k] - v]));
            const key = `${b} in ${o}`;
            if (d > 0.4) found[key] = Math.max(found[key] ?? 0, d);
        }
    }
    m.pose = null;
    return found;
}

const suits = { bone, rift };
for (const [cut, make] of Object.entries({ wrap, mail: mailcoat, plate })) for (const k of ['metal', 'bone', 'arcane']) suits[`${cut}_${k}`] = make[k];
for (const [name, make] of Object.entries(suits)) for (const form of [1, 2, 3, 4, 5]) for (const slim of [false, true]) {
    const m = make(form, slim), bare = Object.fromEntries(Object.keys(poses).map((k) => [k, null])), still = deepest(m, null), plain = make(form, slim);
    // The wearer alone also runs into himself in these poses; that is not the armor's doing.
    for (const b of plain.bones) b.cubes = b.cubes.slice(0, b.name.startsWith('skirt') ? 0 : 1);
    for (const k of Object.keys(bare)) {
        const a = deepest(m, poses[k]), w = deepest(plain, poses[k]);
        const bad = Object.entries(a).filter(([key, d]) => d > (still[key] ?? 0) + 0.5 && d > (w[key] ?? 0) + 0.8);
        if (bad.length) console.log(name, form, slim ? 'slim' : 'wide', k, bad.map(([key, d]) => `${key} ${d.toFixed(1)}`).join(', '));
    }
}
