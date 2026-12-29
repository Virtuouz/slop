# 19 · Creepers from embers to a walking furnace

## Why

Stand a player next to the same family at each tier and let the reader see where the danger changes. A familiar fuse eventually becomes a resource the boss can exhaust. Build the family and tier templates once so six more agents can concentrate on their own creatures.

Part of #641 · [Design §§4–6, 8, 10–11, 13–15](../website-design.md). Start after 00–12. Work against 00’s TierExplorer fixtures while 14 builds the real component. Integrate with 14 before showing the prototype to the owner.

## Where it lives

- Own `site/src/features/families/{entry.ts,Family.astro,Tier.astro,families.css}` for all family and tier views through 00’s catchall. Own `site/src/features/creeper/{entry.ts,Furnace.astro,creeper.css,vent.svg,basalt.svg}` for the presentation alone.
- Own `site/src/themes/family/creeper.json`, `site/src/themes/boss/{creeper-netherite,creeper-nether-star}.json` and `site/tests/{families,creeper}.spec.ts`. Use 00’s template props and keyed overrides, 01’s primitives, 04’s schema, 05’s manifest and 06’s effects switch. No separate client script.
- Read through `getSite()` and its permitted projection. Preserve the family, form and ability rules from `wiki/lib/site.mjs`, `wiki/lib/facts.mjs`, `wiki/lib/models.mjs` and `wiki/lib/clips.mjs`. Cover `wiki/texts/mobs/creeper.md`, `wiki/texts/keywords.md`, `wiki/facts/mob-affixes.json`, the mod’s tier settings, translated names, looks and the family’s issue label. Never read those files from a page.

## Build

1. Give the family overview its introduction, status, open work, specific keyword links, ordered tier rail and 14’s TierExplorer in family mode. Show each tier name, model poster, creature name and a link via `href()`. Use the selected tier and player scale in one 09 viewer on request. Keep anchors and the current tier usable by keyboard and touch without JS.
2. Render a detail view for each form. Show unlock condition, chance, height, stats with units, keyword and ability rules and drops. Distinguish multipliers from absolute amounts. Respect tier-specific animations, hidden abilities and tier clip overrides. Use the boss designation from the data to compose 07–12 with the selected record. Preserve enrage, weak state, trophy and individual bag separately. Keep the tier rail visible on both kinds of page.
3. Let the family template resolve other skins through 04 without any list of names in the template. A missing skin during prototyping gets the global family defaults. Exercise a second family as a fixture before handing the slots to 25–30.
4. Begin with soot and a single dim vent on Leather. At Gold let ribs of dull brass catch the light. At Iron show the cinder shell in a basalt frame. Diamond gets a slow heat pulse behind the furnace face. Frame Bloodfire Behemoth low across its fists with red cracks around a dark core. Open the top of World-Ender’s frame into a brighter cleft to show its back. Use the real models today, separate owner artwork keys later. Keep heat away from text and attack timing indicators.

## Islands

Family, Tier, Furnace, rail, vent and divider are static, 0 KB. Heat is CSS controlled by 06, paused off screen and still with reduced motion. Reuse 14’s selector and 07–12 at their declared triggers and budgets once. Only a click acquires the heavy viewer.

## Done when

- [ ] Traverse the current six tiers and both boss presentations by direct links, back, keyboard and touch. Check Second Fuse against Burnt Out. A non-boss ability must never appear merely because an animation is present. Verify the two boss trophies and different attack values against their own records.
- [ ] Change a tier multiplier, an unlock and a bag in a fixture. Rebuild and compare with the projection. Test 05’s six states, including a masked form whose name and asset never reach the rail or requests. Keep text available with JS off. No substitute paintings or heavy files in git.
- [ ] Inspect desktop and portrait phone captures of the entire tier rail, Leather beside Diamond, both boss openings, their weak states and bag tables. Attach a recording of the heat pulse and tier changes, a motion-off comparison and a second family rendered without creeper ornaments to the prototype review.
