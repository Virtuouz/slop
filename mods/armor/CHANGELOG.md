# Unreleased

- Clarify armor stats, gem sockets, cooldowns and workbench instructions.

- Keep the armor skill key available with Slop Weapons installed. It only triggers worn gems.

- Slop Tooltips groups set bonuses, trim, effects, gems and enchantments under the armor totals.
- Ward, Tide and Rib work on mobs with an occupation. Their gems show and stay set when the armor drops. Needs Slop Core 0.78.0.

- Shells of cobalt and bloodiron can be upgraded to wraithsteel and wrathsteel of Slop Metals at the smithing table and keep all that is on them.
  A material file can say `only_upgraded`, so that the workbench makes none of it. Needs Slop Core 0.73.0.
- Trims of cobalt help after a roll, those of bloodiron at half health or less, with Slop Metals. Data packs have the
  conditions `rolled` and `half_health` for it.
- A material file can name a `color` that tints the picture of the cut, for a material without a look of its own.
- A material with a level of its own is only found where the piece is at that level.
- A material file can name a `trait` that changes how one plays, as cobalt and bloodiron of Slop Metals do. Needs Slop Core 0.72.0.

- Mobs with an occupation of Slop Occupations can wear pieces of the named sets, and drop them.
- Blows that are only a part of a swing wear Patient Shell's plates and count for effects by that part, for the
  coming attacks of Slop Combat. Until then nothing changes. Needs Slop Core 0.50.0.
- With Slop Fortune, armor in chests follows how well the players nearby are equipped. Needs Slop Core 0.49.0.
- The pull where an ender pearl lands (Celophane's trim) leaves alone what belongs to a boss's fight, like the
  boss itself. Needs Slop Core 0.35.0.
- Armor has no tier anymore. Pieces that protect better than netherite are still found, and the tooltip says by
  how much. Armor you have protects as before.
- Fire moves. The lamp on the armor workbench has a real flame that flickers and shines at night, the embers in
  the bones of Dead King's Embrace breathe, and so does the one in Old Grudge, in the slot and on
  armor. Needs Slop Core 0.35.0.
- The light in legendary arcane armor really swells and fades now, worn and as an item in step.
- Armor has no tier anymore. Pieces that protect better than netherite are still found. Armor you have protects
  as before.
- Found armor rolls protection, toughness and durability together. Crafted pieces start at 100%.
  Smithing and refitting keep the percentage. Existing armor keeps its strength.
- Each named set has one recipe per slot, with iron's protection. The creative tab has the same pieces.
- The tooltip shows one total per attribute. Rarity still decides how each piece looks.
- `/sloparmor give` takes a source such as `boss` or a score such as `150-200`, and `/sloparmor score` says what a
  piece has. The loot function takes `score`; `tiers` is still read. In the settings `tiers` is called `found`
  now; your file is moved over. Needs Slop Core 0.34.0.
- Trims, set bonuses, linings and gems sleep while their wearer is down, with Slop Downed. Needs Slop Core
  0.27.0.
- The rarity decides how each piece of a named set looks, no longer the tier. Only the look of your
  pieces changes. Boots, leggings and hood differ more from form to form.
- Rarities have a `form` from 1 to 5. In resource packs `<look>_<number>` now means the form.
- `/sloparmor wear` and `/sloparmor assemble` take a rarity instead of a tier, and so does `/sloparmor give`.
- The trims of Slop Bosses do something: black fire behind your roll (Morwenna), a pull where your ender pearl
  lands (Celophane), a step into the blow after a roll (Aveline), clouds from splash potions (Ondine), a third
  hand that refills yours (Frater 474), and a pale horse (Bula). The first and the third need Slop Combat.
  Needs Slop Core 0.30.0.
- Trims lay the right way round on the helmets of named sets and assembled armor; the crown was back to front.
- Armor put together from a cut (wrap, mail, plate), a material (metal, bone, arcane) and a lining. Data
  packs can add all three. Operators can try them with `/sloparmor assemble`. Named sets stay as they were.
- Wrap, mail and plate look different in metal, bone and arcane, and grander with rarity. Loot and benches
  now give such pieces: `free_pieces` is on by default. It is turned on in an existing
  `config/slop_armor.json` too, once; the old file stays next to it as `slop_armor.json.old`.
- Shell models may say where their gems sit (`gems`) and whether their light pulses (`pulses`).
- The tooltip of a piece you wear sums up everything you wear.
- Tooltips of armor name the rarity and no longer the tier.
- The last six trims do something: Wild fells trees, Rib smelts and cooks, Bolt shows ore, Raiser
  harvests fields, Silence senses what moves, and Wayfinder's compass finds places you haven't been to.
- Eight gems for armor: Dead Man's Leap, Patient Shell, Old Grudge, Coffin Sleep, Spider's Patience,
  Swallowed Arrow, Gallows Thread and Shared Vein. Each is a stone with its own cut and color. They
  are found in chests, and everyone sees them on your armor. `/sloparmor gem` sets one without a
  bench.
- Five more trims do something, and they move you: Flow leaps, Vex slips through walls, Spire beats your
  elytra, Dune runs and Tide swims.
- Needs Slop Core 0.23.0. Nothing about armor changes.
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
- Found netherite may have 0.5 or 1 armor point more on a piece. It comes only
  from the strongest bosses and the deepest chests. The tooltip says what that is worth.
- Eight effects: Nape Eyes, Held Breath, Rib Burst, Rooted, Long Shanks, Fresh Blood, Gravefall and
  Cold Trail.
- `/sloparmor give`, the loot function `slop_armor:armor` and
  `config/slop_armor.json`.
