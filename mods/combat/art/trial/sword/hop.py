"""Rising 1. The knees snap up on the press. One level turn with the blade held out as a
wide disc, which opens across the front in the last quarter.

Drawn turning right and played mirrored, so that the blade is picked up on its own side
and never crosses the chest. Step 2 plays it as drawn, coming back from the left."""
from kit import Move, full, held, rest, spin, swing

COIL = full(height=13.5, twist=-30, lean=10, bank=0, shift=(0, 0), head=(24, 0),
            hand=(-70, 40, 40), blade=(-100, 0), free=(-60, 70, 10, 34),
            eye=(-.9, -.3, .5, -100, 6), feet=((0, 7, 3), (0, 8.5, 0)))
FLUNG = full(height=12.5, twist=54, lean=2, bank=10, shift=(0, 0), head=(-14, 0),
             hand=(60, 55, 18), blade=(124, 2), free=(-140, 52, 0, 18),
             eye=(.7, -.5, .6, 80, 14), feet=((0, 3, -3), (0, 4.5, 3)))
keys = (
    rest(0),
    held(1.25, "strike", **COIL | dict(height=13, blade=(-96, 2))),
    *swing(3, 5, COIL, FLUNG, via=(0, 0), parts=8, past=.06, brake=1.5,
           mid=dict(hand=(34, 52, 20), eye=(-.1, -.5, .78, 20, 12))),
    rest(12),
)
move = Move(keys, markers={"blend_end": 1.25}, live=(3.5, 5), leave=6.75, versions={"rising": spin(tuck=.5, reverse=True)})
