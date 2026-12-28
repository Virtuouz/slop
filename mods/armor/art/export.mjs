// node export.mjs [family]: writes the models and textures of all families into the mod, or of one, such as bone_set or
// plate_metal.
//
// A model is a list of boxes in the pixels of the player model's own parts, the way the game counts them: x to the
// wearer's left, y down, z backward. Boxes are whole cubes; only the faces somebody can see are drawn.
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import { FACES, png } from '../../mob-affixes/art/scripts/lib.mjs';
import { Suit } from './suit.mjs';
import { bone } from './bone.mjs';
import * as mailcoat from './mailcoat.mjs';
import * as plate from './plate.mjs';
import { rift } from './rift.mjs';
import * as wrap from './wrap.mjs';

const families = { bone_set: bone, rift_set: rift };
for (const [cut, make] of Object.entries({ wrap, mail: mailcoat, plate })) for (const k of ['metal', 'bone', 'arcane']) families[`${cut}_${k}`] = make[k];
const PIECES = ['helmet', 'chestplate', 'leggings', 'boots'];
// Order and names as in ShellModel.Limb. A joint is where the limb bends, down from the part's own top.
const PARTS = {
    head: { at: [0, 24], top: 32 }, body: { at: [0, 24], top: 24, joint: 8 },
    arm_r: { at: [5, 22], top: 24, joint: 6 }, arm_l: { at: [-5, 22], top: 24, joint: 6 },
    leg_r: { at: [2, 12], top: 12, joint: 6 }, leg_l: { at: [-2, 12], top: 12, joint: 6 },
    skirt_front: { at: [0, 13, -2], top: 13 }, skirt_back: { at: [0, 13, 2], top: 13 },
};
// Where gems sit on the ordinary shells, as the game counts, with x to the wearer's left: on what lies frontmost there,
// whichever that is in each form. The named sets have their places in ShellGems.
const GEMS = {
    helmet: { part: 'head', at: [[0, 31.5], [0, 33.4]] }, chestplate: { part: 'body', at: [[0, 21], [0, 17]] },
    leggings: { part: 'body', at: [[-2.6, 11.4], [2.6, 11.4]], any: true }, boots: { part: 'leg', at: [[-2, 4], [2, 4]] },
};
/** The z of the frontmost face that a ray from the front meets at x, y, or null. */
function front(quads, x, y) {
    let best = null;
    for (const { p, n } of quads) {
        if (Math.abs(n[2]) < 0.3) continue;
        const z = p[0][2] - (n[0] * (x - p[0][0]) + n[1] * (y - p[0][1])) / n[2], d = [x - p[0][0], y - p[0][1], z - p[0][2]];
        const on = [p[1], p[3]].every((q) => { const e = q.map((v, i) => v - p[0][i]), t = d.reduce((s, v, i) => s + v * e[i], 0) / e.reduce((s, v) => s + v * v, 0); return t >= 0 && t <= 1; });
        if (on && (best === null || z < best)) best = z;
    }
    return best;
}
function gems(quads) {
    return PIECES.map((piece) => GEMS[piece].at.map(([x, y]) => {
        const { part: name, any } = GEMS[piece], own = quads.filter((q) => q.c.piece === piece && q.c.only !== 2 && (any || part(q.c).startsWith(name)));
        // As wide as a gem, so that it doesn't sink in between two plates.
        const met = [[0, 0], [0.8, 0], [-0.8, 0], [0, 0.8], [0, -0.8]].map(([a, b]) => front(own, a - x, y + b)).filter((z) => z !== null && z < -2);
        if (!met.length) throw new Error(`no place for a gem on the ${piece}`);
        return [name === 'leg' ? 0 : x, PARTS[name === 'leg' ? 'leg_r' : name].at[1] - y, Math.min(...met)].map(r2);
    }));
}
const NAMES = Object.keys(PARTS), SIDES = Object.keys(FACES);
const r2 = (v) => Math.round(v * 100) / 100 + 0;

/** Packs the boxes that count into one texture. */
function boxes(make) {
    const all = [make(false), make(true)].flatMap((m, slim) => m.bones.flatMap((b) => {
        const arm = b.name.includes('arm_');
        return slim && !arm ? [] : b.cubes.filter((c) => c.piece).map((c) => ({ ...c, bone: b.name, only: arm ? 1 + slim : 0 }));
    }));
    let height = 32, m;
    for (;;) {
        m = new Suit('export', 256, height, 7);
        for (const c of all) {
            if (!m.bones.some((b) => b.name === c.bone + c.only)) m.bone(c.bone + c.only, null, [0, 0, 0]);
            m.bones.find((b) => b.name === c.bone + c.only).cubes.push(c);
        }
        try { m.pack(); return m; } catch (e) { if (e.message !== 'texture full') throw e; height *= 2; }
    }
}

const part = (c) => c.bone.replace('forearm', 'arm').replace('shin', 'leg');
/** How far down the bend a box rides, from 0 above it to 4 below. */
function level(c, y) {
    const { joint, top } = PARTS[part(c)];
    return joint ? Math.max(0, Math.min(4, Math.round(top - y - (joint - 2)))) : 0;
}

/** Writes a suit's models and textures into a mod's assets, or a pack's: suit(form, slim) by each form. */
export function save(name, suit, assets, forms = [1, 2, 3, 4, 5]) {
    for (const form of forms) {
        const m = boxes((slim) => suit(form, slim)), quads = m.quads(), by = new Map();
        for (const q of quads) by.set(q.c, [...(by.get(q.c) ?? []), q]);
        const px = (q, i, j) => ((q.uv[1] + j) * m.tw + q.uv[0] + i) * 4 + 3;
        const each = (q, f) => { for (let j = 0; j < q.uv[3]; j++) for (let i = 0; i < q.uv[2]; i++) f(px(q, i, j)); };
        const info = [...by].map(([c, qs]) => {
            const mid = [0, 1, 2].map((i) => qs.flatMap((q) => q.p).reduce((n, p) => n + p[i], 0) / 24);
            let solid = true;
            for (const q of qs) each(q, (k) => { if (!m.tex[k]) solid = false; });
            const axes = ['east', 'up', 'south'].map((f) => qs.find((q) => q.face === f).n);
            const half = c.size.map((v, i) => v / 2 + c.grow[i]);
            return { c, qs, mid, solid, axes, half };
        });
        const inside = (b, p) => b.axes.every((n, i) => Math.abs(n[0] * (p[0] - b.mid[0]) + n[1] * (p[1] - b.mid[1]) + n[2] * (p[2] - b.mid[2])) < b.half[i] + 0.01);
        let faces = 0, far = 0, farFaces = 0;
        const list = info.map((b) => {
            const { c, mid, qs } = b, P = PARTS[part(c)], l = level(c, mid[1]);
            const near = info.filter((o) => o !== b && o.solid && o.c.piece === c.piece && o.c.only === c.only && part(o.c) === part(c));
            let mask = 0, bright = 0, faint = 0, n = 0;
            for (const q of qs) {
                let seen = false;
                for (let i = 0; i <= 4 && !seen; i++) for (let j = 0; j <= 4 && !seen; j++) {
                    const u = 0.04 + i * 0.23, v = 0.04 + j * 0.23;
                    const at = [0, 1, 2].map((k) => q.p[0][k] + (q.p[1][k] - q.p[0][k]) * u + (q.p[3][k] - q.p[0][k]) * v + q.n[k] * 0.03);
                    seen = !near.some((o) => inside(o, at));
                }
                let some = false, top = 0;
                each(q, (k) => { if (m.tex[k]) some = true; top = Math.max(top, m.glow[k]); faint += m.glow[k] / 255; n++; });
                if (!seen && !c.soft || !some) continue;
                const bit = 1 << SIDES.indexOf(q.face);
                mask |= bit;
                faces++;
                if (top > 90) bright |= bit;
            }
            const s = b.half.map((v) => v * 2).sort((x, y) => y - x);
            const large = c.soft || s[0] * s[1] >= 5.5 || s[0] >= 4.5 || (bright && s[0] * s[1] >= 1.4);
            if (large && c.only !== 2) { far++; farFaces += mask.toString(2).replaceAll('0', '').length; }
            const rot = c.rotation, [ax, ay, az = 0] = P.at;
            return [
                NAMES.indexOf(part(c)), l, PIECES.indexOf(c.piece), c.only,
                (c.trim ? 1 : 0) | (c.soft ? 2 : 0) | (c.back ? 4 : 0) | (large ? 8 : 0),
                ...[ax - mid[0], ay - mid[1], mid[2] - az].map(r2), ...b.half.map(r2),
                ...[-rot[0], -rot[1], rot[2]].map(r2), ...c.size, ...c.uv, mask, bright, Math.round((faint / n) * 15),
                // An ember: how much later than others it breathes. It runs down the body, and the left is a little late.
                ...(bright && c.mat.ember ? [r2(0.3 + (24 - mid[1]) * 0.012 + (mid[0] < 0 ? 0.03 : 0))] : []),
            ];
        }).filter((b) => b[19]);
        const dir = `${assets}shell_models/`, tex = `${assets}textures/entity/shell/`;
        fs.mkdirSync(dir, { recursive: true });
        fs.mkdirSync(tex, { recursive: true });
        fs.writeFileSync(`${dir}${name}_${form}.json`, `{"texture":[${m.tw},${m.th}],${name.endsWith('_set') ? '' : `"gems":${JSON.stringify(gems(quads))},${name.endsWith('_arcane') && form === 5 ? '"pulses":true,' : ''}`}"boxes":[\n${list.map((b) => JSON.stringify(b)).join(',\n')}\n]}\n`);
        fs.writeFileSync(`${tex}${name}_${form}.png`, png(m.tw, m.th, m.tex));
        const glow = new Uint8ClampedArray(m.glow.length);
        for (let i = 0; i < glow.length; i += 4) if (m.glow[i + 3] > 90) { const k = m.glow[i + 3] / 255; glow.set([m.glow[i] * k, m.glow[i + 1] * k, m.glow[i + 2] * k, 255], i); }
        fs.writeFileSync(`${tex}${name}_${form}_glow.png`, png(m.tw, m.th, glow));
        console.log(name, form, `${list.length} boxes, ${faces} of ${list.length * 6} faces, texture ${m.used} of ${m.th} rows; far ${far} boxes, ${farFaces} faces`);
    }
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
    const own = fileURLToPath(new URL('../src/main/resources/assets/slop_armor/', import.meta.url)), named = process.argv[2];
    for (const [name, suit] of Object.entries(families)) if (!named || name === named) save(name, suit, own);
}
