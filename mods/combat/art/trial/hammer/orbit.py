"""The held press with a side key. The orbit: once it is going it cannot be stopped.

Two turns, the head level at knee height out ahead on arms as long as they get, the fighter
leaning back against it. The first turn is the warning. The second is live from 9 and climbs as it
goes round, comes over the top and falls ahead. Whoever stood in the ring is hit low, and
whoever stood ahead is hit from above."""
from pathlib import Path
import sys

from kit import Motion, Move
from kit.hammer import HAMMER, STYLE, feet, hold, home, phrase

sys.path.insert(0, str(Path(__file__).parent))
from shared import FALLING, crash, haul

BRACE = feet((6, 0, -6.5), (-5, 0, 4.5))


def ring(tick, turned, ease="pass", lift=-6, **changes):
    """Leaning back against the head, which is out ahead of the turning body."""
    return hold(tick, ease, **dict(
        height=8, twist=-20, lean=-16, bank=-8, shift=(0, -1), head=(8, 0), face=-turned,
        grip=(6.5, 5.5, 8.5), blade=(6, lift), off=-8.2, faces="across", feet=BRACE) | changes)


keys = phrase(
    hold(0),
    # The hips drag it off the carry and out to arm's length.
    ring(3, 50, "wind", twist=50, grip=(8.4, 6.2, 2.5), blade=(122, 3), bank=-8, height=9,
         feet=feet((4.5, 0, -5), (-4, 0, 5.5))),
    ring(5, 150),
    ring(7, 262),
    # Round again, faster and climbing.
    ring(9, 380, lift=-2, height=9),
    ring(10.5, 500, lift=12, height=9.6, grip=(6.5, 7, 8.5)),
    ring(12, 650, lift=40, height=10.6, grip=(6.5, 10.5, 7.5), blade=(0, 36), bank=-4, twist=-26,
         lean=-14, head=(4, -16), faces=(-.8, .4, .3)),
    # Over the top without a pause, and down ahead.
    hold(13.25, "pass", height=12.4, twist=-10, lean=-18, shift=(0, 0), head=(0, -26), face=-720,
         grip=(4, 13.4, 4.5), blade=(4, 74), off=-7, faces=(-.5, .5, .7),
         feet=feet((5, 1.4, -6), (-4.5, 1, 4))),
    hold(14.25, "pass", height=11.4, lean=10, shift=(0, 1), head=(0, -6), face=-720,
         **FALLING | dict(blade=(-8, 38)), off=-7.5, faces="up",
         feet=feet((6, .6, -7), (-5.5, .6, 5))),
    hold(15, "pass", **crash(), face=-720),
    hold(16, "over", **crash(7.3, rise=3.5, lean=39, head=(0, 0)), face=-720),
    *(k.__class__(k.tick, k.pose, k.ease, k.changes | dict(face=-720)) for k in haul(16, 2.5, ease="pass")),
    home(23, face=-720),
)
# The feet shuffle round under the turn. No foot is loaded long enough to count as planted.
STEPS = (("left_toe", 0, 1), ("right_toe", 0, 1), ("left_toe", 15, 16.5), ("right_toe", 15, 16.5),
         ("left_toe", 21, 23), ("right_toe", 22, 23))
move = Move(keys, live=(9, 15.25), leave=16, weapon=HAMMER, style=STYLE,
            markers=dict(plant=15, lift=18.5), versions={
    "side": Motion((.5, .5), over=(3, 13), plants=STEPS),
    # The turn goes the same way round to either side. Only the drift follows the key.
    "right": Motion((-.5, .5), over=(2, 14), plants=STEPS),
})
