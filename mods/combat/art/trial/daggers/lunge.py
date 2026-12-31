"""The level lunge, the sprint opener. It was the first dash after a perfect dodge, until
the pinwheel in dash.py took that place. The body is thrown level along the look, legs trailing
straight behind, both blades ahead of the head like horns. The lead blade holds the line all
the way through. The rear blade opens out of the horn like a wing and is dragged back along
the lane as the body passes, and the fighter lands low beyond with that arm still flung
behind.

Drawn upright and laid level by the motion: what is above the head here is ahead in the air.
Twelve ticks, in danger from a quarter tick to six, as the engine's perfect-dodge node has it.

Travel is the owner's to choose. This drawing goes 2 blocks from a stand and 3 from a
sprint, the plan's cap for a movement attack. The engine's own number on issue-897 is
another: its perfect-dodge node steps up to 7 blocks by tick 6 and passes through the
target. Nothing here changes engine data. If the 7 blocks stay, only the step of the two
versions below changes, and the pose holds."""
from pathlib import Path
import runpy

from kit import level
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

HORN_L = (-34, -62, 100), (-10, 74)
HORN_R = (34, -64, 100), (10, 76)
WING = (84, -20, 44), (96, 12)
FLUNG = (98, 56, 24), (104, -6)
SEE_L, SEE_R = (-.3, -.2, .72, -8, 8), (.3, -.16, .72, 8, 6)

trunk = [
    body(0),
    body(1.5, "strike", height=13, twist=0, lean=-8, bank=0, shift=(0, 0), head=(0, -34),
         feet=((1, .5, -1), (-1, 1, 1))),
    body(3.5, "pass", height=13, twist=-10, lean=-12, bank=0, shift=(0, 0), head=(0, -36),
         feet=((1, .5, -1), (-1, 1, 1))),
    body(5.5, "pass", height=13, twist=50, lean=-6, bank=-10, shift=(0, 0), head=(-12, -30),
         feet=((1, .5, -2), (-1, 1, 2))),
    body(8, "settle", height=5.6, twist=70, lean=38, bank=-10, shift=(0, 1), head=(-14, -10),
         feet=((0, 0, -6), (1, 0, 5))),
    body(9, height=5.6, twist=72, lean=38, bank=-10, shift=(0, 1), head=(-14, -10),
         feet=((0, 0, -6), (1, 0, 5))),
    body(12),
]
left = [
    hand(0, *LEAD),
    hand(1.5, *HORN_L, "strike", eye=SEE_L),
    hand(5.5, (-32, -60, 98), (-8, 72), eye=SEE_L),
    hand(8, (-14, 20, 70), (-8, 40)),
    hand(12, *LEAD),
]
right = [
    hand(0, *REAR),
    hand(1.5, *HORN_R, "strike", via=(90, 40), eye=SEE_R),
    hand(3.5, (36, -64, 100), (12, 76), eye=SEE_R),
    hand(4.5, *WING, "pass", eye=(.8, -.3, .5, 80, 8)),
    hand(5.75, *FLUNG, "pass", eye=(.95, -.6, .1, 110, 0)),
    hand(9, (104, 58, 22), (112, -8), "over"),
    hand(12, *REAR),
]
blows = [("horn", "off", .25, 4, 1), ("wing", "main", 3.75, 6, 1)]
move = S["move"](12, trunk, right, left, blows, {
    "still": level(step=(0, 2), over=(0, 6.5)),
    "forward": level(step=(0, 3), over=(0, 6.5)),
}, leave=8, beats=(.25, 1.5, 3.5, 5.5, 8), markers={"blend_end": 1.25})
