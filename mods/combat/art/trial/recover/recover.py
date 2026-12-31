"""A slam that leaves the fighter hanging on the shaft. Run with --stage for BossShots."""
import argparse
from pathlib import Path
import shutil
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
from bake import write
from kit import ROOT, Motion, Move, draw
from kit.export import ID, bundle, fragments, java
from kit.hammer import HAMMER, STYLE, feet, hold, onto
from sketch import stage

WIDE = feet((5, 0, -6), (-5, 0, 6))
DOWN = feet((5, 0, -10), (-4, 0, -5))


def planted(t, height, lean, forward, up, stance, ease="settle"):
    # Lower the fists around the head. The two faces stay in the plane of the swing.
    center = 14.6+max(0, 9-height)*.26
    return hold(t, ease, height=height, lean=lean, twist=-12, shift=(0, forward),
                head=(3, 6), feet=stance, turn=0, off=-6, exact=True,
                **onto((6, up, 11-forward), (3, center-height, 35-forward)))


def prone(t):
    return planted(t, 3.2, 86, 2, 4, DOWN)


def knee(t):
    return planted(t, 6, 49, 1, 5, WIDE)


def brace(t):
    return hold(t, "wind", height=9, twist=-12, lean=32, grip=(6, 6, 10),
                blade=(-4, 4), turn=0, off=-6, feet=WIDE)


def haul(t):
    return (hold(t, "pass", height=10, twist=14, lean=12, grip=(7, 6, 7),
                 blade=(62, 8), turn=8, off=-6, feet=WIDE),
            hold(t+6, "pass", height=11, twist=56, lean=4, grip=(8, 5, 1),
                 blade=(129, 10), turn=21, off=-5), hold(t+14))


SLAM = (
    hold(0),
    hold(7, "wind", height=8.4, twist=81, lean=20, grip=(8, 5, -3),
         blade=(169, 9), turn=24, off=-5),
    hold(14, "pass", height=11, twist=47, lean=-9, grip=(7, 10, 2),
         blade=(112, 52), turn=10, off=-6, feet=WIDE),
    hold(18, "pass", height=12, twist=12, lean=-15, grip=(6, 13, 2),
         blade=(49, 78), turn=5, off=-6, feet=WIDE),
    hold(21, "over", height=12, twist=-8, lean=-18, grip=(5, 14, 2),
         blade=(5, 100), turn=0, off=-6, feet=WIDE),
    hold(24, "wind", height=11, twist=-14, lean=4, grip=(5, 12, 8),
         blade=(-4, 72), turn=0, off=-6, feet=WIDE),
    planted(27, 9, 29, 0, 6, WIDE, "pass"),
    planted(29, 6, 56, 1, 5, WIDE, "pass"),
    planted(32, 3, 91, 2, 3.6, DOWN, "over"), prone(35))
WAIT = (prone(0), planted(7, 3.6, 81, 2, 4.3, DOWN), prone(16))
RISE = (prone(0), knee(8), brace(14), *haul(21))
# The return drives up through the same first two efforts as the quiet rise.
COUNTER = (prone(0), knee(8), brace(14),
           hold(19, "pass", height=12, twist=-24, lean=-9, grip=(4, 12, 6),
                blade=(-4, 64), turn=0, off=-6, feet=WIDE),
           hold(24, "over", height=12, twist=3, lean=-19, grip=(6, 13, 3),
                blade=(6, 96), turn=0, off=-6, feet=WIDE),
           hold(33, "wind", height=10, twist=19, lean=2, grip=(7, 9, 6),
                blade=(43, 40), turn=6, off=-6, feet=WIDE), *haul(39))


def route(on, tick, target=None, *when, entry="catch", late=0):
    row = dict(on=on, open=tick, yield_at=tick, late=late, when=list(when))
    if target:
        row["target"] = dict(graph=ID, node=target, entry=entry)
    return row


def attack(tick, late=0):
    return [route("light", tick, "counter", "prone", late=late),
            route("light", tick, "counter", "kneeling", entry="knee", late=late),
            route("light", tick, "slam", late=late)]


def build(folder):
    for name in ("source", "assets", "data"):
        if (folder/name).exists():
            shutil.rmtree(folder/name)
    graph = profile = None

    def part(name, keys, live, body, exits, roll, quiet=False):
        nonlocal graph, profile
        motion = Motion(plants=(("right_toe", 0, keys[-1].tick, "release"),))
        move = Move(keys, live, {}, weapon=HAMMER, style=STYLE, open=True, quiet=quiet, hurt=True)
        entries = {"catch": 0, "knee": 8} if name == "counter" else {"catch": 0}
        drawing = draw(move, motion, entries=entries)
        write(folder/f"source/sketch/{name}.gltf", drawing)
        single, companion = fragments(move, drawing["extras"]["slop_support"], motion)
        node = single["nodes"].pop("cut")
        rule = companion["rules"]["nodes"].pop("cut")
        if graph is None:
            graph, profile = single, companion
            graph["ways"] = [dict(to=name)]
        node["clip"] = rule["motion"]["support"] = "sketch:"+name
        if quiet:
            node["blows"], rule["blows"] = [], {}
        else:
            node["blows"][0]["id"] = name
            rule["blows"] = {name: rule["blows"]["cut"]}
        rule.update(body=[dict(at=t, state=s) for t, s in body], exits=exits,
                    roll=[dict(open=roll, close=node["ticks"])])
        node["links"] = [dict(on="light", to=n) for n in
                         dict.fromkeys(e["target"]["node"] for e in exits if "target" in e)]
        graph["nodes"][name] = node
        profile["rules"]["nodes"][name] = rule

    low = [(0, "prone")]
    up = low+[(6, "kneeling"), (14, "standing")]
    part("slam", SLAM, (25, 27.5), [(0, "standing"), (28, "kneeling"), (31, "prone")],
         attack(35)+[route("auto", 35, "wait", "prone"), route("auto", 35)], 28)
    part("wait", WAIT, (5, 8), low, attack(0, 16)+[
        route("auto", 16, "stunned", "struck_prone"), route("auto", 16, "rise")], 0, True)
    part("stunned", WAIT, (5, 8), low, attack(0, 16)+[route("auto", 16, "rise")], 0, True)
    part("rise", RISE, (8, 14), up, attack(0, 35), 0, True)
    part("counter", COUNTER, (14.5, 19), up, [route("light", 53, "slam")], 20)
    # Match the signed axis of the clip at the handoff to the symmetric carry.
    drawing = HAMMER.animation()
    for pose in ("ready", "fight", "sprint"):
        drawing[pose] = drawing[pose] | dict(flat=[-x for x in drawing[pose]["flat"]])
    bundle(folder, graph, profile, drawing=drawing)
    java("Preview", folder, "false", "", str(HAMMER.length))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stage", action="store_true")
    args = parser.parse_args()
    folder = ROOT/"build/sketch/recover"
    build(folder)
    if args.stage:
        stage(folder)
