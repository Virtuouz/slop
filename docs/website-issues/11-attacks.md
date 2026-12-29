# 11 · Keep an attack in view while studying its timing

## Why

Let someone find Pendulum, watch both passes and read the response without losing their place. The same component must work when a creature has only one known move. See [the design, §§6, 11 and 14](../website-design.md).

## Where it lives

Own `site/src/features/attacks/` with `entry.ts`, `AttackLibrary.astro`, `AttackEntry.astro`, `Demonstration.astro`, `attacks.css`, `filter.ts`, `select.ts`, `play.ts` and `site/checks/attacks.mjs`. Port the attack and clip presentation from `wiki/lib/site.mjs` and `wiki/site/page.js`. Inspect `wiki/lib/{texts,clips}.mjs`, `wiki/texts/{bosses,mobs}/` and `wiki/clips/`. Use 00’s AttackLibrary(attacks, phaseId) and 05’s resolved media only. Start after 01–06 with fixtures for 09 and 10.

## Build

- Keep the list in document order beside a sticky, sized demonstration panel below the navigation bars. Preserve the scroll position and focus of the chosen move. On phones expand the chosen entry with the same panel beside its instructions in reading order. Use stable attack anchors, linkable without scripts.
- Add a labeled local text search and combinable filters for phase, solo or multiplayer, type, weapon and footage. Build options only from permitted, verified tags. A move may span several phases. Leave unclassified entries discoverable without assigning guesswork. Display a result count, clear controls and a useful empty state. Accept 10’s phase changes without resetting unrelated filters. If the selection disappears stop its media and clearly identify the new state.
- Present telegraph and reaction under “What to watch for” and “How to respond” when 00 supplies those text fields. Preserve existing single-paragraph tactics when absent. Never infer advice by splitting sentences. For Pendulum check the outward and returning blade against the existing entry and the design. Any missing editorial split goes to the encounter text owner through the existing wiki process.
- Resolve by subject and move ID, respecting tier overrides. Keep a poster until requested. Prefer verified gameplay where available, offer 09’s matching 3D animation and slow motion for both, with replay and normal speed. Never equate a shared animation name with a shared attack. Respect stale footage warnings. Fall back to animation, still or prose on missing media or load failure. Reserve no dead viewer when combat is unwritten.
- Switch the subject in the same panel. Cancel stale loads, stop old audio and video, release 09 when leaving 3D and pause off screen. Do not autoplay while filtering. Exclude concealed entries from counts, filters and assets.

## Islands

AttackEntry, list, anchors, native disclosures and posters are static at 0 KB. Filters hydrate on view up to 5 KB gzip, selection on view up to 3 KB and playback controls on click up to 4 KB. The only deferred 3D import is 09’s.

## Done when

- [ ] `npm --prefix site run verify` adds a valid clip to the same fixture via 05 and rebuilds. Its filter, poster and playback appear without a page change. Test missing video, stale clip, blocked WebGL, empty results, phase changes and an attack with text alone.
- [ ] Inspect and attach wide and phone captures of a long list, selected Pendulum, slow playback, a missing clip and an expanded entry. Follow an anchor with scripts off and use keyboard alone to filter and replay.
