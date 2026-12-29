import { defineConfig } from 'astro/config';
import tailwind from '@tailwindcss/vite';
import path from 'node:path';
import { spawnSync } from 'node:child_process';

const site = process.cwd(), root = path.dirname(site);
const url = new URL(process.env.WIKI_URL || 'https://virtuouz.github.io/slop/');
url.pathname = url.pathname.replace(/\/*$/, '/');

export default defineConfig({
  output: 'static', site: url.origin, base: url.pathname, trailingSlash: 'always',
  publicDir: './.private/assets',
  vite: { plugins: [tailwind(), {
    name: 'slop-inputs',
    configureServer(server) {
      const sources = ['wiki', 'mods', 'core', 'testbed/src', 'gradle/libs.versions.toml', 'build/wiki-clips',
        'site/media', 'site/src/themes', 'site/src/features', 'site/src/scripts', 'site/src/contracts']
        .map(p => path.resolve(root, p));
      server.watcher.add(sources);
      let timer;
      server.watcher.on('all', (_, file) => {
        if (!sources.some(p => file === p || file.startsWith(p + path.sep))) return;
        clearTimeout(timer);
        timer = setTimeout(() => {
          const run = spawnSync(process.execPath, ['scripts/prepare.mjs'], { cwd: site, stdio: 'inherit' });
          if (run.status === 0) {
            server.moduleGraph.invalidateAll();
            server.ws.send({ type: 'full-reload' });
          }
          else server.config.logger.error('Fix the catalog errors above and save again.');
        }, 200);
      });
    },
  }] },
});
