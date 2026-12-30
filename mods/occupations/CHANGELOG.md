# Unreleased

- Clarify command messages for scout alarms and disabled or removed occupations.
- Six piglin occupations for commands and places. Butchers chop at their blocks, royal guards wear full
  armor, marksmen shoot rockets, fliers glide after a horn, brewers can heal witches and miners open
  paths through rock. None spawns at random. Packs can use `duty`, `full_armor` and a brewer’s `patients` tag.
- A placed piglin or pillager scout runs to an assigned floor lever and blows a horn.
  Use the `alarm` skill in other trades and wire the lever to gates or lamps.
  The scout remembers a sighting across saves. It never appears by chance.

- Four more pillagers appear with armor in the usual trade roll, each with weight 4 and its own switch under `spawns`.
  A group gets at most one miner and one flier. Miners need a block they can dig nearby, fliers need open sky
  and fireworkers need room to shoot. Packs can use `require_armor` to give leggings when all armor rolls miss.
- Miners dig with a warning, fliers glide in after
  a horn, brewers throw splash potions and fireworkers shoot rockets. Each skill works in other occupations too.
- Miners can keep digging while an enemy and a breakable obstruction are in reach.
  The default `mining.blocks_per_fight` is 0 (unlimited). Set a positive cap or turn off `mining.enabled`. The block tag `slop_occupations:diggable` lists candidates.

- New armor can roll a trim and gems. Both chances scale with nearby gear. Drops keep both. Needs Slop Core 0.78.0.

- Structures keep at least their old share of trades, up to half of all eligible spawns.
- A guard can draw a Legendary weapon. The old `gear.best_score` default of 150 becomes 0 (no limit).
  Other limits stay. Special items stay out and the usual drop chance stays at 5%.

- With Mob Affixes, match trades to tiers up to half each. Tiered evokers take the place of some illagers
  and give no totems. Patrol leaders keep their banners. New setting `match_tiers` (on) and data files
  under `slop_rank`. Needs Slop Core 0.74.0.
- Some pillagers, vindicators and piglins have an occupation. Guards fight hand to hand and help their friends, marksmen
  shoot from 15 blocks and back off when you come close.
- Every occupation is a file, so a data pack can add its own for any mob.
- They carry anything that loot can be and suits them, from our other mods too. With Slop Fortune it is as good as what players
  nearby would find. Named weapons and what bosses give stay out, unless an occupation's file has a `signature` item. What
  you see on a mob is what may fall, worn. Settings under `gear`. Needs Slop Core 0.67.0.
- Those with an occupation have bodies of our own that wear any armor, and carry what tells their trade: a door for guards, a
  quiver of long arrows for marksmen. Players need the mod to see it. Guards among illagers now wear armor too.
- Resource packs can change bodies, items and movements.
- New setting `sewn_face_percent` (4): how many illagers have the rarer body.
- Places and squads of other mods can give a mob an occupation through the core.
- `/slop_occupation` gives one to a mob, for testing.
