// Reads and writes PNG files, as far as our textures and small pictures need it.
import zlib from 'node:zlib';

const SIGNATURE = Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]);

/** @returns {{width: number, height: number, data: Uint8Array}} four bytes a pixel */
export function readPng(file, name = 'picture') {
  if (!file.subarray(0, 8).equals(SIGNATURE)) throw new Error(`${name} is not a PNG file`);
  let at = 8, head, palette, clear;
  const packed = [];
  while (at < file.length) {
    const size = file.readUInt32BE(at), type = file.toString('latin1', at + 4, at + 8), body = file.subarray(at + 8, at + 8 + size);
    if (type === 'IHDR') head = body;
    else if (type === 'PLTE') palette = body;
    else if (type === 'tRNS') clear = body;
    else if (type === 'IDAT') packed.push(body);
    at += size + 12;
  }
  const width = head.readUInt32BE(0), height = head.readUInt32BE(4), depth = head[8], kind = head[9];
  if (head[12]) throw new Error(`${name} is an interlaced PNG file, which the wiki can't read. Save it without interlacing`);
  if (depth === 16) throw new Error(`${name} has 16 bits a channel, which the wiki can't read. Save it with 8`);
  const channels = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[kind];
  const step = Math.max(1, (channels * depth) >> 3), row = Math.ceil((width * channels * depth) / 8);
  const raw = zlib.inflateSync(Buffer.concat(packed));
  const lines = Buffer.alloc(row * height);
  for (let y = 0; y < height; y++) {
    const filter = raw[y * (row + 1)];
    for (let x = 0; x < row; x++) {
      const here = y * row + x;
      const a = x >= step ? lines[here - step] : 0, b = y ? lines[here - row] : 0, c = x >= step && y ? lines[here - row - step] : 0;
      let guess = 0;
      if (filter === 1) guess = a;
      else if (filter === 2) guess = b;
      else if (filter === 3) guess = (a + b) >> 1;
      else if (filter === 4) {
        const p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
        guess = pa <= pb && pa <= pc ? a : pb <= pc ? b : c;
      }
      lines[here] = raw[y * (row + 1) + 1 + x] + guess;
    }
  }
  const data = new Uint8Array(width * height * 4);
  const value = (x, y, c) => {
    if (depth === 8) return lines[y * row + x * channels + c];
    const bit = x * depth, v = (lines[y * row + (bit >> 3)] >> (8 - depth - (bit & 7))) & ((1 << depth) - 1);
    return kind === 3 ? v : (v * 255) / ((1 << depth) - 1);
  };
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const o = (y * width + x) * 4, v = value(x, y, 0);
      let pixel;
      if (kind === 3) pixel = [palette[v * 3], palette[v * 3 + 1], palette[v * 3 + 2], clear && v < clear.length ? clear[v] : 255];
      else if (kind === 0) pixel = [v, v, v, clear && clear.readUInt16BE(0) === v ? 0 : 255];
      else if (kind === 4) pixel = [v, v, v, value(x, y, 1)];
      else pixel = [v, value(x, y, 1), value(x, y, 2), kind === 6 ? value(x, y, 3) : 255];
      data.set(pixel, o);
    }
  }
  return { width, height, data };
}

function chunk(type, body) {
  const out = Buffer.alloc(body.length + 12);
  out.writeUInt32BE(body.length, 0);
  out.write(type, 4, 'latin1');
  body.copy(out, 8);
  out.writeUInt32BE(zlib.crc32(out.subarray(4, body.length + 8)), body.length + 8);
  return out;
}

export function writePng({ width, height, data }) {
  const head = Buffer.alloc(13);
  head.writeUInt32BE(width, 0);
  head.writeUInt32BE(height, 4);
  head[8] = 8;
  head[9] = 6;
  const row = width * 4, lines = Buffer.alloc((row + 1) * height);
  for (let y = 0; y < height; y++) {
    // Each pixel as the difference to the one above packs well.
    lines[y * (row + 1)] = y ? 2 : 0;
    for (let x = 0; x < row; x++) lines[y * (row + 1) + 1 + x] = data[y * row + x] - (y ? data[(y - 1) * row + x] : 0);
  }
  return Buffer.concat([SIGNATURE, chunk('IHDR', head), chunk('IDAT', zlib.deflateSync(lines, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}
