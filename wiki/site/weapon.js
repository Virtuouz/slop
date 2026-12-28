// One of our weapons, put together from its drawn layers the way the game does it: the layers and
// colors as in WeaponLook.java and MaterialColors.java, the shape as in PixelMesh.java. The page
// and the build, which draws the small pictures, share it.
const GRAYS = [40, 90, 140, 190, 240], FLECK = 115, DARK = [0x0e, 0x0a, 0x12], SHINE = [0xff, 0xfa, 0xeb], WHITE = [255, 255, 255];
const parts = color => [color >> 16, (color >> 8) & 255, color & 255];
const mix = (from, to, share) => from.map((a, i) => Math.round(a + (to[i] - a) * share));

/** What a drawn color becomes in a material: grays take its colors, grays without green those of its light, all others stay. */
function dye({ color, fleck, light = '#A84CF4' }) {
  const own = parts(parseInt(color.slice(1), 16));
  const ramp = [mix(DARK, own, 0.14), mix(DARK, own, 0.36), mix(DARK, own, 0.6), mix(DARK, own, 0.84), mix(own, SHINE, 0.25)];
  const spot = fleck ? parts(parseInt(fleck.slice(1), 16)) : ramp[1];
  const magic = parts(parseInt(light.slice(1), 16));
  const beam = [mix(DARK, magic, 0.4), mix(DARK, magic, 0.7), magic, mix(magic, WHITE, 0.42), mix(magic, WHITE, 0.86)];
  const step = drawn => GRAYS.reduce((near, gray, i) => (Math.abs(gray - drawn) < Math.abs(GRAYS[near] - drawn) ? i : near), 0);
  return drawn => {
    const [r, g, b] = parts(drawn);
    if (r && r === b && !g) return beam[step(r)];
    if (r !== g || r !== b) return [r, g, b];
    if (r === FLECK) return spot;
    return ramp[step(r)];
  };
}

/**
 * Lays the chosen parts over each other.
 * @param kit the layers of one kind of weapon, each as x, y, color and thickness of its pixels in a row
 * @param choice `form` from 1 to 5, as its rarity says, `material`, `handleMaterial` if the handle's is another,
 *   and `blade`, `handle` and `named` if they are to be seen
 * @returns {{size: number, colors: Uint8ClampedArray, depths: Uint8Array}}
 */
export function compose(kit, { blade, handle, material, handleMaterial, form, named }) {
  const { size } = kit, colors = new Uint8ClampedArray(size * size * 4), depths = new Uint8Array(size * size);
  const ofHead = kit.materials[material], ofGrip = kit.materials[handleMaterial || material], head = dye(ofHead), grip = dye(ofGrip);
  // Some materials have pictures of their own.
  const own = (part, { family }) => part && (part.families?.[family] || part);
  const top = own(kit.blades[blade], ofHead), haft = own(kit.handles[handle], ofGrip), at = haft?.at || [0, 0];
  const drawn = part => (part.forms ? part.forms[form - 1] : part.layer);
  const lay = (layer, color, [dx, dy] = [0, 0]) => {
    for (let i = 0; i < (layer || []).length; i += 4) {
      const x = layer[i] + dx, y = layer[i + 1] + dy;
      if (x < 0 || y < 0 || x >= size || y >= size) continue;
      colors.set([...color(layer[i + 2]), 255], (y * size + x) * 4);
      depths[y * size + x] = layer[i + 3];
    }
  };
  const grown = top?.growth[form - 1], held = haft?.growth?.[form - 1];
  if (grown) lay(grown[0], head, at);
  if (held) lay(held[0], grip);
  if (haft) lay(drawn(haft), grip);
  if (held) lay(held[1], grip);
  if (top) lay(drawn(top), head, at);
  if (grown) lay(grown[1], head, at);
  if (named) lay(kit.named[named].layer, head, at);
  return { size, colors, depths };
}

/**
 * The model of a picture: every pixel a box as thick as its layer says, joined where neighbors are
 * equally thick.
 * @param upright stands on its grip instead of lying across, as items are drawn
 * @param ranged bow pictures already stand upright
 */
export function model({ size, colors, depths }, upright, ranged = false) {
  const depth = (x, y) => (x < 0 || y < 0 || x >= size || y >= size ? 0 : depths[y * size + x]);
  const done = new Uint8Array(size * size), boxes = [], unit = 16 / size;
  let low = Infinity;
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) if (depth(x, y)) low = Math.min(low, (ranged ? 0 : x) + size - 1 - y);
  const shift = upright && !ranged ? low / 2 : size / 2;
  const bottom = upright && ranged ? low : shift;
  const free = (x, y, d) => depth(x, y) === d && !done[y * size + x];
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      const d = depth(x, y);
      if (!d || done[y * size + x]) continue;
      let w = 1, h = 1;
      while (free(x + w, y, d)) w++;
      const row = at => { for (let i = 0; i < w; i++) if (!free(x + i, at, d)) return false; return true; };
      while (row(y + h)) h++;
      for (let j = 0; j < h; j++) done.fill(1, (y + j) * size + x, (y + j) * size + x + w);
      const open = (n, of) => { for (let i = 0; i < n; i++) if (depth(...of(i)) < d) return true; return false; };
      // A little inside of its pixels, so that no neighbor's color shows at an edge.
      const e = 0.02, side = (u, v, across, down) => [u + e, v + e, across - 2 * e, down - 2 * e];
      const front = side(x, y, w, h);
      boxes.push([
        (x - shift) * unit, (size - y - h - bottom) * unit, (-d * unit) / 4, w * unit, h * unit, (d * unit) / 2, 0, 0, 0, 0, 0, 0, 0,
        [
          front,
          open(h, i => [x - 1, y + i]) ? side(x, y, 1, h) : 0,
          [front[0] + front[2], front[1], -front[2], front[3]],
          open(h, i => [x + w, y + i]) ? side(x + w - 1, y, 1, h) : 0,
          open(w, i => [x + i, y - 1]) ? side(x, y, w, 1) : 0,
          open(w, i => [x + i, y + h]) ? side(x, y + h - 1, w, 1) : 0,
        ],
      ]);
    }
  }
  return { t: [size, size], b: [{ p: -1, o: [0, 0, 0], ...(upright && !ranged ? { r: [0, 0, -45] } : {}), c: boxes }], a: {} };
}

/** Everything the 3D view and the small pictures need for one choice. */
export function forge(kit, choice, upright = true) {
  const picture = compose(kit, choice);
  return { model: model(picture, upright, kit.ranged), look: { scale: kit.named[choice.named]?.held ?? kit.held }, picture };
}
