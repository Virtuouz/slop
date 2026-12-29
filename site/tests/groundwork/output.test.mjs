import assert from 'node:assert/strict';
import fs from 'node:fs';
import { test } from 'node:test';
import { checkOutput } from '../../scripts/check-output.mjs';
import { url } from '../../scripts/prepare.mjs';
import { decoded } from '../../scripts/pictures.mjs';

for (const base of ['/', '/slop/']) test('links resolve under ' + base, t => {
  const dist = fs.mkdtempSync('.private/base-');
  t.after(() => fs.rmSync(dist, { recursive: true }));
  fs.writeFileSync(dist + '/index.html', `<p id="stats"><a href="${base}#stats">Stats</a></p>`);
  assert.equal(checkOutput({ dist, base, secrets: [] }).pages, 1);
});
test('a deployed picture URL cannot stand in for a local asset', t => {
  const dist = fs.mkdtempSync('.private/hosted-');
  t.after(() => fs.rmSync(dist, { recursive: true }));
  fs.writeFileSync(dist + '/poster.png', 'fixture');
  for (const host of [url.origin, 'https://virtuouz.github.io', '//virtuouz.github.io']) {
    fs.writeFileSync(dist + '/index.html', `<img src="${host}/slop/poster.png">`);
    assert.throws(() => checkOutput({ dist, base: '/slop/', secrets: [] }), /index.html: use a local asset path/);
  }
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

// Never use the deployment host for a test document. Each case owns its
// requests, including any cancellation events delivered during teardown.
const artifact = new URL(url.pathname, 'https://artifact.invalid');
async function artifactPage(browser, width, javaScriptEnabled) {
  const page = await browser.newPage({
    javaScriptEnabled, viewport: { width, height: 900 }, offline: true, serviceWorkers: 'block',
  });
  const failures = [];
  page.on('pageerror', error => failures.push(error.message));
  page.on('requestfailed', request => failures.push(request.url() + ' ' + request.failure().errorText));
  await page.route('**/*', async route => {
    const request = new URL(route.request().url());
    if (request.origin !== artifact.origin || !request.pathname.startsWith(artifact.pathname)) return route.abort();
    const file = request.pathname.slice(artifact.pathname.length);
    const path = 'dist/' + file + (!file || file.endsWith('/') ? 'index.html' : '');
    if (file.includes('..') || !fs.existsSync(path)) return route.abort();
    await route.fulfill({ path, status: file === '404.html' ? 404 : 200 });
  });
  return { page, failures };
}

async function keyboard(page, label, directory) {
  const controls = await page.locator('a[href]:visible,button:visible').count();
  for (let i = 0; i < controls; i++) {
    await page.keyboard.press('Tab');
    const result = await page.evaluate(() => {
      const active = document.activeElement, style = getComputedStyle(active);
      const order = [...document.querySelectorAll('a[href],button')].filter(el => el.getClientRects().length);
      return {
        index: order.indexOf(active),
        focus: active.matches(':focus-visible') && parseFloat(style.outlineWidth) >= 2 &&
          [...active.getClientRects()].some(r => r.top < innerHeight && r.bottom > 0 && r.right > 0 && r.left < innerWidth),
      };
    });
    assert.deepEqual(result, { index: i, focus: true }, label + ' tab ' + i);
  }
  // Reloading here would start a second lazy image load just before leaving.
  for (let i = 1; i < controls; i++) await page.keyboard.press('Shift+Tab');
  assert.ok(await page.locator('.skip:focus').count(), label);
  if (label.startsWith('home-')) await page.screenshot({ path: directory + '/' + label + '-focus.png' });
  await page.keyboard.press('Enter');
  await page.waitForURL('**#content', { timeout: 3000 });
  assert.ok(await page.locator('main:focus').count(), label);
  if (await page.locator('main a[href]:visible,main button:visible').count()) {
    await page.keyboard.press('Tab');
    assert.ok(await page.locator('main :focus').count(), label);
  }
  console.log(label, controls, 'tab stops and skip link passed');
}

test('plain pages work by keyboard on desktop and phone with scripts on and off', async t => {
  const { launchBrowser } = await import('../../scripts/browser.mjs');
  const browser = await launchBrowser();
  if (!browser) return t.skip('Chromium unavailable, skipping browser specs');
  t.after(() => browser.close());
  const { expected, proof } = JSON.parse(fs.readFileSync('.private/routes.json'));
  if (!proof) return t.skip('Navigation owns the final page walkthroughs');
  const directory = '../build/review/shots/' + (url.pathname === '/' ? 'root' : 'slop');
  fs.mkdirSync(directory, { recursive: true });
  for (const width of [1440, 390]) for (const javaScriptEnabled of [false, true]) {
    const cases = ['home:home','boss:aveline','family:creeper','weapon:sword','search:search','404:404'];
    if (!javaScriptEnabled) cases.push('tier:creeper/iron','settings:slop_bosses',expected.find(r => r.key.startsWith('veil:')).key);
    for (const key of cases) {
      const { file } = expected.find(r => r.key === key);
      const label = key.replace(/[:/]/g, '-') + '-' + width + (javaScriptEnabled ? '-on' : '-off');
      const { page, failures } = await artifactPage(browser, width, javaScriptEnabled);
      const posters = [], documents = [];
      page.on('request', request => {
        if (request.isNavigationRequest()) documents.push(request.url());
        if (request.resourceType() === 'image') posters.push(request.url());
      });
      const response = await page.goto(new URL(file, artifact).href);
      assert.equal(response.status(), key === '404:404' ? 404 : 200);
      assert.ok(await page.locator('main h1').first().isVisible(), key);
      if (key.startsWith('weapon')) assert.ok(await page.locator('table').first().isVisible());
      if (key.startsWith('veil')) assert.match(await page.locator('main').innerText(), /surprise/i);
      assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), key);
      await page.screenshot({ path: directory + '/' + label + '.png' });
      for (const img of await page.locator('img').all()) {
        await img.scrollIntoViewIfNeeded();
        await decoded(img);
        assert.ok(await img.isVisible(), key);
      }
      if (!javaScriptEnabled && key === 'weapon:sword') {
        await page.locator('table').first().screenshot({ path: directory + '/' + label + '-table.png' });
      }
      if (!javaScriptEnabled && key === 'boss:aveline') {
        await page.locator('#model').locator('..').screenshot({ path: directory + '/' + label + '-models.png' });
      }
      await keyboard(page, label, directory);
      assert.deepEqual(documents, [response.url()], label + ' must stay on the original document');
      if (key === 'boss:aveline') {
        const poster = await page.locator('img').first().evaluate(img => img.currentSrc);
        assert.equal(new URL(poster).origin, artifact.origin);
        assert.equal(posters.filter(src => src === poster).length, 1, 'the keyboard walk must not restart the poster');
      }
      assert.deepEqual(failures, [], label);
      await page.close();
    }
  }
});

test('static main content survives removal of all executable and inert markup', t => {
  const { expected, proof } = JSON.parse(fs.readFileSync('.private/routes.json'));
  if (!proof) return t.skip('Navigation owns final markup');
  const examples = {
    'boss:aveline': [/health\s+600/, /First Cut/, /Loot/],
    'tier:creeper/iron': [/Cinder Husk/, /Cinder Spit/, /Loot/],
    'weapon:sword': [/<table\b/, /Combo/, /Heavy/],
    'settings:slop_bosses': [/weapon_drop_percent/, /bosses\.\*\.health/, /slop reload/],
  };
  for (const { key, file, fragment } of expected) {
    if (fragment) continue;
    const html = fs.readFileSync('dist/' + file, 'utf8');
    const staticHtml = html.replace(/<(script|template|style)\b[^>]*>[\s\S]*?<\/\1>/gi, '');
    const main = staticHtml.match(/<main\b[^>]*>([\s\S]*?)<\/main>/)?.[1] ?? '';
    assert.match(main, /<h1\b[^>]*>[^<]+/, key);
    if (key.startsWith('veil:')) {
      assert.match(main, /A surprise/, key);
      assert.match(main, /<noscript[\s\S]*requires JavaScript/, key);
    }
    for (const pattern of examples[key] ?? []) assert.match(main.replace(/<\/?(dt|dd|span)[^>]*>/g, ' '), pattern, key);
    delete examples[key];
  }
  assert.deepEqual(Object.keys(examples), []);
});
