"""Sword and shield. The perfect block, when no reply follows: the rim snaps up and out into the blow and is held there for three ticks."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import CARRY, WALL, both

SNAP = WALL | dict(height=10.2, twist=44, lean=10, shift=(-.5, -.4), head=(-20, -6),
                   hand=(128, 48, 14), blade=(172, -4),
                   free=(0, -24, -20, 40), shield=(-24, 52, 0), eye_off=(-.3, -.12, .62))
keys = (held(0, **WALL), held(1, "strike", **SNAP),
        held(4, **SNAP | dict(height=9.4, shield=(-20, 60, 0))), held(6, **WALL))
move = Move(keys, live=(1, 4), quiet=True, off=((0, 6, CARRY),),
            versions={"still": Motion(plants=both(6))})
beats = (0, .5, 1, 4, 6)
