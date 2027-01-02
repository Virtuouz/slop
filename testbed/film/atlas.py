#!/usr/bin/env python3
"""Pictures of a family's places in the game, from the plans that poiCheck writes: prints the steps for BossShots and
lays out the data pack. The places stand on a flat meadow of their own, so the plan says where every room is.

./gradlew :mods:poi:poiCheck -Pdata=<family>/pack -Ppictures=3 -Pout=testbed/build/atlas
python3 testbed/film/atlas.py <family>/pack testbed/build/atlas slop_places:ninth_tollhouse 0 2 > testbed/build/atlas.shots
./gradlew :testbed:runBossShots -Pshots=@$PWD/testbed/build/atlas.shots

For places without rooms: atlas.py scenes <id> ... On real land: atlas.py nature <id>:<biome> ... Several
families in one game: atlas.py houses <folder> <id>:<seed> ... For each seed: the way up to the door at a player's height, the threshold, each room from its door, a cut open view
from above and the front at night. 'hills=taiga:200:200'
puts the structure of that name on ordinary land of that biome; 'probe=taiga' finds where that works. In testbed/run/shots/screenshots/atlas.
"""
import gzip
import json
import pathlib
import shutil
import struct
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
PACK = ROOT / "testbed/run/shots/datapacks/atlas"
MEADOW = "atlas_film:meadow"
FLOOR = 64  # the meadow's grass
APART = 96
GAP = 8  # PoiCommands.GAP
STEPS = {"north": (0, -1), "south": (0, 1), "east": (1, 0), "west": (-1, 0)}


def pack(families, biomes):
    shutil.rmtree(PACK, ignore_errors=True)
    for one in families:
        shutil.copytree(one, PACK, dirs_exist_ok=True)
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
        # The camera is the eyes, which are 1.62 above the feet, and the game measures the angle from the feet.
        self.look((a[0], a[1] - 1.62, a[2]), (b[0], b[1] - 1.62, b[2]), wait)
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
    full = {(x, z) for _, _, (x, _, z), _, _ in markers(plan)}
    script.step("gamemode creative @a", 5)
    for kind, name, (x, y, z), facing, spot in markers(plan):
        what = names[spot].split(":")[-1].split("/")[-1]
        if kind != "LOOT" or what not in rooms or "vault" in name or done.get(what, 0) > 2:
            continue
        box = next(r["box"] for r in plan["rooms"] if r["spot"] == spot)
        floor, bx, bz = box["from"]["y"], box["from"]["x"], box["from"]["z"]
        # A barrel opens upwards, so its own side says nothing: from where nothing stands.
        free = [(a, b) for a, b in STEPS.values() if bx <= x + a < bx + box["width"] and bz <= z + b < bz + box["length"] and (x + a, z + b) not in full]
        dx, dz = STEPS[facing] if STEPS[facing] in free or not free else free[0]
        done[what] = done.get(what, 0) + 1
        script.look(at(x + 0.5 + dx, floor, z + 0.5 + dz), at(x + 0.5, y + 0.5 - 1.62, z + 0.5), 20)
        script.step("menu 0", 12)
        script.step(f"shot atlas/{script.name}_open_{what}_{done[what]}", 6)
        script.step("close", 4)
    script.step("gamemode spectator @a", 5)


def underground(poi):
    space, path = poi.split(":")
    return "underground" in json.loads((PACK / f"data/{space}/slop_poi/poi/{path}.json").read_text())["site"]["kind"]


def film(script, poi, folder, seed, row, only=""):
    stem = poi.replace(":", "-").replace("/", "-")
    saved = json.loads((folder / f"{stem}-{seed}-plan.json").read_text())
    plan, site = saved["plan"], json.loads((folder / f"{stem}-{seed}-site.json").read_text())
    wide, long = site["width"], site["length"]
    # As PoiCommands.corner does it for a sender who stands at x, 65, 0 and looks south.
    sx = row * APART
    ox, oz = sx - wide // 2, GAP + long // 2 - long // 2
    base = FLOOR
    if underground(poi):
        base -= 8 + max(r["box"]["from"]["y"] + r["box"]["height"] for r in plan["rooms"])
    at = lambda x, y, z: (ox + x, base + y, oz + z)  # noqa: E731
    script.name = f"{poi.split(':')[1]}_{seed}"
    script.look((sx, FLOOR + 1, 0), (sx, FLOOR + 2.62, 50), 100)
    script.step(f"execute as @p at @s in {MEADOW} positioned {sx} {base + 1} 0 rotated 0 0 run slop_poi place {poi} {seed}", 120)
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
    if only == "open":
        return open_all(script, plan, {s["id"]: s.get("room", "") for s in plan["map"]["spots"]}, at)
    if base < FLOOR:
        # Only what stands over the way down shows.
        hx, _, hz = door(3, 0, 0)
        for side, (sx2, sz2) in STEPS.items():
            script.shot(f"head_{side}", (hx + sx2 * 25 + sz2 * 9, FLOOR + 9, hz + sz2 * 25 + sx2 * 9), (hx, FLOOR + 5, hz), 60)
        script.shot("far", (hx + 42, FLOOR + 6, hz - 38), (hx, FLOOR + 7, hz), 60)
        only = only or "inside"
    if only != "inside":
        outside(script, door)
    if only == "outside":
        return
    inside(script, plan, site, at, (dx, dz))


def corners(room):
    """Of a room that is no plain box, the open columns nearest to two opposite corners, and how high they are."""
    w, l = room["box"]["width"], room["box"]["length"]
    free = [(i // l, int(c, 36), i % l) for i, c in enumerate(room["open"])]
    # With air on all sides, as a camera that touches a wall looks through it.
    high = {(x, z): c for x, c, z in free}
    roomy = [(x, min(7, *(high.get((x + i, z + j), 0) for i in (-1, 0, 1) for j in (-1, 0, 1))), z) for x, c, z in free]
    free = [c for c in roomy if c[1] >= 3] or [(x, min(c, 7), z) for x, c, z in free if c >= 3]
    return min(free, key=lambda c: c[0] + c[2] - c[1]), max(free, key=lambda c: c[0] + c[2] + c[1])


def outside(script, door):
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


def inside(script, plan, site, at, front):
    dx, dz = front
    wide, long = site["width"], site["length"]
    names = {s["id"]: s.get("room", "") for s in plan["map"]["spots"]}
    seen = {}
    for room in plan["rooms"]:
        # Of a large place two rooms of each kind are enough.
        kind = names[room["spot"]]
        seen[kind] = seen.get(kind, 0) + 1
        if len(plan["rooms"]) > 30 and seen[kind] > 2:
            continue
        box = room["box"]
        f, w, h, l = box["from"], box["width"], box["height"], box["length"]
        what = names[room["spot"]].split(":")[-1].split("/")[-1] + f"_{room['spot']}"
        # From two corners under the ceiling, and once at eye height from the door.
        y = f["y"] + h - (1.35 if f["y"] < 0 and h > 3 else 0.35)
        low = f["y"] + 0.6
        for end, (x, high, z) in zip("ab", corners(room) if room.get("open") else ()):
            script.shot(f"{what}_{end}", at(f["x"] + x + 0.5, f["y"] + high - 0.6, f["z"] + z + 0.5), at(f["x"] + w - x - 0.5, low, f["z"] + l - z - 0.5))
        if room.get("open") and h > 7:
            # Halls once more along their middle, where the aisles don't hide what stands in it.
            high = min(6, h - 2)
            if l >= w:
                script.shot(what + "_mid", at(f["x"] + w / 2, f["y"] + high, f["z"] + 1.5), at(f["x"] + w / 2, f["y"] + 2, f["z"] + l - 1))
            else:
                script.shot(what + "_mid", at(f["x"] + 1.5, f["y"] + high, f["z"] + l / 2), at(f["x"] + w - 1, f["y"] + 2, f["z"] + l / 2))
        if not room.get("open"):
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
        b = (b[0], max(b[1], FLOOR + 6), b[2])
        # No more than the game fills in one go, and not the land beside it.
        for x in range(a[0], b[0] + 1, 48):
            script.step("execute in {} run fill {} {} {} {} {} {} air".format(MEADOW, x, a[1], a[2], min(x + 47, b[0]), b[1], b[2]), 30)
        mx, mz = wide / 2, long / 2
        script.shot(f"cut_{y}", at(mx + dx * 9, y + 15, mz + dz * 9), at(mx + dx * 1.5, y, mz + dz * 1.5), 50)
    script.step("tick unfreeze", 2)


def scene(script, name, row):
    """A place without rooms, as its structure file lies: from afar, from the grass, near, from above and at night."""
    wide, high, long = size(name)
    x, z = row * APART, 8
    script.name = name.split(":")[1]
    script.look((x, FLOOR + 1, 0), (x, FLOOR + 2, 50), 100)
    script.step(f"execute in {MEADOW} run place template {name} {x} {FLOOR} {z}", 40)
    mx, mz = x + wide / 2, z + long / 2
    script.step("execute in {} run fill {:.0f} {} {:.0f} {:.0f} {} {:.0f} air replace #minecraft:replaceable".format(
        MEADOW, mx - 30, FLOOR + 1, mz + long / 2, mx + 30, FLOOR + 1, mz + long / 2 + 22), 2)
    script.step("settle", 5)
    script.step("steady", 2)
    at = lambda dx, up, dz: (mx + dx, FLOOR + 1 + up, mz + dz)  # noqa: E731
    r = max(wide, long) / 2
    script.shot("far", at(-26, 4, 54), at(0, high / 2, 0), 80)
    script.shot("approach", at(-r * 0.9, 1.62, r + 9), at(0, high * 0.4, 0), 60)
    script.shot("near", at(r * 0.35, 1.62, long / 2 - 0.5), at(-1, 1.4, 0))
    script.shot("end", at(-wide / 2 - 4, 1.62, 1.6), at(4, 1.2, 0))
    script.shot("above", at(r * 0.5, r + high * 0.7 + 3, r + 5), at(0, high * 0.25, 0))
    script.step("time set 14500", 2)
    script.shot("night", at(-r * 0.6, 1.62, r + 6), at(0, high * 0.35, 0), 40)
    script.step("time set 2200", 2)


def size(name):
    """From the structure file: the list called size."""
    space, path = name.split(":")
    data = gzip.decompress((PACK / f"data/{space}/structure/{path}.nbt").read_bytes())
    at = data.index(b"\x09\x00\x04size") + 7
    return struct.unpack(">3i", data[at + 5:at + 17])


def natural(script, name, biome, spots, probe):
    """A structure on the hills of a biome, built as the game builds it there. Where there is no room, the picture is empty."""
    script.name = name.split(":")[1]
    there = f"atlas_film:{biome}"
    for i, (x, z) in enumerate(spots):
        script.step(f"execute in {there} run tp @a {x} 140 {z} 0 60", 200)
        script.step(f"say {biome}:{x}:{z}")
        script.step(f"execute in {there} run place structure {name} {x} 64 {z}", 160)
        if probe:
            continue
        script.step("settle", 5)
        script.step("steady", 2)
        for side, (dx, dz) in {"s": (8, 38), "n": (-8, -38)}.items():
            script.step(f"execute in {there} positioned {x + dx} 0 {z + dz} positioned over motion_blocking run"
                        f" tp @a ~ ~8 ~ facing {x} ~-2 {z}", 60)
            script.step(f"shot atlas/{script.name}_{biome}_{i}_{side}", 6)


def scenes(names):
    """atlas.py scenes <id> ...: several places without rooms in one game."""
    pack([ROOT / f"mods/places/families/{n}/pack" for n in names], ())
    script = Script("scenes")
    for row, name in enumerate(names):
        scene(script, f"slop_places:{name}", row)
    script.step("hud on")
    print(";\n".join(script.lines))


def houses(folder, names):
    """atlas.py houses <folder> <id>:<seed> ...: several families in one game; poiCheck wrote each into <folder>/<id>."""
    pairs = [n.split(":") for n in names]
    pack([ROOT / f"mods/places/families/{n}/pack" for n, *_ in pairs], ())
    script = Script("houses")
    for row, (name, seed, *only) in enumerate(pairs):
        film(script, f"slop_places:{name}", pathlib.Path(folder) / name, int(seed), row, *only)
    script.step("hud on")
    print(";\n".join(script.lines))


def nature(names):
    """atlas.py nature <id>:<biome> ...: several structures as they stand on the land of a biome, at a few spots each."""
    pairs = [n.split(":") for n in names]
    pack([ROOT / f"mods/places/families/{n}/pack" for n in {p[0] for p in pairs}], {p[1] for p in pairs})
    script = Script("nature")
    for row, (name, biome) in enumerate(pairs):
        natural(script, f"slop_places:{name}", biome, [(200 + 400 * i, 200 + 300 * row) for i in range(4)], False)
    script.step("hud on")
    print(";\n".join(script.lines))


def main():
    if sys.argv[1] == "nature":
        return nature(sys.argv[2:])
    if sys.argv[1] == "houses":
        return houses(sys.argv[2], sys.argv[3:])
    if sys.argv[1] == "scenes":
        return scenes(sys.argv[2:])
    family, folder, poi = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), sys.argv[3]
    # probe=forest,snowy_taiga tries many spots and tells in the log which are good land; hills=forest:200:360 films one.
    hills = [b.split(":") for a in sys.argv[4:] if a.startswith(("hills=", "probe=")) for b in a[6:].split(",")]
    pack([family], {h[0] for h in hills})
    script = Script(poi)
    for row, seed in enumerate(a for a in sys.argv[4:] if a.isdigit()):
        film(script, poi, folder, int(seed), row)
    grid = [(x, z) for z in (200, 600) for x in range(200, 2200, 400)]
    for biome, *spot in hills:
        natural(script, poi, biome, [tuple(map(int, spot))] if spot else grid, not spot)
    if hills:
        script.step("slop_poi sites", 5)
    script.step("hud on")
    print(";\n".join(script.lines))


if __name__ == "__main__":
    main()
