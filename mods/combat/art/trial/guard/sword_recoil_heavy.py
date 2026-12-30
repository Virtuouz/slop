"""Sword, empty hand. A heavy blow lands on the ward: the blade is beaten to the shoulder, the boots slide, the empty arm is thrown out, and the fighter digs in and comes back."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import BALANCE, FLUNG, WARD

HIT = WARD | dict(height=8.2, twist=4, lean=-17, bank=5, shift=(.5, -4.2), head=(-2, 12),
                  hand=(-36, -4, 108), blade=(-128, 78), free=FLUNG,
                  eye=(-.24, -.3, .46, -110, 78), feet=((0, 1.2, 3.5), (1.5, 0, -3)))
DIG = WARD | dict(height=7.4, twist=-30, lean=9, shift=(.5, -1), head=(8, -6),
                  hand=(-50, 12, 74), blade=(-84, 52), free=(-140, 56, 0, 20),
                  feet=((0, 0, 2), (1.5, 0, -4.5)))
RISE = WARD | dict(height=9.6, lean=-1, blade=(-88, 66))
keys = (held(0, **WARD), held(1.25, "strike", **HIT), held(4, **DIG), held(7, **RISE),
        held(10, **WARD))
move = Move(keys, live=(1.25, 2), quiet=True, off=((1, 6, BALANCE),), versions={"still": Motion(
    (0, -.35), over=(.25, 4), plants=(
        ("right_toe", 0, .25), ("right_toe", 4, 10),
        ("left_toe", 0, .25), ("left_toe", 4, 10)))})
beats = (0, 1.25, 2.5, 4, 7)
