"""Sword, empty hand. Walking under the ward at half speed: the legs prowl, the blade does not move."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Motion, Move, held
from poses import WARD

# Half of a walk: .108 blocks a tick. Each foot is down for a little over half the cycle.
SPEED, CYCLE = .108, 10
far = SPEED*CYCLE/.9375*16  # pixels the body passes over a planted foot in one cycle


def step(tick, right, left, **changes):
    return held(tick, **WARD | dict(feet=((0, 0, right), (1.5, 0, left))) | changes)


keys = (
    step(0, -.65*far*.55, .35*far*.55, height=8.5),
    step(2.5, 0, 0, height=8.8, twist=-28),
    step(5, .35*far*.55, -.65*far*.55, height=8.5),
    step(7.5, 0, 0, height=8.8, twist=-20),
    step(10, -.65*far*.55, .35*far*.55, height=8.5),
)
move = Move(keys, live=(.25, 9.75), quiet=True, leave=9.75, versions={"forward": Motion(
    (0, SPEED*9.5), plants=(("right_toe", 0, .5), ("right_heel", 4.5, 5.25), ("right_toe", 5.25, 10),
                            ("left_heel", 0, 1.5), ("left_toe", 1.5, 5.5), ("left_heel", 9.5, 10)))})
beats = (0, 2.5, 5, 7.5, 10)
