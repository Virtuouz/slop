"""Side 1. The slip. One long low stride round the point ahead, a third of a circle, the
body banked hard into the turn and stretched from the trailing foot to the reaching one,
chest kept on the target. The rear blade waits wound out behind the right shoulder through
the stride and is whipped across the target as the lead foot lands. The lead blade rides
reversed across the chest as the check, and as the fighter comes to rest on the flank it is
flicked out backhand past the left shoulder: a second small cut that is also the hook's load."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

WOUND_R = (118, 6, 46), (168, 4)      # the rear blade out behind the right shoulder
ACROSS = (-34, 14, 44), (16, 0)       # and where the whip ends, the blade still trailing
BAR = (-6, 18, 118), (-70, -26)       # the lead blade reversed across the chest
COCKED = (-100, 0, 100), (-150, 8)

trunk = [
    body(0),
    body(1.5, "strike", height=6.6, twist=44, lean=14, bank=-20, shift=(3, 0), head=(-20, 0),
         feet=((-4, 2, 1), (5, 0, -1))),
    body(4, "pass", height=8.8, twist=50, lean=8, bank=-28, shift=(4, 0), head=(-20, 0),
         feet=((-8, 0, 2), (7, 0, -2))),
    body(5.25, "pass", height=8.6, twist=-46, lean=14, bank=-26, shift=(3, 1), head=(12, 0),
         feet=((-6.5, 0, 0), (6.5, 0, -1))),
    body(6.75, height=7.6, twist=-28, lean=16, bank=-10, shift=(1, 1), head=(6, 0),
         feet=((-4, 0, -2), (5, 0, 2))),
    body(8.75, height=7.6, twist=-28, lean=16, bank=-10, shift=(1, 1), head=(6, 0),
         feet=((-4, 0, -2), (5, 0, 2))),
    body(14),
]
right = [
    hand(0, *REAR),
    hand(1.5, *WOUND_R, "strike"),
    hand(3.25, *WOUND_R),
    hand(3.75, (128, 4, 48), (178, 4), "wind"),
    hand(5.25, *ACROSS, "pass", via=(90, 2)),
    hand(6.75, (-40, 18, 60), (6, 0), "over"),
    hand(8.75, (-40, 18, 60), (6, 0)),
    hand(14, *REAR),
]
left = [
    hand(0, *LEAD),
    hand(1.5, *BAR, "strike"),
    hand(5.5, *BAR),
    hand(6.75, *COCKED, "pass"),
    hand(8.75, *COCKED),
    hand(14, *LEAD),
]
move = S["move"](14, trunk, right, left, [
    ("slash", "main", 4, 5.25, 1), ("flick", "off", 5.75, 6.75, .5)], {
    "left": Motion((1, 1), over=(.5, 5.25), orbit=(1.3, 120), plants=(
        ("left_toe", 5.25, 8.5), ("right_toe", 6.75, 8.5))),
}, leave=8, beats=(2.5, 4, 4.5, 5.25, 6.75))
