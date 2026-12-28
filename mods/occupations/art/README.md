# Bodies and items of the occupations

Bodies on which any armor sits, and the seven occupations of Slop Occupations. All pixels
are painted by these scripts.

**To change a look:** edit it in `people.mjs` or `trades.mjs` and run `node export.mjs`. It writes the models and textures
into the mod. Nothing else has to change. How they move is in `src/main/resources/assets/slop_occupations/occupied/clip`.

`node sheets.mjs [1 2 3 4]` draws the pictures into `OUT`, with a headless browser in `CHROME` for the labels.
`node check.mjs` tells how much of a body comes through armor beside a player's, and measures the contrast.

| File | What it has |
|---|---|
| `figure.mjs` | Bones, bending as in Slop Combat, and `fitOf`: the numbers a body needs of the armor it wears |
| `people.mjs` | The illager in two variants, the piglin, and the game's own shapes to compare with |
| `trades.mjs` | What each occupation carries whatever it wears |
| `gear.mjs` | Our shells, the game's armor in its shape and our pixels, stand-ins for weapons |
| `export.mjs` | Draws each body and item for every combination of armor and writes one model and one texture |
| `cast.mjs`, `poses.mjs` | Who wears what on the pictures, and how they stand |
| `paint.mjs`, `view.mjs`, `sheets.mjs` | Materials, the picture maker, the pages |

## What differs from the player model

- Head, body, arms and legs have the player's boxes, pivots and joints. The names here are those of
  `mods/armor/art/suit.mjs`. The Sewn Face has limbs half a pixel thinner.
- New parts: `tail_r`, `tail_l` and `tail_back` hang from the belt, each on its leg; `ear_r`, `ear_l`; `gear` rides on the
  chest and `loose` below it is what would sway; `apron` hangs from the belt before both knees.
- Parts that give way: with a helmet the high forehead, the hood, jowls and bristles; with a chestplate collar, cuffs and
  mantle; with leggings the front tails. The back tail goes when the armor has a cloth of its own there.
- A closed helmet has three depths over the mouth. Nose, snout or tallow face are moved out to the frontmost.
