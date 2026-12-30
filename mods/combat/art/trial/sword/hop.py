"""Rising 1. The knees snap up on the press. One level turn with the blade held out as a
wide disc, which opens across the front in the last quarter."""
from kit import Move, full, held, key, spin, swing

COIL = full(height=13.5, twist=-30, lean=10, bank=0, shift=(0, 0), head=(24, 0),
            hand=(-95, 48, 60), blade=(-95, 0), free=(60, 40, -30, 90),
            eye=(-.9, -.3, .5, -100, 6), feet=((0, 7, 3), (0, 8.5, 0)))
FLUNG = full(height=12.5, twist=54, lean=2, bank=10, shift=(0, 0), head=(-14, 0),
             hand=(60, 55, 18), blade=(124, 2), free=(-110, -12, 0, 8),
             eye=(.7, -.5, .6, 80, 14), feet=((0, 3, -3), (0, 4.5, 3)))
keys = (
    key(0, "guard"),
    held(1.25, "strike", **COIL | dict(height=13, blade=(-90, 4))),
    *swing(3, 5, COIL, FLUNG, via=(0, 0), parts=8, past=.06, brake=1.5,
           mid=dict(hand=(10, 68, 28), eye=(-.1, -.5, .78, 20, 12))),
    key(12, "guard"),
)
move = Move(keys, markers={"blend_end": 1.25}, live=(3.5, 5), leave=6.75, versions={"rising": spin(tuck=.5)})
