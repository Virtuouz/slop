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
FAMILIES = ROOT / "mods/poi/src/test/resources/families"
FALLS = {"gravel", "sand", "red_sand", "suspicious_sand", "suspicious_gravel"}
MOST = 7  # blocks of a piece in each direction


def _module(name, path):
    sys.dont_write_bytecode = True
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


pieces = _module("pieces", ROOT / "mods/poi/tools/pieces.py")
v, chair, bed = pieces.v, pieces.chair, pieces.bed


class KitError(Exception):
    """Something the source can't mean. The code is explained in the mod's README."""

    def __init__(self, code, message):
        super().__init__(f"{code}: {message}")


def between(low, high=None):
    return {"min": low, "max": low if high is None else high}


def of(block, *others):
    """The blocks of a style's role. One is best: a mix is scattered over the wall block by block."""
    return [{"id": f"minecraft:{b}", "weight": w} for b, w in [(block, 1) if isinstance(block, str) else block, *others]]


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
        return name if ":" in name else f"{self.space}:{name}"

    # Files.

    def raw(self, path, data):
        if path in self.files:
            raise KitError("K-202", f"{path} is written twice")
        if not isinstance(data, bytes):
            data = (json.dumps(data, indent=2, sort_keys=True) + "\n").encode()
        self.files[path] = data

    def file(self, folder, name, data):
        self.raw(f"data/{self.space}/{folder}/{name}.json", data)
        return self.id(name)

    def structure(self, name, drawing, most=MOST):
        layers = drawing[1]
        size = max(len(r) for l in layers for r in l), len(layers), max(len(l) for l in layers)
        if max(size) > most:
            raise KitError("K-203", f"{name} is {size[0]} by {size[1]} by {size[2]}, the most is {most}")
        self.raw(f"data/{self.space}/structure/{name}.nbt", pieces.structure(name, drawing))
        return self.id(name)

    # Places with rooms.

    def piece(self, name, at, *drawings, count=None, light=False):
        ids = [self.structure(f"furniture/{name}_{i}", d) for i, d in enumerate(drawings)]
        data = {"at": at, "structures": ids}
        if count:
            data["count"] = between(*count)
        if light:
            data["light"] = True
        return self.file("slop_poi/piece", name, data)

    def room(self, name, category, size, furniture, height=(4, 5), **more):
        sides = between(*size)
        return self.file("slop_poi/room", name, {
            "category": category, "size": {"width": sides, "length": sides, "height": between(*height)},
            "pieces": {"slop_poi:any": [self.id(f) for f in furniture]}, **more})

    def shape(self, name, **data):
        return self.file("slop_poi/shape", name, data)

    def style(self, name, blocks, **data):
        loose = [c["id"] for choices in blocks.values() for c in choices if c["id"].split(":")[1] in FALLS]
        if loose:
            raise KitError("K-208", f"{name}: {', '.join(loose)} falls into the cellar when the path crosses it")
        return self.file("slop_poi/style", name, {"blocks": blocks, **data})

    def purpose(self, name, **data):
        return self.file("slop_poi/purpose", name, data)

    def poi(self, name, **data):
        return self.file("slop_poi/poi", name, data)

    def ground(self, name, biomes):
        """The structure that puts the place on the land, without a set, so that only /place builds it for now."""
        self.file("worldgen/structure", name, {
            "type": "slop_poi:place", "site": "slop_poi:surface", "pois": [self.id(name)], "biomes": biomes,
            "step": "top_layer_modification", "terrain_adaptation": "beard_thin", "spawn_overrides": {}})

    # Places without rooms.

    def scene(self, name, drawing, biomes, spacing, separation, salt, size=1, title=None):
        """A drawing that stands on the land as it is: no rooms, no planner, vanilla's own way of placing."""
        if size < 1:
            raise KitError("K-205", "a jigsaw of size 0 builds nothing and says nothing")
        if "is_overworld" in biomes or not biomes.startswith("#") and ":" not in biomes:
            raise KitError("K-206", f"{biomes} holds rivers; name a tag of dry land")
        part = self.structure(name, drawing, most=48)
        self.file("worldgen/template_pool", name, {"fallback": "minecraft:empty", "elements": [{"weight": 1, "element": {
            "element_type": "minecraft:single_pool_element", "location": part, "processors": "minecraft:empty",
            "projection": "rigid"}}]})
        self.file("worldgen/structure", name, {
            "type": "minecraft:jigsaw", "biomes": biomes, "step": "surface_structures",
            "terrain_adaptation": "beard_thin", "spawn_overrides": {}, "start_pool": self.id(name), "size": size,
            "start_height": {"absolute": 0}, "project_start_to_heightmap": "WORLD_SURFACE_WG",
            "max_distance_from_center": 32, "use_expansion_hack": False})
        self.file("worldgen/structure_set", name, {
            "structures": [{"structure": self.id(name), "weight": 1}],
            "placement": {"type": "minecraft:random_spread", "spacing": spacing, "separation": separation, "salt": salt}})

    def biomes(self, name, *biomes):
        self.file("tags/worldgen/biome", name, {"values": [b if ":" in b else f"minecraft:{b}" for b in biomes]})
        return "#" + self.id(name)


def sha(data):
    return hashlib.sha256(data).hexdigest()
