"""Crouch 3. On one knee the whole body turns once, fast, with the blade held low and wide.

Drawn turning right and played mirrored: it enters from the right, sweeps to the left and
ends there, coiled low and still, ready to spring."""
from kit import Move, full, held, key, spin, swing

KNEE = ((-1, 0, 4), (1, 0, -5))
LOWER = dict(height=4.6, lean=24, shift=(0, 0), feet=KNEE)
COIL = full(twist=-30, bank=-8, head=(20, -4), hand=(-60, 70, 14), blade=(-80, -4),
            free=(70, 40, -30, 80), eye=(-.9, -.6, .5, -100, 0), **LOWER)
WIDE = full(twist=44, bank=8, head=(-14, -4), hand=(50, 70, 12), blade=(100, -4),
            free=(-100, 10, 0, 8), eye=(.6, -.62, .7, 84, 2), **LOWER)
SPRING = WIDE | dict(height=4.2, lean=34, twist=56, blade=(112, -8), free=(-60, 60, 0, 40))
keys = (
    key(0, "guard"),
    held(1.5, "strike", **COIL),
    *swing(4.5, 6.5, COIL, WIDE, via=(10, -4), parts=8,
           mid=dict(eye=(-.15, -.6, .8, 24, 4))),
    held(8, "settle", **SPRING),
    held(10.5, "settle", **SPRING),
    key(18, "guard"),
)
move = Move(keys, live=(5, 6.5), leave=8.5, versions={"crouch": spin(tuck=.5, reverse=True)})
