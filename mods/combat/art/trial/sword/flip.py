"""Heavy in the air. A front flip tucked tight as a fist, the blade hidden along the back.
It opens in the last quarter and the fighter lands already cutting down."""
from kit import Move, flip, full, held, off, rest, swing, trail

# The arm comes over at full stretch and ends reaching down ahead: the shoulder buries the
# blade, not the elbow.
OVER = (6, -10, 36)
SUNK = (-12, 40, 12)
BALL = full(height=13, twist=20, lean=38, bank=0, shift=(0, 0), head=(0, 16),
            hand=(30, 66, 70), blade=(168, 6),
            free=off((-20, 40, 30, 110), (-30, 56, 20, 70), (-30, 56, 20, 70)),
            eye=(.85, -.5, .4, 120, 10), feet=((0, 8, 5), (0, 9, 3)))
OPEN = full(height=6.5, twist=-40, lean=44, bank=-8, shift=(0, 0), head=(8, 8),
            hand=SUNK, blade=trail(SUNK, (0, 30), 24),
            free=off((-160, -34, 10, 8), (-160, 46, 0, 16), (-165, 40, 0, 24)),
            eye=(.3, -.62, .7, -14, -2), feet=((-1, 0, -3), (2, 0, 4)))
keys = (
    rest(0),
    held(1.5, "strike", **BALL | dict(lean=30)),
    *swing(5, 7, BALL, OPEN, via=(60, 70), parts=8, past=.04, brake=2.5,
           mid=dict(hand=OVER, eye=(.34, -.3, .8, -10, 40))),
    rest(16),
)
move = Move(keys, live=(5.5, 7), leave=9.5, versions={"air": flip(tuck=.5)},
            off=((0.25, 7.25, "tucked flip: the arm wraps the knees to close the ball"),))
