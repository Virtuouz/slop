"""Sword and shield. Advancing behind the wall: the lead foot steps, the rear foot closes, the plate does not move."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import CARRY, WALL

# The game's own pace behind a raised shield: a fifth of a walk.
SPEED, CYCLE = .043, 12
far = SPEED*CYCLE/.9375*16


def step(tick, right, left, **changes):
    return held(tick, **WALL | dict(feet=((-1.5, 0, -2.5+right), (0, 0, 2.5+left))) | changes)


keys = (
    step(0, .2*far, -.4*far, height=8.6),
    step(3, -.1*far, 0, height=8.9),
    step(6, -.4*far, .2*far, height=8.6),
    step(9, 0, -.1*far, height=8.9),
    step(12, .2*far, -.4*far, height=8.6),
)
move = Move(keys, live=(.25, 11.75), quiet=True, leave=11.75, off=((0, 12, CARRY),), versions={"forward": Motion(
    (0, SPEED*11.5), plants=(("left_toe", 0, .5), ("left_heel", 5.5, 8.5), ("left_toe", 8.5, 12),
                             ("right_heel", 0, 3), ("right_toe", 3, 6.5), ("right_heel", 11.5, 12)))})
beats = (0, 3, 6, 9, 12)
