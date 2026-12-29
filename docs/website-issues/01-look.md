# 01 · Give the Forbidden Bestiary its look

## Why

A reader should recognize the book from a single crop of a loot table. Give a long command as much care as the painted opening. Follow [the design, §§2, 13–14](../website-design.md).

## Where it lives

Own `site/src/features/look/` with `entry.ts`, `StyleGuide.astro`, `tokens.css`, `base.css`, `parts.ts`, `Button.astro`, `Table.astro`, `Divider.astro`, `Card.astro`, `Tooltip.astro`, `tooltip.ts`, `fonts/` including licenses and `ornaments/`. Own `site/checks/look.mjs`. Read `wiki/site/style.css`, `wiki/site/fonts/` and `wiki/lib/html.mjs` for existing type, tables and text conventions. Take examples from `wiki/texts/pages/combat.md` and `wiki/texts/settings/` through 00’s getSite().

## Build

- Start with 00’s layout, page slot, Tailwind entry and fixture contract. Freeze the base props and semantic token names before styling. Publish them in parts.ts and tokens.css. 04 sets theme overrides. Use 02 icons through slots so both can work at once.
- Map abyss, charcoal and iron to canvas, surface and raised surfaces. Use bone for copy, ash for supporting text, tarnished gold for accents and blood red for decorative damage. Start with the seven hex values in §2. Publish separate link, focus, on-accent, border, error and disabled pairs. Measure all readable states on their actual backings. Don't rely on red text against black.
- Try the §2 serif candidates on titles and narrative headings, Source Sans 3 on prose and IBM Plex Mono on commands and figures. Choose by testing small sizes, numeral alignment, punctuation and long names. Self-host licensed subsets, reserve metrics, keep fallbacks readable and preload only what the opening needs. Define responsive scale, line length, spacing and breakpoints once.
- Give angular edges a worn metal highlight and a broken corner. Keep grain and scratches away from body text. Use SVG strokes or light CSS textures that tile without visible seams. Keep tables quiet even inside a boss theme.
- Freeze Button (label, action or href, emphasis, disabled), Table (caption, scoped columns, rows, numeric alignment), Divider (optional ornament slot), Card (heading, href, summary, safe picture, status) and Tooltip (trigger, description, stable ID). Use native links or buttons, one clear destination per card and real table semantics. Descriptions work by focus and tap, stay available while hovered and dismiss with Escape. Keep essential information in the page.
- Register a preview-only style guide through 00. Display every token and part, normal, hover, focus, pressed, disabled, empty and veiled examples where relevant, alongside dense text, long commands, wide tables and a missing picture. Exclude it from production and search.

## Islands

Style guide, Button, Table, Card, Divider, type and textures are static, 0 KB each. Tooltip uses native disclosure with a view enhancement for focus and dismissal, at most 2 KB gzip for the page.

## Done when

- [ ] `npm --prefix site run verify` checks all variants, accessible names, keyboard and tap dismissal, hidden guide routes in production and no document overflow at 320 px and 200% zoom.
- [ ] Inspect and attach desktop and phone pictures of the specimen sheet, a focused card beside a tooltip, and the densest table with web fonts loaded and blocked. Check the reading rhythm and the visibility of focus on both surfaces.
