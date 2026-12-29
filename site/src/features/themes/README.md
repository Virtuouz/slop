# Encounter themes

Preparation calls `load` after media. It reads only paths derived from the shared snapshot.
Use `getSite().project().themes[record.key]` in server code. A missing theme leaves the
plain shell intact. Never serialize the private map. Visibility belongs to the record.
The projection omits concealed keys and gives veils no theme.

## Authoring

Paths below are relative to `src/themes/`. The filename determines the only legal chain.
Each file is a JSON object with a required `id`. The three required roots use
`global`, `story` and `family`. Other files use the exact record key.

| Target | Chain after global.json | Example id |
| --- | --- | --- |
| Story | template/story.json → boss/<id>.json | boss:aveline |
| Family and ordinary tiers | template/family.json → family/<singular>.json | family:creeper |
| Top two tiers | family chain → boss/<singular>-netherite.json or boss/<singular>-nether-star.json | tier:creeper/nether_star |

Use the catalog spelling, including underscores in story IDs. The resolver follows
the tier's family link and checks membership and visibility in both directions.
No explicit parent, level, spoiler switch, availability flag, text or CSS is accepted.
This makes cycles impossible. Missing individual files inherit during migration.
The verification hook scans for extra files and duplicate JSON keys. With
`SLOP_RELEASE=1` every family and boss must have a file, including concealed bosses.

Each group merges one field at a time. Omit fields to inherit. Global defines every
visual field. `none` removes an inherited ornament and `still` disables an effect.
The following local names are the allowlist. Consumers map them to local components
or artwork when available. They are never paths or SVG markup.

| Group | Field | Values |
| --- | --- | --- |
| atmosphere | particles | still, ash, embers, stars |
| | environment | still, ruined-throne, furnace, starfield |
| | transition | still, ash-dissolve, fade |
| ornamentation | crest | none, broken-circlet, furnace |
| | border | none, engraved, fractured-enamel, basalt |
| | divider | none, blade, stone, torn-banner |
| hero | alignment | left, center, right |

`media` is an optional array of unique local role names from the current record's
permitted Media.variants, e.g. `["desktop", "portrait", "model"]`. Use lowercase
letters, digits, hyphens and underscores starting with a letter. A media choice
belongs to that record only. Ordinary tiers share the family theme. Look up the
permitted variant in the projection for the current subject and take the focal point
and address from 05. Missing roles or hidden media cannot be referenced.

`phases` maps actual boss phase IDs to partial visual groups (including colors).
Phase overrides apply last. No nested phases, IDs or media in a phase.

## Colors and rendering

Use `#RRGGBB` or `#RRGGBBAA` in `colors`. Always paint a solid background or
surface behind text over artwork, including the focus margin. Both and focusBase
require six digits. Keep type and controls out of decorative gradients.

| Fields | CSS properties in the same order |
| --- | --- |
| background, surface, primary, muted | --canvas, --surface, --copy, --support |
| heading, boundary, control | --theme-heading, --border, --raised |
| action, onAction, link, linkHover | --accent, --on-accent, --link, --link-hover |
| hover, selected, focus, focusBase | --hover, --selected, --focus, --focus-base |
| accent, secondary, glow (decoration only) | --theme-accent, --secondary, --glow |

Use primary for control labels. Paint control, hover or selected directly over the
backing. Use onAction over action, link or linkHover fills. Pair focus with focusBase
for an outer ring. Mark selection with shape or underlining too. Contrast uses the
composited sRGB channels before linearization, with 4.5:1 for normal copy and 3:1
for large headings, boundaries and focus. Reserve heading for large type only.

Call `themeCSS(theme)` in server frontmatter once per distinct projected theme and
put the returned rules in a static style element. Set `data-theme={theme.id}` on each
root and `data-phase` on the same element for phase selection. No client code ships.
Non-color fields use their own names with a double dash except ornamentation.border
which becomes `--theme-border`. Read base values from `theme.tokens[field]` and
phase values from `theme.tokens[phaseId + '.' + field] ?? theme.tokens[field]`.
06 gets particles, environment and transition in that order in `theme.effects`.

## Worked examples

In `boss/aveline.json` try

```json
{
  "id": "boss:aveline",
  "atmosphere": { "particles": "embers" },
  "colors": { "accent": "#A63329" },
  "phases": { "phase-2": { "colors": { "glow": "#FF9669" } } }
}
```

The root is `boss-aveline`. Its left alignment and blade divider survive.
Effects are `["embers","still","still"]`. The root sets `--theme-accent:#A63329`
and the phase-2 selector changes only `--glow` to `#FF9669`.

For a family and its two boss files, use these objects in order in
`family/creeper.json`, `boss/creeper-netherite.json` and `boss/creeper-nether-star.json`.

```json
{"id":"family:creeper","colors":{"accent":"#306781"}}
```
```json
{"id":"tier:creeper/netherite","colors":{"accent":"#552211"}}
```
```json
{"id":"tier:creeper/nether_star","ornamentation":{"divider":"none"}}
```

Leather uses `family-creeper`, #306781 and stone. `boss-creeper-netherite`
gets #552211 and stone. `boss-creeper-nether-star` keeps #306781 and drops the divider.
Run verification to compare the same projected figures in two test palettes under
`build/review/themes/`. These are in-memory examples for the feature owners.

