"""G2 placeholders. Reuse the sword's middle cut, with the left arm bracing a shield."""
from pathlib import Path

import sword
from bake import X, arm, bake, support, write

LEFT = [(0, 14, 44, -15, 85, 0, 80, 0),
        (1, 21, 34, -15, 62, 0, 85, 0),
        (2, 24, 10, -12, 22, 0, 90, 0),
        (3, 10, 21, -15, 48, 0, 83, 0),
        (5, -12, 42, -20, 80, 0, 75, 0)]


def pose(t):
    drawn = sword.pose(t + 10)
    drawn["arm_l"], drawn["elbow_l"], drawn["blade_l"] = arm(t, LEFT)
    drawn["track_stand"] = X(0), (0, 0, 0)
    return drawn


def fixed(t):
    return (0, 0, 0), X(0)


def drawing(main):
    def frame(t):
        drawn = pose(t)
        if main:
            keys = [(at, -h, dip, -plane, fold, yaw, up, roll)
                    for at, h, dip, plane, fold, yaw, up, roll in LEFT]
            drawn["arm_r"], drawn["elbow_r"], drawn["blade_r"] = arm(t, keys)
            del drawn["blade_l"]
        return drawn

    face = dict(track="main" if main else "off", start=[-.52, -.15, 0], end=[.52, -.15, 0], radius=.1)
    edge = dict(track="main", start=[0, 0, .3], end=[0, 0, .815], radius=.05)
    sockets = {"main": ("main", fixed)}
    if not main:
        sockets["off"] = ("off", fixed)
    art = support(fixed, spans=[{"point": side + "_heel", "mode": "release", "from": 0, "to": 5}
                                for side in ("left", "right")],
                  sockets=sockets, strike={"face": face} if main else {"face": face, "edge": edge},
                  solid={"rim": face} if main else {"rim": face, "blade": dict(edge, start=[0, 0, 0], end=[0, 0, .9])},
                  entries={"shove": 0} if main else {"counter": 0, "shove": 0}, cosmetic={})
    return bake(5, frame, lambda t: sword.own(t + 10), support=art)


if __name__ == "__main__":
    for name in ("guard_reply", "shield_reply"):
        write(Path(__file__).parent / f"slop_combat/{name}.gltf", drawing(name == "shield_reply"))
