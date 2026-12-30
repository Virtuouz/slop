"""Sword and shield. The wall comes down: the plate swings back to the side."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import CARRY, READY, WALL, both

keys = (
    held(0, **WALL),
    held(2, "strike", **READY | dict(height=10.5, twist=10, blade=(38, 74))),
    held(4, **READY),
)
move = Move(keys, live=(2, 3), open=True, quiet=True, off=((0, 4, CARRY),),
            versions={"still": Motion(plants=both(4))})
beats = (0, 1, 2, 3, 4)
