// The three cuts of Slop Armor in the metals that change how one plays, at Common. The cut says how heavy it is: wound cloth with a little metal,
// scales on a coat, or plates. The body of a cut is the same for every metal. Which metal it is shows in how it was made:
//   steady    lies level, is cut square, closes with one heavy piece in the middle of what it holds
//   quick     is wound and laid at one slant, and its ends run out behind
//   reckless  no two sides alike, torn hems, and something always stands off
import { begin } from './armor.mjs';
import { ray, scales, skin, strip } from './matter.mjs';
import { metals } from './metals.mjs';

const leather = [[92, 62, 46], [70, 48, 38]];
const hide = (f, w, h) => (x, y) => { const c = leather[(x * 5 + y * 3) % 7 === 0 ? 1 : 0], k = f === 'up' || y === 0 ? 1.2 : y === h - 1 ? 0.7 : 1; return [...c.map((v) => v * k), 0]; };

/** A small piece of the metal, as each of them is used where something is held together. out: which way it faces. */
function bit(f, id, bone, [x, y, z], out, k = 1) {
    const S = skin(id, { base: 4, plain: true }), D = skin(id, { base: 2.4, plain: true }), side = Math.abs(out[0]) > 0.5, o = (d) => [x + out[0] * d, y, z + out[2] * d], flat = (w, h, d) => (side ? [d, h, w] : [w, h, d]);
    if (id === 'riftsteel') { const p = o(0.1); f.box(bone, p, [1.7 * k, 1.7 * k, 1.5 * k], S).box(bone, [p[0] + (side ? 0 : 0.8 * k), p[1] - 0.8 * k, p[2] + (side ? 0.8 * k : 0)], [1.1 * k, 1.1 * k, 1.2 * k], D); }
    if (id === 'skyiron') for (const i of [0, 1]) f.bar(bone, [x - out[0] * 0.2 + (side ? 0 : 1.6 * k), y + 0.9 * k - i, z - (side ? 1.2 * k : 0) + out[2] * 0.4], [x + out[0] * 0.9 * k - (side ? 0 : 1.8 * k), y + (side ? 1.6 * k : -0.9 * k) - i, z + (side ? 3.2 + i : out[2] > 0 ? 1 : 0) * k + out[2] * 0.4], 0.55 * k, i ? D : S);
    // A splinter or two, driven in at a slant.
    if (id === 'cobalt') for (const [i, l] of [[0, 3.4], [1, 2.2]]) f.bar(bone, [x - (side ? 0 : 1.1 * k - i * 0.9), y - 0.9 * k, z - (side ? 1.1 * k - i * 0.9 : 0)], [x + out[0] * 0.8 + (side ? 0 : l * 0.35 * k + i * 0.9), y - 0.9 * k + l * 0.8 * k, z + out[2] * 0.7 + (side ? l * 0.45 * k + i * 0.9 : 0)], (0.75 - i * 0.2) * k, i ? D : S);
    // Two leaves, not quite in step.
    if (id === 'wraithsteel') f.box(bone, o(0.05), flat(2.6 * k, 1.4 * k, 0.5), S, side ? [16, 0, 0] : [0, 0, 16]).box(bone, [o(0.4)[0] + (side ? 0 : 0.7 * k), y - 0.7 * k, o(0.4)[2] + (side ? 0.7 * k : 0)], flat(2.6 * k, 1.1 * k, 0.4), skin(id, { base: 2.2, odd: true, plain: true }), side ? [16, 0, 0] : [0, 0, 16]);
    // The end of a vessel, bent over like a hook.
    if (id === 'bloodiron') f.curve(bone, [[x - (side ? 0 : 1.3 * k), y - 1.3 * k, z - (side ? 1.3 * k : 0), 0.9 * k], [x + out[0] * 0.6, y - 0.2 * k, z + out[2] * 0.6, 1 * k], [x + out[0] * 0.7 + (side ? 0 : 0.9 * k), y + 1 * k, z + out[2] * 0.7 + (side ? 0.9 * k : 0), 0.7 * k], [x + out[0] * 0.5 + (side ? 0 : 0.5 * k), y + 1.9 * k, z + out[2] * 0.5, 0.35]], () => skin(id, { base: 2.8, plain: true, rim: 0, fall: 0.6 }), 7);
    // A staple, and what it holds shut.
    if (id === 'wrathsteel') f.box(bone, o(0), flat(0.8 * k, 3 * k, 0.4), skin(id, { base: 2.2, odd: true, plain: true }), side ? [8, 0, 0] : [0, 0, 8]).box(bone, o(0.3), flat(2.8 * k, 0.55, 0.5), skin(id, { base: 5.4, plain: true }), side ? [-9, 0, 0] : [0, 0, -9]);
    if (id === 'eclipse') { const p = o(0.1); f.box(bone, p, [1.9 * k, 1.9 * k, 1.2 * k], S, [0, 0, 30]).box(bone, o(0.5), [1 * k, 1 * k, 0.9 * k], D, [0, 0, 12]).curve(bone, [[...p, 0.4], [p[0] + out[0] + 0.7 * k, p[1] + 1.6 * k, p[2] + out[2] * k, 0.35], [p[0] + out[0] * 1.8 + 2.2 * k, p[1] + 2.5 * k, p[2] + out[2] * 1.7 * k, 0.3], [p[0] + out[0] * 2.2 + 3.6 * k, p[1] + 1.7 * k, p[2] + out[2] * 2.2 * k, 0.3]], (i, n) => ray(id, 2.4 - (2.4 * i) / n, 2.4 - (2.4 * (i + 1)) / n), 6); }
}
const FRONT = [0, 0, -1], BACK = [0, 0, 1];

/** Turns of cloth round something. Steady ones lie level, quick ones all lean one way, reckless ones as they come. */
function wind(f, id, bone, [x, z], from, to, turns, [w, d], { s = 1, thread = 2, skip = [] } = {}) {
    const h = (from - to) / turns, line = metals[id].line;
    for (let i = 0; i < turns; i++) {
        if (skip.includes(i)) continue;
        const tilt = line === 'steady' ? 0 : line === 'quick' ? 9 : [11, -7, 4, -13, 8, -5][(i + (s < 0 ? 2 : 0)) % 6], out = (i % 2) * 0.24;
        f.box(bone, [x, from - h * (i + 0.5), z], [w + out, h + (line === 'steady' ? 0.05 : 0.45), d + out], strip(id, { thread: i % thread === 1, dark: i % 2 ? 0.88 : 1.06 }), line === 'quick' ? [-tilt, 0, tilt * 0.6] : [0, 0, tilt * 0.7]);
    }
}
/** An end of cloth that hangs or trails, with something of the metal at its tip. */
function end(f, id, bone, pts, w = 1.4) { f.path(bone, pts.map((p) => [...p, [w, 0.35]]), () => strip(id, { dark: 0.95 })); }

function wrap(id, slim) {
    const f = begin(`${id}_wrap`, slim, 1), line = metals[id].line, steady = line === 'steady', quick = line === 'quick', C = (o) => strip(id, o);
    f.piece('helmet');
    f.box('head', [0, 28.6, 4.5], [8.9, 8.4, 0.7], C({ dark: 0.8 })).box('head', [0, 32.5, 0], [8.9, 1, 9.2], C({ dark: 0.9 }));
    for (const s of [1, -1]) f.box('head', [4.35 * s, 28.6, 0.2], [0.7, 8.4, 8.8], C({ dark: 0.8 }));
    wind(f, id, 'head', [0, 0], 33, 30.4, 2, [9.2, 9.4], { thread: 2 }); wind(f, id, 'head', [0, 0], 27.4, 24.2, 3, [9.2, 9.4], { thread: 3 });
    f.piece('chestplate');
    wind(f, id, 'body', [0, 0], 24.2, 13.4, 7, [9.2, 5.3], { thread: 3 });
    // How it closes in front, and what holds it behind.
    if (steady) f.box('body', [0, 18.8, -2.9], [2.2, 10.6, 0.6], C({ dark: 0.72 })).box('body', [0, 18.8, 2.95], [2.2, 10.6, 0.6], C({ dark: 0.72 }));
    else for (const z of [-2.9, 2.95]) f.box('body', [quick ? 0 : 0.8, 19.2, z], [1.8, quick ? 12.4 : 10.8, 0.5], C({ thread: 1 }), [0, 0, quick ? 38 * Math.sign(z) : 32]);
    for (const { u, f: fa, s, w, A, O } of f.sides) {
        if (line === 'reckless' && s < 0) f.box(u, [A(0.3), 23.4, 0], [w + 1.6, 2.8, 5.8], C({ jag: 0.6 }), [0, 0, 9]);
        wind(f, id, u, [A(0), 0], 24, 18.6, 4, [w + 0.9, 4.9], { s }); wind(f, id, fa, [A(0), 0], 17.6, 13, 3, [w + 0.9, 4.9], { s, thread: 3 });
    }
    f.piece('leggings');
    f.box('body', [0, 12.9, 0], [9.4, 1.3, 5.6], hide);
    for (const [b, z, q] of [['skirt_front', -2.9, 1], ['skirt_back', 2.9, 1.15]]) for (const x of [-2.5, 0, 2.5]) { const l = steady ? 5 : quick ? 5 + (b === 'skirt_back' ? 2 + x * 0.6 : 0) : 5 + ((x * 7 + z * 3) % 3); f.box(b, [x, 12.4 - (l * q) / 2, z], [2.7, l * q, 0.45], C({ jag: steady ? 0 : quick ? 0.12 : 0.5, dark: x ? 0.95 : 0.82, thread: 0 }), quick ? [0, 0, -8] : [0, 0, 0]); if (steady) f.box(b, [x, 12.6 - l * q, z], [2.7, 0.6, 0.6], skin(id, { base: 3.6, plain: true })); }
    // A steady one hangs square and long, and is broad over the shoulders, where the others trail or tear.
    if (steady) for (const [b, z] of [['skirt_front', -3.3], ['skirt_back', 3.3]]) f.box(b, [0, 8.6, z], [5.4, 8.2, 0.4], C({ dark: 0.78 })).box(b, [0, 4.8, z], [5.9, 0.9, 0.7], skin(id, { base: 3.6, plain: true }));
    f.piece('boots');
    for (const { b, s, L } of f.sides) wind(f, id, b, [L(0.05), 0], 6.6, 1.9, 4, [5, 5], { s, thread: 3 });
    // The metal: little of it, always where it holds something.
    f.piece('helmet');
    if (steady) { bit(f, id, 'head', [0, 31.7, -4.9], FRONT); bit(f, id, 'head', [0, 28, 5], BACK); }
    if (quick) { bit(f, id, 'head', [4.8, 31, 0], [1, 0, 0]); bit(f, id, 'head', [-4.8, 31.4, 1], [-1, 0, 0]); end(f, id, 'head', [[1, 30.6, 4.8], [1.8, 29.4, 7.4], [2.2, 26.6, 9.6], [2, 23.4, 10.4]]); end(f, id, 'head', [[-0.4, 30.8, 4.8], [-0.2, 28.8, 7], [0.4, 25.4, 8]]); bit(f, id, 'head', [2, 23.4, 10.4], BACK, 0.8); }
    if (!steady && !quick) { bit(f, id, 'head', [-2.8, 31.8, -4.9], FRONT); bit(f, id, 'head', [2.2, 27.4, 5], BACK); }
    f.piece('chestplate');
    for (const [z, out] of [[-3.3, FRONT], [3.4, BACK]]) {
        if (steady) for (const y of [22.6, 19.4, 16.2]) bit(f, id, 'body', [0, y, z], out, 0.95);
        else if (quick) for (const [x, y] of [[2.7, 22.2], [0, 19.2], [-2.6, 16]]) bit(f, id, 'body', [x * -Math.sign(z), y, z], out, 0.9);
        else for (const [x, y, k] of [[-2, 21.6, 1.2], [1.6, 17.4, 0.8]]) bit(f, id, 'body', [x, y, z], out, k);
    }
    for (const { f: fa, u, s, w, A, O } of f.sides) {
        if (steady) f.box(u, [A(0.7), 23.6, 0], [w + 2.4, 1.5, 6.2], C({ dark: 0.78 })).box(u, [A(0.7), 22.7, 0], [w + 2.7, 0.5, 6.5], skin(id, { base: 3.4, plain: true }));
        if (steady || quick) bit(f, id, fa, [O(0.4), 15.4, 0], [s, 0, 0], 0.9);
        if (quick) end(f, id, u, [[O(0.4), 20.4, 1.6], [O(1.2), 19.6, 4.4], [O(1.4), 17.4, 6.6 + s]], 1);
        if (line === 'reckless' && s < 0) { bit(f, id, u, [O(0.8), 23.6, 0.4], [s, 0, 0], 1.3); end(f, id, fa, [[O(0.4), 14, 1], [O(1), 11.6, 1.6], [O(0.7), 9, 1.4]], 1); }
    }
    f.piece('boots');
    for (const { b, s, L } of f.sides) if (line !== 'reckless' || s > 0) bit(f, id, b, [L(steady ? 0 : 2.6), 5.4, steady ? -2.7 : 0], steady ? FRONT : [s, 0, 0], 0.85);
    return f.done();
}

function mail(id, slim) {
    const f = begin(`${id}_mail`, slim, 1), line = metals[id].line, steady = line === 'steady', quick = line === 'quick', M = scales(id), T = scales(id, { base: -0.6 }), H = scales(id, { jag: steady ? 0 : quick ? 0.1 : 0.45 }), E = skin(id, { base: 3.7, plain: true });
    f.piece('helmet');
    f.box('head', [0, 28.4, 4.4], [9.2, 8.8, 0.9], M).box('head', [0, 32.8, 0], [9.2, 1.2, 9.4], M).box('head', [0, 33.7, 0.2], [6.4, 0.9, 6.6], T).box('head', [0, 31.8, -4.5], [9.2, 1.6, 0.8], M).box('head', [0, 25, -4.5], [9.2, 2, 0.8], M);
    for (const s of [1, -1]) f.box('head', [4.4 * s, 28.4, 0], [0.9, 8.8, 9.2], M).box('head', [3.75 * s, 28.5, -4.45], [1.6, 5, 0.8], M);
    f.piece('chestplate');
    f.box('body', [0, 18.6, 0], [9.5, 10.8, 5.6], M).box('body', [0, 23.4, 0], [10.2, 2.6, 6.4], H);
    for (const { u, f: fa, s, w, A } of f.sides) f.box(u, [A(0.3), 23, 0], [w + 1.7, 3.6, 5.8], M).box(u, [A(0.3), 20.2 - (line === 'reckless' && s < 0 ? 0.6 : 0), 0], [w + 1.5, 2.8 + (line === 'reckless' && s < 0 ? 1.2 : 0), 5.5], H).box(fa, [A(0), 15.2, 0], [w + 1, 3.8, 5], hide);
    f.piece('leggings');
    f.box('body', [0, 13.1, 0], [10, 1.4, 6.2], hide);
    // The coat below the belt: level and square, or longer behind and cut at a slant, or torn.
    for (const [b, z] of [['skirt_front', -3], ['skirt_back', 3]]) for (const x of [-3.4, -1.1, 1.2, 3.5]) {
        const back = z > 0, l = steady ? 5 : quick ? (back ? 7.4 - x * 0.7 : 4.6 - x * 0.25) : 4.6 + ((x * 13 + z + 40) % 3) * 1.1;
        f.box(b, [x, 12.6 - l / 2, z + (back ? 0.02 : -0.02) * x], [2.5, l, 0.8], H, [back ? -5 : 5, 0, 0]);
        if (steady) f.box(b, [x, 12.7 - l, z * 1.13], [2.5, 0.8, 1.1], E);
    }
    for (const { t, s, L } of f.sides) f.box(t, [L(2.7), 10, 0], [0.8, quick ? 5.6 : 4.8, 5.8], H, [quick ? -8 : 0, 0, 6 * s]);
    f.piece('boots');
    for (const { b, L } of f.sides) f.box(b, [L(0.05), 4, 0], [5, 4.4, 5], hide).box(b, [L(0.1), 1, -2.2], [5.4, 1.8, 3.4], M);
    // Edges and closures.
    f.piece('helmet');
    if (steady) f.box('head', [0, 32.6, -4.9], [9.6, 1, 0.8], E).box('head', [0, 32.6, 4.8], [9.6, 1, 0.8], E);
    if (quick) { f.box('head', [0, 29, 5.4], [6.4, 7.6, 0.8], H, [-13, 0, 0]); bit(f, id, 'head', [4.8, 32, -1], [1, 0, 0], 1.1); bit(f, id, 'head', [-4.8, 32, -1], [-1, 0, 0], 1.1); }
    if (line === 'reckless') { f.box('head', [-2.6, 32.6, -4.9], [4.6, 2.6, 0.8], skin(id, { base: 3.2, jag: 0.5 })); bit(f, id, 'head', [-4.8, 32.4, 1], [-1, 0, 0], 1.2); }
    f.piece('chestplate');
    for (const [z, out] of [[-3.4, FRONT], [3.4, BACK]]) {
        if (steady) { f.box('body', [0, 24.4, z], [8.4, 1, 0.9], E); for (const x of [-3, 0, 3]) bit(f, id, 'body', [x, 21.8, z], out, x ? 0.8 : 1.1); }
        if (quick) for (const i of [0, 1, 2]) f.bar('body', [(4 - i * 0.4) * -Math.sign(z), 23.6 - i * 3, z], [(-4 + i * 0.6) * -Math.sign(z), 20.8 - i * 3, z + (out === BACK ? 0.8 : 0)], [0.7, 0.8], E);
        if (line === 'reckless') { f.box('body', [-2.6, 21.6, z], [4, 4.4, 0.8], skin(id, { base: 3.2, jag: 0.45 }), [0, 0, 8]); bit(f, id, 'body', [2.2, 16.6, z], out, 1); }
    }
    for (const { u, s, A, O } of f.sides) {
        if (steady) f.box(u, [A(0.3), 25, 0], [3.4, 0.9, 5], E).box(u, [A(0.3), 18.7, 0], [6, 0.8, 6], E);
        if (quick) { bit(f, id, u, [O(0.9), 23.8, -0.6], [s, 0, 0], 1.5); f.box(u, [A(0.6), 20.4, 3.4], [4, 4.6, 0.7], H, [-24, 0, 0]); }
        if (line === 'reckless' && s < 0) { bit(f, id, u, [O(1), 24, 0], [s, 0, 0], 1.8); }
    }
    f.piece('leggings'); bit(f, id, 'body', [steady ? 0 : quick ? 2 : -1.6, 13.1, -3.2], FRONT, 1);
    return f.done();
}

/** Common plate: the big plates and nothing on them that isn't needed. Three Legendary ones are in armor.mjs. */
function plate(id, slim) {
    const f = begin(`${id}_plate`, slim, 1), line = metals[id].line, steady = line === 'steady', quick = line === 'quick', j = steady || quick ? 0 : 0.28;
    // Bloodiron's plates are dark, so that the vessels on them can be told without color.
    const P = (o = {}) => skin(id, { base: id === 'bloodiron' ? 2.3 : 3.4, ...o }), S = P(), J = P({ jag: j }), L = P({ base: 4.2, plain: true }), D = P({ base: 2.3 });
    f.piece('helmet');
    f.box('head', [0, 28.4, 4.6], [9.6, 8.8, 1.2], S).box('head', [0, 32.9, 0], [9.8, 1.6, 10], S).box('head', [0, 34, 0.2], [7.4, 0.9, 7.6], L).box('head', [0, 31.5, -4.9], [9.6, 1.8, 1.1], S);
    for (const s of [1, -1]) f.box('head', [4.6 * s, 28.4, 0], [1.1, 8.8, 9.4], S).box('head', [3.3 * s, 26, -4.8], [2.8, 4.2, 1], line === 'reckless' && s > 0 ? P({ jag: 0.6 }) : S);
    f.box('head', [0, 29, -5.1], [1.2, 3.8, 0.8], L);
    f.piece('chestplate');
    f.box('body', [0, 20.2, -3.2], [9.6, 7.6, 1.8], J).box('body', [0, 15.2, -2.9], [8.8, 3.6, 1.4], line === 'reckless' ? P({ top: 0.4 }) : D).box('body', [0, 24.2, -3.2], [8.2, 1.4, 1.4], L).box('body', [0, 19.6, 3.3], [9.6, 9, 1.8], J).box('body', [0, 14.4, 3], [8.8, 2.8, 1.3], D).box('body', [0, 24.4, 3.4], [8.6, 1.8, 1.2], L);
    for (const { u, f: fa, s, w, A } of f.sides) {
        const more = line === 'reckless' && s < 0 ? 0.9 : 0, turn = line === 'reckless' ? (s < 0 ? 15 : -4) : steady ? 0 : -9 * s;
        f.box(u, [A(1 + more * 0.4), 24.2 + more * 0.5, 0], [w + 2.4 + more, 3.6, 6.8 + more], J, [quick ? -10 : 0, 0, turn]).box(u, [A(0.7), 21.2, 0], [w + 1.7, 2, 6], quick ? L : D, [quick ? -10 : 0, 0, 0]);
        f.box(fa, [A(0.1), 15.2, 0], [w + 1.6, 4, 5.6], J).box(fa, [A(0.1), 13.2, 0], [w + 2, 0.9, 6], L);
    }
    f.piece('leggings');
    f.box('body', [0, 12.9, 0], [9.8, 1.4, 6], hide);
    for (const { t, s, L: at } of f.sides) f.box(t, [at(0.4), 10, -3], [4.2, 4.2, 1.1], J, [0, 0, quick ? 9 : 0]).box(t, [at(2.8), 9.8, 0], [1.1, 4.2, 5.6], J, [quick ? -12 : 0, 0, 5 * s]).box(t, [at(0.4), 10, 2.9], [4.2, 3.6, 0.9], D);
    f.piece('boots');
    for (const { b, L: at } of f.sides) f.box(b, [at(0.1), 3.8, 0], [5.8, 4.2, 5.8], J).box(b, [at(0.1), 6, -2.9], [3.8, 2.2, 1.3], L).box(b, [at(0.1), 1.1, -1.8], [5.8, 2.1, 5.2], D);
    // How it was made.
    if (id === 'cobalt') {
        // Slivers over the breast, and a sheaf of them behind each shoulder, all pointing where he comes from.
        f.piece('helmet'); for (const [x, y, l] of [[-1.2, 34.2, 6.4], [0.6, 34.4, 8], [2.2, 33.9, 5.2]]) f.bar('head', [x, y, -1.5], [x + 0.3, y + 1.4, -1.5 + l], 0.9, x > 0 ? L : S);
        f.piece('chestplate'); for (const [i, l] of [6.4, 7.6, 5.6, 4.2].entries()) f.bar('body', [-3.9 + i * 1.9, 16.8 + (i % 2) * 0.8, -4.3], [-2.3 + i * 1.9, 16.8 + l, -4.3], 1, i % 2 ? L : S).bar('body', [3.6 - i * 1.8, 15.6 + (i % 2), 4.4], [2 - i * 1.8, 15.6 + l + 1.4, 4.6], 1, i % 2 ? S : L);
        for (const { u, s, O } of f.sides) for (const [i, l] of [6.4, 4.8, 3.4].entries()) f.bar(u, [O(1.6), 25.6 - i * 1.3, -0.6], [O(2.4), 26.8 - i * 1.6, -0.6 + l + (s > 0 ? 0.6 : 0)], 1 - i * 0.15, i % 2 ? S : L);
    }
    if (id === 'wraithsteel') {
        // Every plate has a second leaf behind it, drawn a little to the side and trailing.
        const leaf = P({ base: 2, odd: true, plain: true });
        f.piece('helmet'); f.box('head', [0.5, 34.2, 1.6], [0.6, 2.6, 8.6], L, [-9, 0, 0]).box('head', [-0.6, 34, 2.6], [0.4, 2.2, 8.2], leaf, [-9, 0, 0]);
        f.piece('chestplate'); for (const [z, d] of [[-4.2, -1], [4.3, 1]]) f.box('body', [-0.5 * d, 20.6, z + 0.4 * d], [7, 6.2, 0.5], S, [0, 0, 7 * d]).box('body', [0.5 * d, 19.6, z], [7, 6.4, 0.5], leaf, [0, 0, 7 * d]);
        for (const { u, A, w } of f.sides) f.box(u, [A(1.1), 26.4, 1], [w + 2, 0.5, 7.6], L, [-11, 0, 0]).box(u, [A(1.4), 26, 2.4], [w + 2, 0.4, 7.8], leaf, [-15, 0, 0]);
    }
    if (id === 'bloodiron') {
        // Vessels thick as fingers run over it, up from the belt and over the left shoulder, and end where they were cut.
        const vein = (b, pts, n = 8) => f.curve(b, pts, () => P({ base: 4.6, plain: true, rim: 0, fall: 0.8 }), n);
        f.piece('chestplate');
        vein('body', [[3.2, 13.6, -3.8, 1.4], [1.4, 16.6, -4.5, 1.6], [-0.6, 19, -4.6, 1.8], [-2.4, 21.6, -4.6, 1.7], [-3.6, 24.6, -4, 1.5]], 10); vein('body', [[-0.6, 19, -4.6, 1.4], [1.8, 20.6, -4.6, 1.3], [3.6, 23.4, -4.3, 1]]); vein('body', [[1.4, 16.6, -4.5, 1.1], [-1.4, 15.4, -4.2, 1], [-3.8, 16.2, -3.8, 0.8]], 5);
        vein('body', [[0.8, 13.6, 4, 1.4], [-0.6, 17, 4.7, 1.7], [0.6, 20.4, 4.8, 1.7], [-1.4, 24.4, 4.4, 1.4]], 10); vein('body', [[0.6, 20.4, 4.8, 1.2], [3, 21.4, 4.7, 1.1], [4.2, 23.6, 4.4, 0.8]], 5); vein('body', [[-0.6, 17, 4.7, 1.2], [-3, 18, 4.6, 1], [-4.2, 16.4, 4.2, 0.8]], 5);
        { const { u, A } = f.sides[1]; vein(u, [[A(0), 26.4, -3.6, 1.4], [A(1.4), 27.4, -1, 1.7], [A(2.6), 26.6, 1.8, 1.5], [A(3.4), 24, 3.6, 1.1]]); vein(u, [[A(1.4), 27.4, -1, 1.2], [A(3.2), 28.4, -1.4, 1.1], [A(3.8), 30, -0.6, 0.6]], 5); }
        f.piece('helmet'); vein('head', [[-4.4, 26.6, -5, 1], [-3.8, 30.4, -5.6, 1.3], [-1.6, 33.4, -4.8, 1.5], [0.6, 34.8, -0.6, 1.5], [0, 33, 4.8, 1.2], [1.2, 28.6, 5.5, 0.9]], 12);
    }
    if (id === 'wrathsteel') {
        // Torn from the neck to the belt, in front and down the whole back, and stapled where it would open.
        const red = P({ base: 2.4, odd: true }), staple = P({ base: 5.4, plain: true });
        f.piece('chestplate');
        for (const [z, d, x] of [[-4.2, -1, 1], [4.3, 1, -0.6]]) {
            f.box('body', [x + 0.7, 21.8, z], [1.8, 4.6, 0.4], red, [0, 0, 16]).box('body', [x - 0.5, 17.6, z], [2.2, 5, 0.4], red, [0, 0, 5]).box('body', [x - 0.9, 14.2, z - 0.5 * d], [1.4, 2.8, 0.6], red);
            f.box('body', [x - 1.6, 20.6, z + 0.3 * d], [1.6, 7.6, 0.8], P({ jag: 0.4 }), [0, 0, 13]).box('body', [x + 2.6, 19, z + 0.3 * d], [1.8, 6.8, 0.8], P({ top: 0.4 }), [0, 0, 9]);
            for (const [i, y] of [22.6, 19.6, 16.6].entries()) f.bar('body', [x - 2.4 + (i % 2) * 0.4, y, z + 0.7 * d], [x + 2.6 - i * 0.4, y + 0.9 - i * 0.8, z + 0.7 * d], 0.65, staple);
        }
        { const { u, A } = f.sides[1]; f.box(u, [A(2.4), 27, 0], [2.4, 3.8, 6], P({ top: 0.55 }), [0, 0, 20]).box(u, [A(1.6), 26.4, 0], [1.6, 1.2, 5], red).bar(u, [A(0.4), 26.6, -1.4], [A(3.4), 27.4, -1.4], 0.65, staple).bar(u, [A(0.4), 26.6, 1.4], [A(3.4), 27, 1.6], 0.65, staple); }
        f.piece('helmet'); f.box('head', [-1.8, 33.9, 0], [1.4, 1.2, 7.4], red, [0, 8, 0]); for (const z of [-2.6, 0, 2.4]) f.bar('head', [-3.6, 34.3, z], [0.2, 34.7, z + 0.5], 0.65, staple);
    }
    if (id === 'riftsteel') { f.piece('helmet'); bit(f, id, 'head', [3.6, 34, -2.6], FRONT, 1.5); f.piece('chestplate'); for (const [z, o, x] of [[-4.2, FRONT, -2.4], [4.4, BACK, 1.8]]) for (const [k, d, m] of [[5, 0, L], [3.6, 0.35, S], [2.2, 0.7, D]]) f.box('body', [x + (5 - k) * 0.2, 20.6 - (5 - k) * 0.2, z - o[2] * (d - 0.4)], [k, k, 0.7], k === 5 ? L : m); for (const { u, s, O } of f.sides) bit(f, id, u, [O(2.1), 25.4, -2], [s, 0, 0], 1.6); }
    if (id === 'skyiron') { f.piece('helmet'); for (const s of [1, -1]) f.box('head', [5.3 * s, 30.4, 1.6], [0.7, 1.7, 10.4], L, [-18, 0, 0]); f.piece('chestplate'); for (const i of [0, 1, 2]) f.box('body', [0.5 - i * 0.5, 22.4 - i * 2.4, -4.3], [8.6 - i * 0.6, 1.6, 0.8], i % 2 ? S : L, [0, 0, 18]).box('body', [-2.6 + i * 2.6, 19 - i * 0.6, 4.6], [1.8, 10 + i, 0.8], i % 2 ? S : L, [-8, 0, -12]); for (const { u, O } of f.sides) f.box(u, [O(2), 24.6, 2], [0.8, 1.7, 9], L, [-26, 0, 0]); f.piece('boots'); for (const { b, L: at } of f.sides) f.box(b, [at(3.1), 5, 1.4], [0.7, 1.5, 6.6], L, [-28, 0, 0]); }
    if (id === 'eclipse') { f.piece('chestplate'); for (const [z, o] of [[-4.2, FRONT], [4.3, BACK]]) f.box('body', [-1.8, 20.4, z], [5, 6.4, 0.8], P({ jag: 0.4, edge: [2, 1] }), [0, 0, 12]).box('body', [2.6, 18.6, z], [3.8, 6.8, 0.8], P({ jag: 0.4, edge: [2, 1] }), [0, 0, -13]); const { u, A } = f.sides[1]; bit(f, id, u, [A(2.6), 26, 0], [-1, 0, 0], 1.8); bit(f, id, u, [A(2.2), 26, 2.4], [-1, 0, 0], 1.2); f.piece('helmet'); f.box('head', [-2.4, 32.6, -5.4], [5, 2.6, 0.8], P({ jag: 0.4, edge: [2, 1] }), [0, 0, 10]); bit(f, id, 'head', [-3, 33, 4.8], BACK, 1.8); }
    return f.done();
}
export const cuts = { wrap, mail, plate };
