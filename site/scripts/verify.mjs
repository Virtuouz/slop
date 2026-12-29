import fs from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import { spawnSync } from 'node:child_process';
import { Problems } from '../../wiki/lib/problems.mjs';
import { destination } from '../src/data/links.ts';
import { getSite } from '../src/data/index.ts';
import { prepare, privateDir, report, scripts, site, url } from './prepare.mjs';
import { target } from './select-target.mjs';
import { validate } from './check-output.mjs';

const dist = path.join(site, 'dist');
const discovered = pattern => fs.globSync(pattern).sort();
const run = (bin, ...args) => {
  const result = spawnSync(bin, args, { stdio: 'inherit' });
  if (result.error || result.status !== 0) throw result.error || Error(`${bin} ${args.join(' ')} failed`);
};
async function hooks(folder, shared) {
  const problems = new Problems();
  for (const name of discovered(folder + '/*.mjs')) {
    try {
      const hook = await import(pathToFileURL(name).href);
      if (hook.default) await hook.default({ ...shared, problems });
    } catch (e) {
      for (const message of e.problems || [e.message]) problems.add(name, message);
    }
  }
  problems.stop();
}
async function build() {
  fs.rmSync(dist, { recursive: true, force: true });
  await prepare();
  await scripts();
  const policy = 'src/features/navigation/routes.ts';
  const routes = fs.existsSync(policy) ? await import(pathToFileURL(policy).href) : null;
  const projection = getSite().project();
  const problems = new Problems(), pages = new Set(), expected = [];
  for (const r of projection.records) {
    try {
      const { page, fragment } = destination(r.key, routes?.pathFor);
      const file = page === '404.html' ? page : page + 'index.html';
      if (!fragment && pages.has(file)) problems.add(r.source, `duplicate route ${file}, assign a unique path`);
      if (!fragment) pages.add(file);
      expected.push({ key: r.key, file, fragment, anchors: fragment ? [fragment, ...r.anchors] : r.anchors });
    } catch (e) { problems.add(r.source, e.message); }
  }
  for (const r of expected) if (!pages.has(r.file)) problems.add(r.key, `register the owning page ${r.file}`);
  problems.stop();
  fs.writeFileSync(path.join(privateDir, 'routes.json'), JSON.stringify({ expected, proof: !routes }));
  run('astro', 'build');
  const shared = { dist, base: url.pathname, origin: url.origin, projection, getSite, routes: expected, privateDir };
  await hooks('postbuild', shared);
  await validate();
  await hooks('checks', shared);
}
function tests() {
  for (const file of discovered('tests/**/*.test.mjs')) run(process.execPath, '--test', file);
  const specs = discovered('tests/**/*.spec.ts');
  if (specs.length) run('playwright', 'test', '--workers=1', ...specs);
}
try {
  const mode = process.argv[2] || 'verify';
  if (target(site + '/..') === 'site/dist') process.env.SLOP_RELEASE = '1';
  if (mode === 'verify') run('npm', 'run', 'check');
  if (mode !== 'test') await build();
  if (mode !== 'build') tests();
  if (mode === 'verify') {
    if (process.env.SLOP_RELEASE && !['speed', 'accessibility', 'agent-docs', 'switch'].every(name => fs.existsSync('checks/' + name + '.mjs'))) {
      throw Error('Release requires checks 40 through 43');
    }
    fs.writeFileSync(path.join(privateDir, 'verified.json'), JSON.stringify({
      sha: process.env.GITHUB_SHA, release: process.env.SLOP_RELEASE === '1',
    }));
  }
} catch (e) { report(e); }
