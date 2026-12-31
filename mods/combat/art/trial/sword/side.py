"""Side 1. A quarter circle to the left around the point ahead, the chest kept on it and the
blade trailing behind the flank. The cut comes across as the lead foot lands."""
from kit import Motion, Move, full, held, off, peak, rest, swing, trail

# The arm trails wide behind the flank and comes across at full stretch. The blade follows,
# square to the arm.
WIDE = (100, 42, 14)
REACH = (-6, 26, 12)
OVER = (-62, 34, 14)
TRAIL = full(height=11, twist=72, lean=8, bank=-18, shift=(2, 0), head=(-24, 0),
             hand=WIDE, blade=(176, -6),
             free=off((-70, 20, -10, 30), (-90, 62, 0, 26), (-70, 50, 10, 36)),
             eye=(.9, -.5, .4, 150, -6), feet=((0, 1.5, 0), (1, 1.5, 0)))
ACROSS = full(height=7.6, twist=-72, lean=26, bank=-14, shift=(.5, 1), head=(18, 2),
              hand=OVER, blade=trail(OVER, (10, -4), 14),
              free=off((-150, -10, 10, 8), (-150, 48, 0, 18), (-150, 44, 0, 26)),
              eye=(-.55, -.6, .7, -80, 4), feet=((-1, 0, -1), (1, 0, 2)))
keys = (
    rest(0),
    held(3, "strike", **TRAIL),
    *swing(5, 7, TRAIL, ACROSS, via=trail(REACH, (70, 0), 24), parts=8, past=.06, brake=2,
           mid=peak((-95, 30, 0, 46)) | dict(hand=REACH, eye=(.2, -.5, .78, -30, 14))),
    rest(16),
)
move = Move(keys, markers={"blend_end": 1.25}, live=(5, 7), leave=9.5, versions={
    "left": Motion((1, 1), over=(.5, 5), orbit=(1, 90), plants=(
        ("right_toe", 0, .5), ("right_toe", 7, 11), ("right_toe", 14, 16),
        ("left_toe", 0, .5), ("left_toe", 5, 11), ("left_toe", 14, 16))),
})
