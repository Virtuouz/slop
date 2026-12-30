"""Crouch 3. On one knee the whole body turns once with the blade held level over the floor.

It ends where it began, coiled on the left and low, ready to spring."""
from kit import Move, full, held, key, spin, swing

KNEE = ((-1, 0, 4), (1, 0, -5))
LOWER = dict(height=5.5, lean=30, shift=(0, 0), feet=KNEE)
COIL = full(twist=-40, bank=-8, head=(16, -4), hand=(-30, 72, 40), blade=(-118, -8),
            free=(-80, 40, 0, 60), eye=(-.6, -.5, .6, -110, -6), **LOWER)
WIDE = full(twist=30, bank=6, head=(-10, -4), hand=(40, 74, 16), blade=(84, -8),
            free=(-100, 30, 0, 10), eye=(.6, -.5, .7, 80, -6), **LOWER)
keys = (
    key(0, "guard"),
    held(2.5, "strike", **COIL),
    *swing(6, 8.5, COIL, WIDE, via=(0, -8), parts=5,
           mid=dict(eye=(.1, -.5, .9, 0, -6))),
    held(12, "settle", **COIL | dict(height=5, lean=34)),
    key(20, "guard"),
)
move = Move(keys, live=(6.5, 8.5), leave=12, versions={"crouch": spin(tuck=.5)})
