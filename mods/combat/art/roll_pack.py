"""Compile the kit's sidecars or embedded roll records into a trial v2 pack."""
import hashlib
import json
import math
from pathlib import Path
import shutil
import subprocess
import sys

ART = Path(__file__).parent
TEST = ART.parent / "src/gametest/resources/data/slop_combat_test/slop_combat"
BASE = ART.parent / "src/main/resources/data/slop_combat/slop_combat"
KINDS = ("dagger", "daggers", "sword")


def read(path):
    return json.loads(path.read_text())


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, separators=(",", ":"), allow_nan=False))


def metadata(file):
    side = file.with_suffix(".json")
    embedded = read(file).get("extras", {}).get("slop_roll")
    roll = read(side) if side.exists() else embedded
    if not roll or roll["version"] != 1 or embedded and embedded != roll:
        raise ValueError(f"{file}: missing, unknown or conflicting slop_roll")
    ticks = roll["ticks"]
    for name, size in (("turn", 5), ("step", 4), ("height", 2)):
        rows = roll[name]
        if (rows[0][0] != 0 or rows[-1][0] != ticks
                or any(len(row) != size or not all(map(math.isfinite, row)) for row in rows)
                or any(a[0] >= b[0] for a, b in zip(rows, rows[1:]))):
            raise ValueError(f"{file}: invalid {name}")
    if math.dist(roll["travel"], roll["step"][-1][1:]) > .005:
        raise ValueError(f"{file}: inconsistent travel")
    for plant in roll["plants"] + roll.get("brushes", []):
        if not 0 <= plant["from"] <= plant["to"] <= ticks:
            raise ValueError(f"{file}: invalid plant")
    return roll


def draw(work):
    for folder in ("drawings", "compiled"):
        if (work / folder).exists():
            shutil.rmtree(work / folder)
    from trial.evade import bake_evades
    bake_evades(work / "drawings/slop_combat/roll", write)
    for kind in KINDS:
        subprocess.run([sys.executable, "-B", ART / "roll.py", "bake",
                        ART / "rolls" / (kind + ".py")], check=True)
        for way in (("left", "right") if kind == "daggers" else ("forward", "back", "left", "right")):
            file = Path("build/roll") / kind / f"{kind}_{way}.gltf"
            roll = metadata(file)
            if roll["clip"] != f"slop_combat:roll/{file.stem}" or roll["way"] != way:
                raise ValueError(file)
            target = work / "drawings/slop_combat/roll" / file.name
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(file, target)
            write(target.with_suffix(".json"), roll)


if __name__ == "__main__" and sys.argv[1] == "draw":
    draw(Path(sys.argv[2]))


def bind(work, kind):
    pack = work / "pack"
    data = pack / "data/slop_combat/slop_combat"
    name = "trial_" + kind
    graph_id = "slop_combat:" + name
    pair = kind == "daggers"
    item = {"items": "minecraft:iron_sword" if kind == "sword" else "slop_weapons:dagger"}
    if kind == "evade":
        item = {"items": "minecraft:diamond_sword"}
    if pair:
        dual = read(TEST / "dual/keys.json")
        dual.update(main=item, off=item, moves={"light": graph_id})
        dual.pop("heavy")
        write(data / "dual" / (name + ".json"), dual)
    else:
        style = read(TEST / "moveset/wheel.json")
        style["moves"]["light"] = graph_id
        write(data / "moveset" / (name + ".json"), style)
        write(data / "weapon" / (name + ".json"), dict(item, priority=100, moveset=graph_id))

    # The trial borrows an existing strike until the matching exit clips land.
    profile = read(TEST / "profile/wheel.json")
    graph = read(TEST / "graph/wheel.json")
    rules = profile["rules"]
    binding = rules["binding"]
    manifest = read(TEST / "manifest/approach.json")
    exit_nodes = {"after roll": ("ground", "middle")}
    if pair:
        old = "roll/dagger/slop_combat/dagger.json"
        graph = read(BASE / "graph" / old)
        rules = read(BASE / "profile" / old)["rules"]
        profile["rules"] = rules
        binding = rules["binding"]
        manifest = read(BASE / "manifest/dagger_placeholder.json")
        exit_nodes = {"after roll": ("tuck", "start"), "rising": ("reversal", "start")}

    def target(node, entry="start"):
        return dict(graph=graph_id, node=node, entry=entry)

    keep = [node for node, _ in exit_nodes.values()]
    graph["nodes"] = {key: graph["nodes"][key] for key in keep}
    rules["nodes"] = {key: rules["nodes"][key] for key in keep}
    rules.update(air_limit=1, openers=[dict(target=target(*exit_nodes["after roll"]))])
    binding.update(manifest=graph_id, required=[graph_id], responses={},
                   milestones=[n["milestone"] for n in rules["nodes"].values()])
    if pair:
        binding["responses"]["perfect_dodge"] = target("reversal")
    if kind not in ("sword", "evade"):
        blade = read(BASE / "calibration/dagger_placeholder.json")
        graph["edges"]["edge"] = blade["sections"]["edge"]
        binding["main"] = "slop_combat:dagger_placeholder"
        borrowed = next(iter(manifest["support"].values()))
        borrowed["sockets"]["main"] = binding["main"]
        if pair:
            # Each section names a single track. Both knives have the same dimensions.
            blade["sections"]["other_edge"] = blade["sections"]["edge"]
            blade["sections"]["other_blade"] = blade["sections"]["blade"]
            write(data / "calibration" / (name + ".json"), blade)
            binding["off"] = borrowed["sockets"]["off"] = graph_id
    for file in sorted((work / "drawings/slop_combat/roll").glob(kind + "_*.json")):
        r = read(file)
        way, clip, ticks = r["way"], r["clip"], r["ticks"]
        key = Path("roll") / file.name
        path = read(data / "path" / key)
        path["tracks"]["stand"] = [[t, 0, 0, 0, 0, 0, 0, 1] for t in (0, ticks)]
        write(data / "path" / key, path)
        sockets = {side: binding[side] for side in ("main", "off") if side in binding}
        art = dict(version=2, sockets={s: dict(track=s) for s in sockets},
                   strike={}, solid={}, entries=dict(start=0))
        binary = pack / "assets/slop_combat/slop_combat/clip" / key.with_suffix(".clip")
        manifest["support"][clip] = dict(clip=clip, ticks=ticks, sockets=sockets,
            sha256=hashlib.sha256(binary.read_bytes()).hexdigest(), bridges=["start"])
        responses = binding["responses"]
        responses["roll_" + way] = target(way)
        if r["may_begin_in_air"]:
            responses["air_roll_" + way] = target(way)
        blows, strokes = [], {}
        for stroke in r["strokes"]:
            hand, cut = stroke["hand"], way + "_" + stroke["name"]
            share = 1 / len(r["strokes"])
            prefix = "other_" if hand == "off" else ""
            surface, solid = prefix + "edge", prefix + "blade"
            art["strike"][surface] = art["solid"][solid] = dict(track=hand)
            blows.append(dict(id=cut, at=stroke["at"], track=hand, edge="edge",
                              radius=.05, damage=.7 * share))
            strokes[cut] = dict(hand=hand, surface=surface, solid=solid,
                                share=dict.fromkeys(rules["nodes"][keep[0]]["budget"], share))
        if kind == "evade":
            asset = pack / "assets/slop_combat/slop_combat/support" / key
            asset.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(data / "support" / key, asset)
        else:
            write(data / "support" / key, dict(art=art))
        graph["nodes"][way] = dict(ticks=ticks, clip=clip, step=r["step"], blows=blows)
        dodge = dict(ticks=ticks, protect_from=r["protect"][0], protect_through=r["protect"][1],
                     cost=r["cost"], recovery=r.get("recovery", 0), cooldown=r["rest"],
                     drawn=True, air=r["air"], optional=[way + "_" + s["name"] for s in r["strokes"] if s["optional"]])
        exits = [dict(on="light", open=0, yield_at=r["leave"], late=0,
                      when=[] if context == "after roll" else [context],
                      target=target(*exit_nodes[context]))
                 for context in sorted(r["exits"], key=lambda c: c == "after roll")]
        motion = dict(support=clip, carry=0, trim=0, air_turn=0, brake=0, sneak_scale=1)
        budget = dict.fromkeys(rules["nodes"][keep[0]]["budget"], 0)
        if blows:
            budget.update(damage=.7, wear=1)
        rules["nodes"][way] = dict(motion=motion, exits=exits, roll=[], budget=budget,
                                   blows=strokes, dodge=dodge)
    graph["ways"] = [dict(to=n) for n in graph["nodes"]]
    for folder, obj in (("graph", graph), ("profile", profile), ("manifest", manifest)):
        write(data / folder / (name + ".json"), obj)


if __name__ == "__main__" and sys.argv[1] == "bind":
    shutil.copytree(Path(sys.argv[2]) / "compiled", Path(sys.argv[2]) / "pack", dirs_exist_ok=True)
    for family in (*KINDS, "evade"):
        bind(Path(sys.argv[2]), family)
