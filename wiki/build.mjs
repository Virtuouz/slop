#!/usr/bin/env node
// Builds the wiki. `node wiki/build.mjs --serve` builds it and shows it at http://localhost:4173/.
import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';
import { parseArgs } from 'node:util';
import { fileURLToPath } from 'node:url';
import { fetchIssues, readSample } from './lib/issues.mjs';
import { buildSite, WikiError } from './lib/site.mjs';

const REPOSITORY = 'Virtuouz/slop';
// Where the site is. A domain of its own only needs another WIKI_URL.
const URL_USUAL = 'https://virtuouz.github.io/slop/';
const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const sample = path.join(root, 'wiki/sample/issues.json');

const { values: args } = parseArgs({
  options: {
    out: { type: 'string', default: path.join(root, 'build/wiki') },
    // Where `node wiki/clips.mjs fetch` puts them.
    media: { type: 'string', default: path.join(root, 'build/wiki-clips') },
    port: { type: 'string', default: '4173' },
    serve: { type: 'boolean' },
    'refresh-issues': { type: 'boolean' },
  },
});

async function build() {
  const input = process.env.WIKI_ISSUES;
  const token = input && !args['refresh-issues'] ? undefined : process.env.GITHUB_TOKEN;
  if (args['refresh-issues']) {
    const issues = await fetchIssues(REPOSITORY, token);
    fs.writeFileSync(sample, JSON.stringify({ saved: new Date().toISOString().slice(0, 10), issues }, null, 1) + '\n');
    console.log(`Saved ${issues.length} issues to wiki/sample/issues.json`);
  }
  const saved = readSample(args['refresh-issues'] ? sample : input || sample);
  const issues = token && !args['refresh-issues'] ? await fetchIssues(REPOSITORY, token) : saved.issues;
  const start = Date.now();
  const { pages, warnings } = buildSite({
    root, out: path.resolve(args.out), media: args.media, cache: path.join(root, 'build/wiki-pictures'), url: process.env.WIKI_URL || URL_USUAL, repository: REPOSITORY, issues,
    issuesFrom: token || input ? 'when this page was built' : `as saved on ${saved.saved}`,
    commit: commit(), date: new Date().toISOString().slice(0, 10),
  });
  warnings.forEach(w => console.warn(`Note: ${w}`));
  console.log(`${pages} pages in ${path.resolve(args.out)}, ${((Date.now() - start) / 1000).toFixed(1)} s${token || input ? '' : '. Progress comes from the saved sample of the issues'}`);
}

function commit() {
  try {
    return execFileSync('git', ['rev-parse', 'HEAD'], { cwd: root, encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim();
  } catch {
    return '';
  }
}

const TYPES = { html: 'text/html', js: 'text/javascript', css: 'text/css', json: 'application/json', svg: 'image/svg+xml', png: 'image/png', webp: 'image/webp', jpg: 'image/jpeg', mp4: 'video/mp4', webm: 'video/webm' };

/** Only for looking at the site on this computer. */
function serve() {
  const out = path.resolve(args.out), base = new URL(process.env.WIKI_URL || URL_USUAL).pathname;
  http.createServer((ask, answer) => {
    const where = decodeURIComponent(new URL(ask.url, 'http://localhost').pathname);
    if (!where.startsWith(base)) { answer.writeHead(302, { location: base }); answer.end(); return; }
    let file = path.join(out, where.slice(base.length));
    if (where.endsWith('/')) file = path.join(file, 'index.html');
    const found = file.startsWith(out + path.sep) && fs.existsSync(file) && fs.statSync(file).isFile();
    if (!found) file = path.join(out, '404.html');
    answer.writeHead(found ? 200 : 404, { 'content-type': `${TYPES[path.extname(file).slice(1)] || 'application/octet-stream'}${/html|js|css|json/.test(path.extname(file)) ? '; charset=utf-8' : ''}`, 'cache-control': 'no-cache' });
    fs.createReadStream(file).pipe(answer);
  }).listen(+args.port, '127.0.0.1', () => console.log(`Look at it here: http://localhost:${args.port}${base}   (Ctrl+C ends it)`));
}

try {
  await build();
  if (args.serve) serve();
} catch (e) {
  console.error(e instanceof WikiError ? `\n${e.message}\n` : e);
  process.exitCode = 1;
}
