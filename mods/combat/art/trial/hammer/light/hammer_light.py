"""Stage only the Blender light study. The game still decides contacts and returns."""
import argparse
import json
import os
from pathlib import Path
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2]))
os.environ.update(SLOP_HAMMER_CARRY="A", SLOP_HAMMER_GRIP="0")

from bake import write
from kit import ROOT
from kit.export import ID, bundle, fragments, java
from kit.hammer import HAMMER
from kit.hammer_exchange import timeline


def drawing(spec):
    start, end = spec["frames"]
    return timeline(spec["events"], (end-start)/4, lambda f: (f-start)/4)


# A press that arrives while the head still runs through the yield joins the swing there.
# A later one finds the hammer coming home and gathers from the carry instead.
# Speed of the head in [left, up, forward] that still counts as running through:
# rising to the top after the first blow, coming down behind the right shoulder after the second.
FLOW = {1: dict(decay=1, direction=[0, 1, 0], minimum=.3),
        2: dict(decay=1, direction=[0, -1, 0], minimum=.3)}
# Share of an ordinary knockback. The first two blows keep the target in reach of the next
# and the fighter steps after it. The third sends it away.
PUSH = {1: .2, 2: .15, 3: 1.2}
# Share of the weapon's damage, three in all as before. A target's reaction on the contact frame
# follows the damage alone: the blow on the head takes enough from the first to make it stagger.
DAMAGE = {1: .75, 2: 1.25, 3: 1.0}


def targets(step, flow=False):
    def pick(column, *conditions):
        for entry in ("catch", "rest") if flow else ("catch",):
            when = [*conditions, "momentum"] if flow and entry == "catch" else list(conditions)
            yield dict(when=when, target=dict(graph=ID, node=f"s{step}_{column}", entry=entry))

    if step == 3:
        yield from pick("miss", "forward", "whiff")
    yield from pick("forward", "forward")
    yield from pick("still")


def pack(source=HERE/"hammer_light.py"):
    folder = ROOT/"build/sketch"/source.stem/"set"
    if folder.exists():
        for part in ("source", "assets", "data"):
            if (folder/part).exists():
                shutil.rmtree(folder/part)
    graph = profile = None
    for name, spec in json.loads((source.parent/"cuts.json").read_text()).items():
        move, motion, marks = drawing(spec)
        clip = json.loads((source.parent/(name+".gltf")).read_text())
        art = clip["extras"]["slop_support"]
        if any(art[k] != v for k, v in marks.items()) or art["root"][-1][0] != move.keys[-1].tick:
            raise ValueError(f"Re-export {name} after editing its marks")
        write(folder/f"source/sketch/{name}.gltf", clip)
        for node in spec["nodes"]:
            step = int(node[1])
            part, rules = fragments(move, art, motion)
            segment = part["nodes"].pop("cut")
            rule = rules["rules"]["nodes"].pop("cut")
            if graph is None:
                graph, profile = part, rules
                graph["ways"] = [dict(to="s1_still")]
                profile["rules"]["openers"] = list(targets(1))
            segment["clip"] = rule["motion"]["support"] = "sketch:"+name
            segment["blows"][0]["id"] = node
            rule["blows"] = {node: rule["blows"]["cut"]}
            # A stopped second blow plays out the shoulder catch on its own clock.
            link, = rule["exits"]
            rule["exits"] = [link | target for target in targets(step % 3+1, step in FLOW)]
            if step in FLOW:
                rule["momentum"] = FLOW[step]
            rule["budget"] = rule["budget"] | dict(push=PUSH[step], damage=DAMAGE[step])
            segment["links"] = [dict(on="light", to=to) for to in dict.fromkeys(
                e["target"]["node"] for e in rule["exits"])]
            graph["nodes"][node] = segment
            profile["rules"]["nodes"][node] = rule
    bundle(folder, graph, profile)
    java("Preview", folder, "false", "", str(HAMMER.length))
    return folder


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stage", action="store_true")
    args = parser.parse_args()
    path = pack()
    print(path)
    if args.stage:
        from sketch import stage
        stage(path)
