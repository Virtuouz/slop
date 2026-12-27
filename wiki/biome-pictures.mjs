#!/usr/bin/env node
// Makes the pictures of a biome's page from those of the game. First take them:
//   ./gradlew :testbed:runBossShots -Pbiome=<id>
// then `node wiki/biome-pictures.mjs <name>`, where <name> is the last part of the ID. Needs ffmpeg,
// on the path or named in FFMPEG.
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { readBiomes } from './lib/biomes.mjs';
import { fingerprint } from './lib/clips.mjs';
import { Problems } from './lib/problems.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const WIDTH = 960, HEIGHT = 540, MOST = 60_000;
const [name] = process.argv.slice(2);

const problems = new Problems();
const biome = readBiomes(root, problems).find(b => b.short === name);
problems.stop();
if (!biome) {
  console.error('Name a biome that a mod has in its data, such as: node wiki/biome-pictures.mjs grey_wood');
  process.exit(1);
}
const shots = path.join(root, 'testbed/run/shots/screenshots'), to = path.join(root, 'wiki/clips/biome', name);
for (const view of ['middle', 'border', 'above', 'night']) {
  const from = path.join(shots, `${name}_${view}.png`), still = path.join(to, `${view}.webp`);
  if (!fs.existsSync(from)) {
    console.error(`${from} isn't there. Take the pictures first.`);
    process.exit(1);
  }
  fs.mkdirSync(to, { recursive: true });
  // As good as fits into the size the wiki allows.
  for (let quality = 85; quality > 10; quality -= 10) {
    execFileSync(process.env.FFMPEG || 'ffmpeg', ['-y', '-loglevel', 'error', '-i', from, '-vf', `scale=${WIDTH}:${HEIGHT}`, '-c:v', 'libwebp', '-quality', `${quality}`, '-compression_level', '6', still]);
    if (fs.statSync(still).size <= MOST) break;
  }
  fs.writeFileSync(path.join(to, `${view}.json`), JSON.stringify({ still: `${view}.webp`, width: WIDTH, height: HEIGHT, filmed: new Date().toISOString().slice(0, 10), from: biome.from, fingerprint: fingerprint(root, biome.from) }, null, 2) + '\n');
}
console.log(`Wrote the pictures of ${biome.name} into wiki/clips/biome/${name}. Look at them.`);
