# 43 · Make Astro the published site

## Why

Switch the whole project in one Pages deployment. Keep the working wiki available for rollback. This is the last issue of #641, after the owner has seen the finished candidate and all earlier checks pass. See [§§12–15](../website-design.md).

## Where it lives

Own **only** `site/publish-target.txt`, `site/release/switch.md` and `site/checks/switch.mjs`. Use 00's selector, existing `.github/workflows/wiki.yml`, Pages environment, `wiki/build.mjs`, `wiki/check-pr.mjs`, saved sample and live issue refresh without modifying them. Read 03's route inventory and 05's manifest through the verification reports. No layout, redirect, feature or workflow edits here.

## Rehearse

1. The issue agent records the last good wiki deployment, commit, workflow run, base URL and media manifest revision. In a temporary checkout exercise both selector states, an invalid target, a failed candidate and rollback. Verify only one Pages artifact can be selected and the PR job has no deployment path.
2. Rebuild from current main with `npm --prefix site ci`, `npm --prefix site run verify`, `node --test wiki/test/*.test.mjs` and `node wiki/build.mjs`. Run 40–41 against the integrated production build under `/slop/`. Confirm no missing feature registrations, proof-only destinations, local media URLs, leaks, broken internal links or uncovered wiki records. Confirm 42's instructions work.
3. Compare navigation and direct links across all sections, a tier, a hidden record, a command fragment, search, image variants and a released video with byte ranges. Check CDN integrity or the approved release fallback. Smoke-test without scripts. Check a retired path returns the useful 404 without a redirect. Keep both build outputs, old release assets and the old writer available.
4. Attach wide and phone captures of home, Bestiary, a fight, a reference table and 404 plus the check reports, proposed commit and recovery instructions. The owner reviews the candidate. The orchestrator verifies the evidence and resolves any failures with the file owners before merging.

## Switch and recover

- The agent prepares a separate PR adding the selector with the single line `astro`. The **orchestrator** merges it after approval and green checks, with other merges held through the verification window. No agent publishes by hand. The merge to main triggers the existing workflow, which fetches current issues, verifies the selected output and deploys **only** `site/dist` through the existing github-pages environment. Check that the queued run is for the selected revision. A superseding issue event must use the same current main selector.
- Until deployment succeeds, the prior wiki remains live. On failure before publication, check the live revision and revert the switch PR through review to restore normal wiki publishing while the cause is fixed. Never upload a partial site.
- The orchestrator checks the public project URL, current revision, deep links, search, visibility, mobile media and the 404 again. Verify a subsequent issue-triggered run refreshes status and keeps Astro selected. Record run IDs, observations and time in the issue.
- If the deployed version fails, the orchestrator merges a revert of this isolated PR, restoring the absent selector. The same main workflow publishes only `build/wiki`. Verify the original home and a deep wiki article, clip playback and issue refresh. Use manual dispatch on current main to retry a failed run. Keep the new site code for a corrected release. No DNS changes, old-address aliases or redirects.

## Islands

Deployment, checks and runbook are static, 0 KB. No client-side routing switch.

## Done when

- [ ] Attach the rehearsal log for both targets and the failed build. Show the previous deployment survived a rejected candidate.
- [ ] Record approval, selected SHA, successful Pages deployment, public smoke checks and subsequent refresh. Confirm wiki-note and the wiki tests still run on PRs.
- [ ] Verify rollback from the same codebase in rehearsal. Keep the issue open if production had to roll back.
