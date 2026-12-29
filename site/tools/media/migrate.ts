import { parseArgs } from 'node:util';
import fs from 'node:fs';
import path from 'node:path';
import { readClips } from '../../../wiki/lib/clips.mjs';
import { Problems } from '../../../wiki/lib/problems.mjs';
import { asset, inspect, still } from './derive.ts';
import { catalog, hash, json, local, manifest, publish, root, store } from './verify.ts';
import type { Record05 } from '../../src/features/media/schema.ts';

export async function migrate(c: {id:string; stillFile?:string; videoFile?:string; sha256?:string; asset?:string},
  stillOnly = false): Promise<Record05> {
  if (!c.stillFile || (!stillOnly && c.asset && !c.videoFile)) throw Error('missing still or release file');
  const poster = await still(fs.readFileSync(c.stillFile));
  const variants = [poster];
  if (!stillOnly && c.videoFile && c.asset) {
    const data = fs.readFileSync(c.videoFile);
    if (hash(data) !== c.sha256) throw Error('release checksum mismatch');
    const {width,height,durationMs} = await inspect(c.videoFile);
    if (width*poster.height !== height*poster.width) throw Error('poster and video aspect ratios differ');
    const v = asset(data,c.sha256,'video/'+path.extname(c.asset).slice(1),'video',width,height,
      {durationMs,posterId:poster.sha256});
    store(v,data,local);
    variants.push(v);
  }
  return {version:1,subjectId:'clip:'+c.id,clipId:c.id,role:'clip',description:'In-game recording of '+c.id,
    source:'Slop wiki, original game capture',alt:'Game capture of '+c.id,visibility:'blind',focalPoint:[0.5,0.5],variants};
}

if (import.meta.main) {
  const {values:a} = parseArgs({options:{destination:{type:'string'},cdn:{type:'string'},id:{type:'string'},
    'dry-run':{type:'boolean'},'oversized':{type:'boolean'}}});
  if (!a.destination && !a['dry-run']) throw Error('choose --destination or --dry-run');
  const before: Record05[] = json(manifest), index = catalog(), problems = new Problems();
  const clips = readClips(root,path.join(root,'wiki/clips'),path.join(root,'build/wiki-clips'),problems);
  problems.stop();
  if (a.id && !clips.has(a.id)) throw Error('unknown clip ' + a.id);
  const changes: Record05[] = [];
  for (const c of clips.values()) {
    if (a.id && a.id !== c.id) continue;
    if (a.oversized && (!c.stillFile || fs.statSync(c.stillFile).size <= 60000 ||
        before.some(r => r.role === 'clip' && r.clipId === c.id && r.variants.some(v => v.role === 'video')))) continue;
    try { changes.push(await migrate(c,a.oversized)); }
    catch (e) { problems.add(c.id,String(e)); }
  }
  problems.stop();
  await publish(before,changes,index,{destination:a.destination,cdn:a.cdn,dry:a['dry-run']});
  console.log('Checked',changes.length,'clips');
}
