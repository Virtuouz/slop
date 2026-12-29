# 03 · Give every page an address and a way back

## Why

Let someone who arrives at one attack reach its family, find installation instructions and return to the fight. Use [the design, §§3, 9 and 14](../website-design.md).

## Where it lives

Own `site/src/features/navigation/` with `routes.ts`, `entry.ts`, `Bar.astro`, `Menu.astro`, `Recent.astro`, `navigation.css`, `bar.ts`, `menu.ts`, `recent.ts` and `site/checks/navigation.mjs`. Inventory the page and anchor builders in `wiki/lib/site.mjs`, `gear.mjs`, `reference.mjs`, link handling in `wiki/lib/html.mjs`, `wiki/site/page.js` and links in `wiki/texts/`. Only 00’s getSite() supplies content.

## Address book

Start after 00 fixes route kinds, stable keys, href(), base handling and the static catchall. Supply the separately imported route table early. Exercise it against 00’s plain pages while 01, 02 and 05 finish. All paths below are relative to the configured base, including `/slop/` on Pages. Generate section indexes at each branch. Keep one canonical address per entity and preserve meaningful section anchors.

| Destination | Path below the base |
| --- | --- |
| Home, search, missing page | empty path, `search/`, `404.html` |
| Bestiary | `bestiary/`, `bestiary/bosses/`, `bestiary/bosses/<id>/`, `bestiary/families/`, `bestiary/families/<family>/`, `bestiary/families/<family>/<tier>/`, `bestiary/horrors/`, `bestiary/compare/` |
| Armory | `armory/`, then `weapons/<type>/`, `armor/`, `armor/sets/<id>/`, `gems/`, `items/` including trophies, `finding/`. Use stable fragments for individual parts, effects, gems, items and trophies on their owning reference |
| World | `world/`, then `biomes/<id>/`, `places/<id>/`, `events/<id>/`, `progression/` |
| Guide | `guide/`, then `start/`, `combat/`, `loot/`, `tiers/`, `keywords/`, `mods/<id>/`, `reference/` with `makers/<id>/`, `settings/<file>/#<key>`, `commands/<command>/#<subcommand>` below it |
| Other editorial pages | `guide/<slug>/` for fighting, performance and uncategorized pages. Assign stories tied to world events or places to their World branch once |
| Development | `development/`, then `roadmap/` and `changelog/` with issue anchors |
| Surprises | `veil/` and `veil/<opaque>/` for protected destinations. Apply before making any links or metadata |

Use stable project identifiers, normalize underscores to hyphens for public slugs and fail on collisions. Map related models and followers to stable fragments under the encounter, and moves to their attack anchors. Reserve a preview-only style guide path outside the production inventory. Family bosses keep their tier address from every listing. Resolve existing text links by source key and fragment **at build time** through 00, including embedded links in guides. No redirects, compatibility pages or copied old output. Route failures join the problems list with the source location.

## Navigation

Use 00’s header slot, 01 controls, 02 marks and 05 safe thumbnails. Keep SLOP, Bestiary, Armory, World, Guide, Development, Search and Get Started in order. Leave the search trigger usable as a link until 37 binds Ctrl+K. Preserve the preference slots. Over a scene put a local contrast scrim behind the bar. After the scene edge passes, compact it on an opaque surface without shifting content. Start compact on reference pages. Offset anchor targets for both bars.

Keep a real section link beside its menu disclosure. Give each menu one permitted picture, a short set of direct destinations and recent visits. Open by keyboard or tap, close on Escape or outside click and return focus. Collapse to an in-flow list on phones with a reliable close control. Persist a short deduplicated list of public entity keys locally, tolerate blocked storage, re-resolve every key against current visibility and clear stale entries when preferences change. Never store or request veiled previews.

## Islands

Links, marks and menu artwork are static, 0 KB each. Bar hydrates on view up to 2 KB gzip, Menu on click up to 3 KB and Recent on menu activation up to 2 KB. Use native disclosures without script.

## Done when

- [ ] `npm --prefix site run verify` crawls both bases, deep links and fragments, checks inventory coverage, duplicate slugs and broken links, and verifies a removed address returns the missing page. Test private browsing, expired history and a reduced spoiler level.
- [ ] Inspect and attach desktop and phone pictures of the clear bar, scrolled bar, open menu, keyboard focus and a deep-linked heading. Repeat with scripts disabled and ensure all five sections remain reachable.
