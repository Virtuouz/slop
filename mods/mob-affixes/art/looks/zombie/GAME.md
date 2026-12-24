# Zombie looks, Leather to Diamond: what the game has to do

Models and animations come from `art/scripts/zombie_tiers.mjs` and `zombie_anim.mjs`. Settings per look are `SETTINGS` in
`zombie_anim.mjs`; pass them to `finishLook` (#22).

## Settings

`./install.sh zombie_tiers` writes the settings from `SETTINGS` in `zombie_anim.mjs`, with the models, textures and
animations. The two titled bosses, Netherite and Nether Star, come from `art/scripts/zombie_bosses.mjs` (`./install.sh zombie_bosses`), see below.

| Look | size | strikes (second in the animation) | speeds (blocks/s) |
| --- | --- | --- | --- |
| zombie_leather | 1 | | 1.9 |
| zombie_gold | 1.1 | | 1.9 |
| zombie_iron | 1.25 | grave_slam 1.0 | 1.95 |
| zombie_diamond | 1.5 | grave_slam 1.0, short_chain 1.5, rise 2.2 | 2.1 |

- Bones ending in `_fine` (fingers, toes, thin strands, small scraps) are left out from far away. No animation keys them.
- Every death is 0.9 s, as the game removes the body after 1 s.
- There is no glow: the faint edges would have made holes, and can't be seen at night.

## Marks

- `plate_lost`: set on an Iron zombie once `rust_plate` has taken its hits from behind. The bone `rust_plate` hides.

## The grave (Diamond, `shallow_grave`)

The server loops `buried` while the mob lies, and plays `rise` over the last 44 ticks (`RISING_TICKS`), which was 20:
only the warning's sounds and dirt start earlier. The game lays the sleeping body on its back with its head to the mob's
right, `rise` ends half a hitbox toward the head, and the renderer puts the mob there at once, with no blend.

## The two bosses (#34)

`zombie_bosses.mjs` (the Charnel Titan, the settings and the export), `zombie_centipede.mjs` (the Grave of Nations) and
`zombie_boss_anims.mjs`. Both have `idle`, `walk`, `cleave`, `raise_dead` and `chain_drag`, with strikes at 0.6, 2 and
1.5 s. Every other move still plays the old boss model's animation on the same bone names. The long chain (`chain_long`)
shows only during `chain_drag`. On the long body, `seg_4` to `seg_11` follow the server's path and no animation keys
them.
