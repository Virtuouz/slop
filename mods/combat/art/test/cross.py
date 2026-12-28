"""Two plain cuts for the tests of the engine, one with each hand. Not made to look good."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, arm, bake, body, curve, rot, write

END = 20
# Tick, heading, dip, elbow plane, fold, then the blade's heading, elevation and roll.
RIGHT = [(0, 55,20,20,50, 80,25,0), (2, 45,15,20,35, 65,8,0), (3, 0,15,20,25, 0,0,0),
         (4, -45,20,20,35, -70,-8,0), (8, -40,30,20,60, -60,30,0), (14, 30,30,20,60, 40,50,0),
         (20, 55,20,20,50, 80,25,0)]
LEFT = [(0, -40,35,-20,60, -40,45,0), (6, -60,20,-20,50, -85,25,0), (8, -45,15,-20,35, -65,8,0),
        (9, 0,15,-20,25, 0,0,0), (10, 45,20,-20,35, 70,-8,0), (14, 40,30,-20,60, 60,30,0),
        (20, -40,35,-20,60, -40,45,0)]
CHEST = [(0, 20), (2, 15), (4, -20), (8, -20), (10, 20), (20, 20)]


def pose(t):
    turn, = curve(t, CHEST)
    return body((0, 11.5, 0), Y(turn/2), rot(Y(turn), X(5)), Y(0), arm(t, RIGHT), arm(t, LEFT),
                ((-3, 0, 2), (3, 0, -2)))


if __name__ == "__main__":
    write(Path(__file__).parent/"slop_combat_test/cross.gltf", bake(END, pose))
