"""Step 1. Down the diagonal from the right shoulder. The hips snap and the point ends low left.

Still plants and takes the weapon's own step. Forward is the skipping lunge: the same cut
lands with the lead foot, the rear leg straight behind."""
from kit import Motion, Move, full, held, key, swing

HIGH = full(height=11.6, twist=76, lean=-14, bank=10, shift=(-1.5, -2.5), head=(-18, -6),
            hand=(70, -52, 80), blade=(152, 28), free=(-30, 40, -10, 12),
            eye=(.85, .1, .5, 70, 50), feet=((0, 0, 0), (0, 1, -2.5)))
LOW = full(height=7.4, twist=-76, lean=30, bank=-20, shift=(2.5, 1.5), head=(18, 4),
           hand=(-55, 64, 22), blade=(-100, -4), free=(-150, -12, 10, 8),
           eye=(-.55, -.6, .7, -80, 4), feet=((0, 0, 0), (3, 0, 5)))
keys = (
    key(0, "guard"),
    held(3, "strike", **HIGH | dict(height=11.2, twist=68, blade=(146, 34))),
    *swing(5, 7.5, HIGH, LOW, via=(5, 20), parts=10, past=.06, brake=2,
           mid=dict(hand=(10, 55, 25), eye=(.2, -.5, .75, -30, 18))),
    key(18, "guard"),
)
# The skip: the rear foot throws the body, the lead foot lands with the edge.
SKIP = {3: dict(height=10.5, lean=2, shift=(-1, 1), feet=((0, 0, 0), (0, 3, 3))),
        5: dict(height=11.6, lean=4, shift=(-1, 2), feet=((0, 2, -4), (1, 2.5, 6))),
        7.5: dict(height=7.8, lean=40, shift=(2, 3), feet=((0, 1.5, -6), (3, 0, 6))),
        9.5: dict(height=7.6, lean=42, shift=(2, 3), feet=((0, 0, -6), (3, 0, 6)))}
move = Move(keys, live=(5.5, 7.5), leave=10, versions={
    "still": Motion((0, .2), over=(4, 7), plants=(
        ("right_toe", 0, 7.5, "pivot"), ("right_toe", 13, 18),
        ("left_toe", 0, 1), ("left_toe", 6.5, 18))),
    "forward": Motion((0, .8), over=(1, 5.5), edits=SKIP, plants=(
        ("right_toe", 0, 1.5), ("right_toe", 14, 18),
        ("left_toe", 0, 1), ("left_toe", 5.5, 18))),
})
