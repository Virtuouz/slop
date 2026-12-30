"""A tucked revolution. Open out of the coil with the blade level."""
from kit import Move, key, spin

move = Move((
    key(0, "guard"),
    key(3.5, "coil", "wind", arm=(-32, 32, 8, 95), blade=(-102, 12)),
    key(6, "coil", twist=-46, arm=(-40, 12, 10, 56), blade=(-78, 0)),
    key(7, "cross", "pass", height=11, lean=8, arm=(22, 28, 16, 40), blade=(4, 0)),
    key(8, "reap", "pass", height=10, arm=(88, 20, 22, 40), blade=(120, 0)),
    key(14, "guard"),
), (6, 8), {"rising": spin()})
