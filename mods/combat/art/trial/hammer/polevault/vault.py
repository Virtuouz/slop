"""Put the Blender vault on the trial hammer's press out of a sprint. Nothing else changes.

python3 -B mods/combat/art/trial/hammer/polevault/vault.py [--stage]
Builds the hammer slice as slice.py describes it, with the node s1_sprint taken from vault.gltf."""
import argparse
from dataclasses import replace
import json
import os
from pathlib import Path
import runpy
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2]))
os.environ.update(SLOP_HAMMER_CARRY="A", SLOP_HAMMER_GRIP="0")

from kit import ROOT
from kit.export import fragments
from kit.hammer_exchange import timeline
from kit.table import compile_table, table

NODE = "s1_sprint"


def drawing(spec):
    start, end = spec["frames"]
    move, motion, marks = timeline(spec["events"], (end-start)/4, lambda f: (f-start)/4)
    throw = spec["throw"]
    # The game throws the body and lets gravity bring it down. The fall is safe and counts.
    return move, replace(motion, ballistic=dict(throw), fall_bonus={}), marks


def install(folder, graph, profile):
    spec = json.loads((HERE/"cut.json").read_text())
    clip = json.loads((HERE/"vault.gltf").read_text())
    move, motion, marks = drawing(spec)
    art = clip["extras"]["slop_support"]
    if any(art[k] != v for k, v in marks.items()) or art["root"][-1][0] != move.keys[-1].tick:
        raise ValueError("Re-export the vault after editing its marks")
    shutil.copyfile(HERE/"vault.gltf", folder/f"source/sketch/{NODE}.gltf")
    part, rules = fragments(move, art, motion)
    node, rule = part["nodes"]["cut"], rules["rules"]["nodes"]["cut"]
    node["air_phase"] = dict(fall=spec["throw"]["landing"]-1, landing=spec["throw"]["landing"])
    old, was = graph["nodes"][NODE], profile["nodes"][NODE]
    node["clip"] = rule["motion"]["support"] = "sketch:"+NODE
    node["blows"][0]["id"] = NODE
    rule["blows"] = {NODE: rule["blows"]["cut"]}
    # Where the press may go next stays as the slice has it. When it may go is the drawing's.
    link, = rule["exits"]
    times = {k: link[k] for k in ("open", "yield_at", "late")}
    rule["exits"] = [e | times for e in was["exits"]]
    node["links"] = old["links"]
    graph["nodes"][NODE], profile["nodes"][NODE] = node, rule


def pack():
    source = HERE.parent/"slice.py"
    spec = runpy.run_path(str(source))
    folder = ROOT/"build/sketch/polevault/set"
    if folder.exists():
        shutil.rmtree(folder)
    folder.mkdir(parents=True)
    lines, resolved, errors = table(source, spec["steps"], spec.get("dash", .8), spec.get("heavy"))
    if errors:
        raise ValueError(lines)
    compile_table(folder, list(spec["steps"])+["heavy"], resolved, entries=spec.get("entries"),
                  marks=spec.get("marks"), charge=lambda g, p, s, r: install(folder, g, p))
    return folder


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stage", action="store_true")
    args = parser.parse_args()
    if args.stage:
        # Load the art review helpers before the slice adds its own review.py.
        from sketch import stage
    path = pack()
    print(path)
    if args.stage:
        stage(path)
