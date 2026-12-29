title: Slop Occupations
for: server

`/slop reload` reads it again. These count for mobs without a tier that suit an occupation. The occupations themselves are in data packs.

- `enabled`: Whether mobs have occupations. Off, those who have one act like others until it is on again.
- `match_tiers`: With Mob Affixes, give trades and tiers equal shares up to half each. Evokers take the tiered spots of pillagers and vindicators. Off uses the separate chances below.
- `alone_percent`: Wild chance with separate rolls, in percent.
- `place_percent`: Chance in structures and around outposts, mansions and bastions with separate rolls.
- `patrol_percent`: Chance for patrols with separate rolls.
- `raid_percent`: Chance for a raider without a tier.
- `sewn_face_percent`: How many illagers with an occupation have a rarer body, in percent. Only a look.
- `gear.drop_percent`: How often a piece of their gear falls when a player kills one. Looting adds to it.
- `gear.bare_percent`: How many places for armor stay empty.
- `gear.best_score`: No piece is better than this. A crafted one of iron counts 100, of diamond 117, of netherite 133.
- `gear.usual_odds`: How good their gear is without Slop Fortune. Each step has a `chance` next to the others, and gives a score between `from` and `to`.
