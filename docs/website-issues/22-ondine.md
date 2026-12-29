# 22 · Ondine and the second mouth

## Why

The symmetry of a butterfly should feel almost reliable until the visitor looks behind her. Let a keyboard or touch user make the same discovery.

Follow [the design](../website-design.md) §§5–7, 9–11 and 13–14 for #641. Start after 00–12 and the owner’s review of the complete prototype. This can run alongside the other encounters.

## Where it lives

- Own `site/src/themes/boss/ondine.json` and, in `site/src/features/ondine/`, only `entry.ts`, `WingEyes.astro`, `ondine.css`, `gaze.ts`, `wing-eye.svg` and `mirror.svg`. Own `site/tests/ondine.spec.ts`.
- Register the story presentation in 00’s encounter slots. Use its page, props, `getSite()`, spoiler projection and `href()`. Read the resolved record for `wiki/texts/bosses/ondine.md`, its issue links, `wiki/facts/bosses.json`, looks from `wiki/lib/models.mjs` and clips from `wiki/lib/clips.mjs`. No file reads or copied stats in this feature.
- Use 04’s inheritance, 05’s media resolution and 06’s motion policy. Keep the Stage, Dossier, Observatory, phases, attacks and loot (07–12) in their usual order and anchors. Supply only the page-specific presentation.

## Build

Set iridescent violet wings around a pearl title, poisonous teal at the seams and a mirrored divider. Restrict chromatic fringes to ornament. Place small decorative eyes in the borders, distinct from controls. In the model-first scene, leave both wing tips clear. Reserve space for an eventual owner crop without relying on painted eyes.

On a fine pointer, move each pupil a small distance toward the pointer within its socket. Use one frame update for the group, reset on exit, and leave a fixed gaze for touch, reduced motion and effects off. Keep ornaments inert to clicks and hidden from assistive technology.

Use 09’s orbit and explicit front/back buttons to expose the second mouth on the real geometry. Preserve zoom where possible and restore the front pose on reset. Respect the projection before showing revealing text, labels or a rotatable model. Offer the allowed pale look separately, retaining orientation if available. Keep the short introductory description and actual access in the Dossier even when combat data is sparse.

## Islands

`WingEyes.astro`, crest and divider render static HTML/SVG (0 KB). Gaze hydrates on view only for fine pointers with motion enabled, ≤2 KB. Front/back controls use 09 on click, 0 additional KB. Budgets are additional gzip JS. Use 09 on click for the sole heavy viewer. Pause off screen, remove listeners on release and navigation, and provide a still composition with reduced motion or effects off.

## Done when

- [ ] Sweep across both corners and leave the Stage. Check pupil limits, idle reset and zero touch scroll interception. Tab to the rear view, switch to Pale Ondine, reset and repeat with motion off.
- [ ] Verify the rear detail is visible at narrow widths with a permitted model. Without a model keep the permitted text and omit rotation. Empty attacks never produce invented mechanics or an empty filter bar.
- [ ] Run all six §11 media states through this page with 05 fixtures. Keep text, permitted links and stats usable without JS. Omit unavailable actions. A hidden record gets only the safe silhouette and teaser, including in metadata and network requests. Never invent splash art or commit heavy media.
- [ ] Inspect desktop and portrait phone captures of the resting eyes, extreme gaze, front and rear silhouettes and pale look. Also check keyboard focus, the direct `#stats` link and a reduced-motion capture. Attach the pictures, a brief recording of the interaction and observations to the issue review.
