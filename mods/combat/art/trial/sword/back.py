"""Back 1. The body skips back first. The point scoops up under the chin to cover the exit."""
from kit import Motion, Move, full, held, key, swing

DIP = full(height=7.6, twist=44, lean=20, bank=6, shift=(0, 0), head=(-10, 4),
           hand=(40, 66, 24), blade=(156, -28), free=(-30, 30, -20, 60),
           eye=(.6, -.6, .4, 120, -30), feet=((0, 2, -2), (0, 0, 0)))
FLICK = full(height=11.6, twist=-30, lean=-18, bank=-4, shift=(0, -2), head=(8, -8),
             hand=(-10, -20, 36), blade=(-14, 74), free=(-130, 46, 10, 14),
             eye=(.1, .0, .8, -10, 80), feet=((0, 0, -2), (0, 0, 1)))
keys = (
    key(0, "guard"),
    held(2.5, "strike", **DIP),
    *swing(4.5, 6, DIP, FLICK, via=(30, -34), parts=3, past=.08, brake=2,
           mid=dict(eye=(.3, -.4, .8, 0, 10))),
    key(14, "guard"),
)
move = Move(keys, live=(4.5, 6), leave=8.5, versions={
    "back": Motion((0, -.8), over=(.5, 4.5), plants=(
        ("left_toe", 0, 1), ("left_toe", 5, 14), ("right_toe", 0, .5), ("right_toe", 4, 14))),
})
