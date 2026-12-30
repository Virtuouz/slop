"""Back 1. The body skips back first. The point scoops up under the chin to cover the exit."""
from kit import Motion, Move, full, held, rest, swing

DIP = full(height=7.4, twist=56, lean=22, bank=8, shift=(0, 0), head=(-14, 4),
           hand=(10, 55, 40), blade=(150, -12), free=(-80, 64, 10, 28),
           eye=(.85, -.6, .4, 120, -20), feet=((0, 2, -2), (0, 0, 0)))
FLICK = full(height=11.6, twist=-40, lean=-20, bank=-6, shift=(0, -2), head=(10, -8),
             hand=(-4, 8, 16), blade=(-8, 44), free=(-150, 50, 0, 18),
             eye=(.45, -.45, .7, -6, 60), feet=((0, 0, -2), (0, 0, 1)))
keys = (
    rest(0),
    held(2.5, "strike", **DIP),
    *swing(4.5, 6, DIP, FLICK, via=(80, -30), parts=6, past=.08, brake=2,
           mid=dict(hand=(-10, 26, 44), eye=(.4, -.6, .75, 0, 4))),
    rest(14),
)
move = Move(keys, live=(4.5, 6), leave=8.5, versions={
    "back": Motion((0, -.6), over=(.5, 4.5), plants=(
        ("left_toe", 0, 1), ("left_toe", 5, 14), ("right_toe", 0, .5), ("right_toe", 4, 14))),
})
