"""Landed 1. The knees take the landing at once, deep and wide, the blade out low on the
right. The body uncoils into a cut that climbs to the left."""
from kit import Motion, Move, full, held, home, off, peak, rest, swing, trail

# The arm hangs out wide behind the landing, sweeps up through the target at full stretch
# and ends high across. The blade trails it, square to the arm.
BACK = (96, 52, 12)
REACH = (-12, 22, 12)
HIGH = (-66, -24, 18)
DEEP = full(height=4.8, twist=72, lean=30, bank=14, shift=(-1.5, 0), head=(-22, 0),
            hand=BACK, blade=trail(BACK, (150, -10), -10),
            free=off((-60, 60, 0, 30), (-70, 66, 0, 26), (-85, 42, 0, 40)),
            eye=(.85, -.6, .5, 100, -4), feet=((-3, 0, -1), (2, 0, 2)))
TALL = full(height=11.4, twist=-72, lean=-12, bank=-12, shift=(1.5, 1), head=(18, -8),
            hand=HIGH, blade=trail(HIGH, (-20, 50), 14),
            free=off((-140, 20, 10, 8), (-150, 50, 0, 18), (-150, 44, 0, 26)),
            eye=(-.8, -.64, .55, -70, 30), feet=((-3, 0, -1), (2, 0, 4)))
keys = (
    rest(0),
    held(1.25, "strike", **DEEP | dict(height=5.2, blade=trail(BACK, (144, -6), -10))),
    *swing(3.5, 5.5, DEEP, TALL, via=trail(REACH, (70, -10), 24), parts=8, past=.04, brake=2.5,
           mid=peak((-100, 30, 0, 46)) | dict(hand=REACH, eye=(.1, -.55, .78, -20, 14))),
    home(10.5, TALL),
    rest(14),
)
move = Move(keys, markers={"blend_end": 1.25}, live=(4, 5.5), leave=7.75, versions={
    "landed": Motion((0, .25), over=(3.5, 5.5), plants=(
        ("right_toe", 1.25, 5, "pivot"), ("right_toe", 11, 14),
        ("left_toe", 1.25, 3.5), ("left_toe", 5.25, 14))),
})
