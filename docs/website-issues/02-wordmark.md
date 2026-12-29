# 02 · Engrave the SLOP wordmark and controls

## Why

Make the four letters feel as permanent as the names of the horrors. At navigation size a reader must still see the counter of the P. See [the design, §§2–4 and 10](../website-design.md).

## Where it lives

Own `site/src/features/marks/` with `entry.ts`, `Wordmark.astro`, `Icon.astro`, `marks.css`, `wordmark.svg`, `compact.svg`, `icons/*.svg`, `Specimens.astro` and `site/checks/marks.mjs`. Compare `wiki/site/icon.svg`, header HTML in `wiki/lib/site.mjs` and controls in `wiki/site/viewer.js` and `wiki/site/page.js`. No content reads or edits.

## Build

- Use 00’s icon name, label, size, decorative flag and wordmark variant props. Register specimens for 01’s preview slot. Work against its agreed foreground, accent and focus roles before the final colors arrive.
- Draw original SVG paths with carved serifs and a few deliberate cuts through the metal. Try a full-width title against near-black and over the lightest part of the available opening. Simplify the small cut separately. Keep both readable as solid single-color impressions. Give 06 named stroke groups for an optional reveal. The default frame is complete.
- Use a consistent grid, cap shape and optical weight. Include the five section emblems, home, search, menu, close, previous, next, expand, scroll, recent, spoiler veil, effects, field guide, play, pause, speed, model, player scale, light, fullscreen, capture and reset. Test paired opposites side by side. Reserve encounter crests and dividers for their own issues.
- Size by viewBox with explicit dimensions, use currentColor and avoid fixed theme fills. Scope every mask and gradient ID per instance. Keep path files free of scripts, remote resources, embedded raster images and fonts. Provide a single accessible name for a linked mark. Hide decorative copies inside labeled controls and keep the text label available at narrow widths.

## Islands

Wordmark, Icon and Specimens are static at 0 KB of JavaScript each. CSS supplies any small hover change within 06’s timing rules.

## Done when

- [ ] `npm --prefix site run verify` covers missing glyphs, repeated instances, duplicate IDs, accessible names, external references and no layout shift on first paint.
- [ ] Attach and inspect a monochrome contact sheet at 16, 24 and 32 px, the phone header and desktop title over art. Squint at the smallest size and verify the name still reads SLOP and play, next and expand remain distinct.
