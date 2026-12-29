import assert from 'node:assert/strict';
import fs from 'node:fs';
import { test } from 'node:test';
import { checkOutput } from '../../scripts/check-output.mjs';
import { url } from '../../scripts/prepare.mjs';

for (const base of ['/', '/slop/']) test('links resolve under ' + base, t => {
  const dist = fs.mkdtempSync('.private/base-');
  t.after(() => fs.rmSync(dist, { recursive: true }));
  fs.writeFileSync(dist + '/index.html', `<p id="stats"><a href="${base}#stats">Stats</a></p>`);
  assert.equal(checkOutput({ dist, base, secrets: [] }).pages, 1);
});
test('every projection route and searchable fragment exists after rendering', () => {
  const { expected } = JSON.parse(fs.readFileSync('.private/routes.json'));
  const secrets = JSON.parse(fs.readFileSync('.private/secrets.json'));
  const result = checkOutput({ dist: 'dist', base: url.pathname, secrets, expected });
  assert.ok(result.pages >= expected.filter(r => !r.fragment).length);
  assert.ok(result.scripts['bootstrap.js'] <= 3000);
  assert.ok(result.scripts['islands.js'] <= 4000);
  for (const { file } of expected) assert.doesNotMatch(fs.readFileSync('dist/' + file, 'utf8'), /GITHUB_TOKEN|\.private\/|wiki\/texts\//);
});

test('plain documentation works with JavaScript off on phone and desktop', async t => {
  const { chromium } = await import('@playwright/test');
  const { expected, proof } = JSON.parse(fs.readFileSync('.private/routes.json'));
  if (!proof) return t.skip('Navigation owns the final page walkthroughs');
  const browser = await chromium.launch();
  t.after(() => browser.close());
  const cases = ['boss:aveline','tier:creeper/iron','weapon:sword','settings:slop_bosses',
    expected.find(r => r.key.startsWith('veil:')).key];
  fs.mkdirSync('../build/review', { recursive: true });
  for (const width of [1440, 375]) {
    const page = await browser.newPage({ javaScriptEnabled: false, viewport: { width, height: 900 } });
    // Serve the exact artifact without an external server or remote requests.
    await page.route('**/*', async route => {
      const request = new URL(route.request().url());
      if (request.origin !== url.origin || !request.pathname.startsWith(url.pathname)) return route.abort();
      const file = request.pathname.slice(url.pathname.length);
      const path = 'dist/' + file + (!file || file.endsWith('/') ? 'index.html' : '');
      if (file.includes('..') || !fs.existsSync(path)) return route.abort();
      await route.fulfill({ path });
    });
    for (const key of cases) {
      const { file } = expected.find(r => r.key === key);
      await page.goto(new URL(file, url).href);
      assert.ok(await page.locator('main h1').first().isVisible(), key);
      if (key.startsWith('weapon')) assert.ok(await page.locator('table').first().isVisible());
      if (key.startsWith('veil')) assert.match(await page.locator('main').innerText(), /surprise/i);
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), key);
      await page.screenshot({ path: '../build/review/' + key.replace(/[:/]/g, '-') + '-' + width + '.png' });
    }
    await page.close();
  }
});
