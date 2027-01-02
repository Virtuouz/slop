"""Helpers for the source of a family of places: one call for each file of the data pack.

A family.py makes a Family, calls these and ends with nothing; build.py writes the pack. Furniture is drawn with v() and
the names of mods/poi/tools/pieces.py: layers from the floor up, rows from the back to the front, '.' for nothing.
"""

import hashlib
import importlib.util
import json
import sys
from pathlib import Path

VERSION = 1
ROOT = Path(__file__).resolve().parents[2]
FAMILIES = ROOT / "mods/places/families"
FALLS = {"gravel", "sand", "red_sand", "suspicious_sand", "suspicious_gravel"}
MOST = 11  # blocks of a piece in each direction
OUTSIDE = 32  # the same for a piece on the land


def _module(name, path):
    sys.dont_write_bytecode = True
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


pieces = _module("pieces", ROOT / "mods/poi/tools/pieces.py")
v, chair, bed = pieces.v, pieces.chair, pieces.bed


# Where families live, so that two with the same land share one tag. No rivers, shores or swamps in any of them.
OPEN = ["plains", "sunflower_plains", "meadow", "savanna", "snowy_plains"]
WOODS = ["forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dark_forest", "taiga", "snowy_taiga",
         "old_growth_pine_taiga", "old_growth_spruce_taiga"]
LANDS = {
    "open_land": OPEN,
    "woodland": WOODS,
    "dry_land": OPEN + WOODS,
    "cold_land": ["snowy_plains", "snowy_taiga", "taiga", "grove", "snowy_slopes", "old_growth_pine_taiga", "old_growth_spruce_taiga"],
    "high_land": ["meadow", "grove", "cherry_grove", "windswept_hills", "windswept_forest", "snowy_slopes"],
    "waste_land": ["desert", "badlands", "savanna", "savanna_plateau"],
    "dark_woods": ["dark_forest", "old_growth_pine_taiga", "old_growth_spruce_taiga"],
}


def filled(block, theme=None, chance=1.0, most=None, table=None):
    """For a piece's fill: this block has something in it, of a theme of Slop POI or of the room."""
    return {"block": f"minecraft:{block}", **({"theme": theme if ":" in theme else f"slop_poi:{theme}"} if theme else {}),
            **({"table": table} if table else {}), **({"chance": chance} if chance < 1 else {}), **({"most": most} if most else {})}


def trial(name):
    """For a piece's fill: the trial spawner in it runs this fight of the family."""
    return {"block": "minecraft:trial_spawner", "trial": name}


class KitError(Exception):
    """Something the source can't mean. The code is explained in the mod's README."""

    def __init__(self, code, message):
        super().__init__(f"{code}: {message}")


class Model:
    """A drawing made block by block instead of layer by layer, for what is large or round. x to the east, y up, z to
    the south, which is the front; positions may be negative."""

    def __init__(self):
        self.cells = {}

    def put(self, x, y, z, block):
        if block is None:
            self.cells.pop((x, y, z), None)
        else:
            self.cells[x, y, z] = block
        return self

    def box(self, x0, y0, z0, x1, y1, z1, block):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.put(x, y, z, block(x, y, z) if callable(block) else block)
        return self

    def add(self, other, x=0, y=0, z=0, over=True):
        """Another drawing moved into this one; with over=False only where nothing is yet."""
        for (a, b, c), block in other.cells.items():
            if over or (a + x, b + y, c + z) not in self.cells:
                self.cells[a + x, b + y, c + z] = block
        return self

    def turned(self):
        """A quarter clockwise, seen from above. Blocks that look somewhere are turned with it."""
        sides = ["north", "east", "south", "west"]
        m = Model()
        for (x, y, z), block in self.cells.items():
            for i, side in enumerate(sides):
                block = block.replace(f"facing={side}", f"facing=@{sides[(i + 1) % 4]}")
            block = block.replace("@", "").replace("axis=x", "axis=@").replace("axis=z", "axis=x").replace("axis=@", "axis=z")
            m.put(-z, y, x, block)
        return m

    def drawing(self):
        low = [min(c[i] for c in self.cells) for i in range(3)]
        high = [max(c[i] for c in self.cells) for i in range(3)]
        names = {b: chr(0x100 + i) for i, b in enumerate(sorted(set(self.cells.values())))}
        return ({c: b for b, c in names.items()},
                [["".join(names.get(self.cells.get((x, y, z)), ".") for x in range(low[0], high[0] + 1))
                  for z in range(low[2], high[2] + 1)] for y in range(low[1], high[1] + 1)])


def between(low, high=None):
    return {"min": low, "max": low if high is None else high}


def of(block, *others):
    """The blocks of a style's role. One is best: a mix is scattered over the wall block by block."""
    return [{"id": f"minecraft:{b}", "weight": w} for b, w in [(block, 1) if isinstance(block, str) else block, *others]]


def encode(data, sort=True):
    return (json.dumps(data, indent=2, sort_keys=sort) + "\n").encode()


class Family:
    def __init__(self, folder):
        self.folder = Path(folder)
        self.brief = json.loads((self.folder / "brief.json").read_text())
        if self.brief["schema"] != 1:
            raise KitError("K-201", f"the brief has schema {self.brief['schema']}, this kit knows 1")
        self.name = self.brief["id"]
        self.space = self.brief["namespace"]
        self.files = {}

    def id(self, name):
        """A piece, room, shape, style or purpose of this family: each family has a folder of its own in all of them."""
        return name if ":" in name else f"{self.space}:{self.name}/{name}"

    def top(self, name):
        """What the game or a player names: the place itself, its structure, a tag."""
        return f"{self.space}:{name}"

    # Files.

    def raw(self, path, data):
        if path in self.files:
            raise KitError("K-202", f"{path} is written twice")
        if not isinstance(data, bytes):
            data = encode(data)
        self.files[path] = data

    def file(self, folder, name, data):
        own = folder.startswith("slop_poi/") and folder != "slop_poi/poi"
        self.raw(f"data/{self.space}/{folder}/{self.name + '/' if own else ''}{name}.json", data)
        return self.id(name) if own else self.top(name)

    def structure(self, name, drawing, most=MOST):
        layers = drawing[1]
        size = max(len(r) for l in layers for r in l), len(layers), max(len(l) for l in layers)
        if max(size) > most:
            raise KitError("K-203", f"{name} is {size[0]} by {size[1]} by {size[2]}, the most is {most}")
        self.raw(f"data/{self.space}/structure/{name}.nbt", pieces.structure(name, drawing))
        return self.top(name)

    # Places with rooms.

    def piece(self, name, at, *drawings, count=None, light=False, fill=None, keep=False):
        drawings = [d.drawing() if isinstance(d, Model) else d for d in drawings]
        most = OUTSIDE if at == "outside" else MOST
        ids = [self.structure(f"furniture/{self.name}/{name}_{i}", d, most) for i, d in enumerate(drawings)]
        data = {"at": at, "structures": ids}
        if count:
            data["count"] = between(*count)
        if light:
            data["light"] = True
        if keep:
            data["keep"] = True
        if fill:
            data["fill"] = [{**one, "trial": self.id(one["trial"])} if "trial" in one else one for one in fill]
        return self.file("slop_poi/piece", name, data)

    def trial(self, name, mobs, rewards, total=6, at_once=2, **more):
        """What a trial spawner does: who comes, how many, and which loot tables it may pay with. Mobs and tables are ids, or pairs of an id and a weight."""
        listed = lambda ids, space: [{"id": space + i} if isinstance(i, str) else {"id": space + i[0], "weight": i[1]} for i in ids]  # noqa: E731
        return self.file("slop_poi/trial", name, {"mobs": listed(mobs, "minecraft:"), "rewards": listed(rewards, ""), "total": total, "at_once": at_once, **more})

    def key_loot(self, name="key"):
        """A loot table with the key of this place in it, for what a trial pays."""
        path = f"{self.name}/{name}"
        self.file("loot_table", path, {"type": "minecraft:chest", "pools": [{"rolls": 1, "entries": [{
            "type": "minecraft:item", "name": "minecraft:trial_key", "functions": [{"function": "slop_poi:key", "place": self.top(self.name)}]}]}]})
        return self.top(path)

    def thing(self, name, *drawings, fill=None, **where):
        """Something on the land around the house, for the things of a style's around."""
        if where.get("from") not in ("road", "over") and where["out"]["min"] < 2:
            raise KitError("K-209", f"{name}: nothing stands closer to a house than 2 blocks, set out to 2 or more")
        return {"piece": self.piece(name, "outside", *drawings, fill=fill), **where}

    def room(self, name, category, size, furniture, height=(4, 5), needs=(), **more):
        # Two numbers for both sides, or a pair for the width and one for the length.
        wide, long = size if isinstance(size[0], tuple) else (size, size)
        return self.file("slop_poi/room", name, {
            "category": category, "size": {"width": between(*wide), "length": between(*long), "height": between(*height)},
            "pieces": {"slop_poi:any": [self.id(f) for f in furniture]},
            **({"needs": [self.id(n) for n in needs]} if needs else {}), **more})

    def shape(self, name, **data):
        return self.file("slop_poi/shape", name, data)

    def style(self, name, blocks, **data):
        loose = [c["id"] for choices in blocks.values() for c in choices if c["id"].split(":")[1] in FALLS]
        if loose:
            raise KitError("K-208", f"{name}: {', '.join(loose)} falls into the cellar when the path crosses it")
        return self.file("slop_poi/style", name, {"blocks": blocks, **data})

    def purpose(self, name, **data):
        return self.file("slop_poi/purpose", name, data)

    def poi(self, name, snug=True, **data):
        data["snug"] = snug
        return self.file("slop_poi/poi", name, data)

    def history(self, name, mobs, loot, light=1.0, kind="occupied", damage=0.0):
        """Who lives there now. Mobs and loot by id; a room's own come first."""
        return self.file("slop_poi/history", name, {
            "kind": kind, "light": light, **({"damage": damage} if damage else {}),
            "mobs": [m if isinstance(m, dict) else {"id": f"minecraft:{m}"} for m in mobs], "loot": [{"id": t} for t in loot]})

    def house(self, style, rooms, optional=(), rare=(), histories=("slop_poi:occupied",), snug=True, *, land, wide, long=None, high, route, branches=(0, 1), count=None,
              loops=(0, 0), up=(0, 0), down=(0, 0), locks=None, secrets=None, loop_kinds=None, hubs=None, rules=(), key=None, max_mobs=None, depth=None, storey=None, galleries=False, way_out=False, shape=None, max_open=0.25, max_fluid=0, **site):
        """The shape, the purpose and the place of a house in one: which rooms it has, how they hang together, where it stands.
        Optional rooms are names, or pairs of a name and its weight. With `depth` it lies so far below the land, with a stair down to it. `shape` is for what else the map's shape can say."""
        name = self.name
        group = lambda names: [{"id": self.id(n)} if isinstance(n, str) else {"id": self.id(n[0]), "weight": n[1]} for n in names]  # noqa: E731
        shape = {"branch_from": "hubs" if hubs else "route", "branch_length": between(1, 2 if hubs else 1),
                 "loop_kinds": {"open": 1, "shortcut": 0, "secret": 0, **(loop_kinds or {})}, **(shape or {})}
        for field, value in (("locks", locks), ("secrets", secrets), ("hubs", hubs)):
            if value:
                shape[field] = between(*value)
        self.shape("plan", **shape)
        count = count or (len(rooms), len(rooms) + min(2, len(optional) + len(rare)))
        self.purpose(name, shape=self.id("plan"), room_count=between(*count), route_length=between(*route), branches=between(*branches), loops=between(*loops),
                     rooms={"required": group(rooms), **({"optional": group(optional)} if optional else {}), **({"rare": group(rare)} if rare else {})},
                     rules=list(rules))
        self.poi(name, snug=snug, purpose=self.id(name), styles=[{"id": self.id(style)}],
                 histories=[{"id": h} if isinstance(h, str) else {"id": h[0], "weight": h[1]} for h in histories],
                 site={"kind": "slop_poi:surface"} if not depth else {"kind": "slop_poi:underground", "settings": {"min_depth": depth[0], "max_depth": depth[1], "max_open": max_open, **({"max_fluid": max_fluid} if max_fluid else {}), **({"below": storey * down[1]} if storey and down[1] else {}), "shaft": True}},
                 size={"width": between(*wide), "length": between(*(long or wide)), "height": between(*high)},
                 floors={"up": between(*up), "down": between(*down)}, **({"key": key} if key else {}), **({"max_mobs": max_mobs} if max_mobs else {}), **({"storey": storey} if storey else {}), **({"galleries": True} if galleries else {}), **({"way_out": True} if way_out else {}))
        self.ground(name, self.land(land), **site)

    def wing(self, name, rooms, optional=(), *, route, branches=(0, 0), count=None, loops=(0, 0), locks=None, secrets=None, hubs=None, doors=None, rules=()):
        """The purpose of one part of a landmark: its rooms and how they hang together. Rooms are names, or pairs of a name and how many."""
        listed = [(r, 1) if isinstance(r, str) else r for r in rooms]
        shape = {"branch_from": "hubs" if hubs else "route", "branch_length": between(1, 2 if hubs else 1), "loop_kinds": {"open": 1, "shortcut": 0, "secret": 0}}
        for field, value in (("locks", locks), ("secrets", secrets), ("hubs", hubs)):
            if value:
                shape[field] = between(*value)
        if doors:
            shape["doors"] = doors
        self.shape(name, **shape)
        least = sum(n for _, n in listed)
        count = count or (least, least + min(2, len(optional)))
        return self.purpose(name, shape=self.id(name), room_count=between(*count), route_length=between(*route), branches=between(*branches), loops=between(*loops),
                            rooms={"required": [{"id": self.id(r), "count": n} for r, n in listed],
                                   **({"optional": [{"id": self.id(r)} if isinstance(r, str) else {"id": self.id(r[0]), "weight": r[1]} for r in optional]} if optional else {})},
                            rules=list(rules))

    def landmark(self, style, parts, *, yard, wall, entrance, goal, land, wide, long=None, high, histories=("slop_poi:occupied",), joins=(), rules=(), storey=6,
                 key=None, max_mobs=60, most_moved=150000, max_slope=6):
        """A large place of several buildings. `parts` by name: purpose, size, floors, place, as in a parts file."""
        name = self.name
        # Not sorted: a part comes after those it stands by.
        self.files[f"data/{self.space}/slop_poi/parts/{self.name}/{name}.json"] = encode(
            {"storey": storey, "yard": yard, **({"wall": wall} if wall else {}), "parts": parts, **({"joins": list(joins)} if joins else {}),
             **({"rules": list(rules)} if rules else {}), "land": {"most_moved": most_moved}, "entrance": entrance, "goal": goal}, sort=False)
        self.poi(name, purpose=parts[goal]["purpose"], parts=self.id(name), styles=[{"id": self.id(style)}], histories=[{"id": h} for h in histories],
                 site={"kind": "slop_poi:surface"}, size={"width": between(*wide), "length": between(*(long or wide)), "height": between(*high)}, max_mobs=max_mobs,
                 **({"key": key} if key else {}))
        self.ground(name, self.land(land), apron=0, max_slope=max_slope)
        file = f"data/{self.space}/worldgen/structure/{name}.json"
        self.files[file] = encode({**json.loads(self.files[file]), "terrain_adaptation": "none"})

    def ground(self, name, biomes, apron=4, max_slope=6):
        """Says where the place stands. Slop POI draws it among all ordinary places; the structure is for one of its own,
        so that /place and /locate know it by name."""
        poi = json.loads(self.files[f"data/{self.space}/slop_poi/poi/{name}.json"])
        below = poi.get("site", {}).get("kind") == "slop_poi:underground"
        poi["site"] = {"kind": "slop_poi:surface", "biomes": [biomes], "settings": {"apron": apron, "max_slope": max_slope},
                       **poi.get("site", {})}
        self.files[f"data/{self.space}/slop_poi/poi/{name}.json"] = encode(poi)
        self.file("worldgen/structure", name, {
            "type": "slop_poi:place", "site": "slop_poi:underground" if below else "slop_poi:surface", "pois": [self.top(name)], "biomes": biomes,
            # After springs and ores, which would else break into rooms, and before trees.
            "step": "vegetal_decoration" if below else "top_layer_modification", "terrain_adaptation": "bury" if below else "beard_thin", "spawn_overrides": {}})

    # Places without rooms.

    def scene(self, name, drawing, biomes, size=1, max_slope=3, apron=4):
        """A drawing that stands on the land as it is: no rooms, no planner. Only on level, dry land. How often scenes
        come is one setting for all of them; the brief's weight says how often this one among them."""
        if size < 1:
            raise KitError("K-205", "a jigsaw of size 0 builds nothing and says nothing")
        if "is_overworld" in biomes or not biomes.startswith("#") and ":" not in biomes:
            raise KitError("K-206", f"{biomes} holds rivers; name a tag of dry land")
        part = self.structure(name, drawing, most=48)
        self.file("worldgen/template_pool", name, {"fallback": "minecraft:empty", "elements": [{"weight": 1, "element": {
            "element_type": "minecraft:single_pool_element", "location": part, "processors": "minecraft:empty",
            "projection": "rigid"}}]})
        self.file("worldgen/structure", name, {
            "type": "slop_poi:scene", "biomes": biomes, "step": "surface_structures",
            "terrain_adaptation": "beard_thin", "spawn_overrides": {}, "start_pool": self.top(name), "size": size,
            "max_slope": max_slope, "max_water": 0, "apron": apron})

    def land(self, name):
        """One of LANDS, as a tag."""
        return self.biomes(name, *LANDS[name])

    def biomes(self, name, *biomes):
        self.file("tags/worldgen/biome", name, {"values": [b if ":" in b else f"minecraft:{b}" for b in biomes]})
        return "#" + self.top(name)


def sha(data):
    return hashlib.sha256(data).hexdigest()
