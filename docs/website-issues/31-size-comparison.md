# 31 · Compare creatures at one scale

## Why

A player can fit under a giant and still miss how high it towers over the other bosses. Put any combination of creatures on one ruled floor, with a player to measure by. See [the design, §§3 and 9](../website-design.md).

## Where it lives

- Own `site/src/features/compare/` — `entry.ts`, `Compare.astro`, `Lineup.astro`, `compare.css`, `controls.ts`, `share.ts` — and `site/checks/compare.mjs`.
- Port the lineup in `wiki/lib/site.mjs` (sizes, drawFront, height) and the player reference in `wiki/site/viewer.js`. Use 00’s `getSite()` for projected bosses, followers, families, tier looks, bounds and front renders from the mods. Read no files in the page.
- Start after prototype approval with 00’s page and visibility contracts, 03’s Bestiary comparison route and 05’s media resolver. Work against fixtures while the remaining families land.

## Build

1. Open on a readable comparison, including Aveline and Celophane when allowed. Offer a grouped picker with typeahead, add, remove, move left/right, clear, show player and compare all tiers of one family. Include followers and lesser tiers alongside story and family bosses. Keep a linked height table for the whole permitted roster in HTML.
2. Draw real front views above a common baseline with faint block ticks. Use the same pixels per block for every width, visible height and offset above ground, preserving the empty space below a floating model. Round only the displayed measurement as the Dossier does. Keep labels outside the drawing. If a render is absent show a measured bar or “Height unknown” where bounds are missing.
3. Fit the group, zoom out/in and reset. Allow horizontal panning within the figure on narrow screens. Copy a URL built with `href()`, ordered opaque IDs, player flag and bounded zoom. Restore on open and history traversal. Ignore malformed, duplicate, unknown and disallowed entries without echoing them. Never transfer spoiler consent.

## Islands

Compare, table and front views are static (0 KB). Controls hydrate on view (8 KB gzip including URL restore). Copy link hydrates on click (2 KB gzip), offering selectable text if clipboard access fails. No live viewer.

## Done when

- [ ] Run `npm --prefix site run verify` with this feature registered. Attach inspected captures and measured script sizes to the review.
- [ ] Test a floating body, a tiny tier and a giant against the same ruler at two zooms. A changed model bound updates both drawing and text.
- [ ] Round-trip a selection in a fresh browser and at a stricter spoiler level. Complete it with keys alone. Without scripts, follow the table links.
- [ ] Inspect desktop and portrait pictures of the two bosses with player, then the full creeper ladder. Check feet, empty space, tick alignment and long labels at maximum zoom.
