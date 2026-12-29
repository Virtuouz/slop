# 37 · Find an attack or command with Ctrl+K

## Why

A player looking up a move should arrive at its explanation, even if the boss page is long. Searching for part of a hidden name must never confirm it accidentally. See [the design, §§3, 9, 12 and 14](../website-design.md).

## Where it lives

- Own `site/src/features/search/` — `entry.ts`, `Search.astro`, `Dialog.astro`, `search.css`, `shortcut.ts`, `query.ts` — plus `site/postbuild/search.mjs` and `site/checks/search.mjs`.
- Use `wiki/site/page.js` and the entries registered by `found` in `wiki/lib/{site,gear,reference}.mjs` as coverage references. Consume 00’s projected documents and anchor inventory from `getSite()`, never the legacy search JSON.
- Start after prototype approval with 00’s Pagefind dependency, postbuild hook and level API and 03’s search destination and trigger. Test fixture level changes while 38 builds the selector.

## Build

1. Build separate Pagefind indexes for Blind, Guided and Complete in the postbuild hook. Feed only the allowed title, section text, type, approved thumbnail and canonical destination per projection, including fragments. Exclude chrome, internal samples, error pages and hidden payloads. Keep the Blind index public. Bind other indexes to 00’s opaque deferred payloads and exclude them from ordinary crawling. Keep generated files in the build output. Verify every target under the configured base.
2. Open the same labelled search from the bar, Ctrl+K or Command+K and the search page. Respect composition and existing editing shortcuts. Focus the input, trap dialog focus, support arrows, Enter and Escape, announce settled counts and restore focus. Use a dedicated full-screen phone overlay with the keyboard open.
3. Prefer exact names and identifiers, include kind and a short safe excerpt. Render untrusted text as text. Handle empty query, no match and network failure. Cancel stale work. On a level change discard results, pending callbacks and the old index instance before issuing another request. Never fetch a more permissive index speculatively.

## Islands

Browse links and search page are static (0 KB). Trigger and shortcut hydrate on view of the shell (3 KB gzip). Dialog and query logic hydrate on click or equivalent keyboard action (10 KB gzip), with Pagefind runtime and WASM capped separately at 120 KB gzip on demand. Report index transfers per query.

## Done when

- [ ] Run `npm --prefix site run verify` with this feature registered. Attach inspected captures and measured script sizes to the review.
- [ ] Find an attack, keyword, gem, setting, command and public issue at the correct anchor. Probe the built indexes directly for protected terms and test a downgrade mid-query. Recheck against the finished pages.
- [ ] Block Pagefind and disable scripting separately. Section directories remain reachable. Inspect phone and desktop pictures of a selected match, no results and a long command with visible focus.
