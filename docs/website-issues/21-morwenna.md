# 21 · Morwenna beneath the black sun

## Why

Turn a solemn descent from a wedding arch to dark water into a way to discover who else fights in the pool.

Follow [the design](../website-design.md) §§5–7, 9–11 and 13–14 for #641. Start after 00–12 and the owner’s review of the complete prototype. This can run alongside the other encounters.

## Where it lives

- Own `site/src/themes/boss/morwenna.json` and `site/src/themes/boss/morwenna_beast.json` and, in `site/src/features/morwenna/`, only `entry.ts`, `Eclipse.astro`, `morwenna.css`, `eclipse.ts`, `black-sun.svg` and `pool-reflection.svg`. Own `site/tests/morwenna.spec.ts`.
- Register the story presentation in 00’s encounter slots. Use its page, props, `getSite()`, spoiler projection and `href()`. Read the resolved record for `wiki/texts/bosses/morwenna.md`, its issue links, `wiki/facts/bosses.json`, looks from `wiki/lib/models.mjs` and clips from `wiki/lib/clips.mjs`. Use `wiki/texts/bosses/morwenna_beast.md` only through the protected projection of `wiki/spoilers.json`. No file reads or copied stats in this feature.
- Use 04’s inheritance, 05’s media resolution and 06’s motion policy. Keep the Stage, Dossier, Observatory, phases, attacks and loot (07–12) in their usual order and anchors. Supply only the page-specific presentation.

## Build

Frame the title with obsidian arches, black wedding lace and an oxblood lining. Set a fine molten-gold disk behind the heading with an opaque reading surface under the letters. Begin with candlelight at both sides. Echo the last narrow rim of light in a rippled divider. Start with the game model above the pool and use owner art only when 05 resolves it.

Map normal scroll from the opening to the pool divider onto the eclipse mask. Clamp at both ends, reverse on ascent, and recompute on resize or a deep link. Keep the darkened sun above the Dossier as its reflection exposes the related portraits. Never delay links until the eclipse finishes.

Use 09’s related strip for her pool, drowned hand and the ember, chain and veil nuns. Give each an illustrated thumbnail from its approved art or actual rendered look, caption and keyboard target. Distinguish followers from alternate looks. Keep the selected caster and its own cast in sync. Restore Morwenna above her pool when returning. Keep the protected encounter behind 00’s opaque route and deliberate reveal, independent of scroll.

## Islands

`Eclipse.astro`, crest and divider render static HTML/SVG (0 KB). The scroll observer hydrates on view, ≤3 KB. The related strip uses 09 with no additional island. Budgets are additional gzip JS. Use 09 on click for the sole heavy viewer. Pause off screen, remove listeners on release and navigation, and provide a still composition with reduced motion or effects off.

## Done when

- [ ] Enter halfway down and at the end without JS. The pool and permitted figures remain discoverable. Switch between every nun, the hand, pool and main model with a single viewer. Verify the veil share and revival advice against resolved follower data.
- [ ] Check the public page source, previews and requests for leaks of the hidden variant. After deliberate reveal, verify its own moves and access status. Scrolling back up cannot change disclosure.
- [ ] Run all six §11 media states through this page with 05 fixtures. Keep text, permitted links and stats usable without JS. Omit unavailable actions. A hidden record gets only the safe silhouette and teaser, including in metadata and network requests. Never invent splash art or commit heavy media.
- [ ] Inspect desktop and portrait phone captures of the open, partial and closed eclipse and the selected nun beside the pool. Also check keyboard focus, the direct `#stats` link and a reduced-motion capture. Attach the pictures, a brief recording of the interaction and observations to the issue review.
