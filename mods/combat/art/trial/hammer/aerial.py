"""Row 1 in the air. The head does not go round the fighter: the fighter goes round the head.

It is flung out level and hangs where it is, too heavy to follow. The fighter, knees drawn,
swings a whole turn around it at arm's length. The turn tips the head over the top and it
comes down ahead, live from 10, and whoever comes down with it lands folded over it."""
from pathlib import Path
import sys

from kit import Motion, Move
from kit.hammer import HAMMER, STYLE, feet, hold, phrase

sys.path.insert(0, str(Path(__file__).parent))
from shared import FALLING, crash, haul

TUCK = feet((4, 5, 1), (-3.5, 6.5, 4))
keys = phrase(
    hold(0),
    # Flung out level to the weapon side. Both arms long.
    hold(2.5, "wind", height=12, twist=52, lean=10, bank=10, head=(20, 2),
         grip=(9.6, 6.4, 1), blade=(118, 2), off=-7.5, faces="ahead", feet=TUCK),
    hold(6, "pass", height=12.6, twist=30, lean=14, bank=14, head=(26, 0),
         grip=(10, 7.4, 3), blade=(96, 6), off=-7.8, faces="ahead",
         feet=feet((4, 6.5, -1), (-3.5, 8, 3))),
    # The turn tips it over the top.
    hold(8.25, "pass", height=12.6, twist=-6, lean=-6, bank=2, head=(10, -24),
         grip=(5.4, 12.2, 4.5), blade=(40, 62), off=-7, faces="ahead",
         feet=feet((4.5, 5, -5), (-3.5, 6, 2))),
    hold(9.25, "pass", height=12.4, twist=-16, lean=-8, head=(4, -22),
         grip=(3.4, 13.6, 5), blade=(6, 80), off=-7, faces="ahead",
         feet=feet((4.5, 4.5, -7), (-3.5, 5, 1))),
    hold(10.5, "pass", height=11.4, lean=14, head=(0, -6),
         **FALLING | dict(blade=(-8, 34)), off=-7.5, faces="up",
         feet=feet((6.5, 1.5, -7), (-6, 1.5, 6))),
    hold(11.5, "pass", **crash(7.6)),
    hold(12.5, "over", **crash(7.3, rise=3.5, lean=39, head=(0, 0))),
    *haul(12.5, 2.5, ease="pass"),
    hold(20, "over"),
)
move = Move(keys, live=(9.75, 11.75), leave=12.5, weapon=HAMMER, style=STYLE,
            markers=dict(plant=11.5, lift=15), versions={
    "air": Motion(turn="spin", tuck=.5),
})
