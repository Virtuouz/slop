"""Stress the review with a long flight, a blind beat and a prone exit."""
from kit import Motion, Move, key


def high(t, pose, height):
    return key(t, pose, height=height, feet=((0, height-8, -2), (0, height-5, 2)))


move = Move((
    key(0, "guard"),
    key(6, "coil"),
    high(22, "draw", 28),
    high(36.1, "crown", 34),
    high(53, "draw", 26),
    key(65, "cross", height=10, eye=(0, 0, .8, 0, 0)),
    key(72, "bury", height=-2.5, twist=0, lean=10, head=(0, -5),
        feet=((0, -14, 2), (0, -14, -2))),
), live=(63, 72), versions={"flight": Motion(turn="level", step=(0, 12), over=(6, 72),
                                             travel=((0, 0, 0), (6, 0, 0), (22, 1, 2), (36, 1.4, 5.5),
                                                     (53, .9, 10), (65, 0, 11.6), (72, 0, 12)))})
