# Unreleased

- Wild guards and marksmen stay close to their share at iron even when tiers become common.
  New setting `wild_minimum_percent` (1.4). Set it to 0 for the old odds. Needs Slop Core 0.68.0.

- Some pillagers, vindicators and piglins have an occupation. Guards fight hand to hand and help their friends, marksmen
  shoot from 15 blocks and back off when you come close.
- They are mostly in outposts, mansions, bastions, patrols and raids, and seldom anywhere else.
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
