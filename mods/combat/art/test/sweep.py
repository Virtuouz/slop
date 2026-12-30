"""Fold under the guard and reap from the blind side."""
from kit import Motion, Move, key

move = Move((
    key(0, "guard"),
    key(5, "coil", "wind", bank=-22, blade=(-136, -8)),
    key(7, "cross", "pass", height=8, lean=28, blade=(0, -12), eye=(.02, -.46, .84, -52, 12)),
    key(9, "reap", "pass", blade=(110, -6)),
    key(11, "reap", "over", twist=76, blade=(138, 26)),
    key(17, "guard"),
), live=(5, 9), versions={"crouched": Motion(sink=2, plants=(
    ("right_toe", 0, 6), ("left_toe", 6, 13, "pivot")))}, markers={"skim": 7})
