"""After roll 1. The reversal. Out of the tuck with its back to what it passed, the fighter
stays low on the driving foot, looks over the right shoulder and stabs the reversed rear
blade straight back past the hip. The lead blade is thrown forward against it, point up,
as the counterweight and the guard for whatever is ahead."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

FRONT = (54, 58, 112), (176, -6)     # the reversed blade gathered before the hip, point back
BACK = (158, 52, 22), (178, -4)      # and driven out behind it
AHEAD = (-12, 8, 34), (-4, 56)

trunk = [
    body(0),
    body(1.5, "strike", height=5.6, twist=-24, lean=36, bank=-6, shift=(0, 1), head=(10, -10),
         feet=((0, 0, -3), (0, 0, 4))),
    body(3, "pass", height=5.4, twist=-10, lean=34, bank=-6, shift=(0, 1), head=(20, -10),
         feet=((0, 0, -3), (0, 0, 4))),
    body(4.25, "strike", height=7.2, twist=84, lean=20, bank=12, shift=(0, -2), head=(46, -4),
         feet=((0, 0, -3), (0, 0, 4))),
    body(6.5, "over", height=7.4, twist=88, lean=18, bank=12, shift=(0, -2), head=(48, -4),
         feet=((0, 0, -3), (0, 0, 4))),
    body(12),
]
right = [
    hand(0, *REAR),
    hand(1.5, (50, 56, 116), (150, -20), "strike"),
    hand(3, *FRONT, "pass"),
    hand(4.25, *BACK, "pass"),
    hand(6.5, (162, 50, 18), (180, -2), "over"),
    hand(12, *REAR),
]
left = [
    hand(0, *LEAD),
    hand(1.5, (-30, 40, 100), (-20, 30), "strike"),
    hand(3, (-34, 44, 104), (-24, 26)),
    hand(4.25, *AHEAD, "strike"),
    hand(6.5, *AHEAD),
    hand(12, *LEAD),
]
move = S["move"](12, trunk, right, left, [("behind", "main", 3.25, 4, 1)], {
    "roll": Motion((0, -.2), over=(3, 4.25), plants=(
        ("left_toe", 1.5, 3), ("right_toe", 1.5, 3), ("left_toe", 4.5, 8), ("right_toe", 4.5, 8))),
}, leave=6, beats=(3, 3.25, 3.75, 5.5, 9))
