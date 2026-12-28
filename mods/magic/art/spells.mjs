// Run with Node 22 or newer. The painters take rectangles from these sheets at 16 px per block.
// Rows run from root to tip except on the mask and hanging hide, which hang from the top.
import { mkdirSync, writeFileSync } from 'node:fs';
import { crc32, deflateSync } from 'node:zlib';

const folder = new URL('../src/main/resources/assets/slop_magic/textures/spell/', import.meta.url);
mkdirSync(folder, { recursive: true });

const word = (n) => {
    const bytes = Buffer.alloc(4);
    bytes.writeUInt32BE(n);
    return bytes;
};
function chunk(type, data) {
    const body = Buffer.concat([Buffer.from(type), data]);
    return Buffer.concat([word(data.length), body, word(crc32(body))]);
}
const width = 32, height = 64, stride = width * 4 + 1;
const rows = Buffer.alloc(stride * height);
function put(x, y, rgb) {
    if (rgb === undefined || x < 0 || x >= width || y < 0 || y >= height) throw Error([x, y, rgb]);
    rows.writeUInt32BE(rgb === null ? 0 : rgb * 256 + 255, 1 + y * stride + x * 4);
}
function save(name) {
    put(0, 0, 0xffffff);
    // A small frayed binding, tinted by the caster or spell.
    stamp(1, 60, [0x9f90a4, 0xd5ccd9, 0xfffbfa], ['02121', '12212']);
    const header = Buffer.concat([word(width), word(height), Buffer.from([8, 6, 0, 0, 0])]);
    writeFileSync(new URL(name + '.png', folder), Buffer.concat([
        Buffer.from('89504e470d0a1a0a', 'hex'), chunk('IHDR', header),
        chunk('IDAT', deflateSync(rows)), chunk('IEND', Buffer.alloc(0)),
    ]));
    rows.fill(0);
}
function stamp(x, y, colors, lines) {
    lines.forEach((line, j) => [...line].forEach((k, i) => {
        if (k !== ' ') put(x + i, y + j, k === '.' ? null : colors[Number(k)]);
    }));
}

// Six lengths of old ivory. Split fibres, a broken sunlit ridge, marrow pores and old blood.
const bone = [0x45313b, 0x764839, 0x9a6642, 0xb3875a, 0xcfa471, 0xe1c28c, 0xf2d9a5, 0xffedbf, 0x9d9676, 0xa64828];
const knots = [
    ['  32 ', '  06 ', '  74 ', ' 5  8'],
    [' 73  ', '  14 ', '  32 ', '   7 '],
    ['  64 ', '  48 ', '   1 ', '   6 '],
    ['  6  ', '  25 ', ' 938 ', ' 63  '],
];
for (let rib = 0; rib < 6; rib++) {
    const u = 1 + rib * 5;
    for (let j = 0; j < 53; j++) {
        const streak = Math.floor((j + rib * 7) / 6);
        const grain = ['67543', '76553', '66543', '75654', '75454', '67554', '76643'][(streak + rib) % 7];
        for (let i = 0; i < 5; i++) {
            const nick = (i * 11 + j * 3 + rib * 19) % 23;
            const stain = Math.max(0, 4 - Math.floor((j + (i + rib) % 3) / 3));
            const tint = Number(grain[i]) - stain + (nick < 2 ? -2 : nick === 6 ? 1 : 0);
            put(u + i, 2 + j, bone[Math.max(0, Math.min(7, tint))]);
        }
    }
    stamp(u, 4, bone, [' 91 0', ' 42 1', '7 12 ', '  3  ']);
    for (let j = 0; j < 4; j++) stamp(u, 13 + 10 * j + (rib * 5 + j) % 6, bone, knots[(rib + j) % 4]);
    stamp(u, 51, bone, ['  76 ', '  7  ', '  7  ', '  7  ']);
}
save('old_bone');

// Ash-grey hide. The last two rows of the palm are knuckles. The narrow strips run along fingers.
const skin = [0x2c1c33, 0x523543, 0x754e56, 0x997376, 0xb69789, 0xcbb8a3, 0xead9bf, 0xffeed0, 0x877788, 0x908363];
stamp(1, 1, skin, ['2183', '3844', '3442', '5835', '4824', '3524', '6853']);
stamp(7, 1, skin, ['254832', '638345', '521485', '654214', '375674']);
stamp(14, 1, skin, ['325843', '485345', '553384', '342543', '674675']);
stamp(1, 10, skin, ['45355434', '54543558', '34354445', '13212113', '67567665', '45453543', '54345435']);
stamp(1, 19, skin, ['11121012', '83229332', '09011210']);
stamp(11, 10, skin, ['554', '443', '238', '645', '162', '454', '352']);
save('hands');

// Weathered parchment with bruised folds, a torn opening, loose hems and a slashed mask.
const hide = [0x281526, 0x5c3039, 0x895549, 0xad8064, 0xc39b77, 0xd9b890, 0xedd4a7, 0xffefbc, 0x978367, 0x995355];
stamp(1, 1, hide, [
    '.455543.', '51134115', '1..32..1', '2..43..2',
    '36582654', '41....13', '.2....2.', '..3542..',
]);
stamp(11, 1, hide, ['5462', '6843', '5521', '3842', '9254', '4863', '3542', '12.3']);
stamp(1, 11, hide, [
    '6453643564', '5624535345', '3145832432', '4823641354',
    '359...1523', '52.....342', '64.....254', '325...2643',
    '4532143523', '6284354638', '3546125842', '25.323.643',
    '46..43..25', '.3..2....3',
]);
stamp(13, 11, hide, [
    '63451', '45322', '32564', '56431', '35294', '64123', '53845',
    '43423', '28436', '82353', '44122', '3584.', '542..', '3.2..',
]);
stamp(20, 11, hide, [
    '6452', '4531', '2583', '4632', '5834', '2462', '5138',
    '3625', '4523', '2854', '5352', '36.2', '.4..', '.2..',
]);
stamp(1, 27, hide, [
    '2453844532', '4632586453', '3584364254', '4265483246',
    '5431..8543', '4258.25362', '63.4..2543', '52..84.32.',
    '43..32.25.', '2...4...3.', '....2.....',
]);
save('hide');

// The lengthwise groove, flecks of saliva and the inside edges of the fork.
const wet = [0x38102b, 0x651537, 0x8f1f3b, 0xb12c45, 0xd84453, 0xee6863, 0xff9891, 0xffc9aa, 0xfff5cf, 0x862052];
stamp(1, 1, wet, [
    '11011', '29102', '23112', '43213', '65223', '34234',
    '54234', '87344', '65335', '45234', '55345', '56445',
]);
stamp(8, 1, wet, ['54', '65', '54', '74', '85', '65', '66', '57', '67', '77']);
stamp(12, 1, wet, ['45', '46', '55', '56', '65', '58', '66', '76', '76', '77']);
save('tongue');

// The scar on the square head continues down one edge of the shank.
const iron = [0x130f1b, 0x221d2c, 0x393042, 0x565266, 0x848491, 0xb2adb1, 0xe4d6c3, 0x7d3b26, 0xbb5c2e, 0x515567];
stamp(1, 1, iron, [
    '35543463', '42922372', '39210182', '43122112',
    '52710221', '37021921', '42872131', '21101120',
]);
stamp(11, 1, iron, ['34659244', '21783213', '13172120', '22319130']);
stamp(1, 12, iron, [
    '3721', '5810', '3722', '4211', '3291', '5920', '3217', '4372',
    '4721', '5320', '3912', '4211', '6217', '3328', '4721', '2910',
    '4221', '5392', '6921', '3292', '5912', '4321', '4432', '6322',
    '5933', '6643', '4563', '6664',
]);
save('iron');

// Swollen, split gums, with blood in the gaps between teeth. The tongue has a dark furrow.
const flesh = [0x250e1b, 0x491224, 0x77182b, 0xa52033, 0xd33845, 0xee5559, 0xff8779, 0xffccb5, 0x783346, 0xac5861];
stamp(1, 1, flesh, [
    '112211011281112111821010', '223321112332233112222221',
    '343432234443345334343432', '564454336543454446554443',
    '475566435554657545664563', '233423312422134332432332',
]);
stamp(1, 9, flesh, [
    '122233222211', '233342243322', '234442244432', '334543254443',
    '345652355543', '355654355653', '466553356654', '456763446654',
    '455564456765', '456654455654', '354555556554', '344565565543',
    '344455565543', '344565555443', '233444444432', '223333333322',
]);
const enamel = [0x451724, 0x82332c, 0xab6146, 0xb8946e, 0xe2bf89, 0xf0d4a2, 0xffedc7, 0xffffec, 0xb1a991, 0x827674];
stamp(15, 9, enamel, [
    '121110121021', '234223432332', '345335443453', '456446555649',
    '567456745763', '667556746753', '676556756764', '776566756764',
    '765466646653', '664456546553', '664456556553', '654456546542',
]);
save('maw');

// The wax runs past a sunken face. Cold shadows, grey fat and blue-white drips.
const wax = [0x201e2b, 0x3e3542, 0x5d5461, 0x756d77, 0x938991, 0xb1a9a2, 0xcec9b6, 0xefe8d0, 0xaca796, 0xdce2df];
stamp(1, 1, wax, [
    '333212222332', '455323545453', '546445655644', '546354654645',
    '443343543443', '453222222354', '564320012454', '564444365454',
    '463001541003', '464000650004', '564312665234', '456545665554',
    '456545555554', '455465555644', '565476656654', '676566667665',
    '697677676976',
]);
stamp(15, 1, wax, [
    '323233242323', '445454554434', '455565455454', '565554545545',
    '565543555545', '465534654545', '465534654545', '565445654545',
    '565445655545', '455445555554', '354454555545', '364454545545',
    '465454645554', '565465655565', '565465665665', '666565766765',
    '767679776776',
]);
stamp(1, 20, wax, [
    '657656765676', '675554555576', '754433334656', '654332233456',
    '654321123446', '543210012356', '654321123456', '654433334456',
    '754554445457', '675554555576', '657656765676', '676667676767',
]);
stamp(16, 21, wax, ['45', '56', '67', '66', '57', '67', '67', '79']);
save('wax');

// Capillaries enter the sclera from the corners. The iris and lids move separately.
const sclera = [0x250f20, 0x68182d, 0xb22e42, 0xcb6960, 0xba867c, 0xd5a890, 0xefd9b5, 0xfff3d1, 0xffc43d, 0xfffabc];
stamp(1, 1, sclera, [
    '123445544321', '233456665332', '452366666254', '333566663333',
    '454667776454', '345376765343', '235566665532', '123445544321',
]);
stamp(15, 1, flesh, ['111210311121','234353444332','456555654564','212323212312']);
stamp(15, 7, sclera, ['124','243','342','543','552','664','764','965']);
save('eye');
