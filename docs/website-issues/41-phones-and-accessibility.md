# 41 · Prove the site works by touch, keyboard and screen reader

## Why

A fight guide has to work one-handed in portrait and without seeing the model. Test whole tasks across components, including the handoff from a search result to a move and back. See [the design, §§5, 6, 10 and 14](../website-design.md).

## Where it lives

- Own `site/checks/accessibility.mjs`, `site/tests/accessibility/{routes,keyboard,touch,contrast}.mjs` and `site/tests/accessibility/manual.md`.
- Consult `wiki/site/{style.css,page.js,viewer.js}` for touch, zoom and focus behavior and `wiki/lib/site.mjs` for the textual alternatives. Exercise 00’s built pages and fixtures. No runtime CSS overrides or edits to another issue’s components.
- Start after prototype approval with 00’s browser checks, 01’s controls, 04’s contrast validation, 05’s media states and 06’s motion policy. Run the prototype first. Repeat on the complete build, including 37–39, before 43.

## Test journeys

1. Check narrow portrait from 320 CSS pixels, landscape, tablet and desktop. Zoom text to 200% and test reflow at 400% desktop zoom. Inspect portrait crop and focal point, safe areas, compact sticky navigation, visible anchor targets and overlays with the phone keyboard open. Keep scroll inside wide diagrams or tables only. Test a long loot row and an expanded attack.
2. Operate tiers, health selection, clip controls, full-screen model inspection, exit, item previews and menus by touch and keys. Require alternatives to drag, pinch and hover. Aim for 44 CSS pixel touch targets with separation. Check skips, headings, landmarks, labelled controls, visible focus, logical order and restoration after Escape. Verify that the page still scrolls around a viewer.
3. Exercise a desktop screen reader and a phone screen reader. Record device, browser, reader, action and actual announcement. Test live result counts, phase changes, table headers, model descriptions and protected content. Keep decorative effects silent and all advice available as text. Test effects off and reduced motion separately.
4. Check rendered text over the lightest and darkest crops, including changing themes and focus states. Require 4.5:1 for ordinary text, 3:1 for large text and essential UI boundaries. Use labels alongside color. Verify under forced colors and with missing artwork.

## Islands

Automated journeys, contrast checks and the manual script add 0 KB to all pages. Keep browser instrumentation in tests.

## Done when

- [ ] Fail verification for lost focus, unlabelled actions, page overflow and reproducible contrast failures. Include a deliberately broken test fixture. Report route, viewport, interaction and responsible issue.
- [ ] Inspect paired desktop and phone pictures of the Stage, sticky stats, tier selector, full-screen exit, expanded move, loot, map and search overlay. Include focus-visible and reduced-motion states.
- [ ] Record actual manual results separately from automation. Route each defect to the file owner and retest before signing off. List unavailable devices as outstanding checks.
