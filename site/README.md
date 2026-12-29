# Slop website groundwork

This is the static Astro proof for #641. The dependency-free wiki remains the published site. The proof exercises the data and extension points. The finished designs, media, navigation and interaction work belong to the following issues.

Use Node 24 from the repository root.

```sh
npm --prefix site ci
npm --prefix site run dev
npm --prefix site run build
npm --prefix site run verify
```

Dev prepares local inputs, starts Astro under /slop/ and refreshes on changes. Build cleans the private snapshot and dist, prepares assets and client modules, renders, runs postbuild hooks and checks the final site. Verify adds strict types, Node tests and Playwright when Chromium is installed. Run `npm --prefix site test` against an existing build. Without npm, `node site/scripts/prepare.mjs --data-only` exercises the catalog and projections alone. Try `npm --prefix site run verify-root` to check a root deployment.

Start with [the shared contracts](contracts.md). Enter through the home page, the directory at `proof/search/search/`, or `proof/boss/aveline/` below the configured base. The proof routes are temporary. No historical address redirects. Inspect the private address map and route report in site/.private after a build. Chromium captures go to build/review/shots under root and slop. GitHub provisions the headless shell with ci-browser. Run `npm --prefix site run test-no-browser` against a build to check the missing-browser fallback.

## Updating information

Read [the wiki guide](../wiki/README.md) first. Keep the Gradle facts loop, wiki text and media updates together with game changes. Both writers consume the original resources and the same dated issues. Optional watch, response and advice lines belong below an ability heading. The catalog checks their substitutions. Changes to a game mechanic still need a wiki update or a meaningful reason in the PR.

```sh
node wiki/build.mjs
for suite in wiki/test/*.test.mjs; do node --test "$suite" || exit 1; done
node wiki/clips.mjs fetch
```

The last command is optional locally. A missing local download uses the still or an unavailable state. Only ingest transforms heavy files. Run `node wiki/build.mjs --refresh-issues` deliberately to change the saved sample. Never use a live token for a preview. Trusted CI fetches one dated input with read-only permissions and sets WIKI_ISSUES for both writers.

## Publication

PR checks require both writers. Preview artifacts are separate from Pages. The default selected directory is build/wiki and a failed Astro preview leaves a valid wiki eligible for publication. Issue 43 alone adds site/publish-target.txt with one line containing astro. That selects site/dist and requires both writers, feature registrations, final checks and verification for the same revision. Revert the switch to publish the wiki again. Deploy only from trusted main after checking its current SHA. GitHub branch protection and deployment verification belong to the orchestrator.

Run `npm --prefix site run dev-smoke` to start Astro on loopback, fetch home, Aveline and the sword page, then stop. Missing Chromium skips browser specs. File checks still run.
