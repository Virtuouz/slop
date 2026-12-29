// The smithing templates of the trims in trims.mjs: a tablet of the boss's own stuff, cut to the boss's outline.
// 16 by 16, a letter a pixel.
const ICONS = {
    morwenna: [{ k: [13, 9, 13], a: [38, 28, 38], b: [58, 45, 56], c: [84, 68, 80], K: [5, 4, 7], R: [226, 62, 34], O: [255, 190, 134], C: [132, 24, 34] }, `
        ..k...kk...k....
        .kck.kbbk.kck...
        .kbk.kbbk.kbk...
        ..kbkkbbkkbk....
        .kkbbbbbbbbkkk..
        .kcbbORRRbbbak..
        .kbbOKKKKRbbak..
        .kbOKKKKKKRbak..
        .kbRKKKKKKRbak..
        .kbRKKKKKKRbak..
        .kbRKKKKKKRbak..
        .kbbRKKKKRbbak..
        .kabbRRRRbbaak..
        .kCaaaaaaaaaCk..
        ..kCCCCCCCCCk...
        ...kkkkkkkkk....`],
    celophane: [{ k: [18, 11, 44], n: [44, 27, 100], P: [90, 58, 172], L: [168, 138, 232], W: [244, 238, 255], g: [172, 116, 34], G: [244, 190, 74] }, `
        .......k........
        ...k..kGk..k....
        ..kGk.kPk.kGk...
        ..kPkkPPkkkPk...
        .kkPPPPGPPPPkk..
        .kPGPPPPPPGPPk..
        .kGGGGGGGGGGGk..
        .knnnnnWnnnnnk..
        .knWnnWLWnnGGk..
        .knnnnnWnGGnnk..
        .knnPnnGGnnWnk..
        .knnGGGnnPnnnk..
        .kGGnnnWnnnnPk..
        .kgnPnnnnnWngk..
        ..kgggggggggk...
        ...kkkkkkkkk....`],
    aveline: [{ k: [20, 13, 18], B: [48, 31, 37], b: [92, 60, 58], E: [58, 190, 184], R: [188, 34, 42], s: [70, 74, 84], S: [116, 122, 132], h: [168, 174, 180], T: [136, 236, 226], w: [134, 96, 60] }, `
        .....kkkkkk.k.k.
        ...kkhhhhhSkBkbk
        ..khhTTTTTSSBBEk
        .khTTkkkkkwSBBk.
        .kTTk...kwkBRBbk
        khTk...kwkkbBBEk
        kTk...kwkkBBbBk.
        kTk..kwkkBRBBk..
        kk..kwkkbBBEBbk.
        ...kwkkBBBbBBk..
        ..kwkkBRBBBEk...
        .kwkkbBBbBBBbk..
        kwkkkBBRBBBkk...
        kk..kkBBBEk.....
        .....kkbBk......
        .......kk.......`],
    ondine: [{ k: [18, 10, 24], D: [66, 38, 76], d: [96, 60, 104], C: [208, 196, 160], c: [140, 128, 98], Y: [178, 202, 54], y: [120, 142, 34], K: [14, 9, 18], W: [236, 242, 200] }, `
        ...c........c...
        ..cCc......cCc..
        ...cC.k..k.Cc...
        .kkkkkdkkdkkkkk.
        kddddddddddddddk
        kdDDCCCCCCCCDDdk
        kdDCKKKKKKKKCDdk
        .kCKYYYYYYYYKCk.
        .kCKYWKKKKYYKCk.
        .kCKYKKKKKKYKCk.
        .kCKYYKKKKyYKCk.
        .kDCKyyyyyyKCDk.
        ..kDCKKKKKKCDk..
        ..kDDCCCCCCDDk..
        ...kDdkkkkdDk...
        ....kk....kk....`],
    frater: [{ k: [8, 7, 12], a: [32, 28, 42], b: [50, 44, 62], O: [146, 132, 44], o: [96, 86, 28], C: [198, 186, 154], c: [152, 142, 114], K: [10, 9, 14], X: [140, 244, 255], x: [50, 130, 152] }, `
        .......kk.......
        ......kbbk......
        .....kbOObk.....
        ....kbOooObk....
        ...kbOCCCCObk...
        ..kbbOCCCCObbk..
        ..kbOKKCCKKObk..
        ..kbOKKCCKKOxk..
        ..kbOCCCCCcOxk..
        ..kaXXXCCCcOXk..
        ..kXCCCXCCcOxk..
        ..kXCXCXCcCoak..
        ..kXCCCXCcCoxk..
        ..kaXXXCcCcoak..
        ..kkaoCcCccokk..
        ....kkkkkkkk....`],
    bula: [{ k: [26, 14, 18], r: [138, 28, 36], q: [96, 18, 28], G: [222, 170, 58], g: [150, 104, 30], H: [222, 216, 200], h: [158, 150, 134], N: [112, 196, 96], n: [58, 124, 62], K: [14, 12, 16], W: [240, 248, 230], t: [92, 222, 180] }, `
        .kH..........Hk.
        .kHk........kHk.
        .khHkkkkkkkkHhk.
        ..khHrrGGrrHhk..
        ..kkhHrGGrHhkk..
        .kGGGGGGGGGGGGk.
        .kgrrHHHHHHrrgk.
        .kGrHNNKKNNHrGk.
        .kGHNWKKKKNNHGk.
        .kGrHnNKKNnHrGk.
        .kgrrHHHHHHrrgk.
        .kGGGGGGGGGGGGk.
        ..kqtqqtqtqqtk..
        ..kqtqqtqtqqtk..
        ...ktkktktkkt...
        ....t...t.......`],
};

export function template(name) {
    const [colors, art] = ICONS[name], rows = art.trim().split(/\s+/), px = new Uint8ClampedArray(16 * 16 * 4);
    if (rows.length !== 16 || rows.some((r) => r.length !== 16)) throw Error(`${name}: ${rows.map((r) => r.length)}`);
    rows.forEach((row, y) => [...row].forEach((c, x) => {
        if (c === '.') return;
        if (!colors[c]) throw Error(`${name}: no color ${c}`);
        px.set([...colors[c], 255], (y * 16 + x) * 4);
    }));
    return px;
}
