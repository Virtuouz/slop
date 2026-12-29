# 06 · Let the atmosphere move while the text stays still

## Why

Give a portrait and its destination a sense of continuity. A player opening a table during a fight must be free to ignore the spectacle. See [the design, §§9–10 and 14](../website-design.md).

## Where it lives

Own `site/src/features/motion/` with `entry.ts`, `Effects.astro`, `Atmosphere.astro`, `timing.css`, `motion.css`, `effects.ts`, `ambient.ts`, `sequence.ts`, `transition.ts` and `site/checks/motion.mjs`. Inspect the reduced-motion and visibility behavior in `wiki/site/{style.css,page.js,viewer.js}`. Use 00’s settings, lifecycle, sequence and transition contracts, 01’s token names, 04’s resolved effects and 05’s safe layers. Work against fixtures while these land.

## Build

- Supply 01’s agreed timing roles with §10 values. Use 100–180 ms for hover, 180–300 ms for interface changes, 300–500 ms between component states, 600–1,200 ms for a complete cinematic and 8–30 s for ambient cycles. Use CSS for lines, masks, illumination and light movement. Expose a cancellable GSAP timeline only for complex cinematic sequences. Completion, interruption and import failure leave identical readable end states.
- Apply a global labeled effects switch through the layout slot. Respect reduced motion on first paint and on changes, remember opt-out safely, and honor field guide suppression. Show finished content by default. Do not take over scrolling, cursors, audio or focus. Avoid replay on back, restored tabs or repeated introductions.
- Give the selected, permitted portrait and destination artwork one matching transition name. Use a progressive cross-document transition when supported, retaining normal anchors, history, fragments and focus. Never delay navigation waiting for an image. Exclude veiled or mismatched subjects, simultaneous duplicates and reduced motion.
- After art loads, place sparse ash, rising embers or slow stars in bounded decorative layers. Scale density and pixel ratio down on narrow, slow or data-saving devices, downshift on missed frames and use a still at the lowest setting. Keep tables clear. Pause offscreen loops and video through the shared lifecycle. Stop work in hidden tabs, release observers and animation frames on exit and never resume user-paused playback automatically.

## Islands

Timing, masks and basic reveals are static CSS, 0 KB. Effects hydrates on view up to 2 KB gzip, Atmosphere on view up to 4 KB, transition hooks on view up to 2 KB. Cinematic controller on eligible view up to 36 KB **including** the one shared GSAP import. Cap the sum at 44 KB. Skip the cinematic download under suppression.

## Done when

- [ ] `npm --prefix site run verify` tests mid-reveal interruption, denied storage, live preference change, history restoration, unsupported transitions and no scripts. Trace hidden and offscreen intervals with no continuing decorative work.
- [ ] Inspect and attach desktop and phone frame strips showing portrait to hero, early cancellation, dense versus sparse atmosphere and the settled reduced-motion view. Check stable text, working links throughout and no flash of hidden art.
