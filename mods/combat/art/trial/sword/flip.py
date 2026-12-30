"""Heavy in the air. A front flip tucked tight as a fist, the blade hidden along the back.
It opens in the last quarter and the fighter lands already cutting down."""
from kit import Move, flip, full, held, rest, swing

BALL = full(height=13, twist=20, lean=38, bank=0, shift=(0, 0), head=(0, 16),
            hand=(30, 66, 70), blade=(168, 6), free=(-30, 56, 20, 70),
            eye=(.85, -.5, .4, 120, 10), feet=((0, 8, 5), (0, 9, 3)))
OPEN = full(height=6.5, twist=-40, lean=44, bank=-8, shift=(0, 0), head=(8, 8),
            hand=(40, 60, 30), blade=(-8, -10), free=(-160, 46, 0, 16),
            eye=(.3, -.62, .7, -14, -2), feet=((-1, 0, -3), (2, 0, 4)))
keys = (
    rest(0),
    held(1.5, "strike", **BALL | dict(lean=30)),
    *swing(5, 7, BALL, OPEN, via=(60, 70), parts=8, past=.04, brake=2.5,
           mid=dict(hand=(10, -10, 40), eye=(.34, -.3, .8, -10, 40))),
    rest(16),
)
move = Move(keys, live=(5.5, 7), leave=9.5, versions={"air": flip(tuck=.5)},
            off=((0.25, 6.25, "tucked flip: the arm wraps the knees to close the ball"),))
