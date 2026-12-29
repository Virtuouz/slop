import { levels } from '../../contracts/data.ts';
import type { Entry, Snapshot, Theme } from '../../contracts/data.ts';
import type { LoaderInput } from '../../contracts/features.ts';
import { fields, parseLayer } from './schema.ts';
import type { Layer, Problems, Sources, Values } from './schema.ts';
import { contrast } from './contrast.ts';

const global = 'global.json', story = 'template/story.json', family = 'template/family.json';
type Owner = Entry<'boss' | 'family' | 'tier'>;

export function resolve(snapshot: Snapshot, files: Map<string, unknown> | LoaderInput['read'], problems: Problems, release: boolean) {
  const layers = new Map<string, Layer>();
  const paths = new Map<string, string[]>();
  const identities = new Map<string, string>();
  const location = (name: string) => 'src/themes/' + name;
  function read(name: string, id: string, owner?: Owner) {
    const file = location(name);
    if (identities.has(name)) problems.add(file, 'resolve duplicate assignment to ' + identities.get(name));
    identities.set(name, id);
    let input: unknown;
    try {
      input = typeof files === 'function' ? files(file) : files.get(name);
    } catch (error) {
      if ((error as { code?: string }).code !== 'ENOENT') {
        problems.add(file, 'fix JSON: ' + (error as Error).message);
        return;
      }
    }
    if (input === undefined) {
      if (release || !owner) problems.add(file, 'add the required theme for ' + id);
      return;
    }
    const media = owner && snapshot.media[owner.key];
    const roles = media && media.state !== 'hidden' ? media.variants.map(v => v.role) : [];
    const phases = owner && owner.kind !== 'family' ? owner.detail.phases.map(p => p.id) : [];
    layers.set(name, parseLayer(input, file, id, phases, roles, problems));
  }
  read(global, 'global');
  read(story, 'story');
  read(family, 'family');
  const families = new Map(snapshot.records.filter(r => r.kind === 'family').map(r => [r.key, r]));
  for (const r of snapshot.records) {
    if (r.kind === 'boss' || r.kind === 'family') {
      const name = r.kind + '/' + r.id + '.json';
      read(name, r.key, r);
      paths.set(r.key, [global, r.kind === 'boss' ? story : family, name]);
    } else if (r.kind === 'tier') {
      const parent = r.detail.family && families.get(r.detail.family);
      const tier = r.detail.tier;
      if (!parent || !tier || !parent.detail.tiers.includes(r.key) ||
          levels.indexOf(parent.visibility) > levels.indexOf(r.visibility)) {
        problems.add(r.source, 'supply a visible parent family for ' + r.key);
        continue;
      }
      const chain = [global, family, 'family/' + parent.id + '.json'];
      if (tier === 'netherite' || tier === 'nether_star') {
        const name = 'boss/' + parent.id + '-' + tier.replace('_', '-') + '.json';
        read(name, r.key, r);
        chain.push(name);
      }
      paths.set(r.key, chain);
    }
  }
  if (files instanceof Map) for (const name of files.keys()) {
    if (!identities.has(name)) problems.add(location(name), 'remove orphan override or match a catalog family or boss');
  }
  const defaults = layers.get(global);
  if (!defaults) return;
  const missing = fields.filter(field => !defaults.values[field]);
  if (missing.length) {
    problems.add(location(global), 'supply defaults for ' + missing.join(', '));
    return;
  }
  function merge(chain: string[]): Theme {
    const values = {} as Values, sources: Sources = {};
    for (const name of chain) {
      const layer = layers.get(name);
      if (!layer) continue;
      Object.assign(values, layer.values);
      Object.assign(sources, layer.sources);
    }
    const leaf = chain.at(-1)!;
    const layer = layers.get(leaf);
    const tokens: Record<string, string> = { ...values };
    contrast(location(leaf), values, sources, problems);
    for (const [phase, patch] of layer?.phases ?? []) {
      contrast(location(leaf) + '.phases.' + phase, { ...values, ...patch.values },
        { ...sources, ...patch.sources }, problems);
      for (const [key, value] of Object.entries(patch.values)) tokens[phase + '.' + key] = value;
    }
    const effects = [values.particles, values.environment, values.transition];
    return { id: leaf.slice(0, -5).replace('/', '-'), tokens, effects, media: layer?.media ?? [] };
  }
  merge([global]);
  merge([global, story]);
  merge([global, family]);
  for (const [key, chain] of paths) snapshot.themes[key] = merge(chain);
}

export function load({ read, snapshot, problems }: LoaderInput) {
  resolve(snapshot, read, problems, false);
}
