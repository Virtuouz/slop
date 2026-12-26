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
| `gear` | A weapon of these tiers, this often. Without a mod that has any, nothing |

### What is inside
An ordinary loot table of the type `minecraft:gift`. A data pack changes a boss's bag by having a file at the same place:

{{example mods/bosses/src/main/resources/data/slop_bosses/loot_table/bags/morwenna.json}}

A bag for a boss of Slop Bosses is called like the boss, such as `slop_bosses:morwenna`. Those of Mob Affixes are `slop_mob_affixes:netherite` and `slop_mob_affixes:nether_star`.

### In Java
{{example core/src/gametest/java/io/github/virtuouz/slop/core/test/LootBagGameTest.java from LootBags.give(server, profile.getId(), TRIAL)}}

It goes into the inventory, or to the feet if that is full. Whoever is dead or away gets it once they are back, also after a restart.
