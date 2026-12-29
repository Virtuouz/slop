# 09 · Study the game model in the Observatory

## Why

A player should be able to stop a swing, look behind the creature and see where a player would stand. Preserve the geometry and movement people will actually meet. See [the design, §§5–7 and 14](../website-design.md).

## Where it lives

Own `site/src/features/observatory/` with `entry.ts`, `Observatory.astro`, `Controls.astro`, `observatory.css`, `launch.ts`, `lease.ts`, `renderer.ts`, `camera.ts`, `playback.ts`, `capture.ts` and `site/checks/observatory.mjs`. Adapt `wiki/site/viewer.js` and reuse the renderer math and assembly behavior in `wiki/site/{model,weapon}.js` through 00’s approved build adapter. Keep live files working. Inspect `wiki/lib/{models,figures,draw,site}.mjs` for looks, overlays, posters, scale and exclusions. Use 00’s projected Observatory(models, initialPose, scale) and lease interface. Start after 01–06. Mock sibling requests during parallel work.

## Build

- Keep the existing WebGL renderer, pixel filtering, bone transforms, emissive textures, worn layers, related forms, weapon choices and animation semantics. Surround it with a themed backing, subtle rim light and a floor with one-block marks. Keep a neutral inspection preset. Match 05’s poster and 07’s framing. No extra 3D engine is needed.
- Expose one lease per document to the Stage, Observatory, attacks, tier explorer and Armory. An explicit request claims the canvas, cancels outstanding work and returns the previous host to its still. Discard late results by request identity. Stop animation frames off screen and in hidden tabs. On release, route exit or context loss detach listeners and observers, cancel requests and dispose of textures, buffers and programs. Show a usable still and retry after failure.
- Support rotate, zoom, reset, front and rear, framing by measured bounds, camera tween between targets, a player on the same ground scale, and inspection of an allowed subtree retaining parent transforms. Keep camera motions immediate under reduced motion. Give drag and pinch keyboard and button equivalents. Never trap page scroll.
- List allowed animations, play/pause, speed, restart and a labeled seek control for seekable tracks. Show elapsed time and duration where known. For unsupported scrubbing explain the limit. Distinguish appearances from combat phases. Coordinate 10’s selection and 11’s move without reloading the whole page. Give related models labeled thumbnails, including Morwenna’s pool, hand and nuns when allowed. Never expose excluded looks through filenames or capture labels.
- Provide lighting presets, fullscreen with accessible exit, focus return and an expanded inline fallback. Save the current rendered pose to a PNG on request. Handle unavailable canvas export, external image restrictions and context loss with readable feedback.

## Islands

Poster, scale caption and model descriptions are static at 0 KB. Launch status hydrates on view up to 3 KB gzip. On click load one deferred viewer up to 90 KB gzip total, including renderer and lease up to 65 KB, camera and playback controls up to 20 KB and fullscreen and capture up to 5 KB. Measure asset transfers separately. No model download or WebGL context before intent.

## Done when

- [ ] `npm --prefix site run verify` checks real attack timing, scale, glow, a layered look, related models, a weapon, camera endpoint, subtree position and saved pose. Race two launches and repeat swaps. Trace one active context, no stale canvas and stable resource counts.
- [ ] Inspect and attach desktop and phone pictures of a paused move with player, a rear view, a related thumbnail strip, fullscreen and no WebGL. Compare the silhouette with today’s viewer. Exercise every control by keyboard and touch and inspect the screenshot itself.
