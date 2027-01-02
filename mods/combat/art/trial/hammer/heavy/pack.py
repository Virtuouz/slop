"""Put the reel on the opt-in mace using the existing charge selector."""
import argparse
import json
import os
from pathlib import Path
import runpy
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2]))
os.environ.update(SLOP_HAMMER_CARRY="A", SLOP_HAMMER_GRIP="0")

from kit import Move, Motion, Span, key
from kit.export import fragments
from kit.hammer import HAMMER
from kit.table import compile_table, table
from sketch import stage

sys.path.insert(0, str(HERE))
import reel

LOOP = "heavy_still"
FIRST = .20  # share of the push the first of two blows gets


def thresholds():
    # The clock names the pickup whose remaining turn is nearest at each moment
    # of the hold. Past the clip's end the last row stays active.
    for after, level, kind in reel.thresholds():
        yield dict(after=after, node=f"heavy_{level}_{kind}",
                   velocity=[.3*(level-1), 0, 0])


def install(folder, clips, profile, strong, rules):
    levels = list(thresholds())
    targets = list(dict.fromkeys(row["node"] for row in levels))
    rules["openers"] = rules["openers"][-1:]
    for rule in profile["nodes"].values():
        rule["exits"] = [e for e in rule["exits"]
                         if e["on"] != "heavy" or e["target"]["node"] == LOOP]
    strong["nodes"].clear()
    rules["nodes"].clear()
    for name in [LOOP, *targets]:
        path = clips/(name+".gltf")
        art = json.loads(path.read_text())["extras"]["slop_support"]
        shutil.copyfile(path, folder/"source/sketch"/path.name)
        route = tuple((*row[:4], "pass") for row in art["root"])
        end = route[-1][0]
        contact = end/2 if name == LOOP else art["cosmetic"]["face_b"]
        # The slowed drum is inside its target for some three ticks.
        live = [Span(name, contact-1, contact+2, contact)]
        if "face_a" in art["cosmetic"]:
            second = art["cosmetic"]["face_a"]
            # The smash is the heavier of the two. Its window opens late: the
            # falling drum reaches the target before it lands.
            live.append(Span(name+"_return", second-.5, second+1, second, weight=2))
        move = Move((key(0, "carry"), key(end, "carry")), tuple(live), {}, weapon=HAMMER)
        graph, policy = fragments(move, art, Motion(route=route))
        node = strong["nodes"][name] = graph["nodes"]["cut"]
        rule = rules["nodes"][name] = policy["rules"]["nodes"]["cut"]
        node["clip"] = rule["motion"]["support"] = "sketch:"+name
        node["links"] = []
        rule["exits"] = []
        if len(live) > 1:
            # The first blow knocks its target back a short step, and the fighter
            # goes after it. The smash throws it.
            rule["budget"]["push"] = 1.5
            rule["blows"][name]["share"]["push"] = FIRST
            rule["blows"][name+"_return"]["share"]["push"] = 1-FIRST
        if name == LOOP:
            # The clip's root is the preview walk. The player's input replaces it.
            node["step"] = [[row[0], 0, 0, 0] for row in node["step"]]
            node.update(blows=[], turn=[[0, end, 36]],
                        links=[dict(on="heavy", to=n) for n in targets])
            rule.update(blows={}, roll=[dict(open=0, close=end)],
                        charge=dict(walk=.72, levels=levels))


def pack(folder, clips):
    # Keep the control's light fallback and binding. Replace the heavy row
    # before bundle computes the shared pack manifest.
    source = HERE.parent/"charge.py"
    study = runpy.run_path(str(source))
    steps = study["steps"]
    heavy = study["row"]("heavy", "charge_loop.py")
    lines, resolved, errors = table(source, steps, heavy=heavy)
    if errors:
        raise ValueError(lines)
    folder.mkdir(parents=True)
    compile_table(folder, [*steps, "heavy"], resolved,
                  charge=lambda g, p, s, r: install(folder, clips, p, s, r))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    parser.add_argument("--clips", type=Path, default=HERE/"clips")
    parser.add_argument("--stage", action="store_true")
    args = parser.parse_args()
    pack(args.folder, args.clips)
    if args.stage:
        stage(args.folder)
