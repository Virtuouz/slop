# 36 · Turn project issues into a roadmap and changelog

## Why

Show players what changed, what is being worked on and what must wait. Preserve the path to the underlying issue without promising release dates. See [the design, §§3, 4 and 12](../website-design.md).

## Where it lives

- Own `site/src/features/development/` — `entry.ts`, `Development.astro`, `Roadmap.astro`, `Changelog.astro`, `development.css`, `filter.ts` — and `site/checks/development.mjs`.
- Port Progress in `wiki/lib/site.mjs` and its area filter in `wiki/site/page.js`. Use 00’s `getSite()` for the same projected rows, states, highlights and provenance as 16, sourced through `wiki/lib/{issues,spoilers}.mjs`, `wiki/sample/` and the mod titles in `wiki/texts/mods/`. No second GitHub request.
- Start after prototype approval with 00’s issue and visibility contracts and 03’s Development routes.

## Build

1. Lead with a small selection of player-facing changes, active work and upcoming encounters. Favor public gameplay, world and gear work with concrete titles over internal chores. Use existing labels and curated references. Link to evidence, relevant documentation and new footage only where associated. Show whether rows came from a saved sample or live build.
2. Separate In work, Next, Waiting and Planned on the roadmap. Keep area filters, counts, tracking markers and stable anchors for numbered rows. Each issue counts once even with multiple labels. Omit dropped work, pull requests and untrusted unlabelled submissions. Escape all issue text.
3. Group completed work by area in the changelog. Distinguish completed issues from shipped releases. Use verified completion dates if provided. The existing sample has no closure chronology, so use a clearly labelled issue-number order there. Do not infer dates from numbers. Apply visibility before totals, excerpts, filters, links and highlights.

## Islands

Landing, lists, counters and anchored rows are static (0 KB). Area and status filters hydrate on view (4 KB gzip), recompute visible counts and offer clear filters. Native section links work with scripts disabled.

## Done when

- [ ] Run `npm --prefix site run verify` with this feature registered. Attach inspected captures and measured script sizes to the review.
- [ ] Run a fixture through blocked, in progress, done, reopened and dropped. Compare the roadmap, changelog, homepage and linked content state after each build.
- [ ] Cover a duplicate, tracking issue, two areas, HTML-like title, hidden number, newly forbidden word, empty group and offline sample. Verify stable links under the deployment base.
- [ ] Inspect desktop and phone pictures of the landing, longest active list and filtered changelog. Read the group names without color and clear a filter with the keyboard.
