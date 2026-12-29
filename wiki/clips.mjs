#!/usr/bin/env node
// Clips of abilities. `node wiki/clips.mjs` lists those that are missing or outdated,
// `node wiki/clips.mjs stamp <name>` writes down that one was filmed from what is there now, and
// `node wiki/clips.mjs fetch` gets the videos from the release on GitHub.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { contentOf, fetchClips, fingerprint, readClips, RELEASE } from './lib/clips.mjs';
import { isBoss, readFacts } from './lib/facts.mjs';
import { Problems } from './lib/problems.mjs';
import { readFolder } from './lib/texts.mjs';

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
  for (const source of clip.from) if (contentOf(root, source) === undefined) problems.add(name, `${source} isn't there`);
  problems.stop();
  clip.filmed = new Date().toISOString().slice(0, 10);
  clip.fingerprint = fingerprint(root, clip.from);
  fs.writeFileSync(file, JSON.stringify(clip, null, 2) + '\n');
  console.log(`${name}: filmed today, ${clip.fingerprint}`);
} else if (what === 'fetch') {
  const media = path.join(root, 'build/wiki-clips'), clips = readClips(root, dir, media, problems);
  problems.stop();
  const { had, got, lost } = await fetchClips(clips, media, `https://github.com/Virtuouz/slop/releases/download/${RELEASE}`);
  console.log(`${got} clips fetched, ${had} were there already.`);
  // Not an error: the page shows the picture then, and the site is still published.
  for (const l of lost) console.log(`${process.env.GITHUB_ACTIONS ? '::warning::' : ''}Missing: ${l}. The page shows its picture instead.`);
} else {
  const facts = readFacts(root, problems), clips = readClips(root, dir, null, problems);
  problems.stop();
  const wanted = [];
  for (const f of facts.families) {
    for (const k of f.abilities) wanted.push([`${f.id}/${k.id}`]);
    if (f.title) for (const { tier } of f.forms.filter(x => isBoss(x.tier))) for (const m of [...f.title.moves, 'enrage', 'weak']) wanted.push([`${f.id}/${tier}/${m}`, `${f.id}/${m}`]);
  }
  for (const b of facts.bosses.values()) for (const id of [...b.abilities.keys(), ...b.followers.map(f => f.id)]) wanted.push([`${b.id}/${id}`]);
  const texts = path.join(root, 'wiki/texts');
  for (const [type, text] of readFolder(texts, 'weapons', problems)) {
    for (const move of ['combo', 'heavy']) if (text.sections.has(move)) wanted.push([`${type}/${move}`]);
  }
  for (const text of readFolder(texts, 'pages', problems).values()) for (const m of text.intro.matchAll(/\{\{clip (\S+)/g)) wanted.push([m[1]]);
  for (const names of wanted) {
    const clip = names.map(n => clips.get(n)).find(Boolean);
    if (!clip) console.log(`missing    ${names.join('  or  ')}`);
    else if (clip.outdated) console.log(`outdated   ${clip.id}, filmed ${clip.filmed}`);
    else if (!clip.video) console.log(`no clip    ${clip.id}, only a picture`);
  }
}
