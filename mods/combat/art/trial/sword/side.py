"""Side 1. A skip off the line to the left, the blade trailing behind, then across the flank."""
from kit import Motion, Move, full, held, key, swing

TRAIL = full(height=11.2, twist=64, lean=10, bank=-16, shift=(2, 0), head=(-20, 0),
             hand=(92, 44, 14), blade=(182, -8), free=(-70, 30, -10, 40),
             eye=(.74, -.4, .4, 150, -6), feet=((0, 1, 0), (1, 1, 0)))
ACROSS = full(height=7.8, twist=-60, lean=24, bank=-12, shift=(.5, 1), head=(16, 2),
              hand=(-40, 70, 35), blade=(-96, 2), free=(-170, 0, 10, 10),
              eye=(-.4, -.5, .76, -90, 4), feet=((-1, 0, -1), (1, 0, 2)))
keys = (
    key(0, "guard"),
    held(3, "strike", **TRAIL),
    *swing(5, 7, TRAIL, ACROSS, via=(90, 0), parts=4, past=.06, brake=2,
           mid=dict(hand=(34, 60, 24), eye=(.3, -.4, .86, 20, 4))),
    key(16, "guard"),
)
move = Move(keys, live=(5, 7), leave=9.5, versions={
    "left": Motion((.8, 0), over=(.5, 5), plants=(
        ("right_toe", 0, 1), ("right_heel", 7, 11), ("right_toe", 14, 16), ("left_toe", 0, .5), ("left_heel", 5, 11),
        ("left_toe", 14, 16))),
})
