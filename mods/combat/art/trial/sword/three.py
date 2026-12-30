"""Step 3. Up on the toes, then the long overhead. The blade buries to knee height."""
from kit import Motion, Move, full, held, key, swing

HUNG = full(height=12, twist=50, lean=-18, bank=6, shift=(-.5, -2), head=(-8, -10),
            hand=(20, -60, 60), blade=(166, -24), free=(-14, -62, 0, 30),
            eye=(.5, .7, .4, 10, 120), feet=((0, 0, 0), (-1, 0, -3)))
DEEP = full(height=6.5, twist=-45, lean=50, bank=-8, shift=(.5, 3), head=(8, 8),
            hand=(40, 60, 30), blade=(-8, -4), free=(-160, -34, 10, 8),
            eye=(.3, -.62, .7, -14, -2), feet=((0, 0, 0), (2, 0, 5)))
keys = (
    key(0, "guard"),
    held(5, "strike", **HUNG | dict(height=11.6, lean=-10, twist=40, blade=(166, -10))),
    *swing(8, 10.5, HUNG, DEEP, via=(40, 76), parts=10, past=.04, brake=2.5,
           mid=dict(hand=(0, 0, 26), eye=(.34, -.3, .8, -10, 40))),
    key(22, "guard"),
)
move = Move(keys, live=(8.75, 10.5), leave=13.5, versions={
    "still": Motion((0, .25), over=(7.5, 10), plants=(
        ("right_toe", 0, 10.5, "pivot"), ("right_toe", 16, 22),
        ("left_toe", 0, 2), ("left_toe", 9.5, 22))),
})
