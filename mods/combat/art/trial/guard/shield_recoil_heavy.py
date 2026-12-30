"""Sword and shield. A heavy blow lands on the plate: the fighter is rocked onto the rear leg behind it, the sword swings out as the counterweight, and the wall surges back. The boots do not move."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import CARRY, WALL, both

HIT = WALL | dict(height=7.5, twist=10, lean=-9, bank=-4, shift=(-.5, -4.4), head=(-6, 12),
                  hand=(128, 36, 22), blade=(176, 8), free=(0, 34, -20, 114),
                  shield=(0, 96, 0), eye_off=(-.4, -.5, .36))
SURGE = WALL | dict(height=8.2, twist=40, lean=16, shift=(-.5, -.4), head=(-16, -2),
                    hand=(112, 70, 26), blade=(150, -36), free=(12, 14, -20, 48),
                    shield=(0, 78, 0), eye_off=(-.44, -.4, .62))
keys = (held(0, **WALL), held(1.25, "strike", **HIT), held(3, **HIT | dict(height=7.3, lean=-7)),
        held(6, **SURGE), held(10, **WALL))
move = Move(keys, live=(1.25, 2), quiet=True, off=((0, 10, CARRY),),
            versions={"still": Motion(plants=(
                ("right_toe", 0, 10), ("left_toe", 0, .5), ("left_heel", .5, 5), ("left_toe", 5, 10)))})
beats = (0, 1.25, 3, 6, 10)
