"""A proposal for the press in the air. The anchor.

From the top of the jump the head is thrown down ahead and strikes first. The fighter is still
in the air behind it, stretched out along the haft like a flag on a pole, and is pulled down
after it to land behind the head."""
from pathlib import Path
import sys

from kit import Motion, Move
from kit.hammer import CARRY, HAMMER, STYLE, feet, hold, home, phrase

sys.path.insert(0, str(Path(__file__).parent))
from shared import haul

FLAG = dict(twist=-10, off=-6.5, faces="across")
keys = phrase(
    hold(0),
    hold(2.5, "wind", height=16, twist=30, lean=16, head=(10, 0), grip=(8.5, 6, 6),
         blade=(100, 4), off=-6, faces="across", feet=feet((4, 8, -4), (-3.5, 9.5, -2.5))),
    # Thrown down.
    hold(5, "pass", height=26, lean=40, head=(4, 10), grip=(6, 4, 10), blade=(4, -48), **FLAG,
         feet=feet((3.6, 20, -8.5), (-3.6, 22, -7.5))),
    # It lands, ahead. The fighter is still in the air behind it, streaming.
    hold(7, "pass", height=31, lean=68, head=(0, -30), grip=(6, 2, 11), blade=(0, -62),
         **FLAG, feet=feet((3.6, 27.5, -10.5), (-3.6, 29, -10))),
    # Pulled down the haft after it.
    hold(9.5, "pass", height=24, lean=58, head=(0, -24), grip=(6, 3, 11.5), blade=(0, -50),
         **FLAG, feet=feet((3.6, 22, -10.5), (-3.6, 24.5, -7))),
    hold(11, "pass", height=17, lean=44, head=(0, -6), grip=(6, 6, 10), blade=(0, -38),
         **FLAG, feet=feet((4.5, 12, -9.5), (-4.5, 13.5, -2))),
    hold(12.25, "pass", height=12, twist=-12, lean=40, head=(0, 2), grip=(5.8, 8, 9.5),
         blade=(-2, -28), off=-6.8, faces="across", feet=feet((5.5, 5, -8), (-6, 6, 2.5))),
    hold(13.5, "over", height=8, twist=-14, lean=40, shift=(0, 1), head=(0, 4), grip=(5.5, 8, 9),
         blade=(-4, -14), off=-7, faces="across", feet=feet((6.5, 0, -7), (-7, 0, 5.5))),
    *haul(13.5, 2.5, ease="pass"),
    hold(21, "over"),
)
move = Move(keys, live=(5.25, 7.25), leave=12, weapon=HAMMER, style=STYLE,
            markers=dict(plant=6.5, lift=16), versions={"air": Motion(tuck=.5)})
