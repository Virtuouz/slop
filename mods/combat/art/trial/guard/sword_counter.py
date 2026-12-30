"""Sword, empty hand. The counter cut out of a perfect block. The deflection is the load: the standing blade is slapped flat past the far shoulder and comes back as one rising cut that throws the chest open, a stride in, and stops high."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held, swing
from poses import COIL, OPEN, WARD

# The engine's reply: five ticks, danger from one to two, .55 blocks in by two.
# HOLD ticks of stillness may stand between the deflection and the cut: none fit today.
HOLD = 0


def phrase(hold):
    cut = 1+hold
    # The cut is longer than its danger: it is under way when the edge goes live, and it
    # passes the front in the middle of that tick.
    arc = swing(cut-.5, cut+1.25, COIL | dict(height=7.4), OPEN, via=(-10, 16), parts=7, past=.1,
                brake=.75, ramp=.2, mid=dict(height=8.8, lean=14, hand=(6, 24, 30),
                                             eye=(.16, -.44, .66, 16, 58)))
    return (
        held(0, **WARD),
        *((held(.5, "strike", **COIL),) if hold else ()),
        *arc,
        held(cut+3, **OPEN | dict(height=10.3, twist=58, blade=(92, 40))),
        held(cut+4, **WARD),
    ), (cut, cut+1)


def motion(hold):
    cut = 1+hold
    return Motion((0, .55), over=(max(0, cut-1), cut+2), plants=(
        ("right_toe", 0, cut-.25), ("right_toe", cut+.75, cut+4),
        ("left_toe", 0, cut+.75, "pivot"), ("left_toe", cut+3, cut+4)))


keys, live = phrase(HOLD)
move = Move(keys, live=live, versions={"still": motion(HOLD)})
beats = (0, .5, 1, 1.5, 2, 3, 5)
