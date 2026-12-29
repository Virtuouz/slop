import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { gzipSync } from 'node:zlib';
import { expect } from '@playwright/test';
import { launchBrowser } from '../scripts/browser.mjs';
import { decoded } from '../scripts/pictures.mjs';
import { storage } from '../src/contracts/preferences.ts';
import { pathFor, styleGuide, modelAnchor } from '../src/features/navigation/routes.ts';

function crawl({ dist, routes, projection, getSite, base, origin, problems, privateDir }) {
  const inventory = JSON.parse(fs.readFileSync(path.join(privateDir, 'inventory.json')));
  const complete = getSite().project('complete');
  const destinations = new Map(routes.map(r => [r.key, r]));
  const shares = new Map(projection.cards.map(c => [c.share, c.key]));
  for (const [address, key] of Object.entries(inventory)) {
    const visible = shares.get(complete.get(key)?.share);
    if (!destinations.has(visible)) problems.add(address, 'assign a projected destination for ' + key);
  }
  const pages = new Map();
  const links = [];
  const names = new Map();
  for (const r of routes) {
    const record = projection.get(r.key);
    const address = pathFor(r.key);
    if (names.has(address)) problems.add(record.source, 'resolve collision with ' + names.get(address));
    names.set(address, r.key);
    if (address.startsWith(styleGuide) || address.startsWith('proof/')) problems.add(record.source, 'reserve preview paths');
    if (r.fragment) continue;
    const html = fs.readFileSync(path.join(dist, r.file), 'utf8');
    const ids = new Set([...html.matchAll(/\sid="([^"]+)"/g)].map(m => m[1]));
    pages.set(r.file, ids);
    for (const [, target] of html.matchAll(/\shref="([^"]+)"/g)) {
      const url = new URL(target, origin + base + r.file);
      if (url.origin !== origin || !url.pathname.endsWith('/')) continue;
      if (!url.pathname.startsWith(base)) problems.add(record.source, 'outside base ' + target);
      links.push([record.source, url.pathname.slice(base.length) + url.hash]);
    }
    if (record.kind === 'boss' || record.kind === 'tier') {
      for (const m of record.detail.models.slice(1)) links.push([record.source, address + '#' + modelAnchor(m.id)]);
    }
    const issues = record.kind === 'progress' ? projection.issues.filter(i => i.status !== 'dropped')
      : record.kind === 'changelog' ? projection.issues.filter(i => i.state === 'done') : [];
    for (const issue of issues) links.push([record.source, address + '#i' + issue.number]);
  }
  for (const r of projection.records) {
    if (!destinations.has(r.key)) problems.add(r.source, 'missing route for ' + r.key);
    for (const l of r.links) if ('key' in l) {
      const target = pathFor(l.key);
      links.push([r.source, l.fragment ? target.split('#')[0] + '#' + l.fragment : target]);
    }
  }
  for (const doc of projection.search) if (doc.fragment) {
    links.push([projection.get(doc.key).source, pathFor(doc.key).split('#')[0] + '#' + doc.fragment]);
  }
  for (const prefix of ['/', '/slop/']) {
    const mounted = new Map([...pages].map(([file, ids]) => [prefix + file.replace(/index\.html$/, ''), ids]));
    for (const [source, rel] of links) {
      const url = new URL(rel, origin + prefix);
      const ids = mounted.get(url.pathname);
      if (!ids || (url.hash && !ids.has(decodeURIComponent(url.hash.slice(1))))) problems.add(source, 'repair ' + url.href);
    }
    for (const address of mounted.keys()) {
      if (address.endsWith('/') && address !== prefix) {
        const parent = new URL('../', origin + address).pathname;
        if (!mounted.has(parent)) problems.add(address, 'missing branch ' + parent);
      }
    }
  }
  const sizes = {};
  for (const [client, limit] of Object.entries({ bar: 2000, menu: 3000, recent: 2000 })) {
    const file = fs.readdirSync(path.join(dist, 'clients'), { recursive: true })
      .find(f => f === path.join('navigation', client + '.js') || path.basename(f).startsWith(client + '-'));
    const size = gzipSync(fs.readFileSync(path.join(dist, 'clients', file))).length;
    if (size > limit) problems.add(file, 'reduce ' + size + ' gzip bytes to ' + limit);
    sizes[client] = size;
  }
  return { inventory: Object.keys(inventory).length, records: names.size, pages: pages.size, links: links.length, sizes };
}

function localFile(url, { dist, origin, base }) {
  if (url.origin !== origin || !url.pathname.startsWith(base)) return;
  const file = path.join(dist, url.pathname.slice(base.length));
  return fs.statSync(file, { throwIfNoEntry: false })?.isFile() ? file : undefined;
}

export function requestFailure(request, input) {
  const error = request.failure().errorText;
  // Leaving a page can cancel a lazy picture before Chromium reads it.
  if (error === 'net::ERR_ABORTED' && request.resourceType() === 'image' &&
      localFile(new URL(request.url()), input)) return;
  return error + ' ' + request.url();
}

async function walk(browser, input, directory, width, javaScriptEnabled) {
  const { dist, origin, base, projection } = input;
  const phone = width === 390;
  const page = await browser.newPage({
    viewport: { width, height: 900 }, javaScriptEnabled, hasTouch: phone, reducedMotion: 'reduce',
  });
  page.setDefaultTimeout(5000);
  const failures = [], requests = [];
  page.on('pageerror', e => failures.push(e.message));
  page.on('requestfailed', request => {
    const failure = requestFailure(request, input);
    if (failure) failures.push(failure);
  });
  await page.route('**/*', async route => {
    const url = new URL(route.request().url());
    if (url.origin !== origin || !url.pathname.startsWith(base)) return route.abort();
    requests.push(url.pathname);
    const name = url.pathname.slice(base.length);
    if (url.pathname.endsWith('/')) url.pathname += 'index.html';
    const file = localFile(url, input);
    if (file) return route.fulfill({ path: file, status: name === '404.html' ? 404 : 200 });
    if (route.request().isNavigationRequest()) return route.fulfill({ path: path.join(dist, '404.html'), status: 404 });
    return route.abort();
  });
  const prefix = width + '-' + (javaScriptEnabled ? 'on' : 'off');
  const capture = async name => {
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), prefix + name);
    await page.screenshot({ path: path.join(directory, prefix + '-' + name + '.png') });
  };
  const go = async (key, hash = '') => {
    const response = await page.goto(origin + base + pathFor(key) + hash);
    assert.equal(response.status(), 200);
    assert.ok(await page.locator('main h1').first().isVisible(), key);
    if (javaScriptEnabled) await page.locator('.folio[data-ready]').waitFor();
  };
  const bar = page.locator('.folio');
  const outer = bar.locator('details.folio-sections > summary');
  const trigger = bar.locator('.folio-section summary:visible').first();
  const open = async () => {
    if (phone) await outer.tap();
    if (phone) await trigger.tap();
    else await trigger.click();
  };
  const panel = bar.locator('.folio-panel:visible');
  const boss = projection.get('boss:aveline');
  const previous = projection.get('tier:creeper/iron');
  const veil = projection.all('veil')[0];
  const missing = await page.goto(origin + base + 'bosses/aveline/');
  assert.equal(missing.status(), 404);
  assert.equal(await page.locator('main h1').innerText(), projection.get('404:404').title);
  await go(previous.key);
  await go(boss.key);
  await capture('clear');
  await page.keyboard.press('Tab');
  assert.ok(await page.locator('.skip:focus').count());
  await page.keyboard.press('Tab');
  await page.keyboard.press('Tab');
  if (phone) await page.keyboard.press('Enter');
  await page.keyboard.press('Tab');
  if (phone) await page.keyboard.press('Tab');
  assert.ok(await trigger.evaluate(el => el.matches(':focus-visible') && parseFloat(getComputedStyle(el).outlineWidth) >= 2), prefix);
  await capture('focus');
  const session = await page.context().newCDPSession(page);
  const { nodes } = await session.send('Accessibility.getFullAXTree');
  await session.detach();
  const disclosures = await bar.locator('.folio-section summary:visible').all();
  assert.equal(disclosures.length, 5);
  for (const control of disclosures) {
    const name = await control.getAttribute('aria-label');
    assert.ok(name && nodes.some(n => n.name?.value === name &&
      n.properties?.some(p => p.name === 'expanded' && p.value.value === false)), name);
  }
  if (!phone) assert.ok(!requests.some(r => /\/(menu|recent)[-.]/.test(r)));
  await page.keyboard.press('Enter');
  await panel.waitFor();
  if (javaScriptEnabled) await panel.locator('[data-recent] a').first().waitFor();
  await decoded(panel.locator('img'));
  await capture('open');
  for (const key of ['index:bestiary','index:gear','index:world','index:guide','index:development']) {
    assert.ok(await bar.locator('a[href="' + base + pathFor(key) + '"]:visible').count(), key);
  }
  if (javaScriptEnabled) {
    await page.keyboard.press('Tab');
    await page.keyboard.press('Escape');
    await panel.waitFor({ state: 'hidden' });
    assert.ok(await trigger.evaluate(el => el === document.activeElement));
    if (phone) await page.keyboard.press('Escape');
    await open();
    await page.mouse.click(5, 885);
    await panel.waitFor({ state: 'hidden' });
    assert.ok(await (phone ? outer : trigger).evaluate(el => el === document.activeElement));
  } else {
    await page.keyboard.press('Enter');
    if (phone) await outer.tap();
  }
  await page.mouse.move(10, 600);
  await page.mouse.wheel(0, 470);
  await expect.poll(() => page.evaluate(() => scrollY)).toBeGreaterThan(300);
  await expect.poll(() => bar.evaluate(el => el.clientHeight)).toBeLessThanOrEqual(64);
  await capture('scrolled');
  await go('guide:start');
  const attack = boss.detail.attacks[0];
  await go(boss.key, '#' + attack.id);
  const target = page.locator('#' + attack.id);
  const box = await target.boundingBox();
  assert.ok(box.y >= (await bar.boundingBox()).height && box.y < 700, prefix + ' anchor ' + box.y);
  await capture('deep');
  if (javaScriptEnabled) {
    const key = storage.recent;
    await page.evaluate(({ key, ids }) => {
      localStorage.setItem(key, JSON.stringify(ids));
      document.documentElement.dataset.level = 'complete';
    }, { key, ids: ['expired', previous.share, previous.share, veil.share] });
    await open();
    await panel.locator('[data-recent] a').first().waitFor();
    await page.evaluate(() => {
      document.documentElement.dataset.level = 'blind';
      document.dispatchEvent(new CustomEvent('slop:preferences', { detail: { level: 'blind', effects: true, fieldGuide: false } }));
    });
    assert.deepEqual(await page.evaluate(k => JSON.parse(localStorage.getItem(k)), key), [boss.share, previous.share]);
    assert.equal(await panel.locator('[data-recent] a').count(), 1);
    assert.equal(await panel.locator('[data-recent] a').getAttribute('href'), base + pathFor(previous.key));
    await go(veil.key);
    assert.ok(!await page.evaluate(k => localStorage.getItem(k), key).then(v => v.includes(veil.share)));
    await page.addInitScript(() => Object.defineProperty(window, 'localStorage', { get() { throw Error('blocked'); } }));
    await go('guide:start');
    await open();
    await panel.waitFor();
    await bar.locator('[data-menu-ready]').waitFor({ state: 'attached' });
    await page.keyboard.press('Escape');
    await panel.waitFor({ state: 'hidden' });
  }
  await go('weapon:sword');
  assert.ok(await page.locator('main table').first().isVisible());
  await page.keyboard.press('Tab');
  await page.keyboard.press('Enter');
  await page.locator('main:focus').waitFor();
  assert.deepEqual(failures, []);
  await page.close();
  return prefix + ' • 404, five sections, keyboard, skip, attack, scroll' +
    (javaScriptEnabled ? ', private storage, stale and hidden shares, Escape and outside click' : ', native disclosures');
}

export default async function navigation(input) {
  const directory = '../build/review/navigation/' + (input.base === '/' ? 'root' : 'slop');
  fs.mkdirSync(directory, { recursive: true });
  const result = crawl(input);
  const browser = await launchBrowser();
  const runs = [];
  try {
    if (!browser) runs.push('Chromium unavailable, skipping browser checks');
    else for (const width of [1440, 390]) for (const enabled of [true, false]) {
      try { runs.push(await walk(browser, input, directory, width, enabled)); }
      catch (error) {
        input.problems.add('navigation ' + width + ' JS ' + enabled, error.stack.split('\n').slice(0,5).join(' '));
      }
    }
  } finally { await browser?.close(); }
  fs.writeFileSync(path.join(directory, 'checks.json'), JSON.stringify({ ...result, runs }, null, 2));
  console.log('Navigation', result, runs);
}
