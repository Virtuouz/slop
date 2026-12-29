import assert from 'node:assert/strict';
import fs from 'node:fs';
import { getViteConfig } from 'astro/config';
import { experimental_AstroContainer as Container } from 'astro/container';
import { createServer } from 'vite';
import { launchBrowser } from '../scripts/browser.mjs';

const root = 'src/features/marks/';
const read = file => fs.readFileSync(root + file, 'utf8');
const names = 'bestiary armory world guide development home search menu close previous next expand scroll recent spoiler-veil effects field-guide play pause speed model player-scale light fullscreen capture reset'.split(' ');

// Render privately without claiming a public route or an encounter preview.
async function render() {
  const config = await getViteConfig({
    configFile: false, server: { middlewareMode: true, ws: false, hmr: false, watch: null },
    optimizeDeps: { noDiscovery: true },
  }, { configFile: false })({ mode: 'test', command: 'serve' });
  const server = await createServer(config);
  try {
    const { Specimens: Sheet } = await server.ssrLoadModule('/' + root + 'entry.ts');
    const container = await Container.create();
    return await container.renderToString(Sheet);
  } finally {
    await server.close();
  }
}

export default async function marks({ projection, problems }) {
  for (const file of ['wordmark.svg', 'compact.svg', ...names.map(n => 'icons/' + n + '.svg')]) {
    if (!fs.existsSync(root + file)) {
      problems.add(root + file, 'Supply the missing mark');
      continue;
    }
    const source = read(file);
    if (!source.includes('currentColor') || !source.includes('<path d=') ||
        /<(?!\/?(?:svg|path|g)\b)|\b(?:id|href|style|on\w+)\s*=|url\s*\(/i.test(source))
      problems.add(root + file, 'Use only local, ID-free currentColor paths and groups');
    if (!file.startsWith('icons/'))
      assert.deepEqual([...source.matchAll(/data-stroke="(.)"/g)].map(m => m[1]), [...'SLOP']);
  }
  const html = await render();
  assert.doesNotMatch(html, /<script|\sid=|<svg[^>]+href=/i);
  for (const name of names)
    assert.equal(html.split('data-icon="base/' + name + '"').length - 1, name === 'search' ? 4 : 3, name);

  const browser = await launchBrowser();
  if (!browser) return;
  try {
    const dir = '../build/review/marks';
    fs.mkdirSync(dir, { recursive: true });
    const art = '../build/aveline-splash.webp';
    const background = fs.existsSync(art)
      ? 'linear-gradient(#08090b88,#08090b88),url(/art.webp)'
      : 'linear-gradient(#545454,#545454)';
    for (const width of [1440, 390]) {
      for (const javaScriptEnabled of [true, false]) {
        const page = await browser.newPage({
          viewport: { width, height: 900 }, javaScriptEnabled,
          reducedMotion: javaScriptEnabled ? 'reduce' : 'no-preference',
        });
        const stem = dir + '/' + width + (javaScriptEnabled ? '-reduced' : '-off');
        const body = '<!doctype html><style>body{margin:0}' + read('marks.css') +
          '.marks-title{background-image:' + background + ';background-position:center bottom}</style>' + html;
        await page.route('**/*', route => route.request().url().endsWith('/art.webp')
          ? route.fulfill({ path: art, contentType: 'image/webp' })
          : route.fulfill({ body, contentType: 'text/html' }));
        await page.goto('https://marks.invalid/');
        if (javaScriptEnabled) {
          const shifts = await page.evaluate(async () => {
            const entries = [];
            const observer = new PerformanceObserver(list => entries.push(...list.getEntries()));
            observer.observe({ type: 'layout-shift', buffered: true });
            await new Promise(done => requestAnimationFrame(() => requestAnimationFrame(done)));
            return entries.concat(observer.takeRecords()).map(e => ({
              value: e.value, nodes: e.sources.map(s => s.node?.outerHTML?.slice(0, 90)),
            }));
          });
          assert.deepEqual(shifts, [], stem + JSON.stringify(shifts));
        }
        const links = page.getByRole('link');
        assert.equal(await links.count(), 2);
        for (const [i, key] of ['home:home', 'search:search'].entries()) {
          const name = projection.get(key).title;
          assert.equal(await page.getByRole('link', { name, exact: true }).count(), 1);
          await page.keyboard.press('Tab');
          assert.ok(await links.nth(i).evaluate(a => a.matches(':focus-visible') && a.clientHeight >= 44));
          if (!i) await page.screenshot({ path: stem + '.png', fullPage: true });
        }
        assert.equal(await page.getByRole('img').count(), names.length * 3 + 4);
        assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth &&
          [...document.querySelectorAll('svg')].every(svg => svg.getBBox().width > 0 &&
            svg.width.baseVal.value > 0 && svg.height.baseVal.value > 0) &&
          document.getAnimations().length === 0));
        if (javaScriptEnabled) {
          await page.addStyleTag({ content: '.marks-title{background:none}' });
          await page.locator('.marks-title').screenshot({ path: dir + '/' + width + '-ink.png' });
        }
        await page.close();
      }
    }
  } finally {
    await browser.close();
  }
}
