// Run from the repository root after baking.
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = file => JSON.parse(fs.readFileSync('mods/bosses/src/main/resources/assets/slop_bosses/'+file+'.json'));
const sun = read('slop_core/effect/black_sun');
assert(sun.at.late > 0);
// Any partial camera turn changes sign when the eye crosses the disc.
assert(sun.layers.every(layer => !layer.face && layer.depth === .3));
assert(sun.layers.some(l => l.kind === 'slop_core:ring' && l.inner === 0 && l.blend === 'cover'));
assert(sun.layers.some(l => l.kind === 'slop_core:flame_sheet'));

for (const look of ['bride','refusal']) {
  const model = 'morwenna_' + look;
  const {bones} = read('geo/entity/'+model+'.geo')['minecraft:geometry'][0];
  const names = new Set(bones.map(b => b.name));
  const anchor = bones.find(b => b.name === sun.at.bone);
  assert(anchor && !anchor.cubes?.length);
  assert(!bones.some(b => /^(flare_|sun_corona)/.test(b.name)));
  assert.equal(names.has('train'),look === 'refusal');
  const {animations} = read('animations/entity/'+model+'.animation');
  for (const clip of [animations.idle,animations.walk]) {
    for (const [bone,channels] of Object.entries(clip.bones)) {
      assert(names.has(bone),bone);
      for (const keys of Object.values(channels)) {
        const poses = Object.values(keys);
        assert.deepEqual(poses[0],poses.at(-1),bone);
      }
    }
  }
}
