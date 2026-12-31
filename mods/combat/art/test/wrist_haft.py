"""Counterturn the hands on a single haft through the lift and drop."""
from kit import Motion, Move
from kit.hammer import HAMMER, STYLE, hold


def grip(t, ease, height, lean, twist, at, elevation, bend, turn):
    return hold(t, ease, exact=True, height=height, lean=lean, twist=twist,
                grip=at, blade=(52, elevation), off=-4.6, turn=0,
                wrist=(bend, turn, 0), off_wrist=(bend-12, -turn, 0))


move = Move((
    grip(0, "settle", 9, 10, -12, (1, 8, 9), 34, 15, 12),
    grip(9, "settle", 10, -4, 4, (0, 13, 6.6), 86, -15, 34),
    grip(16, "settle", 11, -6, -6, (0, 13.5, 6.8), 99, -32, 52),
    grip(21, "wind", 10, -2, 2, (0, 14, 7), 91, 0, 28),
    grip(25, "pass", 8, 18, -12, (2, 9, 11), 23, 52, -8),
    grip(28, "strike", 7, 32, -20, (2, 7, 12), 6, 65, -24),
    grip(40, "settle", 9, 10, -12, (1, 8, 9), 34, 15, 12),
), weapon=HAMMER, style=STYLE, live=(24, 27), versions={"still": Motion()})
