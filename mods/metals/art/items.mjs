// Raw metal, ingot, nugget and block. The bar is the same for all, seen from the front and a little from above; what the
// metal is does the rest, and gives each of the three lines' metals an outline of its own.
import { Pic } from './pic.mjs';
import { falling, stairs, sun } from './ores.mjs';

// t top, f front, e end of the bar; the corners are cut, as cast bars are.
const BAR = [
    '................',
    '................',
    '................',
    '................',
    '....tttttttttt..',
    '...tttttttttte..',
    '..tttttttttteee.',
    '.tttttttttteeee.',
    '.ffffffffffeeee.',
    '.ffffffffffeeee.',
    'fffffffffffeee..',
    'fffffffffffee...',
    'fffffffffffe....',
    '................',
    '................',
    '................',
];
const face = (x, y) => BAR[y]?.[x] ?? '.';
/** Lights a shape of t, f and e, with an outline drawn inside it. */
export function bar(shape = BAR) {
    const at = (x, y) => shape[y]?.[x] ?? '.', p = new Pic();
    return p.each((x, y) => {
        const c = at(x, y);
        if (c === '.') return '.';
        const up = at(x, y - 1), down = at(x, y + 1), left = at(x - 1, y), right = at(x + 1, y);
        if (down === '.' || right === '.') return '0';
        if (left === '.' && c === 'f') return '1';
        if (c === 't') return up === '.' || left === '.' ? '3' : down !== 't' ? '4' : '3';
        if (c === 'f') return up === 't' ? '3' : down === '.' ? '1' : '2';
        return left !== 'e' ? '2' : '1';
    });
}
const lumps = {
    // Teeth, fused.
    tin: [
        '................', '................', '.....0000.......', '...00344300.....', '..034443044330..', '..0344430344430.', '.003333203444430', '0344022203433320',
        '0344430022333220', '0344433203222020', '.033322020320020', '.0232020.0220.0.', '..020.20..020...', '..020.0....0....', '...0............', '................',
    ],
    // A ball of hair.
    silver: [
        '................', '......0000..00..', '....0044440330..', '...044300034300.', '..0430344403430.', '..043443003403440', '.04340044430430.', '.0430434003430430',
        '.03404300440340.', '.0430430340340..', '..034043004330..', '..0033003443000.', '0330.0444330.0330', '.00440000004400.', '...0033033300...', '.....00.000.....',
    ].map((r) => r.slice(0, 16)),
};
/** A stone broken from the rock, round enough to hold what is in it. */
const LUMP = [
    '................', '................', '......####......', '....########....', '...##########...', '..###########...', '..############..', '.#############..',
    '.##############.', '.##############.', '.##############.', '..#############.', '..############..', '...##########...', '.....######.....', '................',
];
function lump(rows = LUMP) {
    const at = (x, y) => (rows[y]?.[x] ?? '.') !== '.';
    return new Pic().each((x, y) => {
        if (!at(x, y)) return '.';
        if (!at(x, y + 1) || !at(x + 1, y)) return '0';
        if (!at(x, y - 1) || !at(x - 1, y)) return '3';
        const l = x * 0.7 + y + (((x >> 1) * 5 + (y >> 1) * 3) % 4);
        return l < 11 ? '3' : l < 18 ? '2' : '1';
    });
}
export const raw = {
    tin: () => new Pic(lumps.tin), silver: () => new Pic(lumps.silver).each((x, y, c) => (x === 15 && c !== '.' ? '0' : undefined)),
    /** A sheaf of slivers. */
    cobalt: () => {
        const p = new Pic();
        for (const [x, y, n] of [[2, 12, 9], [10, 13, 9], [5, 14, 13], [8, 11, 8], [0, 13, 5]]) {
            for (let i = 0; i < n; i++) p.set(x + (i >> 1) - 1, y - i, '0').set(x + (i >> 1) + 3, y - i, '0');
            for (let i = 0; i < n; i++) { const t = i / n, a = x + (i >> 1); p.set(a, y - i, t > 0.7 ? '4' : '3').set(a + 1, y - i, t > 0.8 ? '4' : '2').set(a + 2, y - i, '1'); }
            p.set(x + (n >> 1), y - n, '0').set(x + (n >> 1) + 1, y - n, '0').set(x, y + 1, '0').set(x + 1, y + 1, '0').set(x + 2, y + 1, '0');
        }
        return p;
    },
    /** A lump with vessels over it, and their cut ends. */
    bloodiron: () => {
        const p = lump(), ends = [[3, 3, 2, 1], [11, 3, 13, 1], [13, 12, 15, 13], [2, 11, 0, 13]];
        for (const [x, y, u, v] of ends) p.line(x - 1, y, u - 1, v, '0').line(x + 2, y, u + 2, v, '0').line(x, y, u, v, '3').line(x + 1, y, u + 1, v, '2').line(u, v - 1, u + 1, v - 1, '0').line(u, v + 1, u + 1, v + 1, '0', true).set(u, v, 'v').set(u + 1, v, 'k');
        for (const run of [[[3, 3], [6, 6], [6, 9], [2, 11]], [[11, 3], [9, 6], [6, 7]], [[6, 9], [9, 11], [13, 12]]]) for (let i = 1; i < run.length; i++) p.line(run[i - 1][0], run[i - 1][1] + 1, run[i][0], run[i][1] + 1, '1');
        for (const run of [[[3, 3], [6, 6], [6, 9], [2, 11]], [[11, 3], [9, 6], [6, 7]], [[6, 9], [9, 11], [13, 12]]]) for (let i = 1; i < run.length; i++) p.line(...run[i - 1], ...run[i], '4');
        return p.set(6, 7, 'v').set(9, 11, 'v');
    },
    enderite: () => stairs(stairs(lump(), 3, 3, 7), 9, 9, 4),
    starmetal: () => {
        const p = lump(), mask = p.copy();
        falling(p, 0, [[4, 10, 6], [9, 12, 5], [8, 6, 4]]);
        return p.each((x, y, c) => (mask.at(x, y) === '.' ? '.' : mask.at(x, y) === '0' ? '0' : c));
    },
    eclipse: () => sun(lump(), 7.5, 8.3, 4.6, -2.2, { cracks: 0 }),
};

/** Only where the bar shows a face, so that a pattern follows it. */
const on = (p, f, c) => p.each((x, y, old) => { const s = face(x, y); return s === '.' || old === '0' ? undefined : f(x, y, s) ? (typeof c === 'function' ? c(x, y, s, old) : c) : undefined; });
const shift = (rows, dx, dy) => rows.map((_, y) => [...rows[0]].map((__, x) => rows[y - dy]?.[x - dx] ?? '.').join(''));
/** What is behind it, pale and flat, with a dark line between the two. */
function ghosted(p, at) {
    const own = p.copy(), near = (x, y) => [[-1, 0], [0, 1], [-1, 1]].some(([a, b]) => own.at(x + a, y + b) !== '.');
    return p.each((x, y, c) => (c !== '.' || at(x, y) === '.' ? undefined : near(x, y) ? 'k' : at(x, y - 1) === '.' || at(x + 1, y) === '.' ? 'g' : 'h'));
}
export const ingot = {
    tin: () => on(bar(), (x, y, s) => s === 't' && y === 6 && x > 3 && x < 9 && x % 2, '4'),
    // Poured by hand: the seam of the mold runs along it.
    bronze: () => on(on(bar(), (x, y, s) => s === 'f' && y === 10, '1'), (x, y, s) => s === 'f' && y === 9, '3'),
    silver: () => on(bar(), (x, y, s) => s === 't' && (x + y) % 5 === 0, '4').set(1, 7, '4'),
    // Folded: thin layers on the front and the end.
    steel: () => on(bar(), (x, y, s) => s !== 't' && (y + (x > 3 && x < 8 ? 1 : 0)) % 2 === 0, (x, y, s) => (s === 'f' ? '1' : '0')),
    enderite: () => {
        // A tall bar, and steps lead into its front.
        const p = bar([
            '................', '................', '................', '....tttttttttttt', '...tttttttttttee', '..tttttttttttee.', '.ffffffffffffee.', '.ffffffffffffee.',
            '.ffffffffffffee.', '.ffffffffffffee.', '.ffffffffffffee.', '.ffffffffffffe..', '.ffffffffffff...', '................', '................', '................',
        ]);
        return p.lay(['kkkkkkkkk4', 'k22222224.', 'k2kkkk4.4.', 'k2k00k4.4.', 'k2444444.4', '4444444444'].map((r) => r.replaceAll('.', '2')), 2, 6);
    },
    cobalt: () => {
        // Its ends are cut on the slant, and the grain leans the same way.
        const p = bar([
            '................', '................', '................', '......tttttttttt', '.....ttttttttttt', '....tttttttttte.', '...tttttttttteee', '..tttttttttteee.',
            '..ffffffffffeee.', '.ffffffffffeee..', '.ffffffffffee...', 'ffffffffffee....', 'fffffffffee.....', '................', '................', '................',
        ]);
        return p.each((x, y, c) => (c === '.' || c === '0' ? undefined : y > 7 && y < 12 && (x * 2 + y) % 8 < 2 && x < 11 ? '4' : y > 7 && y < 12 && (x * 2 + y) % 8 < 4 && x < 11 ? '1' : y < 7 && y > 3 && (x + y) % 5 === 0 ? '4' : undefined));
    },
    wraithsteel: () => {
        // The bar, and behind it the same bar where it was a moment ago.
        const p = bar(shift(BAR, -1, 2)), was = shift(BAR, 2, -2), at = (x, y) => was[y]?.[x] ?? '.';
        return ghosted(p, at);
    },
    starmetal: () => {
        // Its tails run on past the end of the bar.
        const p = bar(shift(BAR, -1, 1)), mask = p.copy();
        for (const [x, y, n] of [[3, 12, 7], [8, 12, 8]]) for (let i = 0; i < n; i++) if (mask.at(x + i, y - i) !== '0' || i > 3) p.set(x + i, y - i, i < 1 ? 'w' : i < 3 ? 'c' : i < 5 ? 'b' : 'a');
        p.set(5, 6, 'w').set(6, 5, 'c').set(7, 4, 'b').set(8, 3, 'a');
        return p.set(2, 12, 'c').set(7, 12, 'c').set(4, 6, 'c');
    },
    bloodiron: () => {
        const p = bar(), v = (pts) => { for (let i = 1; i < pts.length; i++) p.line(...pts[i - 1], ...pts[i], '4'); };
        for (const d of [1]) for (const pts of [[[1, 10], [3, 9], [6, 10], [9, 9]], [[5, 6], [8, 5], [11, 5]]]) for (let i = 1; i < pts.length; i++) p.line(pts[i - 1][0], pts[i - 1][1] + d, pts[i][0], pts[i][1] + d, '1');
        v([[1, 10], [3, 9], [6, 10], [9, 9]]);
        v([[3, 7], [5, 6], [8, 5], [11, 5]]);
        return p.set(3, 9, 'v').set(9, 9, 'v').set(5, 6, 'v').line(6, 10, 7, 11, '3').line(8, 5, 9, 6, '3');
    },
    wrathsteel: () => {
        // Torn along its length, round the corner, and held shut with staples.
        const p = bar(), tear = [10, 10, 9, 9, 10, 11, 10, 10, 9, 10, 10, 9, 8, 7, 7];
        tear.forEach((y, x) => { if (x < 14) p.set(x, y - 1, x < 11 ? '4' : '2').set(x, y, x % 4 === 1 ? 'w' : 'v').set(x, y + 1, 'q'); });
        for (const x of [2, 7]) for (let y = 8; y < 13; y++) p.set(x, y, y === 8 ? '4' : '3').set(x + 1, y, 'k');
        return p;
    },
    eclipse: () => {
        const p = sun(bar(), 5.5, 9.3, 3.1, -2.2, { cracks: 0 });
        return p.each((x, y, c) => (face(x, y) === '.' && c !== '.' && y > 12 ? '.' : undefined)).set(12, 9, 'k').set(12, 8, 'k').set(12, 10, 'q');
    },
};
const NUGGET = [
    '.....000....', '...003430...', '..03443320..', '.0344333210.', '.0343322210.', '.0332222110.', '..02221100..', '...000000...',
];
const nug = () => new Pic().lay(NUGGET, 2, 4);
export const nugget = {
    ...Object.fromEntries(['tin', 'bronze', 'silver', 'steel'].map((m) => [m, nug])),
    enderite: () => new Pic().lay(['.000000...', '.0333320..', '.03kk2200.', '.03k42000..', '.02222k3320', '..00003k220', '.....022220', '.....000000'], 2, 4),
    cobalt: () => { const p = new Pic(); for (const [x, y, n] of [[5, 11, 7], [8, 11, 5]]) for (let i = 0; i < n; i++) p.set(x + (i >> 1) - 1, y - i, '0', true).set(x + (i >> 1), y - i, i > n - 3 ? '4' : '3').set(x + (i >> 1) + 1, y - i, '1').set(x + (i >> 1) + 2, y - i, '0'); return p.set(5, 12, '0').set(6, 12, '0').set(8, 12, '0').set(9, 12, '0').set(8, 4, '0').set(9, 4, '0'); },
    wraithsteel: () => { const g = new Pic().lay(NUGGET, 4, 3); return ghosted(new Pic().lay(NUGGET, 1, 6), (x, y) => g.at(x, y)); },
    starmetal: () => { const p = nug(); for (let i = 0; i < 9; i++) p.set(5 + i, 9 - i, i < 1 ? 'w' : i < 4 ? 'c' : i < 7 ? 'b' : 'a'); return p.set(4, 9, 'c').set(5, 10, 'c'); },
    bloodiron: () => nug().line(4, 8, 7, 7, '4').line(7, 7, 10, 9, '4').line(7, 7, 8, 5, '4').set(7, 7, 'v').line(4, 9, 7, 8, '1').line(8, 8, 10, 10, '1'),
    wrathsteel: () => { const p = nug(); [8, 8, 7, 7, 8, 9, 8, 8].forEach((y, i) => p.set(4 + i, y - 1, '4').set(4 + i, y, i === 2 ? 'w' : 'v').set(4 + i, y + 1, 'q')); for (let y = 6; y < 11; y++) p.set(7, y, '3').set(8, y, 'k'); return p; },
    eclipse: () => sun(nug(), 6.8, 7.4, 2.7, -2.2, { cracks: 0 }),
};

/** A block of it: a rolled edge around what the metal is. */
const framed = (inner, edge = true) => {
    const p = new Pic();
    return p.each((x, y) => {
        const d = Math.min(x, y, 15 - x, 15 - y);
        if (edge && d === 0) return y === 0 || x === 0 ? (y === 15 || x === 15 ? '2' : '4') : '0';
        if (edge && d === 1) return y === 1 || x === 1 ? (y === 14 || x === 14 ? '2' : '3') : '1';
        return inner(x, y);
    });
};
export const block = {
    // Four plates of plain pewter.
    tin: () => [framed((x, y) => { const a = (x - 2) % 6, b = (y - 2) % 6; return a === 5 || b === 5 ? '1' : a === 0 || b === 0 ? '4' : (a + b) % 5 === 3 ? '2' : '3'; })],
    bronze: () => [framed((x, y) => { const b = (y - 2) % 4; return b === 3 ? '1' : b === 0 ? '3' : [3, 12].includes(x) && b === 1 ? '4' : [3, 12].includes(x) && b === 2 ? '0' : '2'; })],
    silver: () => [framed((x, y) => { const v = (((y + Math.round(1.6 * Math.sin(x * 0.5 + 0.6)) + (x > 8 ? 2 : 0)) % 5) + 5) % 5; return v === 0 ? '1' : v === 3 ? '4' : v === 1 ? '2' : '3'; })],
    steel: () => [framed((x, y) => { const v = (y + Math.round(1.3 * Math.sin(x * 0.7))) % 4; return v === 0 ? '3' : v === 2 ? '1' : '2'; })],
    enderite: () => [...Array(9)].map((_, f) => stairs(new Pic(), 0, 0, 16, f < 8 ? 7 - f : -1).each((x, y) => (Math.min(x, y, 15 - x, 15 - y) === 0 ? (x === 0 || y === 0 ? '3' : '1') : undefined))),
    cobalt: () => {
        const p = new Pic(null, { wrap: true }).each((x, y) => ((x * 2 + y) % 16 < 2 ? '3' : (x * 2 + y) % 16 > 13 ? '0' : (x * 2 + y) % 16 > 7 ? '1' : '2'));
        for (const [x, y, n] of [[2, 7, 7], [10, 15, 8], [6, 14, 5], [14, 6, 5]]) for (let i = 0; i < n; i++) p.set(x + (i >> 1), y - i, i > n / 2 ? '4' : '3');
        return [p];
    },
    wraithsteel: () => [new Pic().each((x, y) => {
        // Every plate twice, the second a little off.
        const a = x % 8, b = y % 8;
        if (a < 6 && b < 6 && (a === 5 || b === 5)) return '0';
        if (a < 5 && b < 5) return a === 0 || b === 0 ? '4' : a === 4 || b === 4 ? '1' : '2';
        return (a === 7 && b > 1) || (b === 7 && a > 1) ? 'g' : (a === 6 && b > 0) || (b === 6 && a > 0) ? 'h' : '1';
    })],
    starmetal: () => [...Array(16)].map((_, f) => {
        const p = new Pic(null, { wrap: true }).each((x, y) => ((x + y) % 8 === 0 ? '3' : (x + y) % 8 === 1 ? '2' : (x + y) % 8 === 7 ? '0' : '1'));
        return falling(p, f, [[2, 5, 6], [8, 13, 8], [13, 4, 4]]);
    }),
    bloodiron: () => [framed((x, y) => { const v = Math.sin(x * 0.62 + 1.7 * Math.sin(y * 0.5)) + Math.sin(y * 0.78 + 1.3 * Math.sin(x * 0.45 + 2)); const a = Math.abs(v); return a < 0.16 ? '4' : a < 0.34 ? '3' : v > 1.1 ? '1' : v < 0 && a < 0.6 ? 'k' : '2'; })],
    wrathsteel: () => {
        // One long tear, and four staples over it.
        const p = framed((x, y) => ((x * 3 + y * 7) % 13 === 0 ? '1' : (x * 5 + y * 2) % 17 === 0 ? '3' : '2')), mid = [7, 8, 9, 8, 7, 6, 6, 7, 8, 9, 9, 8, 7, 7], wide = [1, 1, 2, 2, 3, 3, 3, 3, 3, 2, 2, 2, 1, 1];
        mid.forEach((x, i) => {
            const w = wide[i], y = i + 1;
            p.set(x - w, y, '4').set(x + w + 1, y, 'k');
            for (let a = x - w + 1; a <= x + w; a++) p.set(a, y, a === x - w + 1 ? 'q' : a > x + w - 1 ? 'q' : (a + y) % 4 ? 'v' : 'w');
        });
        for (const [x, y] of [[3, 4], [2, 7], [4, 10]]) p.line(x, y + 1, x + 9, y + 1, 'k').line(x, y, x + 9, y, '3').set(x, y, '4').set(x + 9, y, '4').set(x, y + 1, '1');
        return [p];
    },
    eclipse: () => [...Array(16)].map((_, f) => sun(framed((x, y) => ((x + y * 3) % 7 === 0 ? '2' : '3')), 7.5, 7.5, 5.4, (f / 16) * 2 * Math.PI - 2.2, { cracks: 0 })),
};
export const blockPace = { enderite: 6, starmetal: 12, eclipse: 8 };
