// A small picture of characters, each a color of one metal. '.' is empty. Frames lie one under another, as the game reads them.
import { encode } from '../../weapons/art/canvas.mjs';
import { colorOf } from './metals.mjs';

export class Pic {
    constructor(rows, { wrap = false, size = 16 } = {}) {
        this.n = size;
        this.wrap = wrap;
        this.c = [...Array(size)].map((_, y) => [...Array(size)].map((__, x) => rows?.[y]?.[x] ?? '.'));
        if (rows && (rows.length !== size || rows.some((r) => r.length !== size))) throw Error(`not ${size} wide or high: ${rows.length}, ${rows.map((r) => r.length)}`);
    }

    at(x, y) {
        if (this.wrap) return this.c[(y % this.n + this.n) % this.n][(x % this.n + this.n) % this.n];
        return this.c[y]?.[x] ?? '.';
    }

    /** under: only where nothing is yet. */
    set(x, y, c, under = false) {
        if (this.wrap) { x = (x % this.n + this.n) % this.n; y = (y % this.n + this.n) % this.n; }
        if (x < 0 || y < 0 || x >= this.n || y >= this.n || c === undefined || (under && this.c[y][x] !== '.')) return this;
        this.c[y][x] = c;
        return this;
    }

    line(x0, y0, x1, y1, c, under) {
        const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0), 1);
        for (let i = 0; i <= n; i++) this.set(Math.round(x0 + ((x1 - x0) * i) / n), Math.round(y0 + ((y1 - y0) * i) / n), typeof c === 'function' ? c(i / n, i) : c, under);
        return this;
    }

    each(f) {
        for (let y = 0; y < this.n; y++) for (let x = 0; x < this.n; x++) { const c = f(x, y, this.at(x, y)); if (c !== undefined) this.c[y][x] = c; }
        return this;
    }

    /** Characters laid over it, '.' leaves what is there. */
    lay(rows, x0 = 0, y0 = 0) {
        rows.forEach((r, y) => [...r].forEach((c, x) => c !== '.' && this.set(x0 + x, y0 + y, c)));
        return this;
    }

    copy() { const p = new Pic(null, { wrap: this.wrap, size: this.n }); p.c = this.c.map((r) => [...r]); return p; }

    pixels(metal) {
        const out = new Uint8ClampedArray(this.n * this.n * 4);
        this.c.forEach((r, y) => r.forEach((c, x) => c !== '.' && out.set([...colorOf(metal, c), 255], (y * this.n + x) * 4)));
        return out;
    }
}
export function strip(frames, metal) {
    const n = frames[0].n, out = new Uint8ClampedArray(n * n * 4 * frames.length);
    frames.forEach((f, i) => out.set(f.pixels(metal), i * n * n * 4));
    return { width: n, height: n * frames.length, pixels: out, png: () => encode(n, n * frames.length, out) };
}
