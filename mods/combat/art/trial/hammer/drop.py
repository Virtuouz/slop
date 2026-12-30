"""Row 2 on the ground. The drop: the head is already up and the fighter is under it.

Out of the scoop's crown the heave goes on to the top, the feet leave the floor, and it hangs
there two ticks: the tell. Then head and fighter come down together, the head first. It is
live from 10 and buries its face in the ground at 11. The fighter stays folded over it, and
that is the price: four ticks before the haul round the weapon side begins.

Alone, from the carry, the first three ticks heave the head up over the weapon shoulder."""
from pathlib import Path
import sys

from kit import Motion, Move
from kit.hammer import HAMMER, STYLE, feet, hold, phrase

sys.path.insert(0, str(Path(__file__).parent))
from shared import FALLING, LOCK, RISEN, WIDE, crash, haul

keys = phrase(
    hold(0),
    # The heave: up over the weapon shoulder, the butt down beside the hip.
    hold(1.5, "wind", height=10, twist=60, lean=4, head=(-6, -4), grip=(8, 8.5, -1),
         blade=(174, 46), off=-5.5, faces="across"),
    hold(3, "pass", **RISEN),
    # The top. Arched back under it, on nothing.
    hold(7, "over", height=15.4, twist=-22, lean=-28, shift=(0, -1), head=(6, -30),
         grip=(3, 14.4, 2), blade=(0, 103), off=-7, faces="ahead",
         feet=feet((4.5, 3.4, -7), (-3.5, 2.6, 3))),
    hold(9, "pass", height=16.2, twist=-16, lean=-36, shift=(0, -1.8), head=(4, -36),
         grip=(3, 14.4, .5), blade=(0, 122), off=-7, faces="ahead",
         feet=feet((4.5, 4.2, -8), (-3.5, 3.6, 1.5))),
    # Down. The head leads and the body is thrown after it.
    hold(10.25, "wind", height=12.6, lean=8, shift=(0, 1), head=(0, -4),
         **FALLING, off=-7.5, faces="up",
         feet=feet((6, 1.2, -7), (-5.5, 1.4, 5))),
    hold(11, "pass", **crash()),
    hold(12, "over", **crash(7.3, rise=3.5, lean=39, head=(0, 0))),
    # No rest there: the bounce of the head is the start of the haul.
    *haul(12, 2.5, ease="pass"),
    hold(19.5, "over"),
)
GROUND = (("right_toe", 0, 5), ("left_toe", 0, 4.5), ("right_toe", 11, 12.5),
          ("left_toe", 11, 12.5), ("left_toe", 17, 19.5), ("right_toe", 19, 19.5))
# Inside a phrase a link is entered at its first tick and the game blends for about three. So
# a link's first keys are the pose the move before it left in: the crown after the scoop, which
# the heave reaches at 3, and the lock after the ram.
SWEEP = hold(0, height=9.4, twist=-10, lean=24, shift=(0, 2), grip=(7.5, 5.6, 8), blade=(70, 4),
             off=-7, faces="across").changes
LOCKED = {1.5: SWEEP, 3: LOCK}
AIR = (("right_toe", 0, .5), ("left_toe", 0, .5), ("right_toe", 11, 12.5),
       ("left_toe", 11, 12.5), ("left_toe", 17, 19.5), ("right_toe", 19, 19.5))
move = Move(keys, live=(10, 11.25), leave=12, weapon=HAMMER, style=STYLE,
            markers=dict(plant=11, lift=14.5), versions={
    "still": Motion((0, .3), over=(6, 11), plants=GROUND),
    "forward": Motion((0, 1), over=(4, 11), plants=GROUND),
    "back": Motion((0, -.7), over=(5, 11), plants=GROUND),
    "side": Motion((.7, .2), over=(4, 11), plants=GROUND),
    "right": Motion((-.7, .2), over=(4, 11), plants=GROUND),
    "ram": Motion((0, .8), over=(4, 11), plants=AIR, edits=LOCKED),
})
