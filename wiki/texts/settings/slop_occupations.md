title: Slop Occupations
for: server

`/slop reload` reads it again. These count for mobs without a tier that suit an occupation. The occupations themselves are in data packs. The four switches under `spawns` affect only new random assignments. Commands and existing mobs keep working.

- `config_version`: Leave this for the mod to update older files.
- `enabled`: Whether mobs have occupations. Off, those who have one act like others until it is on again.
- `match_tiers`: With Mob Affixes, give trades and tiers equal shares in the wild and patrols, up to half each. Evokers take the tiered spots of pillagers and vindicators. Off uses the separate chances below.
- `alone_percent`: Wild chance with separate rolls, in percent.
- `place_percent`: Chance among untiered mobs in structures and around outposts, mansions and bastions. With matching on, use the larger of this many trades and the number of tiered mobs, up to half of all spawns.
- `patrol_percent`: Chance for patrols with separate rolls.
- `raid_percent`: Chance for a raider without a tier.
- `sewn_face_percent`: How many illagers with an occupation have a rarer body, in percent. Only a look.
- `spawns.miner`: Let pillagers become miners near blocks they can dig.
- `spawns.flier`: Let pillagers become fliers under open sky.
- `spawns.brewer`: Let pillagers become brewers.
- `spawns.fireworker`: Let pillagers become fireworkers where they have room to shoot.
- `gear.drop_percent`: How often a piece of their gear falls when a player kills one. Looting adds to it.
- `gear.bare_percent`: Chance to skip each armor slot. Miners, fliers, brewers and fireworkers get leggings if every roll misses.
- `gear.trim_percent`: Chance per new piece at iron gear score or without a nearby score. Scales with nearby score up to certainty.
- `gear.gem_percent`: Chance to fill each empty gem socket at an iron gear score. Scales like the trim chance.
- `gear.best_score`: Zero leaves gear rolls unlimited. A positive score limits them. Upgrading clears the old default of 150 and keeps other limits.
- `gear.usual_odds`: How good their gear is without Slop Fortune. Each step has a `chance` next to the others, and gives a score between `from` and `to`.
- `mining.enabled`: Turn off to stop all occupations from digging, including ones added by packs.
- `mining.blocks_per_fight`: Set 1–256 to limit each miner per fight. Zero allows unlimited blocks and keeps the rest between breaks.
- `mining.break_ticks`: Ticks of blows and cracks before a block breaks.
- `mining.pause_ticks`: Minimum cooldown in ticks after a block breaks.
