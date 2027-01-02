"""Writes the loot themes: for each use of a room what a chest and what a barrel of it hold.

Run it after a change and commit what it writes. The tables are ordinary data, so a pack can replace any of them or add
themes of its own; nothing here is known to the code.
"""

import json
from pathlib import Path

DATA = Path(__file__).resolve().parents[1] / "src/main/resources/data/slop_poi"


def item(name, weight, low=1, high=None, worn=False):
    entry = {"type": "minecraft:item", "name": f"minecraft:{name}", "weight": weight}
    functions = []
    if (high or low) > 1:
        functions.append({"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high or low}})
    if worn:
        functions.append({"function": "minecraft:set_damage", "damage": {"type": "minecraft:uniform", "min": 0.2, "max": 0.8}})
    if functions:
        entry["functions"] = functions
    return entry


def pool(low, high, *entries):
    return {"rolls": low if low == high else {"type": "minecraft:uniform", "min": low, "max": high}, "entries": list(entries)}


def weapon(chance, *types, score=None):
    """A weapon of one of these kinds, if Slop Weapons is there and has it."""
    function = {"function": "slop_poi:fitting", "from": "slop_weapons:weapon", "registry": "slop_weapons:weapon_type",
                "types": [f"slop_weapons:{t}" for t in types], **({"score": score} if score else {})}
    made = {"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:stick", "functions": [function]}]}
    if chance < 1:
        made["conditions"] = [{"condition": "minecraft:random_chance", "chance": chance}]
    return made


FOOD = [item("bread", 8, 1, 3), item("potato", 6, 2, 5), item("carrot", 6, 2, 5), item("apple", 4, 1, 3), item("beetroot", 3, 2, 4),
        item("cooked_mutton", 3, 1, 2), item("cooked_cod", 3, 1, 2), item("sugar", 2, 1, 4),
        item("honey_bottle", 1), item("brown_mushroom", 2, 1, 3)]
ARMS = [item("iron_sword", 4, worn=True), item("iron_axe", 3, worn=True), item("shield", 4, worn=True), item("crossbow", 3, worn=True),
        item("iron_helmet", 3, worn=True), item("iron_chestplate", 2, worn=True), item("iron_leggings", 2, worn=True),
        item("iron_boots", 3, worn=True), item("chainmail_chestplate", 2), item("chainmail_helmet", 2)]

# theme: (chest, barrel)
THEMES = {
    "kitchen": ([pool(4, 7, *FOOD), pool(0, 2, item("bowl", 4, 1, 3), item("bucket", 1), item("charcoal", 4, 2, 5), item("emerald", 1)),
                 weapon(0.1, "hatchet", "battle_axe", "dagger")],
                [pool(2, 4, *FOOD), weapon(0.1, "hatchet", "battle_axe", "dagger")]),
    "armory": ([pool(3, 5, *ARMS), pool(1, 1, item("arrow", 6, 6, 16), item("iron_ingot", 4, 1, 4), item("leather", 2, 1, 3)),
                weapon(0.6, "sword", "hammer", "great_hammer", "ultra_greatsword", "battle_axe", "short_bow", "long_bow", "spear")],
               [pool(1, 2, item("arrow", 8, 5, 14), item("stick", 3, 2, 6), item("iron_nugget", 4, 3, 9), item("flint", 3, 2, 5),
                     item("iron_sword", 1, worn=True)), weapon(0.08, "sword", "dagger", "hatchet")]),
    "barracks": ([pool(3, 5, item("bread", 6, 1, 3), item("arrow", 6, 3, 9), item("leather_boots", 2), item("leather_helmet", 2),
                       item("iron_nugget", 5, 2, 8), item("bone", 3, 1, 3), item("emerald", 2, 1, 2), item("torch", 4, 2, 6)),
                  weapon(0.15, "sword", "dagger", "hatchet")],
                 [pool(1, 3, item("bread", 6, 1, 2), item("arrow", 4, 2, 6), item("torch", 5, 2, 5), item("string", 3, 1, 3))]),
    "study": ([pool(2, 5, item("paper", 8, 2, 6), item("book", 5, 1, 2), item("ink_sac", 4, 1, 3), item("feather", 4, 1, 3),
                    item("map", 2), item("experience_bottle", 1), item("emerald", 1))],
              [pool(1, 3, item("paper", 8, 1, 5), item("feather", 4, 1, 3), item("candle", 3, 1, 2))]),
    "chapel": ([pool(2, 4, item("candle", 8, 1, 4), item("gold_nugget", 5, 2, 7), item("book", 3), item("glass_bottle", 3, 1, 2),
                     item("golden_carrot", 2), item("honeycomb", 3, 1, 3))],
               [pool(1, 3, item("candle", 6, 1, 4), item("honeycomb", 4, 1, 3), item("glass_bottle", 4, 1, 2))]),
    "prison": ([pool(2, 4, item("bone", 8, 1, 4), item("rotten_flesh", 6, 1, 3), item("chain", 4, 1, 3), item("iron_nugget", 4, 1, 5),
                     item("leather_boots", 2, worn=True), item("emerald", 1))],
               [pool(1, 2, item("bone", 6, 1, 3), item("rotten_flesh", 5, 1, 3), item("wheat", 5, 1, 4), item("chain", 2))]),
    "storeroom": ([pool(3, 6, item("wheat", 6, 2, 6), item("coal", 6, 2, 6), item("string", 4, 1, 4), item("torch", 5, 3, 8),
                        item("iron_ingot", 2, 1, 2), item("oak_planks", 4, 4, 12), item("leather", 3, 1, 3), item("lantern", 2))],
                  [pool(1, 3, item("wheat", 6, 2, 5), item("coal", 5, 1, 4), item("oak_planks", 4, 3, 8), item("string", 3, 1, 3))]),
    "toll": ([pool(3, 5, item("iron_nugget", 7, 4, 12), item("gold_nugget", 5, 2, 8), item("emerald", 3, 1, 4), item("paper", 4, 1, 4),
                   item("copper_ingot", 4, 1, 5)), weapon(0.08, "dagger", "sword")],
             [pool(1, 3, item("iron_nugget", 5, 2, 7), item("wheat", 4, 2, 6), item("copper_ingot", 3, 1, 3), item("salmon", 2, 1, 2))]),
    "stable": ([pool(2, 4, item("wheat", 8, 2, 8), item("leather", 4, 1, 3), item("saddle", 1), item("lead", 3), item("iron_horse_armor", 1),
                     item("apple", 4, 1, 3))],
               [pool(1, 3, item("wheat", 8, 2, 6), item("carrot", 4, 1, 4), item("lead", 1))]),
    "workshop": ([pool(3, 5, item("iron_ingot", 4, 1, 3), item("stick", 5, 2, 8), item("flint_and_steel", 2), item("iron_pickaxe", 2, worn=True),
                       item("shears", 2, worn=True), item("coal", 5, 2, 6), item("copper_ingot", 4, 1, 4)), weapon(0.1, "hammer", "hatchet")],
                 [pool(1, 3, item("stick", 6, 2, 6), item("coal", 6, 1, 5), item("iron_nugget", 5, 2, 8), item("clay_ball", 3, 2, 6))]),
}


# What a vault gives for a key, once to each player. It is worth the way to the key.
VAULT = [pool(1, 1, item("diamond", 3, 1, 3), item("emerald", 4, 4, 10), item("gold_ingot", 4, 3, 8), item("golden_apple", 2), item("ender_pearl", 2, 1, 3)),
         pool(1, 2, item("experience_bottle", 4, 2, 5), item("iron_ingot", 4, 3, 7), item("name_tag", 1), item("saddle", 1)),
         weapon(0.7, "sword", "hammer", "great_hammer", "ultra_greatsword", "battle_axe", "short_bow", "long_bow", "spear", "dagger")]


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n")


def main():
    write(DATA / "loot_table/themes/vault.json", {"type": "minecraft:chest", "pools": VAULT})
    for name, (chest, small) in THEMES.items():
        write(DATA / f"loot_table/themes/{name}.json", {"type": "minecraft:chest", "pools": chest})
        write(DATA / f"loot_table/themes/small/{name}.json", {"type": "minecraft:chest", "pools": small})
        write(DATA / f"slop_poi/loot_theme/{name}.json", {"table": f"slop_poi:themes/{name}", "small": f"slop_poi:themes/small/{name}"})


if __name__ == "__main__":
    main()
