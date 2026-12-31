"""Crouch 3. On one knee the whole body turns once, fast, with the blade held low and wide.

Drawn turning right and played mirrored: it enters from the right, sweeps to the left and
ends there, coiled low and still, ready to spring."""
from kit import Move, full, held, off, peak, rest, spin, swing, trail

KNEE = ((-1, 0, 4), (1, 0, -5))
LOWER = dict(height=4.6, lean=24, shift=(0, 0), feet=KNEE)
# The turn throws the arm out low and wide. The blade trails it, tipped down.
REACH = (6, 46, 12)
OUT = (72, 46, 10)
COIL = full(twist=-30, bank=-8, head=(20, -4), hand=(-72, 38, 30), blade=(-140, -8),
            free=off((70, 40, -30, 80), (-60, 70, 10, 34), (-70, 54, 10, 38)),
            eye=(-.9, -.6, .5, -100, 0), **LOWER)
WIDE = full(twist=44, bank=8, head=(-14, -4), hand=OUT, blade=trail(OUT, (0, -16), 18),
            free=off((-100, 10, 0, 8), (-130, 54, 0, 18), (-150, 44, 0, 26)),
            eye=(.6, -.62, .7, 84, 2), **LOWER)
SPRING = WIDE | dict(height=4.2, lean=34, twist=56, blade=trail(OUT, (20, -18), 6),
                     free=off((-60, 60, 0, 40), (-80, 68, 0, 28), (-90, 58, 0, 36)))
keys = (
    rest(0),
    held(1.5, "strike", **COIL),
    *swing(4.5, 6.5, COIL, WIDE, via=trail(REACH, (-70, -16), 22), parts=8,
           mid=peak((-92, 30, 0, 46)) | dict(hand=REACH, eye=(-.15, -.6, .8, 24, 4))),
    held(8, "settle", **SPRING),
    held(10.5, "settle", **SPRING),
    rest(18),
)
move = Move(keys, live=(5, 6.5), leave=8.5, versions={"crouch": spin(tuck=.5, reverse=True)})
