// Draws the gems and their settings on worn armor, and the gem items. Run: node mods/armor/art/gems.mjs
import fs from 'node:fs';
import path from 'node:path';
import url from 'node:url';
import zlib from 'node:zlib';

const textures = path.join(
    path.dirname(url.fileURLToPath(import.meta.url)),
    '../src/main/resources/assets/slop_armor/textures');
const SIZE = 64;
const pixels = Buffer.alloc(SIZE * SIZE * 4);
const set = (x, y, [r, g, b, a = 255]) => pixels.set([r, g, b, a], (y * SIZE + x) * 4);

let seed = 209;
const random = () => {
    seed = (seed * 1103515245 + 12345) % 2147483648;
    return seed / 2147483648;
};
const pick = (list) => list[Math.floor(random() * list.length)];

// 0, 0: blackened metal, 16 by 16, with worn spots and a little rust.
const metal = [[38, 36, 42], [46, 44, 51], [54, 52, 60], [32, 30, 36]];
for (let y = 0; y < 16; y++) {
    for (let x = 0; x < 16; x++) {
        const roll = random();
        set(x, y, roll < 0.05 ? [96, 94, 104] : roll < 0.1 ? [74, 48, 38] : pick(metal));
    }
}
// 16, 0: old bone, 16 by 16, with cracks that run along it.
const bone = [[206, 194, 160], [192, 178, 142], [216, 206, 176], [178, 162, 126]];
const cracks = [3, 8, 13];
for (let y = 0; y < 16; y++) {
    for (let x = 0; x < 16; x++) {
        const crack = cracks.includes(x) && random() < 0.55;
        set(16 + x, y, crack ? [116, 94, 66] : random() < 0.06 ? [138, 116, 84] : pick(bone));
    }
}
// 32, 0: a slanted side of the stone, 8 by 8, brighter towards the top. The game gives the color.
for (let y = 0; y < 8; y++) {
    for (let x = 0; x < 8; x++) {
        const v = 176 + y * 9 + Math.floor(random() * 3) * 6;
        set(32 + x, y, [v, v, v]);
    }
}
// 40, 0: its flat top, 8 by 8: a glint above, depth below.
const top = [
    '22344332',
    '23554322',
    '24543221',
    '33432211',
    '33322112',
    '23221123',
    '22112334',
    '21122343',
];
const tones = { 1: 150, 2: 186, 3: 214, 4: 238, 5: 255 };
top.forEach((row, y) => [...row].forEach((c, x) => set(40 + x, y, Array(3).fill(tones[c]))));
// 32, 16: the tops of the mod's own gems, two rows of four. The gem's color tints them, so what is
// caught in a stone is pale or dark.
const caught = [
    // Dead Man's Leap: a knuckle bone in cloudy glass.
    ['33233323', '35523553', '35555553', '23555532', '22355322', '23555532', '35533553', '33233233'],
    // Marrow Shell: pores of hardened marrow.
    ['44544454', '41145114', '41154114', '54445544', '45114445', '44114114', '54545114', '44454444'],
    // Old Grudge: a scab, cracked where it dried.
    ['33412333', '34413344', '11134431', '43311114', '44331443', '34413344', '34431134', '33443313'],
    // Coffin Sleep: a nail.
    ['22111122', '21555512', '21155112', '22155122', '22155122', '22155122', '23211232', '22322322'],
    // Spider's Patience: a spider in resin.
    ['15344351', '41511514', '44111144', '51111115', '34111143', '41511514', '14311341', '43444434'],
    // Swallowed Arrow: an arrowhead.
    ['22255222', '22555522', '25555552', '55155155', '21155112', '22155122', '22155122', '21222212'],
    // Gallows Thread: a knot.
    ['22455122', '24551552', '45515542', '15155415', '51455151', '24551554', '25515542', '22155422'],
    // Shared Vein: two veins grown together.
    ['51222215', '45122154', '14511541', '21455412', '22145122', '21455412', '14511541', '45122154'],
];
caught.forEach((rows, n) => rows.forEach((row, y) => [...row].forEach((c, x) => {
    const tone = { 1: 88, 2: 150, 3: 184, 4: 214, 5: 255 }[c];
    set(32 + n % 4 * 8 + x, 16 + Math.floor(n / 4) * 8 + y, [tone, tone, tone]);
})));

// 0, 32: the light on the armor, 32 by 32. It is added to what is there, so black is nothing.
for (let y = 0; y < 32; y++) {
    for (let x = 0; x < 32; x++) {
        // In steps, as everything here has pixels.
        const at = (n) => (Math.floor(n / 2) * 2 + 1 - 16) / 16;
        const far = Math.hypot(at(x), at(y));
        const v = Math.round(Math.max(0, 1 - far) ** 1.3 * 255);
        set(x, 32 + y, [v, v, v]);
    }
}

const crcTable = Array.from({ length: 256 }, (_, n) => {
    for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1;
    return n >>> 0;
});
const crc = (bytes) => {
    let c = ~0 >>> 0;
    for (const x of bytes) c = crcTable[(c ^ x) & 255] ^ (c >>> 8);
    return ~c >>> 0;
};
const chunk = (type, data) => {
    const body = Buffer.concat([Buffer.from(type), data]);
    const out = Buffer.alloc(body.length + 8);
    out.writeUInt32BE(data.length);
    body.copy(out, 4);
    out.writeUInt32BE(crc(body), body.length + 4);
    return out;
};
function save(name, size, colors) {
    const raw = Buffer.alloc((size * 4 + 1) * size);
    for (let y = 0; y < size; y++) {
        colors.copy(raw, y * (size * 4 + 1) + 1, y * size * 4, (y + 1) * size * 4);
    }
    const header = Buffer.alloc(13);
    header.writeUInt32BE(size);
    header.writeUInt32BE(size, 4);
    header[8] = 8;
    header[9] = 6;
    const file = path.join(textures, name);
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, Buffer.concat([
        Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
        chunk('IHDR', header),
        chunk('IDAT', zlib.deflateSync(raw)),
        chunk('IEND', Buffer.alloc(0)),
    ]));
}
save('entity/gem_setting.png', SIZE, pixels);

// The items, 16 by 16: one letter a pixel, a dot is clear.
const outline = [14, 10, 12];
const item = (name, palette, rows) => {
    const colors = Buffer.alloc(16 * 16 * 4);
    if (rows.length !== 16 || rows.some((row) => row.length !== 16)) throw new Error(`${name} isn't 16 by 16`);
    rows.forEach((row, y) => [...row].forEach((letter, x) => {
        const color = letter === 'o' ? outline : palette[letter];
        if (color) colors.set([...color, 255], (y * 16 + x) * 4);
        else if (letter !== '.') throw new Error(`${name}: no color ${letter}`);
    }));
    save(`item/${name}.png`, 16, colors);
};

// A dull stone in bone: a gem from a data pack without a look of its own.
item('gem', {
    d: [62, 60, 68], m: [98, 96, 106], l: [146, 144, 154], w: [204, 202, 210],
    b: [206, 194, 160], s: [138, 116, 84],
}, [
    '................',
    '..o..........o..',
    '.obo..oooo..obo.',
    '.obboollmmoobbo.',
    '..obswllmmmsbo..',
    '..oslwlmmmmdso..',
    '..ollllmmmmddo..',
    '..olllmmmmmddo..',
    '..ommmmmmmdddo..',
    '..ommmmmmddddo..',
    '..osmmmmddddso..',
    '..obsmmddddsbo..',
    '..obbosddsobbo..',
    '...oo.osso.oo...',
    '.......oo.......',
    '................',
]);

// A knuckle bone, seen through cloudy glass of a pale grave green.
item('gem_dead_mans_leap', {
    d: [52, 82, 66], m: [96, 138, 108], l: [143, 191, 154], w: [220, 244, 222],
    b: [226, 216, 184], s: [160, 146, 112],
}, [
    '................',
    '......oooo......',
    '....oollmmoo....',
    '...olwllmmmmo...',
    '..olwbbmmbbmmo..',
    '..olbbbbbbbsmo..',
    '.ollbbbbbbssmmo.',
    '.olmmsbbbsmmmdo.',
    '.ommmmbbsmmmddo.',
    '.ommmbbbbsmmddo.',
    '..ombbbbbbsddo..',
    '..ombbssbbsddo..',
    '...ommdmssddo...',
    '....oodddddo....',
    '......oooo......',
    '................',
]);

// A cut bone, its marrow gone hard.
item('gem_marrow_shell', {
    b: [214, 204, 170], s: [150, 134, 98], w: [250, 242, 206],
    y: [230, 212, 138], m: [190, 160, 84], d: [122, 92, 44],
}, [
    '................',
    '.....oooooo.....',
    '...oowbbbbboo...',
    '..owbbbbbbbbso..',
    '..obbsyyyysbso..',
    '.owbsyymyyysbso.',
    '.obbyywyyydybso.',
    '.obbymyydyyybso.',
    '.obbyyyyyymybso.',
    '.obbydyymyyybso.',
    '.obbsyyyyydsbso.',
    '..obbsymyysbso..',
    '..osbbssssbbso..',
    '...oosbbbbsoo...',
    '.....oooooo.....',
    '................',
]);

// A scab turned to stone, with what is under it showing through the cracks.
item('gem_old_grudge', {
    d: [70, 26, 16], m: [126, 50, 28], l: [194, 81, 42], w: [238, 148, 86], r: [255, 96, 40],
}, [
    '................',
    '......ooo.......',
    '....oollloo.....',
    '...olwlmmmmoo...',
    '..olwlmrmmmmmo..',
    '..ollmmrdmmmdo..',
    '.olmmmrrdmmrddo.',
    '.ommrrdmmrrdddo.',
    '.omrdmmmrdmmmdo.',
    '.ommmmlmrdmmddo.',
    '..ommlmmmrdmdo..',
    '..odmmmmmrrddo..',
    '...oddmmmddoo...',
    '....oodddoo.....',
    '......ooo.......',
    '................',
]);

// A crooked nail in cloudy lead.
item('gem_coffin_sleep', {
    d: [70, 72, 82], m: [116, 120, 132], l: [169, 174, 184], w: [226, 230, 236],
    k: [44, 34, 34], r: [120, 62, 40],
}, [
    '.....oooooo.....',
    '....olwllmmo....',
    '...olwllmmmmo...',
    '..olkkkkkkkmmo..',
    '..olkrkkkrkmdo..',
    '..ollmkkrmmmdo..',
    '..ollmkrkmmmdo..',
    '..ollmkkkmmddo..',
    '..olmmkkrmmddo..',
    '..olmmmkkmmddo..',
    '..ommmmkkmdddo..',
    '..ommmmrkmdddo..',
    '...ommmmkdddo...',
    '....ommmdddo....',
    '.....oooooo.....',
    '................',
]);

// A spider that waits in a drop of dark resin.
item('gem_spiders_patience', {
    d: [70, 36, 8], m: [120, 68, 12], l: [168, 102, 15], w: [246, 190, 84],
    k: [24, 12, 8], e: [230, 40, 24],
}, [
    '.......oo.......',
    '......olmo......',
    '.....olwlmo.....',
    '....olwllmmo....',
    '...olklllmkmo...',
    '..olkllkklmkmo..',
    '..olmkkkkkkmdo..',
    '.olllmkekemmmdo.',
    '.olkkkkkkkkkkdo.',
    '.olmmmkkkkmmmdo.',
    '.ommkkkkkkkkddo.',
    '.omkmmkkkkmdkdo.',
    '..omkmmkkmdkdo..',
    '...ommdddddoo...',
    '....oooooooo....',
    '................',
]);

// An arrowhead that flesh has closed around.
item('gem_swallowed_arrow', {
    d: [40, 66, 92], m: [74, 114, 146], l: [111, 163, 200], w: [214, 236, 248],
    f: [150, 72, 72], g: [96, 38, 44], h: [196, 116, 108],
}, [
    '.......oo.......',
    '......owlo......',
    '......owlo......',
    '.....owlmdo.....',
    '.....owlmdo.....',
    '....owllmmdo....',
    '....owllmmdo....',
    '...owlllmmmdo...',
    '..oohllmmmdhoo..',
    '.ohhfhlmmdhffgo.',
    '.ohfffhmdhfffgo.',
    '.offgffhhffgfgo.',
    '.ogffggffggffgo.',
    '..ogffffffffgo..',
    '...ooggggggoo...',
    '.....oooooo.....',
]);

// The knot of a hanged man's rope.
item('gem_gallows_thread', {
    d: [46, 26, 66], m: [84, 50, 116], l: [126, 79, 168], w: [194, 158, 224],
}, [
    '......oooo......',
    '.....olwmdo.....',
    '.....owmdlo.....',
    '...ooomdlmooo...',
    '..olwmoolwmdlo..',
    '.olwmdlwmdlwmdo.',
    '.owmdlwmdlwmdlo.',
    '.oodlwoooowmdoo.',
    '.olwmdlwmdlwmdo.',
    '.owmdlwmdlwmdlo.',
    '..odlwmdlwmdlo..',
    '...ooomdlmooo...',
    '....olwoowmo....',
    '....owmoomdo....',
    '....omdo.odo....',
    '.....oo...o.....',
]);

// Two veins that grew into one.
item('gem_shared_vein', {
    d: [70, 6, 20], m: [116, 12, 32], l: [163, 20, 43], w: [246, 112, 116],
}, [
    '..ooo......ooo..',
    '.olwlo....olmmo.',
    '.owlmo....owlmo.',
    '.olmmdo..olwmdo.',
    '..olmmdoolwmdo..',
    '...olmmllwmdo...',
    '....olwwlmmo....',
    '....owllmmdo....',
    '....olwlmmdo....',
    '....ollwmmdo....',
    '...olwmmlmmdo...',
    '..olwmdoolmmdo..',
    '.olwmdo..olmmdo.',
    '.owlmo....olmmo.',
    '.olmdo....olmdo.',
    '..ooo......ooo..',
]);
