# Enderman looks: how the game shows them

Leather to Diamond are in the game. Netherite and Nether Star are drawn here and in Blockbench, but
not installed: until their bosses get these bodies, a titled boss keeps the Void Herald's model.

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
0.9 seconds: the game removes a dead mob after 20 ticks.

Settings (strikes, speeds, warnings, tracking) come from `register` in
`art/scripts/enderman_moves.mjs`.
