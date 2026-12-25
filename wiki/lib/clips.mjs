// The clips of abilities, filmed in the real game. See "Clips" in wiki/README.md for the files.
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';

/**
 * One number for everything a clip was filmed from. Each source is a file of the project, or a part
 * of a JSON file, such as `mods/bosses/…/morwenna.animation.json#animations/dance`.
 */
export function fingerprint(root, sources) {
  const hash = crypto.createHash('sha256');
  for (const source of [...sources].sort()) {
    const [file, part] = source.split('#');
    const full = path.resolve(root, file);
    if (!full.startsWith(path.resolve(root) + path.sep)) throw new Error(`${file} is outside of the project`);
    let content = '';
    if (fs.existsSync(full)) {
      content = fs.readFileSync(full, 'utf8').replace(/\r/g, '');
      if (part) content = JSON.stringify(part.split('/').reduce((v, k) => v?.[k], JSON.parse(content))) ?? '';
    }
    hash.update(`${source}\0${content}\0`);
  }
  return hash.digest('hex').slice(0, 16);
}

const FIELDS = { video: 'string', still: 'string', width: 'number', height: 'number', filmed: 'string', from: 'object', fingerprint: 'string' };

/**
 * Reads all descriptions of clips, by name such as `morwenna/dance`.
 * @param media another folder to look for the videos and stills in
 */
export function readClips(root, dir, media, problems) {
  const clips = new Map();
  if (!fs.existsSync(dir)) return clips;
  for (const file of fs.readdirSync(dir, { recursive: true }).map(String).filter(f => f.endsWith('.json')).sort()) {
    const id = file.slice(0, -5).split(path.sep).join('/'), where = `wiki/clips/${id}.json`;
    let c;
    try { c = JSON.parse(fs.readFileSync(path.join(dir, file), 'utf8')); } catch (e) { problems.add(where, `isn't valid JSON: ${e.message}`); continue; }
    const wrong = Object.keys(FIELDS).filter(k => typeof c[k] !== FIELDS[k]);
    if (wrong.length || !Array.isArray(c.from)) { problems.add(where, `these fields are missing or wrong: ${wrong.join(', ') || 'from'}`); continue; }
    if (![c.video, c.still].every(n => /^[\w-]+\.(mp4|webm|png|jpg|webp)$/.test(n))) { problems.add(where, 'video and still must be plain file names ending in mp4, webm, png, jpg or webp'); continue; }
    const find = name => [dir, media].filter(Boolean).map(d => path.join(d, path.dirname(file), name)).find(f => fs.existsSync(f));
    clips.set(id, { ...c, id, videoFile: find(c.video), stillFile: find(c.still), outdated: fingerprint(root, c.from) !== c.fingerprint });
  }
  return clips;
}
