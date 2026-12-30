"""A straight player for checking the two scales, foot contacts and a shared grip."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, bake, support, write

IDENTITY = X(0)
PIXEL = .9375/16


def pose(t):
    joints = {name: IDENTITY for name in (
        "chest", "head", "arm_l", "arm_r", "elbow_l", "elbow_r",
        "leg_l", "leg_r", "knee_l", "knee_r")}
    joints["hips"] = IDENTITY, (2/16, 12/16, (1-t)/16)
    joints["blade_r"] = Y(90)  # The path points toward +X and the second hand.
    return joints


def span(point, mode, start, end):
    return {"point": point, "mode": mode, "from": start, "to": end}


def drawing():
    art = support(
        lambda t: ((0, 0, t*PIXEL), IDENTITY),
        spans=[span("right_heel", "plant", 0, .3),
               span("right_toe", "pivot", .3, 1),
               span("left_toe", "release", 0, .5),
               span("left_heel", "slide", .5, 1)],
        sockets={"main": ("main", lambda t: ((0, 0, 0), IDENTITY)),
                 "off": ("main", lambda t: ((0, 0, 12*PIXEL), IDENTITY))},
        strike={"edge": dict(track="main", start=[0, 0, .8], end=[0, 0, 1.1], radius=.02)},
        solid={"shaft": dict(track="main", start=[0, 0, -.8], end=[0, 0, 1.15], radius=.03)},
        entries={"catch": .3}, cosmetic={"ring": .7})
    return bake(1, pose, support=art)


if __name__ == "__main__":
    write(Path(__file__).resolve().parents[2]/"src/test/resources/support/trial/hold.gltf", drawing())
