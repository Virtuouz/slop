# 24 · Bula and the captive spirit

## Why

The visitor should be able to look past the eight arms, isolate the small figure in the globe and understand where it sits in the whole body.

Follow [the design](../website-design.md) §§5–7, 9–11 and 13–14 for #641. Start after 00–12 and the owner’s review of the complete prototype. This can run alongside the other encounters.

## Where it lives

- Own `site/src/themes/boss/bula.json` and, in `site/src/features/bula/`, only `entry.ts`, `Spirit.astro`, `bula.css`, `spirit.ts`, `halo.svg` and `feathers.svg`. Own `site/tests/bula.spec.ts`.
- Register the story presentation in 00’s encounter slots. Use its page, props, `getSite()`, spoiler projection and `href()`. Read the resolved record for `wiki/texts/bosses/bula.md`, its issue links, `wiki/facts/bosses.json`, looks from `wiki/lib/models.mjs` and clips from `wiki/lib/clips.mjs`. Check the `globe` and `spirit` bones against `mods/bosses/src/main/resources/assets/slop_bosses/geo/entity/bula_worn.geo.json` through the viewer. No file reads or copied stats in this feature.
- Use 04’s inheritance, 05’s media resolution and 06’s motion policy. Keep the Stage, Dossier, Observatory, phases, attacks and loot (07–12) in their usual order and anchors. Supply only the page-specific presentation.

## Build

Use weathered gold, pale sky blue and ivory with a teal glint at the globe. Arrange eight broken radial strokes behind the real figure, feather marks at their ends and suspended fragments along the arc. Align the hub with the globe. Move labels into a linear list on small screens. Give the instruments their own text and current attack links. Their count need not equal the arms.

Begin with the worn game appearance. Use the broken halo again at the Dossier edge. Keep the instruments’ waking states separate from combat phases. Preserve the current wandering conditions, weak intervals and attack advice from the resolved record.

Add an Inspect spirit control beside the full view. Save pose, playback time, form, lighting and camera. Through 09, frame the globe and isolate the spirit subtree with its parent transforms, allowing independent orbit and zoom. Offer the globe as context and a clear return to the saved whole figure. When the subtree is missing, use the closest available globe framing with an honest caption. Never synthesize a new model or expose the reserved pristine look.

## Islands

`Spirit.astro`, crest and divider render static HTML/SVG (0 KB). Spirit inspection hydrates on click, ≤4 KB, using 09’s existing viewer lease. Budgets are additional gzip JS. Use 09 on click for the sole heavy viewer. Pause off screen, remove listeners on release and navigation, and provide a still composition with reduced motion or effects off.

## Done when

- [ ] Enter inspection from a paused attack, rotate by touch and keyboard, then return. The same instrument, pose and time should be visible. Test a form change, missing subtree and viewer release while focused.
- [ ] Check the full arm span at both widths. Verify the instrument descriptions and the difference between solo and multiplayer possession against current data. No hidden look in markup or requests.
- [ ] Run all six §11 media states through this page with 05 fixtures. Keep text, permitted links and stats usable without JS. Omit unavailable actions. A hidden record gets only the safe silhouette and teaser, including in metadata and network requests. Never invent splash art or commit heavy media.
- [ ] Inspect desktop and portrait phone captures of the radial frame, full figure, globe in context and isolated spirit. Also check keyboard focus, the direct `#stats` link and a reduced-motion capture. Attach the pictures, a brief recording of the interaction and observations to the issue review.
