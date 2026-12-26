# Unreleased

- Armor put together from a cut (wrap, mail, plate), a material (metal, bone, arcane) and a lining. Data
  packs can add all three. Operators can try them with `/sloparmor assemble`. Named sets stay as they were.
- Wrap, mail and plate look different in metal, bone and arcane, each in five forms. Loot and benches
  now give such pieces: `free_pieces` is on by default. A `config/slop_armor.json` that already exists
  keeps its value, so set it to `true` there by hand.
- Shell models may say where their gems sit (`gems`) and whether their light pulses (`pulses`).
- The tooltip of a piece you wear sums up everything you wear.
- Tooltips of armor name the rarity and no longer the tier.
- Eight gems for armor: Dead Man's Leap, Patient Shell, Old Grudge, Coffin Sleep, Spider's Patience,
  Swallowed Arrow, Gallows Thread and Shared Vein. Each is a stone with its own cut and color. They
  are found in chests, and everyone sees them on your armor. `/sloparmor gem` sets one without a
  bench.
- Five more trims do something, and they move you: Flow leaps, Vex slips through walls, Spire beats your
  elytra, Dune runs and Tide swims.
- Two named sets, Dead King's Embrace (heavy) and The Absent (light), with a look for each of the five
  tiers and bonuses for two and four pieces.
- Eight linings, and swapping them at a workbench.
- Armor trims do something. The more pieces share a pattern, the stronger it is, and under a condition
  the material counts as one piece more. Seven patterns so far: Shaper, Coast, Sentry, Ward, Host, Eye
  and Snout. Data packs can change them and add their own, and `trims` in the config switches them off.
- The armor workbench sets and replaces gems in rolled armor. With Slop Weapons it also takes
  weapons, and the weapon workbench takes armor.
- Armor is light, medium or heavy, which with Slop Combat changes rolls, stamina and blocks. Leather
  and chainmail are light, iron is heavy, everything else is medium and plays as before.
- Vanilla's and other mods' armor rolls a rarity, effects and gem slots: found, traded, crafted,
  dropped by mobs, or at the anvil. Nothing else about it changes.
- Tiers I to V. Tier III is netherite; IV and V add 0.5 and 1 armor point to a piece and come only
  from the strongest bosses and the deepest chests. The tooltip says what that is worth.
- Eight effects: Nape Eyes, Held Breath, Rib Burst, Rooted, Long Shanks, Fresh Blood, Gravefall and
  Cold Trail.
- `/sloparmor give <tiers> [type]`, the loot function `slop_armor:armor` and
  `config/slop_armor.json`.
