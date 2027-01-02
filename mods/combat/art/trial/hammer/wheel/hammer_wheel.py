"""Stage only the Blender wheel: the trial hammer's press in the air. The game decides the contact.

The node keeps the jump that brought the fighter here and plays its air
against the real touchdown, so the sweep lands with the feet from a low press and a high one."""
import argparse
import json
import os
from pathlib import Path
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2]))
sys.path.insert(0, str(HERE.parent/"light"))
os.environ.update(SLOP_HAMMER_CARRY="A", SLOP_HAMMER_GRIP="0")

from bake import write
from hammer_light import drawing
from kit import ROOT
from kit.export import ID, bundle, fragments, java
from kit.hammer import HAMMER

# Share of an ordinary knockback and of the weapon's damage.
PUSH, DAMAGE = 1.0, 1.0


def cell(folder, source, name, spec):
    """One clip as one node, with no way on: every press here begins a phrase."""
    move, motion, marks = drawing(spec)
    clip = json.loads((source/(name+".gltf")).read_text())
    art = clip["extras"]["slop_support"]
    if any(art[k] != v for k, v in marks.items()) or art["root"][-1][0] != move.keys[-1].tick:
        raise ValueError(f"Re-export {name} after editing its marks")
    # The ground fallback can come from an older bake of the same rig.
    surfaces = HAMMER.art({})
    for key in ("strike", "solid"):
        art[key] = surfaces[key]
    write(folder/f"source/sketch/{name}.gltf", clip)
    graph, profile = fragments(move, art, motion)
    node = graph["nodes"].pop("cut")
    rule = profile["rules"]["nodes"].pop("cut")
    node["clip"] = rule["motion"]["support"] = "sketch:"+name
    node["blows"][0]["id"] = name
    rule["blows"] = {name: rule["blows"]["cut"]}
    rule["exits"] = []
    node["links"] = []
    return graph, profile, node, rule, art


def pack(source=HERE, name="hammer_wheel"):
    folder = ROOT/"build/sketch"/name/"set"
    for part in ("source", "assets", "data"):
        if (folder/part).exists():
            shutil.rmtree(folder/part)
    spec = json.loads((source/"cuts.json").read_text())["wheel"]
    graph, profile, node, rule, art = cell(folder, source, "wheel", spec)
    if any(any(row[1:4]) for row in art["root"]):
        raise ValueError("The clip stays at the root: the node carries the fighter")
    node["step"] = []
    node["air_phase"] = dict(fall=spec["flight"]["landing"], landing=8.5)
    # As in the sketch it replaces: the blow gains with a real drop, and the landing is the move's own.
    node["fall_bonus"] = {}
    rule["budget"] = rule["budget"] | dict(push=PUSH, damage=DAMAGE)
    # A press on the ground still needs an answer: the light study's first blow, alone.
    light = HERE.parent/"light"
    _, _, ground, plain, _ = cell(folder, light, "single", json.loads((light/"cuts.json").read_text())["single"])
    graph["ways"] = [dict(to="single"), dict(to="wheel")]
    graph["nodes"].update(wheel=node, single=ground)
    profile["rules"]["nodes"].update(wheel=rule, single=plain)
    profile["rules"]["openers"] = [dict(when=when, target=dict(graph=ID, node=to, entry="catch"))
                                   for when, to in ((["rising"], "wheel"), (["falling"], "wheel"), ([], "single"))]
    bundle(folder, graph, profile)
    java("Preview", folder, "false", "", str(HAMMER.length))
    return folder


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stage", action="store_true")
    parser.add_argument("--source", type=Path, default=HERE)
    args = parser.parse_args()
    path = pack(args.source.resolve())
    print(path)
    if args.stage:
        from sketch import stage
        stage(path)
