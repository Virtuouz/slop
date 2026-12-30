"""K1 placeholder. A short crossing stroke, with the Passing Cut's camera hands."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, arm, bake, body, curve, rot, support, write
from passing_cut import own

END = 12
RIGHT = [(0, 40, 34, 20, 68, 65, 12, 0),
         (3, 0, 18, 20, 25, 0, 0, 0),
         (6, -36, 20, 20, 46, -60, -8, 0),
         (12, 40, 34, 20, 68, 65, 12, 0)]
LEFT = [(0, -46, 38, -20, 58, -67, 16, 0),
        (4, -66, 32, -20, 48, -80, 15, 0),
        (12, -46, 38, -20, 58, -67, 16, 0)]


def pose(t):
    turn, lean, height = curve(t, [(0, 15, 8, 11), (3, 0, 27, 9),
                                   (6, -24, 18, 10), (12, 15, 8, 11)])
    joints = body((0, height, 0), Y(turn/2), rot(Y(turn), X(lean)), Y(0),
                  arm(t, RIGHT), arm(t, LEFT), ((-3, 0, 3), (3, 0, -3)))
    joints["track_stand"] = X(0), (0, 0, 0)
    return joints


def fixed(t):
    return (0, 0, 0), X(0)


if __name__ == "__main__":
    edge = dict(track="main", start=[0, 0, .05], end=[0, 0, .42], radius=.095)
    art = support(fixed, spans=[{"point": s+"_heel", "mode": "slide", "from": 0, "to": END}
                                for s in ("left", "right")],
                  sockets={s: (s, fixed) for s in ("main", "off")},
                  strike={"edge": edge}, solid={"blade": dict(edge, start=[0, 0, 0], end=[0, 0, .55])},
                  entries={"start": 0}, cosmetic={})
    write(Path(__file__).parent/"slop_combat/dagger_placeholder.gltf",
          bake(END, pose, lambda t: own(3+t), support=art))
