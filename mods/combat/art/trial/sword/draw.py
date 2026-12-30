"""Heavy from a crouch. Coiled to the floor, then one cut drawn from the heel to the sky
that pulls the fighter off the ground after it."""
from kit import Motion, Move, full, held, key, swing

COIL = full(height=4.8, twist=70, lean=36, bank=12, shift=(-1, 0), head=(-20, 4),
            hand=(40, 64, 20), blade=(130, -20), free=(-50, 70, 0, 20),
            eye=(.85, -.62, .4, 130, -16), feet=((-2, 0, -2), (2, 0, 3)))
SKY = full(height=14.5, twist=-50, lean=-20, bank=-6, shift=(0, 1), head=(12, -14),
           hand=(-20, -40, 30), blade=(-40, 70), free=(-120, 50, 10, 8),
           eye=(.5, .5, .5, 20, 110), feet=((0, 4, -3), (1, 2.5, 2)))
keys = (
    key(0, "guard"),
    held(2.5, "strike", **COIL | dict(height=5.4, blade=(124, -14))),
    *swing(5.5, 8, COIL, SKY, via=(50, 10), parts=10, past=.04, brake=2,
           mid=dict(hand=(20, 20, 34), eye=(.4, -.5, .78, -6, 30))),
    key(20, "guard"),
)
move = Move(keys, live=(6, 8), leave=11, versions={
    "crouch": Motion((0, .2), over=(5.5, 8), plants=(
        ("right_toe", 2.5, 6), ("right_toe", 14, 20), ("left_toe", 2.5, 6), ("left_toe", 13, 20))),
})
