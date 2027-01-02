# Slop Places

Places to find, for [Slop POI](../poi/README.md), which builds them. Only data, no code. In preparation.

How often places come is set in `config/slop_poi.json`: `scene_distance` for small scenes, `distance` for ordinary places,
`landmark_distance` for the large ones. `left_out` takes single places out.

## Adding a family

A family is a folder in `families/` with `brief.json` and `family.py`; `python3 tools/poi/build.py <name>` writes its data pack
and `manifest.json`. Nothing else names it: the structure sets, which hold all families, are made by Gradle from the briefs.

| Field of the brief | |
|---|---|
| `scale` | `scene` and `landmark` have sets of their own; `small` and `medium` are ordinary places, drawn by Slop POI from all it knows |
| `weight` | For scenes and landmarks: how often this one comes among them, 1 if left out. Ordinary places have `rarity` in their `poi` file |

How one is made is in the skills [poi-author](../../.agents/skills/poi-author/SKILL.md) and
[poi-review](../../.agents/skills/poi-review/SKILL.md). `python3 tools/poi/catalog.py` lists all families, which are alike (`similar <id>`)
and what there is little of (`gaps`).

Two families may bring the same file, such as a tag, but not two versions of it: the build stops and names both.

`./gradlew :mods:places:runGameTest` looks for all families on the Overworld's land and checks that what is there stands on
the ground, away from water, and as planned. `-PplaceSpots=800` looks at more spots.
