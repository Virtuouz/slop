// The clips of abilities, filmed in the real game. See "Clips" in wiki/README.md for the files.
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';

/** The release on GitHub that holds the videos. They are too large for the project itself. */
export const RELEASE = 'wiki-clips';

/** A class within a Java file, from its name to its last brace. */
function classIn(code, name) {
  // Texts and comments may have braces that don't count. They are blanked out, not removed, so that places stay the same.
  const bare = code.replace(/\/\*[\s\S]*?\*\/|\/\/[^\n]*|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'/g, m => ' '.repeat(m.length));
  const start = new RegExp(`\\b(?:class|record|enum|interface) ${name}\\b`).exec(bare)?.index;
  if (start == null) return undefined;
  for (let i = bare.indexOf('{', start), depth = 0; i >= 0 && i < bare.length; i++) {
    if (bare[i] === '{') depth++;
    else if (bare[i] === '}' && --depth === 0) return code.slice(start, i + 1);
  }
  return undefined;
}

/** What a source such as `file`, `file.json#animations/dance` or `File.java#Dance` says now, or undefined if it isn't there. */
export function contentOf(root, source) {
  const [file, part] = source.split('#');
  const full = path.resolve(root, file);
  if (!full.startsWith(path.resolve(root) + path.sep)) throw new Error(`${file} is outside of the project`);
  if (!fs.existsSync(full)) return undefined;
  const content = fs.readFileSync(full, 'utf8').replace(/\r/g, '');
  if (!part) return content;
  return file.endsWith('.java') ? classIn(content, part) : JSON.stringify(part.split('/').reduce((v, k) => v?.[k], JSON.parse(content)));
}

/**
 * One number for everything a clip was filmed from. Each source is a file of the project, a part of
 * a JSON file, such as `mods/bosses/…/morwenna.animation.json#animations/dance`, or a class of a
 * Java file, such as `mods/…/GravelordMoves.java#Cleave`.
 */
export function fingerprint(root, sources) {
  const hash = crypto.createHash('sha256');
  for (const source of [...sources].sort()) hash.update(`${source}\0${contentOf(root, source) ?? ''}\0`);
  return hash.digest('hex').slice(0, 16);
}

const FIELDS = { still: 'string', width: 'number', height: 'number', filmed: 'string', from: 'object', fingerprint: 'string' };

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
    if (!/^[\w-]+\.(png|jpg|webp)$/.test(c.still) || (c.video !== undefined && !/^[\w-]+\.(mp4|webm)$/.test(c.video))) { problems.add(where, 'still must be a plain file name ending in png, jpg or webp, and video one ending in mp4 or webm'); continue; }
    if ((c.asset !== undefined || c.sha256 !== undefined) && !(c.video && /^[\w-]+\.(mp4|webm)$/.test(c.asset) && /^[0-9a-f]{64}$/.test(c.sha256))) { problems.add(where, `"asset" is the name of the video in the release ${RELEASE}, and "sha256" its checksum. It needs both, and "video"`); continue; }
    const find = name => [dir, media].filter(Boolean).map(d => path.join(d, path.dirname(file), name)).find(f => fs.existsSync(f));
    clips.set(id, { ...c, id, videoFile: c.video && find(c.video), stillFile: find(c.still), outdated: fingerprint(root, c.from) !== c.fingerprint });
  }
  return clips;
}

const checksum = file => crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex');

/**
 * Gets the videos from the release into the folder `media`, those that aren't there yet. One that
 * can't be had is said and left out: its page shows the picture alone.
 * @param from the address of the release's files
 * @returns {Promise<{had: number, got: number, lost: string[]}>}
 */
export async function fetchClips(clips, media, from, get = fetch) {
  const result = { had: 0, got: 0, lost: [] };
  const wanted = [...clips.values()].filter(c => c.asset);
  const one = async c => {
    const to = path.join(media, path.dirname(c.id), c.video);
    if (fs.existsSync(to)) {
      if (checksum(to) === c.sha256) { result.had++; return; }
      fs.rmSync(to);
    }
    try {
      const answer = await get(`${from}/${c.asset}`, { signal: AbortSignal.timeout(60_000) });
      if (!answer.ok) throw new Error(answer.status === 404 ? `it isn't in the release ${RELEASE}` : `GitHub answered ${answer.status}`);
      const data = Buffer.from(await answer.arrayBuffer());
      const sum = crypto.createHash('sha256').update(data).digest('hex');
      if (sum !== c.sha256) throw new Error(`its checksum is ${sum}, not the one in wiki/clips/${c.id}.json`);
      fs.mkdirSync(path.dirname(to), { recursive: true });
      fs.writeFileSync(to, data);
      result.got++;
    } catch (e) {
      result.lost.push(`${c.asset} for ${c.id}: ${e.message}`);
    }
  };
  // A few at a time.
  const next = wanted.values();
  await Promise.all(Array.from({ length: 6 }, async () => { for (const c of next) await one(c); }));
  result.lost.sort();
  return result;
}
