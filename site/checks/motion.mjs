import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { gzipSync } from 'node:zlib';
import sharp from 'sharp';
import { launchBrowser } from '../scripts/browser.mjs';

function budgets(dist, html) {
  const counted = new Set();
  function bytes(file) {
    if (counted.has(file)) return 0;
    counted.add(file);
    const code = fs.readFileSync(file, 'utf8');
    let size = gzipSync(code).length;
    for (const [, url] of code.matchAll(/(?:from|import)\s*"([.][^"]+\.js)"/g))
      size += bytes(path.resolve(path.dirname(file), url));
    return size;
  }
  const client = name => path.resolve(dist, 'clients/motion', name + '.js');
  const effects = bytes(client('effects'));
  const ambient = bytes(client('ambient'));
  const [, chunk] = fs.readFileSync(client('ambient'), 'utf8').match(/import\("([^"]+\.js)"\)/);
  const cinematic = bytes(path.resolve(path.dirname(client('ambient')), chunk));
  const hook = [...html.matchAll(/<script data-portrait-hook[^>]*>([\s\S]*?)<\/script>/g)]
    .find(([, code]) => code.includes('slop.portrait'));
  assert.ok(hook, 'missing portrait hook');
  const transition = gzipSync(hook[1]).length;
  const sizes = { effects, ambient, cinematic, transition, total: effects + ambient + cinematic + transition };
  console.log('Motion gzip bytes', sizes);
  for (const [name, max] of Object.entries({ effects: 2000, ambient: 4000, cinematic: 36000, transition: 2000, total: 44000 }))
    assert.ok(sizes[name] <= max, name + ' exceeds ' + max);
  return sizes;
}

// Serve two in-memory fixtures through the built layout. Nothing is added to dist.
function fixture(html, boss, poster, destination, hero) {
  const title = boss.title.replaceAll('&', '&amp;').replaceAll('<', '&lt;');
  const image = `<img decoding="sync" data-art data-${hero ? 'hero' : 'portrait'}="${boss.share}" src="${poster}" alt="${title}">`;
  const scene = `<div data-scene data-intro>${image}
    <div data-beat></div><div data-beat></div>
    <video muted hidden data-ambient></video>
    <div data-client="${new URL('clients/motion/ambient.js', destination.base)}" data-when="view"
      data-instance="${boss.share}" data-record="${boss.key}">
      <canvas class="atmosphere" data-particles="embers" aria-hidden="true"></canvas>
    </div></div>`;
  const content = hero ? scene : `<a href="${destination.url}">${image}</a>`;
  return html.replace('<head>', '<head><link rel="expect" href="#stats" blocking="render">').replace(/<main\b[^>]*>[\s\S]*?<\/main>/, `<main id="content">
    <h1>${title}</h1>${content}<a href="#stats">${boss.anchors.find(a => a === 'stats')}</a>
    <table id="stats"><tbody>${boss.detail.stats.map(s => `<tr><th>${s.id}</th><td>${s.value}</td></tr>`).join('')}</tbody></table>
    </main>`).replace('</head>', `<style>
      header nav,footer {display:none}
      body>header,body>main {width:min(90%,1040px);padding:8px 0;margin:auto}
      main {min-height:220vh}
      h1 {margin:10px 0 20px;font-size:clamp(1.6rem,4vw,2.6rem)}
      main>a {display:block;width:fit-content}
      main>a:has(img), [data-scene] {background:radial-gradient(ellipse at 50% 75%,#643626,#251819 48%,#0c0b0d 85%);border:1px solid #957753}
      img[data-art] {height:100%;width:100%;object-fit:contain;padding:22px}
      main>a:has(img) {width:min(72vw,300px);height:410px}
      [data-scene] {height:440px}
      [data-scene] [data-client] {position:absolute;inset:0;pointer-events:none}
      [data-beat] {position:absolute;inset:12px;border-block:1px solid #dcad68}
      [data-beat]+[data-beat] {inset:18px;border-color:#987246}
      #stats {margin-top:12px}
    </style></head>`);
}

async function strip(directory, name, width, frames) {
  const height = 820;
  await sharp({ create: { width: width * frames.length, height, channels: 3, background: '#111316' } })
    .composite(frames.map((input, i) => ({ input, top: 0, left: i * width })))
    .png().toFile(path.join(directory, name + '-' + width + '.png'));
}

export default async function check({ dist, origin, base, projection, routes }) {
  const boss = projection.get('boss:aveline');
  const file = key => routes.find(r => r.key === key).file;
  const html = key => fs.readFileSync(path.join(dist, file(key)), 'utf8');
  const home = html('home:home'), target = html(boss.key);
  for (const page of [home, target]) {
    const head = page.split(/<script|<\/head>/, 1)[0];
    assert.match(head, /<style[^>]*>\s*@view-transition\s*\{\s*navigation:\s*auto\s*;?\s*\}/,
      'opt into transitions before the first script');
  }
  assert.match(target, /class="effects-switch"/);
  const sizes = budgets(dist, target);
  const browser = await launchBrowser();
  if (!browser) return console.log('Motion browser checks skipped, Chromium unavailable');
  const directory = '../build/review/motion';
  fs.mkdirSync(directory, { recursive: true });
  const destination = { base: origin + base, url: origin + base + file(boss.key) };
  const poster = 'data:image/png;base64,' + fs.readFileSync(path.join(dist, boss.detail.models[0].poster)).toString('base64');
  const trace = { sizes, runs: [] };
  try {
    for (const width of [1440, 390]) {
      async function visit(mode, listing = false) {
        const page = await browser.newPage({ viewport: { width, height: 820 }, javaScriptEnabled: mode !== 'off',
          reducedMotion: mode === 'reduced' ? 'reduce' : 'no-preference' });
        const run = { width, mode, errors: [], downloads: [] };
        trace.runs.push(run);
        page.on('pageerror', e => run.errors.push(e.message));
        page.setDefaultTimeout(8000);
        await page.addInitScript(mode => {
          if (mode === 'unsupported') delete window.onpageswap;
          addEventListener('pagereveal', event => {
            window.reveal = { transition: !!event.viewTransition, ready: document.readyState,
              loaded: document.querySelector('[data-hero]')?.complete };
          });
          if (mode === 'denied') {
            for (const storage of ['sessionStorage', 'localStorage'])
              Object.defineProperty(window, storage, { get() { throw new DOMException('Denied'); } });
          }
          if (mode === 'guide') localStorage.setItem('slop.preferences.v1',
            JSON.stringify({ level: 'blind', effects: true, fieldGuide: true }));
          if (mode === 'saver') Object.defineProperty(navigator, 'connection', { value: { saveData: true } });
          window.draws = 0;
          window.pauses = 0;
          window.plays = 0;
          const pause = HTMLVideoElement.prototype.pause;
          HTMLVideoElement.prototype.pause = function() {
            window.pauses++;
            pause.call(this);
          };
          const play = HTMLVideoElement.prototype.play;
          HTMLVideoElement.prototype.play = function() {
            window.plays++;
            return play.call(this);
          };
          window.particles = 0;
          const fill = CanvasRenderingContext2D.prototype.fillRect;
          CanvasRenderingContext2D.prototype.fillRect = function(...args) {
            if (this.canvas.matches('.atmosphere')) window.particles++;
            return fill.apply(this, args);
          };
          Object.defineProperty(navigator, 'hardwareConcurrency', { value: 8 });
          const clear = CanvasRenderingContext2D.prototype.clearRect;
          CanvasRenderingContext2D.prototype.clearRect = function(...args) {
            if (this.canvas.matches('.atmosphere')) { window.draws++; window.particles = 0; }
            return clear.apply(this, args);
          };
        }, mode);
        await page.route('**/*', route => {
          const url = new URL(route.request().url());
          assert.ok(url.href.startsWith(destination.base));
          if (url.href === destination.base || url.href === destination.url) {
            const hero = url.href === destination.url;
            return route.fulfill({ contentType: 'text/html',
              body: fixture(hero ? target : home, boss, poster, destination, hero) });
          }
          if (url.pathname.endsWith('.js')) run.downloads.push(url.pathname);
          if (url.pathname.includes('/gsap') && mode === 'failure') return route.abort();
          return route.fulfill({ path: path.join(dist, url.pathname.slice(base.length)) });
        });
        await page.goto(listing ? destination.base : destination.url);
        const shot = () => page.screenshot();
        const close = async () => {
          await page.close();
          assert.deepEqual(run.errors, []);
        };
        return { page, run, shot, close };
      }
      {
        const { page, shot, run, close } = await visit('density');
        await page.waitForFunction(() => window.draws >= 2);
        const density = () => page.evaluate(() => window.particles);
        run.initial = await density();
        const frames = [await shot()];
        await page.evaluate(() => {
          const raf = window.requestAnimationFrame;
          let delay = 0;
          window.requestAnimationFrame = callback => raf(now => callback(now + (delay += 60)));
        });
        await page.waitForFunction(() => window.particles === 6);
        run.still = await density();
        assert.ok(run.initial > run.still);
        frames.push(await shot());
        await strip(directory, 'density', width, frames);
        await close();
      }
      for (const mode of ['off', 'reduced', 'guide', 'saver', 'failure']) {
        const { page, run, shot, close } = await visit(mode);
        if (mode !== 'off') await page.waitForFunction(() => window.draws || document.documentElement.dataset.effects === 'off');
        assert.ok(await page.locator('h1').isVisible());
        assert.ok(await page.locator('[data-art]').isVisible());
        const gsap = run.downloads.filter(url => url.includes('/gsap'));
        assert.equal(gsap.length, mode === 'failure' ? 1 : 0);
        if (mode === 'reduced' || mode === 'guide') {
          assert.equal(await page.locator('html').getAttribute('data-effects'), 'off');
          assert.equal(await page.evaluate(() => window.draws), 0);
        }
        assert.equal(await page.locator('[data-beat][style*="--light"]').count(), 0);
        if (mode === 'off' || mode === 'reduced') await strip(directory, mode, width, [await shot()]);
        await page.locator('main a').focus();
        await page.keyboard.press('Enter');
        await page.waitForURL('**#stats');
        await close();
      }
      for (const mode of ['unsupported', 'mismatch', 'veiled', 'duplicate']) {
        const { page, run, close } = await visit(mode, true);
        if (mode === 'unsupported') assert.equal(await page.evaluate(() => 'onpageswap' in window), false);
        await page.evaluate(mode => {
          const image = document.querySelector('[data-portrait]');
          if (mode === 'mismatch') image.dataset.portrait += '-other';
          if (mode === 'veiled') image.parentElement.dataset.veil = '';
          if (mode === 'duplicate') image.after(image.cloneNode());
        }, mode);
        await page.locator('main a').first().click();
        await page.waitForURL(destination.url);
        await page.waitForFunction(() => window.draws > 0);
        assert.equal(await page.locator('[data-carried]').count(), 0);
        assert.ok(await page.locator('main a').isVisible());
        run.arrived = true;
        await close();
      }
      {
        const { page, shot, run, close } = await visit('portrait', true);
        await page.locator('main a').first().focus();
        const frames = [await shot()];
        await page.keyboard.press('Enter');
        await page.waitForURL(destination.url);
        await page.waitForFunction(() => window.draws > 0 && (!('onpagereveal' in window) || window.reveal));
        run.transition = await page.evaluate(() => ({
          reveal: window.reveal,
          supported: 'onpageswap' in window,
          carried: document.querySelector('[data-hero]').hasAttribute('data-carried'),
        }));
        if (run.transition.supported) {
          assert.ok(run.transition.reveal?.transition, 'no view transition at pagereveal');
          assert.ok(run.transition.carried, 'portrait was not paired');
        }
        await page.evaluate(() => {
          for (const animation of document.getAnimations()) {
            if (animation.animationName?.includes('group-anim-portrait')) animation.currentTime = 180;
          }
        });
        frames.push(await shot());
        await page.waitForFunction(() => window.draws > 1 && !document.querySelector('[data-hero]').style.viewTransitionName);
        frames.push(await shot());
        await strip(directory, 'portrait', width, frames);
        await page.goBack();
        assert.ok(await page.locator('[data-portrait]').isVisible());
        await close();
      }
      {
        const { page, run, shot, close } = await visit('denied');
        const title = page.locator('h1'), control = page.getByRole('switch');
        const before = await title.boundingBox();
        await page.waitForFunction(() => document.querySelector('[data-beat]').style.getPropertyValue('--light'));
        const frames = [await shot()];
        await page.keyboard.press('Escape');
        assert.equal(await page.locator('[data-beat][style*="--light"]').count(), 0);
        assert.deepEqual(await title.boundingBox(), before);
        await control.focus();
        frames.push(await shot());
        await page.keyboard.press('Space');
        assert.equal(await control.getAttribute('aria-checked'), 'false');
        frames.push(await shot());
        await strip(directory, 'cancel', width, frames);
        await page.emulateMedia({ reducedMotion: 'reduce' });
        await page.waitForFunction(() => document.querySelector('.effects-switch').disabled);
        await page.emulateMedia({ reducedMotion: 'no-preference' });
        await page.waitForFunction(() => !document.querySelector('.effects-switch').disabled);
        assert.equal(await control.getAttribute('aria-checked'), 'false');
        await control.focus();
        await page.keyboard.press('Space');
        await page.emulateMedia({ reducedMotion: 'reduce' });
        await page.waitForFunction(() => document.documentElement.dataset.effects === 'off');
        await page.emulateMedia({ reducedMotion: 'no-preference' });
        await page.waitForFunction(() => document.documentElement.dataset.effects === 'on');
        const draws = () => page.evaluate(() => window.draws);
        async function idle(label) {
          await page.waitForFunction(() => !document.querySelector('canvas.atmosphere').width);
          const start = await draws();
          await page.evaluate(() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(() => resolve()))));
          run[label] = [start, await draws()];
          assert.equal(run[label][0], run[label][1]);
        }
        const pauses = await page.evaluate(() => window.pauses);
        await page.evaluate(() => scrollTo(0, document.body.scrollHeight));
        await idle('offscreen');
        assert.ok(await page.evaluate(() => window.pauses) > pauses);
        await page.evaluate(() => scrollTo(0, 0));
        await page.waitForFunction(() => document.querySelector('canvas.atmosphere').width);
        await page.evaluate(() => document.querySelector('video').pause());
        await page.evaluate(() => {
          Object.defineProperty(document, 'hidden', { configurable: true, value: true });
          document.dispatchEvent(new Event('visibilitychange'));
        });
        await idle('hidden');
        await page.evaluate(() => {
          delete document.hidden;
          document.dispatchEvent(new Event('visibilitychange'));
          dispatchEvent(new PageTransitionEvent('pagehide', { persisted: true }));
        });
        await idle('disposed');
        assert.equal(await page.evaluate(() => window.plays), 0);
        await page.evaluate(() => dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true })));
        await page.waitForFunction(() => document.querySelector('canvas.atmosphere').width);
        assert.equal(await page.locator('[data-beat][style*="--light"]').count(), 0);
        await close();
      }
    }
  } finally {
    fs.writeFileSync(directory + '/trace.json', JSON.stringify(trace, null, 2));
    await browser.close();
  }
}
