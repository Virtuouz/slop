#!/usr/bin/env python3
"""Writes the plain test castle and a village, in a data pack that no world gets by itself."""
import json, pathlib, shutil

here = pathlib.Path(__file__).parent
root = here / "data/test_castle/slop_poi"
shutil.rmtree(here / "data", ignore_errors=True)


def r(lo, hi=None):
    return {"min": lo, "max": lo if hi is None else hi}


def write(folder, name, data):
    path = root / folder / f"{name}.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + "\n")


def id(name):
    return name if ":" in name else f"test_castle:{name}"


MOD = pathlib.Path(__file__).parents[4] / "src/main/resources/data/slop_poi/slop_poi/room"


def room(name, category, w, l, h=(5, 5), like=None, **more):
    data = {"category": category, "size": {"width": r(*w), "length": r(*l), "height": r(*h)}}
    if like:
        # Furniture and loot of a room that the mod ships, in a larger one.
        shipped = json.loads((MOD / f"{like}.json").read_text())
        data.update({k: shipped[k] for k in ("pieces", "inside") if k in shipped})
    data.update(more)
    write("room", name, data)


def purpose(name, rooms, optional, count, route, branches=(0, 0), loops=(0, 0), shape="slop_poi:line", rules=()):
    write("purpose", name, {
        "rooms": {
            "required": [{"id": id(n), "count": c} for n, c in rooms.items()],
            "optional": [{"id": id(n), "weight": w} for n, w in optional.items()],
        },
        "shape": shape, "room_count": r(*count), "route_length": r(*route),
        "branches": r(*branches), "loops": r(*loops), "rules": list(rules),
    })


# What lies under the open sky.
room("courtyard", "passage", (3, 200), (3, 200), max_doors=16)
room("wall_walk", "defense", (3, 200), (3, 200))
room("tower_top", "defense", (3, 200), (3, 200))

# Gate and towers.
room("gate_hall", "entrance", (7, 11), (9, 13), like="gate", max_doors=5)
room("gate_loft", "defense", (7, 11), (9, 13), like="guard_room", max_doors=5)
purpose("gatehouse", {"gate_hall": 1, "gate_loft": 1}, {}, (2, 2), (2, 2))
room("tower_foot", "passage", (7, 11), (7, 11), like="storeroom")
room("tower_room", "defense", (7, 11), (7, 11), like="guard_room")
purpose("tower", {"tower_foot": 1, "tower_room": 2}, {}, (3, 3), (3, 3), rules=[
    {"rooms": [id("tower_foot")], "requires": [{"rooms_from_entrance": r(0)}]}])

# The middle: a nave over two storeys, and the throne room over it.
room("vestibule", "passage", (25, 35), (9, 11), (10, 11), like="antechamber", max_doors=5)
room("nave", "passage", (29, 35), (39, 45), (10, 11), like="great_hall", max_doors=8)
room("choir", "sacred", (25, 35), (13, 17), (10, 11), like="shrine")
purpose("nave", {"vestibule": 1, "nave": 1, "choir": 1}, {}, (3, 3), (3, 3), rules=[
    {"rooms": [id("vestibule")], "requires": [{"rooms_from_entrance": r(0)}]},
    {"rooms": [id("choir")], "requires": [{"end_of_main_route": True}]}])
room("trophy_hall", "passage", (25, 35), (21, 31), like="great_hall", max_doors=5)
room("antechamber", "passage", (11, 35), (9, 21), like="antechamber", max_doors=4)
room("throne_room", "ceremonial", (29, 35), (31, 45), (10, 11), like="throne_room")
room("treasury", "treasure", (5, 19), (5, 17), like="treasury")
purpose("crown", {"trophy_hall": 1, "antechamber": 1, "throne_room": 1, "treasury": 1}, {}, (4, 4), (3, 3), (1, 1),
        rules=[
            {"rooms": [id("throne_room")], "requires": [{"end_of_main_route": True}, {"top_floor": True}]},
            {"rooms": [id("trophy_hall")], "requires": [{"rooms_from_entrance": r(0)}]}])

# The ranges on both sides.
W, L = (9, 23), (9, 23)
room("stair_hall", "passage", W, L, like="antechamber", max_doors=6)
room("landing", "passage", W, L, like="great_hall", max_doors=6)
for name, category, like in [
        ("kitchen", "service", "kitchen"), ("mess", "living", "mess_hall"), ("forge", "service", "armory"),
        ("stores", "storage", "storeroom"), ("barracks", "living", "barracks"), ("armory", "defense", "armory"),
        ("apothecary", "service", "pantry"), ("library", "living", "bedroom"), ("shrine", "sacred", "shrine"),
        ("quarters", "living", "bedroom"), ("chapel", "sacred", "shrine"), ("gold_vault", "treasure", "treasury")]:
    room(name, category, W, L, like=like, count={"max": 3})
CROSS = [{"rooms": [id("stair_hall")], "requires": [{"rooms_from_entrance": r(0)}]}]
purpose("west_range", {"stair_hall": 1, "landing": 3, "kitchen": 1, "mess": 1, "stores": 1, "barracks": 1},
        {"barracks": 2, "armory": 2, "quarters": 3, "stores": 1, "library": 2, "shrine": 1},
        (14, 19), (5, 7), (6, 10), (0, 2), "test_castle:range", CROSS)
purpose("east_range", {"stair_hall": 1, "landing": 3, "forge": 1, "chapel": 1, "apothecary": 1, "gold_vault": 1},
        {"armory": 2, "quarters": 3, "library": 2, "shrine": 1, "stores": 1},
        (14, 19), (5, 7), (6, 10), (0, 2), "test_castle:range", CROSS)
write("shape", "range", {"branch_length": r(1, 2), "branch_from": "route", "doors": 5, "max_depth": 9,
                         "loop_kinds": {"open": 3, "shortcut": 1, "secret": 1}})

# Below.
C = ((9, 25), (9, 21))
room("cellar_stairs", "passage", *C, like="antechamber", max_doors=5)
room("kegs", "storage", *C, like="storeroom", max_doors=4)
room("cellar_guard", "defense", *C, like="guard_room", max_doors=5)
room("cells", "prison", *C, like="prison", max_doors=4)
room("forgotten_cells", "prison", *C, like="prison")
room("hidden_vault", "secret", (5, 15), (5, 15), like="hidden_vault")
purpose("dungeon", {"cellar_stairs": 1, "kegs": 2, "cellar_guard": 1, "cells": 2},
        {"kegs": 2, "forgotten_cells": 3, "hidden_vault": 5},
        (8, 11), (4, 5), (2, 4), (0, 1), "test_castle:cellar", [
            {"rooms": [id("cellar_stairs")], "requires": [{"rooms_from_entrance": r(0)}]},
            {"rooms": [id("cells"), id("forgotten_cells")], "requires": [{"lowest_floor": True}]}])
write("shape", "cellar", {"branch_length": r(1, 2), "branch_from": "route", "doors": 4, "max_depth": 8,
                          "secrets": r(1), "loop_kinds": {"open": 1, "shortcut": 0, "secret": 1}})


def part(purpose, w, l, up=0, down=0, **more):
    return {"purpose": id(purpose), "size": {"width": r(*w), "length": r(*l)},
            "floors": {"up": r(up), "down": r(down)}, **more}


CASTLE = {
    "storey": 6,
    "yard": {"room": id("courtyard"), "margin": 4},
    "wall": {"walk": id("wall_walk"), "storey": 1, "thick": 5},
    "parts": {
        "gate": part("gatehouse", (13, 13), (15, 15), 1, place={"at": "wall", "side": "front"}, look="gate"),
        "tower": part("tower", (13, 13), (13, 13), 2, place={"at": "corners"}, top=id("tower_top"), look="tower"),
        "nave": part("nave", (33, 37), (71, 75), 1, place={"at": "yard", "across": 0.5, "deep": 1.0}),
        "west_range": part("west_range", (23, 25), (63, 71), 3,
                           place={"at": "beside", "of": "nave", "side": "left", "deep": 0.6}, look="range"),
        "east_range": part("east_range", (23, 25), (63, 71), 3, like="west_range",
                           place={"at": "beside", "of": "nave", "side": "right", "deep": 0.6}, look="range"),
        "crown": part("crown", (33, 37), (59, 63), 2, like="nave",
                      place={"at": "above", "of": "nave", "from": "east_range"}),
        "cellar": part("dungeon", (31, 33), (49, 55), 0, 1, place={"at": "below", "of": "nave"}),
    },
    "joins": [{"from": "west_range", "to": "nave"}, {"from": "west_range", "to": "crown", "mark": "secret"}],
    "rules": [{"rooms": [id("throne_room")], "requires": [{"top_floor": True}, {"after": [id("courtyard")]}]},
              {"rooms": [id("cells")], "requires": [{"lowest_floor": True}]}],
    "entrance": "gate", "goal": "crown",
}
write("parts", "castle", CASTLE)
# In solid rock everything has to be cut out.
write("parts", "castle_in_the_rock", {**CASTLE, "land": {"most_moved": 900000}})


# Something quite different of the same parts: houses on a slope behind a palisade.
room("village_green", "passage", (3, 200), (3, 200), max_doors=16)
room("gateway", "entrance", (5, 9), (5, 9), max_doors=4)
room("hall", "ceremonial", (9, 13), (13, 19), like="throne_room")
room("porch", "passage", (5, 13), (5, 7), like="antechamber")
room("hearth", "living", (7, 11), (7, 11), like="mess_hall")
room("loft", "living", (7, 11), (7, 11), like="bedroom")
room("lookout", "defense", (5, 9), (5, 9), like="guard_room")
purpose("gateway", {"gateway": 1, "lookout": 1}, {}, (2, 2), (2, 2))
purpose("longhouse", {"porch": 1, "hall": 1}, {}, (2, 2), (2, 2),
        rules=[{"rooms": [id("hall")], "requires": [{"end_of_main_route": True}]}])
purpose("house", {"hearth": 1, "loft": 1}, {}, (2, 2), (2, 2))
write("parts", "village", {
    "storey": 6,
    "yard": {"room": id("village_green"), "ground": "slope", "margin": 3},
    "wall": {"storey": 1, "thick": 1},
    "parts": {
        "gate": part("gateway", (9, 9), (9, 9), 1, place={"at": "wall", "side": "front"}, look="gate"),
        "longhouse": part("longhouse", (15, 15), (25, 27), place={"at": "yard", "across": 0.5, "deep": 0.9}),
        "house": {**part("house", (11, 13), (11, 13), place={"at": "scatter"}, count=r(4, 7)),
                  "floors": {"up": r(1), "down": r(0)}},
    },
    "entrance": "gate", "goal": "longhouse",
})


def poi(name, kind, wide=113, long=121, height=(44, 60), parts="castle", **more):
    write("poi", name, {
        "purpose": id("crown"), "styles": [{"id": id("plain")}], "histories": [{"id": id("quiet")}],
        "site": {"kind": kind, **more}, "parts": id(parts), "max_mobs": 60,
        "size": {"width": r(wide), "length": r(long), "height": r(*height)},
    })


poi("castle", "slop_poi:below_ceiling")
poi("castle_on_a_hill", "slop_poi:surface")
poi("castle_in_the_void", "slop_poi:floating_island")
poi("castle_in_the_rock", "slop_poi:underground", parts="castle_in_the_rock", settings={"shaft": True})
poi("village", "slop_poi:surface", 81, 81, (20, 40), "village")


def structure(name, kind, biomes, salt):
    write("../worldgen/structure", name, {
        "type": "slop_poi:place", "site": kind, "pois": [id(name)], "biomes": biomes,
        "step": "top_layer_modification", "spawn_overrides": {}})
    # As far apart as the game allows, so that they are out of the way of everything else.
    write("../worldgen/structure_set", name, {
        "placement": {"type": "minecraft:random_spread", "spacing": 4096, "separation": 4000, "salt": salt},
        "structures": [{"structure": id(name), "weight": 1}]})


# Who is anywhere inside, yard and walls too, counts as one group for loot and mobs.
write("../../slop_core/tags/worldgen/structure", "shared_place", {
    "values": [id("castle"), id("castle_in_the_void")]})
structure("castle", "slop_poi:below_ceiling", "#minecraft:is_nether", 486001)
structure("castle_in_the_void", "slop_poi:floating_island", "#minecraft:is_end", 486002)
write("history", "quiet", {"light": 0.8})


def b(*names):
    return [{"id": f"minecraft:{n}", "weight": w} for n, w in names]


write("style", "plain", {"blocks": {
    "wall": b(("nether_bricks", 8), ("cracked_nether_bricks", 1)), "base": b(("polished_blackstone_bricks", 1)),
    "trim": b(("polished_blackstone_bricks", 1)), "floor": b(("polished_blackstone", 1)),
    "roof": b(("red_nether_bricks", 1)), "rampart": b(("nether_bricks", 1)),
    "yard": b(("blackstone", 3), ("gravel", 1), ("basalt", 1))},
    "roof_shapes": [{"id": "slop_poi:parapet"}], "window_shapes": [{"id": "slop_poi:slit"}]})
(here / "pack.mcmeta").write_text(json.dumps({"pack": {"pack_format": 48, "description": "The plain test castle"}}) + "\n")
