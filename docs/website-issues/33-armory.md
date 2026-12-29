# 33 · Inspect equipment in the Armory

## Why

Let players turn over a weapon in the workshop and see what the parts cost them. A player arriving from a loot table should land on the exact piece and immediately see its source. See [the design, §§3, 4 and 6](../website-design.md).

## Where it lives

- Own `site/src/features/armory/` — `entry.ts`, `Armory.astro`, `Catalog.astro`, `Workshop.astro`, `Item.astro`, `armory.css`, `filters.ts`, `inspect.ts` — and `site/checks/armory.mjs`.
- Port the presentations in `wiki/lib/{gear,sets,armor,site}.mjs` and inspect `wiki/site/weapon.js`, `wiki/test/gear.test.mjs`. Obtain gear facts, generated looks, acquisition and planned status, `wiki/texts/{gear,weapons}/` and `wiki/texts/items.md` through 00’s `getSite()` only.
- Start after prototype approval. Use 03’s Armory routes, 05’s media, 09’s single viewer and 12’s item previews. The homepage workshop teaser remains in 16.

## Build

1. Open a pool of warm light over the selected piece, with its catalog alongside. Link Weapons, Armor, Gems, Items and Trophies and the guide to finding gear. Preserve deep links to individual entries with `href()`. Keep a server-rendered index and source links back to encounters, distinguishing shared drops and personal bags.
2. Show the real assembled weapon with parts, material, rarity, roll ranges, effects, spells, sockets, tradeoffs and links to combo and heavy attacks. Give armor sets a directory and individual views through Catalog and Item. Show shells and linings on the figure, set bonuses, trims and trim materials. Give gems, named items and trophies their own effects, art where available and acquisition notes. Omit inapplicable fields. Label examples and planned gear. Do not invent rolls or simulate builds.
3. Filter by type and source. Selection replaces the inspection label, numbers and still together. Let the visitor rotate the existing model on request. Release it when switching pieces. With no model keep the sprite or text and full comparison table. Apply the shared veil before building choices or links.

## Islands

Catalog, item sheet and workshop poster are static (0 KB). Filters hydrate on view (5 KB gzip). Workshop controls hydrate on click (8 KB gzip plus 09’s deferred viewer once). Reuse 12’s preview budget.

## Done when

- [ ] Run `npm --prefix site run verify` with this feature registered. Attach inspected captures and measured script sizes to the review.
- [ ] Test an assembled weapon, a set, a gem, a trophy and a hidden entry. Change a fixture source or range and check both directions of the loot links. Verify planned gear retires when its issue closes.
- [ ] Inspect wide and portrait pictures of the lit weapon, an armor set with long bonuses and a text-only drop. Check keyboard selection, touch rotation, rapid switching and a no-script trip from loot to item to source.
