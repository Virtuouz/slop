// The armor trims of our bosses, drafts for #211. node trims.mjs writes them to ../trims: two pictures for each pattern in
// the game's layout (64x32, <name>.png for helmet, chestplate and boots, <name>_leggings.png), and its smithing template.
//
// A digit is one of the eight grays that the game swaps for the material's colors, 0 the lightest. A letter is a color
// of the boss, which stays the same in every material: the game leaves colors alone that aren't in its palette.
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';
import { png } from '../../../mob-affixes/art/scripts/lib.mjs';

const GRAYS = [224, 192, 160, 128, 96, 64, 32, 0];

// Where each face starts, how wide it is, and how many of its rows most armor covers.
const OUTER = {
    top: [8, 0, 8, 8], head_right: [0, 8, 8, 4], head_front: [8, 8, 8, 4], head_left: [16, 8, 8, 4], head_back: [24, 8, 8, 6],
    right: [16, 20, 4, 11], front: [20, 20, 8, 11], left: [28, 20, 4, 11], back: [32, 20, 8, 10],
    shoulder: [44, 16, 4, 4], arm_out: [40, 20, 4, 5], arm_front: [44, 20, 4, 5], arm_in: [48, 20, 4, 5], arm_back: [52, 20, 4, 5],
    boot_out: [0, 27, 4, 5], boot_front: [4, 27, 4, 5], boot_in: [8, 27, 4, 5], boot_back: [12, 27, 4, 5],
};
const INNER = {
    leg_out: [0, 20, 4, 9], leg_front: [4, 20, 4, 9], leg_in: [8, 20, 4, 9], leg_back: [12, 20, 4, 9],
    belt_right: [16, 28, 4, 4], belt_front: [20, 28, 8, 4], belt_left: [28, 28, 4, 4], belt_back: [32, 28, 8, 4],
};

export const TRIMS = {
    // The eclipse on chest and back, crowned with her branches. Lanterns hang from the shoulders, drowned hands reach up
    // the boots.
    morwenna: {
        colors: { K: [16, 11, 16], R: [226, 62, 34], O: [255, 176, 120], C: [122, 22, 32] },
        top: '1..11..1 .1.11.1. ..1111.. 11.KK.11 11.KK.11 ..1111.. .1.11.1. 1..11..1',
        head_right: '..1..1.. .1..1..1 1111111 ........', head_left: '..1..1.. 1..1..1. .1111111 ........',
        head_front: '1.1OR1.1 .1RKKR1. 11.RR.11 1......1',
        head_back: '1.1..1.1 .1.11.1. 11.11.11 ...11... ...22... ...3....',
        front: '1......1 .1....1. 1.ORRR.1 .OKKKKR. 1RKKKKR1 1RKKKKR1 .RKKKKR. 1.RRRR.1 ...11... ...22... ...3....',
        back: '........ 1.ORRR.1 .OKKKKR. OKKKKKKR RKKKKKKR RKKKKKKR RKKKKKKR .RKKKKR. 1.RRRR.1 ...11...',
        right: '.... .... .... 1111 .... 2222 .... 3333', left: '.... .... .... 1111 .... 2222 .... 3333',
        shoulder: '1..1 .11. .11. 1..1',
        arm_out: '1111 .2.. .11. .OO. .RR.', arm_front: '1111 .... .... .... CCCC', arm_in: '1111 .... .... .... CCCC', arm_back: '1111 .... .... .... CCCC',
        boot_out: '.... 1.1. 1.1. .11. CCCC', boot_front: '.... .1.1 .1.1 .11. CRRC', boot_in: '.... 1.1. 1.1. .11. CCCC', boot_back: '.... .1.1 .1.1 .11. CCCC',
        leg_out: '1..C 1..C 2..C 1..C 1..C 2..C 1..C 1..C 2..C', leg_front: 'C..1 C..1 C..2 CR.1 CR.1 CR.2 CRR1 CRR1 CRR2',
        leg_in: '', leg_back: '1..C 1..C 2..C 1..C 1..C 2..C 1..C 1..C 2..C',
        belt_front: '1111KK11 ..11RR.. .1....1.', belt_back: '11111111 .1.11.1. ...11...', belt_right: '1111 .1.1', belt_left: '1111 1.1.',
    },
    // Her rings cross over a night sky, her crown is a city with lit windows, and the night falls to dust downward.
    celophane: {
        colors: { n: [40, 25, 92], P: [94, 62, 176], L: [170, 140, 232], W: [240, 234, 255], G: [255, 196, 74] },
        top: 'nnPnnWnn nWnnnnPn nnnPnnnn PnnWLnnW nnnLLnPn nWnnnnnn nnPnnWnn 11111111',
        head_right: '1.1.1.1. 1G111G11 1n1n1n1n P.n.P..n', head_left: '.1.1.1.1 11G111G1 n1n1n1n1 n..P.n.P',
        head_front: '1.1111.1 1G1WW1G1 11.LL.11 1......1', head_back: '1.1.1.1. 1G11G111 1n1n1n1n nPnWnPnn P.n.Pn.W .n...P..',
        front: '1......1 11....11 n1....1n P11..11W nP1111Pn WnP11PnP nPnWWnPn .n1LL1n. ..1111.. .1....1. ...W....',
        back: '........ ..1111.. .1nnPn1. 1nWn111n 1nn11P1P 1P1nnn1n 11nnWn11 .1Pnn1W. ..1111.. .W......',
        right: '.... .... .... nPnn .nWn P..n .n.. ...P W...', left: '.... .... .... nnPn nWn. n..P ..n. P... ...W',
        shoulder: '1111 1WL1 1LW1 1111',
        arm_out: '1111 nPnW PnPn .W.P n..n', arm_front: '1111 PnnP nWP. P..n .n.W', arm_in: '1111 nPnn P.nP .n.. W..n', arm_back: '1111 nnPn .PWn n..P .W..',
        boot_out: '...1 1..1 n11n nGnn 1111', boot_front: '.1.. 11.1 n11n nGGn 1111', boot_in: '.... 1..1 nnnn nnGn 1111', boot_back: '1... 1.11 n11n nnGn 1111',
        leg_out: 'nPnn Pnnn nWnP nnPn .n.n P..W .n.. ...P W...', leg_front: 'nnPn nPnW Pnnn n.Pn .n.. W..n ..P. n... ..W.',
        leg_in: 'nnnn nPnn .n.n n... ..P.', leg_back: 'nPnn nnnP WnPn n.nn .P.. n..W .n.. ...n .W..',
        belt_front: '111WW111 1n1LL1n1 nPn11nPn PnnnnnnP', belt_back: '11111111 nn1nn1nn PnnWnnPn nnPnnnnP', belt_right: '1111 n1nn nnPn PnnW', belt_left: '1111 nn1n nPnn WnnP',
    },
    // The growth creeps from her left shoulder over half of her, with her cold light and
    // the red of her banner in it; the other half is still a knight's.
    // The scythe lies across the back.
    aveline: {
        colors: { B: [42, 27, 33], b: [82, 52, 52], E: [58, 190, 184], R: [188, 34, 42], T: [120, 226, 216], w: [128, 92, 58] },
        top: '....1BBB ....1BEB .....1BB ....1BBB ....1RBB .....1BB ....1BEB 1....1BB',
        head_front: '1....1BB 1...1BRB 1....1BB 1......1', head_left: 'BBBBB1.. BEBB1... BBR1.... 1B1.....', head_right: 'T......1 .T...... .TT..... ...T....',
        head_back: 'BB1..... EB1..T.. B1...T.. 1....T.. ....T... ....T...',
        front: '......BB 1.....RB 1....1BB 1...1BEB 1..1BBB1 1..1RB1. 1.1BB1.. 1.1E1... 11.1.... .1......',
        left: 'BB1. BRB1 BB1. EB1. B1.. 1... .... ....', right: '.... .... .... .... .... .... .... 1111',
        back: '........ .1111... 1TTTT11. T....1w. .....w1B ....w.BB ...w.BRB ..w.BBB. .w.1BEB. .w..1...',
        shoulder: 'BBBB BRBB BBEB 1BB1',
        arm_out: 'BBBB BRBB 1BB1 .1E1 ..1.', arm_front: '1BBB .1RB ..1B ...1 ....', arm_in: '', arm_back: 'BBB1 BE1. B1.. 1... ....',
        boot_out: '.... 1..1 B1.B BB1B BRBB', boot_front: '.... 1..1 B.1B BB1B BEBB', boot_in: '.... .... 1..1 B11B BBBB', boot_back: '.... 1..1 B1.B B1BB BBRB',
        leg_out: '1BB1 .BE. .BB. .1B. ..1. .... .... .... ....', leg_front: '11.. 1... .... .... .... 1..1 1111 .11. ....', leg_in: '', leg_back: '..11 ...1 .... .... .... .11. .... .... ....',
        belt_front: '11111BBB 1...1BRB .....1B1 ......1.', belt_left: 'BBB1 BEB. 1B1. .1..', belt_right: '1111 ...1 .... ....', belt_back: 'BB111111 RBB....1 1B1..... .1......',
    },
    // The eyes of her wings look out of chest, back and shoulders. On the crown of the head the second mouth is open.
    ondine: {
        colors: { K: [15, 10, 20], Y: [174, 198, 52], C: [206, 194, 158], D: [66, 36, 74], M: [152, 38, 58] },
        top: 'CM....MC MMM..MMM .MMCCMM. ..CYYC.. ..CYYC.. .MMCCMM. MMM..MMM CM....MC',
        head_right: '1.1.1.1. 11111111 .1.1.1.1 ........', head_left: '.1.1.1.1 11111111 1.1.1.1. ........',
        head_front: '1.1..1.1 11.CC.11 .1C11C1. 1......1', head_back: '.1.11.1. 11111111 1.1..1.1 .D.11.D. ..D11D.. ...11...',
        front: '1......1 .1....1. .D....D. 1.1DD1.1 1YYDDYY1 YKKDDKKY YKKDDKKY 1YYDDYY1 .11DD11. ..1DD1.. ...DD...',
        back: '........ 1..DD..1 11.DD.11 1YYDDYY1 YKKDDKKY YKKDDKKY 1YYDDYY1 .1CDDC1. .11DD11. .1.DD.1.',
        right: '.... .... .... D1D1 1D1. D1D. .1.1 D.D.', left: '.... .... .... 1D1D .1D1 .D1D 1.1. .D.D',
        shoulder: 'D11D 1DD1 1DD1 D11D',
        arm_out: '.11. 1YY1 1KK1 1YY1 D11D', arm_front: '1D.. 1.1. 1D.. .1.. D...', arm_in: '1..1 .... ....', arm_back: '..D1 .1.1 ..D1 ..1. ...D',
        boot_out: 'C... 1C.. 11C. D11C DD11', boot_front: '.CC. .11. C11C 1DD1 DDDD', boot_in: '...C ..C1 .C11 C11D 11DD', boot_back: 'C..C 1..1 .11. 1DD1 DDDD',
        leg_out: 'MMMM 1111 .... CMMC 1111 .... .MM. 1111 ....', leg_front: 'CMMC 1111 .... .MM. 1111 .... CMMC 1111 ....', leg_in: 'MMMM 1111 .... .... 1111', leg_back: 'CMMC 1111 .... .MM. 1111 .... CMMC 1111 ....',
        belt_front: '1111YK11 D1D11D1D .D.CC.D.', belt_back: '11111111 D1D11D1D .D....D.', belt_right: '1111 D1D1', belt_left: '1111 1D1D',
    },
    // The cloth with its two eyeholes hangs down the chest, and the ring of light shows behind it, not where a face would
    // be. The back is an open robe with a corridor in it.
    frater: {
        colors: { K: [10, 9, 14], C: [190, 178, 146], c: [140, 130, 104], X: [136, 242, 255], x: [48, 124, 146], O: [142, 128, 42] },
        top: '...11... ..1XX1.. ...11... ...xx... ...11... ..1xx1.. .1.11.1. 1..OO..1',
        head_right: '1......1 1.x....1 1.Xxx..1 1...x..1', head_left: '1......1 1..xX..1 1...x..1 1...xx.1',
        head_front: '..1OO1.. .1CCCC1. 1CKCCKC1 O..CC..O', head_back: '...11... ..1xx1.. .1.xx.1. 1..Xx..1 1..x...1 ...X....',
        front: '1......1 O1....1O .1CCCC1. .1KCCK1. .1CCCC1. .XXXCC1. XcCCX1.. XCXCC1.. XCcCX1.. .XXXc... ..C.....',
        back: '........ 11111111 1OOOOOO1 1OxxxxO1 1OxKKxO1 1OxKKxO1 1OxXXxO1 1Ox..xO1 1x....x1 .x....x.',
        right: '.... .... .... x... x... xXx. ..x. ..x. ..X.', left: '.... .... .... ...x .xXx .x.. .x.. Xx..',
        shoulder: '1xx1 .Xx. .xx. 1OO1',
        arm_out: '.xX. .x.. .xx. ..x. OOOO', arm_front: '1..1 1..1 1..1 1..1 OOOO', arm_in: '.... .... .... .... OOOO', arm_back: '1..1 1..1 1..1 1..1 OOOO',
        boot_out: '.x.. .xX. 1.x1 11x1 OOOO', boot_front: '1..1 1..1 .11. 1111 OXXO', boot_in: '.... .... 1..1 1111 OOOO', boot_back: '.x.. .X.. 1x.1 1111 OOOO',
        leg_out: '1x.1 1x.1 1X.1 1xx1 1.x1 1.x1 1.X1 1.x1 1.x1', leg_front: 'O..1 O..1 O..1 O..1 O..1 O..1 O..1 O..1 O..1', leg_in: '', leg_back: '1..O 1..O 1..O 1..O 1..O 1..O 1..O 1..O 1..O',
        belt_front: '11OCCO11 ..1Cc1.. ..OCCO.. ...cC...', belt_back: '11111111 .1.xx.1. ...Xx... ...x....', belt_right: '1111 ..x.', belt_left: '1111 .X..',
    },
    // One eye on the brow between ram's horns, the globe with the stolen spirit at the belly, his sign on the back, and
    // the strings of the puppet cross down arms and legs.
    bula: {
        colors: { K: [22, 16, 22], H: [218, 212, 196], N: [104, 184, 92], r: [136, 28, 36], t: [92, 222, 180], S: [232, 172, 116] },
        top: '.1....1. 11....11 1..rr..1 ..rrrr.. ..r11r.. ..rrrr.. 1..rr..1 .1.11.1.',
        head_right: '.1111... 11..11.1 1.11.111 .11.....', head_left: '...1111. 1.11..11 111.11.1 .....11.',
        head_front: '1.1111.1 1HNKKNH1 .11HH11. 1......1', head_back: '1.1111.1 .11rr11. ..rrrr.. ..r11r.. ..rrrr.. ...rr...',
        front: '1......1 r1....1r rr1..1rr .r1111r. ..1tt1.. .1tHSt1. .1tSSt1. ..1tt1.. .1.11.1. ..1..1.. ...11...',
        back: '........ rr1111rr r1KK1K1r 1K1K1K11 1KK111K1 .K1K1K11 .KK111K1 r.KK1K1r rr.111rr ..r1.r..',
        right: '.... .... .... KHHK HHKK .... rrrr .rr. r..r', left: '.... .... .... KHHK KKHH .... rrrr .rr. r..r',
        shoulder: '1111 1rr1 1rr1 1111',
        arm_out: '1111 t..t t..t t..t .t.t', arm_front: '1111 .t.. .t.. .t.. .t..', arm_in: '1111', arm_back: '1111 ..t. ..t. .... ....',
        boot_out: 't..t .... 1111 .... KKKK', boot_front: '.tt. .... 1111 .KK. 1K1K', boot_in: '.... .... 1111 .... KKKK', boot_back: 't... .... 1111 .... KKKK',
        leg_out: 't..t t..t t..t t..t t..t t..t t..t t..t t..t', leg_front: 'KHHK HHKK HKKH HHKK KHHK KKHH .... .rr. r..r', leg_in: '', leg_back: 'KHHK HHKK HKKH HHKK KHHK KKHH .... .rr. r..r',
        belt_front: '11rttr11 r1rrrr1r .r1111r. ..r..r..', belt_back: '11111111 rr1rr1rr .rrrrrr. .r.rr.r.', belt_right: '1111 r1r1 .rr. .r..', belt_left: '1111 1r1r .rr. ..r.',
    },
};

/** The picture of one layer. */
function layer(trim, faces) {
    const px = new Uint8ClampedArray(64 * 32 * 4);
    for (const [name, [u, v, w, h]] of Object.entries(faces)) {
        const rows = (trim[name] ?? '').split(' ').filter(Boolean);
        if (rows.length > h) throw Error(`${name}: ${rows.length} rows, only ${h} fit`);
        rows.forEach((row, y) => [...row].forEach((c, x) => {
            if (x >= w) throw Error(`${name}: row ${row} is too long`);
            if (c === '.') return;
            const color = /\d/.test(c) ? Array(3).fill(GRAYS[c]) : trim.colors[c];
            if (!color) throw Error(`${name}: no color ${c}`);
            px.set([...color, 255], ((v + y) * 64 + u + x) * 4);
        }));
    }
    return px;
}

export const outer = (name) => layer(TRIMS[name], OUTER), inner = (name) => layer(TRIMS[name], INNER);

if (process.argv[1] === fileURLToPath(import.meta.url)) {
    const { template } = await import('./trim_templates.mjs');
    const textures = fileURLToPath(new URL('../../src/main/resources/assets/slop_bosses/textures/', import.meta.url));
    const worn = `${textures}trims/models/armor/`;
    fs.mkdirSync(worn, { recursive: true });
    for (const name of Object.keys(TRIMS)) {
        fs.writeFileSync(`${worn}${name}.png`, png(64, 32, outer(name)));
        fs.writeFileSync(`${worn}${name}_leggings.png`, png(64, 32, inner(name)));
        fs.writeFileSync(`${textures}item/${name}_armor_trim_smithing_template.png`, png(16, 16, template(name)));
    }
}
