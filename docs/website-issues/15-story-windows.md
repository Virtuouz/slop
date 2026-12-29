# 15 · Frame the story bosses as cathedral windows

## Why

“Some horrors have names.” Give each encounter a distinct silhouette while keeping a discovery secret even for someone using a screen reader. See [§§4.03, 7, 9 and 11](../website-design.md). Start after 00–06. Use fixture themes while 18 and 20 are in progress.

## Where it lives

Own `site/src/features/windows/` with `entry.ts`, `Windows.astro`, `Portrait.astro`, `tracery.svg`, `windows.css`, `selection.ts` and `site/checks/windows.mjs`. Fill Home's third slot. Port the boss card selection and veils in `wiki/lib/{site,spoilers}.mjs`. Consume getSite() projections over `wiki/texts/bosses/`, `wiki/spoilers.json`, issue states and boss looks. Use 01 primitives, 04 themes, 05 crops, 06 transitions and href().

## Build

1. Cut tall pointed arches into a dark gallery. Align crests, names, titles and encounter status along common lines. Separate development from how to meet an encounter. Keep related transformations with their parent where disclosure would itself spoil the fight.
2. Use Aveline's approved portrait crop. In the other arches use permitted actual model stills lit by the family or boss accent, crest or plain type as available. Let a media-poor record occupy a complete window. Use no painted substitutes, viewer instances or autoplay video.
3. On focus or hover expand one portrait within reserved space. Let the neighbors recede without disabling their links. Tint the stone and animate only the active environment. Restore on blur or Escape. On touch use a separate preview control and a direct encounter link. Stack arches on narrow screens without hiding titles.
4. Carry the permitted picture into the matching Stage using 06's shared identity. A veiled window has neutral tracery, generic text and deliberate reveal through 00. Do not fetch identifying images or include hidden names, theme classes, links or counts that give away a transformation. Clear selections when visibility drops.

## Islands

Windows, Portrait, masks, links, CSS focus and hover are static (0 KB). Touch preview and selection clearing hydrate on click ≤3 KB gzip. Reveal and transitions use 00 and 06. Without scripts keep permitted links and neutral veils.

## Done when

- [ ] Exercise every §11 media combination, long titles, one and many bosses, keyboard traversal, tap preview, back navigation and reduced motion.
- [ ] Inspect network, markup, accessible names and shared transition IDs before and after a reveal. Verify an issue status change reaches its portrait.
- [ ] Review desktop and phone pictures of the whole gallery, expanded Aveline, a model-only arch and a hidden entry. Attach the transition into 18 and check for clipping or a flash of another portrait.
