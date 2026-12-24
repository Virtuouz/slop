# The spider looks in the game

`art/scripts/spider_tiers.mjs` writes Leather to Diamond (`./install.sh spider_tiers`) and
`spider_bosses.mjs` the Crimson Matriarch (Netherite) and the Thousandfold Maw (Nether Star). Cave
spiders stay vanilla.

## The two bosses

- The game lowers the Maw's bone `lift` while she attacks or lies weak, in half a second. The moves
  stretch the bone `strand` to match, along its length only. As she rises the server loops `reel`,
  which draws it in again.
- Her `spawn` takes as long as her arrival on the server (`strikes.spawn` in the look).
- The Matriarch's cocoon is a thing of its own in her geometry (bone `pod`). While the server's
  `wrapped` mark is on, `pod` is shown and `body` hidden, so there is never a frame with both or
  neither; `cocoon_split_1` and `_2` break it further at a third and two thirds of the damage that
  tears it. The Maw keeps her two halves of silk (`shell`).
- The Matriarch's walk marks two footfalls for the shared step sound, dust and shake. The Maw has
  none: eight thin feet tap lightly, played by the server.

## Leather to Diamond

- The server sets the `brood_wrap` mark while the wrap heals (shows `wrap`, plays `brood_wrap`),
  and `wrap_torn` from when it has ended or been torn (shows `rags`, which hang on the outside of the sac).
- `walk` and `climb` were made for 4 blocks a second and follow the mob's real speed (`speeds`).
- Bones ending in `_fine` hold small detail and are left out at a distance.
- `climb` sets the model against the wall for a hitbox 1.4 times the look's size wide.
- On a wall the mask doesn't turn to a player (`Posing`): tipped over, it sat cocked.
- `silk_a` and `silk_b` (warnings) and `dragline` (`playing_ceiling_drop`) show only during moves.
- `ceiling_drop` is gone at 1.5 s, comes into sight at 3.6 s and lands at 4 s, as the server's
  values have it.
- Settings (strikes, warnings, parts, tracking, speeds) come from `SETTINGS` in
  `art/scripts/spider_anims.mjs`.
- `death` takes 0.9 s, because the game takes a dead mob away after a second.

A glow pixel has no strength in the game: GeckoLib cuts it out of the skin and draws it, lit, as
see-through as it is in the glow picture. The script makes each one solid (eyes, gleams, eggs) or
leaves it out, so the faint rim light and the faint sheen of the drafts are not there.
