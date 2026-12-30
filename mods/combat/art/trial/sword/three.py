"""Step 3. Up on the toes, then the long overhead. The blade buries to knee height."""
from kit import Motion, Move, full, held, key, swing

HUNG = full(height=12, twist=30, lean=-16, bank=0, shift=(-.5, -2), head=(0, -10),
            hand=(20, -60, 60), blade=(166, -24), free=(-14, -62, 0, 36),
            eye=(.3, .5, .4, 0, 150), feet=((0, 0, 0), (-1, 0, -3)))
DEEP = full(height=7, twist=-30, lean=46, bank=-4, shift=(.5, 3), head=(4, 8),
            hand=(40, 68, 30), blade=(-8, -20), free=(-168, -24, 10, 12),
            eye=(.2, -.56, .7, -8, -30), feet=((0, 0, 0), (1, 0, 5)))
keys = (
    key(0, "guard"),
    held(5, "strike", **HUNG | dict(height=11.6, lean=-10, blade=(166, -10))),
    *swing(8, 10.5, HUNG, DEEP, via=(40, 76), parts=10, past=.05, brake=2.5,
           mid=dict(hand=(0, 0, 26), eye=(.2, -.1, .86, -4, 60))),
    key(22, "guard"),
)
move = Move(keys, live=(8.5, 10.5), leave=13.5, versions={
    "still": Motion((0, .25), over=(7.5, 10), plants=(
        ("right_toe", 0, 10.5, "pivot"), ("right_toe", 16, 22),
        ("left_toe", 0, 2), ("left_toe", 9.5, 22))),
})
