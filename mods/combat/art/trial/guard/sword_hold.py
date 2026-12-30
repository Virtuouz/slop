"""Sword, empty hand. The ward held: it breathes, and the weight stays on the rear leg."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import WARD, both

IN = WARD | dict(height=9.5, lean=-5, twist=-22, blade=(-88, 65), hand=(-50, 4, 66))
OUT = WARD | dict(height=8.9, lean=-3, twist=-26, blade=(-92, 59), hand=(-51, 8, 67))
keys = (held(0, **WARD), held(10, **IN), held(20, **WARD), held(30, **OUT), held(40, **WARD))
move = Move(keys, live=(19, 21), quiet=True, versions={"still": Motion(plants=both(40))})
beats = (0, 10, 20, 30, 40)
