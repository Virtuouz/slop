// Weapons as real models (#873): a part is a handful of boxes with a texture, written by a small
// file such as great_hammer.mjs. Nothing here is in the game. See docs/weapon-models-3d.md.
//
// SPACE. One unit is one texel, 1/32 of a block at size 1. y runs along the weapon, from the joint
// (y 0, where head meets handle) to the tip; the handle lies below 0. x is across: a sword's back
// at +x and its edge at -x, a hammer's faces at +x and -x. z is through the weapon, its front at +z.
// Boxes are whole texels in size, so a texel is the same size everywhere on every weapon.
//
// COLOR. As in the flat pictures: gray stands for the material (40, 90, 140, 190, 240 from dark to
// light, 115 a fleck), the same grays without green for its light, anything else stays as it is.
// So the game colors a model with a material exactly as it colors a picture.
//
// The model itself is the one bosses and mobs are made with (mob-affixes/art/scripts/lib.mjs):
// same boxes, same box UV, same geo.json.
import fs from 'node:fs';
import path from 'node:path';
import { FACES, Model, png } from '../../../mob-affixes/art/scripts/lib.mjs';
import { colors, tinted } from '../kit.mjs';
import { FLECK, GRAYS } from '../pix.mjs';

export const TEXELS = 32;
export const UNIT = 1 / TEXELS;
/** The colors the sheets show the three families in: color, fleck. */
export const SHOWN = { metal: ['#B4B6C0', '#683A28'], bone: ['#E6D8B4'], arcane: ['#3F63C8'] };

const shines = new Set(['light', 'flame', 'flameCore', 'soul']);
const clamp = (level) => Math.max(0, Math.min(4, Math.round(level)));
function rgba(k, level) {
    if (k === 'fleck') return [FLECK, FLECK, FLECK, 0];
    if (k === 'm') return [GRAYS[level], GRAYS[level], GRAYS[level], 0];
    if (k === 'light') return [GRAYS[level], 0, GRAYS[level], 1];
    if (!colors[k]) throw Error(`no color ${k}`);
    return [...colors[k][level], shines.has(k) ? 1 : 0];
}

/**
 * What a box is painted with. k is a color of ../kit.mjs, `m` the material, `light` its light.
 *
 * level: a step from 0 to 4, or a function of the texel. rim: lighter along the upper and left
 * border of each face and darker along the lower and right one, as on the flat pictures (on by
 * default where a face is 3 texels or more both ways). worn: the share of texels a step darker,
 * some of them flecks. over: a function of the texel that returns [k, level] to paint over it.
 *
 * A texel is {x, y, z, f, i, j, w, h, n}: its middle in the part's space, its face, where it is on
 * the face (i from the left, j from the top), the face's size, and a random number.
 */
export const skin = (k, o = {}) => (f, w, h, random, cube) => {
    const [c0, c1, , c3] = FACES[f].c, n = [...Array(w * h)].map(() => random());
    const rim = o.rim ?? (w >= 3 && h >= 3);
    return (i, j) => {
        const s = (i + 0.5) / w, t = (j + 0.5) / h;
        const [x, y, z] = [0, 1, 2].map((a) => cube.from[a] + cube.size[a] * (c0[a] + (c1[a] - c0[a]) * s + (c3[a] - c0[a]) * t));
        const texel = { x, y, z, f, i, j, w, h, n: n[j * w + i] };
        let key = k, level = typeof o.level === 'function' ? o.level(texel) : o.level ?? 2;
        if (rim) level += i === w - 1 || j === h - 1 ? -1 : i === 0 || j === 0 ? 1 : 0;
        if (o.worn && texel.n < o.worn && i && j && i < w - 1 && j < h - 1) {
            level -= 1;
            if (k === 'm' && texel.n < o.worn * 0.4) key = 'fleck';
        }
        const over = o.over?.(texel);
        if (over) [key, level = 2] = over;
        return rgba(key, clamp(level));
    };
};

/** A head or a handle. */
export class Part {
    constructor(id) {
        this.id = id;
        this.boxes = [];
        this.sockets = {};
        this.sections = {};
    }
    /** A box from its lowest corner, sizes in whole texels. */
    box(from, size, paint, bone = 'all') {
        if (size.some((v) => v < 1 || v !== Math.round(v))) throw Error(`${this.id}: size ${size}`);
        this.boxes.push({ from, size, paint, bone });
        return this;
    }
    /** A box around x 0 and z 0: w across, d through, from y up by h. dx and dz move it. */
    mid(y, w, h, d, paint, { dx = 0, dz = 0, bone } = {}) {
        return this.box([dx - w / 2, y, dz - d / 2], [w, h, d], paint, bone);
    }
    /** Where a hand, an effect or the tip is. */
    socket(name, at) {
        this.sockets[name] = at;
        return this;
    }
    /** What the combat engine sweeps: a line of points through the part, and how far around it reaches. */
    section(name, points, radius) {
        this.sections[name] = { points, radius };
        return this;
    }
    /** Packs and paints. The texture grows until everything fits. */
    built() {
        if (this.model) return this;
        for (const [tw, th] of [[32, 32], [64, 32], [64, 64], [128, 64], [128, 128], [256, 128], [256, 256]]) {
            const m = new Model(this.id, tw, th, 7);
            for (const bone of new Set(this.boxes.map((b) => b.bone))) m.bone(bone, null, [0, 0, 0]);
            for (const b of this.boxes) m.cube(b.bone, b.from, b.size, b.paint);
            try { m.pack(); } catch (e) { if (e.message === 'texture full') continue; throw e; }
            this.model = m;
            return this;
        }
        throw Error(`${this.id}: too large for a texture`);
    }
    /** {tw, th, data, glow} in a family's colors, for pictures outside the game. */
    texture(family) {
        const m = this.built().model, shown = SHOWN[family];
        return { tw: m.tw, th: m.th, data: tinted(m.tex, ...shown), glow: tinted(m.glow, ...shown) };
    }
    /** Textured quads in the part's space: {p, n, uv, tex}. */
    quads(family) {
        const tex = this.texture(family);
        return this.model.quads().map(({ p, n, uv }) => ({ p, n, uv, tex }));
    }
    /** The files the game would read. */
    write(folder) {
        const m = this.built().model, file = (end) => path.join(folder, this.id + end);
        fs.mkdirSync(folder, { recursive: true });
        const geo = m.geo();
        geo['minecraft:geometry'][0].description.texels_per_block = TEXELS;
        fs.writeFileSync(file('.geo.json'), JSON.stringify(geo) + '\n');
        fs.writeFileSync(file('.png'), png(m.tw, m.th, m.tex));
        if (m.glow.some((v, i) => i % 4 === 3 && v)) fs.writeFileSync(file('_glowmask.png'), png(m.tw, m.th, m.glow));
        const facts = { texels_per_block: TEXELS, picture_width: this.pictureWidth, sockets: this.sockets, sections: this.sections };
        fs.writeFileSync(file('.json'), JSON.stringify(facts) + '\n');
    }
}

/** Faces of unturned boxes that another box covers whole are never seen and need no quad. */
export function count(parts) {
    const boxes = parts.flatMap((p) => p.boxes), inside = (b, p) => [0, 1, 2].every((a) => p[a] > b.from[a] && p[a] < b.from[a] + b.size[a]);
    let seen = 0;
    for (const b of boxes) for (const F of Object.values(FACES)) {
        const [c0, c1, , c3] = F.c, n = 6;
        let open = false;
        for (let i = 0; i < n && !open; i++) for (let j = 0; j < n && !open; j++) {
            const s = (i + 0.5) / n, t = (j + 0.5) / n;
            const p = [0, 1, 2].map((a) => b.from[a] + b.size[a] * (c0[a] + (c1[a] - c0[a]) * s + (c3[a] - c0[a]) * t) + F.n[a] * 0.02);
            open = !boxes.some((o) => o !== b && inside(o, p));
        }
        if (open) seen++;
    }
    return { boxes: boxes.length, quads: boxes.length * 6, seen };
}

/** The reach of the parts: [[x0, x1], [y0, y1], [z0, z1]] in texels. */
export function bounds(parts) {
    const boxes = parts.flatMap((p) => p.boxes);
    return [0, 1, 2].map((a) => [Math.min(...boxes.map((b) => b.from[a])), Math.max(...boxes.map((b) => b.from[a] + b.size[a]))]);
}

/**
 * What Slop Combat's calibration wants of a weapon, from the model: the grip at zero, the weapon
 * along +Z, in blocks. +Y faces the edge (-x), +X the flat (-z). The sections are those the parts name, moved to the grip.
 */
export function calibration(parts, grip) {
    const tip = parts.find(p => p.sockets.tip).sockets.tip, sections = {};
    let far = Math.hypot(...tip.map((v, i) => v - grip[i])) * UNIT;
    for (const p of parts) for (const [name, s] of Object.entries(p.sections)) {
        sections[name] = s.points.map(([x, y, z]) => [grip[2] - z, grip[0] - x, y - grip[1]].map((v) => +(v * UNIT).toFixed(3)));
        far = Math.max(far, ...sections[name].map((q) => Math.hypot(...q)));
    }
    // No point of a section may lie farther from the grip than the length.
    const base = Math.ceil(far * 1000) / 1000;
    return { min: base, base, max: base, sections };
}

/** The shape that shows at a place of a flat drawing (../pix.mjs), or nothing. Later ones lie on top. */
export function top(shapes, u, v) {
    let found = null;
    for (const s of shapes) if (s.test(u, v)) found = s.k === 'erase' ? null : s;
    return found;
}
/** How thick a flat drawing's `d` is as a model, in texels: even, so that it lies about z 0. */
export const thick = (d) => 2 * Math.max(1, Math.round(d * 0.65));

/**
 * A flat drawing as boxes, for the weapons that are drawn already. The drawing lies along the
 * weapon, no longer corner to corner: its u becomes y and its v becomes x, `scale` texels to its
 * unit. `deep(shape, u, v)` says how thick it is at a place, so that what the drawing only shades
 * (a bevel, a groove, a thick back) becomes shape. Neighbours of one thickness share a box, and
 * the drawing's own shading is the texture.
 *
 * @param field [x0, y0, x1, y1] in texels: where to look for it
 */
export function plate(part, shapes, { scale = 1, field, deep = (s) => thick(s.d), bone }) {
    const [x0, y0, x1, y1] = field, w = x1 - x0, h = y1 - y0;
    const at = (x, y) => top(shapes, y / scale, x / scale);
    const depth = new Int16Array(w * h);
    for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
        const x = x0 + i + 0.5, y = y0 + j + 0.5, s = at(x, y);
        if (s) depth[j * w + i] = deep(s, y / scale, x / scale);
    }
    const paint = (f, fw, fh, random, cube) => {
        const [c0, c1, , c3] = FACES[f].c, n = FACES[f].n;
        return (i, j) => {
            const a = (i + 0.5) / fw, b = (j + 0.5) / fh;
            const p = [0, 1].map((k) => cube.from[k] + cube.size[k] * (c0[k] + (c1[k] - c0[k]) * a + (c3[k] - c0[k]) * b) - n[k] * 0.5);
            // A side shows what the texel behind it shows.
            const cell = p.map((v, k) => Math.min(cube.from[k] + cube.size[k] - 0.5, Math.max(cube.from[k] + 0.5, Math.floor(v) + 0.5)));
            const s = at(...cell), u = cell[1] / scale, v = cell[0] / scale, r = random();
            if (!s) return [0, 0, 0, 0, 0];
            let level = s.shade ? s.shade(u, v) : 2;
            if (s.worn && r < s.worn) level -= 1;
            // The rim is a step darker, as the outline of the flat picture is.
            if (n[2] === 0 && s.k !== 'light' && level > 1) level -= 1;
            return rgba(s.worn && r < s.worn * 0.4 && s.k === 'm' ? 'fleck' : s.k, clamp(level));
        };
    };
    // The longest run along the weapon first, then as broad as it stays one thickness.
    const done = new Uint8Array(w * h);
    for (let i = 0; i < w; i++) for (let j = 0; j < h; j++) {
        const d = depth[j * w + i];
        if (!d || done[j * w + i]) continue;
        let long = 1;
        while (j + long < h && !done[(j + long) * w + i] && depth[(j + long) * w + i] === d) long++;
        let broad = 1;
        const free = (col) => { for (let k = j; k < j + long; k++) if (done[k * w + col] || depth[k * w + col] !== d) return false; return true; };
        while (i + broad < w && free(i + broad)) broad++;
        for (let k = j; k < j + long; k++) for (let c = i; c < i + broad; c++) done[k * w + c] = 1;
        part.box([x0 + i, y0 + j, -d / 2], [broad, long, d], paint, bone);
    }
    return part;
}
