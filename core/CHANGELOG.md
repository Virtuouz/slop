# Unreleased

- Boss slots: generated places name the boss they keep room for, and the mod that has it
  registers a provider (`api.poi.BossSlots`).
- Mods can have shapes of particles drawn (lines, rings, arcs, clouds): one message a tick for each
  player instead of a packet for every dot, with a smaller share for players without the core. New
  setting `vanilla_effect_packets`.
- Jobs: mods can do heavy calculation beside the server thread and apply the result on it.
  `/slop perf report` shows them.
- Rarity, effects, gems, rolling and re-rolling, their loot function and tooltip lines moved here
  from Slop Weapons, so that other gear can use them. Effects and gems say which slots they are for,
  an effect on a second piece counts half, and gems on worn gear have their own limit,
  `armor_gems`. On its own this adds nothing to the game.
- The world remembers what happened: mods send signals, data files in `data/<namespace>/slop_fact`
  make facts of them, for the world and for each player who took part. Mods can read and set facts
  from code, and operators with `/slop facts`. The Ender Dragon's death is remembered, also in worlds
  where it was slain before. On its own this changes nothing a player notices.
- Gates: data files in `data/<namespace>/slop_gate` keep something closed until facts hold, with a
  hint for the player. Operators hold them open or closed with `/slop gates`. The core has none of its own. `"gates": false` in its
  config switches all of them off.
