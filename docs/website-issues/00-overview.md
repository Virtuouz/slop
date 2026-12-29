# The Forbidden Bestiary · Build plan for #641

[Design and examples](../website-design.md) · [Start with issue 00](00-groundwork.md) · [Switch in issue 43](43-switch.md)

The homepage should make people want to play. Encounter pages should make them want to meet the creature and help them survive it. The Stage introduces it, the Dossier explains the fight and the Observatory shows the real model.

## Decisions of 29 December 2026

Use **Astro** in `site/` beside the published wiki. Use TypeScript, Tailwind and CSS custom properties, CSS for light motion and GSAP only for cinematic sequences. Keep the project's model viewer. A proposal for Three.js must identify a specific unmet need and account for its bytes. Use Pagefind for search, Sharp and FFmpeg at media ingest. Use new addresses with **no redirects**. These decisions and the waves below supersede the generator choice and suggested order in §§12 and 15.

Keep one content pipeline. The mods and generated facts determine mechanics, the texts supply explanations and the issues supply status. Review-era numbers and availability are examples. A page never opens a content file. Every mod change still ends with the wiki update or the existing reason in the PR. The old site keeps publishing until the orchestrator merges 43.

Heavy art, crops, layers and clips live outside git behind a CDN. The owner chooses the store, with R2 proposed. Commit the manifest and use the same resolver for local assets and the clips release meanwhile. Only Aveline has owner-supplied splash art. No invented paintings. Every feature must handle the six states in §11, including no public identity at all.

## Waves and handoffs

Use one agent and worktree per issue. The numbers identify ownership, not a serial queue. Start each row as soon as its prerequisites hold. Run the issues within a row together. Use the listed prerequisites for blocking relations when creating issues.

| Wave | Run in parallel | What must be finished and frozen first |
|---|---|---|
| 0 | 00 alone | Capture the current wiki baseline. Extract its data and validation once, prove plain pages, lock the stack and prepare the two build paths before parallel changes. |
| 1 | 01–06 | 00 passes with both writers. Freeze record IDs and projections, route kinds, layout slots, feature discovery, island lifecycle, component props, viewer lease, event and preference interfaces, fixtures and CI hooks. Use fixtures within this wave. 03 can map keys while 02 draws. 04 can test inheritance while 01 styles primitives and 05 prepares ingest. |
| 2a | 07–12 **and** 13–17 | 01–06 pass together. Freeze 01 token names and base props, 02 mark variants, 03 path table, 04 inheritance and contrast schema, 05 manifest fields and resolver states, 06 timing and cancellation behavior. Mock sibling components using 00’s fixtures. 13–17 can build against plain pages. 14 and 16 need the real 09 and 16 needs 12 before acceptance. |
| 2b | 18, 19, 20 | 07–12 pass together on fixtures, including section anchors, interruption, phase events, the single viewer lease and media fallback. Begin without waiting for the rest of Home. 19 integrates 14's explorer before review. 15 and 17 verify actual transitions and detail links against these pages. |
| Prototype review | Integrate 00–20 | The orchestrator walks Home, Bestiary, Aveline, all Creeper tiers including both bosses, and Celophane. Show the owner desktop and portrait pictures, a short motion and interruption recording, a script-off reference and performance results. Record the owner's decision and resolve requested changes **before any work on 21–42**. |
| 3 | 21–24, 25–30, 31–36 and 37–42 | Owner accepts the prototype. Freeze encounter and family slots, tier behavior, approved visual examples, projected search documents, reference anchors, visibility events and postbuild inputs. 25–30 reuse 19. 31–36 use existing records even while new skins land. 37–39 work against level and preference fixtures. 40–42 begin on the prototype and follow the incoming routes. |
| 4 | Integrated checks for 37–42 in parallel | Merge all features through 39. Freeze the final route, asset and anchor inventories. Rebuild indexes, test cross-page preferences and repeat performance, accessibility and agent walkthroughs against the same candidate. Return defects to their file owners and rerun affected checks. |
| 5 | 43 alone | All earlier issues accepted, full coverage and rollback rehearsal green, final candidate reviewed by the owner. One orchestrator controls the Pages target. Publishing two artifacts or switching during integration could expose an incomplete tree. |

## How the work stays separate

- The files in each **Where it lives** section are the write boundary. A named wiki source is read or ported through 00 unless explicitly assigned for editing. Use the parts another issue exports. Never patch a neighboring branch, regenerate its lockfile or append to a shared page by hand.
- 00 owns the layout, data, shared behavior contracts, typed component interfaces, discovery and workflows. 01 owns base tokens and primitive props, 04 theme grammar and defaults, 05 media schema and manifest writes. 03 supplies path values within 00's route contract. 06 supplies timing values within the token vocabulary. Individual theme values belong to 18–30. A new field goes to its owner with a fixture. Merge that change first, then resume dependent work.
- Register views by key in the owning feature. 00 composes Home in design order and mounts encounter slots. 19 supplies the family template. Each feature brings its own checks. Build output, review pictures, films and heavy assets stay out of git. Validate each branch against the last merged contracts and repeat on the combined preview.
- For visible work show drafts early. An issue closes after its own checklist passes and the agent and orchestrator have inspected the pictures at reading size and close up. Report measured results, missing evidence, defaults and owner decisions. No automatic acceptance on the strength of a screenshot or a green build alone.

## Script accounting

All numbers are proposed gzip limits in decimal KB. Static means 0 KB. On view includes initial shell startup and every import reached by scrolling. On click includes an equivalent keyboard or tap action. Count shared code once per route, including inline loaders and GSAP. Never preload an intent-only chunk.

| Initial allowance | KB |
|---|---:|
| 00 shell, preference and dispatch | 10 |
| 01–06 combined | 55 |
| 07–12 combined | 35 |
| Active page including all its sections and local effects | 35 |
| 37–39 combined | 20 |
| **Allocated** | **155** |

This leaves 25 KB before the strict **under 180,000 bytes** gate. Home's four issues together cap their own code at 27 KB even counting click handlers. 09's deferred viewer has a separate 90 KB ceiling and one active instance. Account for 37's on-demand search separately. 40 checks actual transfers through a full scroll and fails early loads. Meet §14's hero, LCP and layout targets on the prototype and again before release.

## Issue index

### A · Foundation

- [00 · Build Astro beside the live wiki](00-groundwork.md)
- [01 · Give the Forbidden Bestiary its look](01-look.md)
- [02 · Engrave the SLOP wordmark and controls](02-wordmark.md)
- [03 · Give every page an address and a way back](03-navigation.md)
- [04 · Turn a theme file into a readable encounter](04-themes.md)
- [05 · Publish art and footage once](05-media.md)
- [06 · Let the atmosphere move while the text stays still](06-motion.md)

### B · Shared parts

- [07 · Open the encounter on the Stage](07-stage.md)
- [08 · Make the Dossier quick to read](08-dossier.md)
- [09 · Study the game model in the Observatory](09-observatory.md)
- [10 · Use the health bar to study a phase](10-phases.md)
- [11 · Keep an attack in view while studying its timing](11-attacks.md)
- [12 · Separate shared loot from each player’s bag](12-loot.md)

### C · First prototype

- [13 · Open and close the homepage](13-opening.md)
- [14 · Let a familiar mob grow into a horror](14-tier-explorer.md)
- [15 · Frame the story bosses as cathedral windows](15-story-windows.md)
- [16 · Show the fighting, equipment, world and work in progress](16-home-sections.md)
- [17 · Browse the Bestiary without giving away a fight](17-bestiary.md)
- [18 · Aveline and the broken circlet](18-aveline.md)
- [19 · Creepers from embers to a walking furnace](19-creepers.md)
- [20 · Celophane at the scale of a player](20-celophane.md)

### D · Other encounters

- [21 · Morwenna beneath the black sun](21-morwenna.md)
- [22 · Ondine and the second mouth](22-ondine.md)
- [23 · Frater 474 and the Shadow Brothers](23-frater.md)
- [24 · Bula and the captive spirit](24-bula.md)
- [25 · Endermen and the torn sky](25-enderman.md)
- [26 · Evokers and the suspended ritual](26-evoker.md)
- [27 · Skeletons and the orbiting inscriptions](27-skeleton.md)
- [28 · Spiders and the strained web](28-spider.md)
- [29 · Witches and the swaying lanterns](29-witch.md)
- [30 · Zombies and the weight of a graveyard](30-zombie.md)

### E · Remaining sections

- [31 · Compare creatures at one scale](31-size-comparison.md)
- [32 · Trace the intended order and keep a personal record](32-progression.md)
- [33 · Inspect equipment in the Armory](33-armory.md)
- [34 · Find lands, places and events in World](34-world.md)
- [35 · Take a new player from installation to the first fight](35-guide.md)
- [36 · Turn project issues into a roadmap and changelog](36-development.md)

### F · Across the site

- [37 · Find an attack or command with Ctrl+K](37-search.md)
- [38 · Choose how much the Bestiary reveals](38-spoiler-levels.md)
- [39 · Remember the reader who came back for one number](39-field-guide.md)
- [40 · Enforce the speed budget on the built site](40-speed.md)
- [41 · Prove the site works by touch, keyboard and screen reader](41-phones-and-accessibility.md)
- [42 · Keep updating the wiki as the last step of every task](42-agent-rules.md)

### G · Publication

- [43 · Make Astro the published site](43-switch.md)
