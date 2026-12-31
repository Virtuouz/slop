"""Step 2. Waist-high back cut from left to right. The chest is thrown open, both arms wide."""
from kit import Motion, Move, full, held, off, peak, rest, swing, trail

# The arm is wound across the chest, opens through the cut and ends wide on its own side.
# The blade trails it, square to the arm, and crosses the target as the arm reaches.
REACH = (10, 14, 16)
WIDE = (86, 18, 12)
COIL = full(height=7, twist=-80, lean=18, bank=-16, shift=(2.5, 0), head=(22, 2),
            hand=(-78, 12, 62), blade=(-140, 8),
            free=off((30, 30, -20, 40), (-70, 64, 10, 30), (-125, 56, 0, 38)),
            eye=(-.8, -.5, .62, -60, 52), feet=((0, 0, 0), (0, 0, 0)))
OPEN = full(height=10.4, twist=84, lean=-6, bank=16, shift=(-2, 1.5), head=(-26, -2),
            hand=WIDE, blade=trail(WIDE, (0, 30), 16),
            free=off((-100, 0, 0, 6), (-130, 58, 0, 18), (-65, 46, 10, 30)),
            eye=(.6, -.5, .66, 54, 54), feet=((-4, 0, 2), (0, 0, 0)))
keys = (
    rest(0),
    held(2.5, "strike", **COIL | dict(twist=-72, blade=(-134, 12))),
    *swing(4.5, 6.5, COIL, OPEN, via=trail(REACH, (-70, 0), 24), parts=8, past=.08, brake=2,
           mid=peak((-90, 30, 0, 46)) | dict(hand=REACH, eye=(-.05, -.58, .8, -4, 58))),
    rest(16),
)
move = Move(keys, live=(4.5, 6.5), leave=9, versions={
    "still": Motion((0, .15), over=(3, 6), plants=(
        ("left_toe", 0, 16, "pivot"), ("right_toe", 0, 3), ("right_toe", 5.5, 10),
        ("right_toe", 14, 16))),
})
