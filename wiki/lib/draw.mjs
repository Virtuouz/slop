// Draws a creature without a browser or a graphics card, for the small pictures.
import { apply, shade, turn } from '../site/model.js';

const FINE = 3; // Each pixel is the mean of so many squared.

/**
 * @param yaw from which side, 0 being its front
 * @param lift how far the view looks down, in degrees
 * @param frame `[width, height, left, bottom, blocks a pixel]`, or a size to fit it into a square
 */
export function draw(creature, map, glow, { yaw, lift = 0, size, frame }) {
  const c = Math.cos(yaw), s = Math.sin(yaw), cl = Math.cos((lift * Math.PI) / 180), sl = Math.sin((lift * Math.PI) / 180);
  // Right, up and toward the viewer, who stands before its face, which looks along -z.
  const view = ([x, y, z]) => {
    const right = -x * c - z * s, away = -x * s + z * c;
    return [right, y * cl + away * sl, y * sl - away * cl];
  };
  const faces = [];
  const lo = [Infinity, Infinity], hi = [-Infinity, -Infinity];
  creature.shapes.forEach((shape, i) => {
    if (!creature.visible[i]) return;
    const m = creature.matrices[i];
    for (let k = 0; k < shape.length; k += 24) {
      const corners = [0, 8, 16].map(o => {
        const p = view(apply(m, shape[k + o], shape[k + o + 1], shape[k + o + 2]));
        for (let a = 0; a < 2; a++) { lo[a] = Math.min(lo[a], p[a]); hi[a] = Math.max(hi[a], p[a]); }
        return [...p, shape[k + o + 6], shape[k + o + 7]];
      });
      faces.push([corners, shade(turn(m, shape[k + 3], shape[k + 4], shape[k + 5]))]);
    }
  });
  let width, height, left, bottom, unit;
  if (frame) [width, height, left, bottom, unit] = frame;
  else {
    width = height = size;
    unit = (Math.max(hi[0] - lo[0], hi[1] - lo[1]) * 1.04) / size;
    left = (lo[0] + hi[0]) / 2 - (unit * size) / 2;
    bottom = (lo[1] + hi[1]) / 2 - (unit * size) / 2;
  }
  const W = width * FINE, H = height * FINE, u = unit / FINE;
  const depth = new Float32Array(W * H).fill(-Infinity), color = new Uint8Array(W * H * 4);
  const texel = (t, x, y) => {
    const tx = Math.min(t.width - 1, Math.max(0, Math.floor(x * t.width))), ty = Math.min(t.height - 1, Math.max(0, Math.floor(y * t.height)));
    return (ty * t.width + tx) * 4;
  };
  for (const [corners, light] of faces) {
    const [a, b, d] = corners.map(p => [(p[0] - left) / u, H - (p[1] - bottom) / u, p[2], p[3], p[4]]);
    const area = (b[0] - a[0]) * (d[1] - a[1]) - (d[0] - a[0]) * (b[1] - a[1]);
    if (Math.abs(area) < 1e-6) continue;
    const x0 = Math.max(0, Math.floor(Math.min(a[0], b[0], d[0]))), x1 = Math.min(W - 1, Math.ceil(Math.max(a[0], b[0], d[0])));
    const y0 = Math.max(0, Math.floor(Math.min(a[1], b[1], d[1]))), y1 = Math.min(H - 1, Math.ceil(Math.max(a[1], b[1], d[1])));
    for (let y = y0; y <= y1; y++) {
      for (let x = x0; x <= x1; x++) {
        const px = x + 0.5, py = y + 0.5;
        const wb = ((px - a[0]) * (d[1] - a[1]) - (d[0] - a[0]) * (py - a[1])) / area;
        const wd = ((b[0] - a[0]) * (py - a[1]) - (px - a[0]) * (b[1] - a[1])) / area;
        const wa = 1 - wb - wd;
        if (wa < -1e-6 || wb < -1e-6 || wd < -1e-6) continue;
        const z = wa * a[2] + wb * b[2] + wd * d[2], at = y * W + x;
        if (z <= depth[at]) continue;
        const tu = wa * a[3] + wb * b[3] + wd * d[3], tv = wa * a[4] + wb * b[4] + wd * d[4];
        const g = glow && texel(glow, tu, tv), m = texel(map, tu, tv);
        const glows = glow && glow.data[g + 3] >= 26;
        if (!glows && map.data[m + 3] < 26) continue;
        depth[at] = z;
        for (let k = 0; k < 3; k++) color[at * 4 + k] = glows ? glow.data[g + k] : map.data[m + k] * light;
        color[at * 4 + 3] = 255;
      }
    }
  }
  const data = new Uint8Array(width * height * 4);
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      const sum = [0, 0, 0, 0];
      for (let j = 0; j < FINE; j++) {
        for (let i = 0; i < FINE; i++) {
          const o = ((y * FINE + j) * W + x * FINE + i) * 4;
          if (color[o + 3]) { sum[3]++; for (let k = 0; k < 3; k++) sum[k] += color[o + k]; }
        }
      }
      const o = (y * width + x) * 4;
      if (sum[3]) { for (let k = 0; k < 3; k++) data[o + k] = sum[k] / sum[3]; data[o + 3] = (sum[3] / FINE / FINE) * 255; }
    }
  }
  return { width, height, data };
}
