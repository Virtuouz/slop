# 17 · Browse the Bestiary without giving away a fight

## Why

A visitor looking for a particular enemy should know whether to look under a name, a family or the great horrors. A newcomer should be able to browse all three without learning a secret. Follow [§§3, 5, 8–9 and 14](../website-design.md).

## Where it lives

Own `site/src/features/bestiary/` with `entry.ts`, `Bestiary.astro`, `StoryShelf.astro`, `FamilyShelf.astro`, `Horrors.astro`, `browse.css`, `filters.ts` and `site/checks/bestiary.mjs`. Supply the Bestiary landing and the three branch indexes under 03's table. Detail pages belong to encounter features. Port bossCards, familySections and the form links from `wiki/lib/site.mjs`. Use 00's getSite() for the projections of `wiki/texts/{bosses,mobs}/`, `wiki/texts/pages/{tiers,order}.md`, facts, issue states, clip availability and `wiki/spoilers.json`. Start after 00–06, alongside other prototype pages.

## Build

1. Put named jumps at the top. Give the story shelf large portraits with a crest and a short identification line. Use narrower strips for families, with an ordered progression of real tier stills. Set the two boss tiers side by side per family in Great Horrors. Drive membership by boss classification in the facts. Use the same tier destination from either shelf. Link out to comparison and progression when registered.
2. Use 01's card and badge props, 04's resolved colors and 05's posters. Preserve the illustration identity for 06 on the way to a Stage. Only Aveline has an approved painting. Apply §11 to every tile, keeping text-only entries browsable. Never mount a viewer on an index.
3. Let readers narrow by permitted name, family, tier and how the creature can be met. Offer a clear reset and an announced empty state. Keep development status distinct from a world encounter, requirement or test command. Keep anchors and back navigation usable after filtering.
4. Project before matching, counting, sorting and preloading. Neutral veils have a deliberate local reveal, no secret autocomplete, no distinguishing silhouette and no hidden transformation in a family total. On a downgrade discard old matches, clear protected pictures and restore a safe focus target. Use 00's default before 38.

## Islands

Bestiary, StoryShelf, FamilyShelf, Horrors and card links are static, 0 KB. Filters hydrate on view ≤6 KB gzip. Leave all permitted directories visible with scripts off. The shared reveal is charged once to 00.

## Done when

- [ ] Follow Aveline, Celophane and both Creeper bosses from the indexes into their prototype pages. Check canonical keys, direct fragments and back navigation. Changing one form or its availability in a fixture updates each listing.
- [ ] Check every visibility projection, an empty result, a changed preference, blocked images, long names, touch and keyboard-only use. Probe HTML, accessible names and requests for hidden terms.
- [ ] Inspect and attach desktop and portrait phone pictures of all shelves, a filtered pair, a focused card and a veiled encounter. Include this route in the prototype review before 21–42.
