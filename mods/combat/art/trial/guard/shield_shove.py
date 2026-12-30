"""Sword and shield. The shove out of a perfect block: everything is drawn in behind the plate and thrown through it in one stride, the arm locked, the rear leg straight, the sword already up for the first cut."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import CARRY, DRIVE, GATHER, WALL

# The engine's reply: five ticks, the plate's face dangerous from one to two, .55 blocks in
# by two. HOLD ticks of stillness may stand between the gather and the drive: none fit today.
HOLD = 0


def phrase(hold):
    go = 1+hold
    return (
        held(0, **WALL),
        held(.5, "strike", **GATHER),
        held(go-.25, **GATHER | dict(height=7.4)),
        # The drive is longer than its danger: the plate is already moving when it goes live.
        held(go+.5, "wind", **DRIVE | dict(height=7.9, lean=18, twist=36, free=(0, 18, -20, 64),
                                           shift=(-1, 0), hand=(100, 16, 56), blade=(160, 2))),
        held(go+1.25, "pass", **DRIVE),
        held(go+2, "over", **DRIVE | dict(lean=33, free=(-4, 4, -20, 8))),
        held(go+3, **DRIVE | dict(height=8.7, lean=26)),
        held(go+4, **WALL),
    ), (go, go+1)


def motion(hold):
    go = 1+hold
    return Motion((0, .55), over=(max(0, go-1), go+1.5), plants=(
        ("right_toe", 0, go), ("right_toe", go+2, go+4),
        ("left_toe", 0, go-.25), ("left_toe", go+.75, go+4)))


keys, live = phrase(HOLD)
move = Move(keys, live=live, quiet=True, off=((0, 5, CARRY),), versions={"still": motion(HOLD)})
beats = (0, .5, 1, 1.5, 2.25, 3, 5)
