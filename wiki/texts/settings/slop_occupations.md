title: Slop Occupations
for: server

`/slop reload` reads it again. These count for mobs without a tier that suit an occupation. The occupations themselves are in data packs.

- `enabled`: Whether mobs have occupations. Off, those who have one act like others until it is on again.
- `alone_percent`: How many get one when they appear anywhere, in percent.
- `place_percent`: The same in outposts, mansions, bastions and other places.
- `patrol_percent`: The same in patrols.
- `raid_percent`: The same in raids.
- `sewn_face_percent`: How many illagers with an occupation have a rarer body, in percent. Only a look.
- `gear.drop_percent`: How often a piece of their gear falls when a player kills one. Looting adds to it.
- `gear.bare_percent`: How many places for armor stay empty.
- `gear.best_score`: No piece is better than this. A crafted one of iron counts 100, of diamond 117, of netherite 133.
- `gear.usual_odds`: How good their gear is without Slop Fortune. Each step has a `chance` next to the others, and gives a score between `from` and `to`.
- `mining.enabled`: Turn off to stop all occupations from digging, including ones added by packs.
- `mining.blocks_per_fight`: How many blocks each miner can break in one fight.
- `mining.break_ticks`: Ticks of blows and cracks before a block breaks.
- `mining.pause_ticks`: Minimum rest in ticks after a block breaks.
