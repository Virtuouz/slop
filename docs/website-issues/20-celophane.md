# 20 · Celophane at the scale of a player

## Why

The player should look tiny for a reason a reader can measure. Make the distance from a familiar player to the full figure the encounter’s first lesson.

Follow [the design](../website-design.md) §§5–7, 9–11 and 13–14 for #641. Build alongside the other prototype pages after 00–12. Include the results in the owner’s prototype review.

## Where it lives

- Own `site/src/themes/boss/celophane.json` and, in `site/src/features/celophane/`, only `entry.ts`, `ScaleTour.astro`, `celophane.css`, `scale-tour.ts`, `orbit.svg` and `horizon.svg`. Own `site/tests/celophane.spec.ts`.
- Register the story presentation in 00’s encounter slots. Use its page, props, `getSite()`, spoiler projection and `href()`. Read the resolved record for `wiki/texts/bosses/celophane.md`, its issue links, `wiki/facts/bosses.json`, looks from `wiki/lib/models.mjs` and clips from `wiki/lib/clips.mjs`. Respect the withheld looks in `wiki/lib/site.mjs` and `wiki/spoilers.json`. No file reads or copied stats in this feature.
- Use 04’s inheritance, 05’s media resolution and 06’s motion policy. Keep the Stage, Dossier, Observatory, phases, attacks and loot (07–12) in their usual order and anchors. Supply only the page-specific presentation.

## Build

Leave an almost empty near-black sky behind cold violet type. Use a thin silver orbital crest, a horizon ruled like an astronomical diagram and sparse ultraviolet stars. Limit distortion to a narrow decorative ring behind the figure. Give the model-only Stage a real rendered poster and space above the hands. Reserve the same area for future owner artwork via 05.

Keep both heights in blocks beside a static proportional scale. Use 09’s player and model measurements in a common unit. Distinguish model height from hitbox or attack altitude. If one measure is unavailable, omit its ratio and retain the known label.

Offer a deliberate scale tour in the Observatory. Start framed on the player at the shared baseline, then pull the camera back to fit both figures with headroom using the actual bounds, aspect ratio and near/far planes. Preserve relative size throughout. Hand the final framing to ordinary orbit and zoom. Skip, camera input or motion restrictions go straight to the full comparison. Replay only by request. Refit on orientation changes without restarting. No scroll capture.

## Islands

`ScaleTour.astro`, crest and divider render static HTML/SVG (0 KB). The tour controller hydrates on click, ≤5 KB, using 09’s camera in the existing scene. Budgets are additional gzip JS. Use 09 on click for the sole heavy viewer. Pause off screen, remove listeners on release and navigation, and provide a still composition with reduced motion or effects off.

## Done when

- [ ] Change the height fixture and compare the scale drawing, camera fit and printed labels at both widths. Test interrupted and repeated tours, touch zoom and context loss. No hard-coded review height.
- [ ] Compare the permitted arm look and the main figure. Confirm Fists out of the Wound uses its resolved animation, Doom advice uses current hand-hit values and withheld looks never appear as thumbnails, requests or menu labels.
- [ ] Run all six §11 media states through this page with 05 fixtures. Keep text, permitted links and stats usable without JS. Omit unavailable actions. A hidden record gets only the safe silhouette and teaser, including in metadata and network requests. Never invent splash art or commit heavy media.
- [ ] Inspect desktop and portrait phone captures of the initial player framing, pulled-back pair, phone orientation change and static ruler. Also check keyboard focus, the direct `#stats` link and a reduced-motion capture. Attach the pictures, a brief recording of the interaction and observations to the issue review.
