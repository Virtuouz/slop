import fs from 'node:fs';
import path from 'node:path';
import { createHash } from 'node:crypto';
import { key, validate, validateAsset } from '../../src/features/media/schema.ts';
import type { Asset, Index, Record05 } from '../../src/features/media/schema.ts';

export const root = path.resolve(import.meta.dirname, '../../..');
export const manifest = path.join(root, 'site/media/manifest.json');
export const local = path.join(root,'build/media/objects');
export const json = (file: string) => JSON.parse(fs.readFileSync(file,'utf8'));
export const catalog = (): Index => json(path.join(root,'site/.private/catalog.json'));
export const hash = (b: Buffer | string) => createHash('sha256').update(b).digest('hex');
export const name = (v: Asset) => v.sha256 + '.' + v.mime.split('/')[1];
export function check(v: Asset, bytes: Buffer) {
  validateAsset(v);
  if (v.bytes !== bytes.length || hash(bytes) !== v.sha256) throw Error('wrong size or hash ' + v.url);
}
export function store(v: Asset, data: Buffer, dir: string) {
  check(v,data);
  fs.mkdirSync(dir,{recursive:true});
  const to = path.join(dir,name(v));
  if (!fs.existsSync(to)) fs.writeFileSync(to,data,{flag:'wx'});
  check(v,fs.readFileSync(to));
}
export async function verify(v: Asset, dir = local) {
  validateAsset(v);
  if (v.url.startsWith('local:')) return check(v,fs.readFileSync(path.join(dir,name(v))));
  const res = await fetch(v.url,{ redirect:'error',signal:AbortSignal.timeout(60000) });
  if (!res.ok || res.headers.get('content-type')?.split(';')[0] !== v.mime ||
      !res.headers.get('cache-control')?.includes('immutable') || res.headers.get('accept-ranges') !== 'bytes')
    throw Error('check status, MIME, cache or ranges ' + v.url);
  check(v,Buffer.from(await res.arrayBuffer()));
}

// Write through a mounted store, then verify the public reads before changing any address.
export async function publish(before: Record05[], changes: Record05[], index: Index, options: {
  destination?: string; cdn?: string; dry?: boolean; file?: string; dir?: string;
}) {
  const { destination, cdn, dry, file = manifest, dir = local } = options;
  if (!dry && (!destination || (destination !== 'local' && !cdn) || (destination === 'local' && cdn)))
    throw Error('choose --destination local or --destination <mount> --cdn <https prefix>');
  const next = new Map(before.map(r => [key(r),r]));
  for (const row of changes) next.set(key(row),{...row, variants:row.variants.map(v =>
    ({...v,url:(cdn ? cdn.replace(/\/$/,'') + '/' : 'local:') + name(v)}))});
  const rows = [...next.values()].sort((a,b) => key(a) < key(b) ? -1 : 1);
  validate(rows,index);
  const encode = (value: unknown) => JSON.stringify(value,null,2) + '\n';
  if (dry) {
    for (const r of changes) {
      const old = before.find(b => key(b) === key(r));
      if (encode(old) !== encode(next.get(key(r)))) console.log(encode({remove:old,add:next.get(key(r))}));
    }
    return rows;
  }
  for (const row of changes) for (const v of next.get(key(row))!.variants) {
    if (cdn) store(v,fs.readFileSync(path.join(dir,name(v))),destination!);
    await verify(v,dir);
  }
  const tmp = file + '.pending';
  const fd = fs.openSync(tmp,'wx');
  try {
    if (encode(json(file)) !== encode(before)) throw Error('manifest changed, retry against latest');
    if (encode(rows) !== encode(before)) {
      fs.writeFileSync(fd,encode(rows));
      fs.renameSync(tmp,file);
    }
  } finally {
    fs.closeSync(fd);
    fs.rmSync(tmp,{force:true});
  }
  return rows;
}
// Preparation adapter until the shared loader supplies asset callbacks.
export function staging(root: string, snapshot: Index, problems: {add(path: string, message: string): void}) {
  const file = 'media/manifest.json';
  const assets = path.join(root,'site/.private/assets');
  const address = (v: Asset) => {
    if (!v.url.startsWith('local:')) return v.url;
    const name = v.url.slice(6), source = path.join(root,'build/media/objects',name);
    if (!fs.existsSync(source)) {
      if (process.env.SLOP_RELEASE) problems.add(file,'publish '+name);
      return;
    }
    if (fs.statSync(source).size !== v.bytes || hash(fs.readFileSync(source)) !== v.sha256) {
      problems.add(file,'restore verified bytes for '+name);
      return;
    }
    fs.mkdirSync(path.join(assets,'media'),{recursive:true});
    fs.copyFileSync(source,path.join(assets,'media',name));
    return 'media/'+name;
  };
  for (const clip of snapshot.clips) {
    if (!clip.video || !clip.sha256) continue;
    const bytes = fs.readFileSync(path.join(assets,clip.video));
    if (hash(bytes) !== clip.sha256)
      problems.add(clip.id,'restore the verified wiki-clips release file');
  }
  const allowed = (c: Index["clips"][number]) => !!c.still && fs.statSync(path.join(assets,c.still)).size <= 60000;
  return {address,allowed};
}

if (import.meta.main) {
  const rows: Record05[] = json(manifest);
  validate(rows,catalog());
  for (const r of rows) for (const v of r.variants) await verify(v);
  console.log('Verified', rows.length, 'media records');
}
