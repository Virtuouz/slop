"""Back 1. The body skips back first. Then the point scoops up from the floor in front to
under the chin, at full stretch, to cover the exit."""
from kit import Motion, Move, full, held, off, peak, rest, swing

DIP = full(height=7.2, twist=40, lean=26, bank=6, shift=(0, 1), head=(-8, 6),
           hand=(34, 50, 40), blade=(-10, -36),
           free=off((-30, 30, -20, 50), (-110, 64, 0, 26), (-70, 52, 10, 36)),
           eye=(.6, -.7, .5, 20, -40), feet=((0, 2, -2), (0, 0, 0)))
FLICK = full(height=10.6, twist=-30, lean=8, bank=-4, shift=(0, 2.5), head=(8, -8),
             hand=(-10, 22, 10), blade=(-18, 50),
             free=off((-130, 30, 10, 10), (-150, 52, 0, 18), (-150, 44, 0, 26)),
             eye=(.4, -.5, .75, -6, 60), feet=((0, 0, -3), (0, 0, 2)))
keys = (
    rest(0),
    held(2.5, "strike", **DIP),
    *swing(4.5, 6, DIP, FLICK, via=(-18, 0), parts=6, past=.08, brake=2,
           mid=peak((-95, 34, 0, 44)) | dict(hand=(6, 30, 10), eye=(.4, -.6, .75, 0, 4))),
    rest(14),
)
move = Move(keys, live=(4.5, 6), leave=8.5, versions={
    "back": Motion((0, -.5), over=(.5, 4.5), plants=(
        ("left_toe", 0, 1), ("left_toe", 5, 14), ("right_toe", 0, .5), ("right_toe", 4, 14))),
})
