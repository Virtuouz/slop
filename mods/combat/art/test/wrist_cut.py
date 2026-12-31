"""Release the point into line with the extended arm, then let it lead the recovery."""
from kit import Motion, Move, key

move = Move((
    key(0, "guard", wrist=(12, 0, 0)),
    key(8, "crown", arm=(38, -47, 15, 70), blade=(36, 134), wrist=(-8, 18, 0)),
    key(12, "cross", "wind", arm=(12, -27, 8, 32), blade=(12, 78), wrist=(32, 8, 0)),
    key(14, "cross", "pass", arm=(0, 0, 0, 0), blade=(0, 0), wrist=(90, 0, 0)),
    key(16, "bury", "pass", arm=(-20, 36, -8, 18), blade=(-24, -42), wrist=(82, -12, 0)),
    key(20, "bury", arm=(-32, 54, -12, 39), blade=(-47, -27), wrist=(45, -18, 5)),
    key(32, "guard", wrist=(12, 0, 0)),
), live=(13, 15), versions={"still": Motion()})
