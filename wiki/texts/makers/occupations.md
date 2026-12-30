title: Occupations for mobs
state: done

With [Slop Occupations](/mods/occupations/) one file gives mobs a trade, with gear and skills. This one makes pillagers and piglins marksmen:

{{example mods/occupations/src/main/resources/data/slop_occupations/slop_occupation/marksman.json}}

- `mobs`: Who can have it. A name with `#` is a tag.
- `weight`: How often chance chooses it next to others for the same mob. With 0 only places, mods and commands give it.
- `kit`: For each slot the kinds of gear. One of them is drawn.
- `skills`: `slop_occupations:melee` fights hand to hand, `slop_occupations:ranged` keeps its distance, `slop_occupations:defend` helps friends within `radius` blocks.

To choose who gets a tier in a pillager’s place, put `{"tiered":"minecraft:evoker"}` in `data/minecraft/slop_rank/pillager.json`. The path names the original kind. Missing or unknown kinds leave the tier on the original. Only kinds that can draw a trade use this file.

The occupation files are in `data/<namespace>/slop_occupation/`.

### Set a watch
Give a piglin or pillager the `slop_occupations:scout` occupation, or add the `slop_occupations:alarm` skill to a custom role. The scout watches within `range` (40 blocks by default) and needs `windup_ticks` (30 by default) at the alarm. Wire a floor lever to gates or lamps and assign it with `/slop_occupation alarm <mobs> <x> <y> <z>`. The lever must be off and within 32 blocks. Each assignment triggers the alarm once.

### Kinds of gear
A kind is an item tag `kind/<name>`. Whatever is in it can be drawn, as good as loot is there, and a mob keeps what is in it:

{{example mods/occupations/src/main/resources/data/slop_occupations/tags/item/kind/sword.json}}

### An item of its own
With `signature` some of them carry one item that nobody gets by chance:

`"signature": { "slot": "mainhand", "loot": "my_pack:cleaver", "carry_percent": 5, "drop_percent": 20 }`

`loot` is a loot table of the type `minecraft:equipment` that makes the item. The kit adds no trims or gems to a signature item.

### Tags
- Structures in `slop_occupations:manned` are places where many mobs have an occupation.
- Items and trim patterns in `slop_core:special` are never drawn.
- Only mobs in `slop_occupations:shows_armor` get armor.

### Mods
`Occupations.give(mob, id)` in the core gives a mob an occupation, `Occupations.of(mob)` asks for it, and `Occupations.CHANGED` tells of changes. The [design](https://github.com/Virtuouz/slop/blob/main/docs/occupations.md) explains the rest.

### Pillager trades
The four rarer trades have weight 4 each alongside guard and marksman at 10 each. The site checks, group limits and [spawn switches](/settings/occupations/) follow the built-in occupation IDs. A new occupation can reuse a skill without those limits.

Set `require_armor` to `true` and include `legs` in the kit to draw leggings when all armor rolls miss. Leave it out for the usual independent rolls.

### Castle piglins
Try `/slop_occupation spawn minecraft:piglin slop_occupations:butcher` in the Nether. The other names are `royal_guard`, `castle_marksman`, `castle_flier`, `castle_brewer` and `castle_miner`. All six have a spawn weight of zero. Place witches separately.

{{example mods/occupations/src/main/resources/data/slop_occupations/slop_occupation/butcher.json}}

- `slop_occupations:duty` keeps piglins from despawning at a distance. While idle they swing at an adjacent block in the `station` block tag at foot height. The swing leaves the block intact. Without a station they scan from side to side at `pitch` degrees down. Set `period_ticks` for the interval between swings or turns.
- `full_armor` fills each empty armor slot listed in the kit, as on a royal guard. It leaves existing armor in place.
- A brewer’s optional `patients` entity type tag adds healing targets when neither mob belongs to a team and neither targets the other. `slop_occupations:apothecary` includes piglins and witches.

### Utilities
Any occupation can include these in its `skills`. Here is a brewer with all the defaults.

{{example mods/occupations/src/main/resources/data/slop_occupations/slop_occupation/brewer.json}}

- `slop_occupations:brew` throws within `range` blocks after `windup_ticks`, then waits `cooldown_ticks`. Only `heals` throws per fight can heal allies.
- `slop_occupations:glide` waits `horn_ticks` after sounding the horn, then glides once. Equip a working elytra in the chest slot.
- `slop_occupations:fireworks` loads rockets in a crossbow. Give the mob a crossbow and use `ranged` to set the distance.
- `slop_occupations:dig` works under the server's [mining limits](/settings/occupations/). The block tag `slop_occupations:diggable` lists candidates. Even a pack cannot let miners break block entities, doors, beds, obsidian, spawners, portals or bedrock.

{{example mods/occupations/src/main/resources/data/slop_occupations/tags/block/diggable.json}}
