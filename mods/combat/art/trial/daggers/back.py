"""Back 1. The parting cut. The hips go first, a block back off the lead foot. The lead
blade cuts up across the gap from the left hip, and the rear blade, turned over, falls
through the same gap from the right a beat later. They end crossed before the chest, which
is where the next move pulls them apart from."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

HIP_L = (-70, 60, 60), (-130, -30)
UP_L = (30, -6, 60), (64, 36)        # the lead blade's cut ends high right
HIGH_R = (72, -30, 80), (140, 40)
DOWN_R = (-26, 30, 64), (-58, 8)     # the rear blade's low left, across the lead arm

trunk = [
    body(0),
    body(1.5, "strike", height=8, twist=-44, lean=18, bank=6, shift=(0, -3), head=(8, 0),
         feet=((0, 0, -2), (0, 0, 3))),
    body(3.5, "pass", height=10.8, twist=34, lean=-6, bank=0, shift=(0, -2), head=(-4, 6),
         feet=((0, 3, -4), (0, 4, 2))),
    body(5, "strike", height=7.2, twist=-40, lean=24, bank=4, shift=(0, 1), head=(8, -4),
         feet=((0, 0, -5), (0, 1, 4))),
    body(7, "over", height=7, twist=-44, lean=26, bank=4, shift=(0, 1), head=(8, -4),
         feet=((0, 0, -5), (0, 0, 4))),
    body(12),
]
left = [
    hand(0, *LEAD),
    hand(1.5, *HIP_L, "strike"),
    hand(2.25, (-72, 62, 58), (-134, -32), "pass"),
    hand(3.75, *UP_L, "pass", via=(-30, 6)),
    hand(7, (26, 2, 70), (60, 40), "over"),
    hand(12, *LEAD),
]
right = [
    hand(0, *REAR),
    hand(2, (60, 10, 110), (110, 10), "wind"),
    hand(3.5, *HIGH_R, "pass"),
    hand(4.75, *DOWN_R, "pass", via=(40, 34)),
    hand(7, (-30, 32, 60), (-64, 6), "over"),
    hand(12, *REAR),
]
move = S["move"](12, trunk, right, left, [
    ("part", "off", 2.5, 3.75, 1), ("close", "main", 3.75, 4.75, 1)], {
    "back": Motion((0, -1), over=(1.5, 5), plants=(
        ("right_toe", 5.25, 9), ("left_toe", 6, 9))),
}, leave=6.5, beats=(2.25, 2.5, 3.75, 6, 9))
