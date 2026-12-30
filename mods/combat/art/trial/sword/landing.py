"""Landed 1. The knees take the landing at once, deep and wide, the blade out low on the
right. The body uncoils into a cut that climbs to the left."""
from kit import Motion, Move, full, held, key, swing

DEEP = full(height=4.8, twist=72, lean=30, bank=14, shift=(-1.5, 0), head=(-22, 0),
            hand=(70, 66, 16), blade=(112, -4), free=(-60, 60, 0, 30),
            eye=(.85, -.6, .5, 100, -4), feet=((-3, 0, -1), (2, 0, 2)))
TALL = full(height=11.4, twist=-72, lean=-12, bank=-12, shift=(1.5, 1), head=(18, -8),
            hand=(-60, -12, 46), blade=(-128, 48), free=(-140, 20, 10, 8),
            eye=(-.7, -.5, .6, -70, 30), feet=((-3, 0, -1), (2, 0, 4)))
keys = (
    key(0, "guard"),
    held(1.25, "strike", **DEEP | dict(height=5.2, blade=(106, 0))),
    *swing(3.5, 5.5, DEEP, TALL, via=(0, 16), parts=8, past=.04, brake=2.5,
           mid=dict(hand=(0, 40, 36), eye=(.1, -.55, .78, -20, 14))),
    key(14, "guard"),
)
move = Move(keys, markers={"blend_end": 1.25}, live=(4, 5.5), leave=7.75, versions={
    "landed": Motion((0, .25), over=(3.5, 5.5), plants=(
        ("right_toe", 1.25, 5, "pivot"), ("right_toe", 11, 14),
        ("left_toe", 1.25, 3.5), ("left_toe", 5.25, 14))),
})
