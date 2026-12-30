"""Landed 1. A deep knee takes the landing. The body uncoils into a cut that climbs to the left."""
from kit import Motion, Move, full, held, key, swing

DEEP = full(height=6, twist=58, lean=34, bank=12, shift=(-1.5, 0), head=(-14, 0),
            hand=(40, 62, 20), blade=(150, -10), free=(-40, 70, 0, 20),
            eye=(.7, -.5, .5, 120, -20), feet=((0, 0, 0), (0, 0, 0)))
TALL = full(height=10.6, twist=-50, lean=-10, bank=-10, shift=(1.5, 1), head=(14, -8),
            hand=(-46, -44, 50), blade=(-140, 30), free=(-150, 40, 10, 12),
            eye=(-.6, .2, .56, -100, 60), feet=((0, 0, 0), (0, 0, 3)))
keys = (
    key(0, "guard"),
    held(2, "strike", **DEEP | dict(height=6.5, blade=(144, -4))),
    *swing(4, 6, DEEP, TALL, via=(40, -30), parts=4, past=.04, brake=2.5,
           mid=dict(hand=(-50, 30, 40), eye=(.1, -.3, .88, 0, 20))),
    key(15, "guard"),
)
move = Move(keys, live=(4, 6), leave=8.5, versions={
    "landed": Motion((0, .25), over=(3.5, 6), plants=(
        ("right_toe", 0, 6, "pivot"), ("right_toe", 11, 15),
        ("left_toe", 0, .5), ("left_toe", 2, 3.5), ("left_toe", 5.5, 15))),
})
