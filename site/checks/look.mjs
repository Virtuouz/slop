import { expect } from '@playwright/test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { gzipSync } from 'node:zlib';
import { dev } from 'astro';
import { launchBrowser } from '../scripts/browser.mjs';

const folder = '../build/review/look';
function luminance(rgb) {
  const [r,g,b] = rgb.match(/\d+/g).map(Number).map(n => n / 255)
    .map(c => c <= .04045 ? c / 12.92 : ((c + .055) / 1.055) ** 2.4);
  return .2126*r + .7152*g + .0722*b;
}
function contrast(fg, bg, minimum = 4.5) {
  const a = luminance(fg), b = luminance(bg);
  const ratio = (Math.max(a,b)+.05)/(Math.min(a,b)+.05);
  assert.ok(ratio >= minimum, fg + ' on ' + bg + ' measured ' + ratio);
  return ratio.toFixed(2);
}

async function palette(page) {
  const colors = await page.evaluate(() => {
    const sample = document.createElement('div');
    document.body.append(sample);
    const values = {};
    for (const code of document.querySelectorAll('.swatches code')) {
      const key = code.textContent.slice(2);
      sample.style.color = 'var(--' + key + ')';
      values[key] = getComputedStyle(sample).color;
    }
    sample.remove();
    return values;
  });
  for (const [,key] of fs.readFileSync('src/features/look/tokens.css','utf8').matchAll(/--([\w-]+):/g))
    assert.ok(colors[key], 'Show --'+key+' in the guide');
  const pairs = {};
  for (const bg of ['canvas','surface','raised']) {
    for (const fg of ['copy','support','accent','link','link-hover','focus','border']) {
      pairs[fg+'/'+bg] = contrast(colors[fg],colors[bg],fg === 'border' ? 3 : 4.5);
    }
  }
  for (const [fg,bg] of [['disabled','disabled-base'],['error','error-base'],['focus','focus-base'],
    ['on-accent','accent'],['on-accent','link'],['on-accent','link-hover']]) {
    pairs[fg+'/'+bg] = contrast(colors[fg],colors[bg]);
  }
  const controls = await page.locator('.folio-button,.folio-card,.folio-tip div,.folio-table caption').evaluateAll(
    nodes => nodes.map(n => [getComputedStyle(n).color,getComputedStyle(n).backgroundColor]));
  for (const [fg,bg] of controls) contrast(fg,bg);
  return pairs;
}

async function inspect(browser, url, width, js, blocked) {
  const page = await browser.newPage({ viewport:{width,height:900}, javaScriptEnabled:js,
    reducedMotion:js ? 'reduce' : 'no-preference', hasTouch:width === 390 });
  page.setDefaultTimeout(8000);
  const name = [width,js?'js':'static',blocked?'fallback':'fonts'].join('-');
  const shot = async (part, locator) => {
    const file = {path:folder+'/'+name+'-'+part+'.png'};
    if (locator) await page.locator(locator).screenshot(file);
    else await page.screenshot(file);
  };
  try {
    if (blocked) await page.route('**/*.woff2*', r => r.abort());
    const response = await page.goto(url, { timeout:60000 });
    assert.equal(response.status(),200);
    await page.locator('[data-look-guide]').waitFor();
    await page.evaluate(() => document.fonts.ready);
    const loaded = await page.evaluate(() => [...document.fonts].some(f => f.family.includes('Alegreya') && f.status === 'loaded'));
    assert.equal(loaded,!blocked,name);
    const card = page.locator('.folio-card').first();
    const tip = page.locator('.folio-tip');
    const trigger = tip.locator('summary');
    const open = async value => assert.equal(await tip.evaluate(t => t.open),value,name);
    const table = page.locator('.folio-table').first();
    assert.equal(await page.locator('[data-sample]').count(),5);
    assert.equal(await page.locator('.folio-button:disabled').count(),2);
    assert.equal(await page.locator('[data-veiled] img').count(),0);
    assert.equal(await page.locator('.folio-card').count(),2);
    assert.equal(await table.locator('th[scope=col]').count(),4);
    assert.ok(await table.locator('th[scope=row]').count() > 10);
    assert.equal(await page.locator('.folio-table td[colspan]').count(),1);
    const session = await page.context().newCDPSession(page);
    const { nodes } = await session.send('Accessibility.getFullAXTree');
    // The shell also contains disclosures, including ones hidden at this viewport.
    const guide = page.locator('[data-look-guide]');
    for (const [selector,role] of [['.folio-button','button'],['.folio-card','link'],['summary','DisclosureTriangle'],['caption','table']]) {
      for (const control of await guide.locator(selector).all()) {
        const label = await control.getAttribute('aria-label') || (await control.textContent()).trim();
        const expected = await control.evaluate(c => c.matches('a')) ? 'link' : role;
        assert.ok(label && nodes.some(n => n.role.value === expected && n.name?.value === label),expected+' '+label);
      }
    }
    await session.detach();
    const pairs = await palette(page);
    await shot('sheet');
    await shot('states','.actions');
    await card.focus();
    await page.keyboard.press('Tab');
    assert.ok(await trigger.evaluate(t => t === document.activeElement));
    if (!js) await page.keyboard.press('Enter');
    await open(true);
    if (js) await tip.locator('div').hover();
    await page.keyboard.press('Shift+Tab');
    assert.ok(await card.evaluate(a => a.matches(':focus-visible')));
    await open(true);
    await shot('focus','[data-cards]');
    await page.keyboard.press('Tab');
    if (js) {
      await tip.locator('div').hover();
      await open(true);
      await page.keyboard.press('Escape');
    } else await page.keyboard.press('Enter');
    await open(false);
    if (width === 390) {
      await trigger.tap();
      await open(true);
      if (js) await page.locator('.plate h1').tap();
      else await trigger.tap();
      await open(false);
    }
    assert.ok(await table.locator('th').evaluateAll(heads => heads.every(h => {
      const text = document.createRange();
      text.selectNodeContents(h);
      return text.getClientRects().length === 1;
    })), name+' split table labels');
    await table.focus();
    await table.evaluate(t => t.scrollIntoView());
    await shot('table');
    if (width === 390) {
      await page.keyboard.press('ArrowRight');
      await expect.poll(() => table.evaluate(t => t.scrollLeft)).toBeGreaterThan(0);
    }
    const measurements = [];
    for (const w of [width,320,160]) {
      await page.setViewportSize({width:w,height:900});
      const actual = await page.evaluate(() => document.documentElement.scrollWidth);
      assert.ok(actual <= w, name+' overflow '+actual+' at '+w);
      measurements.push(actual);
    }
    await page.setViewportSize({width:320,height:900});
    await page.evaluate(() => { document.body.style.zoom = '200%'; });
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= 320),name+' zoom');
    return { name, measurements, pairs };
  } finally { await page.close(); }
}

// Local preview route until 00 exposes preview registration in Feature.
export function preview() {
  return dev({
    devToolbar: { enabled:false },
    server: { host:'127.0.0.1', port:0, open:false },
    integrations: [{
      name: 'look-preview',
      hooks: { 'astro:config:setup': ({injectRoute}) => injectRoute({
        pattern: '/_preview/look', entrypoint: './src/features/look/StyleGuide.astro',
      }) },
    }],
  });
}

export default async function check({dist,base,projection}) {
  for (const file of fs.globSync('**/*.html',{cwd:dist})) {
    assert.doesNotMatch(fs.readFileSync(path.join(dist,file),'utf8'),/data-look-guide|_preview\/look/);
  }
  assert.doesNotMatch(JSON.stringify(projection.search),/data-look-guide|_preview\/look/);
  const bytes = gzipSync(fs.readFileSync(path.join(dist,'clients/look/tooltip.js'))).length;
  assert.ok(bytes <= 2000);
  const browser = await launchBrowser();
  if (!browser) return console.log('Look browser checks skipped, no Chromium');
  fs.mkdirSync(folder,{recursive:true});
  let server;
  try {
    server = await preview();
    const url = 'http://127.0.0.1:'+server.address.port+base+'_preview/look/';
    const results = [];
    for (const width of [1440,390]) for (const js of [true,false]) for (const blocked of [false,true]) {
      results.push(await inspect(browser,url,width,js,blocked));
    }
    fs.writeFileSync(folder+'/results.json',JSON.stringify({bytes,results},null,2));
  } catch (error) {
    throw Error(error.stack);
  } finally {
    await server?.stop();
    await browser.close();
  }
}
