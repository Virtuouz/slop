# 38 · Choose how much the Bestiary reveals

## Why

A player may want encounter advice and still want to discover a transformation in the game. Carry that choice from the first thumbnail through to the last related link. See [the design, §§1 and 9](../website-design.md).

## Where it lives

- Own `site/src/features/spoilers/` — `entry.ts`, `Levels.astro`, `Reveal.astro`, `spoilers.css`, `levels.ts`, `reveal.ts` — and `site/checks/spoilers.mjs`.
- Port the deliberate reveal interaction in `wiki/site/page.js`. Use 00’s visibility projections, opaque addresses, preference hook and leak checks based on `wiki/lib/{spoilers,site}.mjs`, `wiki/spoilers.json` and `spoiler` fields in `wiki/texts/`. Keep the classification and data shapes in 00.
- Start after prototype approval with those contracts and 00’s preference slot in 03’s bar. Use fixtures for 31–37, then rerun with their actual output.

## Build

1. Fill 00’s preference slot and supply the Surprises directory at 03’s veil index. Leave concealed detail routes with their page owners. Offer a labelled radio group with short examples that disclose no names. Blind hides hidden encounters, transformations and major reveals. Guided gives permitted encounter help while veiling major surprises. Complete opens all publishable material. Never include unused looks excluded by the existing KEPT rules. Use Blind on first visit, invalid preferences or storage failure. Remember an explicit choice locally where possible.
2. A single “Show it” action opens just that veil, keeps focus in context and leaves the saved level unchanged. Offer a return to the veil. A link or shared comparison cannot raise the level.
3. Apply changes through 00’s hook before painting new content. On downgrade clear local reveals, old media and live announcements, refresh the projected view and invalidate stale work. Test back/forward restoration and other tabs. Cover menus, recents, cards, comparisons, progression, search, related entries, phases, attack controls, loot, issues and reference. Keep shared link previews, public titles and static metadata safe even for Complete readers.

## Islands

Directory, safe shells and teasers are static (0 KB). Level controls hydrate on view (5 KB gzip). Single reveals use 00’s existing click handler (3 KB gzip counted in 00). Restoring the veil hydrates on click (2 KB gzip). Use 00’s existing early preference handling. Without JavaScript retain the safe documentation and explain the veil.

## Done when

- [ ] Run `npm --prefix site run verify` with this feature registered. Attach inspected captures and measured script sizes to the review.
- [ ] Exercise all three levels on direct arrival, reload and downgrade. Check visible text, accessible names, browser find, titles, alt text, URLs, thumbnails, network requests and search snippets before revealing.
- [ ] Introduce a forbidden issue title and verify a deliberately leaked name fails the build. Verify a keyboard reveal is local and a failed payload leaves a usable teaser.
- [ ] Inspect matching desktop and portrait pictures of one gallery, progression branch and related panel across all levels. Check the veil does not expose the shape underneath.
