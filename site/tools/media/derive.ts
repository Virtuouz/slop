import sharp from 'sharp';
import fs from 'node:fs';
import path from 'node:path';
import { promisify } from 'node:util';
import { execFile } from 'node:child_process';
import { ratios, focal } from '../../src/features/media/schema.ts';
import type { Asset, Crop, Point } from '../../src/features/media/schema.ts';
import { check, hash, json, local, name, root, store } from './verify.ts';

const recipeVersion = 1;
export function asset(data: Buffer, sourceHash: string, mime: string, role: Asset['role'],
  width: number, height: number, extra: Partial<Asset> = {}): Asset {
  const sha256 = hash(data);
  return {role,url:'local:' + sha256 + '.' + mime.split('/')[1],sha256,bytes:data.length,
    mime,width,height,sourceHash,recipeVersion,...extra};
}
export async function still(data: Buffer) {
  const image = sharp(data);
  let out = data;
  const { width,height,format } = await image.metadata();
  if (format !== 'webp' || data.length > 60000) {
    for (let q=85;q>=15;q-=10) {
      out = await image.webp({quality:q}).toBuffer();
      if (out.length <= 60000) break;
    }
  }
  const v = asset(out,hash(data),'image/webp','poster',width,height);
  store(v,out,local);
  return v;
}

type Art = { focalPoint: Point; mobile: '4:5'|'9:16'; layerOrder?: number;
  compositions?: Partial<Record<Crop,string>>; focus?: Partial<Record<Crop,Point>> };
const sizes = {desktop:[768,1280,1920],wide:[1260,2520],mobile:[360,720,1080],portrait:[240,600],thumb:[96,192]};
export async function art(input: string, meta: Art) {
  focal(meta.focalPoint);
  if (!['4:5','9:16'].includes(meta.mobile)) throw Error('choose mobile 4:5 or 9:16 for review');
  const variants: Asset[] = [];
  for (const role of Object.keys(ratios) as Crop[]) {
    if (meta.layerOrder !== undefined && ['portrait','thumb'].includes(role)) continue;
    const data = fs.readFileSync(meta.compositions?.[role] ?? input);
    const source = sharp(data);
    const {width,height,hasAlpha} = await source.metadata();
    if (meta.layerOrder !== undefined && !hasAlpha) throw Error('supply transparent layers');
    const [x,y] = meta.focus?.[role] ?? meta.focalPoint;
    focal([x,y]);
    const [w,h] = role === 'mobile' && meta.mobile === '9:16' ? [9,16] : ratios[role];
    const scale = Math.floor(Math.min(width/w,height/h));
    if (!scale) throw Error('master too small');
    const start = (size:number, extent:number, f:number) => Math.max(0,Math.min(size-extent,Math.round(size*f-extent/2)));
    const crop: Asset['crop'] = [start(width,w*scale,x),start(height,h*scale,y),w*scale,h*scale];
    const sourceHash = hash(data);
    for (const n of new Set(sizes[role].map(size => Math.min(scale,Math.floor(size/w))))) {
      for (const format of role === 'thumb' ? ['webp'] as const : ['avif','webp'] as const) {
        const result = cached([role,sourceHash,crop,n,format,meta.layerOrder], async () => {
          const out = await source.clone().extract({left:crop[0],top:crop[1],width:crop[2],height:crop[3]})
            .resize(w*n,h*n)[format]({quality:format === 'avif' ? 51 : 79}).toBuffer();
          const v = asset(out,sourceHash,'image/'+format,role,w*n,h*n,{crop,layerOrder:meta.layerOrder});
          store(v,out,local);
          return [v];
        });
        variants.push(...await result);
      }
    }
  }
  return variants;
}

async function cached(fields: unknown[], make: () => Promise<Asset[]>) {
  const cache = path.join(root,'build/media/cache',hash(JSON.stringify([recipeVersion,...fields]))+'.json');
  if (fs.existsSync(cache)) {
    const rows: Asset[] = json(cache);
    if (rows.every(v => fs.existsSync(path.join(local,name(v))))) {
      for (const v of rows) check(v,fs.readFileSync(path.join(local,name(v))));
      return rows;
    }
  }
  const rows = await make();
  fs.mkdirSync(path.dirname(cache),{recursive:true});
  fs.writeFileSync(cache,JSON.stringify(rows));
  return rows;
}

const run = promisify(execFile);
const ffmpeg = process.env.FFMPEG || 'ffmpeg';
export async function inspect(file: string) {
  const result = await run(ffmpeg,['-hide_banner','-xerror','-i',file,'-map','0:v:0','-f','null','-'],{encoding:'utf8'});
  const size = /Video: .*?, ([1-9]\d*)x(\d+)\b/.exec(result.stderr || '');
  const time = /Duration: (\d+):(\d+):([\d.]+)/.exec(result.stderr || '');
  if (!size || !time || !/frame=\s*[1-9]/.test(result.stderr)) throw Error('cannot decode ' + file);
  return {width:+size[1],height:+size[2],durationMs:Math.round((+time[1]*3600 + +time[2]*60 + +time[3])*1000)};
}
export async function footage(input:string) {
  const sourceHash = hash(fs.readFileSync(input));
  return cached(['footage',sourceHash],async () => {
    const dir = fs.mkdtempSync(path.join(root,'build/encode-'));
    const encode = (file:string,...args:string[]) => run(ffmpeg,['-loglevel','error','-i',input,'-an',
      '-vf','crop=trunc(iw/2)*2:trunc(ih/2)*2',...args,file]);
    try {
      const picture = path.join(dir,'poster.webp');
      await encode(picture,'-frames:v','1','-c:v','libwebp');
      const poster = await still(fs.readFileSync(picture));
      poster.sourceHash = sourceHash;
      const variants = [poster];
      for (const format of ['webm','mp4']) {
        const file = path.join(dir,'clip.'+format);
        await encode(file,'-pix_fmt','yuv420p',...format === 'webm' ? ['-c:v','libvpx-vp9','-crf','32','-b:v','0'] :
          ['-c:v','libx264','-crf','23','-movflags','+faststart']);
        const {width,height,durationMs} = await inspect(file);
        const data = fs.readFileSync(file);
        const v = asset(data,sourceHash,'video/'+format,'video',width,height,{durationMs,posterId:poster.sha256});
        store(v,data,local);
        variants.push(v);
      }
      return variants;
    } finally { fs.rmSync(dir,{recursive:true}); }
  });
}

export async function sheet(variants: Asset[]) {
  const chosen = new Map(variants.filter(v => v.mime === 'image/webp').map(v => [v.role,v]));
  const tiles = await Promise.all([...chosen.values()].map(async (v,i) => ({
    input:await sharp(path.join(local,name(v))).resize(400,440,{fit:'inside',withoutEnlargement:true}).toBuffer(),
    left:i*408,top:0,
  })));
  const dir = path.join(root,'build/review');
  fs.mkdirSync(dir,{recursive:true});
  await sharp({create:{width:tiles.length*408,height:440,channels:3,background:'#111316'}})
    .composite(tiles).png().toFile(path.join(dir,'media-sheet.png'));
}
