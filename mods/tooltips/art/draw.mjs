// Draws the frame pictures and writes the styles that use them:
//
//   node mods/tooltips/art/draw.mjs
//
// The mod's own styles go to its resources. Both directions are also drawn as resource packs under
// art/preview, with frames for our weapons, to compare them.
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import { Picture } from './pix.mjs';

const here = path.dirname(url.fileURLToPath(import.meta.url));

// The frame's cells are 16 pixels and start 8 outside the box, so the box edge is row 8 and the
// border line row 9. Text starts at row 12: nothing may be drawn there.
const CELL = 16;
const CLEAR = 11;
const FRAMES = 8;

const iron = { d: '#24232a', m: '#4a4852', l: '#75727c', h: '#a19da3', r: '#5e3a28', o: '#0a090c' };
const thorn = { d: '#2a1a18', m: '#4b302a', l: '#74503f', t: '#c2b194' };
const bone = { d: '#5d5344', m: '#978a70', l: '#c6b998', h: '#e3d9bd', o: '#0e0906' };
const parchment = { d: '#4f4230', m: '#83704f', l: '#ab966c' };
// The accent pictures are gray and take the rarity color in the game.
const tint = { d: '#7a7a7a', m: '#b4b4b4', l: '#e4e4e4', h: '#ffffff' };
const gray = (v) => {
    const c = Math.round(Math.max(0, Math.min(255, v))).toString(16).padStart(2, '0');
    return `#${c}${c}${c}`;
};

/** How bright something glows at this moment, from 0 to 1, once around the loop. */
const pulse = (frame, offset = 0) => 0.5 - 0.5 * Math.cos(((frame / FRAMES) + offset) * 2 * Math.PI);

// ---- shared parts ----

const rivet = (base, accent, x, y, bright = 0.6) => {
    base.rect(x - 1, y - 1, 3, 3, iron.o);
    accent.set(x, y, gray(150 + 105 * bright));
    base.set(x, y, iron.m);
};

/** A cut stone, its shape tinted by rarity. */
function stone(base, accent, cx, cy, r, glow = 0.5) {
    for (let y = -r; y <= r; y++) {
        for (let x = -r; x <= r; x++) {
            const d = Math.abs(x) + Math.abs(y);
            if (d > r + 1) continue;
            base.set(cx + x, cy + y, d > r ? iron.l : iron.d);
            if (d <= r) accent.set(cx + x, cy + y, gray(110 + (x + y < 0 ? 70 : 0) + 75 * glow - d * 8));
        }
    }
}

// ---- direction A: iron and thorn ----

function ironCorner(grade, frame) {
    const base = new Picture(CELL, CELL), accent = new Picture(CELL, CELL);
    const len = [8, 11, 13, 14, 16, 16][grade - 1];
    // The bracket around the corner of the box.
    base.rect(7, 7, len - 7, 3, iron.m);
    base.rect(7, 7, 3, len - 7, iron.m);
    base.line(7, 7, len - 1, 7, iron.l);
    base.line(7, 7, 7, len - 1, iron.l);
    base.line(10, 9, len - 1, 9, iron.d);
    base.line(9, 10, 9, len - 1, iron.d);
    base.set(len - 2, 8, iron.r);
    base.set(8, len - 2, iron.r);
    if (grade >= 2) {
        // A plate with its point outward.
        base.rect(5, 5, 6, 6, iron.m);
        base.line(5, 5, 10, 5, iron.h);
        base.line(5, 5, 5, 10, iron.l);
        base.set(4, 4, iron.h);
        base.set(10, 10, iron.d);
    }
    if (grade >= 3) {
        // Thorns grow out of the plate, more and longer with each grade.
        const long = grade - 3;
        base.line(5, 5, 2 - Math.min(long, 1), 2 - Math.min(long, 1), thorn.l);
        base.set(1 - Math.min(long, 1), 1 - Math.min(long, 1), thorn.t);
        for (const [x, y, dx, dy] of [[11, 6, 2, -3], [6, 11, -3, 2], ...(grade >= 4 ? [[14, 6, 1, -3], [6, 14, -3, 1]] : []),
            ...(grade >= 5 ? [[9, 5, -1, -4], [5, 9, -4, -1]] : [])]) {
            base.line(x, y, x + dx, y + dy, thorn.m);
            base.set(x + dx, y + dy, thorn.t);
        }
    }
    base.outline(iron.o);
    rivet(base, accent, 8, 8, grade >= 6 ? pulse(frame) : 0.6);
    if (grade >= 2) rivet(base, accent, grade >= 5 ? 14 : len - 2, 8, grade >= 6 ? pulse(frame, -0.25) : 0.4);
    if (grade >= 2) rivet(base, accent, 8, grade >= 5 ? 14 : len - 2, grade >= 6 ? pulse(frame, -0.25) : 0.4);
    return [base, accent];
}

/** The top edge, which repeats. Its left and right are the same drawing turned. */
function ironEdge(grade, frame) {
    const base = new Picture(CELL, CELL), accent = new Picture(CELL, CELL);
    if (grade >= 3 && grade < 5) {
        base.line(0, 8, 15, 8, iron.m);
        base.line(4, 7, 5, 7, iron.l);
        if (grade >= 4) {
            base.line(11, 8, 12, 5, thorn.m);
            base.set(12, 4, thorn.t);
        }
    }
    if (grade >= 5) {
        // A thorn vine winding along the iron.
        for (let x = 0; x < CELL; x++) {
            const y = 7 + Math.round(1.6 * Math.sin((x / CELL) * 2 * Math.PI));
            base.set(x, y, thorn.m);
            base.set(x, y - 1, thorn.l);
        }
        for (const [x, y, dx, dy] of [[3, 7, 2, -4], [11, 5, -1, -3], [7, 6, 1, -2]]) {
            base.line(x, y, x + dx, y + dy, thorn.m);
            base.set(x + dx, y + dy, thorn.t);
        }
    }
    base.outline(iron.o);
    if (grade >= 6) {
        // An ember creeping along the vine.
        for (let x = 0; x < CELL; x++) {
            const near = pulse(frame, -x / CELL) ** 4;
            const y = 7 + Math.round(1.6 * Math.sin((x / CELL) * 2 * Math.PI));
            if (near > 0.08) {
                accent.set(x, y, gray(90 + 165 * near));
                accent.set(x, y - 1, gray(130 + 125 * near));
            }
        }
    }
    return [base, accent];
}

function ironCrest(grade, frame, named) {
    const w = 40, h = 13;
    const base = new Picture(w, h), accent = new Picture(w, h);
    const c = 20;
    if (named) {
        // A small headstone among nails, with a grave light under its cross.
        base.rect(c - 5, 2, 10, 10, iron.m);
        base.rect(c - 4, 1, 8, 1, iron.m);
        base.line(c - 4, 1, c + 3, 1, iron.h);
        base.line(c - 5, 2, c - 5, 11, iron.l);
        base.line(c + 4, 3, c + 4, 11, iron.d);
        base.line(c - 7, 11, c + 6, 11, thorn.m);
        for (const s of [-1, 1]) {
            base.line(c + s * 7, 10, c + s * 16, 9, thorn.m);
            for (const [x, y] of [[9, 5], [13, 6], [17, 6]]) {
                base.line(c + s * x, 9, c + s * (x + 1), y, thorn.l);
                base.set(c + s * (x + 1), y - 1, thorn.t);
            }
        }
        base.outline(iron.o);
        const glow = pulse(frame) * 0.5 + pulse(frame * 3, 0.3) * 0.5;
        base.rect(c - 1, 3, 2, 7, iron.o);
        base.rect(c - 3, 5, 6, 2, iron.o);
        accent.rect(c - 1, 3, 2, 7, gray(50 + 205 * glow));
        accent.rect(c - 3, 5, 6, 2, gray(50 + 200 * glow));
    } else {
        const size = grade >= 5 ? 4 : grade >= 3 ? 3 : 2;
        const reach = [0, 6, 9, 13, 18, 18][grade - 1];
        base.rect(c - reach, 8, reach * 2, 2, iron.m);
        base.line(c - reach, 8, c + reach - 1, 8, iron.l);
        for (const s of [-1, 1]) {
            const x = (n) => (s < 0 ? c - 1 - n : c + n);
            if (grade >= 3) {
                // Nails standing around the stone.
                for (const [n, top] of [[5, 4], ...(grade >= 4 ? [[9, 3]] : []), ...(grade >= 5 ? [[13, 4], [16, 6]] : [])]) {
                    base.line(x(n), 8, x(n + 1), top, thorn.m);
                    base.set(x(n + 1), top - 1, thorn.t);
                }
            }
            if (grade >= 5) {
                base.line(x(2), 4, x(5), 1, thorn.l);
                base.set(x(6), 0, thorn.t);
            }
        }
        base.outline(iron.o);
        if (grade >= 6) {
            // An eye that opens and shuts.
            const open = [0, 0, 1, 2, 3, 3, 2, 1][frame];
            base.rect(c - 5, 5, 10, 7, iron.d);
            base.line(c - 4, 4, c + 3, 4, iron.h);
            base.line(c - 4, 12, c + 3, 12, iron.m);
            if (open === 0) {
                base.line(c - 4, 8, c + 3, 8, iron.o);
                accent.line(c - 3, 9, c + 2, 9, tint.d);
            } else {
                accent.rect(c - 4, 8 - open, 8, 2 * open + 1, tint.m);
                accent.rect(c - 2, 8 - open, 4, 2 * open + 1, tint.h);
                base.rect(c - 1, 8 - open, 2, 2 * open + 1, iron.o);
                accent.rect(c - 1, 8 - open, 2, 2 * open + 1, '#00000000');
            }
        } else {
            stone(base, accent, c, 7, size);
        }
    }
    return [base, accent];
}

function ironFoot(grade, frame) {
    const base = new Picture(24, 8), accent = new Picture(24, 8);
    base.line(5, 2, 18, 2, iron.m);
    for (const s of [-1, 1]) {
        base.line(12 + s * 3, 3, 12 + s * 7, 5, thorn.m);
        base.set(12 + s * 8, 6, thorn.t);
    }
    base.line(11, 3, 11, grade >= 5 ? 6 : 5, iron.l);
    base.line(12, 3, 12, grade >= 5 ? 5 : 4, iron.d);
    base.outline(iron.o);
    rivet(base, accent, 12, 2, grade >= 6 ? pulse(frame, 0.5) : 0.7);
    return [base, accent];
}

// ---- direction B: bone, wax and parchment ----

/** A torn parchment edge outward of the box, along rows 5 to 9. */
function torn(picture, from, to, vertical) {
    for (let i = from; i < to; i++) {
        const top = [6, 6, 5, 5, 6, 7, 6, 6, 5, 6, 6, 6, 7, 6, 5, 6][i % 16];
        const put = (row, color) => (vertical ? picture.set(row, i, color) : picture.set(i, row, color));
        for (let row = top; row <= 9; row++) put(row, row === top ? parchment.l : row === 9 ? parchment.d : parchment.m);
        if (i % 16 === 3 || i % 16 === 10) put(7, parchment.d);
        if (i % 16 === 11) put(8, parchment.l);
    }
}

/** A blob of sealing wax, tinted by rarity. */
function seal(base, accent, cx, cy, r, glow = 0.5) {
    for (let y = -r - 1; y <= r + 1; y++) {
        for (let x = -r - 1; x <= r + 1; x++) {
            const d = Math.hypot(x, y * 1.1) + (((x * 7 + y * 3) % 5 === 0) ? 0.5 : 0);
            if (d > r + 0.7) continue;
            base.set(cx + x, cy + y, bone.o);
            if (d <= r) accent.set(cx + x, cy + y, gray(105 + (x + y < 0 ? 55 : 0) + 45 * glow));
        }
    }
    // The pressed mark.
    if (r >= 3) {
        accent.line(cx, cy - r + 1, cx, cy + r - 2, gray(60));
        accent.line(cx - 1, cy - 1, cx + 1, cy - 1, gray(60));
    }
}

const knuckle = ['.hl.', 'hllm', 'lmmd', '.md.'];

function flame(accent, base, x, y, frame, offset) {
    const shape = [['.h.', '.h.', 'hhh', 'mhm', '.m.'], ['h..', 'hh.', 'hhh', 'mhm', '.m.'],
        ['..h', '.hh', 'hhh', 'mhm', '.m.'], ['...', '...', '.h.', 'mhm', '.m.']];
    accent.stamp(x - 1, y - 1, shape[(frame + offset) % 4], tint);
}

function boneCorner(grade, frame) {
    const base = new Picture(CELL, CELL), accent = new Picture(CELL, CELL);
    torn(base, 8, CELL, false);
    torn(base, 8, CELL, true);
    if (grade <= 2) {
        // A folded corner held by a nail.
        base.stamp(6, 6, ['llllll', 'lmmmm.', 'lmmm..', 'lmm...', 'lm....', 'l.....'], parchment);
    } else {
        // Bones laid around the corner, a knuckle at each end.
        const len = grade >= 5 ? 14 : grade >= 4 ? 13 : 11;
        base.rect(8, 7, len - 7, 2, bone.m);
        base.line(8, 7, len, 7, bone.l);
        base.rect(7, 8, 2, len - 7, bone.m);
        base.line(7, 8, 7, len, bone.l);
        base.stamp(len - 1, 6, knuckle, bone);
        base.stamp(6, len - 1, knuckle, bone);
        base.stamp(5, 5, ['.hhl.', 'hhllm', 'hllmm', 'llmmd', '.mmd.'], bone);
    }
    if (grade >= 4) {
        // Ribs curling outward.
        base.line(9, 5, 7, 2, bone.l);
        base.line(7, 2, 4, 1, bone.m);
        base.line(5, 9, 2, 7, bone.l);
        base.line(2, 7, 1, 4, bone.m);
    }
    if (grade >= 5) {
        base.line(13, 6, 11, 3, bone.m);
        base.set(10, 2, bone.h);
        base.line(6, 13, 3, 11, bone.m);
        base.set(2, 10, bone.h);
    }
    base.outline(bone.o);
    if (grade >= 2 && grade < 6) seal(base, accent, 7, 7, grade >= 5 ? 2 : 1);
    if (grade === 1) rivet(base, accent, 8, 8);
    return [base, accent];
}

/** On the two top corners of an animated frame a candle stands where the others have their seal. */
function candle(corner, frame, offset) {
    const [base, accent] = corner;
    const wax = new Picture(CELL, CELL);
    wax.rect(5, 6, 5, 4, bone.l);
    wax.line(5, 6, 5, 9, bone.h);
    wax.line(9, 6, 9, 9, bone.m);
    wax.line(10, 9, 10, 9 + [0, 0, 1, 1, 1, 0, 0, 0][(frame + offset) % 8], bone.l);
    wax.line(7, 5, 7, 5, bone.d);
    wax.outline(bone.o);
    const out = new Picture(CELL, CELL), glow = new Picture(CELL, CELL);
    out.draw(base, 0, 0);
    out.draw(wax, 0, 0);
    glow.draw(accent, 0, 0);
    flame(glow, out, 7, 1, frame, offset);
    return [out, glow];
}

function boneEdge(grade, frame) {
    const base = new Picture(CELL, CELL), accent = new Picture(CELL, CELL);
    torn(base, 0, CELL, false);
    if (grade >= 4) {
        // A spine lying along the parchment, denser with each grade.
        for (const x of grade >= 5 ? [2] : [5]) {
            base.stamp(x, 6, ['.llll.', 'lhhllm', '.mmmd.'], bone);
            if (grade >= 5) base.stamp(x + 7, 7, ['llm', 'mmd'], bone);
        }
    }
    base.outline(bone.o);
    return [base, accent];
}

function boneCrest(grade, frame, named) {
    const w = 40, h = 13;
    const base = new Picture(w, h), accent = new Picture(w, h);
    const c = 20;
    const glow = grade >= 6 ? pulse(frame) : 0.5;
    if (named) {
        // A bone headstone, two candle stubs beside it.
        base.rect(c - 5, 3, 10, 9, bone.m);
        base.rect(c - 4, 1, 8, 2, bone.m);
        base.line(c - 4, 1, c + 3, 1, bone.h);
        base.line(c - 5, 3, c - 5, 11, bone.l);
        base.line(c + 4, 3, c + 4, 11, bone.d);
        base.rect(c - 1, 3, 2, 7, bone.o);
        base.rect(c - 3, 5, 6, 2, bone.o);
        for (const x of [c - 11, c + 9]) {
            base.rect(x, 7, 3, 5, bone.l);
            base.line(x + 2, 7, x + 2, 11, bone.m);
        }
        base.line(c - 16, 11, c + 15, 11, bone.d);
        base.outline(bone.o);
        flame(accent, base, c - 10, 2, frame, 0);
        flame(accent, base, c + 10, 2, frame, 2);
        accent.rect(c - 1, 3, 2, 7, gray(90 + 120 * glow));
        accent.rect(c - 3, 5, 6, 2, gray(90 + 120 * glow));
    } else {
        const reach = [0, 6, 9, 13, 18, 18][grade - 1];
        if (grade >= 4) {
            for (const s of [-1, 1]) {
                const x = (n) => (s < 0 ? c - 1 - n : c + n);
                // A spine running out from the seal.
                for (let n = 5; n < reach; n += 4) {
                    base.stamp(Math.min(x(n), x(n + 2)), 7, ['hhl', 'lmm', '.d.'], bone);
                    base.set(x(n + 1), 6, bone.l);
                    if (grade >= 5) base.set(x(n + 1), 5, bone.m);
                }
                if (grade >= 5) {
                    base.line(x(4), 5, x(9), 1, bone.l);
                    base.set(x(10), 0, bone.h);
                }
            }
        }
        base.outline(bone.o);
        seal(base, accent, c, 7, grade >= 5 ? 5 : grade >= 4 ? 4 : grade >= 3 ? 3 : 2, glow);
    }
    return [base, accent];
}

function boneFoot(grade, frame) {
    const base = new Picture(24, 8), accent = new Picture(24, 8);
    torn(base, 6, 18, false);
    const base2 = new Picture(24, 8);
    base2.stamp(9, 1, ['.hllm.', 'hllmmd', '.mmdd.'], bone);
    base2.outline(bone.o);
    const out = new Picture(24, 8);
    out.rect(7, 2, 10, 2, parchment.d);
    out.draw(base2, 0, 0);
    // Wax dripping from under the knuckle.
    const fall = grade >= 6 ? [0, 0, 1, 1, 2, 2, 0, 0][frame] : 1;
    accent.line(8, 3, 8, 4 + fall, gray(170));
    accent.line(15, 3, 15, 5, gray(130));
    accent.line(12, 4, 12, 4 + (grade >= 5 ? 2 : 1), gray(190));
    return [out, accent];
}

// ---- files ----

/** Puts the corner and edge into a sheet of three by three cells, mirrored for the other sides. */
function sheet(corner, edge, topCorner) {
    const out = new Picture(CELL * 3, CELL * 3);
    const turned = new Picture(CELL, CELL);
    for (let y = 0; y < CELL; y++) for (let x = 0; x < CELL; x++) turned.set(x, y, edge.get(y, x));
    const clear = (cell, keep) => {
        const c = new Picture(CELL, CELL);
        for (let y = 0; y < CELL; y++) for (let x = 0; x < CELL; x++) if (keep(x, y) && cell.get(x, y)) c.set(x, y, cell.get(x, y));
        return c;
    };
    const top = clear(topCorner, (x, y) => x < CLEAR || y < CLEAR);
    const bottom = clear(corner, (x, y) => x < CLEAR || y < CLEAR);
    out.draw(top, 0, 0);
    out.draw(top, 2 * CELL, 0, true);
    out.draw(bottom, 0, 2 * CELL, false, true);
    out.draw(bottom, 2 * CELL, 2 * CELL, true, true);
    out.draw(clear(edge, (x, y) => y < CLEAR), CELL, 0);
    out.draw(clear(edge, (x, y) => y < CLEAR), CELL, 2 * CELL, false, true);
    out.draw(clear(turned, (x) => x < CLEAR), 0, CELL);
    out.draw(clear(turned, (x) => x < CLEAR), 2 * CELL, CELL, true);
    return out;
}

function stack(pictures) {
    const out = new Picture(pictures[0].width, pictures[0].height * pictures.length);
    pictures.forEach((p, i) => out.draw(p, 0, i * p.height));
    return out;
}

const directions = {
    a: {
        name: 'Iron and Thorn',
        background: ['#fc0b0a0e', '#fc121015'],
        border: ['#ff6a666e', '#ff38353c'],
        corner: ironCorner,
        edge: ironEdge,
        crest: ironCrest,
        foot: ironFoot,
    },
    b: {
        name: 'Reliquary',
        background: ['#fc120d0a', '#fc0b0807'],
        border: ['#ff7a6848', '#ff453826'],
        corner: boneCorner,
        topCorner: (grade, frame, side) => (grade >= 6 ? candle(boneCorner(grade, frame), frame, side) : boneCorner(grade, frame)),
        edge: boneEdge,
        crest: boneCrest,
        foot: boneFoot,
    },
};

// Each style's grade of ornament, rarity color and what it is for. Ornaments grow with the grade,
// so the rarity reads without color.
const vanilla = (match) => ({ match });
const styles = {
    uncommon: { grade: 2, accent: '#d8c95a', picture: true, ...vanilla({ rarities: ['uncommon'] }) },
    rare: { grade: 3, accent: '#4fc4d8', picture: true, ...vanilla({ rarities: ['rare'] }) },
    epic: { grade: 4, accent: '#c468d8', picture: true, ...vanilla({ rarities: ['epic'] }) },
    netherite: {
        grade: 3, accent: '#a5705c', picture: true,
        ...vanilla({ items: ['sword', 'pickaxe', 'axe', 'shovel', 'hoe', 'helmet', 'chestplate', 'leggings', 'boots'].map((p) => `minecraft:netherite_${p}`) }),
    },
    // For the pictures only: the weapons' own styles come with issue 130.
    w_common: { grade: 1, accent: '#a8a8a8', picture: true },
    w_uncommon: { grade: 2, accent: '#5bae4a', picture: true },
    w_rare: { grade: 3, accent: '#4f7bd9', picture: true },
    w_epic: { grade: 4, accent: '#9b59d0', picture: true },
    w_legendary: { grade: 5, accent: '#e0902f', picture: true },
    w_tier5: { grade: 6, accent: '#e0602f', picture: true },
    w_gravemaker: { grade: 6, accent: '#7fd8b0', picture: true, named: true },
};

/** The direction the mod itself ships: 'a' or 'b'. Change it and run this script. */
const CHOSEN = 'a';

/** Writes some of the styles and their pictures into a resource pack or the mod's resources. */
function draw(pack, direction, ids) {
    const write = (file, data) => {
        fs.mkdirSync(path.dirname(path.join(pack, file)), { recursive: true });
        fs.writeFileSync(path.join(pack, file), data);
    };
    /** Writes a picture and its tinted layer, and returns how a style refers to them. */
    const art = (name, frames, draw) => {
        const made = Array.from({ length: frames }, (_, f) => draw(f));
        write(`assets/slop_tooltips/textures/tooltip/${name}.png`, stack(made.map((m) => m[0])).png());
        write(`assets/slop_tooltips/textures/tooltip/${name}_accent.png`, stack(made.map((m) => m[1])).png());
        return {
            texture: `slop_tooltips:textures/tooltip/${name}.png`,
            accent_texture: `slop_tooltips:textures/tooltip/${name}_accent.png`,
            frames,
            frame_ticks: 4,
        };
    };

    for (const id of ids) {
        const style = styles[id];
        const { grade, named } = style;
        const frames = grade >= 6 ? FRAMES : 1;
        const corners = (f, side) => (direction.topCorner ?? direction.corner)(grade, f, side);
        const frameArt = art(`${id}_frame`, frames, (f) => {
            const [corner, cornerAccent] = direction.corner(grade, f);
            const [top, topAccent] = corners(f, 0);
            const [edge, edgeAccent] = direction.edge(grade, f);
            return [sheet(corner, edge, top), sheet(cornerAccent, edgeAccent, topAccent)];
        });
        const json = {
            background: direction.background,
            border: direction.border,
            accent: style.accent,
            frame: { art: frameArt },
            divider: direction.border[0],
            item_picture: style.picture,
        };
        if (grade >= 2) {
            json.crest = { art: art(`${id}_crest`, frames, (f) => direction.crest(grade, f, named)), width: 40, height: 13, rise: 9 };
        }
        if (grade >= 4) {
            json.foot = { art: art(`${id}_foot`, frames, (f) => direction.foot(grade, f)), width: 24, height: 8, rise: 4 };
        }
        if (style.match) json.match = style.match;
        write(`assets/slop_tooltips/tooltip_styles/${id}.json`, JSON.stringify(json, null, 2) + '\n');
    }
}

for (const [letter, direction] of Object.entries(directions)) {
    const pack = path.join(here, 'preview', letter);
    fs.rmSync(pack, { recursive: true, force: true });
    fs.mkdirSync(pack, { recursive: true });
    const meta = { pack: { pack_format: 34, description: `Tooltip frames: ${direction.name}` } };
    fs.writeFileSync(path.join(pack, 'pack.mcmeta'), JSON.stringify(meta, null, 2) + '\n');
    draw(pack, direction, Object.keys(styles));
}
const own = Object.keys(styles).filter((id) => !id.startsWith('w_'));
const resources = path.join(here, '../src/main/resources');
// Everything generated goes first, so nothing of the other direction or of a removed style stays.
const assets = path.join(resources, 'assets/slop_tooltips');
fs.rmSync(path.join(assets, 'textures/tooltip'), { recursive: true, force: true });
for (const file of fs.readdirSync(path.join(assets, 'tooltip_styles'))) {
    // minimal.json is written by hand.
    if (file !== 'minimal.json') fs.rmSync(path.join(assets, 'tooltip_styles', file));
}
draw(resources, directions[CHOSEN], own);
