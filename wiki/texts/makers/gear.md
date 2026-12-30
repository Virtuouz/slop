title: Gear and its rolls
state: done
issues: 205, 206

Weapons and armor share one set of rules: rarities, effects, gems, new rolls and their tooltips. A data pack can add to all of it, and a mod can add a new kind of gear.

{{diagram gear}}

### A unique item
With Slop Weapons, put a durable item’s recipe in `data/<pack>/slop_weapons/unique/<name>.json`. A weapon with parts uses `slop_weapons/named`. Under `sources`, give each entry a `kind`, an `id` and a `chance` between zero and one. Leave out the chance for the usual three in a hundred.

For a titled miniboss use `boss` and `slop_mob_affixes:<tier>/<keyword>`. The chance is a share of the weapons that boss drops. A unique can also name a [boss bag or an event](/makers/loot-bags/), an occupation that fights with it, a chest table or a villager profession. Only listed sources count. The name stays the same from one copy to the next, while strength varies a little.

### An effect
A file `data/<pack>/slop_armor/effect/<name>.json`, or `slop_weapons` for weapons. This one is the Cold Trail: while you sprint, you leave a trail that slows whoever steps on it.

{{example mods/armor/src/main/resources/data/slop_armor/slop_armor/effect/cold_trail.json}}

| Field | What it says |
|---|---|
| `trigger` | When it acts |
| `conditions` | What has to be true, if anything |
| `actions` | What it does. `$strength` is how strong it has rolled |
| `price` | How its strength is paid for. Strong effects cost damage or armor |
| `share` | The least and the most that a roll spends on it |
| `slots` | Where it can be: `weapon`, `head`, `chest`, `legs`, `feet`, `ring`, `necklace` or `trinket` |
| `weight` | How often it comes up |
| `maximum` | The most that several pieces reach together |

An effect without a trigger can change an attribute instead, such as your health:

{{example core/src/gametest/resources/data/slop_core_test/slop_core_test/effect/vigor.json}}

### A gem
A gem names what it does and where it fits. In a gem file, `slots` can include `weapon` for melee (the default), `ranged` for bows and `magic` for casting items, alongside the worn slots above. What it does is written in Java. It can listen to every attack of its owner, to hits on them and on friends nearby, and to a key that can require sneaking. Weapon gems that override `skill` and effects triggered by `slop_weapons:use` get numbered keys automatically.

{{example core/src/gametest/resources/data/slop_core_test/slop_core_test/gem/first.json}}

### An armor set
A shell says how armor looks, what it weighs and what several pieces of it do. Without `two_pieces` and `four_pieces` it is armor that belongs to no set.

{{example mods/armor/src/main/resources/data/slop_armor/slop_armor/shell/rift_set.json}}

Files are read when the world starts. One with a mistake is left out, and the server's log names it.

### A trim
What an armor trim does is a file `data/<pack>/slop_armor/trim_pattern/<name>.json`, also for patterns of other mods. Five numbers in brackets are for one to four pieces, and for four with the help of the material. A pattern names one of the rules of Slop Armor:

{{example mods/armor/src/main/resources/data/slop_armor/slop_armor/trim_pattern/ward.json}}

Or it holds an effect, without `price` and `share`, because it is never rolled:

{{example mods/armor/src/main/resources/data/slop_armor/slop_armor/trim_pattern/shaper.json}}

A file in `trim_material` says when a material counts as one extra piece, and for how many seconds longer:

{{example mods/armor/src/main/resources/data/slop_armor/slop_armor/trim_material/copper.json}}

### Several pieces at once
All pieces you wear act together. If two have the same effect, the stronger counts in full and every other one half. The same gem works only once. Of an effect without `price` and `share` only the strongest counts.
