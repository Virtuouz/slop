# Adding a unique

Give it a stable ID. Many players can earn one and a player can keep several.
The file describes new copies. The server reads recipes at world start, so restart
after editing them. Use a resource pack for models, textures and translations.

## Choose a recipe

For a weapon with parts, start from [Gravemaker](../mods/weapons/src/main/resources/data/slop_weapons/slop_weapons/named/gravemaker.json).
Keep it in `data/<namespace>/slop_weapons/named/<path>.json`. The base type, rarity, blade,
handle, materials and size use the [Weapons rules](../mods/weapons/README.md#named-weapons).
The score is one uniform roll on its power curve. Effects cost shares of its budget.
An existing hammer still has its original component, ID, score, effects and parts.
An old pack without sources can still use its named recipe by command or loot function.

For a durable item such as a bow, sword, helmet or pickaxe with Weapons installed, use
`data/<namespace>/slop_weapons/unique/<path>.json`. This example needs the pack's
own occupation, model overrides, effect and ability.

```json
{
  "item": "minecraft:iron_pickaxe",
  "name": { "translate": "item.example.pick" },
  "lore": { "translate": "item.example.pick.story" },
  "frame": "example:named/pick",
  "looks": [{ "model": 6281 }, { "model": 6282, "glint": true, "glow": "example:hot" }],
  "strength": [1.01, 1.05],
  "ability": "example:crack",
  "effects": { "example:echo": 1.5 },
  "sources": [{ "kind": "carrier", "id": "example:miner", "chance": 0.04 }]
}
```

Only `item` and `name` are needed to make a plain copy. Give it at least one source
to be found. Use a different ID for every recipe, including those in Weapons.
The default strength range is 1 to 1.05. Use increasing factors between 0.5 and 2.
A copy rolls once. Its maximum durability is the base times the factor, rounded.
The item name and ID stay on the stack. A missing base item can't be made.
Plain effects map each existing gear effect ID to a base strength. The same
roll multiplies that strength, subject to the effect's slot, maximum and mod requirements. Missing effects do nothing.

## Common fields

- `ability` names a [Combat ability](combat-engine.md#abilities) at the named item rank.
  The engine supplies the keys and cooldowns. Without Combat the item still works.
- `lore` stores a text component and `frame` a style ID for the tooltip mod.
- `looks` lists steps starting at zero. A copy starts at step zero. Each `model`
  is a custom model data number. Supply the corresponding overrides on the base
  item. `glint` asks for the game's moving foil. `glow` is a resource ID for a
  renderer that knows how to draw a light layer. Leave out `looks` for the usual
  model or a weapon's own parts. Code that changes steps calls
  `Uniques.look(stack, recipe, step)` on the server. The recipe supplies the
  appearances. The item decides when its state changes.
- `sources` is an explicit list. Each entry takes a kind, an exact ID and a
  chance strictly above zero and below one. Usually choose 0.02 to 0.05.
  Omitting chance means 0.03. No wildcard, fallback chest or substitute source.
  Fortune still governs ordinary finds and mob tiers. A unique has its own odds
  and strength, independent of another item in the same chest.

To keep two finds apart in a bag, give both sources the same `exclusive` resource ID.
The first successful copy claims that group for this draw. A miss reserves nothing.
The next bag starts afresh. Use `"exclusive": "slop_weapons:swarm"` for the Swarm
Keeper's Bow to share Zergit's place.

## Choose where it belongs

| Kind | What the ID names | When to roll |
| --- | --- | --- |
| `boss` | A boss bag such as `slop_bosses:morwenna` | Each participant opens their own bag. |
| `boss` | A Mob Affixes weapon slot such as `slop_mob_affixes:nether_star/gravelord` | On a player kill when that tier gives a weapon. The first successful recipe takes its place. |
| `event` | The event itself, such as `slop_events:swarm` | Only after success. The final reward bag remembers which event was won, even for an offline player. Events sharing a bag keep separate chances. |
| `carrier` | An occupation ID | On assignment the mob equips one of its listed recipes. A player kill can drop that very copy after the mob hits with it or wears it as armor. Choose a mob whose AI uses the item. |
| `chest` | A chest loot table such as `minecraft:chests/ancient_city` | Once when the outer table is drawn. A village chest qualifies only if named. |
| `trade` | A villager profession such as `minecraft:armorer` | When the profession's offers are generated at `level` (1–5, default 5). The price is `emeralds` (1–64, default 32), one sale per restock. |

Gravemaker is an exception to the usual odds. Gravelords drop a weapon on
40% of kills. The recipe takes 25% of those at Netherite and 62.5% at Nether
Star, or 10% and 25% of kills. The participants' bags never roll it.
Existing customized named rewards keep their own chance and take precedence.

## Check it

Run `./gradlew :testbed:build` with the whole set of mods. Its game tests check
shipped recipes against source IDs, including boss titles and tiers, event
rewards, occupations, chest tables and professions. They flag missing sources,
bad recipes and duplicate IDs. They cannot tell whether a server has enabled
an event or whether the chosen mob can fight with a bow. Test those in play.
When a source mod is absent, it never offers its source. No feature mod needs
another to load.

A gear mod can enable the plain recipe independently by calling
`PlainUnique.register(ResourceLocation.parse("mymod:unique"))` at startup.
That reads `data/<namespace>/mymod/unique/<path>.json` without Weapons.
Core alone registers no gear data.

A mod with its own saved gear format can embed `Unique.FIELDS` in its synced
recipe codec and call `Uniques.register` at startup. Its maker receives the
recipe ID, registries and random source. Return an empty optional if the piece
can't be made. Report the stable ID in `GearMod.Identity.named`. See
`WeaponRegistries` and `NamedWeapons` for the working example.
