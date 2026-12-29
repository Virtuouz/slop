# 16 · Show the fighting, equipment, world and work in progress

## Why

After the gallery, let visitors see a decision they could make in a fight, the equipment that changes it and the world they would enter. Follow [§§4.04–07 and 14](../website-design.md). Start after 00–06. Test with 09's lease and 12's previews when integrated. Use plain destinations until 33–36 land.

## Where it lives

Own `site/src/features/home-sections/` with `entry.ts`, `Combat.astro`, `Workshop.astro`, `Landscape.astro`, `Development.astro`, `sections.css`, `lesson.ts`, `inspect.ts`, `sound.ts` and `site/checks/home-sections.mjs`. Fill Home slots four through seven. Read via getSite() the records behind `wiki/texts/pages/{combat,loot,events,places}.md`, `wiki/texts/{gear,biomes,mods}/`, `wiki/clips/` and issue progress. Port the selection behavior from `wiki/lib/{gear,biomes,issues,clips,site}.mjs`. Use href() throughout.

## Build

- **Combat.** Frame a wide gameplay lesson with a short cue and response alongside it. Offer dodging, telegraphs, phase changes, weak states, multiplayer and equipment interactions where documented. Try a Creeper's burnt-out opening and actual combat footage. Never label a different recording as the missing lesson. Keep readable text and a guide link if there is no film. Show outdated warnings.
- **Armory.** Place one real piece under a workshop light with “Power comes at a cost.” Give the player rotation on request, a clear stop and a close view of material, rarity, modifiers, sockets, effects and tradeoffs that apply. Use 09 and 12, no second renderer or invented roll. Leave a linked still and facts on failure.
- **World.** Move from the bench to a wide landscape. Pair permitted biome, place and event imagery with the responsible mod and actual availability. Offer short muted loops on request. Sound starts only after an explicit opt-in with a visible mute control. Hide audio controls when no approved track exists. Stop on exit.
- **Development.** Under “The world is still taking shape.” show a concise selection of completed work, work underway, upcoming encounters and newly available footage. Use issue provenance, filter tracking noise and protected material, and use only evidenced dates for recency. Omit empty groups. Link to the roadmap and leave a quiet edge for 13's invitation.

## Islands

Four section shells, summaries, posters and links are static (0 KB). Lesson picker hydrates on click ≤4 KB gzip, inspection adapter on click ≤4 KB, audio on click ≤2 KB. Use native playback and 06's pause policy. No automatic video bytes. Respect all six 05 fallback states.

## Done when

- [ ] Test the dated sample, changed issue, new clip, absent film, hidden event, missing equipment and rejected audio. Verify every deep link without JS.
- [ ] Change lessons mid-playback and take the lease from 14. Check only one active viewer and no sound off screen. Test keyboard, phone and still mode.
- [ ] Inspect the entire scroll at desktop and phone sizes plus close captures of the cue, sockets, landscape controls and dated progress. Attach these and a recording of the transitions.
