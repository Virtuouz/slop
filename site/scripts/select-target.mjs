import fs from 'node:fs';
import path from 'node:path';

export function target(root) {
  const file = path.join(root, 'site/publish-target.txt');
  if (!fs.existsSync(file)) return 'build/wiki';
  if (!fs.lstatSync(file).isFile() || !['astro', 'astro\n'].includes(fs.readFileSync(file, 'utf8'))) {
    throw Error('site/publish-target.txt must be absent or contain only astro');
  }
  return 'site/dist';
}

export function select({ root, sha, main, wiki, astro, verified, event, ref }) {
  if (event === 'pull_request' || ref !== 'refs/heads/main') throw Error('Only trusted main runs can deploy');
  if (!/^[0-9a-f]{40}$/.test(sha) || sha !== main) throw Error('Stale revision, use current main');
  const directory = target(root);
  if (wiki !== 'success') throw Error('The live writer must pass');
  if (directory === 'site/dist' && (astro !== 'success' || !verified?.release || verified.sha !== sha)) {
    throw Error('Missing integrated verification for this revision');
  }
  for (const file of ['index.html', '404.html']) {
    const name = path.join(root, directory, file);
    if (!fs.existsSync(name) || !fs.statSync(name).isFile() || !fs.statSync(name).size) throw Error(`Missing artifact ${directory}/${file}`);
  }
  return directory;
}

if (import.meta.filename === process.argv[1]) {
  const root = process.cwd(), env = process.env;
  try {
    if (process.argv[2] === '--target') console.log(target(root));
    else {
      const verified = target(root) === 'site/dist' && JSON.parse(fs.readFileSync('site/.private/verified.json', 'utf8'));
      console.log(select({ root, sha: env.GITHUB_SHA, main: env.MAIN_SHA, wiki: env.WIKI_RESULT,
        astro: env.ASTRO_RESULT, event: env.GITHUB_EVENT_NAME, ref: env.GITHUB_REF, verified }));
    }
  } catch (e) { console.error(e.message); process.exitCode = 1; }
}
