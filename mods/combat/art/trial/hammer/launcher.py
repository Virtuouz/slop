"""Row 1 from the crouch. The launcher: the lowest start and the highest end.

The head is already skimming the floor behind. It is swept low round the weapon side, a
hand above the ground the whole way to the front, and there it turns straight up: live from
7 as it climbs. It takes the fighter along, from the deepest crouch to a block off the
floor, and what it struck goes up ahead of it."""
from pathlib import Path
import sys

from kit import Motion, Move
from kit.hammer import HAMMER, STYLE, feet, hold, phrase

sys.path.insert(0, str(Path(__file__).parent))

LOW = feet((5.5, 0, -4.5), (-4.5, 0, 7))
keys = phrase(
    hold(0, pose="crouch"),
    # Lower still. The hips wind against the head.
    hold(2.5, "wind", "crouch", height=6.6, twist=44, lean=30, shift=(0, 1.5), head=(-2, 2),
         grip=(8.4, 3.4, 1.5), blade=(160, 3), off=-5, faces="across", feet=LOW),
    # The low sweep, skimming.
    hold(5, "wind", "crouch", height=6.2, twist=8, lean=36, bank=8, shift=(-.5, 2.5),
         head=(8, 2), grip=(8.6, 3.6, 5.5), blade=(96, -3), off=-6, faces="ahead", feet=LOW),
    hold(6.25, "pass", "crouch", height=6.6, twist=-30, lean=30, bank=4, shift=(0, 2.5),
         head=(14, -4), grip=(5, 4.4, 10), blade=(34, 3), off=-6.5, faces=(-.8, .2, .55),
         feet=LOW),
    # It turns up. The legs go off like a spring.
    hold(7, "pass", "crouch", height=8.6, twist=-40, lean=18, shift=(.5, 2), head=(14, -12),
         grip=(2.5, 6.6, 10.5), blade=(12, 18), off=-6.5, faces="up", feet=LOW),
    hold(8, "pass", "crouch", height=12.4, twist=-36, lean=0, shift=(1, 1.5), head=(12, -26),
         grip=(2.5, 10.6, 8.5), blade=(2, 48), off=-6.5, faces=(0, .7, -.7),
         feet=feet((5, .6, -4.5), (-4, .2, 6.5))),
    hold(9, "pass", "crouch", height=18, twist=-30, lean=-14, shift=(1, .5), head=(10, -34),
         grip=(3, 13.4, 5), blade=(0, 82), off=-7, faces="ahead",
         feet=feet((4.5, 6.5, -5), (-3.5, 5, 5))),
    # The top, a block up, the head past upright and the fighter hanging from it.
    hold(11, "over", "crouch", height=24, twist=-20, lean=-22, shift=(1, 0), head=(6, -30),
         grip=(3.4, 14.4, 2), blade=(0, 104), off=-7, faces="ahead",
         feet=feet((4.5, 13.5, -3), (-3.5, 11, 5))),
    hold(13, "settle", "crouch", height=23.8, twist=-14, lean=-22, head=(4, -28),
         grip=(3.6, 14.3, 2), blade=(6, 106), off=-7, faces="ahead",
         feet=feet((4.5, 12, -5), (-3.5, 11, 5))),
    # Down, the head falling behind the weapon shoulder.
    hold(16, "wind", "crouch", height=12, twist=48, lean=2, head=(-4, -6),
         grip=(6.5, 10.5, 2), blade=(152, 60), off=-5.5, faces="across",
         feet=feet((4.5, 1, -5.5), (-3, .6, 6.5))),
    hold(19, "pass", "crouch", height=7, twist=74, lean=22, grip=(7.8, 5, -.5),
         blade=(170, 12), off=-4.6, faces="across", head=(-10, 8)),
    hold(20.5, "settle", "crouch"),
)
move = Move(keys, live=(7, 9), leave=11, weapon=HAMMER, style=STYLE, versions={
    "crouched": Motion((0, .4), over=(6.5, 10),
                       lift=((8, 0), (9, 5/16), (11, 11/16), (13, 11/16), (16, 0)), plants=(
        ("right_toe", 0, 1), ("left_toe", 0, 1), ("right_toe", 5, 6.25), ("left_toe", 5, 6.25),
        ("right_toe", 19.5, 20.5), ("left_toe", 19.5, 20.5))),
})
