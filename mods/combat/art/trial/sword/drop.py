"""Rising 3 and every fall. The blade is behind the head at once, the body arched, the heels
drawn up behind. The blade comes down first and the boots follow it."""
from kit import Motion, Move, full, held, off, peak, rest, swing, trail

# The arm comes over at full stretch and ends reaching down ahead: the shoulder buries the
# blade, not the elbow.
OVER = (-12, -16, 26)
SUNK = (-12, 40, 12)
HUNG = full(height=14, twist=50, lean=-26, bank=6, shift=(0, 0), head=(-8, -12),
            hand=(20, -60, 60), blade=(166, -24),
            free=off((-80, -30, 0, 10), (-70, 62, 10, 28), (-50, 50, 10, 38)),
            eye=(.5, .7, .4, 10, 120), feet=((0, 7, -5), (0, 8.5, -3)))
DOWN = full(height=6.5, twist=-45, lean=42, bank=-8, shift=(0, 0), head=(8, 8),
            hand=SUNK, blade=trail(SUNK, (0, 30), 24),
            free=off((-160, -34, 10, 8), (-160, 46, 0, 16), (-165, 40, 0, 24)),
            eye=(.3, -.62, .7, -14, -2), feet=((-1, 0, -3), (2, 0, 4)))
keys = (
    rest(0),
    held(1.5, "strike", **HUNG | dict(lean=-18, twist=40, blade=(166, -10))),
    *swing(3, 5.25, HUNG, DOWN, via=trail(OVER, (20, 80), 20), parts=9, past=.04, brake=2.25,
           mid=peak((-90, 32, 0, 44)) | dict(hand=OVER, eye=(.34, -.3, .8, -10, 40))),
    rest(14),
)
move = Move(keys, live=(3.5, 5.25), leave=7.5, versions={"air": Motion(tuck=.5)})
