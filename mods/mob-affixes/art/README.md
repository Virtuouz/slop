# Miniboss models

The models of the other tiers are described in [TIERS.md](TIERS.md).

The `.bbmodel` files open in [Blockbench](https://www.blockbench.net). They hold the model, the
texture, the glow texture and all animations.

The first versions were made by the scripts in `scripts/`. Running one, such as
`cd scripts && node gravelord.mjs`, writes the model, the game files and preview pictures to
`scripts/out/`. Once a model has been edited by hand in Blockbench, don't run its script again.

The game reads its own files, in `src/main/resources/assets/slop_mob_affixes`:
`geo/entity/<title>.geo.json`, `animations/entity/<title>.animation.json`, and
`textures/entity/<title>.png` with `<title>_glowmask.png`. After an edit, export those four again
(the GeckoLib plugin for Blockbench exports the first two). `scripts/install.sh <script> <title>`
runs a script and copies its results there.

`./gradlew :testbed:runBossShots` takes pictures of a boss in the real game.
