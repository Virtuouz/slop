import { levels } from '../../contracts/data.ts';
import type { Clip, Entry, Fight, Level, Media } from '../../contracts/data.ts';

export const ratios = { desktop: [16, 9], wide: [21, 9], mobile: [4, 5], portrait: [2, 3], thumb: [1, 1] };
export type Crop = keyof typeof ratios;
export type Point = [number, number];
export type Asset = {
  role: Crop | 'poster' | 'video'; url: string; sha256: string; bytes: number; mime: string;
  width: number; height: number; sourceHash: string; recipeVersion: number;
  durationMs?: number; crop?: [number, number, number, number]; layerOrder?: number; posterId?: string;
};
export interface Record05 {
  version: 1; subjectId: string; attackId?: string; phaseId?: string; clipId?: string;
  role: 'splash' | 'layer' | 'footage' | 'clip'; description: string; source: string;
  visibility: Level; alt: string; focalPoint: Point; variants: Asset[];
}
export type Variant = Media['variants'][number] & {
  attackId?: string; phaseId?: string; clipId?: string; layerOrder?: number;
  outdated?: boolean; filmed?: string; bytes?: number;
};
export interface Resolved extends Media {
  variants: Variant[];
  demonstrations?: { attackId: string; model: string; animation: string }[];
}
export type Index = { records: Entry[]; clips: Clip[] };
export const fight = (r: Entry): r is Fight => r.kind === 'boss' || r.kind === 'follower' || r.kind === 'tier';
export const owner = (r: Record05) => JSON.stringify([r.subjectId, r.attackId, r.phaseId]);
export const key = (r: Record05) => JSON.stringify([owner(r), r.role, r.variants[0]?.layerOrder]);
export const digest = /^[a-f0-9]{64}$/;
const positive = (n: number) => Number.isSafeInteger(n) && n > 0;
const text = (s: unknown) => typeof s === 'string' && s.trim().length > 0;
export function focal(p: Point) {
  if (!Array.isArray(p) || p.length !== 2 || !p.every(n => Number.isFinite(n) && n >= 0 && n <= 1))
    throw Error('use [x,y] within 0..1');
}
export function validateAsset(v: Asset) {
  if (![v.bytes, v.width, v.height, v.recipeVersion].every(positive) ||
      ![v.sourceHash, v.sha256].every(s => typeof s === 'string' && digest.test(s)))
    throw Error('check dimensions, bytes, recipe and SHA-256');
  const movie = v.role === 'video', poster = v.role === 'poster';
  const valid = movie ? ['video/mp4', 'video/webm'] :
    poster || v.role === 'thumb' ? ['image/webp'] : ['image/avif', 'image/webp'];
  if (!valid.includes(v.mime) || typeof v.url !== 'string' ||
      !/^(local:|https:\/\/[a-z0-9.-]+\/(?:[\w-]+\/)*)[a-f0-9]{64}\.\w+$/.test(v.url) ||
      !v.url.endsWith(v.sha256 + '.' + v.mime.split('/')[1])) throw Error('use immutable URLs matching MIME and digest');
  if (movie) {
    if (!positive(v.durationMs!) || !text(v.posterId)) throw Error('supply duration and poster');
  } else if (v.durationMs !== undefined || v.posterId !== undefined) throw Error('unexpected playback fields');
  if (poster && v.bytes > 60000) throw Error('poster exceeds 60000 bytes');
  if (movie || poster) {
    if (v.crop !== undefined || v.layerOrder !== undefined) throw Error('unexpected crop or layer');
    return;
  }
  const c = v.crop;
  if (!Object.hasOwn(ratios, v.role) || !Array.isArray(c) || c.length !== 4 ||
      !c.every(n => Number.isSafeInteger(n) && n >= 0) || c[2] < v.width || c[3] < v.height)
    throw Error('invalid crop or upscale');
  const [w,h] = ratios[v.role as Crop];
  if ((v.width*h !== v.height*w || c[2]*h !== c[3]*w) &&
      !(v.role === 'mobile' && v.width*16 === v.height*9 && c[2]*16 === c[3]*9))
    throw Error('wrong crop ratio');
}

export function totals(group: Record05[]) {
  // A browser chooses one width and codec per layer. Count the largest possible transfer.
  return Object.fromEntries(['desktop','wide','mobile'].map(role => [role,
    group.reduce((n,r) => n + Math.max(0,...r.variants.filter(v => v.role === role).map(v => v.bytes)),0)]));
}

export function validate(rows: Record05[], index: Index) {
  if (!Array.isArray(rows)) throw Error('expected a manifest array');
  const seen = new Set<string>(), groups = new Map<string, Record05[]>();
  for (const r of rows) {
    if (r.version !== 1 || !['splash','layer','footage','clip'].includes(r.role) ||
        ![r.subjectId,r.source,r.description,r.alt].every(text) || !levels.includes(r.visibility) ||
        !Array.isArray(r.variants) || !r.variants.length) throw Error('check record version, rights, description, visibility and variants');
    focal(r.focalPoint);
    const subject = index.records.find(s => s.key === r.subjectId);
    const clip = index.clips.find(c => c.id === r.clipId);
    if (r.clipId !== undefined && !clip) throw Error('unknown clip ' + r.clipId);
    if (r.role === 'clip') {
      if (!clip || r.subjectId !== 'clip:' + clip.id) throw Error('invalid clip owner');
    } else if (!subject) throw Error('unknown subject ' + r.subjectId);
    const detail = subject && fight(subject) ? subject.detail : undefined;
    const attack = detail?.attacks.find(a => a.id === r.attackId);
    if (r.attackId !== undefined && !attack) throw Error('unknown attack ' + r.attackId);
    if (r.phaseId !== undefined && !detail?.phases.some(p => p.id === r.phaseId)) throw Error('unknown phase ' + r.phaseId);
    if (attack?.phases && r.phaseId && !attack.phases.some(id => id === r.phaseId))
      throw Error('attack is not in this phase');
    if (seen.has(key(r))) throw Error('duplicate ' + key(r));
    seen.add(key(r));
    const art = r.role === 'layer' || r.role === 'splash';
    const variants = new Set<string>();
    for (const v of r.variants) {
      validateAsset(v);
      const id = [v.role,v.mime,art ? v.width : ''].join('/');
      if (variants.has(id)) throw Error('duplicate variant ' + id);
      variants.add(id);
      if (art !== Object.hasOwn(ratios,v.role) || (r.role === 'layer'
          ? !positive(v.layerOrder!) || v.layerOrder !== r.variants[0].layerOrder : v.layerOrder !== undefined))
        throw Error('check variant role and layer order');
      if (v.role === 'video' && (!r.variants.some(p => p.role === 'poster' && p.sha256 === v.posterId && p.width*v.height === p.height*v.width) ||
          (r.role === 'clip' && v.sha256 !== clip?.sha256))) throw Error('check poster or release checksum');
    }
    if (art) {
      const group = groups.get(owner(r)) ?? [];
      group.push(r);
      groups.set(owner(r), group);
    } else if (!r.variants.some(v => v.role === 'poster') || (r.role === 'footage' && !r.variants.some(v => v.role === 'video')))
      throw Error('missing footage or poster');
  }
  for (const group of groups.values()) {
    const base = group.find(r => r.role === 'splash');
    if (!base) throw Error('layer needs a splash');
    for (const role of Object.keys(ratios)) if (!base.variants.some(v => v.role === role && v.mime === 'image/webp'))
      throw Error('missing WebP ' + role);
    const shape = (r: Record05) => r.variants.filter(v => !['portrait','thumb'].includes(v.role))
      .map(v => JSON.stringify([v.role,v.width,v.height,v.mime,v.crop])).sort().join();
    if (group.some(r => r.visibility !== base.visibility || shape(r) !== shape(base))) throw Error('align layer crops and widths');
    const { mobile, desktop, wide } = totals(group);
    if (mobile >= 500000 || Math.max(desktop,wide) >= 1000000) throw Error('hero exceeds byte budget');
  }
}
