"""Row 1 on the ground. The scoop out of the carry: nothing is drawn back first.

Hips and chest unwind for two ticks while the head has not moved. It whips round the weapon
side at knee height, is live on 5 and 6 rising under the chin, and hangs at the crown, where
it has pulled the fighter off the floor. Unpressed it falls back over the weapon shoulder
into the carry, a third of a block further on.

Forward is two strides with the head streaming behind, the second throws the scoop. Side
steps across the carry and the scoop rises along the line the body left. Back, the feet go
back past the head, which is heaved up between."""
from pathlib import Path
import sys

from kit import Motion, Move
from kit.hammer import HAMMER, STYLE, feet, hold, phrase

sys.path.insert(0, str(Path(__file__).parent))
from shared import CROWN


keys = phrase(
    hold(0),
    # Hips first. The fists shove along the haft and the head stays where it hung.
    hold(2, "wind", height=8.8, twist=36, lean=20, shift=(0, 1.5), head=(-4, 6),
         grip=(6.8, 4.8, 3), blade=(164, -5), off=-5, faces="across",
         feet=feet((4.5, 0, -5.5), (-3, 1.5, 7.5))),
    # The pass: round the weapon side at knee height, a hand's width outside the leg.
    hold(4, "wind", height=8.2, twist=4, lean=24, bank=10, shift=(-.5, 2), head=(8, 6),
         grip=(8.2, 4.4, 5), blade=(98, -6), off=-6, faces="ahead",
         feet=feet((4.5, 0, -7.5), (-3, 1, 8.5))),
    # First live. The chest has turned through and the head climbs.
    hold(5, "pass", height=9.6, twist=-40, lean=12, bank=4, shift=(.5, 1.2), head=(16, -2),
         grip=(2.5, 6.5, 9.5), blade=(50, 5), off=-6.5, faces=(-.75, .5, .45),
         feet=feet((4.5, 1, -7.5), (-3, 0, 8.5))),
    hold(6, "pass", height=11.4, twist=-50, lean=2, bank=-2, shift=(1, .4), head=(18, -10),
         grip=(.4, 9.2, 9), blade=(22, 29), off=-6.5, faces=(-.7, .65, .3),
         feet=feet((4.5, 1.6, -8), (-3, 0, 7.5))),
    hold(7, "pass", height=13, twist=-54, lean=-15, bank=-4, shift=(1, -.2), head=(18, -18),
         grip=(1.5, 11.6, 8), blade=(2, 64), off=-6.5, faces=(-.2, .6, -.8),
         feet=feet((4.5, 2.2, -8), (-3, .6, 6.5))),
    # A quarter arc past the target, and hung: the load of the drop, or let it fall.
    hold(9, "over", **CROWN),
    hold(11, "wind", height=13.4, twist=-10, lean=-16, head=(6, -16),
         grip=(3.5, 12.2, 6), blade=(84, 80), off=-6, faces="ahead",
         feet=feet((4.5, 1, -6), (-3, .4, 5.5))),
    hold(12.25, "pass", height=11.8, twist=44, lean=-4, head=(-2, -8),
         grip=(6, 10.5, 1.5), blade=(150, 62), off=-5.5, faces="across",
         feet=feet((4, 0, -5.5), (-3, 0, 6.5))),
    hold(15, "pass", height=10, twist=74, lean=10, grip=(7.4, 6, -1.5), blade=(169, 16),
         off=-4.6, faces="across", head=(-10, 6)),
    hold(17, "over"),
)
STRIDE = {  # Two strides: the head streams behind, the second foot throws the scoop.
    2: dict(height=10.4, lean=24, shift=(0, 2), feet=feet((4.5, 3, 1), (-3, 0, 7))),
    4: dict(height=8.6, lean=30, shift=(-.5, 3), feet=feet((4.5, 0, 5), (-3, 3, -3))),
    5: dict(height=9.4, lean=16, shift=(.5, 2), feet=feet((4.5, 0, 2), (-3, 2, 6))),
    6: dict(shift=(1, 1), feet=feet((4.5, 0, -1), (-3, 0, 9))),
    7: dict(shift=(1, 0), feet=feet((4.5, 1.5, -4), (-3, 0, 7.5))),
}
ACROSS = {  # A crossing step to the left. The scoop comes up where the body stood.
    2: dict(shift=(1.5, 1), bank=-12, feet=feet((1, 2.5, -2), (-3, 0, 6.5))),
    4: dict(shift=(1, 1.5), bank=-6, feet=feet((-1.5, 0, -1), (-5, 2.5, 5))),
    5: dict(shift=(0, 1), feet=feet((1, 0, -4), (-6, 0, 6))),
    6: dict(feet=feet((3, 1.2, -6), (-4.5, 0, 6.5))),
}
OPEN = {  # A step out to the weapon side. The scoop comes up across the front.
    2: dict(shift=(-1.5, 1), bank=10, feet=feet((6.5, 2.5, -4), (-3, 0, 6.5))),
    4: dict(shift=(-1, 1.5), bank=14, feet=feet((5.5, 0, -5.5), (-1, 2.5, 6))),
    5: dict(shift=(0, 1), feet=feet((5.5, 0, -5.5), (-2.5, 0, 7.5))),
}
AWAY = {  # The feet go back past the head, which stays where it hung and is heaved up.
    2: dict(height=9.6, lean=4, shift=(0, -2), grip=(8.2, 4.4, 2.5),
            feet=feet((4.5, 2.5, -9), (-3, 0, 5))),
    4: dict(height=8.6, lean=10, shift=(-.5, -2.5), grip=(8.2, 4.4, 6),
            feet=feet((4.5, 0, -8), (-3, 2.5, 1))),
    5: dict(lean=6, shift=(.5, -1.5), feet=feet((4.5, 0, -6.5), (-3, 0, 4.5))),
    6: dict(shift=(1, -.8)),
}
GROUND = (("right_toe", 0, 4, "pivot"), ("right_toe", 13, 17),
          ("left_toe", 0, 1), ("left_toe", 5, 6.25), ("left_toe", 11.5, 17))
move = Move(keys, live=(5, 7), leave=9, weapon=HAMMER, style=STYLE, versions={
    "still": Motion((0, .34), over=(2, 7), plants=GROUND),
    "forward": Motion((0, 1.1), over=(0, 6), edits=STRIDE, plants=(
        ("right_toe", 0, .5), ("right_toe", 3.5, 6), ("right_toe", 13, 17),
        ("left_toe", 0, 2.5), ("left_toe", 5.5, 6.25), ("left_toe", 11.5, 17))),
    "side": Motion((.8, .2), over=(0, 5.5), edits=ACROSS, plants=(
        ("right_toe", 0, .5), ("right_toe", 3.5, 5.5), ("right_toe", 13, 17),
        ("left_toe", 0, 2.5), ("left_toe", 5, 6.25), ("left_toe", 11.5, 17))),
    "right": Motion((-.8, .2), over=(0, 5.5), edits=OPEN, plants=(
        ("right_toe", 0, .5), ("right_toe", 4, 5), ("right_toe", 13, 17),
        ("left_toe", 0, 2), ("left_toe", 5, 6.25), ("left_toe", 11.5, 17))),
    "back": Motion((0, -.7), over=(0, 5), edits=AWAY, plants=(
        ("right_toe", 0, .5), ("right_toe", 3.5, 6), ("right_toe", 13, 17),
        ("left_toe", 0, 1), ("left_toe", 5, 6.25), ("left_toe", 11.5, 17))),
})
