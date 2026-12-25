# Unreleased

- Boss slots: generated places name the boss they keep room for, and the mod that has it
  registers a provider (`api.poi.BossSlots`).
- The world remembers what happened: mods send signals, data files in `data/<namespace>/slop_fact`
  make facts of them, for the world and for each player who took part. Mods can read and set facts
  from code, and operators with `/slop facts`. The Ender Dragon's death is remembered, also in worlds
  where it was slain before. On its own this changes nothing a player notices.
- Gates: data files in `data/<namespace>/slop_gate` keep something closed until facts hold, with a
  hint for the player. Operators hold them open or closed with `/slop gates`. The core has none of its own. `"gates": false` in its
  config switches all of them off.
