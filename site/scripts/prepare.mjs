import fs from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import { catalog, snapshot } from '../../wiki/lib/catalog.mjs';
import { readSample } from '../../wiki/lib/issues.mjs';
import { Problems, WikiError } from '../../wiki/lib/problems.mjs';
import { leaks } from '../../wiki/lib/spoilers.mjs';
import { project } from '../src/data/project.ts';

export const site = path.resolve(import.meta.dirname, '..'), root = path.dirname(site);
export const url = new URL(process.env.WIKI_URL || 'https://virtuouz.github.io/slop/');
url.pathname = url.pathname.replace(/\/*$/, '/');
export const privateDir = path.join(site, '.private');
const assets = path.join(privateDir, 'assets');
const write = (name, value) => fs.writeFileSync(path.join(privateDir, name), JSON.stringify(value));
export function report(error) {
  console.error(error instanceof WikiError ? error.message : error);
  process.exitCode = 1;
}

// Trusted workflow code invokes this branch once, before any package installation.
export async function saveIssues(file, token) {
  if (!token) throw Error('Live issues need the read-only workflow token');
  const { fetchIssues } = await import('../../wiki/lib/issues.mjs');
  const issues = await fetchIssues('Virtuouz/slop', token);
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, JSON.stringify({ saved: new Date().toISOString().slice(0, 10), issues }), { mode: 0o600 });
}

export async function prepare() {
  fs.rmSync(privateDir, { recursive: true, force: true });
  fs.mkdirSync(assets, { recursive: true });
  const problems = new Problems();
  const target = file => {
    const to = path.resolve(assets, file);
    if (!to.startsWith(assets + path.sep)) throw Error('Invalid asset path');
    fs.mkdirSync(path.dirname(to), { recursive: true });
    return to;
  };
  const { saved, issues } = readSample(process.env.WIKI_ISSUES || path.join(root, 'wiki/sample/issues.json'));
  const options = {
    root, repository: 'Virtuouz/slop', saved, issues, url, problems,
    date: new Date().toISOString().slice(0, 10),
    cache: path.join(root, 'build/wiki-pictures'), media: path.join(root, 'build/wiki-clips'),
    asset: (file, bytes) => fs.writeFileSync(target(file), bytes),
    mediaAsset: (file, from) => fs.copyFileSync(from, target(file)),
  };
  const data = catalog(options);
  for (const warning of new Set(data.warnings)) console.warn('Note: ' + warning);
  const result = snapshot(data, options);
  const input = { snapshot: result.snapshot, root, problems,
    read: file => JSON.parse(fs.readFileSync(path.resolve(site, file), 'utf8')) };
  for (const name of ['media', 'themes']) {
    const file = path.join(site, 'src/features', name, 'resolve.ts');
    if (fs.existsSync(file)) {
      try { await (await import(pathToFileURL(file).href)).load(input); }
      catch (e) { problems.add(path.relative(site, file), 'fix the loader: ' + e.message); }
    }
  }
  for (const level of ['blind', 'guided']) {
    const view = project(result.snapshot, level);
    for (const record of view.records) {
      for (const secret of leaks(JSON.stringify(record), result.secrets)) {
        problems.add(record.source, `conceal "${secret}" in the ${level} projection`);
      }
    }
    for (const secret of leaks(JSON.stringify(view), result.secrets)) {
      problems.add(level, `remove "${secret}" from the projection`);
    }
  }
  problems.stop();
  write('inventory.json', result.inventory);
  write('secrets.json', result.secrets);
  write('catalog.json', result.snapshot);
  console.log(`${result.snapshot.records.length} records, ${Object.keys(result.inventory).length} wiki pages, issues saved ${saved}`);
}

export async function scripts() {
  const { build } = await import('esbuild');
  const common = { bundle: true, minify: true, target: 'es2022', logLevel: 'error' };
  for (const entry of ['bootstrap', 'islands']) {
    await build({ ...common, entryPoints: ['src/scripts/' + entry + '.ts'], outfile: path.join(assets, entry + '.js') });
  }
  const entries = fs.globSync('src/features/*/*.ts').filter(f => !f.endsWith('/entry.ts') && !f.endsWith('/resolve.ts'));
  // Only explicitly registered modules are public. Dev and production use the same entry points.
  const clients = new Set();
  for (const file of fs.globSync('src/features/*/entry.ts')) {
    for (const [, name] of fs.readFileSync(file, 'utf8').matchAll(/\bfile\s*:\s*['"]([\w-]+\.ts)['"]/g)) {
      const source = path.join(path.dirname(file), name);
      if (!entries.includes(source)) throw Error(`${file}: missing client ${name}`);
      clients.add(source);
    }
  }
  if (clients.size) await build({ ...common, entryPoints: [...clients], format: 'esm', splitting: true,
    outbase: 'src/features', outdir: path.join(assets, 'clients') });
}

if (process.argv[1] === import.meta.filename) {
  try {
    if (process.argv[2] === '--issues') await saveIssues(process.argv[3], process.env.GITHUB_TOKEN);
    else {
      await prepare();
      if (!process.argv.includes('--data-only')) await scripts();
    }
  } catch (e) { report(e); }
}
