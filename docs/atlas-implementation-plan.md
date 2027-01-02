# Atlas and the POI authoring toolkit: implementation plan

Inspected commit: `9435437235581c750608dc9d01e9144ea28a8b14`. This is a plan. Nothing in it is built yet except where a
line says *implemented*.

**Labels.** *Documented*: a README or Javadoc says so. *Implemented*: read in production code. *Test-covered*: a test in
the repository asserts it. *Observed*: run for this audit, result seen. *Proposed*: new here. *Unknown*: not settled.
A test that was read but not run is called test-covered, never observed.

**Path short forms.** `P/` is `mods/poi/src/main/java/io/github/virtuouz/slop/poi/`, `T/` is
`mods/poi/src/test/java/io/github/virtuouz/slop/poi/`, `G/` is `mods/poi/src/gametest/java/io/github/virtuouz/slop/poi/`.
Numbers after a colon are lines at the inspected commit. Evidence files (E1 to E14, [section 8](#evidence-appendix)) are
disposable and not in Git; the appendix says how to make them again.

## 1. Recommendation and first milestone

**Build the toolkit around the planner that exists, and do it through one real family.** Keep small Python helpers that
write native files. Let the JVM planner, run without the game, be the only judge of whether those files work. Make
Atlas a small offline tool that deals with ideas only and never touches runtime. Put off a general source format, a
TypeScript core and a website.

What the audit changes compared with the design proposal:

1. **The engine ships no places.** `mods/poi/README.md:7` says so, and there is no `poi`, `purpose` or `style` file in the
   mod's production resources. It ships 20 rooms, three histories, three shapes and their furniture. The only
   production place in the repository is a two-room camp in an optional pack that is off by default
   (`mods/factions/src/main/resources/resourcepacks/frontier`). "Hundreds of families" starts at about zero.
2. **Locked, hidden and one-way doors are planned but never built.** Every doorway is cleared to air
   (`P/world/PlainBuilder.java:84-87`). All 157 marked doorways built in memory were air: 18 locked, 136 hidden, 3
   one-way (E7). The walk, the pictures and `explain` treat them as shut. Any brief with a secret cellar or a key is
   broken by this, and no check reports it.
3. **The offline loop can't see what authors use.** `poiPictures` rejects any pack that uses the mod's own rooms,
   furniture or histories (E5). With those files added in a probe, 1,000 plans of a real family take 1.8 s (E6).
4. **A story clue can vanish without a word.** The trial family lost its clue in 18 of 1,000 plans. All 18 were lost to
   the history "abandoned", none to lack of space (E8). Content alone can prevent it (a chest in the piece and a narrow
   second version: 2,000 of 2,000), but only an author who knows the trick and a check that counts will do so.
5. **One number can make a family impossible, with a misleading message.** If a building may have an upper floor, its
   main route never goes down, so a goal in the cellar fails for every seed (`P/planner/Levels.java:55-56`, E6).
6. **A one-scene outdoor place needs no engine work.** Vanilla structure data placed it at 8 of 8 spots (E9).

**First milestone: "The Tollhouse works".** *Proposed.* One family goes from a brief to a place that the game generates
by itself, with every step checked by a command.

| | |
|---|---|
| Input | `ninth_tollhouse` brief (section 5) and one Python source file |
| Output | A data pack in the test resources, a plan report as JSON, floor plans, block pictures, a game-test log |
| Commands | *Proposed:* `python3 tools/poi/build.py ninth_tollhouse`, `./gradlew :mods:poi:poiCheck -Ppoi=slop_trial:ninth_tollhouse -Pseeds=1000`, `./gradlew :mods:poi:runGameTest` |
| Evidence | 1,000 of 1,000 seeds have a plan; the clue is in every plan; at least 3 places generated on natural Overworld land have the clue as a block; pictures reviewed by someone who didn't draw it |
| Done when | T1 to T4 meet their acceptance criteria, and a fresh reviewer, shown only the pictures, says that it is a guarded toll point where something was kept back |
| Not in it | General format, catalog, website, hidden doors, shipping the family to players. Whether another agent can repeat it is tested next, in T9 |

A throwaway version of most of this already ran for the audit (E6 to E10), so the milestone is mostly turning
probes into tools. **First task: T1**, make the offline check see what the game sees ([brief](#first-three-briefs)).

## 2. Current architecture

### The pipeline in code order

| Step | Where | On failure | What is lost |
|---|---|---|---|
| 1. Source | Python in `mods/poi/tools/pieces.py` (furniture, 443 lines) and `mods/poi/src/test/resources/castle/make.py` (fixtures, 215 lines), or hand-written JSON | Python error | Nothing checks references here |
| 2. Discovery | Eight dynamic registries, `P/impl/PoiRegistries.java:48-57` | | They are read at world start. `/reload` doesn't reread them (`mods/poi/README.md:27`) |
| 3. Decoding | `P/impl/Loaded.java:26-47` wraps each codec; `P/mixin/RegistryDataLoaderMixin.java` does the same for broken JSON | File becomes an empty entry with an error; the rest loads | Nothing: the text names the field |
| 4. Validation and fallback | `P/planner/Catalog.java:144` (`Catalog.of`), `placeable` 426, `contradiction` 495 | `Problem(folder, id, message, leftOut)` at 103, logged by `P/SlopPoi.java:54-62` | Problems are text. No code, field path or severity beyond `leftOut` |
| 5. Site selection | `P/world/PoiStructure.java:118-160`, `P/site/SiteFinder.java:178` | `Refused(reason)` per position | **In world generation all reasons are dropped**: line 141 reads only `.found()` |
| 6. Planning | `P/planner/Planner.java:128-165`: theme, map, rooms, layout, furnish, walk, history | Up to 32 attempts, 12 with parts (25-28) | `Result` keeps only the **last** reason (159, 164). Every reason goes to an optional listener (160), which only the review command uses |
| 7. Saved plan | `P/world/SavedPlace.java:18`, written in `PoiStructure.plan` 199-245 | `No plan for … at …: reason` as a warning, spot stays empty | The attempts before the last |
| 8. Construction | `PlanPiece.postProcess` (`P/world/PlanPiece.java:104`), `P/world/PlainBuilder.java`, `P/world/outside/` | | Door marks (see above) |

Theme comes first and stays the same over retries (`StepContext.steadyRandom`, `P/planner/StepContext.java:53`). Every other
step draws from a random source made of seed, step name and attempt (48-49), so a new step doesn't reshuffle the others.
After a failed walk the planner goes back to the layout once, then to the start (`Planner.java:161-162`).

History runs **last**, after the walk, and walks the damaged house again (`P/planner/HistoryStep.java:47-79`). The design
proposal's order, where history shapes the building first, isn't how it works: history can only damage, remove, light
and repopulate what was planned.

### Trace 1, an ordinary POI: `samples:keep`

The sample is assembled from `G/../resources/data/slop_poi_test` for the offline tool.

1. `Poi` decodes `purpose`, `styles`, `histories`, `site`, `size`, `floors`, `rarity` and `max_mobs`
   (`P/planner/data/Poi.java:28-91`). `Purpose` allows 2 to 128 rooms (`P/planner/data/Purpose.java:89-92`).
2. `Catalog.of` drops missing styles, histories and optional rooms, and drops the place if a required room is missing.
3. `SiteFinder` tries 4 positions, the first within 4 blocks and later ones within 24 and smaller, and reads at most 400
   columns (`P/site/SiteFinder.java:47, 178-300`). `SurfaceSite.judge` refuses the void, lava, deep water, slopes and nearby
   cliffs (`P/site/SurfaceSite.java:43-91`).
4. `MapStep` draws the graph. `RoomStep` assigns rooms with at most 2,000 tries (`P/planner/RoomStep.java:31`) and reports the
   most common dead end. Hard rules are never dropped.
5. `Levels.of` spreads the graph over storeys, then `LayoutStep` lays out rooms in a footprint of at most 48 blocks
   (`P/planner/LayoutStep.java:34`).
6. `FurnishStep.fill` places each listed piece. **A piece that doesn't fit is skipped without a message**
   (`P/planner/FurnishStep.java:251`).
7. `WalkStep` removes up to 3 pieces if a player can't get through (`P/planner/WalkStep.java:16, 45-65`), then the layout is redone.
8. `HistoryStep` applies damage and removes pieces it reaches, but keeps chests and fireplaces (159-176).

*Observed* (E1): seeds 0 and 1 were drawn. Seed 0 is a tower of six storeys with a gate at the bottom and a lookout at
the top, doors and ladders where the map has connections. The sample palace had no plan for seed 1: `layout: floor 2 has
no room for all of its spots`. The task still ended with exit code 0.

### Trace 2, a multipart fixture: `test_castle:castle_on_a_hill` and `test_castle:village`

1. `make.py` deletes its `data` folder (line 7) and writes everything again, so it must only run on a copy.
2. `Poi.parts` names a `Parts` file. Its `purpose` is then only a name.
3. A structure builds a place with parts only if it names it: `PoiStructure.wanted` (91-95). So each needs its own structure
   and set. That is the "special registration".
4. `SiteFinder` hands over to `LargeSite` (`P/site/LargeSite.java`): 9 positions up to 24 blocks off, several heights each,
   and the place must stay within 128 blocks of the start chunk's middle (50, 244-246).
5. `Planner.forParts` (116-126) removes map and rooms and replaces the layout by `ComposeStep`, which plans every part with a
   small planner of its own (`P/planner/Composition.java`, `build`), joins them, then adds wall, tops and extra ways. Furnish, walk
   and history run on the whole.
6. The plan carries `Grounds`, so the land is shaped by the place and one structure piece covers all
   (`PoiStructure.java:258-265`).

*Observed* (E2, E3): the castle has four towers, a gatehouse, a yard, two wings, a hall and two cellar storeys; the village a
gate, a longhouse and four houses. 200 of 200 seeds had a plan for both (E4). The castle took 258 ms on average and 1.07 s
at worst, and 41 seeds needed more than one attempt. The commonest reason was "a player can get in and not out again". The
village took 11 ms.

### Two ways the game and the offline tool already differ

- **Game tests replace the furniture.** `G/world/TestMarkers.java:27-31` swaps in chests, spiders, fences and lanterns for
  ordinary places. In the early trial runs the Tollhouse had none of its own furniture or villagers because of this. A
  family test must run without that entrypoint.
- **Jigsaw depth 0 places nothing.** With `"size": 0` the Last Table had no valid start at 60 spots; with 1 it had 8 of 8.

### Where the documentation and the code differ

| Documentation | Code |
|---|---|
| `Door.java:11`: the mark says "what a locked, hidden or shortcut door is built as" | Nothing that builds reads it. README "In the world" does say "open doorways" |
| README, `shape`: shortcuts open from the inside, secrets are a hidden way, a locked door can't be walked around | True of the plan only |
| README, `floors`: 0 to 16 storeys down | Doesn't say that the main route never goes down if `up` may be above 0. Only the comment at `Levels.java:12` does |
| README, *The walk*: three pieces may be taken out | True, and silent. History can take more, also silent |

### Techniques worth reusing

| Exists | Use for POI |
|---|---|
| `T/planner/WikiPlacesTest.java` writes plans as JSON for the wiki (`wiki/facts/places.json`) | Model for the plan report |
| `T/world/SamePlacesTest.java`, `WeatheringTest.java` build into memory | Block pictures and block checks without the game |
| `T/planner/FurnishTest.java:89` (`shippedPieces`) loads real furniture offline | T1 |
| `/slop_poi explain <poi> <seed>` lists every attempt, `check` sweeps seeds | Same text in the offline report. `check` only reports places that fail over 10% of seeds (`P/planner/Checker.java:17, 97`) |
| `testbed/film/places.shots`, `testbed/film/castle.py` with `:testbed:runBossShots` | Fixed camera scripts and cut-open views in the real game. They need a screen |
| Skills `animation-review` and `animation-checks` | Independent viewers, one verdict form, checks proven on a good and a bad example |
| `tools/ci/affected.py` | Picks the modules a change touches and all that build on them; a new module is found by itself |

### Baseline

Toolchain: Temurin 25.0.5.1 (bytecode target Java 21), Gradle 9.9.4, Loom 1.20.2, Minecraft 1.21.1, Fabric loader
0.20.1, Fabric API 0.116.19+1.21.1, Python 3.12.3, Node 26.15.0, Linux. Branch `atlas-plan` at the commit above, no local
modifications. The machine was shared and busy (load 7 to 12 on 16 threads), so times are rough.

| ID | Command | Seeds | Outcome |
|---|---|---|---|
| E1 | `./gradlew :mods:poi:poiPictures -Pout=<evidence>/pictures-default -Pseeds=2` | 2 each of crypt, keep, palace | Passed, 62 s with configuration. One seed skipped, see trace 1 |
| E2 | the same with `-Pdata=mods/poi/src/test/resources/castle -Ppoi=test_castle:castle_on_a_hill` | 0, 1 | Passed, 11 s |
| E3 | the same with `-Ppoi=test_castle:village` | 0, 1 | Passed, 9 s |
| E4 | Probe `AtlasProbe` on both fixtures | 0 to 199 | 200 of 200 each |
| E5 | `poiPictures -Pdata=<trial tollhouse>` | none | **Failed, exit 1**: "there is no slop_poi:crates", "histories: there is no slop_poi:occupied", then `No such place; there are []` |
| E11 | `./gradlew :mods:poi:test --tests` for `PartsTest`, `ReviewTest`, `WalkTest`, `SamePlacesTest`, `LargeSiteTest`, `DataFilesTest`, `MapTest` | the tests' own | 55 tests, 0 failures, 78 s. `PartsTest` alone takes 38 s |

Limits: no client was started, so there are no in-game screenshots. The module's own game tests weren't run, only the trial
ones in E9 and E10. The full unit suite wasn't run.

## 3. Capabilities, gaps and corrected assumptions

Classes: **S** already supported, **C** content only, **T** offline tool, **E** engine extension, **O** optional
integration, **R** deferred research. Priority 1 is needed for the first milestone, 2 for the pilot, 3 later, – none.
"Owner" is the role that would own the change.

### Scenes, sites and discovery

| Requirement | Evidence | Limits | Smallest change | Class | Owner | Needs | Prio |
|---|---|---|---|---|---|---|---|
| Fewest rooms | `Purpose.java:89-92` rejects 1. *Observed*: "Value 1 outside of range [2:128]", and the place is left out (E12) | A hut with one room can't be a POI | None: use a vanilla structure, or a small entry plus the room | C | Content | | 3 |
| One outdoor piece | *Observed*: 8 of 8 spots as a vanilla jigsaw structure (E9) | Not seen by `/slop_poi` tools, styles or histories | A helper that writes the four files | C, T | Tooling | T5 | 2 |
| Surface terrain | `SurfaceSite.java`; of 200 spots 92 fit a watchtower, 63 a keep, 17 a palace (`docs/performance.md:105-114`, documented) | `max_slope` 3, water 1 deep, no cliffs | Tune per family; measure acceptance | S | Content | T8 | 1 |
| Cellars of several floors | `Floors` allows 0 to 16 down (`Floors.java:23-25`) | If `up` may be above 0, only side branches go down (`Levels.java:55-65, 148`) | Say so in the README and the check | S, T | Tooling | T1 | 1 |
| Goal in the cellar below an upper floor | *Observed*: 0 of 200 seeds in four versions (E6) | Message only says the spot "may not be on the floor the map puts it on" | `up: 0`, or a second part below; later a route that goes down | C, then E | Engine | | 3 |
| Way into the underground from above | `"shaft": true` builds a lined stair and a ruined head with posts and lanterns (`P/world/outside/Ground.java:223, 304`). Test-covered by `OutsideGameTest.aDryWayDown` and `thePathAndTheWayDownAreWalked` | Without it the door ends in rock (README "In the world"). 71 of 200 spots fit a large crypt with a shaft, 193 a small one without (documented) | Make `shaft` the default in the kit; check warns without it | S | Content | | 1 |
| Cave exposure | `UndergroundSite.java:46, 152`: at most 10% may be cave | Caves are carved later, so this is an estimate (README "site"). A building that opens into a cave on purpose isn't possible | None now | R | Engine | | 3 |
| Fluids | `UndergroundSite.java:145` refuses any fluid; cellars closed on all sides, test-covered by `StairsGameTest.noWaterRunsIntoACellar` | No flooded or lava places | None; keep out of briefs | S | | | – |
| Below a ceiling, islands | `BelowCeilingSite`, `FloatingIslandSite`; castle in the Nether test-covered (`LargePlaceGameTest`) | 23 of 200 Nether spots fit the test places (documented) | None | S | Content | | 3 |

### Size, terrain and buildings of several parts

| Requirement | Evidence | Limits | Smallest change | Class | Owner | Needs | Prio |
|---|---|---|---|---|---|---|---|
| Footprint and height | 48 wide for one building, 127 a part, 160 in all (`LayoutStep.java:34, 65`, `ComposeStep.java:12`); rooms 3 to 7 high, storeys 4 to 12 (`Parts.java:337`) | Wider sizes are cut silently | Warn when a size is above the limit | T | Tooling | T1 | 2 |
| Reach from the start | 8 chunks (`PoiStructure.java:64, 304-313`), checked again for large sites | "too large to be built" in the log, nothing built | None | S | | | – |
| Terrain volume | `most_moved` 400,000, at most 4,000,000 (`Parts.java:288, 295`) | Measured only 12 blocks apart | Report the amount in the site survey | T | Tooling | T8 | 3 |
| Joining buildings | `joins` open, secret or shortcut; beside, above, below, scatter (`Parts.java`) | A join without a fitting spot is left out without a message | Report it in the check | T | Tooling | T1 | 2 |
| Wall walks | Wall at least 3 thick, level yard only (`mods/poi/README.md:95`) | 17 castle attempts failed with "can't be reached from any tower" (E4) | None | S | Content | | 3 |
| Storey alignment | One storey height for all parts | On a slope buildings have own heights, but only as far apart as the way between them allows (`Composition.java:417-418`) | None | S | Content | | 3 |
| Cliffs | *Observed* on invented land (E13): the village always plans, but buildings are never more than 19 blocks apart in height; on a 48-block cliff one stood 44 blocks off its ground | The planner doesn't refuse; the result only looks wrong | Report distance from ground; real cliff support is research | T, then R | Engine | R1 | 3 |
| Special registration | `PoiStructure.wanted` 91-95 | Parts need an own structure; ordinary places may have one too through `pois` | Generate these files | S, T | Tooling | T10 | 2 |

### Rules, routes, furniture and history

| Requirement | Evidence | Limits | Smallest change | Class | Owner | Needs | Prio |
|---|---|---|---|---|---|---|---|
| Hard and soft room rules | `requires`, `prefers`; `P/planner/RoomRules.java`, `LayoutRules.java`. Test-covered | 32 attempts, then the spot stays empty | None | S | | | – |
| Order of lock and key | Planned and walked (`Walkthrough.java:348-381`) | **Not built.** There is no key item | T7; what a key is must be decided | E | Engine, owner | Q3 | 2 |
| Hidden and one-way routes | The same; 136 hidden and 3 one-way doorways built as air (E7) | **Not built.** The walk still proves the open route is complete | T7 | E | Engine | | 2 |
| Escape | "a player can get in and not out again" (`Walkthrough.java:513`) | | None | S | | | – |
| Mob clearance | Guards stand only on free cells with space above (`FurnishStep.java:671-679`), walk checks room for them | Only as tall as two blocks; a boss slot has its own size | None | S | | | – |
| Furnished interiors | 68 pieces, 20 rooms, style swaps by `Furnishing` | Skipped pieces are silent | Report the share placed per piece over the seeds | T | Tooling | T1 | 1 |
| Required object or clue | No such field. *Observed*: 982 of 1,000 (E8) | The loss comes from `HistoryStep.furniture` 159-176 | A chest in the clue piece, a narrow second version and a room at least 4 wide: 2,000 of 2,000. T6 for clues that can't have a chest | C, later E | Engine | | 2 |
| Deterioration | burned, abandoned, occupied shipped; `HistoryTest` and `WeatheringTest` | Three kinds. History runs after planning | New kinds only if a family needs one | S | Content | | 3 |
| Visual variation | Style roles, roof and window shapes, piece variants | No style is shipped. Style and layout can be drawn separately, so one skeleton can look quite different | Styles are the pilot's first shared assets | C | Content | | 2 |

### Running worlds

| Requirement | Evidence | Limits | Smallest change | Class | Owner | Needs | Prio |
|---|---|---|---|---|---|---|---|
| Reload or restart | `SlopPoi.java:31-35`: settings, loot, tags and furniture structures follow `/reload`; the eight file kinds need a restart (README 27) | An agent in a running game sees old files | The offline loop, not a hot reload | T | Tooling | T1 | 1 |
| Missing resources | `Catalog.of`; unknown style, optional room or history is only dropped | The offline tool accepts any block, mob or loot id (`PictureTool.java:109`, `Examples.EVERYTHING`) | Check against the real registries | T | Tooling | T1 | 1 |
| Optional mods | Runs without core; `PlaceRules` checks for the class first (`P/world/PlaceRules.java:26-31`) | | None | S | | | – |
| Collisions | Other structures checked through `OtherStructures`; ring placements such as strongholds aren't (README "Large places") | | None | S | | | – |
| Old saves | The whole plan, style, history and land are saved (`SavedPlace.java:25-36`); an unreadable plan is kept with a warning (`PlanPiece.java:55-64`). Test-covered by `aSavedPlaceIsFinishedAsItWas` | Started places keep their plan but are built by the builder of today | Any builder change needs the saved-place test | S | Engine | | – |
| Same result after changes | Recorded hashes for plans and blocks, `T/world/SamePlacesTest.java:77` | Any new family in a shared structure changes what stands at spots not yet generated | Say so in release notes; new families in new sets where possible | S | Release | | 2 |
| Chunk order | `everyOrderOfChunksDrawsTheSame` (test-covered); a builder can only write (`P/world/Canvas.java`) | | None | S | | | – |

### Inhabited places

| Aspect | Possible now | Limits | Class | Prio |
|---|---|---|---|---|
| Static evidence | Beds, tables, food, rooms in use, history "occupied" | | S, C | 1 |
| Residents | *Observed* (E10): villagers named as a room's mobs are placed, stay, and within 10 s all nine had a home and eight a job with two trades | The furniture picks the job: barrels and a smoker made seven fishermen and a butcher | S, C | 2 |
| Schedules | Vanilla villagers have one; they had claimed their beds | Not watched over a day. Whether they can leave through the built doorways and keep to the place is unknown | R | 3 |
| Factions | `Deployment.register` in `mods/factions/src/main/java`, lines 49-62, fills boss slots with a squad | Off by default, fights, no peaceful behaviour | O | 3 |
| Occupations | Structure tag `slop_occupations:manned` (`Chances.java:26` in `mods/occupations`) | By **structure**, so families that share one can't differ | O | 3 |
| Trade | Vanilla trades of employed villagers | No own traders | S | 3 |
| Relations between places | Only distance: `apart`, `spawn_distance` | No "near its predecessor", no shared state. Would need a registry of places | R | 4 |

### Other integrations

| Mod | Hook | What it allows |
|---|---|---|
| Biomes | `BiomePlaces` in `core` (`api/biome`), used by `PlaceRules.java:48-51` | Chance, allowed ids and style weights per biome |
| Core, Bosses | `BossSlots` in `core` (`api/poi`) | One boss or group per slot, asked when a player is near |
| Fortune | Structure tag `slop_core:shared_place`, already holding the POI's own | Shared loot for a group |
| Titles | `slop_titles:place`, by structure | A title only for families with a structure of their own |
| Events | The Lantern Line leads to structures of the `slop_poi` namespace or its tag (`LanternLine.java:170-186` in `mods/events`) | Families in another namespace must be added to `slop_events:lantern_line_leads_to` |

### Where a picture and the game can disagree

| Stage | Differs from the game in |
|---|---|
| `poiPictures` | No shipped rooms, histories or furniture, any id accepted, flat land, doors drawn by mark although built as air |
| `/slop_poi place`, `grid` | Real blocks, but where you point: no site search, no biome rules, the chosen seed on a flat site |
| `/place structure` | Site search and biome rules, but not the spacing, and the chunk already exists |
| Natural generation | The truth. Caves, trees and other structures come later than the plan |
| Screenshots | Only the seeds and angles taken. Testbed shots use prepared worlds |

### Corrected assumptions

| Assumption in the proposal | What the code says |
|---|---|
| Atlas extends an existing catalog of places | There is none. Styles, purposes and families all have to be made |
| History shapes the building | It damages and repopulates a finished plan |
| Secret routes are an engine feature to use | They are planned and checked, not built |
| A failed site is reported | Only failed planning is. Site refusals in world generation are dropped |
| More families make the world richer | On the default grid they only make each family rarer: one spot per 24 by 24 chunks for everything (`P/world/PoiPlacement.java:36`, `worldgen/structure_set/places.json`) |
| A browser can preview plans if the rules are ported | The real planner runs without the game in milliseconds, so there is nothing to port |

### Hard blockers

One requirement really needs the engine: marked doorways (T7). T6 is the smaller wish, for clues that no chest can carry,
and can wait until a family needs one.

| | T6: things that must be there | T7: marked doorways |
|---|---|---|
| Contract | `piece` gets `"keep": true`: history never removes it. A room can list `"needs": [piece ids]`; if one can't be placed, the attempt fails with `furnish: <room> has no room for <piece>` | The builder reads `Door.mark` and `Stairs.mark`. Hidden: a style role `hidden_door` that opens by hand from both sides. One-way: opens from the `from` side only. Without the role, today's open doorway stays |
| Won't do | Fixed coordinates, quest state | Key items, redstone puzzles |
| Tests | Clue in 1,000 of 1,000; a room too small fails with that message; `SamePlacesTest` unchanged when neither field is used | Each mark in a built place; the walk still passes; saved places finish |
| Fallback | The chest, the narrow version and the wider room, which gave 2,000 of 2,000 | Leave locks out. Build hidden ways as open side passages and call them that in the brief |

## 4. Architecture

### Options

| | A. Python kit, JVM check *(recommended)* | B. TypeScript core with CLI and browser | C. Everything in the JVM |
|---|---|---|---|
| Idea | Families are small Python files using shared helpers, as `pieces.py` and `make.py` are today. A command-line check runs the real planner. Atlas is a Python script over JSON tables | Brief, compiler and concept tool in TypeScript, shared with a website. Checks still call the JVM | Java or Kotlin builders in a tools module write the files through the mod's own codecs |
| First cost | Low: both halves exist and ran for this audit | High: new toolchain, a compiler and types for eight formats before the first family | Medium: builders for eight formats |
| Languages | Python writes, JVM judges; the border is the native file format, which is already public and strict | Three: TypeScript, JVM, and Python for furniture | One |
| Testing | Same outputs byte for byte, then the real codecs | The same plus tests that the types follow the codecs | Best: a wrong field doesn't compile |
| Drift | Helpers can lag behind the codecs, but a wrong field fails the check at once (`Fields.strict`, `P/planner/data/Fields.java:51`) | Highest: a second description of the formats, and the temptation to port the planner | None |
| Agents' loop | Seconds | Seconds, plus the JVM | A Gradle compile per change |
| Distribution | Only needs Python; players get finished packs | Best for players | Needs the checkout |
| Upkeep | Two scripts grow into one small library | A package, its build and its updates | More code than files it writes |

**Choose A.** It adds the least, and the planner stays the only source of truth about what works. Atlas stores its
vocabulary and ideas as plain JSON, so a later website can read the same tables without the Python code.

**What would change this:** B, if players use the concept tool before the pilot ends, or if it must run in a browser with
no server. C, if more than about one in five check failures in the pilot are misspelled or outdated fields
*(provisional)*.

### Components *(proposed)*

```mermaid
flowchart LR
  V[Vocabulary tables] --> A[Atlas: ideas]
  C[Catalog index] --> A
  A -->|approved idea| B[brief.json]
  B --> F[family.py]
  K[Kit: poi_kit.py] --> F
  L[Shared rooms, furniture, styles] --> F
  F -->|build| N[Native files and manifest]
  N --> P[poiCheck: real planner, no game]
  P -->|plan report, floor plans, block pictures| R[Review]
  R -->|corrections| F
  N --> G[Game tests: natural placement]
  G --> R
  R -->|accepted| C
  N --> W[Runtime: SLOP POI]
```

Atlas and the kit never run in a game. Runtime reads only native files, so a server needs neither Python nor a network.

### Repository layout *(all proposed unless marked)*

```text
tools/poi/
  poi_kit.py            shared helpers: piece, room, purpose, part, poi, structure, scene
  build.py              one family or all: brief + family.py -> native files + manifest
  catalog.py            index, similarity, gaps, reservations
  atlas.py              ideas: generate, explain, reroll, export a brief
  vocabulary/*.json     axes, values, what excludes or implies what
mods/poi/                (exists) engine, shared rooms, furniture, histories
  tools/pieces.py        (exists) moves its writer into poi_kit.py, keeps its data
  src/test/resources/families/<id>/     milestone families, until mods/places exists
mods/places/             new data-only mod, after the owner agrees (Q1)
  families/<id>/brief.json, family.py, manifest.json, review/
  src/main/resources/data/slop_places/...   generated, tracked, one folder per family
.agents/skills/poi-author/, poi-review/
```

### Who owns what

| Artifact | Source of truth | Who edits | Generated? |
|---|---|---|---|
| Runtime meaning of a file | Codecs in `P/planner/data` | Engine | No |
| Family intent | `brief.json` | The family's author | No |
| Family content | `family.py` | The family's author | No |
| Native JSON and NBT of a family | `family.py` | Nobody by hand | Yes, tracked, with hashes in `manifest.json` |
| Structures, sets and tags naming many families | The families' briefs | Nobody | Yes, **at build time, not tracked** |
| Catalog index | Briefs and manifests | Nobody | Yes, not tracked |
| Shared rooms, furniture, styles | `mods/poi` or the kit's library | A library change of its own | Furniture NBT, as today |
| Reservations | `families/<id>/brief.json` with `status: "draft"` | The author | No |

Generated per-family files are tracked because reviewers and released jars need them and two authors never touch the same
file. Files that list many families are made at build time, since there every author would edit the same lines. Gradle
would do this in `processResources`, as it already adapts resources for game tests (`build-logic/src/main/groovy/slop.mod.gradle:72-96`).

### 4.1 Atlas: making ideas

An idea is a set of choices on eleven axes: site, scale, purpose, civilization, architecture, history, occupants,
activity, emotion, rarity and creative freedom. Each axis has a state:

| State | Meaning | Set by |
|---|---|---|
| `open` | Drawn freely | Default |
| `preferred` | Weight raised, may lose | User or brief |
| `locked` | Fixed | User |
| `excluded` | These values never | User |
| `derived` | Follows from other axes, with the rule that did it | The vocabulary |

Order of power: `locked` and `excluded`, then `derived`, then `preferred`, then chance. A derived value never overrides
a locked one. That is a conflict, and the tool stops and says so; it doesn't quietly pick one.

**Seeds.** The concept seed chooses ideas. The structure seed chooses a layout of a finished family (the seed of
`/slop_poi place`). They never meet: a family's files depend on its source, not on the concept seed, and the world seed
only on the files. The brief records the concept seed only to show where the idea came from.

**Rerolls.** Each axis draws from its own source: hash of concept seed, axis name and that axis's reroll count. This
is the planner's own trick for steps (`StepContext.java:48-49`), so a reroll changes one axis and whatever is derived from it.

```text
$ atlas.py new --seed 41 --lock site=roadside --lock purpose=tollhouse --lock scale=scene --want secret=cellar
CONFLICT A-C01  scale=scene (locked) allows no rooms; purpose=tollhouse (locked) needs office, quarters
  ways out: unlock scale (small fits) | unlock purpose (toll stone, abandoned barrier fit)
$ atlas.py new --seed 41 --lock site=roadside --lock purpose=tollhouse --lock scale=small --want secret=cellar
#41.0  The Ninth Tollhouse
  locked     site roadside · purpose tollhouse · scale small
  preferred  secret cellar (kept)
  drawn      architecture timber frame · history in service, corrupt · emotion unease · occupants toll guards
  derived    floors up 0, down 1   because goal=cellar (rule R-017)
  score 0.81 fit 0.9 · novelty 0.74 (nearest: none) · feasible 1.0 (no engine gap)
$ atlas.py reroll 41.0 emotion
#41.1  emotion unease -> dry humor.  Kept: 10 axes.  Changed by derivation: none
```

*(proposed output)* Rule R-017 is real knowledge from this audit, and shows what the vocabulary is for: it knows engine facts
that ideas must respect, each with a link to its evidence. Ranking is a sum of three named parts (fit to preferences,
distance to the catalog, share of needs the engine supports), always shown. Creative freedom widens the draw for open
axes and lowers the weight of fit; it never loosens a lock.

### 4.2 Catalog

- **Family or variation.** A family has its own player decision and its own clue. Another style, history, size or room
  order is a variation and needs no new ID. Test: could a player who has seen one describe what is different to do here?
- **Stable IDs.** `<namespace>:<name>` of the `poi` file, never renamed after release, because saves, `left_out` and biome
  lists name it. The display title may change.
- **Status:** `draft` (reserved), `building`, `accepted`, `released`, `retired`. Retired families keep their files while old worlds
  may need their rooms for `explain`.
- **Reservation:** a pull request that only adds the brief. Two authors with the same ID collide in Git; two with the
  same idea collide in the similarity check.
- **Similarity** compares purpose, site, scale, route shape, room categories in order, encounter, reward, clue kind,
  style and occupants. Play counts twice as much as looks. Names don't count at all.
  A crypt with a new name and blocks scores as the same crypt.
- **Twenty crypts:** a batch may not hold two families above 0.6 similarity, nor any at 0.75 or more to an accepted one
  *(provisional; to be set from pairs that people judge during the pilot)*. Above it, the idea is offered as a variation.
- **Gaps** are counted over site, purpose, scale and activity. At least a quarter of each batch must have no combat.
- **Authored isn't seen.** The index has two columns: families accepted, and expected share of spots, worked out from sets,
  weights, rarity, biomes and measured acceptance. A hundred crypts that fit 5% of spots count as few.

### 4.3 Authoring

| | Thin helpers *(now)* | General source format *(later, if at all)* |
|---|---|---|
| Form | Python calling `room(...)`, `purpose(...)`, one call per native file | Brief compiled by rules into all files |
| Good at | Anything the engine can do, loops, copies of shipped rooms (`make.py:27-34`) | Bulk changes, upgrades |
| Bad at | Freer style between authors | Must be designed before we know what families need |
| Decision | Use for the pilot | Look again after 25 families. Build it only if most `family.py` files turn out alike |

The brief stays small and describes intent. It is checked against the result, not compiled into it.

```json
{
  "schema": 1,
  "id": "ninth_tollhouse", "title": "The Ninth Tollhouse", "status": "building",
  "fantasy": "The guards still take the toll. What they keep back is under the floor.",
  "decision": "Pay and pass, or find out where the goods go.",
  "scale": "small", "site": "surface", "combat": "light",
  "must_have": [
    {"clue": "delivery_mark", "block": "minecraft:target", "where": "confiscated"},
    {"route": "office -> quarters -> confiscated -> cellar"}
  ],
  "may_have": ["hidden_bypass"],
  "never": ["boss", "lock"],
  "concept": {"tool": "atlas 0.1", "seed": "41.0", "locked": ["site", "purpose", "scale"]}
}
```

A reusable component is a function in the kit that several families call. *(Proposed; the trial packs did this by hand.)*

```python
def clue(name, block, at="wall"):
    """A piece that abandonment can't remove: a chest keeps its whole group (HistoryStep.java:168)."""
    legend = {"c": "chest[facing=south]", "x": block}
    return piece(name, at, v(legend, ["cx"]), v(legend, ["c"], ["."], ["x"]))  # the second fits a narrow spot
```

`build.py` turns a call of it into these native files, the first of which the trial pack already used in this form:

```text
clue("delivery_mark", "target")
  -> slop_poi/piece/delivery_mark.json   {"at": "wall", "structures": ["slop_trial:delivery_mark_0", "slop_trial:delivery_mark_1"]}
  -> structure/delivery_mark_0.nbt       2 x 1 x 1: chest[facing=south], target beside it
  -> structure/delivery_mark_1.nbt       1 x 3 x 1: chest[facing=south], target above it
  -> manifest.json                       both paths, their SHA-256, kit version, hash of family.py
```

| Brief field | Native field | Asset job | Review assertion | Unsupported |
|---|---|---|---|---|
| `id` | File name of `poi`, `structure` | | ID unique | |
| `title` | `slop_titles:place`, if it has its own structure | | | Otherwise no title |
| `fantasy`, `decision` | | | Fresh viewers can say it | No runtime meaning |
| `scale` | `size`, `floors`, `room_count` | | Rooms in range | |
| `site` | `site.kind` and settings | | Share of spots accepted | |
| `combat` | `max_mobs`, `guards`, `boss` | | Mob count per plan | |
| `must_have.clue` | `pieces` | Furniture piece | Block in every plan | Needs a chest in the piece until T6 |
| `must_have.route` | `rules`: `main_route`, `after`, `end_of_main_route` | | Order on the map | |
| `may_have: hidden_bypass` | `shape.loop_kinds.secret`, `loops` | | Loop marked secret | Not hidden in the world until T7 |
| `never: lock` | No `locks` | | No locked mark | |
| `concept` | | | | Origin only |

**Schema changes.** `schema` is a whole number. `build.py` refuses a newer one and upgrades older ones in memory; a separate
command rewrites them in one commit per version. **Generated files.** The native codecs refuse unknown fields, so a file can't
carry a note that it was generated. `manifest.json` lists each output with its SHA-256, kit version and source hash instead.
**Manual edits** then show up as a wrong hash: the build stops with `K-204` and never overwrites. The fix goes into the source,
or the file is declared `"by_hand"` in the manifest and left alone. **Same output every time.** Sorted keys, sorted lists of
files, gzip without a time (as `pieces.py:418` does), no clock, no random numbers except seeded ones. CI builds twice and
compares. **Cycles** can't occur between families, since a family may use the library and never another family; within the
library, imports are checked. **Missing references** are found by `poiCheck` against real registries.

### 4.4 Validation

The cheap loop, in order. Each step stops the next one.

| Step | Command *(proposed)* | Time | Finds |
|---|---|---|---|
| 1. Build | `python3 tools/poi/build.py <id>` | under 1 s | Brief errors, manual edits |
| 2. Check | `./gradlew :mods:poi:poiCheck -Ppoi=<id> -Pseeds=200` | 10 to 20 s, mostly Gradle | References, planning, clues, routes |
| 3. Look | The same with `-Ppictures=3` | + 1 s | Shape, floor plans, real blocks |
| 4. One seed | `-Pseed=<n> -Pattempts` | as step 2 | Every attempt's reason |
| 5. Game | `:mods:poi:runGameTest` with the family listed | about 1 min (observed 54 s) | Site, natural placement, mobs, blocks |
| 6. Screenshots | `:testbed:runBossShots` with a shot list | minutes, needs a screen | How it reads to a player |

Block pictures without the game work today: the real builder writes into memory, and a crude renderer drew the Tollhouse
and the castle from that. 200 Tollhouses were planned and built in 1.1 s (E7).

**Structured errors** *(proposed)*. One JSON object per line, codes never reused:

```json
{"code":"P-101","severity":"error","family":"ninth_tollhouse","step":"layout","seeds":[0,1,2],"share":1.0,
 "file":"poi/ninth_tollhouse.json","field":"/floors/up","message":"cellar (goal) may not be on the floor the map puts it on",
 "hint":"With up > 0 the main route never goes down (Levels.java:55). Set up to 0."}
```

| Code | Meaning |
|---|---|
| `K-1xx`, `K-2xx` | Brief; generated files changed by hand |
| `R-1xx` | A reference is missing or of the wrong kind |
| `P-1xx` | Planning fails for more than the allowed share of seeds |
| `D-1xx` | The plan works, but a brief assertion fails (clue, route, mob count) |
| `D-2xx` | The plan relies on something the world doesn't build, such as a locked door |
| `S-1xx` | Site refused, with the reasons counted |
| `W-1xx` | Game test: planned and built blocks differ |

Exit code 0 is clean, 1 is a finding, 2 is a broken tool. Today a skipped seed ends with 0.

**What can be static.** IDs, references, brief against manifest, similarity, tags and sets, the list of mods needed. **Not
static:** whether a plan exists, where rooms end up, clues present, site acceptance, looks. A browser may show these results,
made ahead of time by the JVM, but must not work them out itself.

### 4.5 Working together

- **Skills:** two. `poi-author` (brief, kit, loop, error codes, what the engine can't do) and `poi-review` (modelled on
  `.agents/skills/animation-review`: look first, read later, PASS or BACK with one main fault, fresh viewers who haven't seen the
  brief). A third for Atlas only when it exists.
- **Handoff:** brief, `family.py`, manifest, `review/` with the JSON report, three pictures, seeds used and the reviewer's verdict.
  As in `animation-checks`, a check must fail a known bad example and pass a known good one, and missing data is a failure.
- **Small families:** one author, one branch, only `families/<id>/`. **Large ones:** one lead owns the `parts` file and the map of
  joins; others own the purpose of one part each and check it alone.
- **Shared library:** own pull request, listing every family that uses it; the check runs on all of those. Changing a shared
  room changes ungenerated places of every user. If in doubt, add a new room.
- **No shared registry** is edited by hand (4, "Who owns what"). Rooms can also join existing purposes by themselves
  (`joins`, `Catalog.java:326`), which helps the same way.

### 4.6 Players, later

A first player tool would be a static page over the exported tables:

1. *Guided:* "I want a quiet place by a river for two players". The page shows six ideas with the reasons for each.
2. *Batch:* no wishes, twelve ideas, no two alike above the batch limit.
3. *Compare:* two or three side by side, axis by axis, differences marked.
4. *Lock and reroll:* a lock on each axis, a reroll button on each and on all open ones.
5. *Save and share:* the link holds seed, locks and reroll counts, no server.
6. *Export:* the brief, for an author or an issue.

Ideas are shown as text and small icons, never as a building. A finished family shows its real pictures with the label
"built, seed 7". Nothing in between: a made-up picture of geometry would promise what nobody has planned. All this waits
until the command-line operations have been used for the pilot.

## 5. Agent workflow and case studies

### From an idea to an accepted family *(commands proposed)*

```sh
python3 tools/poi/atlas.py new --seed 41 --lock site=roadside --count 6   # ideas with reasons
python3 tools/poi/atlas.py brief 41.0 > mods/places/families/ninth_tollhouse/brief.json
python3 tools/poi/catalog.py similar ninth_tollhouse                      # stop if it's an old idea
# write family.py, reusing library rooms first
python3 tools/poi/build.py ninth_tollhouse
./gradlew :mods:poi:poiCheck -Ppoi=slop_places:ninth_tollhouse -Pseeds=200 -Ppictures=3
# fix by error code, repeat; then the whole sweep and the game
./gradlew :mods:poi:poiCheck -Ppoi=slop_places:ninth_tollhouse -Pseeds=1000
./gradlew :mods:places:runGameTest -Pfamily=ninth_tollhouse
```

| When this happens | Do this | Stop and ask when |
|---|---|---|
| `R-1xx` missing reference | Use a library asset or add the piece | The asset would be shared by others: library pull request first |
| `P-1xx` no plan | Read the reasons by count, not the last one. Change one number, run again | Five rounds without progress: cut a room or the scale |
| `D-101` clue missing | See which step lost it. History: a chest in the piece. Furnish: a narrower version or a larger room | The clue can't have a chest: T6 |
| `D-2xx` relies on something unbuilt | Change the brief openly, never hide it | The idea needs it |
| `S-1xx` under 10% of spots | Smaller footprint, more slope, other site | |
| Reviewer says BACK | Fix the one main fault, new reviewer | Twice for the same fault: fresh author |
| The tool breaks (exit 2) | Report with its output; don't work around it | Always |

### The Last Table

*A long table outside, set for twelve, with eleven chairs. Nobody is there.*

**Lightest way: vanilla, no engine change, no POI.** One NBT file, one template pool, one structure, one structure set.
The POI engine can't do it, since it wants two rooms, walls and a door. Pretending the yard is a second room would be the
artificial room the case forbids.

| | |
|---|---|
| Reuse | NBT writer of `pieces.py` (`structure`, line 395), stairs as chairs, candles and pots from the palette |
| Native output | `structure/last_table.nbt` (11 by 4, ground layer, chairs and table, settings); `template_pool` with one rigid `single_pool_element`; `structure` of type `minecraft:jigsaw`, `"size": 1`, `project_start_to_heightmap: WORLD_SURFACE_WG`, `beard_thin`; `structure_set` with `random_spread` |
| Evidence | *Observed* (E9) in a world with ordinary Overworld land, generated naturally: valid at 8 of 8 spots, 11 chairs each, 22 table blocks, none floating, none buried, no water inside the box |
| Missing | Nothing for the scene. It has no seed replay, styles or `explain`. The twelfth setting was placed and not checked by the test |
| Likely failure | **It stands in rivers.** 2 of the 8 were in the river biome at sea level, where the ground layer is a raft. `#minecraft:is_overworld` is too wide. *Recovery:* an own biome tag of open dry land, a test that fails on rivers. Also seen: `"size": 0` builds nothing and logs nothing; the kit must refuse it |
| Second risk | Trees: land within 6 blocks rose up to 8 above the table at one spot, probably canopy. Look at pictures before choosing forests |

Density is a choice here, since it has a set of its own. The trial used one spot per 8 by 8 chunks, far too many for play.

### The Ninth Tollhouse

*A small official front, guard quarters, and a cellar for goods that were never declared.*

A trial pack was written, corrected and generated. Mapping from intent to native files, with the values that worked:

| Intent | Native | Value |
|---|---|---|
| Small official frontage | `room/office`, category `entrance`, 3 to 7 wide; own piece `toll_counter` first, then `slop_poi:waiting_bench`, `slop_poi:writing_desk` | Required |
| Guard quarters | `room/quarters`, `defense`; `slop_poi:bunk_row`, `spear_rack`, `footlocker`; guards 1 to 2, loot `slop_poi:chests/barracks` | Required |
| Readable clue | `room/confiscated` with the piece `delivery_mark` (a target block by a chest); rule `after: [quarters]`, `main_route: true` | Before the cellar, seen on the way |
| Illicit cellar | `room/cellar` with `end_of_main_route: true` and `floor: {max: -1}`; `floors: {up: 0, down: 1}` | The goal |
| Mandatory accessible route | `route_length: 4`: office, quarters, confiscated, cellar, all open | Proved by the walk in every plan |
| Hidden bypass | `shape` with `loop_kinds: {open 0, shortcut 0, secret 1}`, `loops: 1` | In every plan |
| Variation | `slop_poi:storeroom`, `kitchen`, own `holding_cell`; rare `treasury`; histories `occupied` and `abandoned` | 4 to 6 rooms |
| Size | `size` 15 to 21 wide and long, 14 to 24 high | |
| Placement | `structure` of type `slop_poi:place`, `pois: [ninth_tollhouse]`, own set | Own density, own title |

How it went (E6, E8; 200 seeds for the first four, then 1,000 or 2,000):

| Version | Change | Plans | Clue present |
|---|---|---|---|
| 1 | Rooms 5 to 7 wide, 13 to 19 footprint, `up` 0 to 1 | 0 of 200: no room, or the cellar on a wrong floor | |
| 2 to 4 | Smaller rooms, larger footprint | 0 of 200: the cellar on a wrong floor | |
| 5 | `up: 0` | **1,000 of 1,000**, 955 at the first attempt, 1.8 s in all | 982 |
| 6, 7 | As 5, clue room at least 4 wide, then less competing furniture | 1,000 | 983 |
| 8 | As 5, with a chest in the clue piece | 1,000 | 998; the other two had no room for it |
| 9 | As 8, with the clue room at least 4 wide and a second version of the piece, one block wide and the mark above the chest | **2,000 of 2,000** | **2,000** |

Versions 2 to 4 followed the most frequent message and went nowhere. That is the case for error codes with hints.

*In the game* (E10): 6 of 9 spots had a natural Tollhouse on ordinary land. The clue block stood in all 6. Between 47 of 59 and
107 of 115 planned furniture blocks were there unchanged; the rest was not looked into (T3 does). Hidden doorways were air.

- **Reusable assets:** 3 shipped rooms (`storeroom`, `kitchen`, `treasury`), 11 shipped pieces, 2 histories, the
  `timber` test style, which needs a production version.
- **Missing:** hidden doors (T7), a styled roadside front. The site finder knows nothing of roads.
- **Likely failure:** the cellar message above. *Recovery:* hint P-101. Second: the bypass shows as an open door beside the
  clue. *Recovery until T7:* `"loops": 0`, or call it a side entrance in the brief.

### The Hanging Parish

*A settlement on a cliff, above the one that was there before.*

Where it breaks, in the order one meets it:

| Limit | Exactly where |
|---|---|
| Site choice avoids cliffs | One building: refused by `SurfaceSite.java:79-82`. Parts: `LargeSite` takes the position with the least land to move, so it moves away from the cliff or cuts it down |
| Terrain is levelled | `most_moved` 400,000 by default (`Parts.java:288`). Land is cut and filled, never left hanging |
| Height between buildings | `Composition.java:417-418`: at most half of what is left of the way between two buildings after taking off 6 blocks. *Observed* (E13): 19 blocks at most over the whole village, whatever the land |
| Buildings leave the ground | On a 48-block cliff one stood 44 blocks off the land at its middle, and the planner called it a success |
| Supports | Stilts start at drops of 6 (`Ground.java:13, 79-100`). They go straight down. No brackets, no beams into rock |
| Access | Ways between parts are doors, stairs inside, yard and wall walk. The yard climbs one block a step. No bridge, rope or outside stair |
| Predecessor | A part can be `below` another. It is part of the same plan: nothing knows an older, separate place |
| Reach | 160 wide, 128 from the start, all included |

**Version that works now: "the Parish on the Slope".** *Proposed.* A `parts` file with a sloped yard like the village fixture, a
church whose crypt is a part `below` the nave and built in an older style of rooms, 4 to 7 houses, no wall walk, `loops`
open. Settings: hillsides where buildings differ by up to about 16 blocks. Evidence: 200 seeds planned; no building more than
6 blocks off its ground; a game test at three natural spots; a walk from the gate to the crypt.

- **Native output:** one `poi` with `parts`, the `parts` file, purposes for gate, church, crypt and house, two styles, and a structure and
  set of its own, as every place with parts needs.
- **Reusable assets:** the `village` parts file, `porch`, `hearth`, `loft`, shipped `crypt_well`, `ossuary`, `burial_chamber`.
- **Missing for the full idea:** a site kind for cliff faces, parts attached to a wall of rock, outside stairs and bridges that the walk
  understands, supports into the rock.
- **Likely failure:** the plan succeeds and houses stand on tall stilts. *Recovery:* the check reports the distance from the
  ground; lower the allowed slope, and if fewer than 10% of spots remain, use the flat version.

**Research path (R1):** one cliff house as a single building first. A prototype `SiteKind` registered through
`SiteKinds.register` (`P/site/SiteKinds.java:33`), which a separate mod may do without touching the engine, picks a rock face.
Go on only if at least 5% of tried mountain spots fit *(provisional)* and a player finds the door without help.

### Finding and entering a place under the ground

Today a fully underground place with `"shaft": true` gets a ruined stone head on the surface with posts and lanterns, and a lined stair down
to its door (`Ground.java:223-330`). This is implemented and test-covered, but wasn't looked at in the game for this audit.
Without `shaft` nobody can find it except by digging, or through caves that happen to touch it. So:

1. Every underground brief needs a way in from above: a shaft, a building above with `floors.down`, or a part `below`.
2. The head is the only sign. It has to read from about 40 blocks; whether it does is unknown and belongs in the
   first underground family's review.
3. Signs further away (a map, a rumour, the Lantern Line) are optional extras. The Lantern Line already leads players to
   `slop_poi` structures.
4. Cost: 71 of 200 spots fit a large crypt with a shaft, 193 of 200 a small one without (documented). The two
   differ in size as well, so what the shaft alone costs is unknown. Count it in the density either way.

### A working settlement or a ruin with people in it

| | Populated ruin | Working settlement |
|---|---|---|
| People | Mobs at planned spots that stay | Each has a bed, a job and a path between them |
| Time | Nothing changes | Day and night look different |
| Loss | A death leaves a gap | Somebody notices or replaces them |
| Player | Fights or looks | Can trade, help or harm, with a result |
| Possible now | Yes | Partly: villagers took beds and jobs by themselves (E10) |
| Still open | | Whether they stay in the place, use its doorways, survive a night; own traders; memory of what the player did |

For the pilot: at most two families with villagers, on the surface, lit, with beds and one job block per resident chosen on purpose
(a barrel makes a fisherman). One test over a full day decides whether more follow.

## 6. Roadmap

### Dependencies

```mermaid
flowchart TD
  T1[T1 Check sees what the game sees] --> T2[T2 Tollhouse from source]
  T2 --> T3[T3 Natural placement test]
  T1 --> T4[T4 Block pictures]
  T2 --> M((Milestone))
  T3 --> M
  T4 --> M
  T1 --> T6[T6 Things that must be there]
  T1 --> T7[T7 Marked doorways]
  T5[T5 Scene helper, Last Table] --> T10
  T8[T8 Site reasons and survey] --> T12
  M --> T9[T9 Two skills]
  M --> T10[T10 mods/places and build-time lists]
  T10 --> T11[T11 Brief, manifest, catalog]
  T9 --> T12[T12 25 families]
  T11 --> T12
  T6 -.if needed.-> T12
  T11 --> T13[T13 Atlas ideas]
  T13 -.helps.-> T12
  T12 --> T14[T14 Pilot report]
  T14 --> T15[T15 100] --> T16[T16 500]
  T14 --> U1[U1 Player page]
  T14 --> R1[R1 Cliff] & R2[R2 Settlement]
```

**Critical path:** T1, T2, T3, milestone, T10, T11, T12, T14. T13 isn't needed for the first ten families, which can come from people.
**Lanes that run beside each other:** tooling (T1, T4, T5), engine (T6, T7, T8, which touch different files), content (T2, then styles and rooms),
process (T9). Only T6, T7 and T8 change runtime code.

### Tasks

Effort is relative: S below a day of one agent's work with review, M a few rounds, L must be split before it starts. Not a
time estimate. Uncertainty: low, medium, high. Commands are proposed unless they exist today.

**Immediate** (T1 to T5 and T8; T6 and T7 as soon as a family needs them)

| ID | Goal and limits | Files | Needs; beside; conflicts | Effort, uncertainty | Main risk; fallback | Accepted when | Negative case | Verify; evidence |
|---|---|---|---|---|---|---|---|---|
| T1 | `poiCheck`: shipped files merged under the pack, real furniture, real block and mob ids, all attempts counted, JSON, exit codes, piece survival, warning for unbuilt marks. *Not:* site search | `T/planner/PictureTool.java`, new `T/planner/PoiCheck.java`, `mods/poi/build.gradle`, README | None; T5, T8; `build.gradle` with T4 | M, low | Registry start-up without the game breaks on an update; keep the old task | Trial Tollhouse gives the same numbers as E6 and E8; sample packs still draw | A pack with `minecraft:no_such_block`, one with `up: 1` and a cellar goal: exit 1 with R- and P-code | `./gradlew :mods:poi:poiCheck -Ppoi=… -Pseeds=1000`; JSON report |
| T2 | Tollhouse as Python source and generated pack in test resources. *Not:* shipping it, a general format | `mods/poi/src/test/resources/families/ninth_tollhouse/`, `tools/poi/poi_kit.py`, `tools/poi/build.py` | T1; T4; none | M, low | Helpers grow too general; allow only what this family uses | 1,000 of 1,000 plans, clue in every one, pictures accepted by a fresh reviewer | Edit a generated file: build stops with K-204 | `build.py` twice, `git diff --exit-code`; report, pictures |
| T3 | Game test that finds natural spots of a family, loads them, compares plan and blocks. *Not:* looks | New `G/families/FamilyGameTest.java`, `fabric.mod.json`, `world_preset/flat.json` for the Nether slot, `tools/ci/halves.json` | T2; T4; `fabric.mod.json`, `halves.json` | M, medium | `TestMarkers` replaces furniture for the whole server: needs a switch or a second run; slow chunks | 3 places found in 20 spots, clue block in each, every other difference explained | A family with a biome that isn't there: clear failure, not a timeout | `./gradlew :mods:poi:runGameTest`; log and JUnit XML |
| T4 | Pictures from built blocks, outside and cut at each floor. *Not:* textures | `T/world/` new renderer, `PoiCheck` | T1; T2; `build.gradle` | S, low | Mistaken for the game; stamp "map colors, no light" on each | Castle and Tollhouse recognizable, under 2 s each after start | Empty plan gives an error, not an empty picture | `-Ppictures=3`; PNG |
| T5 | `scene(...)` helper and the Last Table. *Not:* a POI site kind | `poi_kit.py`, `families/last_table/` | None; all; none | S, low | Ugly on slopes; allow plains only | 8 of 8 natural spots with 11 chairs and 12 settings, none in rivers | `"size": 0` is refused by the helper | T3's test with a vanilla structure; log |
| T6 | `keep` and `needs` ([contract](#hard-blockers)) | `P/planner/data/Piece.java`, `RoomType.java`, `P/planner/FurnishStep.java`, `HistoryStep.java`, README | T1, and a family that needs it; T8; `FurnishStep` with no other task | M, low | More attempts per plan; drop `needs`, keep `keep` | Clue in 1,000 of 1,000 without the chest trick; old hashes unchanged | `needs` in a room too small: named reason | `:mods:poi:test --tests '*SamePlacesTest'` (exists) and `poiCheck` |
| T7 | Build hidden and one-way doorways. *Not:* keys | `P/world/PlainBuilder.java`, `P/planner/data/Style.java`, `Stairs` hatches | T1, looks approved by the owner; T6, T8; `PlainBuilder` | M, high | A hidden door nobody finds or that traps mobs; keep the role optional | Marked doorways built and opened in a game test, walk unchanged, old places finish | Style without the role: open doorway as today | `:mods:poi:runGameTest`; log, screenshots |
| T8 | Count site refusals by reason: in a command and as a survey | `P/site/SiteFinder.java` result use in `PoiStructure.java:141`, `P/review/PoiCommands.java`, `G/locate/SiteSurvey.java` | None; all; `PoiCommands` | S, low | Log noise in play; count only, one line on request | `S-1xx` shares for keep and Tollhouse over 200 spots | Poi only in a missing biome: "wrong biome 200 of 200" | `:mods:poi:runGameTest -PpoiSites=200` (exists); table |

**Pilot, 25 families**

| ID | Goal and limits | Files | Needs; beside; conflicts | Effort, uncertainty | Main risk; fallback | Accepted when | Negative case | Verify; evidence |
|---|---|---|---|---|---|---|---|---|
| T9 | `poi-author` and `poi-review` skills. *Not:* an Atlas skill | `.agents/skills/` | Milestone; T10; none | S, medium | Too long to be read; one page each | An agent without planner knowledge finishes a small family with them | It is given a brief with a lock and says it can't be built | Trial run; its report |
| T10 | Data-only mod `mods/places`, lists made at build time. *Not:* changes to POI | `mods/places/`, `processResources`, `settings.gradle` unchanged | Milestone, Q1; T9; none with others | M, medium | More modules to release; keep as built-in pack of POI | Two branches that each add a family merge without conflict; server without the mod behaves as today | Same ID twice: build fails | `./gradlew :mods:places:build`; both branches' merge |
| T11 | Brief schema 1, manifest, `catalog.py` index, similarity, gaps | `tools/poi/` | T10; T13; none | M, medium | Similarity disagrees with people; use as a hint only | 20 pairs judged by two people, tool agrees on 16 *(provisional)* | A renamed copy of the Tollhouse is flagged | `python3 tools/poi/catalog.py check`; table |
| T12 | 25 families in batches of five, a quarter without combat. *Not:* cliffs, keys | `mods/places/families/<id>/` each | T9, T11; up to five authors; only shared library | L, medium | Library changes block authors; freeze it within a batch | Each passes sections 4.4 and 7; no pair above the limit | A family made as a near copy on purpose is turned down | Sweep of all; reports, contact sheet |
| T13 | Atlas: ideas, conflicts, rerolls, reasons. *Not:* language models, pages | `tools/poi/atlas.py`, `vocabulary/` | T11; T12; none | M, medium | Bland ideas; people write briefs, the tool only finds gaps | Same seed same output; a reroll leaves other axes alone; 20 of 24 ideas judged usable *(provisional)* | The conflict of section 4.1 gives A-C01 | `python3 tools/poi/atlas.py selftest`; sample batch |
| T14 | Pilot report: measures of section 7, decision on format, density and scale | `docs/` | T12; none | S, low | Numbers too thin; say so, extend to 40 | Every threshold marked kept, changed or dropped | A measure without data is reported as missing, not as passed | Read beside the nightly data; the report |

**Scaling, 100 and then 500**

| ID | Goal and limits | Files | Needs; beside; conflicts | Effort, uncertainty | Main risk; fallback | Accepted when | Negative case | Verify; evidence |
|---|---|---|---|---|---|---|---|---|
| T15 | 100 families, sweep split over runners, density tiers (scenes, places, landmarks) with sets of their own. *Not:* a new placement type | `mods/places/`, `.github/workflows`, build-time lists | T14, Q2; authors in batches; workflow files | L, medium | A set with a structure per family tries them all at a bad spot (documented in `performance.md`), up to 190 ms each. Use one structure per tier and kind of site, which tries at most 3 families (`PoiStructure.java:61, 139`) | Chunk cost within 10% of the pilot; nightly under an hour; every family has an expected share of at least 0.2% unless meant to be rare | A family that fits nowhere is named by the nightly run | Nightly job; density table |
| T16 | 500 families, a general source format if T14 wants one, retirement. *Not:* filling a number | `mods/places/`, `tools/poi/` | T15 and the stop rules of section 7; authors in batches; none | L, high | Players don't notice; stop at the number they can tell apart | Players say what was different in 8 of 10 places they saw | A batch of near copies is refused | Play test; notes |

**Stress test: dungeons below the ground** *(ordered by the owner on 2027-01-02, after the 25 families)*

Generated dungeons with a way in above the ground, in themes that differ in shape, with rooms of very different sizes, stairs that
go deeper and deeper, large halls, rooms for bosses, trial spawners and vaults. They are also how we find the size at
which the engine breaks. What they need is kept in mind while phases 2 and 3 are built.

| ID | Goal and limits | Accepted when | Negative case |
|---|---|---|---|
| D1 | Measure what stands today, before changing it: single places below the ground and places of parts, by width, rooms and floors down, 1,000 seeds each | A table of failures, planning time and memory by size, and the first size that breaks, with its cause | A size above the limit says so in the offline check, not in the world |
| D2 | Rooms higher than one floor (7 blocks) in any place, not only in places of parts: a hall takes the floors above it | Halls 9 to 15 high with balconies or stairs inside, walked | A hall with no room above it is refused, not cut off |
| D3 | Room for a boss in any room that asks for it, more than one in a place, each with its own size | Two bosses in one dungeon, doors wide and high enough for them or said to be closed in | A boss larger than its room is refused offline |
| D4 | Trial spawners as furniture: what comes out and the reward are data. Vaults open with our keys (T17) or the game's trial key | A spawner runs, ends and pays in a game test; a vault opens once for each player | An unknown mob or loot table is refused offline |
| D5 | Shape, not only blocks: how a theme cuts its rooms (round, eight-sided, aisles and apses, rough cave) and its ways (wide gallery, crawlway, ramp, bridge) | Two themes told apart on a floor plan without colors | A way narrower than the walk needs is refused |
| D6 | Stairs as rooms: great stair, spiral shaft, collapsed floor to drop through with another way out | Each floor down has two ways, one of them a shortcut back | A drop without a way back is refused by the walk |
| D7 | One small and one very large dungeon, two themes at least, entrance above the ground that is a place to see | 1,000 seeds each; pictures; natural spots | Land without room for the entrance gives none |
| D8 | Measured in the game: planning and building time for each chunk, memory, chunk borders, reload in the middle of building, caves and water cutting in, the way back out | A table for three sizes, and the cause of the first break repaired | A place beyond the limit fails when it is planned and leaves nothing behind |

What phases 2 and 3 do for it: posts, filled containers and keys (T17 to T19) are pieces of furniture and not tied to single
buildings; locks are built for doorways of every size; nothing new counts on there being one boss, one floor down or a
ceiling at 7.

**Optional for players**

| ID | Goal and limits | Files | Needs; beside; conflicts | Effort, uncertainty | Main risk; fallback | Accepted when | Negative case | Verify; evidence |
|---|---|---|---|---|---|---|---|---|
| U1 | The static page of 4.6. *Not:* a planner in the browser | `wiki/` or a page of its own, exported tables | T13, T14; all; the wiki's build | M, medium | The draw is written twice; share test cases, or show only ideas made ahead | A shared link gives the same idea as `atlas.py` | A link from a newer version says so | Test cases run in both languages; log |
| U2 | Export a brief as text for an issue. *Not:* posting it | U1's page | U1; all; none | S, low | Junk requests; drop it | The text passes `build.py`'s brief check | Two locks that contradict: no export | The check; text |

**Speculative engine work, each only after a family needs it**

| ID | First probe | Files | Go on only if | Fallback |
|---|---|---|---|---|
| R1 Cliff sites | A site kind in a test mod that finds rock faces for one small building | New `SiteKind`, `SiteKinds.register` | 5% of 200 mountain spots fit *(provisional)* | The Parish on the Slope |
| R2 A day in a settlement | Load a place with villagers for 24,000 ticks; count who sleeps, works, has left or died | A game test only | 9 of 10 stay and live | Static evidence, or guards |

Further ideas without a probe yet: R3 places that know
each other; R4 planned openings into caves; R5 one-room POIs; R6 routes that go up and down; R7 shaping land beyond the footprint
(`docs/places-and-land.md`, a proposal today). Each starts with a probe and a stop rule, and none blocks the pilot.

### Where the tasks stand, 2027-01-02

T1 to T14 and T17 to T19 are built. T15, T16, U1 and U2 are not started. Left over from them: T9's trial by an agent who
doesn't know the planner, T11's judgement of 20 pairs by two people and T13's of 24 ideas, all of which need others than
the author.

### Where the dungeons stand, 2027-01-02

| Task | State |
|---|---|
| D1, D8 | Measured, tables in `docs/performance.md`. Limits: 127 blocks wide (the game), 128 rooms (ours), about 250 square blocks of floor for each room |
| D2 | Halls up to 11 high through two floors, with galleries |
| D3 | A boss in any room that asks for it, offline check for its size. None is in a dungeon yet |
| D4 | Nine kinds of trial in three dungeons, each fought and paid in a game test. Vaults open with the keys |
| D5 | Round, eight-sided, cross, nave and cave. Galleries between halls, crawlways only in the mine |
| D6 | Three blocks wide stairs between halls, spirals, ladders, and one ladder out near the end. Not built: a second way down on every floor, and a floor that falls in |
| D7 | `weavers_prospect`, `poisoned_cistern`, `choir_below`: 1,000 seeds each |

### First three briefs

**T1. Make the offline check see what the game sees.**
Today `./gradlew :mods:poi:poiPictures` reads only the given pack (`PictureTool.read(Path)` passes `Map.of()` for furniture and adds
just three shapes), so it rejects a pack that uses `slop_poi:crates`. Add a task `poiCheck`:
(1) read `mods/poi/src/main/resources/data` first, then the pack over it; (2) load furniture NBT with `PieceLoader` after
`Bootstrap.bootStrap()`, as `FurnishTest.shippedPieces` does; (3) check block and mob ids against the built-in registries;
(4) plan `-Pseeds` seeds with the listener of `Planner.plan` and count every attempt's reason; (5) per listed piece, print in what share of
plans it ends up and whether furnish, walk or history lost it (add watching steps with `Planner.after`); (6) warn when a plan has
locked, hidden or one-way doors or stairs; (7) write JSON lines with the codes of 4.4 and exit 1 on errors. Don't change `P/`.
*Done:* the trial Tollhouse of section 5 gives 1,000 of 1,000 plans and 982 clues, lost to history; with `up` 0 to 1 it gives 0
of 200 and hint P-101; an unknown block gives R-101. Add those three packs as test resources.

**T2. The Tollhouse from source.**
Write `families/ninth_tollhouse/brief.json` and `family.py` using a small `poi_kit.py` taken from `make.py` and `pieces.py`. Start
from the values in section 5, version 9. `build.py` writes the pack and a manifest with hashes, in the same bytes every
time. Add a production-quality timber style and a front that says "office". Show three seeds from outside and cut open to a
reviewer who hasn't read the brief.
*Done:* 1,000 of 1,000 plans with the clue; the reviewer says unprompted that something was kept back; a hand-edited file stops the
build. *Out:* hidden doors, shipping, a second family.

**T3. Prove it in natural land.**
A game test that gives the test server one dimension with ordinary Overworld land (override the `flat` world preset's Nether slot, as the
trial did), walks the family's structure set for 20 spots, loads the first three valid places and compares every planned
furniture block with the world. `TestMarkers` must be off for this test. Report planned, present, replaced and missing by piece.
*Done:* three places with a clue, every kind of difference explained in a comment or fixed; a family that can't stand
anywhere fails within a minute with its refusal reasons (or the count, until T8).

## 7. Quality

### Three kinds of success, never one number

| | Question | Measured by | Trial Tollhouse |
|---|---|---|---|
| Planning | Does a seed give a plan? | `poiCheck` | 1,000 of 1,000 |
| Site | Does a spot accept it? | `SiteSurvey`, T8 | 6 of 9 (too few to trust) |
| Natural placement | Is it there, whole, when the world makes it? | T3 | 6 of 6 built, clue in all |

### Test budget

| | When | Contents | Limit *(provisional unless observed)* |
|---|---|---|---|
| Local | Every change | Build, 200 seeds, 3 pictures, one family | 20 s (the pictures task took 9 to 11 s) |
| Integration | Pull request | Changed families and users of changed library parts, 1,000 seeds; registry and duplicate check; one natural placement each; module tests chosen by `tools/ci/affected.py` | 10 min |
| Nightly | Once a day | All families, 1,000 seeds; site survey of 200 spots each; save, stop, load; chunk orders; similarity of the whole catalog | 1 hour, split |
| Release | Before shipping | Nightly, plus walks by a person of a sample, old world opened, frame and chunk times, contact sheet of all families | A day |

Measured planning costs: Tollhouse 1.8 ms, village 11 ms, castle 258 ms a seed. 500 small families with 1,000 seeds are
therefore about 15 minutes of one thread, which isn't the bottleneck. 200 site surveys at 36 to 189 ms a spot are 7 to 38 s a
family, or 1 to 5 hours for 500: those must be split or sampled.

### What each check proves

| Quality | Check | State |
|---|---|---|
| Registries | No problem from `Catalog.of`, no family left out, IDs unique | T1, T10 |
| Repeatability | Build twice and compare bytes; recorded plan hashes as in `SamePlacesTest` | Exists for samples |
| Save, load, chunk order | `aSavedPlaceIsFinishedAsItWas`, `everyOrderOfChunksDrawsTheSame` with a pilot family | Exists for samples |
| Looks | Two pictures beside the five most similar families; fresh viewers; the `animation-review` verdict form | T4, T9 |
| Passage | `Walkthrough` in every plan; a body walking in the game as in `G/world/Walker.java` | Exists |
| Real approach | From 40 blocks away on natural land: is the door found within a minute? | By hand, from a fixed shot list |
| Speed | `performance.md` method: cost per spot and per chunk | Exists |
| Variety | Catalog similarity, and share of ids, styles and activities | T11 |

### What the pilot measures

All targets are provisional; what the pilot found is below the table.

| Measure | How | Target |
|---|---|---|
| Authoring effort per family | Tokens, tool time and review rounds from the agent's log | Falls by a third from the first five to the last five |
| Accepted at first review | Verdicts | 50%, then 70% |
| Revisions per family | `P-`, `D-`, `S-` and BACK counts | At most 3 reviews |
| Reuse | Share of room and piece references to the library | 50 to 75%. Above 85% they start to look alike |
| Sites | Share of spots | At least 10%, unless meant to be rare |
| Repeats | Families seen twice in ten visits | See below |
| Density | Walks of 2,000 blocks in five seeds: minutes between places, by tier | 3 to 6 minutes between scenes, 15 to 30 between landmarks |
| Empty land | Share of the walk with nothing built in sight | At least 60% |

### What the pilot measured, 2027-01-02

25 families and three dungeons (section 6). Kept means the threshold of the table above stays, missing means nobody has
measured it: that is not a pass.

| Measure | Result | Threshold |
|---|---|---|
| Authoring effort per family | Missing: all were written in one go by one author, and no count was kept for each | Kept, count it from the next batch on |
| Accepted at first review | Missing as a number. The author's own look at every picture sent back most outsides once | Kept, needs a second reader |
| Reuse | 19% of the pieces that rooms name come from the shared library. 24 of 28 families share the makers of illager rooms or yards in `tools/poi` | 50 to 75% is dropped: the pieces that make a place its own are its own. Share makers, not furniture |
| Sites, Tollhouse | 333 of 560 spots, 19 to 28 of 40 in each of 14 biomes | Kept at 10%. Half of the spots that are dry and in the right biome is the new aim |
| Sites, deep mine | 12 of 240 spots with the ground 3 blocks uneven at most, 106 of 240 with 10 | As above |
| Plans | 25 families, 200 seeds each: all. The dungeons: 1,000 seeds each, all | 1,000 seeds before release |
| Likeness | `catalog.py check`: none of the 28 too near another | Kept |
| Without combat | 11 of 25 | A quarter, kept |
| Density | One scene in about 6 minutes of walking, one house in 15, one landmark in 40 *(calculated, not walked: 39 of 160 spots filled for scenes, 62 for houses, 70 for landmarks, noticed from 50 blocks aside, landmarks from 150)* | Kept. Play test before any distance changes |
| Repeats, empty land | Missing | Kept |

**Format.** Python source for each family stays. Nobody missed a general format, and drawings made by a small program
(statues, towers, aqueducts) are what gave the places their outline.

**Density.** Three distances in `config/slop_poi.json` are all there is to tune: `scene_distance` 12, `distance` 24,
`landmark_distance` 72. Half a distance is four times the places. Places wider than 48 blocks count as landmarks.

**Repeats.** If all families are equally likely, the chance that ten visited places include a repeat is 88% with 25 families,
37% with 100 and 9% with 500 *(calculated)*. Twenty visits with 100 families give 87%. Unequal weights and biomes make it worse. So variety
within a family matters more to players for a long time than the number of families.

**Density.** On today's grid all families share one spot per 384 by 384 blocks (`distance` 24), at most. Going from 25 to 500 families adds
no place. More places need more sets, and every extra set of `slop_poi:place` adds site searches.
Vanilla scenes skip that search, which should make them cheap (not measured), but they lack the POI tools.

### When to stop growing

Stop adding families and fix the cause if any of these holds:

- Over 20% of a batch fails fresh review as "I've seen this one".
- First-pass acceptance falls in two batches in a row.
- A family needs planner changes to look right, twice in one batch.
- Chunk time in the Overworld rises more than 10% above the pilot's.
- Play testers pass places without going in more than half the time.
- Less than 60% of a walk is open land.
- Keeping old families green takes more rounds than making new ones.

## 8. Risks, later work and open decisions

### Risks

| Risk | Sign | Answer |
|---|---|---|
| The tool grows before families exist | Work on formats while fewer than five are accepted | T2 before T11; no general format before T14 |
| A passing check is taken for quality | Green, but dull | Fresh viewers decide; checks only reject |
| Plans promise what isn't built | `D-2xx` hidden in a brief | T1 warns from the first day |
| A new family changes unexplored land on running servers | Different places at known spots | Own sets, release notes, `left_out` |
| Builder changes spoil half-built places | Seams across chunks | `aSavedPlaceIsFinishedAsItWas` for T7; new looks only through new style roles |
| Shared rooms tie families together | One change fails many | Library pull requests, new room rather than a changed one |
| Offline start-up of game classes breaks with a new version | T1 fails at once | It already runs this way in unit tests (`FurnishTest`), so the update has to fix it anyway |
| Busy machine hides slow code | Times jump | Compare counts first (attempts, columns), times only side by side |

### Put off on purpose

The website and any browser core. A general source format. Cliffs, caves and flooded places. Settlements with memory. Links between places.
Keys. Textured renders. Hot reload of registry files. Land shaping outside the footprint.

### Decisions by the owner, 2027-01-02

| | Question | Decision | What follows |
|---|---|---|---|
| Q1 | Where do shipped places live? | In a new data-only mod, `mods/places`, on by default. POI stays an engine that changes no world | T10 as planned |
| Q2 | Should players meet places more often? | Yes, in three tiers: many small scenes, today's rate for ordinary places, rare landmarks. The rates must be easy to tune | T15; each tier's spacing sits in one place, and the density table of T14 is made again after every change |
| Q3 | What is a key? | An item, because it can lie in a chest, hang in a frame, be traded by a villager or be dropped by a slain guard. Players can break blocks, so a locked passage is mostly storytelling. A key's real use is a locked chest in the manner of the trial chambers' vault | T17 below. Since step 4 the builder also shuts locked, hidden and one-way doors, in styles that ask for it |

**T17 *(built)*, keys with a use.** A place names its key (`key`): an item with its own name that lies in a container, hangs in a frame, is
carried by a guard, who drops it, or sold by a captive. It opens the place's locked doors, as often as one likes, and its vaults, once for each
player. The vault is the game's own block; all places of one family share a key. What was planned: One key item per family or region and a vault-like chest that takes it. Probe first: vanilla's
vault block has a configurable key item and loot table and pays each player once, so data alone may be enough. *Unknown:*
whether furniture pieces keep the block's stored settings when placed. Accepted when a key found in a place opens its
chest once for each of two players, a wrong key does nothing, and a place whose key can't be reached is refused by the
check. Needs T1 to T3. Fallback: an ordinary chest.

### How far it reaches: something huge, held prisoner

An example to measure against, not an order: a seat of illagers, and in one cell below it a giant that isn't one of them.
Checked with two packs made for this and `poiCheck` (planning and blocks only, not in the game).

| Needed | Today | Evidence |
|---|---|---|
| A very large room under a building | **Works in places of several parts.** | The test castle with its cells changed to 21 to 27 by 21 to 31 and 11 high, two storeys below the nave: 20 of 20 seeds |
| The same under a single building | **Gap.** No room there is higher than 7 | 0 of 300 seeds; `HIGHEST_ROOM` in `LayoutStep.java:39`. Hint for the author: use `parts` |
| A body that fits | **Partly.** A boss slot keeps up to 7 by 7 by 7 free, but only in the place's goal room | `Inside.java:93-97`; in the castle above, where the cell isn't the goal, no plan marker of the slot was left in seed 0 |
| It can't wander out | **Works by size only.** Ways into the large cell are 1 wide and 2 high. Nothing ties a small resident to a room | Plan of seed 0; the builder only sets persistence (`WorldCanvas.java:213`, `BossSlotTicker.java:225`) |
| A prisoner, not a guard | **Gap.** Each mob is a guard or a boss. Pieces don't keep entities. Ordinary vanilla mobs can be listed as `mobs` of a room, but stand anywhere in it | POI `README.md`, "Inside a room" and "Entities are not saved" |
| Two sides in one place | **Partly.** Each room can name its own `mobs`. Whether they fight is up to Slop Factions, which is off by default and leaves bosses out | `mods/factions/README.md` |
| Guards at a loophole, a desk, a door | **Gap.** Guards stand at any free spot of a room, and never in the entrance | `FurnishStep.java:639`; seen in the game at the illagers' mantlet |

**T18 *(built)*, a place to stand.** The 25 families need the last gap and the prisoner: a furniture piece may mark one free
cell as the post of a guard or of a captive, with a mob of its own choice. Accepted when a guard stands behind the loophole in
every plan that has both, and a captive behind closed bars is still there after a restart. Needs T1, T2. Fallback: as today.
The rest stays on the list until a family asks for it: higher rooms in single buildings, slots outside the goal room, and a tie to
the room for residents that fit through the door.

### Where the architect's skill and the engine differ

The engine's README wins. Pieces are at most 7 blocks in each direction and keep no entities. Wood, stone, cloth and lanterns of a
piece are drawn in oak, stone brick, red and plain lantern, and the style swaps them; the skill draws in the final blocks. The
weights of a style's role scatter blocks one by one, which is the confetti that the skill warns of, so the first styles
use one block for each role and leave wear to the history. Gravel and sand fall when a path crosses a cellar (`K-208`).

### Not known

- Why some planned furniture blocks weren't there in the trial places (T3).
- How the places look in forests, snow and rain: the pictures so far are of plains, by day and at night.
- Site acceptance of the Tollhouse beyond 9 spots, of the village and the Parish on natural land.
- Whether villagers stay, and whether mobs get through hidden doors.
- How far away a shaft's head can be seen.
- Whether players tell families apart. All counts above 25 rest on this.

### Evidence appendix

Evidence lies outside Git in a folder called `evidence/` here. Only these trial files were written; the trial game code ran in a throwaway clone.
Probes were compiled against the module's test runtime classpath and use its package-private classes.

| ID | What | File | How to make it again |
|---|---|---|---|
| E1 to E3 | Pictures of samples, castle, village | `pictures-default/`, `pictures-castle/`, `pictures-village/`, `gradle-pictures-*.log` | Commands in section 2 |
| E4 | Castle and village, 200 seeds | `probe-castle_on_a_hill.txt`, `probe-village.txt` | `AtlasProbe`: merge the shipped data and the pack, `PictureTool.read(pack, pieces)`, then `Planner.standard().plan(recipe, Review.site(recipe, seed, Integer.MAX_VALUE), seed, listener)` per seed |
| E5 | Today's tool refuses the trial pack | `gradle-pictures-tollhouse-stock.log` | `poiPictures -Pdata=<pack>` with any pack naming a shipped room |
| E6 | Nine versions of the Tollhouse | `probe-tollhouse.txt`, `iterations/a` to `h.txt`, sources `packs/make_*.py` | `AtlasProbe` with the values of section 5 |
| E7 | Blocks in marked doorways; block pictures | `doors-tollhouse.txt` (200 seeds), `doors-castle.txt` (25 seeds), `renders/` | Build each plan with `PoiWorld.BUILDER.build(Prepared.of(place), canvas)` into a map of blocks and read each `Door.box()` |
| E8 | Where the clue is lost | `probe-clue.txt` | Two watching steps added with `Planner.after("furnish", …)` and `after("walk", …)` |
| E9, E10 | Natural placement of table and Tollhouse, villagers | `gradle-trial3.log`, `gradle-trial5.log`, `gradle-trial7.log`, `AtlasTrialGameTest.java`, `packs/make_table.py` | In a clone: add both packs to the game-test resources, make the trial class the only test entrypoint, remove the `TestMarkers` entrypoint, give the `flat` preset's Nether slot Overworld noise, `./gradlew :mods:poi:runGameTest` |
| E11 | 55 unit tests | `gradle-tests.log` | `:mods:poi:test --tests` with the seven classes |
| E12 | One room is refused | `probe-one-room.txt` | `room_count` and `route_length` 1 |
| E13 | Village on invented cliffs and slopes, 30 seeds each of 14 shapes | `probe-cliff.txt` | `Site` with a stepped or even `ground` list |
| E14 | Runs that failed | `gradle-trial.log`, `gradle-trial2.log`, `gradle-trial6.log` | See below |

**Failed runs.** The first trial failed because the extra dimension in its pack didn't exist on the game-test server, which seems to take its dimensions from the `flat` preset. The second passed with no Last Table at all
(`"size": 0`). The fourth showed that `TestMarkers` had replaced the furniture, so its Tollhouse results and those of the second and
third count only for placement and doorways. The sixth didn't compile. The seventh is the one quoted.

**Pictures looked at:** floor plans of keep seed 0, castle seed 0 and village seed 0; block pictures of Tollhouse seed 0, outside and cut, and castle
seed 0. The Tollhouse reads as a small timber house with a gabled roof and a path, not yet as an office. That is a job for T2.
