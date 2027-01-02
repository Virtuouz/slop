#!/usr/bin/env python3
"""Pictures of a family's places in the game, from the plans that poiCheck writes: prints the steps for BossShots and
lays out the data pack. The places stand on a flat meadow of their own, so the plan says where every room is.

./gradlew :mods:poi:poiCheck -Pdata=<family>/pack -Ppictures=3 -Pout=testbed/build/atlas
python3 testbed/film/atlas.py <family>/pack testbed/build/atlas slop_places:ninth_tollhouse 0 2 > testbed/build/atlas.shots
./gradlew :testbed:runBossShots -Pshots=@$PWD/testbed/build/atlas.shots

For each seed: the way up to the door at a player's height, the threshold, each room from its door, a cut open view
from above and the front at night. 'scene=17x7x9' instead of seeds films a place without rooms, and 'hills=taiga'
puts the structure of that name on ordinary land of that biome. In testbed/run/shots/screenshots/atlas.
"""
import json
import pathlib
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
PACK = ROOT / "testbed/run/shots/datapacks/atlas"
MEADOW = "atlas_film:meadow"
FLOOR = 64  # the meadow's grass
APART = 96
GAP = 8  # PoiCommands.GAP
STEPS = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}


def pack(family, biomes):
    shutil.rmtree(PACK, ignore_errors=True)
    shutil.copytree(family, PACK)
    (PACK / "data/atlas_film/dimension").mkdir(parents=True)
    for biome in biomes:
        (PACK / f"data/atlas_film/dimension/{biome}.json").write_text(json.dumps({
            "type": "minecraft:overworld", "generator": {
                "type": "minecraft:noise", "settings": "minecraft:overworld",
                "biome_source": {"type": "minecraft:fixed", "biome": f"minecraft:{biome}"}}}))
    land = PACK / "data/atlas_film/dimension/meadow.json"
    land.write_text(json.dumps({"type": "minecraft:overworld", "generator": {"type": "minecraft:flat", "settings": {
        "biome": "minecraft:plains", "features": True, "lakes": False, "structure_overrides": [], "layers": [
            {"block": "minecraft:stone", "height": 125}, {"block": "minecraft:dirt", "height": 3},
            {"block": "minecraft:grass_block", "height": 1}]}}}))


class Script:
    def __init__(self, name):
        self.tick = 10
        self.name = name
        self.lines = ["1 packs file/atlas", "2 hud off", "3 gamemode spectator @a", "4 time set 2200", "4 weather clear",
                      "4 gamerule doDaylightCycle false", "4 gamerule doMobSpawning false", "4 distance 8"]

    def step(self, line, wait=0):
        self.lines.append(f"{self.tick} {line}")
        self.tick += wait

    def look(self, a, b, wait=30):
        self.step("execute in {} run tp @a {:.2f} {:.2f} {:.2f} facing {:.2f} {:.2f} {:.2f}".format(MEADOW, *a, *b), wait)

    def shot(self, what, a, b, wait=30):
        # The camera is the eyes, which are 1.62 above the feet.
        self.look((a[0], a[1] - 1.62, a[2]), b, wait)
        self.step(f"shot atlas/{self.name}_{what}", 6)


def middle(box):
    f = box["from"]
    return f["x"] + box["width"] / 2, f["y"], f["z"] + box["length"] / 2


def markers(plan):
    """As Marker.unpack reads them: kind, id, place, facing and room."""
    kinds = ["FURNITURE", "LOOT", "MOB", "BOSS", "DECOR", "POST", "CAPTIVE", "KEY"]
    d = plan["markers"]["data"]
    for i in range(0, len(d), 5):
        yield kinds[d[i] >> 4 & 15], plan["markers"]["ids"][d[i] >> 8], d[i + 1:i + 4], ["north", "east", "south", "west"][d[i] & 15], d[i + 4]


def open_all(script, plan, names, at, rooms=("kitchen", "armory")):
    """What is in the chests and barrels of a kitchen and an armory, in their own screens."""
    done = {}
    script.step("gamemode creative @a", 5)
    for kind, name, (x, y, z), facing, spot in markers(plan):
        what = names[spot].split(":")[-1].split("/")[-1]
        if kind != "LOOT" or what not in rooms or "vault" in name or done.get(what, 0) > 2:
            continue
        floor = next(r["box"]["from"]["y"] for r in plan["rooms"] if r["spot"] == spot)
        dx, dz = STEPS[facing]
        done[what] = done.get(what, 0) + 1
        script.look(at(x + 0.5 + dx * 1.4, floor, z + 0.5 + dz * 1.4), at(x + 0.5, y + 0.5, z + 0.5), 20)
        script.step("menu 0", 12)
        script.step(f"shot atlas/{script.name}_open_{what}_{done[what]}", 6)
        script.step("close", 4)
    script.step("gamemode spectator @a", 5)


def film(script, poi, folder, seed, row):
    stem = poi.replace(":", "-").replace("/", "-")
    saved = json.loads((folder / f"{stem}-{seed}-plan.json").read_text())
    plan, site = saved["plan"], json.loads((folder / f"{stem}-{seed}-site.json").read_text())
    wide, long = site["width"], site["length"]
    # As PoiCommands.corner does it for a sender who stands at x, 65, 0 and looks south.
    sx = row * APART
    ox, oz = sx - wide // 2, GAP + long // 2 - long // 2
    at = lambda x, y, z: (ox + x, FLOOR + y, oz + z)  # noqa: E731
    script.name = f"{poi.split(':')[1]}_{seed}"
    script.look((sx, FLOOR + 1, 0), (sx, FLOOR + 2.62, 50), 100)
    script.step(f"execute as @p at @s in {MEADOW} positioned {sx} {FLOOR + 1} 0 rotated 0 0 run slop_poi place {poi} {seed}", 120)
    script.step("execute as @p at @s run slop_poi confirm", 100)
    script.step("settle", 5)
    script.step("steady", 2)
    script.step("kill @e[type=item]", 2)
    # No grass before the lens.
    script.step("execute in {} run fill {} {} {} {} {} {} air replace #minecraft:replaceable".format(
        MEADOW, *at(-24, 1, -24), *at(wide + 24, 2, -3)), 2)
    way = plan["openings"][0]
    dx, dz = STEPS[way["facing"]]
    wx, wy, wz = middle(way["box"])
    door = lambda away, side, up: at(wx + dx * away - dz * side, wy + up, wz + dz * away + dx * side)  # noqa: E731
    script.shot("far", door(60, 18, 1.62 + 4), door(0, 0, 5), 80)
    script.shot("road", door(15, 24, 2.4), door(11, 0, 2.2), 60)
    script.shot("yard", door(20, 20, 13), door(-6, 0, 1), 30)
    script.shot("behind", door(-34, -16, 11), door(-8, 0, 1), 30)
    script.shot("approach", door(17, 7, 1.62), door(0, 0, 3.4), 60)
    script.shot("front", door(13, 0, 1.62), door(0, 0, 3.2))
    script.shot("threshold", door(2.5, 0, 1.62), door(-5, 0, 1.3))
    script.shot("corner", door(16, -15, 11), door(-4, 0, 2))
    script.step("time set 14500", 2)
    script.shot("night", door(15, 8, 1.62), door(0, 0, 3), 40)
    script.step("time set 2200", 2)
    names = {s["id"]: s.get("room", "") for s in plan["map"]["spots"]}
    for room in plan["rooms"]:
        box = room["box"]
        f, w, h, l = box["from"], box["width"], box["height"], box["length"]
        what = names[room["spot"]].split(":")[-1].split("/")[-1] + f"_{room['spot']}"
        # From two corners under the ceiling, and once at eye height from the door.
        y = f["y"] + h - 0.35
        low = f["y"] + 0.6
        script.shot(what + "_a", at(f["x"] + 0.4, y, f["z"] + 0.4), at(f["x"] + w, low, f["z"] + l))
        script.shot(what + "_b", at(f["x"] + w - 0.4, y, f["z"] + l - 0.4), at(f["x"], low, f["z"]))
        for d in plan["doors"] + plan["openings"]:
            if room["spot"] in (d.get("from"), d.get("to")) or d in plan["openings"] and room["spot"] == 0:
                mx, _, mz = middle(d["box"])
                cx, _, cz = middle(box)
                script.shot(what + "_door", at(min(max(mx, f["x"] + 0.3), f["x"] + w - 0.3), f["y"] + 1.62,
                                               min(max(mz, f["z"] + 0.3), f["z"] + l - 0.3)), at(cx, f["y"] + 1.0, cz))
                break
    open_all(script, plan, names, at)
    # Cut open floor by floor, from the front and above.
    script.step("gamerule commandModificationBlockLimit 9000000", 2)
    script.step("tick freeze", 2)
    for y in sorted({r["box"]["from"]["y"] for r in plan["rooms"]}, reverse=True):
        a, b = at(-1, y + 3, -1), at(wide, 30, long)
        script.step("execute in {} run fill {} {} {} {} {} {} air".format(MEADOW, *a, *b), 60)
        mx, mz = wide / 2, long / 2
        script.shot(f"cut_{y}", at(mx + dx * 9, y + 15, mz + dz * 9), at(mx + dx * 1.5, y, mz + dz * 1.5), 50)
    script.step("tick unfreeze", 2)


def scene(script, name, size, row):
    """A place without rooms, as its structure file lies: from the grass, near, from above and at night."""
    wide, high, long = size
    x, z = row * APART, 8
    script.name = name.split(":")[1]
    script.look((x, FLOOR + 1, 0), (x, FLOOR + 2, 50), 100)
    script.step(f"execute in {MEADOW} run place template {name} {x} {FLOOR} {z}", 40)
    script.step("execute in {} run fill {} {} {} {} {} {} air replace #minecraft:replaceable".format(
        MEADOW, x - 12, FLOOR + 1, z + long, x + wide + 12, FLOOR + 1, z + long + 22), 2)
    script.step("settle", 5)
    script.step("steady", 2)
    mx, mz = x + wide / 2, z + long / 2
    at = lambda dx, up, dz: (mx + dx, FLOOR + 1 + up, mz + dz)  # noqa: E731
    script.shot("approach", at(-13, 1.62, 19), at(0, 2, 0), 60)
    script.shot("near", at(4.5, 1.62, 8.5), at(-2, 0.8, 0))
    script.shot("end", at(-wide / 2 - 3, 1.62, 0.6), at(4, 0.9, 0))
    script.shot("above", at(5, 14, 12), at(0, 0, 0))
    script.step("time set 14500", 2)
    script.shot("night", at(-7, 1.62, 13), at(0, 1.6, 0), 40)
    script.shot("night_near", at(2.5, 1.62, 6.5), at(0, 0.8, 0))
    script.step("time set 2200", 2)


def natural(script, name, biome, spots):
    """A structure on the hills of a biome, built as the game builds it there. Where there is no room, the picture is empty."""
    script.name = name.split(":")[1]
    there = f"atlas_film:{biome}"
    for i, (x, z) in enumerate(spots):
        script.step(f"execute in {there} run tp @a {x} 140 {z} 0 60", 200)
        script.step(f"execute in {there} run place structure {name} {x} 64 {z}", 160)
        script.step("settle", 5)
        script.step("steady", 2)
        for side, (dx, dz) in {"s": (8, 38), "n": (-8, -38)}.items():
            script.step(f"execute in {there} positioned {x + dx} 0 {z + dz} positioned over motion_blocking run"
                        f" tp @a ~ ~8 ~ facing {x} ~-2 {z}", 60)
            script.step(f"shot atlas/{script.name}_{biome}_{i}_{side}", 6)


def main():
    family, folder, poi = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), sys.argv[3]
    # hills=forest,snowy_taiga puts it on the land of these biomes.
    biomes = [b for a in sys.argv[4:] if a.startswith("hills=") for b in a[6:].split(",")]
    pack(family, biomes)
    script = Script(poi)
    for row, seed in enumerate(a for a in sys.argv[4:] if a.isdigit()):
        film(script, poi, folder, int(seed), row)
    for arg in sys.argv[4:]:
        if arg.startswith("scene="):  # scene=<width>x<height>x<length>
            scene(script, poi, [int(n) for n in arg[6:].split("x")], 0)
    for biome in biomes:
        natural(script, poi, biome, [(200, 200), (600, 200)])
    script.step("hud on")
    print(";\n".join(script.lines))


if __name__ == "__main__":
    main()
