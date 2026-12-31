"""A mace rehearsal. The player carries the root, including during the low bound."""
import argparse
from dataclasses import replace
from pathlib import Path
import shutil
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
from bake import write
from kit import ROOT, Motion, Move, draw
from kit.export import ID, bundle, fragments, java
from kit.hammer import HAMMER, STYLE, feet, hold
from trial.hammer.shared import WIDE, crash, haul


def swing(t, twist, lean, grip, blade, height=10, ease="pass", stance=WIDE):
    return hold(t, ease, twist=twist, lean=lean, grip=grip, blade=blade, height=height,
                feet=stance, off=-6, turn=10, head=(-twist*.3, -lean*.25))


# Let the head trail the jump, then throw the elbows forward to bring it over.
TUCK = feet((4, 5, -6), (-4, 6, 5))
LOAD = swing(9, 87, 34, (8, 4, -4), (158, 16), 7.5, "wind")
TRAIL = feet((4, 3, -7), (-4, 4, -5))
REACH = swing(16, 46, -24, (7, 10, -6), (142, 44), 12, stance=TRAIL)
DROP = swing(42, -8, 24, (9, 8, 10), (-14, 9), 9, stance=feet((5, 1, -6), (-5, 1, 4)))
HIGH = (hold(0), LOAD, REACH,
        swing(23, 32, -37, (6, 12, -6), (135, 60), 12, "settle", TRAIL),
        swing(32, 12, -26, (6, 14, 0), (60, 87), 11, "wind", TUCK),
        swing(38, -10, 3, (7, 13, 7), (-6, 65), 10, stance=TUCK),
        swing(40, -22, 15, (10, 12, 9), (-9, 40), 10, stance=TUCK), DROP)
# Under cover the load becomes a lateral swing, with the same forward commitment.
RIGHT = feet((4, 0, 6), (-4, 4, -6))
LEFT = feet((4, 4, -6), (-4, 0, 6))
LOW = (hold(0), LOAD,
       swing(14, 79, 31, (8, 5, -3), (150, 12), 9, "pass", RIGHT),
       swing(19, 68, 27, (8, 5, -2), (143, 11), 8, "pass", LEFT),
       swing(24, 65, 23, (8, 5, -1), (140, 11), 9, "pass", RIGHT),
       swing(29, 59, 20, (8, 5, 1), (128, 12), 8, "pass", LEFT),
       swing(32, 55, 18, (8, 5, 3), (115, 9), 9, "wind", RIGHT),
       swing(38, 29, 20, (8, 6, 6), (64, 10), 10, stance=TRAIL),
       swing(40, -14, 24, (10, 8, 9), (30, 11), 10, stance=TUCK), DROP)
ARC = [(0, 0, 0), (9, 0, 1), (13, 3, 2.5), (17, 4.6, 4), (21, 5, 5.5),
       (32, 5, 9), (36, 4.3, 10.5), (39, 2.8, 11.5), (42, 0, 12)]
BOUND = [(0, 0, 0), (9, 0, 1), (32, 0, 8.7), (36, .45, 10), (42, 0, 12)]


def recover(wet):
    # Drag longer through water before the elbows lift again.
    rest = 14 if wet else 7
    return (replace(DROP, tick=0), hold(3, "pass", **crash(rise=.65)),
            hold(rest, "settle", **crash(6.5, rise=1.5 if wet else 3)),
            *haul(rest, 7, 6), hold(rest+22))


# Compare identical swings with and without the automatic catch.
CONTACT = swing(21, 21, 22, (8, 6, 8), (38, 9), 9)
DRIVE = (hold(0), LOAD, swing(16, 56, 12, (8, 6, 4), (108, 4), 11), CONTACT,
         swing(24, -25, 34, (3, 6, 11), (-15, 10), 8),
         swing(29, -52, 21, (0, 7, 10), (-48, 8), 9, "over"),
         swing(35, -29, 20, (8, 7, 11), (0, 9), 9),
         *haul(30, 9, 7), hold(56))
REBOUND = (replace(CONTACT, tick=0),
           swing(3, 19, 31, (9, 7, 9), (50, 17), 8),
           swing(8, 52, 6, (9, 7, 1), (101, 23), 10, "over"),
           swing(15, 65, 12, (8, 4, 0), (120, 16), 9, "settle"), hold(28))


def target(name):
    return dict(graph=ID, node=name, entry="catch")


def exits(start, end, *routes):
    return [dict(on="auto", open=start, yield_at=end, late=0, when=when,
                 **(dict(target=target(name)) if name else {})) for name, *when in routes]


def build(folder):
    if folder.exists():
        shutil.rmtree(folder)
    graph = profile = None

    def part(name, keys, live, routes=(), arc=None, momentum=None):
        nonlocal graph, profile
        end = keys[-1].tick
        motion = Motion(plants=(("right_toe", 0, end, "release"),))
        move = Move(keys, live or (2, 4), {}, weapon=HAMMER, style=STYLE, open=True, quiet=not live)
        drawing = draw(move, motion)
        art = drawing["extras"]["slop_support"]
        # Use the head itself for the block brush, including on the pass-through control.
        art["solid"] = art["strike"].copy()
        if arc:
            # These poses are already local to the travelling body.
            for row in art["root"]:
                for (a, y, z), (b, up, ahead) in zip(arc, arc[1:]):
                    if a <= row[0] <= b:
                        u = (row[0]-a)/(b-a)
                        row[2:4] = [y+u*(up-y), z+u*(ahead-z)]
                        break
            motion = replace(motion, travel=arc)
        write(folder/f"source/sketch/{name}.gltf", drawing)
        base, companion = fragments(move, art, motion)
        node = base["nodes"].pop("cut")
        rule = companion["rules"]["nodes"].pop("cut")
        if graph is None:
            graph, profile = base, companion
            graph["ways"] = [dict(to=n) for n in ("vault", "bound", "drive", "pass")]
        node["clip"] = rule["motion"]["support"] = "sketch:"+name
        if live:
            rule["blows"]["cut"]["solid"] = "head"
            node["blows"][0]["id"] = name
            rule["blows"] = {name: rule["blows"]["cut"]}
        else:
            node["blows"], rule["blows"] = [], {}
        rule["exits"] = routes
        if momentum:
            rule["momentum"] = momentum
        node["links"] = [dict(on="light", to=n) for n in
                         dict.fromkeys(e["target"]["node"] for e in routes if "target" in e)]
        graph["nodes"][name] = node
        profile["rules"]["nodes"][name] = rule

    land = exits(36, 44, ("drag", "landed", "wading"), ("brace", "landed"),
                 ("drag", "wading"), ("brace", "supported"), ("fall",))
    part("vault", HIGH, (39, 42), land, ARC)
    part("bound", LOW, (39, 42), land, BOUND)
    part("fall", (replace(DROP, tick=0), replace(DROP, tick=8)), None,
         exits(0, 60, ("drag", "landed", "wading"), ("brace", "landed"),
               ("brace", "supported"), (None,)))
    part("brace", recover(False), None)
    part("drag", recover(True), None)
    part("drive", DRIVE, (16, 26), exits(16, 56, ("kick", "weapon_stop"), (None,)),
         momentum=dict(decay=4))
    part("pass", DRIVE, (16, 26))
    part("kick", REBOUND, None, momentum=dict(decay=4, full=.55, curve=[
        [0, 0, 0], [3, 6, 2], [8, 13, 7], [15, 20, 16], [28, 33, 29]]))
    # Check room for the crown as well as the player, including over the landing.
    # The packed low arc reaches 2.55 blocks, the crown reaches 8.61.
    near = [[0, 2.5, z] for z in range(-2, 4)]
    low = near + [[0, 2.5, z] for z in range(4, 15)]
    crown = [[0, y+.5, z] for z in range(2, 15) for y in range(3, 9)]
    profile["rules"]["openers"] = [
        dict(when=["crouch"], clearance=near, target=target("pass")),
        dict(clearance=[[0, 1, 2], *low, *crown], target=target("vault")),
        dict(clearance=[[0, 1, 2], *low], target=target("bound")),
        dict(clearance=near, target=target("drive")), {}]
    bundle(folder, graph, profile)
    java("Preview", folder, "false", "", str(HAMMER.length))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stage", action="store_true")
    args = parser.parse_args()
    folder = ROOT/"build/sketch/terrain"
    build(folder)
    if args.stage:
        from sketch import stage
        stage(folder)
