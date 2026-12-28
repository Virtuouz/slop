title: Occupations for mobs
state: done

With [Slop Occupations](/mods/occupations/) one file gives mobs a trade, with gear and skills. This one makes pillagers and piglins marksmen:

{{example mods/occupations/src/main/resources/data/slop_occupations/slop_occupation/marksman.json}}

- `mobs`: Who can have it. A name with `#` is a tag.
- `weight`: How often chance chooses it next to others for the same mob. With 0 only places, mods and commands give it.
- `kit`: For each slot the kinds of gear. One of them is drawn.
- `skills`: `slop_occupations:melee` fights hand to hand, `slop_occupations:ranged` keeps its distance, `slop_occupations:defend` helps friends within `radius` blocks.

The files are in `data/<namespace>/slop_occupation/`.

### Kinds of gear
A kind has two files of the same name. The item tag `kind/<name>` says what belongs to it, so that a mob keeps what fits. The loot table `kind/<name>` says what a mob draws:

{{example mods/occupations/src/main/resources/data/slop_occupations/loot_table/kind/sword.json}}

### Tags
- Structures in `slop_occupations:manned` are places where many mobs have an occupation.
- Only mobs in `slop_occupations:shows_armor` get armor.

### Mods
`Occupations.give(mob, id)` in the core gives a mob an occupation, `Occupations.of(mob)` asks for it, and `Occupations.CHANGED` tells of changes. The [design](https://github.com/Virtuouz/slop/blob/main/docs/occupations.md) explains the rest.
