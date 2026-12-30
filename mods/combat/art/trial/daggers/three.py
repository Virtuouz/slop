"""Still 3, the full stop. Both fists drop to the ribs and the body sinks over the lead leg.
The blades are punched in from inside the reach, right at the throat and left at the belly,
then the fighter stands up through them and rips them apart to the full width of both
arms, right point up and left point down, and holds that tilted cross for a breath."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

RIBS_R = (74, 62, 132), (8, 4)
RIBS_L = (-74, 66, 132), (-8, -2)
IN_R = (34, 4, 72), (0, 6)           # punched in at the throat
IN_L = (-32, 34, 72), (0, -6)       # and under it at the belly
OUT_R = (122, -6, 14), (120, 78)    # ripped out high to the right
OUT_L = (-72, 6, 14), (-70, -72)  # and low to the left

trunk = [
    body(0),
    body(1.5, "strike", height=9, twist=-40, lean=14, bank=10, shift=(1, -2), head=(12, 4)),
    body(4.75, "wind", height=6.2, twist=46, lean=18, bank=-6, shift=(0, -2.5), head=(-12, 0),
         feet=((0, 0, -3), (0, 0, 3))),
    body(6, "strike", height=5.8, twist=-44, lean=46, bank=0, shift=(0, 3.5), head=(0, -10),
         feet=((0, 0, -2), (1, 0, 6))),
    body(6.75, "pass", height=6, twist=-48, lean=44, bank=0, shift=(0, 3.5), head=(0, -10),
         feet=((0, 0, -2), (1, 0, 6))),
    body(8.25, "strike", height=11.6, twist=24, lean=-18, bank=-20, shift=(0, 1), head=(10, -4),
         feet=((0, 0, -2), (1, 0, 6))),
    body(11, "over", height=11.8, twist=28, lean=-20, bank=-22, shift=(0, 1), head=(10, -4),
         feet=((0, 0, -2), (1, 0, 6))),
    body(18),
]
right = [
    hand(0, *REAR),
    hand(1.5, (-46, 52, 30), (-92, 22), "strike"),
    hand(4.75, *RIBS_R, "wind"),
    hand(6, *IN_R, "pass"),
    hand(6.75, (36, 2, 70), (2, 8)),
    hand(8.25, *OUT_R, "pass"),
    hand(11, (128, -8, 10), (124, 80), "over"),
    hand(18, *REAR),
]
left = [
    hand(0, *LEAD),
    hand(1.5, (-8, 4, 124), (-34, 64), "strike"),
    hand(4.75, *RIBS_L, "wind"),
    hand(6, *IN_L, "pass"),
    hand(6.75, (-34, 32, 70), (-2, -8)),
    hand(8.25, *OUT_L, "pass"),
    hand(11, (-68, 8, 10), (-66, -74), "over"),
    hand(18, *LEAD),
]
move = S["move"](18, trunk, right, left, [
    ("in_high", "main", 5, 6, 1), ("in_low", "off", 5.25, 6.25, 1),
    ("out_high", "main", 7, 8.25, 1.5), ("out_low", "off", 7, 8.25, 1.5)], {
    "still": Motion((0, .4), over=(4.75, 6), plants=(
        ("right_toe", 6.25, 13), ("left_heel", 6, 13))),
    "forward": Motion((0, 1), over=(2, 6), plants=(("left_heel", 6.25, 12),)),
    "back": Motion((0, -1), over=(6.75, 9.5), plants=(("right_toe", 10, 13),)),
}, leave=11, beats=(4.75, 5, 6, 8.25, 10.5))
