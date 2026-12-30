"""Sword and shield. The wall goes up: the plate is in front in a tick and a half."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import CARRY, READY, WALL, both

keys = (
    held(0, **READY),
    held(1.5, "strike", **WALL | dict(height=8.1, lean=11, free=(12, 14, -20, 60))),
    held(3, **WALL | dict(height=9.1, lean=5, free=(6, 24, -20, 84))),
    held(5, **WALL),
)
move = Move(keys, live=(1.5, 2), open=True, quiet=True, off=((0, 5, CARRY),),
            versions={"still": Motion(plants=both(5))})
beats = (0, 1, 1.5, 3, 5)
