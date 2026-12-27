#!/usr/bin/env python3
"""Pictures of the plain test castle in four lands: prints the steps for BossShots and lays out the data pack
that they need. The pack also gives the Nether clear, light air, for the pictures alone. A castle that finds
no room isn't built, and its pictures show the land without it.

mkdir -p testbed/build testbed/run/shots/screenshots/castle
python3 testbed/film/castle.py > testbed/build/castle.shots
./gradlew :testbed:runBossShots -Pshots=@$PWD/testbed/build/castle.shots

The pictures are in testbed/run/shots/screenshots/castle. With names, such as "nether1 hill", only those.
"""
import json
import pathlib
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
PACK = ROOT / "testbed/run/shots/datapacks/castle"

# Name: structure, dimension, start chunk, corner of the site with the floor's y, size, side of the gate.
# LargeSite finds these in the world with seed 1.
PLACES = {
    "nether1": ("castle", "minecraft:the_nether", (340, 100), (5412, 36, 1576), (121, 113), "E"),
    "nether2": ("castle", "minecraft:the_nether", (420, 100), (6696, 36, 1524), (113, 121), "S"),
    "nether3": ("castle", "minecraft:the_nether", (500, 100), (7924, 36, 1552), (121, 113), "E"),
    "hill": ("castle_on_a_hill", "test_castle:hills", (340, 100), (5364, 74, 1528), (121, 113), "W"),
    "void": ("castle_in_the_void", "minecraft:the_end", (460, 100), (7312, 61, 1548), (113, 121), "N"),
}
SIDES = {"N": (0, -1), "S": (0, 1), "E": (1, 0), "W": (-1, 0)}


def write(path, data):
    path = PACK / "data" / path
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data))


def pack():
    shutil.rmtree(PACK, ignore_errors=True)
    shutil.copytree(ROOT / "mods/poi/src/test/resources/castle", PACK, ignore=shutil.ignore_patterns("*.py", "__*"))
    write("minecraft/dimension_type/the_nether.json", {
        "ambient_light": 0.55, "bed_works": False, "coordinate_scale": 8.0, "effects": "minecraft:overworld",
        "fixed_time": 6000, "has_ceiling": True, "has_raids": False, "has_skylight": False, "height": 256,
        "infiniburn": "#minecraft:infiniburn_nether", "logical_height": 128, "min_y": 0,
        "monster_spawn_block_light_limit": 15, "monster_spawn_light_level": 7, "natural": False,
        "piglin_safe": True, "respawn_anchor_works": True, "ultrawarm": True})
    write("test_castle/dimension/hills.json", {"type": "minecraft:overworld", "generator": {
        "type": "minecraft:noise", "settings": "minecraft:overworld",
        "biome_source": {"type": "minecraft:multi_noise", "preset": "minecraft:overworld"}}})
    write("test_castle/worldgen/structure/castle_on_a_hill.json", {
        "type": "slop_poi:place", "site": "slop_poi:surface", "pois": ["test_castle:castle_on_a_hill"],
        "biomes": "#minecraft:is_overworld", "step": "top_layer_modification", "spawn_overrides": {}})


class Script:
    def __init__(self):
        self.tick = 10
        self.lines = ["1 packs file/castle", "2 hud off", "3 gamemode spectator @a", "3 steady",
                      "4 gamerule commandModificationBlockLimit 9000000", "5 time set 6000", "5 weather clear"]

    def step(self, line, wait=0):
        self.lines.append(f"{self.tick} {line}")
        self.tick += wait

    def place(self, name):
        structure, dimension, (cx, cz), (x, y, z), (wide, long), gate = PLACES[name]
        dx, dz = SIDES[gate]
        half = (long if dz else wide) // 2

        def at(front, right):
            """Blocks from the middle, seen from the castle."""
            return x + wide // 2 + dx * front - dz * right, z + long // 2 + dz * front + dx * right

        def look(front, right, up, to_front, to_right, to_up):
            a, b = at(front, right), at(to_front, to_right)
            return (f"execute in {dimension} run tp @a {a[0]} {y + up} {a[1]}"
                    f" facing {b[0]} {y + to_up} {b[1]}")

        def shot(what, *camera):
            self.step(look(*camera), 260)
            self.step(f"shot castle/{name}_{what}", 20)

        def fill(a, b, low, high):
            self.step(f"execute in {dimension} run fill {min(a[0], b[0])} {low} {min(a[1], b[1])}"
                      f" {max(a[0], b[0])} {high} {max(a[1], b[1])} air", 200)

        self.step(look(0, 0, 40, half, 0, 0), 2400)
        self.step(f"execute in {dimension} run place structure test_castle:{structure}"
                  f" {cx * 16 + 8} 64 {cz * 16 + 8}", 300)
        shot("gate", half + 34, -16, 14, half, 0, 6)
        shot("corner", half + 34, half + 30, 40, 0, 0, 8)
        shot("back", -half - 34, -half - 24, 34, 0, 0, 12)
        shot("yard", half - 8, 18, 4, 0, 0, 16)
        # Nothing may run into what is cut open now.
        self.step("tick freeze", 5)
        if "nether" in name:
            fill(at(half + 40, -half - 40), at(-half - 40, half + 40), y + 70, 127)
        shot("above", 4, 0, 140, 0, 0, 0)
        fill(at(half + 30, 0), at(-half - 30, 95), max(y - 30, 1), y + 100)
        shot("cut", 0, 92, 30, 0, 0, 14)
        shot("cut_near", 0, 50, 26, 0, 0, 18)
        self.step("tick unfreeze", 20)


pack()
script = Script()
for one in sys.argv[1:] or PLACES:
    script.place(one)
script.step("hud on")
print(";\n".join(script.lines))
