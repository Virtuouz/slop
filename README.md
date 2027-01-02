# Slop

Slop is a set of Fabric mods for Minecraft 1.21.1, kept in one repository: a shared library
([`slop_core`](core/README.md)) and, under `mods/`, one folder per feature mod.

- [Mob Affixes](mods/mob-affixes/README.md): hostile mobs with prefixes, suffixes and miniboss tiers
- [Slop Combat](mods/combat/README.md): movesets, rolls, blocks and stagger
- [Slop Weapons](mods/weapons/README.md): weapons with random effects (in preparation)
- [Slop Armor](mods/armor/README.md): the same for any armor (in preparation)
- [Slop Magic](mods/magic/README.md): spells cast by tracing a sigil with the mouse
- [Slop Tooltips](mods/tooltips/README.md): tooltips that wrap, scroll and show details on Shift
- [Slop Titles](mods/titles/README.md): title cards for biomes, places and bosses, and boss bars in the same style
- [Slop Downed](mods/downed/README.md): fall and bleed out instead of dying at once, until a friend helps you up
- [Slop Graves](mods/graves/README.md): what you lose at death waits for you in a grave
- [Slop Fortune](mods/fortune/README.md): better gear draws stronger mobs and better finds
- [Slop Occupations](mods/occupations/README.md): guards and marksmen among illagers and piglins, from files
- [Slop Factions](mods/factions/README.md) lets illagers and witches fight the monsters of the night (off by default)
- [Slop Metals](mods/metals/README.md): new ores and metals, and a pickaxe for each step on the way to diamond (in preparation)
- [Slop Packs](mods/packs/README.md): six backpacks, worn beside armor or an elytra
- [Slop Vigils](mods/vigils/README.md): campfires to rest at, and to travel between as ash, and a coin that leads to other players
- [Slop POI](mods/poi/README.md): generated places that make sense (in preparation)
- [Slop Places](mods/places/README.md): places to find in the Overworld, built by Slop POI (in preparation)
- [Slop Biomes](mods/biomes/README.md): Rustwood, Sleepers' Heath, Thawline, Blackwater Fen and the parts to make more lands
- [Slop Events](mods/events/README.md) runs world events and encounters from data packs
- [Slop Bosses](mods/bosses/README.md): standalone bosses (in preparation)

What all of it does, for players, is in the [wiki](https://virtuouz.github.io/slop/), which is built
from this repository.

Architecture, decisions and the reasons for them are in [project-setup.md](project-setup.md). The
agreed design of Slop Combat and Slop Weapons is in [docs/combat-and-weapons.md](docs/combat-and-weapons.md),
the contract of the rebuilt attacks in [docs/combat-engine.md](docs/combat-engine.md), and how mobs get occupations in
[docs/occupations.md](docs/occupations.md).
How metals and the chain of pickaxes are built is in [docs/metals.md](docs/metals.md).
How bosses and mobs should move, and the tool that films them, is in [docs/animation.md](docs/animation.md).

## Requirements

- JDK 25 to run Gradle. The mods themselves are compiled for Java 21, which 1.21.1 uses.
- IntelliJ IDEA 2025.3 or later, if you use IntelliJ.

## Setup

Run this once in each clone:

```sh
git config core.hooksPath .githooks
```

It turns on the pre-push hook, which runs `./gradlew build` before anything is pushed. The
orchestrator's own pushes skip it (`--no-verify`) and rely on the `tests` check.

## Daily commands

| Command | What it does |
|---|---|
| `./gradlew build` | Format check, compile, unit tests, in-game tests, jars |
| `./gradlew :mods:<name>:runGameTest --rerun` | One mod's in-game tests, even if nothing changed. Without `--rerun`, and in `build`, tests that passed are skipped until something they use changes |
| `./gradlew jars` | Builds all mods, without tests, and puts their jars into `dist/` |
| `./gradlew spotlessApply` | Fixes formatting |
| `./gradlew :testbed:runClient` | The game with all mods, Mod Menu and Cloth Config |
| `./gradlew :testbed:runServer` | A development server with all mods |
| `./gradlew :testbed:prodServer` | A real server with the finished jars, for use before a release |
| `./gradlew :testbed:stressServer` | The stress test, see [Performance](docs/performance.md) |
| `./gradlew :testbed:runGameTest -Pbalance=vanilla` | Measures how long each boss fight takes, with a scripted player. `combat` uses Slop Combat. See `BalanceGameTest` for the options |
| `./gradlew :mods:<name>:publishMods` | Release dry run |
| `node wiki/build.mjs --serve` | Builds the wiki and shows it. Needs only Node |

The server commands stop the first time until you accept Minecraft's EULA in the `eula.txt`
they create.

A test server that hangs is stopped and fails: if it doesn't end within 10 minutes of "Stopping
server", or writes nothing to its log for 20 minutes. Its threads are then in the build log and in
`build/reports/gameTestHang/threads.txt`. On a slow machine widen the limits with
`-PgameTestStopMinutes=30` and `-PgameTestQuietMinutes=60`.

Some parts have not been tried yet, including the settings screen in the game and `prodServer`.
See [What was tested](project-setup.md#what-was-tested).

## What GitHub tests

`./gradlew build` on your computer tests everything. GitHub tests what a change can affect, in
several jobs beside each other ([`.github/workflows/build.yml`](.github/workflows/build.yml)):

- **A pull request** gets the modules it changes and all that build on them, directly or not, and
  always the testbed with all mods together. The links are read from the build files, so a new mod
  needs nothing here. A change of the core, a build file, the workflow, the choosing script or a
  path the script doesn't know gets everything. Markdown, docs and offline art
  alone run the CI and art kit Python tests without Gradle. Combat's `art/clips/`, Graves'
  `art/game/` and models under `src/` still trigger builds. Wiki files read by tests do too.
- **`main`** always gets everything, and its run is never stopped by the next merge.
- **`tests`** is the one check to wait for. It is green only if every chosen part succeeded, and
  its summary shows the reasons, status and elapsed time through Gradle. A rerun uses the newest
  status and reports for each part, keeping the results of parts that did not run again.

During the merge-first pilot ([CLAUDE.md](CLAUDE.md#merge-first-pilot)) issues reach `main`
together: a pull request from a branch `wave/NNN` carries up to six of them, one commit each, and
is tested like any other pull request. Nothing in the workflow knows about waves, and `main` still
gets everything. To switch the pilot off, the orchestrator sets its merge queue back; no file here
changes.

On a hit the parts start after selection. On a miss one job first fills the shared cache,
including the formatter and Gradle build cache for core. Each part uploads a Gradle profile
under `build/reports/profile/` in its reports artifact. If a download hits HTTP 429, the job retries after
30 seconds and once more after 90 seconds.

The slowest mods split their in-game tests by class. Each list in
[`tools/ci/halves.json`](tools/ci/halves.json) gives one part. A final part takes all remaining
classes, including new ones. Named batches stay together. The first part also builds the jar and
runs unit tests. `tests` checks that every test in the sources ran in exactly one part. The job
`rest` runs the aggregate build excluding only the module builds assigned elsewhere.

| Command | What it does |
|---|---|
| `python3 -m unittest discover -s tools/ci` | Tests of job selection, results and download retries |
| `python3 tools/ci/affected.py history 60` | What it would have chosen for the last 60 merges |
| `python3 tools/ci/affected.py check` | Check build coverage and named batches |
| `python3 tools/ci/affected.py balance :mods:<name> <files>` | Proposes halves from a run of all its tests: `build/reports/gametest/tests.xml` and `build/run/gameTestPassed/logs/latest.log` |
| `./gradlew :mods:<name>:runGameTest -PtestHalf=1` | One part, as GitHub runs it |

## The last step of every task

The wiki is paused until the new site is up (#641): pull requests need not update it, and its
tests and workflows run only when started by hand.
[wiki/README.md](wiki/README.md#the-last-step-of-every-task) says how; it takes a few minutes.

## Performance

`/slop perf start`, then `/slop perf report`, shows what each mod costs on a server.
`./gradlew :testbed:stressServer` puts a server under load and writes a table to compare with later
ones. [docs/performance.md](docs/performance.md) says how to run and read both, and how to measure
the frame time of a player's game.

## Adding a feature mod

1. Create `mods/<name>/build.gradle` containing `plugins { id 'slop.publish' }`.
2. Add `mods/<name>/gradle.properties` with `mod_id=slop_<name>`, `mod_version=0.1.0` and an
   empty `modrinth_id=`.
3. Add `mods/<name>/CHANGELOG.md`, which becomes the release notes.
4. Add `mods/<name>/src/main/resources/fabric.mod.json`. Copy the core's, change the IDs and
   entry points, set `slop:side`, and add `"slop_core": ">=0.1.0"` to `depends`.
5. For in-game tests, add `mods/<name>/src/gametest/resources/fabric.mod.json` like the core's.
   Its presence turns them on. They share a flat world with nothing in the way (see `testworld/`):
   tests start at a random place in it, so none may count on what stands there.
6. Add `wiki/texts/mods/<name>.md`, its page in the wiki.

The folder joins the build automatically. A feature mod may depend on the core, but never
directly on another feature mod. One that stands alone, without the core, sets `standalone=true`
in its `gradle.properties`. Read
[Server side first](project-setup.md#server-side-first) before choosing `slop:side`.

## License

All Rights Reserved for now. A license will be chosen before anything is published.
