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
async function tests() {
  for (const file of discovered('tests/**/*.test.mjs')) run(process.execPath, '--test', file);
  const specs = discovered('tests/**/*.spec.ts');
  if (specs.length) {
    const { launchBrowser } = await import('./browser.mjs');
    const browser = await launchBrowser();
    if (!browser) return;
    await browser.close();
    run('playwright', 'test', '--workers=1', ...specs);
  }
}
async function smoke() {
  await prepare();
  await scripts();
  const { dev } = await import('astro');
  const server = await dev({ server: { host: '127.0.0.1', port: 0, open: false } });
  try {
    const policy = 'src/features/navigation/routes.ts';
    const routes = fs.existsSync(policy) ? await import(pathToFileURL(policy).href) : null;
    for (const key of ['home:home', 'boss:aveline', 'weapon:sword']) {
      const { page } = destination(key, routes?.pathFor);
      const address = `http://127.0.0.1:${server.address.port}${url.pathname}${page}`;
      const response = await fetch(address, { redirect: 'error', signal: AbortSignal.timeout(60000) });
      const html = await response.text();
      const title = getSite().project().get(key).title;
      if (!response.ok || !html.includes('<main') || !html.includes(title)) throw Error(`${address} failed (${response.status})`);
      console.log(response.status, address, title);
    }
  } finally {
    await server.stop();
    console.log('Dev server stopped');
  }
}
try {
  const mode = process.argv[2] || 'verify';
  if (target(site + '/..') === 'site/dist') process.env.SLOP_RELEASE = '1';
  if (mode === 'verify') run('npm', 'run', 'check');
  if (mode === 'smoke') await smoke();
  else {
    if (mode !== 'test') await build();
    if (mode !== 'build') await tests();
  }
  if (mode === 'verify') {
    if (process.env.SLOP_RELEASE && !['speed', 'accessibility', 'agent-docs', 'switch'].every(name => fs.existsSync('checks/' + name + '.mjs'))) {
      throw Error('Release requires checks 40 through 43');
    }
    fs.writeFileSync(path.join(privateDir, 'verified.json'), JSON.stringify({
      sha: process.env.GITHUB_SHA, release: process.env.SLOP_RELEASE === '1',
    }));
  }
} catch (e) { report(e); }
