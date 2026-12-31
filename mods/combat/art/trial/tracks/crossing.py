"""The close blade rises through the guard while the far one drops to belt height."""
from kit import Motion, Move
from kit.twin import DAGGER, body, hand, phrase, ready

rear = (34, 40, 90), (102, -18)
lead = (-32, 35, 84), (-90, 18)
guard = ready(10, 0, 6, rear, lead)
trunk = [
    body(0),
    body(6, "strike", twist=28, lean=12, bank=-9),
    body(14, twist=-34, face=-12, lean=11, bank=7),
    body(21, "wind", twist=-22, lean=5, bank=6),
    body(26, "strike", twist=38, face=27, bank=-9, head=(-18, 0)),
    body(30, twist=34, face=24, bank=-6, head=(-16, 0)),
    body(38),
]
legs = [
    body(0),
    body(4, height=8, shift=(-1, -1), feet=((0, 0, -1), (0, 2, 0))),
    body(10, "strike", height=9, feet=((4, 3, -2), (2, 0, 2))),
    body(15, height=8, feet=((-1, 0, 2), (2, 0, 0))),
    body(19, height=10, feet=((1, 0, 0), (1, 2, 1))),
    body(24, height=8, feet=((-1, 2, 1), (2, 3, 2))),
    body(28, height=7.8, feet=((-2, 0, 1), (1, 0, 2))),
    body(38),
]
right = [
    hand(0, *rear),
    hand(7, (40, 2, 102), (105, 36), "strike"),
    hand(15, (-18, -5, 125), (-38, 48)),
    hand(22, (24, 42, 98), (52, -5)),
    hand(28, (20, 39, 90), (54, 4), "pass"),
    hand(38, *rear),
]
left = [
    hand(0, *lead),
    hand(9, (-65, 48, 80), (-118, -22)),
    hand(16, (-38, 32, 90), (-88, 6), "strike"),
    hand(20, (-54, 36, 82), (-92, 2)),
    hand(23, (-25, 5, 95), (-48, 84), "wind"),
    hand(26, (32, -8, 80), (36, 32), "strike"),
    hand(30, (35, -6, 84), (42, 26)),
    hand(38, *lead),
]
motion = Motion(route=((0, 0, 0, 0, "pass"), (4, .08, 0, .1, "wind"),
                       (14, .85, 0, .46, "strike"), (19, 1, 0, .52, "settle"),
                       (23, .76, .3, .64, "strike"), (27, .48, 0, .74, "wind"),
                       (38, .48, 0, .74, "pass")))
move = Move(phrase(38, trunk, right, left, guard, legs=legs), (22, 26),
            {"still": motion}, style={"guard": guard}, kind=DAGGER, leave=35,
            blows=(("cross", "off", 22, 26, 1),), markers={"blend_end": 3})
