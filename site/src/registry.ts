import { kinds } from './contracts/data.ts';
import type { Entry, Key, Kind, Projection, Theme } from './contracts/data.ts';
import { encounter, home, slots } from './contracts/features.ts';
import type { Context, Feature, Provider, Slot } from './contracts/features.ts';

export const required = [
  'look','marks','navigation','themes','media','motion','stage','dossier','observatory','phases',
  'attacks','loot','opening','tiers','windows','home-sections','bestiary','aveline','families','celophane',
  'morwenna','ondine','frater','bula','enderman','evoker','skeleton','spider','witch','zombie','compare',
  'progression','armory','world','guide','development','search','spoilers','field-guide',
];
export function register(entries: Record<string, Feature>, records: Entry[], release = false) {
  const issues = new Set<number>(), installed = new Set<string>(), names = new Set(records.map(r => r.key));
  const errors: string[] = [];
  const providers = new Map<string, { provider: Provider; slug: string }[]>();
  for (const [path, feature] of Object.entries(entries).sort(([a], [b]) => a.localeCompare(b))) {
    const { issue } = feature, slug = path.split('/').at(-2)!;
    if (!Number.isInteger(issue) || (required[issue - 1] !== slug && !(issue === 19 && slug === 'creeper')) || installed.has(slug)) errors.push(`${path}: duplicate or unknown feature ${issue}`);
    issues.add(issue);
    installed.add(slug);
    for (const key of feature.requires || []) if (!names.has(key)) errors.push(`${path}: missing ${key}`);
    for (const provider of feature.providers) {
      const slot = 'slot' in provider ? provider.slot : undefined;
      const key = 'route' in provider ? provider.route : provider.key;
      if (slot && !slots.includes(slot)) errors.push(`${path}: unknown slot ${slot}`);
      if (key && !names.has(key as Key) && !(!slot && kinds.includes(key as Kind))) errors.push(`${path}: unknown target ${key}`);
      if (provider.client && !/^[\w-]+\.ts$/.test(provider.client.file)) errors.push(`${path}: use a local client file`);
      const id = (slot || 'route') + '/' + (key || '*');
      const all = providers.get(id) || [];
      const order = 'order' in provider ? provider.order : undefined;
      if (all.length && (slot !== 'preferences' || all.some(x => ('order' in x.provider ? x.provider.order : undefined) === order))) {
        errors.push(`${path}: duplicate provider ${id}`);
      }
      all.push({ provider, slug });
      providers.set(id, all);
    }
  }
  if (release) {
    for (const slug of [...required, 'creeper']) {
      if (!installed.has(slug)) errors.push(`src/features: register ${slug} before release`);
    }
    for (const slot of [...home, ...encounter.filter(s => s !== 'decoration' && s !== 'interaction')]) {
      if (!providers.has(slot + '/*')) errors.push(`src/features: supply the default ${slot} view before release`);
    }
  }
  if (errors.length) throw Error(errors.join('\n'));
  function select(slot: Slot | 'route', record: Entry) {
    const found = providers.get(slot + '/' + record.key) || providers.get(slot + '/' + (slot === 'route' ? record.kind : '*')) || [];
    const order = (p: Provider) => 'order' in p ? p.order || 0 : 0;
    return [...found].sort((a, b) => order(a.provider) - order(b.provider)).map(({ provider, slug }, i) => ({
      // The discriminated provider was checked at registration. Astro invokes the selected factory.
      View: provider.view as (props: any) => any,
      instance: encounter.some(s => s === slot) ? record.share : `${record.share}-${slot}-${i}`,
      client: provider.client && `clients/${slug}/${provider.client.file.replace(/\.ts$/, '.js')}`,
      when: provider.client?.when,
    }));
  }
  return { select, issues: [...issues].sort((a, b) => a - b) };
}

const entries = (import.meta.env?.SSR
  ? import.meta.glob('./features/*/entry.ts', { eager: true, import: 'default' }) : {}) as Record<string, Feature>;
export function registry(projection: Projection) {
  return register(entries, projection.records, process.env.SLOP_RELEASE === '1');
}
export function context(record: Entry, projection: Projection): Context {
  const theme: Theme = projection.themes[record.key] || { id: 'plain', tokens: {}, media: [], effects: [] };
  return { record, projection, theme };
}
