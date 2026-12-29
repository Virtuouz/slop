# 23 · Frater 474 and the Shadow Brothers

## Why

Let visitors notice that the monk has company. Make the relationship between the repeated figures and the inspectable companion easy to follow.

Follow [the design](../website-design.md) §§5–7, 9–11 and 13–14 for #641. Start after 00–12 and the owner’s review of the complete prototype. This can run alongside the other encounters.

## Where it lives

- Own `site/src/themes/boss/frater.json` and, in `site/src/features/frater/`, only `entry.ts`, `Procession.astro`, `frater.css`, `procession.ts`, `seal.svg` and `stitched-hem.svg`. Own `site/tests/frater.spec.ts`.
- Register the story presentation in 00’s encounter slots. Use its page, props, `getSite()`, spoiler projection and `href()`. Read the resolved record for `wiki/texts/bosses/frater.md`, its issue links, `wiki/facts/bosses.json`, looks from `wiki/lib/models.mjs` and clips from `wiki/lib/clips.mjs`. No file reads or copied stats in this feature.
- Use 04’s inheritance, 05’s media resolution and 06’s motion policy. Keep the Stage, Dossier, Observatory, phases, attacks and loot (07–12) in their usual order and anchors. Supply only the page-specific presentation.

## Build

Use heavy charcoal folds with wax-white light at stitched seams. Repeat a faded-gold manuscript seal down both margins and carry a line of stitching across the divider. Keep Frater’s face unreadable and the heading sharp. Start with his real poster and use the approved Brother render for the figures behind him.

As the visitor passes from the Stage through the fight to the Observatory, introduce a distant row of Shadow Brothers and then nearer shoulders at the sides. Keep the central silhouette clear. Use a single shared poster resource, clipped to the decorative surround. Show the assembled group at rest in reduced motion. Deep links resolve directly to the appropriate state.

Make the related Brother inspectable in 09. Read its own hit-state labels from the look, independently of Frater’s phase labels. Return to the correct main form after inspection. Do not infer a combat ability, spawn count or encounter availability from the decorative group. Omit the group when the look is missing or protected.

## Islands

`Procession.astro`, crest and divider render static HTML/SVG (0 KB). The section observer hydrates on view, ≤2 KB. CSS fades the rows. The look picker uses 09 on click, 0 additional KB. Budgets are additional gzip JS. Use 09 on click for the sole heavy viewer. Pause off screen, remove listeners on release and navigation, and provide a still composition with reduced motion or effects off.

## Done when

- [ ] Cross sections in both directions, open directly at the viewer and resize. Check that rows neither accumulate nor intercept focus. No extra canvas or additional model downloads for silhouettes.
- [ ] Select the Brother, step through its available hit states and return to Frater. Verify labels against `look_brother`. Test absent attacks and a command-only record with a model. Show only supported controls.
- [ ] Run all six §11 media states through this page with 05 fixtures. Keep text, permitted links and stats usable without JS. Omit unavailable actions. A hidden record gets only the safe silhouette and teaser, including in metadata and network requests. Never invent splash art or commit heavy media.
- [ ] Inspect desktop and portrait phone captures of the lone figure, gathered order, seam divider and the Brother in two hit states. Also check keyboard focus, the direct `#stats` link and a reduced-motion capture. Attach the pictures, a brief recording of the interaction and observations to the issue review.
