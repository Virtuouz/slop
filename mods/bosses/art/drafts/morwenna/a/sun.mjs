import fs from 'node:fs';
import { png } from '../../../../../mob-affixes/art/scripts/lib.mjs';
import { ramp, SUN } from './kit.mjs';

// Unroll the disc and the cracks in the original sculpture into ring textures.
export function sunlight(assets) {
  const width = 256,
    height = 48;
  const image = new Uint8ClampedArray(width * height * 4);
  const paths = [[[1, .42], [.72, .3], [.55, .36], [.3, .08], [.12, .12], [-.08, -.2], [-.3, -.26], [-.42, -.52]], [[.3, .08], [.34, -.2], [.2, -.42]], [[-.08, -.2], [-.4, -.02], [-.6, .1]]];
  function gap(x, y) {
    let d = 2;
    for (const line of paths) for (let i = 1; i < line.length; i++) {
      const [a, b] = line[i - 1],
        dx = line[i][0] - a,
        dy = line[i][1] - b;
      const t = Math.max(0, Math.min(1, ((x - a) * dx + (y - b) * dy) / (dx * dx + dy * dy)));
      d = Math.min(d, Math.hypot(x - a - dx * t, y - b - dy * t));
    }
    return d;
  }
  for (const cracked of [false, true]) {
    for (let i = 0; i < width; i++) for (let j = 0; j < height; j++) {
      const a = (i + .5) * 2 * Math.PI / width,
        r = (j + .5) / height;
      const d = gap(r * Math.sin(a), r * Math.cos(a));
      const eddy = Math.sin(r * 23 + Math.sin(3 * a) + 2 * a);
      const shade = r ** 3 * (5 + 3 * eddy) + 42 * r ** 15;
      const color = cracked ? d > .07 ? [0,0,0] : d < .035 ? ramp(SUN, .55 + r * .42) : [91, 13, 5] : [7 + shade, 4 + shade * .14, 8 + shade * .14];
      image.set([...color, cracked && d > .07 ? 0 : 255], (j * width + i) * 4);
    }
    const name = cracked ? 'sun_fracture' : 'black_sun';
    fs.writeFileSync(assets + '/textures/effect/' + name + '.png', png(width, height, image));
  }
}

// Fine, uneven needles beyond the moving flames echo the hem.
export function needles(assets) {
  const width = 512, height = 32;
  const image = new Uint8ClampedArray(width * height * 4);
  for (let i = 0; i < width; i++) {
    const spike = Math.floor(i / 8);
    const length = 5 + 26 * (.5 + .5 * Math.sin(23.37 * spike)) ** 2;
    for (let j = 0; j < length; j++) {
      const t = j / length;
      if (Math.abs(i % 8 - 3.5 - t*t*1.5) > 3 - 2.6*t) continue;
      image.set([...ramp(SUN,.95-.84*t),255],(j*width+i)*4);
    }
  }
  fs.writeFileSync(assets+'/textures/effect/sun_needles.png',png(width,height,image));
}
