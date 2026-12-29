title: Loot bags
state: done
issues: 355

A loot bag belongs to one player and is opened with a right-click. What is inside is only drawn then.

### A kind of bag
A file `data/<pack>/slop_loot_bag/<name>.json` makes a kind:

{{example mods/bosses/src/main/resources/data/slop_bosses/slop_loot_bag/morwenna.json}}

| Field | Meaning |
|---|---|
| `loot_table` | What is drawn when it is opened |
| `name` | Its name, as a text of the game. Players without the mods see the `fallback` |
| `color` | The color of the name, such as `"#E04A3A"` or `"gold"` |
| `look` | Its model, `models/item/loot_bag/<name>.json` in a resource pack. Without it that of the kind's own name, and if there is none a plain sack. Fire on it can [move](/makers/moving-looks/) |
| `gear` | A weapon with a `score` in this range, this often. Without a `score` it is one as bosses usually give. Without a mod that has any, nothing |

### How good its weapon is
A score is one number for a whole piece of gear: its material, what it rolled, its effects and gems. Players never see it. 100 is crafted iron, 117 diamond and 133 netherite. Bosses in Netherite give 145 to 210 and those in Nether Star 170 to 265, so a good find of one is better than a poor one of the other. The loot function `slop_weapons:weapon` takes the same `score`, and so do the rewards of Mob Affixes. `/slopweapons score` says what the weapon in your hand has.

### What is inside
An ordinary loot table of the type `minecraft:gift`. A data pack changes a boss's bag by having a file at the same place:

{{example mods/bosses/src/main/resources/data/slop_bosses/loot_table/bags/morwenna.json}}

A bag for a boss of Slop Bosses is called like the boss, such as `slop_bosses:morwenna`. Those of Mob Affixes are `slop_mob_affixes:netherite` and `slop_mob_affixes:nether_star`.

### A unique in a bag
A [unique recipe](/makers/gear/) can name a boss by its bag ID or an event by its event ID. Each participant gets a separate chance when opening the bag. Even if two events give the same kind of bag, the game remembers which event you won.

### In Java
{{example core/src/gametest/java/io/github/virtuouz/slop/core/test/LootBagGameTest.java from LootBags.give(server, profile.getId(), TRIAL)}}

It goes into the inventory, or to the feet if that is full. Whoever is dead or away gets it once they are back, also after a restart.
