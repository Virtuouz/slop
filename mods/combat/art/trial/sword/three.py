"""Step 3. Up on the toes, then the long overhead. The blade buries to knee height."""
from kit import Motion, Move, full, held, off, peak, rest, swing, trail

# The arm comes over at full stretch and ends reaching down ahead: the shoulder buries the
# blade, not the elbow.
OVER = (-12, -16, 26)
SUNK = (-12, 40, 12)
HUNG = full(height=12, twist=56, lean=-22, bank=8, shift=(-.5, -2.5), head=(-12, -12),
            hand=(20, -60, 60), blade=(166, -24),
            free=off((-14, -62, 0, 30), (-60, 60, 10, 28), (-50, 50, 10, 38),
                     # Low and ahead, a counterweight to the blade behind: never a guard.
                     firm=(-34, 36, 0, 16)),
            eye=(.5, .7, .4, 10, 120), feet=((0, 0, 0), (-1, 0, -3)))
DEEP = full(height=6.5, twist=-45, lean=50, bank=-8, shift=(.5, 3), head=(8, 8),
            hand=SUNK, blade=trail(SUNK, (0, 30), 24),
            free=off((-160, -34, 10, 8), (-160, 46, 0, 16), (-165, 40, 0, 24)),
            eye=(.3, -.62, .7, -14, -2), feet=((0, 0, 0), (2, 0, 5)))
keys = (
    rest(0),
    held(5, "strike", **HUNG | dict(height=11.6, lean=-10, twist=40, blade=(166, -10))),
    *swing(8, 10.5, HUNG, DEEP, via=trail(OVER, (20, 80), 20), parts=10, past=.04, brake=2.5,
           mid=peak((-90, 32, 0, 44)) | dict(hand=OVER, eye=(.34, -.3, .8, -10, 40))),
    rest(22),
)
move = Move(keys, live=(8.75, 10.5), leave=13.5, versions={
    "still": Motion((0, .25), over=(7.5, 10), plants=(
        ("right_toe", 0, 10.5, "pivot"), ("right_toe", 16, 22),
        ("left_toe", 0, 2), ("left_toe", 9.5, 22))),
})
