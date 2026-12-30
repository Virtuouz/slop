"""The press out of a sprint. The ram: the run is the swing.

The head comes round level from behind while the feet keep running, and meets the front at
chest height, live from 7. It is not let go there: for three ticks the sprint shoves it on,
face first. The run ends locked behind it for two ticks. Then it has to go somewhere. It goes on round, and the fighter is spun a full
turn inside it, skidding, until it hangs behind the hip again."""
from pathlib import Path
import sys

from kit import Motion, Move
from kit.hammer import HAMMER, STYLE, feet, hold, home, phrase

sys.path.insert(0, str(Path(__file__).parent))
from shared import LOCK

keys = phrase(
    hold(0),
    # Head down into the run. The hammer streams behind.
    hold(2.5, "wind", height=9.4, twist=58, lean=34, shift=(0, 2), head=(-6, -10),
         grip=(8.2, 4.6, 0), blade=(166, 2), off=-5, faces="across",
         feet=feet((4.5, 3.5, 3), (-3, 0, -4))),
    hold(5, "wind", height=9, twist=26, lean=36, bank=12, shift=(-1, 2.5), head=(6, -10),
         grip=(9, 6, 4), blade=(108, 4), off=-6.5, faces="ahead",
         feet=feet((4.5, 0, -5), (-3, 4, 6))),
    # It meets the front and both arms lock behind it.
    hold(7, "pass", height=8.8, twist=-24, lean=38, bank=4, shift=(0, 3), head=(10, -14),
         grip=(4, 8.6, 10), blade=(22, 6), off=-7.6, faces=(-.9, 0, .4),
         feet=feet((4.5, 4, 5), (-3, 0, -5))),
    hold(8.5, "pass", height=7.2, twist=-40, lean=44, shift=(.5, 3.5), head=(14, -16),
         grip=(1.5, 8.8, 11), blade=(2, 5), off=-7.8, faces="across",
         feet=feet((4.5, 0, -5), (-3, 4, 6))),
    hold(10, "pass", **LOCK),
    # The run is spent. The head pushes on through and begins to pull round.
    hold(12.5, "pass", **LOCK | dict(height=8.2, lean=40, shift=(1.5, 3.5), twist=-60,
                                   blade=(-34, 3), grip=(-2, 8.4, 10))),
    # It goes on round and takes the fighter with it. One turn, skidding.
    hold(15, "pass", height=8.6, twist=-30, lean=10, bank=-16, shift=(2, 1), head=(20, 0),
         face=-110, grip=(2, 6.6, 9), blade=(24, 2), off=-7.6, faces="across",
         feet=feet((5.5, 0, -2), (-5, 2, 3))),
    hold(17.5, "pass", height=8.2, twist=20, lean=-4, bank=-18, shift=(2.5, 0), head=(10, 4),
         face=-240, grip=(7, 5.4, 7), blade=(80, 4), off=-7, faces="across",
         feet=feet((5.5, 2, -3), (-5, 0, 3))),
    hold(20, "pass", height=9, twist=52, lean=4, bank=-8, shift=(1, 0), head=(-4, 4),
         face=-330, grip=(8.2, 4.6, 1.5), blade=(138, -4), off=-5.4, faces="across",
         feet=feet((4.5, 0, -5), (-3.5, 1.5, 5))),
    home(22.5, face=-360),
)
move = Move(keys, live=(7, 10), leave=12, weapon=HAMMER, style=STYLE, versions={
    "sprinting": Motion((0, 2.6), over=(0, 10), plants=(
        ("left_toe", 0, 1), ("right_toe", 0, .5), ("left_toe", 10, 12.5), ("right_toe", 10, 12.5),
        ("left_toe", 17, 17.5), ("right_toe", 20, 22.5), ("left_toe", 21.5, 22.5))),
})
