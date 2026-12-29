# 18 · Aveline and the broken circlet

## Why

Make the story of a champion losing control of her arm visible in the frame around the fight. A player looking up a move still needs a quiet, predictable place to read.

Follow [the design](../website-design.md) §§5–7, 9–11 and 13–14 for #641. Build alongside the other prototype pages after 00–12. Include the results in the owner’s prototype review.

## Where it lives

- Own `site/src/themes/boss/aveline.json` and, in `site/src/features/aveline/`, only `entry.ts`, `Corruption.astro`, `aveline.css`, `corruption.ts`, `broken-circlet.svg` and `torn-banner.svg`. Own `site/tests/aveline.spec.ts`.
- Register the story presentation in 00’s encounter slots. Use its page, props, `getSite()`, spoiler projection and `href()`. Read the resolved record for `wiki/texts/bosses/aveline.md`, its issue links, `wiki/facts/bosses.json`, looks from `wiki/lib/models.mjs` and clips from `wiki/lib/clips.mjs`. No file reads or copied stats in this feature.
- Use 04’s inheritance, 05’s media resolution and 06’s motion policy. Keep the Stage, Dossier, Observatory, phases, attacks and loot (07–12) in their usual order and anchors. Supply only the page-specific presentation.
- Own the editorial update to `wiki/texts/bosses/aveline.md`. Use 00’s optional watch and response fields for Pendulum after checking the outward and returning passes against the fight. Preserve its solo and stage conditions, verify the advice and check the live writer still displays it once.

## Build

Use the owner’s existing splash through 05. Follow the scythe along the left and upper edge. Keep her face above the title and the outstretched claw clear of controls. Check the mobile focal crop independently and move type below the face when the scythe no longer fits. Preserve the same art identity from the homepage and bestiary for 06’s transition. A flat source stays whole when separate layers are missing.

Against tarnished silver and ivory enamel, trace a broken circlet, bring the name up through ash and let amber embers settle against blood-red cloth. Use the interruptible 07 sequence once. Offer Study the Fight, Inspect Model and Jump to stats immediately. A torn banner with chipped metal edges gives way to the still Dossier. Carry the burned throne room into the viewer through a dark stepped surround with pale turquoise rim light.

Read the selected phase from 10. Scythe combat starts with clean enamel. At the claw phase, split the border along one side and let a red seam spread. In flight, separate the armor fragments around the frame. Reverse cleanly on earlier selections and cancel interrupted transitions. Leave text, health labels and focus rings in fixed positions. Keep 09’s available looks distinct from combat phases. Never infer thresholds from a model index.

## Islands

`Corruption.astro`, crest and divider render static HTML/SVG (0 KB). The corruption listener hydrates on view, ≤3 KB. Use CSS for cracks and drift. Budgets are additional gzip JS. Use 09 on click for the sole heavy viewer. Pause off screen, remove listeners on release and navigation, and provide a still composition with reduced motion or effects off.

## Done when

- [ ] Choose the last phase, inspect Pendulum solo, switch between `fight_pendulum` and footage when available, then return to the first phase. Verify model, permitted attack list, advice, crest and frame agree after rapid changes.
- [ ] Change a transition and a loot chance in test data. Check health labels, weak-state reference, shared drops and bag against the record. Compare intended family requirements with actual access and the development state. A command alone never counts as natural spawning.
- [ ] Run all six §11 media states through this page with 05 fixtures. Keep text, permitted links and stats usable without JS. Omit unavailable actions. A hidden record gets only the safe silhouette and teaser, including in metadata and network requests. Never invent splash art or commit heavy media.
- [ ] Inspect desktop and portrait phone captures of the full splash, every phase treatment, the banner entering the stats and a model-only Stage. Also check keyboard focus, the direct `#stats` link and a reduced-motion capture. Attach the pictures, a brief recording of the interaction and observations to the issue review.
