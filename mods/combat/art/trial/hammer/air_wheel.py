"""The press in the air. The wheel. Chosen 2026-12-30 over the anchor and the hoist.

The head goes out level and the fighter, knees drawn, leans back against it: one flat turn in
the air like a thrown hammer that has not been let go. It lands as a sweep at knee height
all the way round, and the head pulls the fighter through one more turn on the ground."""
from pathlib import Path
import sys

from kit import Motion, Move
from kit.hammer import CARRY, HAMMER, STYLE, feet, hold, home, phrase

sys.path.insert(0, str(Path(__file__).parent))
from shared import haul


def ring(tick, turned, ease="pass", **changes):
    return hold(tick, ease, **dict(
        height=14, twist=-20, lean=-26, bank=-10, head=(8, 0), face=-turned, grip=(6.5, 5.5, 8.5),
        blade=(6, -5), off=-8.2, faces="across", feet=feet((4, 8, 2), (-4, 9, 4))) | changes)


keys = phrase(
    hold(0),
    ring(2.5, 40, "wind", twist=40, grip=(8.4, 6.2, 3), blade=(118, 4), bank=0, lean=4),
    ring(4.5, 150),
    ring(6.5, 280, height=11),
    # Down, and the turn goes on along the floor.
    ring(8, 360, height=8.4, lean=-8, feet=feet((6, 0, -6.5), (-5, 0, 4.5))),
    hold(10.5, "pass", height=8.6, twist=-30, lean=10, bank=-16, shift=(2, 1), head=(20, 0),
         face=-470, grip=(4.5, 6.6, 9), blade=(20, 2), off=-7.6, faces="across",
         feet=feet((5.5, 0, -2), (-5, 2, 3))),
    hold(13, "pass", height=8.2, twist=20, lean=-4, bank=-18, shift=(2.5, 0), head=(10, 4),
         face=-600, grip=(7, 5.4, 7), blade=(80, 4), off=-7, faces="across",
         feet=feet((5.5, 2, -3), (-5, 0, 3))),
    hold(15.5, "pass", height=9, twist=52, lean=4, bank=-8, shift=(1, 0), head=(-4, 4),
         face=-690, grip=(8.2, 4.6, 1.5), blade=(138, 2), off=-5.4, faces="across",
         feet=feet((4.5, 0, -5), (-3.5, 1.5, 5))),
    home(17.25, face=-720),
)
move = Move(keys, live=(5.5, 8.5), leave=8.5, weapon=HAMMER, style=STYLE,
            versions={"air": Motion(tuck=.5, fall_bonus={})})
