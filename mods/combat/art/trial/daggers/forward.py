"""Forward 1. The dart. The body drops and goes in a block, low, shoulder first. The lead
hook is thrown high over the top as the roof it runs under, and the rear blade turns over
in the fist and is driven up under the hook into the ribs as the lead foot lands."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

WOUND = (-98, -18, 100), (-150, 24)
ROOF = (54, -26, 96), (14, 30)       # the hook, ending above the head line
LOW = (70, 64, 124), (24, 0)       # the rear blade gathered at the hip
UNDER = (-4, 30, 86), (0, 22)        # and driven in under the roof

trunk = [
    body(0),
    body(1.5, "strike", height=7.4, twist=-38, lean=26, bank=8, shift=(1, 0), head=(10, -8),
         feet=((0, 0, -2), (0, 2, 2))),
    body(3, "pass", height=6.4, twist=-20, lean=40, bank=4, shift=(0, 2), head=(6, -12),
         feet=((0, 3, -5), (0, 2.5, 6))),
    body(4.75, "strike", height=6, twist=58, lean=46, bank=-10, shift=(-1.5, 4), head=(-14, -12),
         feet=((0, 1, -8), (1, 0, 7))),
    body(7, "over", height=6, twist=62, lean=46, bank=-10, shift=(-1.5, 4), head=(-14, -12),
         feet=((0, 1, -7), (1, 0, 7))),
    body(12),
]
left = [
    hand(0, *LEAD),
    hand(1.5, *WOUND, "strike"),
    hand(2.5, (-102, -20, 102), (-154, 26), "pass"),
    hand(4, *ROOF, "pass", via=(-70, 30)),
    hand(7, (60, -28, 90), (24, 30), "over"),
    hand(12, *LEAD),
]
right = [
    hand(0, *REAR),
    hand(1.5, (56, 56, 116), (34, 12), "strike", via=(96, 50)),
    hand(2.75, *LOW, "wind"),
    hand(3.5, *LOW),
    hand(4.75, *UNDER, "pass"),
    hand(7, (-6, 28, 84), (-2, 24), "over"),
    hand(12, *REAR),
]
move = S["move"](12, trunk, right, left, [
    ("roof", "off", 2.75, 4, 1), ("under", "main", 3.75, 4.75, 1.5)], {
    "forward": Motion((0, 1), over=(1, 4.5), plants=(
        ("left_heel", 4.5, 8.5),)),
}, leave=6.5, beats=(2.5, 2.75, 4.25, 6, 9))
