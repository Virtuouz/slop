# 14 · Let a familiar mob grow into a horror

## Why

Make the transformation legible at a glance. The player beside the creature gives scale even when the camera pulls back. Follow [§§4.02, 8 and 14](../website-design.md). Start after 00–06 with 09's fixture interface. Finish against the real viewer alongside 19.

## Where it lives

Own `site/src/features/tiers/` with `entry.ts`, `TierExplorer.astro`, `TierRail.astro`, `tiers.css`, `select.ts`, `camera.ts` and `site/checks/tiers.mjs`. Register Home's second slot and export the explorer for 19 through 00's props. Port the tier look, ability filtering and scale logic exposed by `wiki/lib/{site,models,facts}.mjs` and the player reference from `wiki/site/viewer.js`. Get `wiki/texts/mobs/*.md`, `wiki/texts/pages/tiers.md`, `wiki/facts/mob-affixes.json` and mod looks only via getSite().

## Build

- Set “You know these creatures. You haven’t seen what they become.” above a large, grounded Creeper. Begin with a real rendered still and a player on the same floor. Offer an explicit live model action. Keep the player and a height readout in view as the camera reframes to measured bounds.
- Lay out Leather through Nether Star in source order, with names from the current forms. Grow the ornament from a simple notch to a carved boss surround. Give the active stop a shape and text. Use real links to 03's tier pages under the controls. On phones allow one-handed stepping and keep the current label visible.
- On selection change the model, framing, atmosphere and short explanation of abilities gained or changed as one operation. Use form-specific data, including boss moves and weak states. Compare by ID and avoid implying that every ability stacks. Keep the comparison readable without motion.
- Switch families without losing the selected tier when available. Fall back to the first permitted form with an announcement. In embedded family mode honor the caller's family and starting tier. Use 09's single lease, discard late loads and release on exit. A missing model leaves a permitted still or a measured silhouette with text. Apply 05's six states and never reveal a concealed form through the rail.

## Islands

Heading, TierRail links, posters, player reference and ability summaries are static (0 KB). Tier selection hydrates on view ≤6 KB gzip. Camera adapter hydrates on click ≤3 KB, sharing 09's deferred viewer. Without JS every tier is reachable.

## Done when

- [ ] Step through all six Creepers, reverse, switch family twice and test a missing tier and failed model. Check names, abilities, scale and links against the catalog. Verify a fixture change reaches both Home and 19.
- [ ] Test keyboard, touch, reduced motion, slow network and losing the viewer to another section. No duplicate canvas, focus loss or page-wide sideways scrolling.
- [ ] Inspect desktop and phone pairs for first and last tiers with player, a second family and the static fallback. Attach a film of camera changes and verify scale at each stop.
