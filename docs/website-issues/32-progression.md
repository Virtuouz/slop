# 32 · Trace the intended order and keep a personal record

## Why

“Whom do I beat first?” and “Can I meet her in this world?” have different answers. Show both beside the path a player is following. See [the design, §§3 and 9](../website-design.md).

## Where it lives

- Own `site/src/features/progression/` — `entry.ts`, `Progression.astro`, `Branches.astro`, `progression.css`, `record.ts` — and `site/checks/progression.mjs`.
- Port the order and gate presentation from `wiki/texts/pages/order.md` and `wiki/lib/site.mjs` (gateText, METS). Use 00’s `getSite()` for the projected order, current spawn predicates from `wiki/lib/facts.mjs` and the mods’ slop_gate data, issue status and `met` from `wiki/texts/bosses/`.
- Start after prototype approval. Use 03’s World progression route, 08’s availability labels and 00’s visibility and preference hooks independently of 38.

## Build

1. Typeset the intended path as an ordered set of branches. Connect them with engraved lines on desktop. On a phone, repeat prerequisite links immediately above each target. Use `href()` for details. Each stop separately reports what is implemented, current gate conditions, natural availability and testing access. Leave unknowns explicit. When intent and code differ, show both.
2. Exercise the present branches with real data. Either top boss of a family counts once toward the distinct-family threshold for Aveline and Ondine. Morwenna needs both. Celophane follows the Ender Dragon. Bula and Frater 474 stand independently. Respect the supplied predicate tree and thresholds as they change. Veil protected stops, including lines, captions and requirements that would give them away.
3. Offer checkboxes for personal defeats including external prerequisites, a distinct-family subtotal and an undoable reset. Store only versioned stable IDs on this device. Ignore obsolete values, work in memory if storage fails and explain that progress is self-reported. Ticking a box changes neither game state nor published status.

## Islands

Path, key, text alternatives and status labels are static (0 KB). Record, restore and reset hydrate on view (6 KB gzip). Without scripts leave the complete allowed path readable and omit unusable controls.

## Done when

- [ ] Run `npm --prefix site run verify` with this feature registered. Attach inspected captures and measured script sizes to the review.
- [ ] Test two wins from one family, enough distinct wins, unchecking one, either half of a joint gate, the independent branch and a changed threshold. A satisfied command-only encounter still says so.
- [ ] Test reload, reset, corrupt storage and a visibility downgrade with checked hidden nodes. No hidden name survives in summaries or accessible labels.
- [ ] Inspect desktop branches and portrait reading order before and after a win. Follow a whole branch by keyboard and check the diagram with color removed.
