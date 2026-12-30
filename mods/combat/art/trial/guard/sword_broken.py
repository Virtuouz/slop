"""Sword, empty hand. The guard breaks: the blade is smashed wide, the fighter reels back doubled over, and needs the whole second to stand up again."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import BALANCE, IDLE, WARD

SMASH = WARD | dict(height=8.6, twist=58, lean=-20, bank=12, shift=(-1, -4), head=(-20, 14),
                    hand=(96, 20, 24), blade=(128, -8), free=(-70, 50, 0, 30),
                    eye=(.9, -.3, .4, 120, -8), feet=((0, 2.5, 1), (1.5, 0, -3.5)))
DOWN = WARD | dict(height=6.6, twist=24, lean=48, bank=-8, shift=(0, -.5), head=(-6, 14),
                   hand=(84, 40, 30), blade=(40, -4), free=(-60, 76, 0, 16),
                   eye=(.5, -.8, .5, 40, -50), feet=((-1, 0, -2), (2.5, 0, 1.5)))
keys = (held(0, **WARD), held(1.5, "strike", **SMASH), held(6, **DOWN),
        held(13, **DOWN | dict(height=7, lean=42, head=(-2, 8))), held(20, **IDLE))
move = Move(keys, live=(1.5, 2), open=True, quiet=True, off=((1, 14, BALANCE),), versions={
    "still": Motion((0, -.5), over=(.5, 7), plants=(
        ("right_toe", 0, .5), ("right_toe", 5, 20),
        ("left_toe", 0, 2.5), ("left_toe", 7, 20)))})
beats = (0, 1.5, 4, 6, 13, 20)
