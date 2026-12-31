"""Crouch 1. The scuttle. Three points on the floor: both feet and the lead fist, its blade
laid flat ahead as the post. The body runs in under everything on them and the rear blade
reaps across at knee height from behind the right hip."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

POST = (-22, 74, 14), (-8, -4)        # the lead fist on the floor, blade flat ahead
BEHIND = (112, 62, 30), (168, -6)
ACROSS = (-34, 70, 28), (-78, -8)

trunk = [
    body(0),
    body(1.5, "strike", height=5.4, twist=46, lean=44, bank=-8, shift=(0, 0), head=(-10, -16),
         feet=((0, 0, -3), (0, 0, 3))),
    body(3.25, "pass", height=4.8, twist=56, lean=50, bank=-10, shift=(0, 2), head=(-12, -18),
         feet=((0, 2, 2), (0, 0, 6))),
    body(4.75, "pass", height=4.8, twist=-44, lean=50, bank=10, shift=(1, 3), head=(10, -18),
         feet=((-1, 0, 6), (1, 0, -4))),
    body(7, "over", height=4.8, twist=-52, lean=50, bank=10, shift=(1, 3), head=(12, -18),
         feet=((-1, 0, 6), (1, 0, -4))),
    body(12),
]
left = [
    hand(0, *LEAD),
    hand(1.5, *POST, "strike"),
    hand(4.75, (-30, 76, 12), (-12, -4)),
    hand(7, (-40, 78, 12), (-16, -4)),
    hand(12, *LEAD),
]
right = [
    hand(0, *REAR),
    hand(1.5, (96, 58, 50), (150, -14), "strike"),
    hand(3.25, *BEHIND, "wind"),
    hand(4.75, *ACROSS, "pass", via=(44, -8)),
    hand(7, (-42, 72, 24), (-88, -8), "over"),
    hand(12, *REAR),
]
move = S["move"](12, trunk, right, left, [("reap", "main", 3.5, 4.75, 1)], {
    "crouch": Motion((0, .8), over=(1, 4.5), plants=(
        ("right_toe", 4.75, 7.5), ("left_toe", 5.5, 7.5))),
}, leave=6.5, beats=(3.25, 3.5, 4.25, 6, 9))
