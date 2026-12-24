// A tiny pixel canvas for the tooltip frames, written out as PNG. No dependencies.
import zlib from 'node:zlib';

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

/** A picture that pixels outside of it are silently left out of. */
export class Picture {
    constructor(width, height) {
        this.width = width;
        this.height = height;
        this.cells = new Array(width * height).fill(null);
    }
    set(x, y, color) {
        x = Math.round(x);
        y = Math.round(y);
        if (x >= 0 && y >= 0 && x < this.width && y < this.height) this.cells[y * this.width + x] = color;
    }
    get(x, y) {
        return x >= 0 && y >= 0 && x < this.width && y < this.height ? this.cells[y * this.width + x] : null;
    }
    rect(x, y, w, h, color) {
        for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) this.set(x + i, y + j, color);
    }
    line(x0, y0, x1, y1, color) {
        const steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0), 1);
        for (let i = 0; i <= steps; i++) this.set(x0 + ((x1 - x0) * i) / steps, y0 + ((y1 - y0) * i) / steps, color);
    }
    /** Rows of characters, each looked up in the palette; a space or dot leaves the pixel. */
    stamp(x, y, rows, palette) {
        rows.forEach((row, j) => [...row].forEach((c, i) => {
            if (c !== '.' && c !== ' ') this.set(x + i, y + j, palette[c]);
        }));
    }
    /** A dark rim around everything drawn, so it reads on any world behind it. */
    outline(color) {
        const edge = [];
        for (let y = 0; y < this.height; y++) {
            for (let x = 0; x < this.width; x++) {
                if (!this.get(x, y) && [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([i, j]) => {
                    const c = this.get(x + i, y + j);
                    return c && c !== color;
                })) edge.push([x, y]);
            }
        }
        edge.forEach(([x, y]) => this.set(x, y, color));
    }
    draw(other, x, y, flipX = false, flipY = false) {
        for (let j = 0; j < other.height; j++) {
            for (let i = 0; i < other.width; i++) {
                const c = other.get(flipX ? other.width - 1 - i : i, flipY ? other.height - 1 - j : j);
                if (c) this.set(x + i, y + j, c);
            }
        }
    }
    png() {
        const raw = Buffer.alloc((this.width * 4 + 1) * this.height);
        this.cells.forEach((c, i) => {
            if (!c) return;
            const x = i % this.width, y = (i / this.width) | 0;
            const at = y * (this.width * 4 + 1) + 1 + x * 4;
            raw.writeUInt32BE(parseInt(c.slice(1) + (c.length === 7 ? 'ff' : ''), 16) >>> 0, at);
        });
        const header = Buffer.alloc(13);
        header.writeUInt32BE(this.width);
        header.writeUInt32BE(this.height, 4);
        header[8] = 8;
        header[9] = 6;
        return Buffer.concat([
            Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
            chunk('IHDR', header),
            chunk('IDAT', zlib.deflateSync(raw)),
            chunk('IEND', Buffer.alloc(0)),
        ]);
    }
}
