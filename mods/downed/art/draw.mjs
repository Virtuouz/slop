// Draws the mod's two pictures: node mods/downed/art/draw.mjs
import { writeFileSync } from 'node:fs';
import { deflateSync, crc32 } from 'node:zlib';

const OUT = new URL('../src/main/resources/assets/slop_downed/textures/gui/', import.meta.url);

function png(width, height, pixel) {
  const rows = [];
  for (let y = 0; y < height; y++) {
    rows.push(0);
    for (let x = 0; x < width; x++) {
      rows.push(...pixel(x, y));
    }
  }
  const chunk = (name, data) => {
    const body = Buffer.concat([Buffer.from(name, 'latin1'), data]);
    const size = Buffer.alloc(4);
    size.writeUInt32BE(data.length);
    const sum = Buffer.alloc(4);
    sum.writeUInt32BE(crc32(body));
    return Buffer.concat([size, body, sum]);
  };
  const head = Buffer.alloc(13);
  head.writeUInt32BE(width, 0);
  head.writeUInt32BE(height, 4);
  head.set([8, 6, 0, 0, 0], 8);
  return Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    chunk('IHDR', head),
    chunk('IDAT', deflateSync(Buffer.from(rows), { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ]);
}

// White, so that the game can tint it: clear in the middle, closing in from the corners.
const edges = png(128, 128, (x, y) => {
  const across = (x + 0.5) / 64 - 1;
  const down = (y + 0.5) / 64 - 1;
  const far = Math.hypot(across, down) / Math.SQRT2;
  const share = Math.min(1, Math.max(0, (far - 0.5) / 0.5));
  return [255, 255, 255, Math.round(255 * share * share * (3 - 2 * share))];
});

const DROP = [
  '    #    ',
  '   #o#   ',
  '   #o#   ',
  '  #oo##  ',
  '  #ooo#  ',
  ' #loooo# ',
  ' #looor# ',
  '#loooorr#',
  '#looorrr#',
  '#ooorrrr#',
  ' #orrrr# ',
  '  #####  ',
];
const COLORS = {
  ' ': [0, 0, 0, 0],
  '#': [20, 10, 12, 255],
  o: [156, 31, 31, 255],
  l: [212, 96, 80, 255],
  r: [104, 16, 22, 255],
};
const drop = png(9, 12, (x, y) => COLORS[DROP[y][x]]);

writeFileSync(new URL('edges.png', OUT), edges);
writeFileSync(new URL('drop.png', OUT), drop);
