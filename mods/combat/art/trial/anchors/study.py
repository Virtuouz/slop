"""A stepped sweep and the push off a planted hammer. Run after prepareSketch."""
import os
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
from kit import Anchor, Motion, Move, PIXEL, key
from kit.hammer import HAMMER, STYLE
from sketch import sketch


def sweep():
    pins = (Anchor("right_toe", 0, 7, (4, 0, -3)),
            Anchor("left_toe", 0, 3, (-4, 0, 3)),
            Anchor("left_toe", 7, 14, (-2, 0, -2)),
            Anchor("right_toe", 14, 20, (-4, 0, 6)),
            Anchor("left_toe", 20, 28, (4, 0, 8)),
            Anchor("right_toe", 24, 28, (0, 0, 3)))
    motion = Motion(step=(0, 7*PIXEL), over=(0, 28), anchors=pins)
    keys = tuple(key(t, "carry", "pass", height=h, face=yaw, twist=twist, bank=-10,
                     blade=(70, pitch), grip=(4, 6, 9), hold=(-5, 90))
                 for t, yaw, twist, h, pitch in (
                     (0, 14, 4, 9.65, -12), (4, 6, 7, 9.65, -9),
                     (9, -29, 8, 9.65, -3), (14, -86, 0, 9.65, 1),
                     (19, -158, -8, 9.65, 6), (24, -222, -10, 9.65, 16),
                     (28, -246, 4, 9.65, 26)))
    return Move(keys, (10, 16), {"drawn": motion}, weapon=HAMMER, style=STYLE,
                open=True, quiet=True)


def pole():
    pin = Anchor("head", 0, 12, (5, 9.1, 26), depart=5)
    travel = tuple((t, 0, z*PIXEL) for t, z in ((0, 0), (4, 6), (8, 19), (12, 35), (17, 51)))
    motion = Motion(anchors=(pin,), travel=travel)
    keys = tuple(key(t, "carry", "pass", height=10+h, shift=(0, z),
                     twist=twist, lean=lean, blade=(0, -angle), grip=(11, 7, 1),
                     slide=-5.5, hold=(-4.5, 90), feet=((2, h+kick, z+kick*2), (1, h+kick, z+kick)))
                 for t, angle, twist, lean, h, z, kick in (
                     (0, 11, 78, 28, 0, 0, 0), (4, 46, 83, 30, 8, 6, 3),
                     (8, 82, 90, 28, 15, 19, 4), (12, 120, 92, 24, 14, 35, 3),
                     (17, 150, 95, 16, 22, 51, 2)))
    return Move(keys, (13, 16), {"drawn": motion}, weapon=HAMMER, style=STYLE,
                open=True, quiet=True)


if __name__ == "__main__":
    for study, beats in ((sweep, (0, 5, 10, 14, 17, 22, 28)), (pole, (0, 4, 8, 10, 12, 15, 17))):
        os.environ["SKETCH_CONTACTS"] = "1"
        os.environ["SKETCH_ZOOM"] = ".55" if study == pole else ".60"
        sketch(Path("anchor_"+study.__name__), study(), "drawn", False, beats)
