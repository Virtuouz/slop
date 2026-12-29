# 35 · Take a new player from installation to the first fight

## Why

Let a newcomer choose mods, a returning player check a combat rule and a server operator find a command without wading through the same introduction. See [the design, §§1, 3 and 12](../website-design.md).

## Where it lives

- Own `site/src/features/guide/` — `entry.ts`, `Guide.astro`, `Start.astro`, `Combat.astro`, `Mods.astro`, `Reference.astro`, `guide.css`, `copy.ts` — and `site/checks/guide.mjs`.
- Port free pages and mod lists from `wiki/lib/site.mjs` and technical presentation from `wiki/lib/reference.mjs`. Use 00’s `getSite()` for `wiki/texts/pages/{start,combat,fighting,loot,tiers,performance}.md`, keywords, mods, makers, settings and commands under `wiki/texts/`, the matching facts and expanded examples. Consult `wiki/test/reference.test.mjs`.
- Start after prototype approval with 03’s Guide routes, 00’s validated document blocks and 05’s media handling. Handle remaining Guide editorial routes through the same article view. Cross-link 33 and 34 by route key.

## Build

1. Give the four Guide entrances a direct question each. Getting Started leads from version and release availability through loader, dependencies and first nights. Show only verified installation options. If unreleased, send readers to documentation and progress. Mods and Installation lists core and each module, server/client requirements, optional integrations, setup and current status.
2. Break Combat and Loot into linked headings for movement, combat mechanics, fighting advice, tiers, keywords and rewards. Carry over the difference between shared and personal drops, playable clips, stills and text fallback. Connect to actual ability and item entries.
3. Build Technical Reference for makers, performance, commands and settings. Preserve tested examples, diagrams, timelines, bars and links. Group configuration by owner and file with defaults and reload/restart notes. Keep command syntax, optional arguments and permissions together. Render exact copyable text and stable heading anchors via `href()`. Apply the projected veil to command names, config paths and examples too.

## Islands

All four entrances, article bodies, contents, code and native disclosures are static (0 KB). Copy buttons hydrate on click (2 KB gzip) with announced success or selectable text on failure. No script needed to read any allowed example.

## Done when

- [ ] Run `npm --prefix site run verify` with this feature registered. Attach inspected captures and measured script sizes to the review.
- [ ] Follow Get Started to an individual mod, a loot question to a source and a maker example to its settings. Check a real configuration default, operator-only command and wildcard description against the data.
- [ ] Test a new mod fixture, changed argument, missing example and hidden command. The first two update automatically, missing content reaches the shared problems list and hidden strings stay out of links.
- [ ] Inspect desktop and portrait pictures of first nights, a combat diagram and the widest reference table. Check zoom, keyboard anchors and local code scrolling.
