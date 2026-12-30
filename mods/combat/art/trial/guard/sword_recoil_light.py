"""Sword, empty hand. A light blow lands on the ward: the blade is driven in, the body gives and comes back."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import WARD, both

GIVE = WARD | dict(height=8.5, twist=-12, lean=-11, shift=(.5, -3.6), head=(4, 8),
                   hand=(-44, 2, 92), blade=(-112, 72), eye=(-.2, -.24, .5, -100, 74))
BACK = WARD | dict(height=9.5, twist=-28, lean=0, shift=(.5, -1.4), blade=(-86, 58))
keys = (held(0, **WARD), held(1, "strike", **GIVE), held(3, **BACK), held(6, **WARD))
move = Move(keys, live=(1, 2), quiet=True, versions={"still": Motion(plants=both(6))})
beats = (0, 1, 2, 3, 6)
