"""Row 3 on the ground, and the first press after a landing. The pile and the vault.

The head bounces off the ground of the drop and the bounce is used: the fighter goes up
after it, a full block off the floor, and hangs there with it. It is driven straight down
under the fighter, live from 10. It stands in the ground and the fighter goes over the top
of it on both fists, two blocks on, lands ahead of it and hauls it out of
the ground behind: that is the carry again.

Nothing here knows the ground: the head stays where it struck because every key after the
strike is counted back from that place."""
from pathlib import Path
import sys

from kit import EASE, PIXEL, Motion, Move
from kit.hammer import HAMMER, STYLE, feet, hold, home, onto, phrase

sys.path.insert(0, str(Path(__file__).parent))
from shared import crash

FAR, FROM, TO = 2, 11, 17
SPOT = 5.5, 14.6  # where the head stands: pixels right and ahead of where the move began


def over(tick, height, shift, grip, low, ease="pass", near=(0, -90), **changes):
    """A key of the vault: the hips are here, so the haft runs from the fists to the spot."""
    gone = FAR/PIXEL*EASE["settle"](max(0, min(1, (tick-FROM)/(TO-FROM))))
    head = SPOT[0]+shift[0], low-height, SPOT[1]-gone-shift[1]
    grip = head[0], *grip[1:]
    return hold(tick, ease, height=height, shift=shift, off=-6.5, exact=True,
                **onto(grip, head, over=head[2] < grip[2], near=near), **changes)


keys = phrase(
    hold(0),
    # The bounce. The head comes up off the ground ahead and the fighter goes with it.
    hold(1.5, "wind", height=9.8, twist=10, lean=12, shift=(0, .5), head=(6, 2),
         grip=(7.5, 5, 7.5), blade=(92, 4), off=-6.5, faces="across"),
    hold(2.5, "pass", height=9.4, twist=-26, lean=18, shift=(0, 1), head=(4, -8),
         grip=(6, 6.5, 9), blade=(-6, 28), off=-7, faces="up",
         feet=feet((5, 0, -6), (-4, 0, 6))),
    hold(6, "over", height=21, twist=-14, lean=-18, shift=(1, 2), head=(4, -30),
         grip=(6.5, 14.2, 2), blade=(0, 100), off=-7, faces="ahead",
         feet=feet((4.5, 11, -6), (-3.5, 12.5, 4))),
    # Hung, a block up, knees drawn.
    hold(8.75, "settle", height=25.6, twist=-10, lean=-24, shift=(2, 3), head=(2, -20),
         grip=(6.5, 14.6, 1.5), blade=(0, 112), off=-7, faces="ahead",
         feet=feet((4.5, 17, -4), (-3.5, 18.5, 5))),
    hold(10, "wind", height=25.6, twist=24, lean=-2, shift=(2.5, 3.5), head=(4, 24),
         grip=(7.5, 12, 6.5), blade=(-2, 40), off=-7.5, faces="up", exact=True,
         feet=feet((3.5, 17, -7), (-4, 16, 1))),
    # Driven straight down under the fighter. It stands.
    over(11, 25, (2, 4), (0, 10, 4.5), 10.6, twist=36, lean=4, bank=-6, head=(8, 34),
         faces=(0, .4, 1), feet=feet((3, 15, -7), (-4.5, 14.5, -1))),
    # Over the top of it on both fists, chest to the haft.
    over(12.5, 27, (2, 4), (0, 6.5, 4), 8, "over", twist=66, lean=12, bank=-8, head=(-20, 24),
         faces="across", feet=feet((2, 18.5, -8), (-5.5, 17.5, -5))),
    over(14, 25.5, (2, 3), (0, 8, 1), 8.6, twist=78, lean=14, bank=-10, head=(-40, 10),
         faces="across", feet=feet((1.5, 16, 8), (-5.5, 15, 11))),
    over(15.5, 17, (1.5, 1.5), (0, 8.5, 4.5), 8.4, twist=70, lean=18, bank=-6, head=(-50, -6),
         faces="across", feet=feet((4, 5, 9), (-4, 6.5, 12))),
    # Down ahead of it, low, the haft trailing back past the hip.
    over(17, 8, (1, 0), (0, 6, 5.5), 7.4, "wind", twist=52, lean=30, head=(-30, -8),
         faces="across", feet=feet((4.5, 0, -1), (-3.5, 0, 7.5))),
    over(18, 7.2, (1, -1), (0, 6, 6.5), 7.4, "over", twist=56, lean=34, head=(-24, 0),
         faces="across", feet=feet((4.5, 0, -1), (-3.5, 0, 7.5))),
    # The haul. It comes out of the ground and is dragged up behind.
    hold(20.5, "pass", height=9.4, twist=58, lean=20, grip=(7.6, 5.2, 2.5), blade=(-8, -188),
         off=-5.4, faces="across", head=(-8, 4), feet=feet((4.5, 0, -1), (-3, 0, 6.5))),
    home(22.5, over=True),
)
LIFT = ((2.5, 0), (6, 11/16), (8.75, 1), (10, 1), (11, 14.5/16),
        (12.5, 17.5/16), (14, 15/16), (15.5, 5/16), (17, 0))
GROUND = (("right_toe", 0, 2.5), ("left_toe", 0, 2.5), ("right_toe", 17, 18),
          ("left_toe", 17, 18), ("left_toe", 20.5, 22.5), ("right_toe", 21.5, 22.5))
move = Move(keys, live=(9.75, 11.25), leave=17, weapon=HAMMER, style=STYLE,
            markers=dict(plant=11, lift=22), versions={
    "still": Motion((0, FAR), over=(FROM, TO), plants=GROUND, lift=LIFT, fall_bonus={}),
    # After the drop: its first key is the drop's crash, so the bounce comes out of it.
    "bounce": Motion((0, FAR), over=(FROM, TO), plants=GROUND, lift=LIFT, fall_bonus={},
                     edits={1.5: hold(0, **crash(6.8, rise=2.5, lean=44, head=(0, 6))).changes}),
})
