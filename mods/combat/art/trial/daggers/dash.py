"""The dash a perfect dodge unlocks: the pinwheel. Out of the dodge the fighter coils low and
throws the lead shoulder forward and down. The body tips to nearly level and turns once,
only once, about its own long axis while it slips past the target close to the ground. The
arms are thrown wide open, one high and one low, with a blade out from each fist trailing
the turn, so the two edges draw two wide arcs round the body: those arcs are the cut. The
legs are split wide, one leading and one trailing. In the last quarter of the turn the arms
fold in and the body rights itself onto its feet, low and still turning, the rear blade
already wound for what comes next.

Drawn upright and tipped and turned by the motion: what is above the head here is ahead in
the air. Twelve ticks on the engine's perfect-dodge node. Open by 1.75, both blades in
danger from 1.25 to 5, feet down at 6, and the chain may leave at 6.
The drawn travel starts at tick 1, after the coil, so a target one to three blocks ahead is
met from about 2.3 to 3.6, on the widest part of the turn.

Travel is the engine's: its node steps up to 7 blocks by tick 6 and passes the target. The
versions here draw 5.5 blocks, about what the film showed, straight and to either side."""
from pathlib import Path
import runpy

from kit import pinwheel
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

# The arms are flung wide and a little toward the head, nearly straight. A closed fist cannot
# hold a blade along a straight arm, so each blade lies some 46 degrees behind its arm's line
# in the turn, which goes to the right: the right fist travels back, the left one forward.
FAN_R = (95, -34, 40), (47, -22)
FAN_L = (-95, -42, 40), (-143, -28)
SEE_R, SEE_L = (.8, -.3, .45, 70, 0), (-.8, -.3, .45, -70, 0)

trunk = [
    body(0),
    body(1, "strike", height=6.4, twist=-24, lean=20, bank=-8, shift=(0, 1), head=(10, -10),
         feet=((1, 0, -2), (-1, 0, 2))),
    body(2.25, "pass", height=8, twist=0, lean=0, bank=0, shift=(0, 0), head=(0, -30),
         feet=((4, -3, -3), (-4, -2, 3))),
    body(4.5, "pass", height=8, twist=8, lean=0, bank=0, shift=(0, 0), head=(0, -30),
         feet=((4.5, -3, -4), (-4.5, -2, 4))),
    body(6, "pass", height=5.6, twist=64, lean=30, bank=-8, shift=(0, 1.5), head=(20, -12),
         feet=((1, 0, -7), (0, 0, 5))),
    body(8.5, "pass", height=8.8, twist=32, lean=12, bank=-2, shift=(0, .5), head=(6, 0),
         feet=((.5, 0, -3.5), (0, 0, 4))),
    body(12),
]
right = [
    hand(0, *REAR),
    hand(1, (60, 30, 110), (140, -30), "strike"),
    hand(1.75, *FAN_R, "pass", via=(100, -24), eye=SEE_R),
    hand(4.5, (97, -32, 40), (49, -20), eye=SEE_R),
    hand(6, (70, 20, 104), (156, 6), "pass", via=(110, 0)),
    hand(8.5, (56, 34, 104), (154, -20), "pass"),
    hand(12, *REAR),
]
left = [
    hand(0, *LEAD),
    hand(1, (-30, 30, 100), (-70, 20), "strike"),
    hand(1.75, *FAN_L, "pass", eye=SEE_L),
    hand(4.5, (-97, -32, 40), (-145, -20), eye=SEE_L),
    hand(6, (-20, 6, 70), (-52, 20), "pass"),
    hand(8.5, (-18, 20, 88), (-14, 48), "pass"),
    hand(12, *LEAD),
]
blows = [("fan", "main", 1.25, 5, 1), ("fan_off", "off", 1.25, 5, 1)]
move = S["move"](12, trunk, right, left, blows, {
    "still": pinwheel(step=(0, 5.5), over=(1, 6)),
    "left": pinwheel(step=(1.2, 5.4), over=(1, 6)),
    "right": pinwheel(step=(-1.2, 5.4), over=(1, 6)),
}, leave=6, beats=(1, 2, 3, 4, 5, 6), markers={"blend_end": 1})
