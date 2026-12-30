"""Rising 3 and every fall. The blade is behind the head at once, the body arched, the heels
drawn up behind. The blade comes down first and the boots follow it."""
from kit import Motion, Move, full, held, key, swing

HUNG = full(height=14, twist=50, lean=-26, bank=6, shift=(0, 0), head=(-8, -12),
            hand=(20, -60, 60), blade=(166, -24), free=(-80, -30, 0, 10),
            eye=(.5, .7, .4, 10, 120), feet=((0, 7, -5), (0, 8.5, -3)))
DOWN = full(height=10.5, twist=-45, lean=42, bank=-8, shift=(0, 0), head=(8, 8),
            hand=(40, 60, 30), blade=(-8, -10), free=(-160, -34, 10, 8),
            eye=(.3, -.62, .7, -14, -2), feet=((0, 5, -3), (1, 6, 1)))
keys = (
    key(0, "guard"),
    held(1.5, "strike", **HUNG | dict(lean=-18, twist=40, blade=(166, -10))),
    *swing(3, 5.25, HUNG, DOWN, via=(55, 70), parts=9, past=.04, brake=2.25,
           mid=dict(hand=(0, 0, 26), eye=(.34, -.3, .8, -10, 40))),
    key(14, "guard"),
)
move = Move(keys, live=(3.5, 5.25), leave=7.5, versions={"air": Motion(tuck=.5)})
