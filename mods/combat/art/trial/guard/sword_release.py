"""Sword, empty hand. The ward comes down into the ready stance."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import IDLE, WARD, both

keys = (
    held(0, **WARD),
    held(2, "strike", **IDLE | dict(height=10.5, twist=24, blade=(38, 74))),
    held(4, **IDLE),
)
move = Move(keys, live=(2, 3), open=True, quiet=True, versions={"still": Motion(plants=both(4))})
beats = (0, 1, 2, 3, 4)
