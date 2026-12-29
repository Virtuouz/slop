# Website contracts for #641

Issue 00 owns these exports. Change them here with fixtures and a passing consumer before depending on a new field. Pages use the server projection. Browser code takes only the needed fields, such as a share ID, a permitted poster or an attack ID. Never hydrate a record, a projection or a snapshot.

## From facts to a record

`wiki/lib/catalog.mjs` exports `catalog(options)` and `snapshot(catalog, options)`. The first reads the whole project, including gear, clips and reference entries. The original writer formats that result. The second makes a serializable snapshot and private wiki address inventory. The asset callbacks receive a relative name and bytes (`asset`) or an existing file (`mediaAsset`). The wiki CLI, refresh command, clip fetcher and existing project inputs remain in place.

`scripts/prepare.mjs` owns site input. It writes `.private/catalog.json`, `inventory.json`, `secrets.json` and the permitted static assets under `.private/assets/`. Only that assets directory becomes public. It calls the optional named export `load(input: LoaderInput)` from `src/features/media/resolve.ts` then `src/features/themes/resolve.ts`. Use `input.read('media/manifest.json')` or the equivalent theme path relative to site. Mutate only the corresponding map on `input.snapshot`. Use `input.problems.add(path, remedy)`. Resolve references and check rights, variants and inheritance before returning. Media and themes are keyed by record key. The entry for a public key must be Blind-safe. Issues 01, 04 and 05 own the final primitive, theme and media definitions respectively. Coordinate additions to the imported types with 00.

`src/data/index.ts` exports synchronous server-only `getSite(): Site`. It memoizes the current private snapshot. From any Astro frontmatter use the following pattern.

```ts
import { getSite } from '../data/index.ts';
import { href } from '../data/links.ts';
const site = getSite().project();
const boss = site.get('boss:aveline');
const phases = boss?.detail.phases;
const link = boss && href(boss.key, 'stats');
const family = site.all('tier').filter(r => r.detail.family === 'family:creeper');
```

The returned graph is frozen. Projections expose ordered `records`, `cards`, `search`, `clips`, `issues`, `themes`, `media`, `date`, `saved`, `minecraft`, `repository` and `release`. Use `get(key)` for a possibly missing record and `all(kind)` for a narrowed collection. Filter or copy arrays before sorting. A required reference belongs in the feature's `requires` list. A missing issue in a dated sample is a warning. Never derive availability or release from a closed issue.

### IDs, units and ownership

`src/contracts/data.ts` exports the exhaustive `kinds`, `tiers`, `levels`, `Entry<K>`, `Details`, `Key<K>`, `Share`, `Card`, `Link`, `Block`, `SearchDocument`, `Issue`, `Snapshot`, `Projection`, `Site`, `Release` and the constituent types. Narrow the entry by `kind` before reading `detail`. Source paths are for diagnostics. A record's `id` keeps underscores. Its `key` is kind, colon, ID. Never persist display text, paths or ordinal indexes.

| Collection | Stable key examples and detail |
| --- | --- |
| Utilities | `home:home`, `comparison:sizes`, `progression:order`, `progress:progress`, `changelog:changelog`, `search:search`, `surprises:surprises`, `404:404` |
| Indexes | `index:` plus bestiary, bosses, mobs, horrors, keywords, gear, weapons, armor, gems, sets, finding, items, world, biomes, guide, reference, mods, makers, settings, commands or development. The current places and events texts use `guide:places` and `guide:events`. |
| Encounter | `boss:aveline`, `follower:morwenna/nun_chain`, `family:creeper`, `tier:creeper/nether_star`. Tier bosses retain their tier key. Family tiers follow game order. `Fight` covers boss, follower and tier. |
| Equipment | `weapon:sword`, `part:straight_blade`, `effect:weapon/<id>`, `effect:armor/<id>`, `material:weapon/<id>`, `material:trim/<id>`, `rarity:weapon/<id>`, `rarity:armor/<id>`. Armor linings, sets, trims, spells and gems use their own kinds and registry IDs. `Equipment.data` keeps registry fields. Damage pairs give material name and damage points. Weapon kit paths are deferred. Named item recipes use the supplied assembly. `recipe` supports independent supplied recipes. |
| Reference | `keyword:<id>`, `item:<id>`, `biome:<short>`, `place:<id>`, `event:<id>`, `mod:<folder>`, `guide:<slug>`, `maker:<slug>`, `settings:slop_bosses`, `command:slop`. A plan with `example: true` is test data. Mod requirements follow Fabric's depends object. A settings row includes pattern, group, formatted display and each matched default with wildcard captures. Commands expose all ways and permission level. |
| Protected | `veil:v-<hex>` uses the original entry's checked, opaque share ID. Resolve by share inside the selected projection. Neither a URL nor a shared ID changes the level. |

Each entry has a title, summary, source, state, issue numbers, anchors, links, related keys, clip IDs and blocks. Blocks are data, never trusted HTML. Text, headings, code, lists, tables and reference directives are separate variants. Links have a label and either external HTTPS destination or key with optional fragment. Render them with escaping. Issue state is open, done or dropped. Its computed status also distinguishes work, waiting, planned and ready. Dates are ISO strings. Build and saved dates are UTC calendar dates. An absent optional property means unknown or unavailable. A zero remains a valid value.

`Encounter` keeps intended gate and order, implementation state, natural access and testing access separate. Gate trees use fact leaves with optional target, all, any or at_least with of. A slain title targets a family. Count it once. Stat units are explicit. Health, armor and damage are points, XP is experience, time is seconds, distance is blocks, a multiplier is a factor and a percent is out of 100. Model bounds are two XYZ corners in blocks from Creature.box. A model's file is the base-prefixed stem for JSON, PNG and optional _glow.png. Poster, clip and kit paths are relative to the base. Animation IDs are allowed names only. Model forms are appearances.

Phase IDs start at `phase-1`. Bounds are health shares from 1 to 0. Boss.java advances when the current share is at or below the next threshold plus 0.0001. Keep the original threshold for display. Empty phases means no supplied transitions. An absent attack phase list or form mapping is unknown. Never zip forms to phases. Attack IDs are local section IDs. Optional `watch:`, `response:` and `advice:` fields go directly after a boss or mob ability heading and support the same substitutions as its text. Clip IDs retain slash-separated release lookup, including tier overrides. A clip may have local video, a still alone or neither. Outdated is independent. Loot audiences are party and player. Counts are inclusive integers. Chance is a share per draw. A named weapon chance is conditional on the weapon roll.

## Safety, routing and search

`src/data/project.ts` exports `project(snapshot, level?)` and `freeze`. Readers normally call `getSite().project(level?)`. Blind is the default including on corruption. Guided permits explicitly guided entries and additional permitted forms. Complete includes publishable concealed material. Unused looks and excluded animations stay out. Existing spoiler fields, rare lands and secret issues require Complete. Ordinary rendering, metadata, links, preloads and indexing always start Blind. Project first, then select cards and search documents. Avoid browser data attributes containing sensitive names. An encoded veil contains only the lines of that reveal. Its handler writes text nodes and leaves the preference alone. Server-side Complete is for preparing those payloads and restricted indexes. Never put unencoded Complete data into static output. Treat this as spoiler protection in a public repository.

`src/data/links.ts` exports `base`, `proof`, `destination(key)` and `href(key, fragment?)`. Issue 03 supplies named `pathFor: RoutePolicy` in `src/features/navigation/routes.ts`. Return an address below the base with trailing slash, empty for home or 404.html for the error page. A fragment after the slash delegates to the owning page, which must render that ID. The policy must also import under Node 24. Use the veil key for a concealed address. Proof paths disappear when the policy lands. No aliases or redirects. Search documents carry key, title, text and optional fragment. Resolve in the selected projection. The shell keeps overview, stats, model, fight, attacks, loot, progression and lore anchors plus phase and ability IDs. Coordinate anchor changes here first.

## Providers and slots

`src/registry.ts` exports `registry(projection)`, `register(entries, records, release?)`, `required` and `context(record, projection)`. Each feature exports its default object from `src/features/<slug>/entry.ts`. Use `satisfies Feature` from `src/contracts/features.ts`. The issue number is the website sequence number. Slugs follow the build plan. Issue 19 registers both families and creeper. A feature with only tokens or loaders may register an empty provider list. The selector prefers an exact key over its kind or generic slot. Preference controls use distinct numeric order values. Same-target duplicates fail. Required keys must exist in the Blind view. For example issue 07 can supply this entry.

```ts
import type { Feature } from '../../contracts/features.ts';
import Stage from './Stage.astro';
export default {
  issue: 7,
  providers: [{ slot: 'stage', view: Stage, client: { file: 'launch.ts', when: 'click' } }],
} satisfies Feature;
```

A route provider uses `{route: 'family', view: FamilyPage}` or an exact key. A keyed local override uses `{slot:'decoration', key:'boss:aveline', view:Corruption}`. A component receives `Props<S>` for its slot. Route providers and general slots receive `Context` with record, projection and theme. `SiteProps` carries route key, safe title and description, theme and projection. `shell` orders header, preferences, search, main, footer. `home` orders opening, tiers, windows, combat, armory, world, development, invitation. `encounter` orders decoration, stage, dossier, observatory, phases, attacks, loot, interaction. The common fallback handles each unmatched slot. Use `registry(projection).select(slot, record)` for nested shared controls. The exports `Inputs`, `Stage`, `Dossier`, `Observatory`, `PhaseExplorer`, `AttackLibrary`, `Loot`, `TierExplorer`, `Family`, `Preview`, `IconId` and `Motion` define their full arguments. Icon IDs use collection/name. Scale is a positive factor with 1 for true size.

## Browser lifecycle

Client file names in entry.ts are local string literals. Export `mount(root, scope, signal)` per `Island` and optionally return a disposer. A view client starts on intersection. A click client starts on the first native button activation, including keyboard activation. Handle that intent in mount. Keep a usable static fallback. The dispatcher never serializes component props. On pagehide it cancels pending mounts and runs disposers. Restored pages mount again. Keep GSAP for cinematic sequences and use CSS for small transitions.

`src/contracts/events.ts` exports `Scope`, `Changes`, `Source`, `Detail<K>`, `emit(name, detail)` and `listen(name, scope, signal, receive)`. DOM names use slop: plus the typed event name. Each payload has record key, instance string and source user, restore, url or sync. Use one shared instance for synchronized controls on the same encounter. Independent previews need distinct instances. Phase and attack carry phaseId and attackId respectively, null to clear. Tier carries family and tier. Reveal carries open and level. Effects and fieldGuide carry enabled. User intent emits once. Receivers update without echo, stealing focus or repeating announcements. Start with first allowed phase, no selected attack, requested allowed tier or first available tier and closed veils. Keep focus on the control. Return it to the initiating control after closing an overlay.

09 owns the one document `Viewer`. Acquire with host, projected models, scope and AbortSignal. A new request supersedes the last, including pending work. A stale lease cannot affect the new one. `Lease.release` is idempotent. `pose` accepts model, optional animation, form and seconds. `seek` returns whether seconds were applied. `compare` takes projected models and a player toggle. `tween` takes a Camera with block target, radian angles, zoom factor and a duration in milliseconds, zero for still mode. `rear` toggles the back view. `inspect` takes an allowed bone index or null for the whole model.

`src/contracts/preferences.ts` exports storage, changed, defaults, parse, read, write, motion, apply and observe. Store one JSON Preferences object under slop.preferences.v1. Recent and defeated use slop.recent.v1 and slop.defeated.v1 with opaque share IDs. Defaults are Blind, effects on and field guide off. A failed write retains the choice in memory. System reduced motion, effects off or field guide each disable motion. Listen on document for slop:preferences with Preferences detail. Observe storage, media query and page restoration changes until aborted. Clear temporary reveals on change.

## Examples and integration

`src/contracts/fixtures.ts` exports records, protectedRecord, fixture, gates, fight, attacks, model, clips, issues, theme, media, blocks, props, changes, viewer, lease, mock, consume and sample. They exercise every record kind, the six media states, associations and unknowns. The mock is a strict TypeScript consumer, independent of sibling components. Use the same fixtures in early waves.

A default async export in `postbuild/*.mjs` runs after render and one in `checks/*.mjs` runs after common output validation. The argument provides dist, base, origin, projection, getSite, routes, privateDir and problems. Report independent errors through problems.add. Keep private reports under privateDir. Route entries carry key, output file, optional fragment and required anchors. Put Node tests in tests/**/*.test.mjs and Chromium specs in tests/**/*.spec.ts. Both are discovered automatically. Never edit the shared workflow or lock from a feature.

### Copyable invocations

Import fixtures in tests only. `fixture`, `records` and `fight` include hidden data for negative tests. `projection` and `slotProps` use Blind. `layout` is an example of all five Site props. Every row below has a checked invocation in `slotProps[slot]`. A question mark marks an optional prop.

| Slot | Inputs and example |
| --- | --- |
| header, preferences, search, main, footer | Context (record, theme, projection). Try `slotProps.header`. The route handler takes precedence over main. |
| opening, tiers, windows, combat, armory, world, development, invitation | Context for home, e.g. `slotProps.windows`. |
| decoration, interaction | Context for a fight, e.g. `slotProps.interaction`. A keyed replacement affects only that record. |
| stage | record (Fight), media, theme. Try `{ ...props.stage, media: media[4] }` for text alone. |
| dossier | record (Fight), sections (ordered anchor IDs without #), e.g. `['stats']`. |
| observatory | models, initialPose? (model ID with optional animation, form, seconds), scale. Try `{ models: [], scale: 1 }`. |
| phases | phases, activeId? such as `phase-1`. An empty array leaves the prose. |
| attacks | attacks, phaseId? such as `phase-1`. Omit to show all allowed attacks. |
| loot | groups (party and player), items (projected item entries). Try `props.loot`. Drop chances are fractions. |
| tierExplorer | families, initialFamily (family key), initialTier (tier name), mode. Try `props.tierExplorer` for home and `familyExplorer` for family. |
| family | family (entry), selectedTier? such as iron, theme. |
| preview | card, media?, icon? such as `base/back`. A card omits detail. |
| icon | id such as `base/back`, label? for meaningful graphics. |
| media | media, role such as hero. Select an allowed variant or fall back to text. |
| motion | effect such as still, theme. The separate Motion runtime input takes enabled, signal and root. |

The last six slots are selected by their parent. A nested client needs the same wrapper as Encounter. Supply a unique instance for repeated previews. Use the page's projection and the parent's selected record. For example, in Astro frontmatter and markup inside a fight view with Context props,

```astro
---
import type { Context, Props as SlotProps } from '../../contracts/features.ts';
import { base } from '../../data/links.ts';
import { registry } from '../../registry.ts';
type Props = Context;
const { record, projection } = Astro.props;
const [icon] = registry(projection).select('icon', record);
const input = { id: 'base/back', label: 'Back' } satisfies SlotProps<'icon'>;
---
{icon ? <div data-record={record.key} data-instance={icon.instance}
  data-client={icon.client && base + icon.client} data-when={icon.when}>
  <icon.View {...input} />
</div> : 'Back'}
```

### Event and ID examples

`island` in fixtures.ts implements mount, scoped listening and disposal. `useViewer` exercises all lease operations, including release after cancellation. These are complete payload examples inside mount. Choose the event for the action. A restored preference uses restore, navigation uses url and synchronized state uses sync.

```ts
import { emit, listen } from '../../contracts/events.ts';
import { read, write } from '../../contracts/preferences.ts';
import type { Island } from '../../contracts/features.ts';
export const mount: Island['mount'] = (root, scope, signal) => {
  const origin = { ...scope, source: 'user' as const };
  listen('attack', scope, signal, d => { root.dataset.attack = d.attackId ?? ''; });
  const actions = {
    phase: () => emit('phase', { ...origin, phaseId: 'phase-1' }),
    attack: () => emit('attack', { ...origin, attackId: 'swing' }),
    tier: () => emit('tier', { ...origin, family: 'family:demo', tier: 'iron' }),
    reveal: () => emit('reveal', { ...origin, open: true, level: read().level }),
    effects: () => emit('effects', { ...origin, enabled: false }),
    fieldGuide: () => {
      write({ ...read(), fieldGuide: true });
      emit('fieldGuide', { ...origin, enabled: true });
    },
  };
  for (const [name, action] of Object.entries(actions))
    root.querySelector('[data-action="' + name + '"]')?.addEventListener('click', action, { signal });
};
```

Call `observe(signal)` once per document from the preference owner. Scoped events alone never persist choices. A sample scope is `{ record: 'boss:demo', instance: 'v-boss' }`. Instance is an opaque string shared by all eight encounter positions. Elsewhere the dispatcher uses the share, slot and local index. Never parse it. Model `figure`, animation `idle`, phase `phase-1`, attack `swing` and clip `still` are associated in the fixture. Tier names in order are leather, gold, iron, diamond, netherite and nether_star. Use `projection.all(kind)[0]` to exercise any kind and `projection.get('veil:v-123abc')` for the concealed event.
