"""Torso sections for a two-hand solve, in the same model pixels as Spine.java."""
from math import acos, sin

from bake import X, Y, Z, apply, rot


def orientation(waist, yaw):
    twist, lean, bank = waist
    return rot(Y(yaw+twist), X(lean), Z(bank))


def _arc(a, b):
    dot = sum(x*y for x, y in zip(a, b))
    if dot < 0:
        b = tuple(-y for y in b)
    angle = acos(min(1, abs(dot)))
    for i in range(4):
        u = (i+.5)/4
        if angle < 1e-6:
            yield a
        else:
            yield tuple((x*sin((1-u)*angle)+y*sin(u*angle))/sin(angle)
                        for x, y in zip(a, b))


def down(chest, waist, pelvis):
    """Neck to hips. Two rigid pixels at either end and four around each joint."""
    turns = (chest, *_arc(chest, waist), *_arc(waist, pelvis), pelvis)
    lengths = (2, *([1]*8), 2)
    return tuple(map(sum, zip(*(apply(q, (0, length, 0)) for q, length in zip(turns, lengths)))))
