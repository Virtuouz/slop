import fs from 'node:fs';
import path from 'node:path';
import { gunzipSync, gzipSync } from 'node:zlib';
import { Problems } from '../../wiki/lib/problems.mjs';
import { leaks } from '../../wiki/lib/spoilers.mjs';
import { privateDir, report, site, url } from './prepare.mjs';

export function checkOutput({ dist, base, secrets, expected = [], problems = new Problems() }) {
  const paths = new Set(), pages = new Map(), references = [], scripts = {}, pictures = { count: 0, bytes: 0, largest: 0 };
  const check = (file, content) => {
    for (const word of leaks(content, secrets)) problems.add(file, `gives away "${word}", use a veil`);
  };
  for (const name of fs.readdirSync(dist, { recursive: true, withFileTypes: true })) {
    if (name.isDirectory()) continue;
    const file = path.join(name.parentPath, name.name), rel = path.relative(dist, file).replaceAll('\\', '/');
    if (!name.isFile()) { problems.add(rel, 'remove the non-file output'); continue; }
    const normalized = rel.normalize('NFC').toLowerCase();
    if (paths.has(normalized)) problems.add(rel, 'duplicate path, rename the route');
    paths.add(normalized);
    check(rel, rel);
    if (/\.(png|webp|avif|jpe?g|gif|svg)$/i.test(rel)) {
      const { size } = fs.statSync(file);
      if (!size) problems.add(rel, 'replace the empty picture');
      pictures.count++;
      pictures.bytes += size;
      pictures.largest = Math.max(pictures.largest, size);
    }
    if (/(^|\/)(\.private|catalog\.json|issues\.json|secrets\.json|.*\.map)$/.test(rel)) problems.add(rel, 'remove private build data');
    if (!/\.(html|js|mjs|json|xml|svg|css|txt|webmanifest|pagefind|pf_index|pf_fragment)$/.test(rel)) continue;
    const bytes = fs.readFileSync(file);
    let text = bytes.toString('utf8');
    if (bytes[0] === 31 && bytes[1] === 139) {
      try { text = gunzipSync(bytes).toString('utf8'); }
      catch { problems.add(rel, 'repair the compressed search output'); }
    }
    check(rel, text);
    if (['bootstrap.js', 'islands.js'].includes(rel)) {
      const size = gzipSync(bytes).length;
      scripts[rel] = size;
      if (size > (rel === 'bootstrap.js' ? 3000 : 4000)) problems.add(rel, `${size} bytes gzip, reduce shell JS`);
    }
    if (rel.endsWith('.json')) {
      try { check(rel, JSON.stringify(JSON.parse(text))); }
      catch { problems.add(rel, 'repair malformed JSON'); }
    }
    if (rel.endsWith('.css')) for (const [, to] of text.matchAll(/url\(['"]?([^'")]+)['"]?\)/g)) references.push([rel, to, true]);
    if (!rel.endsWith('.html')) continue;
    const anchors = new Set();
    for (const [, id] of text.matchAll(/\sid=["']([^"']+)["']/g)) {
      if (anchors.has(id)) problems.add(rel, `duplicate anchor #${id}, rename one`);
      anchors.add(id);
    }
    pages.set(rel, anchors);
    for (const [tag] of text.matchAll(/<meta\b[^>]+>/gi)) {
      if (!/(?:og:image|twitter:image)/i.test(tag)) continue;
      const image = /content=["']([^"']+)/i.exec(tag);
      if (image) references.push([rel, image[1]]);
    }
    for (const [tag] of text.matchAll(/<link\b[^>]+>/gi)) {
      if (!/\brel=["'](?:stylesheet|icon|preload|modulepreload)["']/i.test(tag)) continue;
      const href = /\bhref=["']([^"']+)/i.exec(tag);
      if (href) references.push([rel, href[1], true]);
    }
    for (const [, attr, target] of text.matchAll(/\s(href|src|srcset|poster|action|data-client)=["']([^"']+)["']/g)) {
      const urls = attr === 'srcset' ? target.split(',').map(item => item.trim().split(/\s+/)[0]) : [target];
      for (const to of urls) references.push([rel, to, ['src', 'srcset', 'poster', 'data-client'].includes(attr)]);
    }
  }
  for (const { file, anchors } of expected) {
    if (!pages.has(file)) problems.add(file, 'render the registered route');
    else for (const id of anchors) if (!pages.get(file).has(id)) problems.add(file, `render the searchable anchor #${id}`);
  }
  for (const [from, to, asset] of references) {
    if (/^(data:|mailto:)/.test(to)) continue;
    let target, file, fragment;
    try {
      target = new URL(to, new URL(base + from, url.origin));
      // A path below the build base must travel with the artifact. Keep
      // external navigation and separately hosted media independent of it.
      if (asset && (target.host === url.host || target.host === 'virtuouz.github.io') &&
          /^(?:[a-z][a-z0-9+.-]*:|[/\\]{2})/i.test(to.trim())) {
        problems.add(from, `use a local asset path instead of ${to}`);
        continue;
      }
      if (target.protocol === 'https:' && target.origin !== url.origin) continue;
      file = decodeURIComponent(target.pathname.slice(base.length));
      fragment = decodeURIComponent(target.hash.slice(1));
    } catch { problems.add(from, `correct malformed URL ${to}`); continue; }
    if (target.origin !== url.origin || !target.pathname.startsWith(base)) {
      problems.add(from, `use the configured base ${base} for ${to}`);
      continue;
    }
    if (!file || file.endsWith('/')) file += 'index.html';
    if (!fs.existsSync(path.join(dist, file)) || !paths.has(file.normalize('NFC').toLowerCase())) problems.add(from, `missing ${to}, restore the target`);
    else if (fragment && pages.has(file) && !pages.get(file).has(fragment)) problems.add(from, `missing anchor in ${to}, correct the fragment`);
  }
  problems.stop();
  return { pages: pages.size, files: paths.size, scripts, pictures };
}

export async function validate() {
  const dist = path.join(site, 'dist');
  const read = name => JSON.parse(fs.readFileSync(path.join(privateDir, name), 'utf8'));
  const { expected } = read('routes.json');
  const result = checkOutput({ dist, base: url.pathname, secrets: read('secrets.json'), expected });
  console.log(JSON.stringify(result));
  return result;
}
if (process.argv[1] === import.meta.filename) validate().catch(report);
