import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { gzipSync } from 'node:zlib';
import { build } from 'esbuild';
import { transform } from '@astrojs/compiler';
import { experimental_AstroContainer as Container } from 'astro/container';
import { launchBrowser } from '../scripts/browser.mjs';
import { decoded } from '../scripts/pictures.mjs';
import { fixture, protectedRecord, projection, clips } from '../src/contracts/fixtures.ts';
import { project } from '../src/data/project.ts';
import { resolve, attackMedia, clipVariants } from '../src/features/media/resolve.ts';
import { validate, totals } from '../src/features/media/schema.ts';
import { check, hash, json, manifest, publish, store } from '../tools/media/verify.ts';

function sample() {
  const data = Buffer.from('offline checksum fixture');
  const sha256 = hash(data);
  const row = {version:1,subjectId:'boss:demo',role:'splash',description:'Fixture',source:'Test',
    visibility:'blind',alt:'Example',focalPoint:[0,1],
    variants:Object.entries({desktop:[16,9],wide:[21,9],mobile:[4,5],portrait:[2,3],thumb:[1,1]})
      .map(([role,[width,height]]) => ({role,width,height,crop:[0,0,width,height],mime:'image/webp',bytes:data.length,
        sha256,sourceHash:sha256,recipeVersion:1,url:'local:'+sha256+'.webp'}))};
  return {data,row};
}

async function offline(dir) {
  const {data,row} = sample(), variant = row.variants[0];
  const boss = projection.get('boss:demo');
  const url = () => 'art.webp';
  const both = resolve(boss,projection,[row],url);
  const model = resolve(boss,projection,[],url);
  const noModels = structuredClone(fixture);
  noModels.records.find(r => r.key === boss.key).detail.models = [];
  const plain = project(noModels);
  const art = resolve(boss,plain,[row],url);
  const text = resolve(boss,plain,[],url);
  const animation = attackMedia(both,'swing');
  const denied = resolve(protectedRecord,projection,[{...row,subjectId:protectedRecord.key}],assert.fail);
  assert.deepEqual([both,model,art,animation,text,denied].map(m => m.state),['both','model','art','animation','text','hidden']);
  assert.deepEqual(denied,{id:'hidden',state:'hidden',variants:[]});
  assert.equal(animation.demonstrations[0].animation,'idle');
  assert.equal(animation.variants.find(v => v.role === 'poster').outdated,true);
  assert.deepEqual(clipVariants(clips[2],'Missing'),[]);
  assert.equal(clipVariants(clips[0],'Example')[1].poster,clips[0].still);
  assert.throws(() => check(variant,Buffer.alloc(data.length)),/hash/);
  assert.throws(() => validate([row,row],fixture),/duplicate/);
  for (const change of [{attackId:'unknown'},{phaseId:''},{focalPoint:[0,2]},{source:''}])
    assert.throws(() => validate([{...row,...change}],fixture));
  const layer = {...row,role:'layer',variants:row.variants.map(v => ({...v,layerOrder:1,bytes:500000-v.bytes}))};
  assert.throws(() => validate([row,layer],fixture),/budget/);
  const file = path.join(dir,'manifest.json'), options = {file,dir,destination:'local'};
  fs.writeFileSync(file,'[]');
  store(variant,data,dir);
  const first = await publish([],[row],fixture,options);
  assert.deepEqual(await publish(first,[row],fixture,options),first);
  const clip = {...row,role:'clip',subjectId:'clip:still',clipId:'still',
    variants:[{...variant,crop:undefined,role:'poster'}]};
  const view = rows => resolve(boss,projection,rows,url);
  const ids = rows => view(rows).variants.map(v => v.clipId).filter(Boolean);
  const moved = await publish(first,[clip],fixture,options);
  assert.deepEqual(ids(first),['still']);
  assert.deepEqual(ids(moved),ids(first));
  assert.equal(view(moved).variants.find(v => v.clipId).url,url());
  assert.throws(() => store(variant,Buffer.alloc(data.length),dir));
  await assert.rejects(publish(first,[row],fixture,options),/changed/);
  fs.writeFileSync(file,JSON.stringify(first));
  assert.deepEqual(ids(json(file)),ids(moved));
  assert.equal(view(json(file)).variants.find(v => v.clipId).url,clips[1].still);
}

// Render the real components outside the route registry. No fixture pages enter dist.
async function renderer(privateDir,base) {
  const file = path.join(privateDir,'media-render.mjs');
  await build({entryPoints:['src/features/media/Picture.astro'],bundle:true,format:'esm',platform:'node',
    packages:'external',outfile:file,define:{'import.meta.env.BASE_URL':JSON.stringify(base),'import.meta.env':'undefined'},
    loader:{'.css':'empty'},plugins:[{name:'astro',setup(b) {
      b.onLoad({filter:/\.astro$/},async ({path}) => ({
        contents:(await transform(fs.readFileSync(path,'utf8'),{filename:path,internalURL:'astro/compiler-runtime',resolvePath:s => s})).code,
        loader:'ts',
      }));
    }}]});
  const component = (await import(file)).default;
  const container = await Container.create();
  return (media,role='hero') => container.renderToString(component,{props:{media,role}});
}

export default async function media(ctx) {
  const dir = fs.mkdtempSync(path.join(ctx.privateDir,'media-'));
  try { await offline(dir); } finally { fs.rmSync(dir,{recursive:true}); }
  const size = gzipSync(fs.readFileSync(path.join(ctx.dist,'clients/media/fallback.js'))).length;
  assert(size <= 2000);
  const render = await renderer(ctx.privateDir,ctx.base);
  const denied = await render({state:'hidden',id:'secret',variants:[{role:'hero',url:'secret.webp'}]});
  assert.doesNotMatch(denied,/secret|src=|poster=/);
  const report = {fallbackGzip:size,heroes:totals(json(manifest).filter(r => r.subjectId === 'boss:aveline')),
    clips:ctx.projection.clips.length,checks:['states','denied','stale','missing','hash','layers','repeat','migration','revert']};
  console.log('Media',report);
  if (!['verify','verify-root'].includes(process.env.npm_lifecycle_event)) return;
  const browser = await launchBrowser();
  if (!browser) return;
  try { await captures(browser,ctx,render,denied,report); } finally { await browser.close(); }
}

async function captures(browser,{projection:p,base,dist},render,denied,report) {
  const out = path.resolve('../build/review/media');
  fs.mkdirSync(out,{recursive:true});
  const boss = p.get('boss:aveline'), m = p.media[boss.key];
  const demo = m.demonstrations[0], attack = boss.detail.attacks.find(a => a.id === demo.attackId);
  const model = {...m,state:'model',variants:m.variants.filter(v => v.role === 'model')};
  const example = Object.values(p.media).flatMap(m => m.variants).find(v => v.role === 'video');
  const poster = Object.values(p.media).flatMap(m => m.variants).find(v =>
    v.role === 'poster' && (example ? v.url === example.poster : v.outdated));
  const movie = {id:'preview',state:'text',variants:[poster,...example ? [example] : []]};
  const html = s => s.replaceAll('&','&amp;').replaceAll('<','&lt;');
  const card = (label,content,id='') => '<section id="'+id+'"><h2>'+html(label)+'</h2>'+content+'</section>';
  const art = {...m,state:'art',variants:m.variants.filter(v => v.role !== 'model')};
  const body = await render(m)+'<h1>'+html(boss.title)+'</h1>'+
    '<main>'+ (m.state === 'both' ? card('21 ∶ 9',await render(art,'wide'))+
      card('4 ∶ 5',await render(art,'mobile'))+card('2 ∶ 3',await render(art,'portrait'))+
      card('1 ∶ 1',await render(art,'thumb'))+card('Illustration',await render(art,'desktop')) : '')+
    card('Model',await render(model),'model')+
    card(attack.name,await render(attackMedia(m,attack.id))+'<p>'+html(attack.text)+'</p>')+
    card('Mechanics',await render({id:m.id,state:'text',variants:[]})+'<p>'+html(attack.text)+'</p>')+
    card(p.all('veil')[0].title,denied)+card('Gameplay',await render(movie,'footage'))+'</main>';
  const style = fs.readFileSync('src/features/media/media.css','utf8')+
    'body{margin:0;background:#111316;color:#e4ddcb;font:18px/1.5 Georgia,serif}main{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(100%,300px),1fr));gap:24px;padding:20px}h1,h2{margin:12px 0;color:#dbbd83}h1{margin-left:20px}section{min-width:0}@media(min-width:900px){h1{position:absolute;top:43vw;left:2vw;background:#08090be6;padding:.25em .5em;max-width:38vw}}';
  report.captures = [];
  for (const width of [1440,390]) for (const javaScriptEnabled of [true,false]) {
    const page = await browser.newPage({viewport:{width,height:width===390?844:900},javaScriptEnabled,reducedMotion:'reduce'});
    const requests = [];
    let content = denied;
    await page.route('**/*',route => {
      const u = new URL(route.request().url());
      if (u.pathname === '/') return route.fulfill({contentType:'text/html',body:'<!doctype html><meta charset=utf-8><style>'+style+'</style>'+content});
      requests.push(u.pathname);
      if (!u.pathname.startsWith(base) || u.hostname !== 'media.invalid') return route.abort();
      const file = path.join(dist,u.pathname.slice(base.length));
      return fs.existsSync(file) ? route.fulfill({path:file}) : route.abort();
    });
    await page.goto('https://media.invalid/');
    assert.deepEqual(requests,[]);
    content = '<div data-client="'+base+'clients/media/fallback.js" data-when="view">'+body+'</div><script type=module src="'+base+'islands.js"></script>';
    await page.reload();
    await Promise.all((await page.locator('img').all()).map(img => decoded(img)));
    assert.equal(await page.evaluate(() => document.body.scrollWidth),width);
    assert(!requests.some(s => /\.(mp4|webm)$/.test(s)));
    const hero = await page.locator('img').first().evaluate(i => i.currentSrc);
    if (m.state === 'both') assert(m.variants.some(v => v.role === (width===390?'mobile':'desktop') && hero.endsWith(v.url)));
    if (example) {
      await page.keyboard.press('Tab');
      assert.equal(await page.evaluate(() => document.activeElement.tagName),'VIDEO');
    }
    const file = width+'-'+(javaScriptEnabled?'on':'off')+'.png';
    await page.screenshot({path:path.join(out,file),fullPage:true});
    report.captures.push({file,hero,requests:[...requests],veilRequests:0,keyboard:!!example});
    if (javaScriptEnabled) {
      content = '<div data-client="'+base+'clients/media/fallback.js" data-when="view">'+
        await render({...model,variants:[{...model.variants[0],url:'denied.png'}]})+'</div><script type=module src="'+base+'islands.js"></script>';
      await page.reload();
      await page.locator('.slop-media span').waitFor({state:'visible',timeout:5000});
      const unavailable = {...movie,variants:[poster,{...poster,role:'video',mime:'video/webm',
        url:'unavailable.webm',poster:poster.url}]};
      content = '<div data-client="'+base+'clients/media/fallback.js" data-when="view">'+
        await render(unavailable,'footage')+'</div><script type=module src="'+base+'islands.js"></script>';
      await page.reload();
      await page.keyboard.press('Tab');
      await page.keyboard.press('Space');
      await page.locator('.slop-footage img').waitFor({state:'visible',timeout:10000});
      assert(requests.includes(base+'unavailable.webm'));
      report.captures.at(-1).keyboardRecovery = true;
    }
    await page.close();
  }
  fs.writeFileSync(path.join(out,'results.json'),JSON.stringify(report,null,2));
}

