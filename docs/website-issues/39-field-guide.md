# 39 · Remember the reader who came back for one number

## Why

A player checking a drop mid-fight should be able to open the page straight at the Dossier and still find the illustration later. See [the design, §§5, 9 and 10](../website-design.md).

## Where it lives

- Own `site/src/features/field-guide/` — `entry.ts`, `FieldGuide.astro`, `field-guide.css`, `toggle.ts` — and `site/checks/field-guide.mjs`.
- Consult the numbers, ability and loot sections in `wiki/lib/site.mjs` and their controls in `wiki/site/page.js`. Use the already rendered encounter records from 00’s `getSite()`. No second set of stats or separate print page.
- Start after prototype approval. Consume 00’s preference slot, early bootstrap and field guide event, 06’s effects policy, 07’s skip and expand controls and 08’s Dossier anchors. Share no preference files with 38.

## Build

1. Offer “Field guide” as a labelled toggle in preferences. With it off, preserve the default cinematic entry. When enabled, apply the remembered setting through 00 before first paint. Reduce the Stage to title, status, crest and an explicit “Show scene” action. Keep the page heading and skip links. Start with quick reference and compact encounter navigation in the first screen.
2. Suppress the timed entrance, parallax, particles and unnecessary scene downloads. Expanding one scene leaves the saved choice intact. Respect reduced motion, effects off and spoiler controls independently. Never auto-start a viewer.
3. Preserve an explicit fragment to an attack or drop ahead of the default Dossier position. Keep history restoration and keyboard focus intact. If collapsing removes the focused control, return focus to its visible equivalent. Remember the choice across encounters, handle unavailable storage for this visit and restore the full presentation when switched off.

## Islands

Compact presentation and stat links are static CSS and HTML (0 KB). The preference toggle hydrates on view (3 KB gzip). Use 00’s bootstrap and 07’s existing disclosure. Without scripts provide Jump to stats and normal anchor navigation.

## Done when

- [ ] Run `npm --prefix site run verify` with this feature registered. Attach inspected captures and measured script sizes to the review.
- [ ] Set on Aveline, reload cold, visit a family boss then Celophane, follow an attack link, expand once, go back and switch off. Check for a flash of artwork, stray requests and unexpected scroll.
- [ ] Repeat with blocked storage, reduced motion and Blind. No preference can unmask another.
- [ ] Inspect desktop and phone first-screen pictures in both modes plus a direct loot arrival. Confirm a readable number is available without waiting for animation.
