# 12 · Separate shared loot from each player’s bag

## Why

Two players leaving the same fight need to know what they divide and what each receives. Make the chance and its conditions visible on the same line. See [the design, §§6 and 14](../website-design.md).

## Where it lives

Own `site/src/features/loot/` with `entry.ts`, `Loot.astro`, `DropTable.astro`, `ItemPreview.astro`, `loot.css`, `preview.ts` and `site/checks/loot.mjs`. Inspect lootTable, rewards and bossWeapon in `wiki/lib/facts.mjs`, bag and trophy presentation in `wiki/lib/site.mjs`, `wiki/texts/{items.md,pages/loot.md}` and `wiki/lib/gear.mjs`. Consume 00’s projected Loot(groups, items) before legacy string formatting. Start after 01–06. Use route keys for 33’s future Armory entries and 00’s plain references meanwhile.

## Build

1. Render two independently captioned 01 tables for shared drops and each player’s bag, with scoped Item, Quantity, Chance and Conditions headers. Explain who rolls each. Distinguish a confirmed empty group from unknown rewards. Include trophies, ordinary items, enchantment levels, named weapon variants and optional mod requirements only where present.
2. Use already resolved data for pool chance, relative weights including empty entries, count ranges and conditional rolls. Make the denominator clear for a named variant among weapon drops. Never add probabilities from independent rolls or parse a translated sentence. Mark an unconditional certainty as guaranteed. Preserve a small nonzero chance when formatting. Keep required mods visible even when the conditional chance is certain.
3. Use actual item sprites at crisp integer scales where available and meaningful text without them. Link via href() to the exact permitted item or reference anchor. Where no individual entry exists, link a known category or explain the plain item inline. Keep hidden names, thumbnails, destinations and previews out of projected rows.
4. Put a separate disclosure beside the link for a short accessible preview with name, source, effect and conditions as available. Reuse 00’s preview props and 01’s tooltip behavior. Permit focus, hover and tap, Escape dismissal and focus return. Keep previews within the viewport and leave primary links usable. On phones allow rows to wrap with labels attached. Keep all essential information outside the preview.

## Islands

Loot, DropTable, links and native preview contents are static at 0 KB. ItemPreview hydrates on view up to 5 KB gzip total for positioning, focus and dismissal, sharing 01’s existing primitives. No 3D or per-row script.

## Done when

- [ ] `npm --prefix site run verify` covers a story boss, a tier boss with a trophy, a conditional weapon, weighted empties, a quantity range, no bag and a veiled item. Change a fixture chance and verify only the correct group changes.
- [ ] Inspect and attach desktop and narrow phone pictures of both groups together, a long item with conditions and a focused preview at the last row. Follow the link with scripts off. Check at 200% zoom and with a screen reader that each chance retains the item and group context.
