#!/usr/bin/env node
// Clips of abilities. `node wiki/clips.mjs` lists those that are missing or outdated, and
// `node wiki/clips.mjs stamp <name>` writes down that one was filmed from what is there now.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { fingerprint, readClips } from './lib/clips.mjs';
import { isBoss, readFacts } from './lib/facts.mjs';
import { Problems } from './lib/problems.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..'), dir = path.join(root, 'wiki/clips');
const problems = new Problems();
const [what, name] = process.argv.slice(2);

if (what === 'stamp') {
  const file = path.resolve(dir, `${name}.json`);
  if (!name || !file.startsWith(dir + path.sep) || !fs.existsSync(file)) {
    console.error('Say which clip, such as: node wiki/clips.mjs stamp morwenna/dance   Its description has to be in wiki/clips already.');
    process.exit(1);
  }
  const clip = JSON.parse(fs.readFileSync(file, 'utf8'));
  for (const source of clip.from) if (!fs.existsSync(path.join(root, source.split('#')[0]))) problems.add(name, `${source} isn't there`);
  problems.stop();
  clip.filmed = new Date().toISOString().slice(0, 10);
  clip.fingerprint = fingerprint(root, clip.from);
  fs.writeFileSync(file, JSON.stringify(clip, null, 2) + '\n');
  console.log(`${name}: filmed today, ${clip.fingerprint}`);
} else {
  const facts = readFacts(root, problems), clips = readClips(root, dir, null, problems);
  problems.stop();
  const wanted = [];
  for (const f of facts.families) {
    for (const k of f.abilities) wanted.push([`${f.id}/${k.id}`]);
    if (f.title) for (const { tier } of f.forms.filter(x => isBoss(x.tier))) for (const m of [...f.title.moves, 'enrage', 'weak']) wanted.push([`${f.id}/${tier}/${m}`, `${f.id}/${m}`]);
  }
  for (const b of facts.bosses.values()) for (const id of [...b.abilities.keys(), ...b.followers.map(f => f.id)]) wanted.push([`${b.id}/${id}`]);
  for (const names of wanted) {
    const clip = names.map(n => clips.get(n)).find(Boolean);
    if (!clip) console.log(`missing    ${names.join('  or  ')}`);
    else if (clip.outdated) console.log(`outdated   ${clip.id}, filmed ${clip.filmed}`);
  }
}
