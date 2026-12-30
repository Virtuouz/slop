"""Crouch 1. The free hand on the floor, and a shin-high sweep through half a circle around it."""
from kit import Motion, Move, full, held, key, swing

DOWN = dict(height=5.5, lean=40, shift=(1, 1), free=(-36, 84, 0, 6),
            feet=((0, 0, 0), (3, 0, 4)))
BACK = full(twist=52, bank=10, head=(-14, -6), hand=(60, 78, 16), blade=(128, -12),
            eye=(.7, -.56, .5, 110, -8), **DOWN)
ROUND = full(twist=-58, bank=-12, head=(14, -6), hand=(-20, 80, 20), blade=(-112, -10),
             eye=(-.5, -.6, .7, -100, -6), **DOWN)
keys = (
    key(0, "guard"),
    held(2.5, "strike", **BACK | dict(height=6, twist=46, blade=(120, -6))),
    *swing(4.5, 6.5, BACK, ROUND, via=(0, -12), parts=4, past=.08, brake=2,
           mid=dict(eye=(.1, -.5, .9, 0, -6))),
    key(16, "guard"),
)
move = Move(keys, live=(4.5, 6.5), leave=9, versions={
    "crouch": Motion(plants=(("right_toe", 0, 16, "pivot"),
                             ("left_toe", 0, .5), ("left_toe", 2.5, 11))),
})
