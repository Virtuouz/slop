"""Crouch 1. The free hand on the floor, and a shin-high sweep through half a circle around it."""
from kit import Motion, Move, full, held, key, swing

DOWN = dict(height=5.2, lean=44, shift=(1.5, 1), free=(-40, 80, 0, 6),
            feet=((-2, 0, -4), (3, 0, 4)))
BACK = full(twist=64, bank=12, head=(-20, -8), hand=(50, 72, 10), blade=(126, -6),
            eye=(.85, -.62, .5, 110, -4), **DOWN)
ROUND = full(twist=-70, bank=-14, head=(18, -8), hand=(-30, 72, 14), blade=(-96, -4),
             eye=(-.6, -.62, .7, -84, 0), **DOWN)
keys = (
    key(0, "guard"),
    held(2.5, "strike", **BACK | dict(height=5.6, twist=56, blade=(120, -2))),
    *swing(4.5, 6.5, BACK, ROUND, via=(0, -8), parts=8, past=.08, brake=2,
           mid=dict(eye=(.15, -.6, .8, -24, 4))),
    key(16, "guard"),
)
move = Move(keys, live=(4.5, 6.5), leave=9, versions={
    "crouch": Motion(plants=(("right_toe", 1, 4.5), ("right_toe", 8, 16),
                             ("left_toe", 0, .5), ("left_toe", 2.5, 11))),
})
