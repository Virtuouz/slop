# 40 · Enforce the speed budget on the built site

## Why

A fast empty shell can hide an expensive first screen. Measure what the player actually receives and prove that the reference still works with scripts blocked. See [the design, §14](../website-design.md).

## Where it lives

- Own `site/checks/speed.mjs`, `site/tests/speed/{profiles,transfers,viewers,no-script}.mjs` and `site/tests/speed/budgets.test.mjs`.
- Compare with the static content produced by `wiki/lib/site.mjs`, stills from `wiki/lib/clips.mjs` and lifetime of `wiki/site/viewer.js`. Test built URLs, 00’s route inventory and 05’s manifest report. Read no project content directly.
- Start after prototype approval with 00’s automatic checks, CI browser and locked tools, 05’s byte checks, 06’s effects controls and 09’s viewer lifecycle. Run against the prototype immediately and expand automatically as features register. Require a full rerun before 43.

## Measure

1. Serve clean `site/dist` under the deployment base. Pin viewport, DPR, CPU and network throttling, browser version, sample data and media fixtures in the report. Test phone and desktop cold loads, including home, Bestiary, both prototype bosses, family, longest article and each additional template. Include an illustrated case even when a CDN is unavailable. Record missing assets separately.
2. For every route total gzip bytes for all automatically loaded scripts, inline code, shared dependencies, preloads and on-view imports through a complete scroll before activation. Count each transferred resource once. Check each component allocation and the route total. Report click imports separately and prove they wait. Count a prematurely loaded viewer against initial bytes and fail its timing check.
3. Check actual hero transfers including layers and duplicate fetches against 05’s ingestion report. Observe LCP and CLS with browser performance entries, collecting LCP before input and layout shifts through scroll. Use the median of three cold runs per profile for timing and stability. Save individual traces, offending URLs, byte totals and thresholds in CI artifacts.

| Gate | Pass |
| --- | --- |
| Initial JS | Below 180,000 gzip bytes. Allocate 10 KB to 00, 55 to 01–06 including GSAP, 35 to 07–12, 35 to the active page and 20 to 37–39. The 155 KB sum leaves 25 KB of headroom. |
| Hero | Below 500,000 bytes on mobile and 1,000,000 on desktop |
| Largest Contentful Paint | Below 2.5 seconds |
| Cumulative Layout Shift | Below 0.1 |
| Heavy viewers | At most one active, released on exit |

## Islands

All checks run outside the published page. Static test fixtures and reports add 0 KB of site script.

## Done when

- [ ] `npm --prefix site run verify` fails on each breached limit, including equality at strict limits. Test a duplicate hero, oversized automatic import and leaked viewer with isolated failing fixtures.
- [ ] Verify hero priority before decoration, poster-only listings, delayed clips, offscreen pause, cheaper phone effects and viewer disposal. Exercise repeated model/attack changes and back navigation.
- [ ] Block scripts and traverse menus, encounter stats, attack advice, loot, installation and reference anchors. Inspect desktop and phone load filmstrips and no-script captures for blank areas or displaced text. Return fixes to the owning issues and rerun the complete suite.
