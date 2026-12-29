# Morwenna A · the Bride and the Refusal

The game has a different Morwenna. Its `morwenna` and `morwenna_beast` geometry, textures
and clips match the ones alongside the #517 draft at bf3553b2c. They share ideas and bone
names with the drawings. None of the three A models was installed. The Beast already has
its own halo and black flames. The nuns are separate followers.

These are two command looks for #517. Try `/slop_bosses spawn morwenna`, then
`/slop_bosses look bride` or `/slop_bosses look refusal`. Play `walk true` or `idle true`
with `/slop_bosses play`. Use `/slop_bosses look usual` before fighting.
The looks do not change combat, hitboxes or how the boss chooses a move.

Run `node mods/bosses/art/drafts/morwenna/a/bake.mjs` from the root. The Blockbench files
include the empty `eclipse` pivot. The disc, fracture and flame are drawn in game by
`slop_bosses:black_sun`. The Refusal keeps the lifted crescent and its three flying bearers.
Her `broken` value enlarges and splits the sun. The Bride keeps three reaching hands.
Seven eclipses embroidered in the pleats recall the rings of the missing bearers.

## When moving the fight onto these bodies

Inventory from `morwenna_anims.mjs` and the shipped `morwenna.animation.json`.
Only idle and walk have new studies. Preserve the original casting times. Positions belong
on the pivot. Radius and flame strength need effect curves in place of the old `eclipse`
and `sun_corona` scale keys. Drop every Bride train channel, including inherited idle keys.
On the Refusal, keep grips attached to the long chain instead of turning only its first three bones.

| Clip | What it needs |
| --- | --- |
| idle, walk | Replace the short train sway with alternating folds and trailing hair. Keep the slow sun bob and breathing fire. |
| spawn | Bring the hem up with her. Grow the dark disc first and flare its rim at 2.05 s. Lift the Refusal's whole arc clear of the floor. |
| sink, rise | Submerge and restore every attached part, including the higher pivot and raised cloth. Keep the sun over the real pool for the teleport tell. |
| hurt | Keep the quick jolt on the pivot and let the fire catch up. No train keys. |
| weak_start, weak, weak_hurt, weak_end | Spread the pleats around her knees. Lower the smaller dark disc, put the rim out through the flinch and relight it on recovery. Keep the crescent clear of her face. |
| dance_start, dance, dance_end | Hand the delayed sway to the lower pleats and the Refusal's free edge. Follow the last hand with the pivot and swell the rim through the waves. The answer uses the ending. |
| revive_start, revive, revive_end | Replace inherited train poses. Follow the stoop and lift with the sun, brighten on the pull and retime the surviving hands to the cloak. |
| phase | Shrink and extinguish, then surge and flash with the rise. No old train keys. The new cloth needs its own release if the looks are joined. |
| death | Quench the rim by 0.8 s. Sink the pivot, hands and the full height of the crescent before the pool closes. |

`shut` needs only the neck on these looks. No shipped clip targets the draft's eight flare bones.
