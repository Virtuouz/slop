"""Sword and shield. The wall held: it breathes behind the plate, and the weight stays on the rear leg."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import CARRY, WALL, both

IN = WALL | dict(height=9.1, lean=6, twist=28, free=(8, 20, -20, 76), blade=(160, -20))
OUT = WALL | dict(height=8.5, lean=8, twist=32, free=(8, 24, -20, 80), blade=(156, -28))
keys = (held(0, **WALL), held(10, **IN), held(20, **WALL), held(30, **OUT), held(40, **WALL))
move = Move(keys, live=(19, 21), quiet=True, off=((0, 40, CARRY),),
            versions={"still": Motion(plants=both(40))})
beats = (0, 10, 20, 30, 40)
