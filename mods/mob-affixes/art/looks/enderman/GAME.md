# Enderman looks: how the game shows them

All six are in the game. Netherite and Nether Star are the two bosses, the Rift Colossus and the
Star-Eater. What follows is about Leather to Diamond, unless it says otherwise.

## What the game does
- The ability moves (`rift_step` and `stray_orb` from Iron, `glance` and `undertow` on Diamond) play
  by their names. No marks are needed. Their strikes and the wind-ups of #18 are the same seconds.
- `angry` (provoked) splits the head open, on top of standing or of `run`. `carry` holds a block at
  `carried_block`.
- The splinters `warn_1` to `warn_4` show one by one during a move's wind-up, from Iron up.

## Walk speeds
The speed in blocks per second at which the feet don't slide. The game plays the animation at the
mob's real speed against it.

| Animation | Blocks per second |
| --- | --- |
| walk (calm) | 3.875 |
| run (provoked) | 8.75 |

## Boxes
Toes, knees, spine and hip knobs, elbow spurs, and the knuckles and nails of the Omen's own hands are
in `_fine` bones. With them: Leather 75, Gold 85, Iron 93, Diamond 130. Without: 60, 70, 78, 98.

## Glow
Every glow pixel is fully solid or fully empty. GeckoLib cuts a glow pixel out of the texture and
draws it as see-through as it is in the mask, so anything in between is a hole in the model. The
script lights the pixels that were painted at half strength or more, and leaves out the fainter ones.
So the pale faces and the Omen's own hands have no light of their own at night.

## Death
0.9 seconds: the game removes a dead mob after 20 ticks. The bosses take 3.7 and 4.6 seconds, and
`data/minecraft/slop_death_ticks/enderman.json` leaves them lying for as long.

## The two bosses
- `enderman_colossus.mjs` and `enderman_star.mjs` have their movements, `enderman_body.mjs` turns where
  hands and feet should be into angles, and `enderman_checks.mjs` stops at what must never happen.
- `rift_orbs_enraged` plays instead of `rift_orbs` while enraged, and `sightless_swipe` instead of
  `swipe` while it has lost its eye. Any boss can have such versions: `<move>_enraged` and
  `sightless_<move>`, with a strike in the settings file.

Settings (strikes, speeds, warnings, tracking) come from `register` in
`art/scripts/enderman_moves.mjs`.
