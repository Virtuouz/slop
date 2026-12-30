"""Rising 1. Knees tucked, one level turn, the blade a flat disc that opens in its last quarter."""
from kit import Move, full, held, key, spin, swing

TUCK = ((0, 5, 2), (0, 6.5, -1))
COIL = full(height=12, twist=-44, lean=12, bank=0, shift=(0, 0), head=(20, 0),
            hand=(-40, 55, 60), blade=(-96, 2), free=(40, 30, -30, 100),
            eye=(-.66, -.2, .5, -120, 6), feet=TUCK)
FLUNG = full(height=12, twist=40, lean=4, bank=8, shift=(0, 0), head=(-10, 0),
             hand=(70, 52, 18), blade=(150, 2), free=(-100, 10, 0, 10),
             eye=(.6, -.3, .7, 70, 20), feet=((0, 2, -3), (0, 3, 3)))
keys = (
    key(0, "guard"),
    held(2, "strike", **COIL | dict(twist=-36, blade=(-90, 6))),
    *swing(4.5, 6.5, COIL, FLUNG, via=(0, 0), parts=4, past=.05, brake=1.5,
           mid=dict(hand=(20, 72, 30), eye=(.15, -.3, .8, -20, 30))),
    key(14, "guard"),
)
move = Move(keys, live=(4.5, 6.5), leave=8, versions={"rising": spin(tuck=1)})
