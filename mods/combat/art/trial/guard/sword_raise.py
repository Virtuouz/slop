"""Sword, empty hand. The ward goes up: there in a tick and a half, past it, and settled."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import IDLE, WARD, both

keys = (
    held(0, **IDLE),
    held(1.5, "strike", **WARD | dict(height=8.4, lean=-8, hand=(-56, 0, 74), blade=(-96, 50))),
    held(3, **WARD | dict(height=9.5, lean=-2, blade=(-88, 66))),
    held(5, **WARD),
)
move = Move(keys, live=(1.5, 2), open=True, quiet=True, versions={"still": Motion(plants=both(5))})
beats = (0, 1, 1.5, 3, 5)
