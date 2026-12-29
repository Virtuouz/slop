import type { LoaderInput } from '../../contracts/features.ts';

export const colors = [
  'background', 'surface', 'primary', 'muted', 'heading', 'boundary',
  'action', 'onAction', 'link', 'linkHover', 'focusBase',
  'control', 'hover', 'selected', 'focus', 'accent', 'secondary', 'glow',
] as const;
export const choices = {
  particles: ['still', 'ash', 'embers', 'stars'],
  environment: ['still', 'ruined-throne', 'furnace', 'starfield'],
  transition: ['still', 'ash-dissolve', 'fade'],
  crest: ['none', 'broken-circlet', 'furnace'],
  border: ['none', 'engraved', 'fractured-enamel', 'basalt'],
  divider: ['none', 'blade', 'stone', 'torn-banner'],
  alignment: ['left', 'center', 'right'],
} as const;
const groups = {
  colors, atmosphere: ['particles', 'environment', 'transition'],
  ornamentation: ['crest', 'border', 'divider'], hero: ['alignment'],
} as const;
export type Color = typeof colors[number];
type Choice = keyof typeof choices;
export type Values = Record<Color, string> & { [K in Choice]: typeof choices[K][number] };
export type Sources = Partial<Record<keyof Values, string>>;
export type Problems = LoaderInput['problems'];
type Patch = { values: Partial<Values>; sources: Sources };
export interface Layer extends Patch {
  phases: Map<string, Patch>;
  media: string[];
}
export const fields = [...colors, ...Object.keys(choices) as Choice[]];
const object = (v: unknown): v is Record<string, unknown> =>
  !!v && typeof v === 'object' && !Array.isArray(v);

export function parseLayer(input: unknown, file: string, id: string, phaseIds: string[],
  roles: string[], problems: Problems): Layer {
  const error = (path: string, message: string) => problems.add(file + path, message);
  function patch(data: Record<string, unknown>, prefix: string): Patch {
    const values: Partial<Values> = {}, sources: Sources = {};
    for (const [group, entries] of Object.entries(data)) {
      if (!prefix && ['id', 'media', 'phases'].includes(group)) continue;
      const path = prefix + '.' + group;
      if (!Object.hasOwn(groups, group)) {
        error(path, 'remove unknown field (parents and levels are fixed by the catalog)');
        continue;
      }
      if (!object(entries)) {
        error(path, 'supply an object');
        continue;
      }
      const keys: readonly string[] = groups[group as keyof typeof groups];
      for (const [name, value] of Object.entries(entries)) {
        const at = path + '.' + name;
        if (!keys.includes(name)) {
          error(at, 'use ' + keys.join(', '));
          continue;
        }
        const options: readonly string[] | undefined = choices[name as Choice];
        const solid = name === 'background' || name === 'surface' || name === 'focusBase';
        const hex = solid ? /^#[\da-f]{6}$/i : /^#[\da-f]{6}([\da-f]{2})?$/i;
        if (typeof value !== 'string' || !(options ? options.includes(value) : hex.test(value))) {
          error(at, 'use ' + (options?.join(', ') ?? (solid ? 'solid #RRGGBB' : '#RRGGBB or #RRGGBBAA')));
          continue;
        }
        Object.assign(values, { [name]: value });
        sources[name as keyof Values] = file + at;
      }
    }
    return { values, sources };
  }
  const data = object(input) ? input : {};
  if (data.id !== id) error('.id', 'set id to ' + id);
  const layer: Layer = { ...patch(data, ''), phases: new Map(), media: [] };
  if ('phases' in data) {
    if (!object(data.phases)) error('.phases', 'supply a phase map');
    else for (const [phase, change] of Object.entries(data.phases)) {
      const at = '.phases.' + phase;
      if (!/^phase-[1-9]\d*$/.test(phase) || !phaseIds.includes(phase) || !object(change)) {
        error(at, 'supply overrides for a known boss phase');
      } else layer.phases.set(phase, patch(change, at));
    }
  }
  if ('media' in data) {
    if (!Array.isArray(data.media)) error('.media', 'list local media roles');
    else for (const [i, role] of data.media.entries()) {
      if (typeof role !== 'string' || !/^[a-z][a-z0-9_-]*$/.test(role) ||
          !roles.includes(role) || layer.media.includes(role)) {
        error('.media.' + i, 'choose a unique permitted role for ' + id);
      } else layer.media.push(role);
    }
  }
  return layer;
}
