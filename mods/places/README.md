# Slop Places

Places to find, for [Slop POI](../poi/README.md), which builds them. Only data, no code. In preparation.

How often places come is set in `config/slop_poi.json`: `scene_distance` for small scenes, `distance` for ordinary places,
`landmark_distance` for the large ones. `left_out` takes single places out.

## Adding a family

A family is a folder in `families/` with `brief.json` and `family.py`; `python3 tools/poi/build.py <name>` writes its data pack
and `manifest.json`. Nothing else names it: the structure sets, which hold all families, are made by Gradle from the briefs.

| Field of the brief | |
|---|---|
| `scale` | `scene` and `landmark` have sets of their own; `small` and `medium` are ordinary places, drawn by Slop POI from all it knows. Dungeons wider than 48 blocks are landmarks too |
| `weight` | For scenes and landmarks: how often this one comes among them, 1 if left out. Ordinary places have `rarity` in their `poi` file |

How one is made is in the skills [poi-author](../../.agents/skills/poi-author/SKILL.md) and
[poi-review](../../.agents/skills/poi-review/SKILL.md). `python3 tools/poi/catalog.py` lists all families, which are alike (`similar <id>`)
and what there is little of (`gaps`).

Two families may bring the same file, such as a tag, but not two versions of it: the build stops and names both.

`./gradlew :mods:places:runGameTest` looks for all families on the Overworld's land and checks that what is there stands on
the ground, away from water, and as planned. `-PplaceSpots=800` looks at more spots.

## Dungeons

Three families lie below the ground, each with an entrance above it, trial spawners in their halls and a ladder out near the end:

| Family | Size | Rooms | What it is made of | Who is there |
|---|---|---|---|---|
| `weavers_prospect` | up to 55 wide, 2 floors down | 13 to 17 | Caves and galleries of a mine, webs | Spiders |
| `poisoned_cistern` | up to 63 wide, 3 floors down | 18 to 22 | Bricks, green copper and prismarine | Drowned, witches |
| `choir_below` | up to 127 wide, 4 floors down | 72 to 88 | Tuff and deepslate: naves, rotundas, crypts | Illagers and the dead they dig up |

What they cost is in `docs/performance.md`. To measure again, run the game tests with `-PplaceTests=Dungeon`; `-PplaceShare=40
-PplaceShareOf=choir_below` with `-PplaceTests=SiteShare` says at how many spots of each biome a family finds its land.
