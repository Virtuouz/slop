"""The heavy. Both blades are turned over in the fists as the fighter sinks, then a short
jump straight up, back arched. The lead blade goes out wide and is hooked in flat at the
shoulder line as the fighter starts down: that is the pin. The rear blade, held above the
head, is hammered straight down behind it with the whole body as it lands."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

SUNK_R = (50, 60, 110), (40, -50)
SUNK_L = (-50, 60, 110), (-40, -50)
UP_R = (26, -72, 70), (24, -22)       # reversed, above the head, points forward and down
UP_L = (-96, -30, 96), (-150, -10)   # the lead blade out wide, to hook in
IN_R = (10, 38, 44), (150, -40)
IN_L = (40, 26, 92), (-4, -14)      # hooked across at the shoulder line: the pin

trunk = [
    body(0),
    body(3, "settle", height=6, twist=24, lean=30, bank=0, shift=(0, 0), head=(-4, -8),
         feet=((0, 0, -2), (0, 0, 3))),
    body(6, "strike", height=14.5, twist=30, lean=-28, bank=0, shift=(0, -1), head=(-6, 14),
         feet=((0, 5, -3), (0, 6.5, 1))),
    body(8.5, "pass", height=15, twist=34, lean=-32, bank=0, shift=(0, -1), head=(-6, 16),
         feet=((0, 6, -4), (0, 7.5, 0))),
    body(10.5, "pass", height=5.2, twist=-30, lean=58, bank=0, shift=(0, 3), head=(6, -14),
         feet=((-1, 0, -3), (1, 0, 5))),
    body(14, "over", height=5, twist=-34, lean=60, bank=0, shift=(0, 3), head=(6, -14),
         feet=((-1, 0, -3), (1, 0, 5))),
    body(22),
]
right = [
    hand(0, *REAR),
    hand(3, *SUNK_R),
    hand(6, *UP_R, "strike"),
    hand(9, (28, -76, 72), (26, -18)),
    hand(10.5, *IN_R, "wind", via=(84, -74)),
    hand(14, (8, 40, 42), (154, -38), "over"),
    hand(22, *REAR),
]
left = [
    hand(0, *LEAD),
    hand(3, *SUNK_L),
    hand(6, *UP_L, "strike"),
    hand(8.5, (-100, -32, 98), (-154, -8)),
    hand(9.75, *IN_L, "pass", via=(-80, -12)),
    hand(14, (46, 28, 90), (4, -14), "over"),
    hand(22, *LEAD),
]
move = S["move"](22, trunk, right, left, [
    ("pin", "off", 8.75, 9.75, 1), ("hammer", "main", 9.5, 10.5, 2)], {
    "still": Motion((0, .3), over=(8.5, 10.5), plants=(
        ("right_toe", 0, 3.5), ("left_toe", 0, 3.5), ("right_toe", 10.5, 22),
        ("left_toe", 10.5, 17))),
    "forward": Motion((0, 1), over=(4, 10.25), plants=(("right_toe", 11, 17), ("left_toe", 11, 17))),
    "back": Motion((0, -0.8), over=(4, 10.25), plants=(("right_toe", 11, 17), ("left_toe", 11, 17))),
    "left": Motion((0.8, 0), over=(4, 10.25), plants=(("right_toe", 11, 17), ("left_toe", 11, 17))),
    "right": Motion((-0.8, 0), over=(4, 10.25), plants=(("right_toe", 11, 17), ("left_toe", 11, 17))),
}, leave=14, beats=(8.5, 9, 10, 12, 17), markers={})
