// A small canvas with a pixel font, written out as PNG. No dependencies.
import zlib from 'node:zlib';
import { hex } from './pix.mjs';

const table = Array.from({ length: 256 }, (_, n) => {
    for (let k = 0; k < 8; k++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1;
    return n >>> 0;
});
const crc = (bytes) => {
    let c = ~0 >>> 0;
    for (const x of bytes) c = table[(c ^ x) & 255] ^ (c >>> 8);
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
export function encode(width, height, pixels) {
    const header = Buffer.alloc(13);
    header.writeUInt32BE(width);
    header.writeUInt32BE(height, 4);
    header[8] = 8;
    header[9] = 6;
    const raw = Buffer.alloc((width * 4 + 1) * height);
    for (let y = 0; y < height; y++) {
        Buffer.from(pixels.buffer, y * width * 4, width * 4).copy(raw, y * (width * 4 + 1) + 1);
    }
    return Buffer.concat([
        Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
        chunk('IHDR', header),
        chunk('IDAT', zlib.deflateSync(raw)),
        chunk('IEND', Buffer.alloc(0)),
    ]);
}

// 5 by 7 letters, one row per number, the highest bit on the left.
const font = Object.fromEntries(
    ('A0E11111F111111 B1E11111E11111E C0E11101010110E D1E11111111111E E1F10101E10101F F1F10101E101010 '
    + 'G0E11101713110F H1111111F111111 I0E04040404040E J0702020202120C K11121418141211 L1010101010101F '
    + 'M111B1515111111 N11111915131111 O0E11111111110E P1E11111E101010 Q0E11111115120D R1E11111E141211 '
    + 'S0F10100E01011E T1F040404040404 U1111111111110E V11111111110A04 W11111115151B11 X11110A040A1111 '
    + 'Y11110A04040404 Z1F01020408101F 00E11131519110E 1040C040404040E 20E11010204081F 31F02040201110E '
    + '402060A121F0202 51F101E0101110E 60608101E11110E 71F010204080808 80E11110E11110E 90E11110F01020C '
    + '+0004041F040400 -0000001F000000 .000000000000C0C ,00000000060408 :000C0C000C0C00 (02040808080402 '
    + ')08040202020408 /01010204081010 ?0E110102040004 \'04040800000000 =00001F001F0000')
        .split(' ').map((g) => [g[0], g.slice(1).match(/../g).map((h) => parseInt(h, 16))]),
);

export function canvas(width, height, background = '#8D8B88') {
    const pixels = new Uint8ClampedArray(width * height * 4);
    const put = (x, y, c, a = 255) => {
        x |= 0;
        y |= 0;
        if (x < 0 || y < 0 || x >= width || y >= height) return;
        const k = (y * width + x) * 4;
        for (let i = 0; i < 3; i++) pixels[k + i] = (c[i] * a + pixels[k + i] * (255 - a)) / 255;
        pixels[k + 3] = 255;
    };
    const rect = (x, y, w, h, color) => {
        const c = typeof color === 'string' ? hex(color) : color;
        for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) put(x + i, y + j, c);
    };
    rect(0, 0, width, height, background);
    return {
        width,
        height,
        put,
        rect,
        /** Nearest-neighbor picture, scaled, as the game draws item textures. */
        image(src, w, h, x, y, scale, tint) {
            for (let j = 0; j < Math.floor(h * scale); j++) {
                for (let i = 0; i < Math.floor(w * scale); i++) {
                    const k = (Math.floor((j + 0.5) / scale) * w + Math.floor((i + 0.5) / scale)) * 4;
                    if (src[k + 3] > 0) put(x + i, y + j, tint ?? [src[k], src[k + 1], src[k + 2]], src[k + 3]);
                }
            }
        },
        /** align 0 left, 0.5 centred on x. Throws if the text would be cut off. */
        text(string, x, y, size = 2, color = '#14121A', align = 0) {
            const s = string.toUpperCase();
            const w = (s.length * 6 - 1) * size;
            let left = Math.round(x - w * align);
            if (left < 0 || left + w > width || y + 7 * size > height) throw Error(`text cut off: ${string}`);
            for (const ch of s) {
                font[ch]?.forEach((row, j) => {
                    for (let i = 0; i < 5; i++) if (row & (16 >> i)) rect(left + i * size, y + j * size, size, size, color);
                });
                left += 6 * size;
            }
        },
        png: () => encode(width, height, pixels),
    };
}
