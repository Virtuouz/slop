// node export.mjs: writes the bodies and what each occupation carries into the mod, one model and one texture each.
//
// A model is a list of boxes in the pixels of the game's model parts: x to the wearer's left, y down, z backward. What
// is worn decides which boxes are there, and three depths of it move some. Both are found out by drawing the body for
// every case, so people.mjs and trades.mjs stay the only place where a look is described.
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import { FACES, png, rng } from '../../mob-affixes/art/scripts/lib.mjs';
import { skeleton } from './figure.mjs';
import { longCoat, piglin, sewnFace } from './people.mjs';
import { apron, door, lamp, quiver, standard, wings, yoke } from './trades.mjs';

const assets = fileURLToPath(new URL('../src/main/resources/assets/slop_occupations/', import.meta.url));
const item = (make) => (fit) => { const m = skeleton('item'); make(m, fit); return m; };
const MODELS = {
    body: { long_coat: longCoat, sewn_face: sewnFace, piglin },
    item: { door: item(door), quiver: item(quiver), lamp: item(lamp), wings: item(wings), yoke: item(yoke), apron: item(apron), standard: item(standard) },
};
// What of the body an item takes away.
const HIDES = { standard: ['ear_r', 'ear_l'] };
// Order as in Limb. The pivots of the game's parts, and of what hangs from them.
const LIMBS = {
    head: [0, 24, 0], body: [0, 24, 0], arm_r: [5, 22, 0], arm_l: [-5, 22, 0], leg_r: [2, 12, 0], leg_l: [-2, 12, 0],
    tail_r: [2, 12.6, -2], tail_l: [-2, 12.6, -2], tail_back: [0, 12.6, 2], skirt_front: [0, 13, -2], skirt_back: [0, 13, 2],
    gear: [0, 24, 0], loose: [0, 24, 3], ear_r: [5, 30.3, 0.4], ear_l: [-5, 30.3, 0.4], apron: [0, 13, -3],
};
const NAMES = Object.keys(LIMBS), SIDES = Object.keys(FACES), JOINT = { arm_r: 18, arm_l: 18, leg_r: 6, leg_l: 6 };
const limb = (b) => b.replace('forearm', 'arm').replace('shin', 'leg');
const r2 = (v) => Math.round(v * 100) / 100 + 0, r3 = (v) => Math.round(v * 1000) / 1000 + 0;

// The depths a body is drawn for, and one step of each: snout, back, front.
const REST = { snout: -6, back: 3, front: -3.5 }, STEPS = [['snout', -2], ['back', 1], ['front', -1]];
/** Bits as in Fit.java: helmet, closed helmet, chestplate, leggings, boots, own cloth behind. */
const fitOf = (n, depth) => ({ has: [n & 1, n & 4, n & 8, n & 16].map(Boolean), closed: !!(n & 2), skirt: !!(n & 32), ...depth, snout: n & 2 ? depth.snout : null });

/** Where the boxes of a model are, in order. */
function boxes(make, n, depth) {
    const m = make(fitOf(n, depth));
    return m.bones.flatMap((b) => b.cubes.map((c) => {
        // An ear's rest is part of its boxes, so that it only turns when it moves.
        const M = m.matrix({ name: '', parent: b.name, pivot: c.pivot, rotation: c.rotation });
        const mid = c.from.map((v, i) => v + c.size[i] / 2), at = [0, 1, 2].map((i) => M[i * 4] * mid[0] + M[i * 4 + 1] * mid[1] + M[i * 4 + 2] * mid[2] + M[i * 4 + 3]);
        const rot = [Math.atan2(M[9], M[10]), Math.asin(Math.max(-1, Math.min(1, -M[8]))), Math.atan2(M[4], M[0])].map((v) => (v * 180) / Math.PI);
        return { c, limb: limb(b.name), at, half: c.size.map((v, i) => v / 2 + c.grow[i]), rot };
    }));
}
const print = (c) => SIDES.map((f) => { const [, , w, h] = FACES[f].r(...c.size), p = c.mat(f, w, h, rng(1), c); let k = 7; for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) for (const v of p(x, y)) k = (Math.imul(k, 31) + Math.round(v * 8)) | 0; return k; }).join();

function model(make) {
    const all = new Map();
    for (let n = 0; n < 64; n++) {
        if ((n & 2) && !(n & 1)) continue;
        const rest = boxes(make, n, REST), moved = STEPS.map(([k, d]) => [d, boxes(make, n, { ...REST, [k]: REST[k] + d })]);
        const seen = new Map();
        rest.forEach((b, i) => {
            const move = moved.flatMap(([d, list]) => {
                const o = list[i];
                if (list.length !== rest.length || o.rot.some((v, j) => Math.abs(v - b.rot[j]) > 0.01)) throw new Error('a box turns with the depth of armor');
                // Along z only: nothing else depends on it.
                if ([0, 1].some((j) => Math.abs(o.at[j] - b.at[j]) + Math.abs(o.half[j] - b.half[j]) > 1e-3 && Math.abs(b.rot[0]) < 1e-3)) throw new Error('a box moves aside');
                return [(o.at[2] - b.at[2]) / d, (o.half[2] - b.half[2]) / d].map(r3);
            });
            let key = JSON.stringify([b.limb, b.at.map(r2), b.half.map(r2), b.rot.map(r2), b.c.size, !!b.c.soft, move, print(b.c)]);
            // The same box twice in one drawing stays twice.
            seen.set(key, (seen.get(key) ?? 0) + 1);
            key += seen.get(key);
            const known = all.get(key) ?? { ...b, move, mask: 0n };
            known.mask |= 1n << BigInt(n);
            all.set(key, known);
        });
    }
    return [...all.values()];
}

/** All boxes in one texture. */
function paint(list) {
    for (let height = 32; ; height *= 2) {
        const m = skeleton('export');
        m.tw = 256; m.th = height;
        m.tex = new Uint8ClampedArray(m.tw * height * 4); m.glow = new Uint8ClampedArray(m.tw * height * 4);
        m.bones[0].cubes.push(...list.map((b) => b.c));
        try { m.pack(); return m; } catch (e) { if (e.message !== 'texture full') throw e; }
    }
}

for (const [kind, of] of Object.entries(MODELS)) for (const [name, make] of Object.entries(of)) {
    const list = model(make), m = paint(list);
    const lines = list.map((b) => {
        const { c, at, half, rot, mask, move } = b, P = LIMBS[b.limb], j = JOINT[b.limb];
        const soft = c.soft && !rot.some((v) => Math.abs(v) > 0.01) && j !== undefined;
        const level = soft ? -1 : j === undefined ? 0 : Math.max(0, Math.min(4, Math.round(j + 2 - at[1])));
        let faces = 0, bright = 0, count = 0;
        SIDES.forEach((f, i) => {
            const [u, v, w, h] = FACES[f].r(...c.size);
            let some = false;
            for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const k = ((c.uv[1] + v + y) * m.tw + c.uv[0] + u + x) * 4 + 3; if (m.tex[k]) some = true; bright += m.glow[k] / 255; count++; }
            if (some) faces |= 1 << i;
        });
        return [NAMES.indexOf(b.limb), level, mask.toString(16), ...[P[0] - at[0], P[1] - at[1], at[2] - P[2]].map(r2), ...half.map(r2), ...[-rot[0], -rot[1], rot[2]].map(r2), ...c.size, ...c.uv, faces, Math.round((bright / count) * 15), ...(move.some(Boolean) ? move : [])];
    }).filter((b) => b[17]);
    const dir = `${assets}occupied/${kind}/`, tex = `${assets}textures/entity/${kind}/`;
    fs.mkdirSync(dir, { recursive: true });
    fs.mkdirSync(tex, { recursive: true });
    fs.writeFileSync(`${dir}${name}.json`, `{"texture":[${m.tw},${m.th}],${HIDES[name] ? `"hides":${JSON.stringify(HIDES[name].map((h) => NAMES.indexOf(h)))},` : ''}"rest":[${Object.values(REST)}],"boxes":[\n${lines.map((b) => JSON.stringify(b)).join(',\n')}\n]}\n`);
    fs.writeFileSync(`${tex}${name}.png`, png(m.tw, m.th, m.tex));
    const most = Math.max(...[...Array(64).keys()].map((n) => list.filter((b) => b.mask >> BigInt(n) & 1n).length));
    console.log(kind, name, `${lines.length} boxes, at most ${most} at once, texture ${m.used} of ${m.th} rows`);
}
