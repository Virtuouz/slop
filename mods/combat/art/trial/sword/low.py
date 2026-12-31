"""Crouch 1. The free hand on the floor, and a shin-high sweep through half a circle around it."""
from kit import Motion, Move, full, held, home, rest, swing, trail

DOWN = dict(height=5.2, lean=44, shift=(1.5, 1), free=(-40, 80, 0, 12),
            feet=((-2, 0, -4), (3, 0, 4)))
# The arm reaches out low and sweeps the half circle itself. The blade trails it, tipped down
# to the shins.
OUT = (84, 46, 10)
REACH = (-10, 46, 10)
OVER = (-68, 44, 14)
BACK = full(twist=64, bank=12, head=(-20, -8), hand=OUT, blade=trail(OUT, (150, -10), 0),
            eye=(.85, -.62, .5, 110, -4), **DOWN)
ROUND = full(twist=-70, bank=-14, head=(18, -8), hand=OVER, blade=trail(OVER, (10, -20), 16),
             eye=(-.6, -.62, .7, -84, 0), **DOWN)
keys = (
    rest(0),
    held(2.5, "strike", **BACK | dict(height=5.6, twist=56)),
    *swing(4.5, 6.5, BACK, ROUND, via=trail(REACH, (70, -20), 24), parts=8, past=.08, brake=2,
           mid=dict(hand=REACH, eye=(.15, -.6, .8, -24, 4))),
    home(11.5, ROUND),
    rest(16),
)
move = Move(keys, live=(4.5, 6.5), leave=9, versions={
    "crouch": Motion(plants=(("right_toe", 1, 4.5), ("right_toe", 8, 16),
                             ("left_toe", 0, .5), ("left_toe", 2.5, 11))),
})
