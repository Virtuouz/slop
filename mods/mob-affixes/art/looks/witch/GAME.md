# Witch looks, Leather to Diamond: what the game has to do

Built by `art/scripts/witch_tiers.mjs`; settings are the `witch_<tier>.json` files here.

## Calls
- The throw goal plays `attack` 0.45 s before it throws (`PotionThrows`): vanilla does not swing her
  arm, and the animation lets go of the potion at 0.45 s.

## Marks
- `curse_touch` on Iron and Diamond, while she has that ability: lights the skulls.

## Drinking
`drink` replaces standing. While she walks it plays on top of the walk, so it moves no legs.

## Detail boxes
Bones ending `_fine` can be left out at a distance. Nothing animates them.

## Walk speed
Blocks per second each walk is made for, at the tier's size; scale the playback by real speed over this.

| Tier | Speed | Cycle | Note |
| --- | --- | --- | --- |
| Leather | 2.2 | 0.8 s | short uneven steps |
| Gold | 2.3 | 1.75 s | two strides, 0.92 and 0.83 s |
| Iron | 2.3 | 1.0 s | the staff stands on the ground every second step |
| Diamond | 2.5 | 1.2 s | no steps; only the cloth streams |

## Death
0.9 s: the game keeps a dead mob 1 s, and the change to the animation takes two ticks. Holds the
last frame.
