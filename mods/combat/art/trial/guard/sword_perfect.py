"""Sword, empty hand. The perfect block, when no reply follows: the standing blade is slapped flat, a level bar past the far shoulder, and held there for three ticks."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import COIL, WARD, both

keys = (
    held(0, **WARD),
    held(1, "strike", **COIL),
    held(4, **COIL | dict(height=7.8, twist=-57, blade=(-102, 2))),
    held(6, **WARD),
)
move = Move(keys, live=(1, 4), quiet=True, versions={"still": Motion(plants=both(6))})
beats = (0, .5, 1, 4, 6)
