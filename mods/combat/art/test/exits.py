"""A stationary blade for timing exits without changing the reach during a visit."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, bake, support, write

END = 24
STILL = X(0)


def pose(t):
    joints = {"hips": (STILL, (0, .75, 0)), "chest": STILL, "head": STILL}
    for side in ("l", "r"):
        for part in ("arm", "elbow", "leg", "knee"):
            joints[f"{part}_{side}"] = STILL
    joints["blade_r"] = Y(180)
    joints["track_stand"] = STILL, (0, 0, 0)
    return joints


def fixed(t):
    return (0, 0, 0), STILL


def drawing():
    edge = dict(track="main", start=[0, 0, .2], end=[0, 0, .8], radius=.05)
    art = support(
        fixed,
        spans=[{"point": side + "_heel", "mode": "plant", "from": 0, "to": END}
               for side in ("left", "right")],
        sockets={"main": ("main", fixed)},
        strike={"edge": edge},
        solid={"blade": dict(edge, start=[0, 0, 0])},
        entries={"start": 0, "loaded": 1, "catch": 8, "low": 9, "air": 10},
        cosmetic={})
    return bake(END, pose, support=art)


if __name__ == "__main__":
    write(Path(__file__).parent/"slop_combat_test/exits.gltf", drawing())
