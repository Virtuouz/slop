// Small synthetic inputs. Exhaustive maps make a new variant a compile-time decision.
import type { Attack, Block, Clip, Encounter, Entry, Gate, Issue, Kind, Media, Model, Snapshot, Theme } from './data.ts';
import { kinds, tiers } from './data.ts';
import type { Changes, Lease, Viewer } from './events.ts';
import type { Context, Feature, Inputs, Slot, Props } from './features.ts';
import { project } from '../data/project.ts';
import { emit, listen } from './events.ts';
import type { Island, SiteProps } from './features.ts';
import { defaults } from './preferences.ts';

export const gates = [
  { fact: 'demo:start' }, { all: [{ fact: 'demo:a' }] }, { any: [{ fact: 'demo:b' }] },
  { at_least: 1, of: [{ fact: 'demo:c', target: 'family:demo' }] },
] satisfies Gate[];
export const model: Model = {
  id: 'figure', name: 'Figure', bounds: [[-1, 0, -1], [1, 3, 1]], unit: 'blocks',
  forms: ['First', 'Second'], animations: [{ id: 'idle', seconds: 2 }],
  file: 'models/demo', poster: 'pictures/demo.png', glow: false, look: { scale: 1 },
};
export const attacks: Attack[] = [
  { id: 'swing', name: 'Swing', visibility: 'blind', text: 'Moves in an arc.', watch: 'Raised arm.',
    response: 'Step back.', advice: 'Wait.', animation: 'idle', model: 'figure', phases: ['phase-1'],
    players: [1, 2], clipId: 'still', chips: [['Warning', '1 s']] },
  { id: 'dash', name: 'Dash', visibility: 'guided', text: 'A fast step.', chips: [] },
  { id: 'hidden', name: 'Secret move', visibility: 'complete', text: 'Protected answer', chips: [] },
];
export const fight: Encounter = {
  followers: [], models: [model], order: ['family:demo'], gate: gates[3], implementation: 'work',
  natural: 'unavailable', test: 'command', stats: [{ id: 'health', value: 50, unit: 'health' }],
  phases: [{ id: 'phase-1', upper: 1, lower: 0.4, attackIds: ['swing'], form: 'First' },
    { id: 'phase-2', upper: 0.4, lower: 0 }], attacks,
  loot: [{ audience: 'party', entries: [{ item: 'demo', chance: 1, min: 1, max: 3 }] },
    { audience: 'player', entries: [{ item: 'gear', chance: 0.5, min: 1, max: 1, requires: 'example' }] }],
};
const kit = { data: { weight: 3 } };
const row = { id: 'limit', key: 'limit', text: 'How many.', secret: false };
const details = {
  home: null, index: null, comparison: null, progress: null, progression: null, changelog: null,
  surprises: null, search: null, '404': null, veil: null,
  boss: { ...fight, followers: ['follower:demo'] }, tier: { ...fight, tier: 'iron', family: 'family:demo', natural: 'world' },
  follower: { ...fight, boss: 'boss:demo', models: [], phases: [], attacks: [], test: 'unknown', natural: 'unknown' },
  family: { tiers: ['tier:demo'] }, keyword: { category: 'prefix', mobs: [] },
  weapon: { ...kit, damage: [['Example', 12]], blades: ['demo'], handles: [] }, armor: kit, trim: kit, part: kit,
  effect: kit, spell: kit, rarity: kit, material: kit, set: { ...kit, models: [model], bonuses: [{ pieces: 2, text: 'Bonus' }] },
  gem: { ...kit, slots: ['head'] }, item: { category: 'Key' }, recipe: { ingredients: ['demo'], result: 'example' },
  biome: { facts: [['Weather', ['Rain']]], rare: false, colors: [['sky', '#ffffff']] },
  place: { example: true, plan: { seed: 1 } }, event: { sourceId: 'demo' },
  mod: { requires: { minecraft: '*' }, release: { status: 'released', version: '1', url: 'https://example.org/' } },
  guide: { topic: 'start' }, maker: { topic: 'test' },
  settings: { name: 'demo', owner: 'server', entries: [{ ...row, group: 'limits', defaults: [{ stars: [], value: 3 }], display: '3' }] },
  command: { entries: [{ ...row, level: 2, permission: 'Operators', ways: ['limit <value>'] }] },
} satisfies { [K in Kind]: Entry<K>['detail'] };
export const blocks: Block[] = [
  { type: 'text', text: 'Example' }, { type: 'heading', text: 'More' }, { type: 'code', text: 'x()' },
  { type: 'table', rows: [['Value'], ['3']] }, { type: 'list', items: ['One'] },
  { type: 'reference', tag: 'place', argument: 'demo' },
];
function example<K extends Kind>(kind: K): Entry<K> {
  return {
    kind, key: kind + ':demo', id: 'demo', share: 'v-' + kind, title: kind, state: 'work', visibility: 'blind',
    summary: 'Example', source: 'fixture', blocks, links: [{ label: 'Home', key: 'home:demo' }, { label: 'More', external: 'https://example.org/' }],
    related: [], anchors: kind === 'boss' ? attacks.map(a => a.id) : [], issues: [1], clips: [], detail: details[kind],
  } as unknown as Entry<K>;
}
export const records = kinds.map(kind => example(kind));
export const protectedRecord: Entry<'event'> = {
  ...example('event'), id: 'secret', key: 'event:secret', share: 'v-123abc', title: 'Private event',
  visibility: 'complete', clips: ['video'],
};
export const clips: Clip[] = (['video', 'still', 'missing'] as const).map(state => ({
  id: state, state, width: 100, height: 80, filmed: '2026-01-01', fingerprint: 'abc', outdated: state === 'still',
  video: state === 'video' ? 'clips/a.mp4' : undefined, still: state === 'missing' ? undefined : 'clips/a.webp',
}));
export const issues: Issue[] = (['work', 'ready', 'planned', 'waiting', 'done', 'dropped'] as const).map((status, i) => ({
  number: i + 1, title: 'Example ' + i, labels: ['area:wiki'], url: 'https://example.org/' + i,
  state: status === 'done' || status === 'dropped' ? status : 'open', status, visibility: i ? 'complete' : 'blind',
}));
export const theme: Theme = { id: 'demo', tokens: { ink: '#111316' }, media: [], effects: [] };
export const media: Media[] = (['both', 'model', 'art', 'animation', 'text', 'hidden'] as const).map(state => ({
  id: state, state, variants: state === 'art' || state === 'both' ?
    [{ role: 'hero', url: 'pictures/a.webp', width: 100, height: 80, mime: 'image/webp', alt: 'A figure' }] : [],
}));
export const fixture: Snapshot = {
  date: '2026-01-01', saved: '2025-12-31', repository: 'demo/project', minecraft: 'demo', release: { status: 'unknown' },
  records: [...records, protectedRecord], clips, issues, themes: { 'boss:demo': theme }, media: { 'boss:demo': media[0] },
};
export const projection = project(fixture);
const boss = projection.all('boss')[0], family = projection.all('family')[0];
const home = { record: projection.all('home')[0], theme, projection };
const encounter = { record: boss, theme, projection };
export const layout: SiteProps = {
  route: boss.key, title: boss.title, description: boss.summary, theme, projection,
};
export const props: Inputs = {
  stage: { record: boss, media: media[0], theme }, dossier: { record: boss, sections: ['stats'] },
  observatory: { models: boss.detail.models, initialPose: { model: model.id }, scale: 1 },
  phases: { phases: boss.detail.phases, activeId: 'phase-1' }, attacks: { attacks: boss.detail.attacks, phaseId: 'phase-1' },
  loot: { groups: boss.detail.loot, items: [example('item')] },
  tierExplorer: { families: [family], initialFamily: family.key, initialTier: tiers[2], mode: 'home' },
  family: { family, selectedTier: 'iron', theme }, preview: { card: projection.cards.find(c => c.key === boss.key)!, media: media[0], icon: 'base/back' }, icon: { id: 'base/back' },
  motion: { theme, effect: 'still' }, media: { media: media[0], role: 'hero' },
};
export const changes: Changes = {
  phase: { phaseId: 'phase-1' }, attack: { attackId: 'swing' }, tier: { family: family.key, tier: 'iron' },
  reveal: { open: true, level: defaults.level }, effects: { enabled: true }, fieldGuide: { enabled: false },
};
const noop = () => {};
export const lease: Lease = { release: noop, pose: noop, seek: () => false, compare: noop, tween: async () => {}, rear: noop, inspect: noop };
export const viewer: Viewer = { acquire: async () => lease };
export const mock = {
  issue: 7, requires: [boss.key], providers: [
    { slot: 'stage', view: ({ record }) => record.detail.models },
    { slot: 'stage', key: boss.key, view: ({ theme }) => theme.id, client: { file: 'launch.ts', when: 'click' } },
    { route: 'boss', view: ({ projection }: Context) => projection.all('tier').map(t => t.detail.family) },
  ],
} satisfies Feature;
export function consume<S extends Slot>(slot: S, input: Props<S>) { return { slot, input }; }
export const sample = consume('stage', props.stage);

// Adding a slot must also add a complete invocation here.
export const slotProps = {
  ...props, header: home, preferences: home, search: home, main: home, footer: home,
  opening: home, tiers: home, windows: home, combat: home, armory: home,
  world: home, development: home, invitation: home,
  decoration: encounter, interaction: encounter,
} satisfies { [S in Slot]: Props<S> };
export const familyExplorer: Inputs['tierExplorer'] = { ...props.tierExplorer, mode: 'family' };
export const island: Island = {
  mount(root, scope, signal) {
    listen('phase', scope, signal, ({ phaseId }) => { root.dataset.phase = phaseId ?? ''; });
    root.addEventListener('click', () => {
      emit('phase', { ...scope, source: 'user', ...changes.phase });
    }, { signal });
    return () => { delete root.dataset.phase; };
  },
};
export async function useViewer(api: Viewer, host: HTMLElement, signal: AbortSignal) {
  const handle = await api.acquire(host, props.observatory.models, { record: boss.key, instance: boss.share }, signal);
  try {
    if (signal.aborted) return;
    handle.pose({ model: model.id, animation: 'idle', form: 'First', seconds: 0 });
    handle.seek(1);
    handle.compare(props.observatory.models, true);
    handle.rear(false);
    handle.inspect(null);
    await handle.tween({ target: [0, 1, 0], yaw: 0, pitch: 0, zoom: 1 }, 0);
  } finally { handle.release(); }
}
