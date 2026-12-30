"""Side 1. A quarter circle to the left around the point ahead, the chest kept on it and the
blade trailing behind the flank. The cut comes across as the lead foot lands."""
from kit import Motion, Move, full, held, key, swing

TRAIL = full(height=11, twist=72, lean=8, bank=-18, shift=(2, 0), head=(-24, 0),
             hand=(95, 48, 14), blade=(176, -6), free=(-70, 20, -10, 30),
             eye=(.9, -.5, .4, 150, -6), feet=((0, 1.5, 0), (1, 1.5, 0)))
ACROSS = full(height=7.6, twist=-72, lean=26, bank=-14, shift=(.5, 1), head=(18, 2),
              hand=(-55, 64, 22), blade=(-100, 0), free=(-150, -10, 10, 8),
              eye=(-.55, -.6, .7, -80, 4), feet=((-1, 0, -1), (1, 0, 2)))
keys = (
    key(0, "guard"),
    held(3, "strike", **TRAIL),
    *swing(5, 7, TRAIL, ACROSS, via=(90, 0), parts=8, past=.06, brake=2,
           mid=dict(hand=(34, 60, 24), eye=(.2, -.5, .78, -30, 14))),
    key(16, "guard"),
)
move = Move(keys, markers={"blend_end": 1.25}, live=(5, 7), leave=9.5, versions={
    "left": Motion((1, 1), over=(.5, 5), orbit=(1, 90), plants=(
        ("right_toe", 0, .5), ("right_toe", 7, 11), ("right_toe", 14, 16),
        ("left_toe", 0, .5), ("left_toe", 5, 11), ("left_toe", 14, 16))),
})
