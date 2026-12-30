"""Still 2. The trailing cross. It begins where the hook ended: chest wound right, the rear
blade by the ear. That blade falls on the diagonal to the left hip while the hips are
already going back out of reach, and the lead blade snaps upright before the face to cover."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

THROUGH = (58, 6, 92), (20, 6)
EAR = (58, -34, 128), (150, 38)
COVER = (-8, 4, 124), (-34, 64)     # the lead blade upright before the face
DOWN = (-46, 52, 30), (-92, 22)    # the rear blade buried past the left hip

trunk = [
    body(0),
    body(1.5, "strike", height=6.5, twist=64, lean=30, bank=-12, shift=(-1, 2), head=(-16, 4),
         feet=((0, 0, -3), (1, 0, 5))),
    body(2.75, "pass", height=6.8, twist=68, lean=26, bank=-12, shift=(-1, 1.5), head=(-18, 2),
         feet=((0, 0, -3), (1, 0, 5))),
    body(4.25, "strike", height=10.8, twist=-58, lean=14, bank=14, shift=(1.5, -2.5), head=(16, 4),
         feet=((0, 0, -3), (1, 0, 1))),
    body(6.5, "over", height=11, twist=-64, lean=12, bank=14, shift=(1.5, -3), head=(18, 4),
         feet=((0, 0, -3), (1, 0, 0))),
    body(12),
]
right = [
    hand(0, *REAR),
    hand(1.5, *EAR, "strike"),
    hand(2.75, (62, -38, 130), (156, 40), "pass"),
    hand(4.25, *DOWN, "pass", via=(30, 34)),
    hand(6.5, (-52, 56, 26), (-100, 22), "over"),
    hand(12, *REAR),
]
left = [
    hand(0, *LEAD),
    hand(1.5, *THROUGH, "strike"),
    hand(2.75, *THROUGH),
    hand(4.25, *COVER, "strike"),
    hand(6.5, *COVER),
    hand(12, *LEAD),
]
move = S["move"](12, trunk, right, left, [("cross", "main", 3, 4.25, 1)], {
    "still": Motion((0, -.15), over=(2.75, 4.25), plants=(
        ("right_toe", 0, 12, "pivot"), ("left_toe", 4.5, 12))),
    "forward": Motion((0, 1), over=(.5, 3.5), plants=(("left_toe", 4.5, 8), ("right_toe", 5, 8))),
    "back": Motion((0, -1), over=(1.5, 4.5), plants=(("right_toe", 5, 8), ("left_toe", 5.5, 8))),
}, leave=6, beats=(2.75, 3, 3.75, 5.5, 9))
