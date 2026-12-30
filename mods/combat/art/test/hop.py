"""Hang above the guard, then drop the point like a falling star."""
from kit import CONTEXTS, Move, key

move = Move((
    key(0, "guard"),
    key(4, "crown", "wind", bank=24, blade=(54, 135)),
    key(5, "cross", "pass", arm=(12, -16, 16, 38), blade=(15, 62)),
    key(6, "cross", "pass", lean=38, blade=(0, -18), eye=(.12, -.33, .88, -20, 20)),
    key(8, "bury", "over"),
    key(15, "guard"),
), live=(4, 8), versions={"airborne": CONTEXTS["airborne"]}, markers={"fall": 5})
