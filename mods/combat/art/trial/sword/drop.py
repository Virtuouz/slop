"""Rising 3 and every fall. At the top of the hop the blade hangs behind the head, the body
arched and the knees drawn up. Blade and boots come down together."""
from kit import Motion, Move, full, held, key, swing

HUNG = full(height=12, twist=30, lean=-24, bank=0, shift=(0, 0), head=(0, -12),
            hand=(20, -60, 60), blade=(166, -24), free=(-14, -62, 0, 36),
            eye=(.3, .5, .4, 0, 150), feet=((0, 6, -4), (0, 7.5, -1)))
DOWN = full(height=10.5, twist=-30, lean=38, bank=-4, shift=(0, 0), head=(4, 8),
            hand=(40, 68, 30), blade=(-8, -20), free=(-168, -24, 10, 12),
            eye=(.2, -.56, .7, -8, -30), feet=((0, 1.5, 1), (1, 2.5, 5)))
keys = (
    key(0, "guard"),
    held(3, "strike", **HUNG | dict(lean=-18, blade=(166, -10))),
    *swing(5, 7.5, HUNG, DOWN, via=(40, 76), parts=10, past=.05, brake=2.5,
           mid=dict(hand=(0, 0, 26), eye=(.2, -.1, .86, -4, 60))),
    key(17, "guard"),
)
move = Move(keys, live=(5.5, 7.5), leave=10, versions={"air": Motion(tuck=.5)})
