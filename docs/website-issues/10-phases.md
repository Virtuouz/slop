# 10 · Use the health bar to study a phase

## Why

A player who knows when the fight changed should be able to go straight to the attacks and warnings that changed with it. See [the design, §§6–7 and 10](../website-design.md).

## Where it lives

Own `site/src/features/phases/` with `entry.ts`, `PhaseExplorer.astro`, `PhaseNotes.astro`, `phases.css`, `select.ts`, `sync.ts` and `site/checks/phases.mjs`. Inspect `wiki/lib/{facts,site}.mjs`, `wiki/texts/bosses/aveline.md`, `wiki/facts/bosses.json` and `mods/bosses/src/main/resources/data/slop_bosses/boss_fight/`. Consume the projected PhaseExplorer(phases, activeId) from 00, including associations and boundaries. Start after 01–06 against fixtures for 08, 09 and 11.

## Build

1. Draw a horizontal bar from full to depleted health with segment widths from the actual thresholds. Label every stage with a readable name and health interval. Respect the game's exact boundary behavior and preserve precision. Put narrow targets in a separate row of full-size controls on phones. Use text and a marker as well as color. Do not suggest this tracks live health.
2. Render the advice, warnings and movement differences in plain HTML with internal links. Enhance the selector as one labeled choice group with arrow keys, visible focus, click and touch. A direct phase link restores a permitted selection. Keep all permitted notes readable without scripts. For no phases or a single phase render the advice alone. Never invent an equal split for unknown health ranges.
3. On selection use 00’s scoped event once to update the selected marker, advice, attack filter, allowed footage or pose, and 04’s local effect state. 09 only updates an already requested viewer. Otherwise update the still. Resolve a phase from a model only when explicitly mapped. Aveline has separately named growth forms. Their array positions do not determine combat stages.
4. Support 18’s reversible cracking and separation via the encounter slot. Keep health and warning text still. Cancel stale transitions, prevent feedback between controls and announce a single concise summary. An unavailable mapping leaves the reader with text. Exclude hidden transformations before calculating visible labels or linking to related content.

## Islands

PhaseNotes, bar and fallback links are static at 0 KB. Selector hydrates on view up to 3 KB gzip. Synchronization hydrates on view up to 2 KB. Use CSS for the marker and honor 06’s still mode.

## Done when

- [ ] `npm --prefix site run verify` changes a threshold in fixtures and compares the bar with 08. Test exact boundaries, missing associations, hidden stages, rapid forward/back selection, two instances on one page and no viewer. Verify the final attacks and advice match and no unsolicited model loads.
- [ ] Inspect and attach desktop and phone pictures of each Aveline selection, a narrow segment, focused keyboard control and a text-only fight. Confirm stable layout with effects on and off.
