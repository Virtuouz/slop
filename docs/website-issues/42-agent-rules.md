# 42 · Keep updating the wiki as the last step of every task

## Why

Someone changing a move should know where the new number comes from, which sentence to reread and how to prove both sites agree before merging. See [the design, §§1 and 12](../website-design.md).

## Where it lives

- Own `wiki/README.md`, `CLAUDE.md` and `site/checks/agent-docs.mjs`. Keep the existing “The last step of every task” anchor. Put detailed examples in the wiki guide and link to them from the short agent rule.
- Read `wiki/{build,check-pr,clips}.mjs`, `wiki/test/`, `wiki/lib/{facts,texts,issues,problems,spoilers}.mjs`, `.github/workflows/{wiki,wiki-note}.yml`, 00’s site README and contracts and 05’s ingestion instructions. No workflow or package edits.
- Start after prototype approval once 00’s commands, 03’s addresses and 05’s media workflow are frozen. Verify against the integrated build before 43.

## Write and rehearse

1. Walk through a real ability change in a disposable checkout. Run `./gradlew build`, inspect generated `wiki/facts/`, rerun after the expected mismatch and commit changed facts with the mod. Find the corresponding section in `wiki/texts/`, use a supported numeric placeholder and reread the advice. Show the missing-section diagnostic and the exact fix. Trace it through the shared catalog and `getSite()` to a visible Dossier and attack entry.
2. Keep `node wiki/build.mjs`, `node --test wiki/test/*.test.mjs` and `node wiki/clips.mjs` in the loop. Document Node 24, `npm --prefix site ci`, `npm --prefix site run dev` and `npm --prefix site run verify`. Explain sample versus trusted issue data, warning versus build failure and how to inspect both outputs while the wiki stays live.
3. Show a stale clip, refilming, fingerprint update, 05’s one-time ingest and checksum verification. Explain the local and release fallback, the owner’s splash supply, manifest review and storage of heavy files outside git. Retain the current spoiler and editorial conventions, including checking text links against 03’s build-time mapping. Explain which contract owner to contact for a new data field.
4. State the same-PR rule and give a meaningful exception such as `Wiki: nothing to change, because only the order of log lines changed`. Generated facts or a site-only edit cannot satisfy the game-change check. Explain exceptions for art and tests. Document 43’s switch and rollback without claiming either has happened.

## Islands

Documentation and build-time checks only, 0 KB. No page or client code.

## Done when

- [ ] Check the guide’s anchors and commands automatically. Replay the example from clean inputs and verify both writers report the broken text and show the repaired value.
- [ ] Exercise `judge` with game plus facts alone, with a text edit, with an empty reason and with the example reason. Confirm the existing PR workflow still enforces those outcomes.
- [ ] Inspect the rendered instructions and desktop and phone pictures of the affected entry. Attach command results and the sample diff to review. Leave no example edits in the game or facts.
