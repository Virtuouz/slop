"""Directional rehearsals for the optional roll pack. Times in ticks, travel in blocks."""
from bake import curve, support
from kit.roll import PER_TICK, PIXEL, Roll, Shape, Solved, corners, export, figure, grip, solved
from rolls.sword import FORWARD


def key(t, face, twist, lean, bank, right, left, blade, reach, free):
    yaw, dip, fold = reach
    return t, Shape(turn=(0, 0, face), twist=twist, lean=lean, bank=bank,
                    head=(-twist - face*.55, -lean*.8), legs=(right, left),
                    blade=blade, arm=grip(yaw, dip, fold, blade), free=free)


LOOSE = (-110, 68, 0, 26)
READY = key(0, 0, 15, 6, 0, (-8, 6, 12), (20, 6, 26), (99, -12), (64, 60, 41), LOOSE)[1]

# The point snaps behind the crown, clears the right ear and falls past level.
BACK = (
    (0, READY),
    key(1, -18, -22, 17, 8, (52, 10, 77), (28, 9, 65), (42, 36), (26, 28, 78), (-45, 42, 0, 43)),
    key(2, -9, -12, -12, 5, (36, 12, 40), (62, 6, 54), (9, 64), (43, 16, 85), (-84, 32, 0, 18)),
    key(4, 0, 3, -15, -4, (68, 10, 93), (42, 8, 67), (20, 72), (37, 24, 87), (-96, 42, 0, 16)),
    key(6, 9, 21, -6, -6, (30, 8, 74), (55, 8, 46), (66, 32), (66, 43, 68), (-118, 54, 0, 27)),
    key(8, 14, 32, 16, 3, (27, 9, 63), (58, 8, 78), (83, 0), (67, 52, 44), LOOSE),
    key(9.5, 8, 28, 9, 4, (17, 6, 49), (35, 6, 41), (110, -28), (78, 65, 37), LOOSE),
    (12, READY),
)

# Slide with the right boot out, then pivot on the folded leg to look back.
SLIDE = (
    (0, READY),
    key(2, 20, 15, 22, -7, (60, 7, 73), (-27, 7, 36), (104, -21), (90, 64, 46), LOOSE),
    key(5, 23, 8, 9, -6, (94, 6, 49), (-55, 9, 20), (113, -17), (98, 62, 39), (-143, 35, 0, 26)),
    key(8, 15, 4, -9, 4, (88, 8, 28), (5, 26, 129), (141, -9), (117, 62, 22), LOOSE),
    key(10, 4, -17, -18, 6, (85, 9, 20), (59, 32, 142), (161, -6), (125, 58, 22), LOOSE),
    key(13, -8, -32, -11, 3, (82, 11, 20), (81, 35, 143), (148, -8), (127, 65, 30), (-77, 68, 0, 26)),
    key(16, -16, -19, 15, -5, (83, 7, 67), (55, 18, 112), (116, -12), (97, 66, 36), LOOSE),
    key(18, -7, 9, 20, -4, (48, 7, 51), (14, 6, 53), (91, -23), (79, 56, 74), LOOSE),
    (20, READY),
)

SIDE = (
    (0, READY),
    key(1.5, 24, 7, 22, -12, (53, 23, 78), (12, 17, 45), (36, 26), (24, 47, 81), LOOSE),
    key(3.5, 47, -24, 34, -13, (77, 15, 92), (-39, 17, 21), (8, 73), (19, 26, 83), (-137, 27, 0, 26)),
    key(5, 43, -27, 32, -8, (60, 19, 77), (-31, 15, 44), (15, 68), (17, 32, 82), (-151, 37, 0, 29)),
    key(7, 26, -19, 21, 3, (34, 16, 42), (33, 8, 85), (28, 32), (26, 56, 75), LOOSE),
    key(8, 14, -4, 11, 5, (17, 11, 31), (37, 6, 54), (47, 7), (42, 63, 57), LOOSE),
    key(10, 11, 4, 12, 4, (9, 7, 24), (34, 9, 38), (62, 0), (51, 60, 52), LOOSE),
    key(13, 4, 8, 5, 2, (0, 6, 16), (25, 8, 31), (78, -9), (61, 62, 48), LOOSE),
    (16, READY),
)


def glide(way, keys, path, leave):
    """The skid deliberately has no fixed plant. Rest the lowest body corner on the ramp."""
    roll = Roll(keys, (), way=way, leave=leave, exits=("after roll",), blade=15.4)
    figs, hips, drivers, root = [], [], [], []
    for i in range(roll.end*PER_TICK+1):
        t = i/PER_TICK
        fig = figure(roll.at(t), roll.blade)
        x, z, lift = curve(t, path)
        y = max(c[1] for b in fig["boxes"] if not b[0].startswith("blade") for c in corners(b))
        root.append((x/PIXEL, z/PIXEL))
        hips.append((x/PIXEL, y+lift/PIXEL, z/PIXEL))
        figs.append(fig)
        drivers.append(None if lift > 0 else "body")
    return Solved(roll, figs, hips, drivers, [], root)


def drawings():
    yield glide("back", BACK, [(0, 0, 0, 0), (1, 0, -.14, 0), (4, 0, -1.72, .23),
                              (7.75, 0, -3.35, 0), (10, 0, -3.5, 0)], 10)
    yield glide("forward", SLIDE, [(0, 0, 0, 0), (4, -.38, .82, 0), (9.25, -.94, 2.3, 0),
                                   (14, -1.39, 3.52, 0), (18, -1.58, 4.21, 0)], 18)
    yield glide("right", SIDE, [(0, 0, 0, 0), (2, -.26, .14, 0), (6, -1.36, .76, 0),
                                (8, -1.56, .85, 0)], 8)
    # No unambiguous inversion in the step shots. Rehearse a separate shoulder roll.
    tumble = FORWARD.face(-90, (0, 2), (6, 8), way="left")
    yield solved(tumble.edit({1: dict(legs=((-14, 6, 34), (56, 6, 95))),
                              3: dict(lean=42), 4: dict(head=(0, 51)), 5: dict(lean=44)}))


def bake_evades(folder, write):
    for motion in drawings():
        way = motion.roll.way
        stem = "evade_" + way
        drawing, data = export(motion, "slop_combat:roll/" + stem)
        echo = dict(back=1.5, forward=4, right=2, left=2)[way]
        spans = [dict(point=side+"_heel", mode="release", **{"from": 0, "to": data["ticks"]})
                 for side in ("left", "right")]
        identity = (0, 0, 0, 1)

        def root(t):
            return data["step"][round(t*4)][1:], identity

        art = support(root, spans=spans, sockets={"main": ("main", lambda t: ((0, 0, 0), identity))},
                      strike={}, solid={}, entries={"start": 0}, cosmetic={"afterimage": echo})
        drawing["extras"]["slop_support"] = art([row[0] for row in data["step"]])
        write(folder/(stem+".gltf"), drawing)
        write(folder/(stem+".json"), data)
