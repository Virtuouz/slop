import { parseArgs } from 'node:util';
import { art, footage, sheet } from './derive.ts';
import { catalog, json, manifest, publish } from './verify.ts';
import { owner, totals } from '../../src/features/media/schema.ts';
import type { Record05 } from '../../src/features/media/schema.ts';

const string = {type:'string'} as const;
const {values:a} = parseArgs({options:{subject:string,role:string,input:string,metadata:string,
  destination:string,cdn:string,'dry-run':{type:'boolean'}}});
if (!a.subject || !a.metadata || !a.input || !['splash','layer','footage'].includes(a.role ?? '') ||
    (!a.destination && !a['dry-run'])) throw Error('supply subject, role, input, metadata and destination or --dry-run');
const before: Record05[] = json(manifest);
const meta = json(a.metadata);
const {description,source,visibility,alt,focalPoint,attackId,phaseId,clipId} = meta;
const variants = a.role === 'footage' ? await footage(a.input) : await art(a.input, {
  ...meta, layerOrder:a.role === 'layer' ? meta.layerOrder : undefined,
});
const row: Record05 = {version:1,subjectId:a.subject.includes(':') ? a.subject : 'boss:'+a.subject,
  attackId,phaseId,clipId,role:a.role as Record05['role'],description,source,visibility,alt,focalPoint,variants};
await sheet(variants);
const rows = await publish(before,[row],catalog(),{dry:a['dry-run'],destination:a.destination,cdn:a.cdn});
console.table(variants.map(({role,mime,width,height,crop,bytes}) => ({role,mime,width,height,crop:crop?.join(','),bytes})));
console.log('Hero bytes',totals(rows.filter(r => owner(r) === owner(row))));
