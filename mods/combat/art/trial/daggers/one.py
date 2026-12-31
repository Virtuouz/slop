"""Still 1. The lead hook. The left shoulder drops back, then the whole trunk whips the left
blade flat across the throat line and the lead foot stamps in under it. Meanwhile the rear
blade climbs to the ear: it does not cut, it is the next cut already loaded."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

COCKED = (-100, 0, 100), (-150, 8)   # the lead blade wound out past the left shoulder
THROUGH = (58, 6, 92), (20, 6)      # and where the hook ends, across the body
EAR = (58, -34, 128), (150, 38)      # the rear blade by the right ear, point back and up

trunk = [
    body(0),
    body(1.5, "strike", height=10.8, twist=-44, lean=-2, bank=8, shift=(1.5, -2), head=(10, 0),
         feet=((0, 0, -2), (0, 1.5, 1))),
    body(2.75, "pass", height=10.6, twist=-48, lean=0, bank=8, shift=(1.5, -2), head=(12, 0),
         feet=((0, 0, -2), (0, 2, 2))),
    body(4.25, "strike", height=6.3, twist=62, lean=30, bank=-12, shift=(-1, 2), head=(-14, 4),
         feet=((0, 0, -3), (1, 0, 7))),
    body(6.5, "over", height=6.1, twist=68, lean=32, bank=-12, shift=(-1, 2), head=(-16, 4),
         feet=((0, 0, -3), (1, 0, 7))),
    body(12),
]
left = [
    hand(0, *LEAD),
    hand(1.5, *COCKED, "strike"),
    hand(2.75, (-104, -2, 102), (-154, 10), "pass"),
    hand(4.25, *THROUGH, "pass", via=(-70, 8)),
    hand(6.5, (66, 8, 84), (32, 6), "over"),
    hand(12, *LEAD),
]
right = [
    hand(0, *REAR),
    hand(2.75, (44, 30, 110), (70, -40), "wind"),
    hand(4.5, *EAR, "strike"),
    hand(6.5, *EAR),
    hand(12, *REAR),
]
move = S["move"](12, trunk, right, left, [("hook", "off", 3, 4.25, 1)], {
    "still": Motion((0, .25), over=(2.75, 4.25), plants=(
        ("right_toe", 0, 12, "pivot"), ("left_heel", 4.25, 8.5))),
}, leave=6, beats=(2.75, 3, 3.75, 5.5, 9))
