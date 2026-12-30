"""Step 2. Waist-high back cut from left to right. The chest is thrown open, both arms wide."""
from kit import Motion, Move, full, held, key, swing

COIL = full(height=7.6, twist=-80, lean=18, bank=-16, shift=(2.5, 0), head=(22, 2),
            hand=(-70, 44, 44), blade=(-140, 8), free=(30, 30, -20, 40),
            eye=(-.85, -.3, .55, -110, 10), feet=((0, 0, 0), (0, 0, 0)))
OPEN = full(height=11.6, twist=72, lean=-10, bank=12, shift=(-2, 1), head=(-16, -4),
            hand=(80, 30, 12), blade=(150, 40), free=(-100, 0, 0, 6),
            eye=(.7, -.45, .6, 80, 16), feet=((-4, 0, 2), (0, 0, 0)))
keys = (
    key(0, "guard"),
    held(2.5, "strike", **COIL | dict(twist=-72, blade=(-134, 12))),
    *swing(4.5, 6.5, COIL, OPEN, via=(0, 6), parts=8, past=.08, brake=2,
           mid=dict(hand=(8, 58, 34), eye=(-.1, -.5, .78, 20, 12))),
    key(16, "guard"),
)
move = Move(keys, live=(4.5, 6.5), leave=9, versions={
    "still": Motion((0, .15), over=(3, 6), plants=(
        ("left_toe", 0, 16, "pivot"), ("right_toe", 0, 3), ("right_toe", 5.5, 10),
        ("right_toe", 14, 16))),
})
