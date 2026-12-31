"""Rising 1. The knees snap up on the press. One level turn with the blade held out as a
wide disc, which opens across the front in the last quarter.

Drawn turning right and played mirrored, so that the blade is picked up on its own side
and never crosses the chest. Step 2 plays it as drawn, coming back from the left."""
from kit import Move, full, held, off, peak, rest, spin, swing, trail

# The arm is carried level and opens as the turn throws it out: the disc is as wide as the
# whole arm and the blade, which trails square to it.
REACH = (6, 12, 14)
OUT = (72, 14, 10)
COIL = full(height=13.5, twist=-30, lean=10, bank=0, shift=(0, 0), head=(24, 0),
            hand=(-80, 14, 54), blade=(-136, 4),
            free=off((60, 40, -30, 90), (-60, 70, 10, 34), (-70, 54, 10, 38)),
            eye=(-.9, -.3, .5, -100, 6), feet=((0, 7, 3), (0, 8.5, 0)))
FLUNG = full(height=12.5, twist=54, lean=2, bank=10, shift=(0, 0), head=(-14, 0),
             hand=OUT, blade=trail(OUT, (0, 6), 18),
             free=off((-110, -12, 0, 8), (-140, 52, 0, 18), (-150, 44, 0, 26)),
             eye=(.7, -.5, .6, 80, 14), feet=((0, 3, -3), (0, 4.5, 3)))
keys = (
    rest(0),
    held(1.25, "strike", **COIL | dict(height=13, blade=(-130, 6))),
    *swing(3, 5, COIL, FLUNG, via=trail(REACH, (-70, -4), 22), parts=8, past=.06, brake=1.5,
           mid=peak((-92, 28, 0, 46)) | dict(lean=28, shift=(0, 4), hand=REACH,
                                             eye=(-.1, -.5, .78, 20, 12))),
    rest(12),
)
move = Move(keys, markers={"blend_end": 1.25}, live=(3.5, 5), leave=6.75,
            versions={"rising": spin(tuck=.5, reverse=True)})
