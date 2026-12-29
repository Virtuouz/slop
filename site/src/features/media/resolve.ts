import type { Clip, Entry, Projection } from '../../contracts/data.ts';
import type { Loader } from '../../contracts/features.ts';
import { project } from '../../data/project.ts';
import { fight, validate } from './schema.ts';
import type { Asset, Record05, Resolved, Variant } from './schema.ts';

type Address = (v: Asset) => string | undefined;
const hidden: Resolved = {id:'hidden',state:'hidden',variants:[]};

function materialize(row: Record05, address: Address) {
  const variants: Variant[] = [];
  const poster = row.variants.find(v => v.role === 'poster');
  const still = poster && address(poster);
  for (const v of row.variants) {
    const url = v === poster ? still : address(v);
    if (!url || (v.role === 'video' && !still)) continue;
    variants.push({role:v.role,url,width:v.width,height:v.height,mime:v.mime,alt:row.alt,
      focal:row.focalPoint,bytes:v.bytes,layerOrder:v.layerOrder,attackId:row.attackId,phaseId:row.phaseId,
      clipId:row.clipId,...(v.durationMs ? {seconds:v.durationMs/1000,poster:still} : {})});
  }
  return variants;
}

export function clipVariants(c: Clip, alt: string, migrated: Variant[] = []): Variant[] {
  const info = {clipId:c.id,alt,filmed:c.filmed,outdated:c.outdated};
  const size = {width:c.width,height:c.height};
  const still = migrated.find(v => v.role === 'poster') ?? (c.still && c.state !== 'missing'
    ? {...size,url:c.still,mime:'image/'+c.still.split('.').pop()?.replace('jpg','jpeg'),role:'poster'} : undefined);
  if (!still) return [];
  const videos = migrated.filter(v => v.role === 'video');
  if (!videos.length && c.state === 'video' && c.video)
    videos.push({...size,url:c.video,poster:still.url,role:'video',mime:'video/'+c.video.split('.').pop(),alt});
  return [still,...videos].map(v => ({...v,...info}));
}

export function resolve(record: Entry, projection: Projection, rows: Record05[], address: Address,
  allowedStill: (clip: Clip) => boolean = () => true): Resolved {
  if (record.kind === 'veil') return hidden;
  const entry = projection.get(record.key);
  if (!entry) return hidden;
  const details = fight(entry) ? entry.detail : undefined;
  const model = details?.models[0];
  const variants: Variant[] = [];
  const demonstrations: NonNullable<Resolved['demonstrations']> = [];
  const permitted = rows.filter(r => r.visibility === 'blind' || projection.level === 'complete' || r.visibility === projection.level);
  for (const r of permitted) {
    if (r.subjectId !== entry.key || (r.attackId && !details?.attacks.some(a => a.id === r.attackId)) ||
        (r.clipId && !projection.clips.some(c => c.id === r.clipId))) continue;
    const set = materialize(r,address);
    if (r.role === 'layer' && set.length !== r.variants.length) continue;
    const provenance = projection.clips.find(c => c.id === r.clipId);
    if (provenance) for (const v of set) {
      v.filmed = provenance.filmed;
      v.outdated = provenance.outdated;
    }
    if (r.role === 'splash' && !['desktop','wide','mobile'].every(role => set.some(v => v.role === role && v.mime === 'image/webp')))
      continue;
    variants.push(...set);
  }
  function append(id:string, alt:string, attackId?:string) {
    const clip = projection.clips.find(c => c.id === id);
    if (!clip) return;
    const row = permitted.find(r => r.role === 'clip' && r.clipId === id);
    const migrated = row && materialize(row,address);
    for (const v of clipVariants(allowedStill(clip) ? clip : {...clip,still:undefined},alt,migrated))
      variants.push({...v,attackId});
  }
  for (const id of entry.clips) append(id,entry.title);
  for (const a of details?.attacks ?? []) {
    if (a.clipId && !variants.some(v => v.attackId === a.id && v.role === 'video')) append(a.clipId,a.name,a.id);
    const m = details?.models.find(m => m.id === a.model);
    if (m && a.animation && m.animations.some(anim => anim.id === a.animation))
      demonstrations.push({attackId:a.id,model:m.id,animation:a.animation});
  }
  if (model?.poster) variants.push({role:'model',url:model.poster,width:260,height:260,mime:'image/png',alt:model.name});
  // A locally missing base cannot leave a transparent layer on its own.
  for (let i = variants.length - 1; i >= 0; i--) {
    const v = variants[i];
    if (v.layerOrder && !variants.some(b => !b.layerOrder && b.role === v.role &&
        b.attackId === v.attackId && b.phaseId === v.phaseId)) variants.splice(i,1);
  }
  const art = variants.some(v => !v.attackId && !v.phaseId && !v.layerOrder && v.role === 'desktop');
  return {id:entry.key,state:art ? model ? 'both' : 'art' : model ? 'model' : 'text',variants,demonstrations};
}

export function attackMedia(media: Resolved, attackId: string): Resolved {
  if (media.state === 'hidden') return hidden;
  const variants = media.variants.filter(v => v.attackId === attackId);
  const demonstrations = media.demonstrations?.filter(a => a.attackId === attackId);
  const animation = demonstrations?.length && !variants.some(v => v.role === 'video');
  if (animation) variants.push(...media.variants.filter(v => v.role === 'model'));
  return {id:media.id,state:animation ? 'animation' : 'text',variants,demonstrations};
}

export const load: Loader = async ({snapshot,read,root,problems}) => {
  const file = 'media/manifest.json';
  const rows = read(file) as unknown as Record05[];
  try { validate(rows,snapshot); } catch (e) { problems.add(file,String(e)); return; }
  const { staging } = await import('../../../tools/media/verify.ts');
  const { address, allowed } = staging(root,snapshot,problems);
  const views = new Map(snapshot.records.map(r => r.visibility).filter((v,i,a) => a.indexOf(v) === i)
    .map(level => [level,project(snapshot,level)]));
  for (const record of snapshot.records) {
    const media = resolve(record,views.get(record.visibility)!,rows,address,allowed);
    if (fight(record) || media.variants.length) snapshot.media[record.key] = media;
  }
};
