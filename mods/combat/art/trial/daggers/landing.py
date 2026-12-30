"""Landed 1. The catch. The knees take the landing all the way down, lead fist to the floor,
rear blade trailing behind the hip. Then the legs throw the body up and the rear blade is
ripped from the floor to above the left shoulder, the lead blade lifting as a roof over the
head. It ends tall with the rear blade by the ear: the hook's own load."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

POST = (-22, 74, 14), (-8, -4)
TRAIL = (116, 60, 28), (172, -22)
RIPPED = (-20, -30, 70), (-90, 30)
ROOF = (-40, -34, 112), (-96, 14)

trunk = [
    body(0),
    body(1.25, "strike", height=4.8, twist=60, lean=40, bank=10, shift=(-1, 0), head=(-14, -16),
         feet=((-2, 0, -2), (2, 0, 3))),
    body(2.75, "pass", height=4.6, twist=66, lean=42, bank=12, shift=(-1, 0), head=(-16, -16),
         feet=((-2, 0, -2), (2, 0, 3))),
    body(4.25, "pass", height=11.6, twist=-52, lean=-10, bank=-10, shift=(1, 2), head=(12, -6),
         feet=((-2, 0, -2), (2, 0, 5))),
    body(6.5, "over", height=11.8, twist=-58, lean=-12, bank=-10, shift=(1, 2), head=(14, -6),
         feet=((-2, 0, -2), (2, 0, 5))),
    body(12),
]
right = [
    hand(0, *REAR),
    hand(1.25, *TRAIL, "strike"),
    hand(2.75, (118, 62, 26), (176, -24), "pass"),
    hand(4.25, *RIPPED, "pass", via=(60, 14)),
    hand(6.5, (-24, -34, 72), (-100, 32), "over"),
    hand(12, *REAR),
]
left = [
    hand(0, *LEAD),
    hand(1.25, *POST, "strike"),
    hand(2.75, *POST),
    hand(4.25, *ROOF, "strike"),
    hand(6.5, *ROOF),
    hand(12, *LEAD),
]
move = S["move"](12, trunk, right, left, [("rip", "main", 3, 4.25, 1)], {
    "landed": Motion((0, .25), over=(2.75, 4.25), plants=(
        ("right_toe", 1.25, 2.75), ("left_toe", 1.25, 2.75), ("right_toe", 4.5, 8), ("left_toe", 4.25, 8))),
}, leave=6, beats=(2.75, 3, 3.75, 5.5, 9), markers={"blend_end": 1.25})
