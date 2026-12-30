"""Sword and shield. A light blow lands on the plate: it is driven to the chest and pushed straight back out. The boots do not move."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import CARRY, WALL, both

GIVE = WALL | dict(height=8.4, twist=22, lean=2, shift=(-.5, -3.2), head=(-10, 9),
                   free=(4, 28, -20, 100), shield=(0, 90, 0), eye_off=(-.42, -.46, .42))
BACK = WALL | dict(height=9, twist=34, lean=11, shift=(-.5, -1.2), free=(10, 18, -20, 62),
                   shield=(0, 80, 0), eye_off=(-.44, -.42, .58))
keys = (held(0, **WALL), held(1, "strike", **GIVE), held(3, **BACK), held(6, **WALL))
move = Move(keys, live=(1, 2), quiet=True, off=((0, 6, CARRY),),
            versions={"still": Motion(plants=both(6))})
beats = (0, 1, 2, 3, 6)
