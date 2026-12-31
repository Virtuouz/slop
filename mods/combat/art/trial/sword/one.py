"""Step 1. Down the diagonal from the right shoulder. The hips snap and the point ends low left.

Still plants and takes the weapon's own step. Forward is the skipping lunge: the same cut
lands with the lead foot, the rear leg straight behind."""
from kit import Motion, Move, full, held, home, off, peak, rest, swing, trail

HIGH = full(height=11.6, twist=76, lean=-14, bank=10, shift=(-1.5, -2.5), head=(-18, -6),
            hand=(70, -52, 80), blade=(152, 28),
            free=off((-30, 40, -10, 12), (-80, 62, 10, 26), (-60, 52, 10, 36)),
            eye=(.85, .1, .5, 70, 50), feet=((0, 0, 0), (0, 1, -2.5)))
# The arm goes out to the target and on across the body. The blade stays square to it.
REACH = (-22, 10, 12)
SWEPT = (-40, 44, 14)
LOW = full(height=7, twist=-80, lean=32, bank=-20, shift=(3, 2), head=(22, 6),
           hand=SWEPT, blade=trail(SWEPT, (-60, -4), 24),
           free=off((-150, -12, 10, 8), (-150, 48, 0, 18), (-150, 44, 0, 26)),
           eye=(-.55, -.6, .7, -80, 4), feet=((0, 0, 0), (3, 0, 5)))
keys = (
    rest(0),
    held(3, "strike", **HIGH | dict(height=11.2, twist=68, blade=(146, 34))),
    *swing(5, 7.5, HIGH, LOW, via=(45, 60), parts=10, past=.06, brake=2,
           mid=peak((-95, 30, 0, 46)) | dict(hand=REACH, eye=(.2, -.5, .75, -30, 18))),
    home(13, LOW),
    rest(18),
)
# The skip: the rear foot throws the body, the lead foot lands with the edge, and the
# empty arm drags straight behind.
DRAG = peak((-172, 40, 0, 22))
SKIP = {3: dict(height=10.5, lean=2, shift=(-1, 1), feet=((0, 0, 0), (0, 3, 3))),
        5: dict(height=11.6, lean=4, shift=(-1, 2), feet=((0, 2, -4), (1, 2.5, 6))),
        7.5: dict(height=7.8, lean=40, shift=(2, 3), feet=((0, 1.5, -6), (3, 0, 6)), **DRAG),
        9.5: dict(height=7.6, lean=42, shift=(2, 3), feet=((0, 0, -6), (3, 0, 6)), **DRAG)}
move = Move(keys, live=(5.5, 7.5), leave=10, versions={
    "still": Motion((0, .2), over=(4, 7), plants=(
        ("right_toe", 0, 7.5, "pivot"), ("right_toe", 13, 18),
        ("left_toe", 0, 1), ("left_toe", 6.5, 18))),
    "forward": Motion((0, .8), over=(1, 5.5), edits=SKIP, plants=(
        ("right_toe", 0, 1.5), ("right_toe", 14, 18),
        ("left_toe", 0, 1), ("left_toe", 5.5, 18))),
})
