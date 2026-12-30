"""Step 2. Waist-high back cut from left to right. The chest is thrown open, both arms wide."""
from kit import Motion, Move, full, held, key, swing

COIL = full(height=7.6, twist=-66, lean=16, bank=-10, shift=(1.5, 0), head=(16, 2),
            hand=(-50, 50, 62), blade=(-112, 4), free=(-60, 30, -30, 80),
            eye=(-.5, -.3, .62, -100, 10), feet=((0, 0, 0), (0, 0, 0)))
OPEN = full(height=11.6, twist=58, lean=-8, bank=10, shift=(-1.5, 1), head=(-12, -4),
            hand=(80, 30, 12), blade=(150, 40), free=(-96, 6, 0, 8),
            eye=(.72, -.2, .6, 96, 30), feet=((-3, 0, 3), (0, 0, 0)))
keys = (
    key(0, "guard"),
    held(2.5, "strike", **COIL | dict(twist=-60, blade=(-106, 8))),
    *swing(4.5, 6.5, COIL, OPEN, via=(0, 6), parts=4, past=.08, brake=2,
           mid=dict(hand=(8, 58, 34), eye=(.1, -.34, .88, 0, 10))),
    key(16, "guard"),
)
move = Move(keys, live=(4.5, 6.5), leave=9, versions={
    "still": Motion((0, .15), over=(3, 6), plants=(
        ("left_toe", 0, 16, "pivot"), ("right_toe", 0, 3), ("right_toe", 5.5, 10),
        ("right_toe", 14, 16))),
})
