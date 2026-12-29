# 34 · Find lands, places and events in World

## Why

A landscape should tell a player what lives there, how to recognize it and whether they can visit it today. See [the design, §§3, 4 and 11](../website-design.md).

## Where it lives

- Own `site/src/features/world/` — `entry.ts`, `World.astro`, `Biome.astro`, `Place.astro`, `Event.astro`, `world.css`, `gallery.ts` — and `site/checks/world.mjs`.
- Port the biome views in `wiki/lib/site.mjs`, facts and colors from `wiki/lib/biomes.mjs`, and place plans and diagrams from `wiki/lib/reference.mjs`. Use 00’s `getSite()` for `wiki/texts/biomes/`, the World entries in `wiki/texts/pages/` (places, events and linked stories), `wiki/facts/places.json`, associated mods and clips.
- Start after prototype approval with 03’s route table, 05’s resolver and 06’s motion rules. Link to 32’s progression and 35’s mod and maker pages by `href()`. Neither needs to edit this module.

## Build

1. Lead with a landscape atlas, linked sections for Biomes and Places, Events and Boss Progression. Cover the linked event stories in night-watch and road-strangers and the Celophane place and event records assigned here by 03. Use the available landscape, a strip of actual biome colors with labels, or a typographic entry. Protect rare lands and related residents before generating thumbnails, captions and links.
2. Give each land a short introduction, environment facts, residents, preferred encounters and a gallery of available middle, border, overhead and night shots. Keep each caption attached when images are missing. Omit the gallery when empty.
3. For places, label planner test recipes and unimplemented features clearly. Show floor plans by level with a legend and readable room descriptions. For events show defaults, enablement, conditions, warning signs and advice from the text. Distinguish possible events from enabled ones. Link to settings and instructions. Offer footage through 05, muted until any approved sound is requested.

## Islands

Atlas, biome facts, plans, event pages and native disclosures are static (0 KB). Gallery enlargement and previous/next controls hydrate on click (4 KB gzip). The original captioned pictures and media links remain usable without scripts.

## Done when

- [ ] Run `npm --prefix site run verify` with this feature registered. Attach inspected captures and measured script sizes to the review.
- [ ] Add a biome fixture, mark it rare, remove one view then all views. Check labels, alt text, linked residents and titles at each visibility level.
- [ ] Verify the test tower never reads as a destination and a disabled event still explains how it works. Check navigation back from the relevant mod.
- [ ] Inspect desktop and phone pictures of a gallery, a veiled land and the densest plan. Test keyboard dismissal and zoom without sideways page scroll.
