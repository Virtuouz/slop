# 04 · Turn a theme file into a readable encounter

## Why

A family resemblance should survive the jump from leather to Nether Star. A reader should still recognize the same focus ring under ash or starlight. See [the design, §§2, 7–8 and 13](../website-design.md).

## Where it lives

Own `site/src/features/themes/` with `entry.ts`, `schema.ts`, `resolve.ts`, `contrast.ts`, `emit.ts`, `README.md`, plus `site/src/themes/global.json`, `site/src/themes/template/{story,family}.json` and `site/checks/themes.mjs`. Inspect `wiki/texts/{bosses,mobs}/` color fields, `wiki/lib/site.mjs` and `wiki/site/style.css`. Use 00’s getSite() for entity and family relationships. Only 18–30 author individual theme files.

## Build

1. Start on 00’s theme input and result contract. Freeze 01’s token names, 05’s asset references and 06’s effect names together before consumers begin. Document the accepted keys, allowed values, inheritance and two worked examples with expected output in README.md. Use in-memory fixtures until the encounter files arrive.
2. Follow §13 for colors, atmosphere (particles, environment, transition), ornamentation (crest, border, divider), hero alignment and media references. Focal coordinates come from 05. Use typed values and local identifiers for approved SVG and effects. Keep text, stats, spoiler decisions and feature availability in 00’s data. Never inject free-form CSS or arbitrary URLs from JSON.
3. Resolve global → story or family template → family if present → boss if present. Match `family/<singular>.json` and `boss/<id>.json`, including `boss/<family>-netherite.json` and `boss/<family>-nether-star.json`. Merge nested fields individually. Use explicit schema values for disabling inherited ornament. Check identities, references, levels, duplicate assignments and unknown fields. Reject illegal parents or cycles. Use inherited defaults for unfinished entries during migration and require one file per family and boss at launch.
4. Generate deterministic CSS custom properties scoped to the permitted theme root. Map visual accents independently of text and interactive roles. Keep two neighboring previews isolated. Include phase overrides in the checks. Omit protected themes from public bundles until permitted.
5. Compute contrast **after** resolution, including alpha compositing and hover, focus and selected states. Require 4.5:1 for ordinary text, 3:1 for large type, meaningful boundaries and focus. Require a proven scrim or solid text backing on variable artwork. Report file, inherited source, offending pair and ratio through 00’s problems list.

## Islands

Schema, resolver, contrast checks and CSS emission run at build time. Theme roots and specimens are static, 0 KB each. Issues 06 and 10 change state using the resulting attributes.

## Done when

- [ ] `npm --prefix site run verify` checks a story boss, an ordinary family tier, both boss overrides and a hidden boss. A partial color override retains the inherited divider. Invalid colors, unreadable inherited text, a bad crest ID and an orphan override fail with actionable locations.
- [ ] Inspect and attach desktop and phone pictures of the same specimen under contrasting story and family fixtures. Check adjacent cards, a selected phase, focused controls and dense figures over the brightest and darkest backings.
