"""Heavy from a crouch. Coiled to the floor, then one cut drawn from the heel to the sky
that pulls the fighter off the ground after it."""
from kit import Motion, Move, full, held, off, peak, rest, swing, trail

# The arm starts stretched to the floor, drags the blade up through the target at full
# reach and only then folds to throw the point at the sky.
LOW = (62, 50, 14)
REACH = (-20, 18, 12)
UP = (-58, -14, 16)
COIL = full(height=4.8, twist=70, lean=36, bank=12, shift=(-1, 0), head=(-20, 4),
            hand=LOW, blade=trail(LOW, (150, -10), -10),
            free=off((-50, 70, 0, 20), (-60, 72, 0, 24), (-70, 58, 0, 38)),
            eye=(.85, -.62, .4, 130, -16), feet=((-2, 0, -2), (2, 0, 3)))
SKY = full(height=14.5, twist=-50, lean=-20, bank=-6, shift=(0, 1), head=(12, -14),
           hand=UP, blade=trail(UP, (0, 80), 10),
           free=off((-120, 50, 10, 8), (-150, 52, 0, 18), (-150, 46, 0, 24),
                    # Thrown back and out against the rising blade.
                    firm=(-150, 16, 0, 12)),
           eye=(.5, .5, .5, 20, 110), feet=((0, 4, -3), (1, 2.5, 2)))
keys = (
    rest(0),
    held(2.5, "strike", **COIL | dict(height=5.4, blade=trail(LOW, (144, -6), -10))),
    *swing(5.5, 8, COIL, SKY, via=trail(REACH, (60, -30), 24), parts=10, past=.04, brake=2,
           mid=peak((-95, 30, 0, 46)) | dict(hand=REACH, eye=(.4, -.5, .78, -6, 30))),
    rest(20),
)
move = Move(keys, live=(6, 8), leave=11, versions={
    "crouch": Motion((0, .2), over=(5.5, 8), plants=(
        ("right_toe", 2.5, 6), ("right_toe", 14, 20), ("left_toe", 2.5, 6), ("left_toe", 13, 20))),
})
