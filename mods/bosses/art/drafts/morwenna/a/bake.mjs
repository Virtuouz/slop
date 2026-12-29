import { motion } from './motion.mjs';
import { sunlight, needles } from './sun.mjs';
import fs from 'node:fs';
import { png } from '../../../../../mob-affixes/art/scripts/lib.mjs';
import { build } from './model.mjs';
const assets = 'mods/bosses/src/main/resources/assets/slop_bosses';
sunlight(assets);
needles(assets);
for (const form of [1, 2]) {
  const m = build(form);
  const name = m.id = form === 1 ? 'morwenna_bride' : 'morwenna_refusal';
  motion(m, form === 2);
  fs.writeFileSync(new URL(name + '.bbmodel', import.meta.url), JSON.stringify(m.bbmodel()));
  const save = (dir, ext, data) => fs.writeFileSync(`${assets}/${dir}/entity/${name}${ext}`, data);
  save('geo', '.geo.json', JSON.stringify(m.geo()) + '\n');
  save('animations', '.animation.json', JSON.stringify(m.gecko()) + '\n');
  save('textures', '.png', png(m.tw, m.th, m.tex));
  save('textures', '_glowmask.png', png(m.tw, m.th, m.glow));
  console.log(name, m.used, m.bones.flatMap(b => b.cubes).length);
}
