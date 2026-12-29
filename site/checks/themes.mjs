import assert from 'node:assert/strict';
import fs from 'node:fs';
import { launchBrowser } from '../scripts/browser.mjs';
import { project } from '../src/data/project.ts';
import { media } from '../src/contracts/fixtures.ts';
import { resolve } from '../src/features/themes/resolve.ts';
import { themeCSS } from '../src/features/themes/emit.ts';

// JSON.parse keeps only the last value. Scan the already parsed input for repeated keys.
function duplicateKeys(text) {
  const stack = [], duplicates = [];
  for (const [token] of text.matchAll(/"(?:[^"\\]|\\.)*"\s*:?|[{}]/g)) {
    if (token === '{') stack.push(new Set());
    else if (token === '}') stack.pop();
    else if (token.endsWith(':')) {
      const key = JSON.parse(token.slice(0, -1)), seen = stack.at(-1);
      if (seen.has(key)) duplicates.push(key);
      seen.add(key);
    }
  }
  return duplicates;
}

// Preparation gets a JSON reader. Only the verification hook can enumerate extra files.
export default async function check({ getSite, projection, problems, routes, base }) {
  const files = new Map();
  for (const name of fs.globSync('**/*.json', { cwd: 'src/themes' }).sort()) {
    const file = 'src/themes/' + name;
    const text = fs.readFileSync(file, 'utf8');
    try {
      files.set(name, JSON.parse(text));
      for (const key of duplicateKeys(text)) problems.add(file, 'remove duplicate assignment to ' + key);
    } catch (error) {
      problems.add(file, 'fix JSON: ' + error.message);
    }
  }
  const complete = getSite().project('complete');
  const actual = { ...complete, themes: {} };
  resolve(actual, files, problems, process.env.SLOP_RELEASE === '1');
  assert.deepEqual(actual.themes, complete.themes);

  const story = projection.get('boss:aveline');
  const family = projection.get('family:creeper');
  const tiers = family.detail.tiers.map(key => projection.get(key));
  const hidden = getSite().project('complete').all('boss').find(r => r.visibility === 'complete');
  assert(hidden && !projection.themes[hidden.key]);
  const [ordinary, netherite, star] = ['leather', 'netherite', 'nether_star']
    .map(id => tiers.find(r => r.detail.tier === id));
  const phase = story.detail.phases[1].id;
  const defaults = ['global', 'template/story', 'template/family'].map(name =>
    [name + '.json', JSON.parse(fs.readFileSync('src/themes/' + name + '.json'))]);
  const fixtures = {
    'boss/aveline.json': { id: story.key, media: ['hero'],
      colors: { background: '#160D0B', surface: '#241514', accent: '#A63329', heading: '#FFDCA0' },
      atmosphere: { particles: 'embers' }, ornamentation: { crest: 'broken-circlet' },
      phases: { [phase]: { colors: { selected: '#662522', glow: '#FF9669' } } } },
    'family/creeper.json': { id: family.key,
      colors: { background: '#070E15', surface: '#101D28', heading: '#B1E3EC',
        glow: '#73CDE0', accent: '#306781', selected: '#1C4056' },
      atmosphere: { particles: 'stars' } },
    'boss/creeper-netherite.json': { id: netherite.key, colors: { accent: '#552211' } },
    'boss/creeper-nether-star.json': { id: star.key, ornamentation: { divider: 'none' } },
    [`boss/${hidden.id}.json`]: { id: hidden.key, colors: { accent: '#1256AB' } },
  };
  function run(overrides = {}, release = true) {
    const snapshot = { ...projection, themes: {}, records: [story, family, ...tiers, hidden],
      media: { [story.key]: media[0] } };
    const errors = [];
    const files = new Map([...defaults, ...Object.entries({ ...fixtures, ...overrides })]);
    for (const [key, value] of files) if (value === null) files.delete(key);
    resolve(snapshot, files, { add: (file, message) => errors.push(file + ' ' + message) }, release);
    return { errors, snapshot };
  }
  const { errors, snapshot } = run();
  assert.deepEqual(errors, []);
  const { themes } = project(snapshot);
  assert(!JSON.stringify(themes).includes('#1256AB'));
  assert(!project(snapshot, 'guided').themes[hidden.key]);
  assert.equal(project(snapshot, 'complete').themes[hidden.key].tokens.accent, '#1256AB');
  assert.deepEqual(themes[ordinary.key], themes[family.key]);
  assert.equal(themes[netherite.key].tokens.divider, 'stone');
  assert.equal(themes[netherite.key].tokens.accent, '#552211');
  assert.equal(themes[star.key].tokens.divider, 'none');
  assert.equal(themes[star.key].tokens.accent, '#306781');
  const boss = themes[story.key];
  assert.equal(boss.tokens.divider, 'blade');
  assert.equal(boss.effects[0], 'embers');
  assert.deepEqual(boss.media, ['hero']);
  assert.equal(themeCSS(boss), themeCSS(run().snapshot.themes[story.key]));
  assert.throws(() => themeCSS({ ...boss, tokens: { glow: 'url(bad)' } }));
  assert.deepEqual(duplicateKeys('{"colors":{"primary":"x","primary":"y"}}'), ['primary']);
  const missing = { 'boss/creeper-netherite.json': null };
  assert.deepEqual(run(missing, false).snapshot.themes[netherite.key].tokens, themes[family.key].tokens);
  assert.match(run(missing).errors.join(), /netherite.json.*required/);
  assert.match(run({ 'boss/stray.json': {} }).errors.join(), /boss\/stray.json.*orphan/);
  const failures = [];
  for (const [change, expected] of [
    [{ colors: { glow: 'red' } }, /colors.glow.*RRGGBB/],
    [{ colors: { surface: '#000000FE' } }, /surface.*solid/],
    [{ colors: { background: '#EEEEDD' } }, /global.json.colors.primary.*background.*:1/],
    [{ colors: { primary: '#FFFFFF10' } }, /primary.*surface.*4.5:1/],
    [{ colors: { hover: '#EEEEEEFE' } }, /primary.*hover.*:1/],
    [{ colors: { focus: '#111316' } }, /focus.*surface.*3:1/],
    [{ phases: { [phase]: { colors: { selected: '#FFFFFF' } } } }, /phases.*selected.*:1/],
    [{ phases: { unknown: {} } }, /phases.unknown/],
    [{ ornamentation: { crest: 'missing' } }, /crest.*broken-circlet/],
    [{ parent: story.key }, /parent.*fixed/],
    [{ id: family.key }, /id.*boss:aveline/],
    [{ media: ['portrait'] }, /media.0.*role/],
    [{ hero: { focalPoint: [0, 0] } }, /hero.focalPoint/],
  ]) {
    const result = run({ 'boss/aveline.json': { id: story.key, ...change } });
    const failure = result.errors.find(e => e.startsWith('src/themes/boss/aveline.json') && expected.test(e));
    assert(failure, expected + ' missing from ' + result.errors.join('\n'));
    failures.push(failure);
  }
  failures.push(...run({ 'boss/stray.json': {} }).errors);
  const route = routes.find(r => r.key === story.key);
  await inspect(story, phase, base + route.file, boss, themes[ordinary.key]);
  fs.writeFileSync('../build/review/themes/expected-errors.txt', failures.join('\n') + '\n');
}

function specimen(story, phase, url, themes) {
  const escape = text => String(text).replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
  const label = id => escape(id.replaceAll('-', ' ').replace(/([a-z])([A-Z])/g, '$1 $2')
    .replace(/^./, c => c.toUpperCase()));
  const figure = new Intl.NumberFormat('en', { maximumFractionDigits: 2 });
  const rows = story.detail.stats.map(stat => `<tr><th scope="row">${label(stat.id)}</th>
    <td>${escape(figure.format(stat.value))}</td><td>${stat.unit === stat.id ? '' : escape(stat.unit)}</td></tr>`).join('');
  const controls = story.detail.phases.map(p =>
    `<a href="${url}#${p.id}" ${p.id === phase ? 'aria-current="step"' : ''}>${label(p.id)}</a>`).join('');
  const cards = themes.map(t => `<article data-theme="${t.id}" data-phase="${phase}">
    <div><small>${label(t.id)}</small><h2>${escape(story.title)}</h2>
    <nav>${controls}</nav><table><tbody>${rows}</tbody></table></div></article>`).join('');
  return `<!doctype html><html lang="en"><meta charset="utf-8"><style>
    ${themes.map(themeCSS).join('\n')}
    * { box-sizing:border-box }
    body { margin:0; background:#101010; display:grid; grid-template-columns:1fr 1fr;
      font:16px/1.4 system-ui; padding:4vw; gap:2vw; min-height:100vh; align-content:center }
    article { padding:clamp(12px,3vw,48px); background:linear-gradient(110deg,#000 49.95%,#fff 50%);
      color:var(--copy); min-width:0 }
    div { background:var(--canvas); padding:clamp(14px,2.5vw,36px); border:1px solid var(--border);
      box-shadow:inset 0 5px var(--theme-accent) }
    small { text-transform:uppercase; color:var(--support); letter-spacing:.18em }
    h2 { margin:10px 0 22px; font:normal clamp(38px,4vw,68px)/1 Georgia,serif; color:var(--theme-heading) }
    h2:after { content:""; display:block; margin-top:18px; height:2px;
      background:linear-gradient(90deg,var(--glow),transparent) }
    nav { display:flex; gap:10px }
    a { flex:1; text-align:center; padding:12px 0; color:var(--copy); background:var(--raised);
      border:1px solid var(--border); text-decoration:none }
    a:hover { background:var(--hover) }
    a[aria-current] { background:var(--selected); text-decoration:underline; text-underline-offset:5px }
    a:focus-visible { outline:3px solid var(--focus); outline-offset:2px }
    table { margin-top:22px; width:100%; border-collapse:collapse; background:var(--surface) }
    th,td { text-align:left; padding:7px 2%; font-weight:400 }
    td { text-align:right; font: bold 16px monospace }
    td:last-child { color:var(--support); font:15px system-ui }
    tr + tr { border-top:1px solid var(--theme-accent) }
    @media(max-width:850px) { body { grid-template-columns:1fr; padding:8px; gap:12px } }
  </style><body>${cards}</body></html>`;
}

async function inspect(story, phase, url, ...themes) {
  const html = specimen(story, phase, url, themes);
  const out = '../build/review/themes';
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(out + '/specimen.html', html);
  const browser = await launchBrowser();
  if (!browser) return;
  try {
    for (const width of [1440, 390]) for (const javaScriptEnabled of [true, false]) {
      const name = width + (javaScriptEnabled ? '-on' : '-off');
      const page = await browser.newPage({ viewport: { width, height: width === 390 ? 844 : 900 },
        javaScriptEnabled, reducedMotion: 'reduce' });
      await page.setContent(html);
      assert(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth));
      const links = page.locator('a');
      const count = story.detail.phases.length;
      for (let i = 0; i < count * 2; i++) {
        await page.keyboard.press('Tab');
        assert(await links.nth(i).evaluate(a => a.matches(':focus-visible') && getComputedStyle(a).outlineWidth === '3px'));
        if (i === (javaScriptEnabled ? 1 : count)) {
          await page.screenshot({ path: out + '/' + name + '.png', fullPage: true });
        }
      }
      const selected = await page.locator('[aria-current]').evaluateAll(links =>
        links.map(a => getComputedStyle(a).getPropertyValue('--selected').trim()));
      assert.deepEqual(selected, [themes[0].tokens[phase + '.selected'], themes[1].tokens.selected]);
      await page.close();
    }
  } finally {
    await browser.close();
  }
}

