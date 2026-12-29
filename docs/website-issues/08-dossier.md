# 08 · Make the Dossier quick to read

## Why

A prerequisite describes an intended journey. A spawn egg says little about meeting the boss on that journey. Show both plainly alongside the numbers. See [the design, §§5, 9 and 14](../website-design.md).

## Where it lives

Own `site/src/features/dossier/` with `entry.ts`, `Dossier.astro`, `QuickReference.astro`, `Access.astro`, `EncounterNav.astro`, `dossier.css`, `current.ts` and `site/checks/dossier.mjs`. Port the presentation in `wiki/lib/site.mjs`. Use 00’s Dossier(record, sections) derived from `wiki/facts/{bosses,mob-affixes}.json`, `wiki/texts/pages/order.md`, `wiki/texts/{bosses,mobs}/`, model bounds, settings, issues and commands. Start after 01–06 with fixture slots for parallel 07 and 09–12.

## Build

1. End the spectacle with 01’s divider using 04’s encounter ornament or a generic engraving. Keep the reading surface solid and still. Put the overview and a concise quick reference at the top with explicit units and aligned values. Include solo health and scaling context, armor, height in blocks, experience, transitions, weak duration and multiplier, development and natural access where defined. Distinguish zero, unknown and inapplicable. Show source status separately from fight availability.
2. Render four labeled answers. Show the intended requirement tree, what is implemented in this build, where or whether it spawns through normal play and how a tester can reach it with verified permissions. Preserve alternatives, distinct-family counting and dependencies. Project hidden prerequisites safely. Link the progression route and technical reference via href(). Never present a copied example command or an unverified way to summon.
3. Give 00’s section wrappers stable IDs. Reserve #overview and #stats here. Link Overview, Fight, Attacks, 3D Model, Loot, Progression and Lore to #overview, #fight, #attacks, #model, #loot, #progression and #lore in that order. Include only existing sections, each once. Render fight advice even without phases. Keep lore in its own reading area and avoid repeating the Stage lead.
4. Make the local bar sticky below 03’s header as the opening leaves. Use a compact disclosure on narrow screens. Offset fragment targets for both bars. Reflect the current section with aria-current and a visible shape without rewriting history on scroll, stealing focus or overriding browser find. Respect direct visits and the field guide jump.

## Islands

Dossier, QuickReference, Access, divider and anchors are static, 0 KB each. EncounterNav hydrates on view for section tracking up to 3 KB gzip. Sticky positioning and native phone disclosure work without JavaScript.

## Done when

- [ ] `npm --prefix site run verify` tests a changed threshold, missing weak state, a planned fight, an independent encounter and a command-only boss. Verify source numbers, links and anchors with and without scripts.
- [ ] Inspect and attach wide and phone pictures from the divider through #stats, the four answers and a focused deep link with both bars. Try enlarged text and field guide mode. Verify a visitor can find both natural access and health without playing a sequence.
