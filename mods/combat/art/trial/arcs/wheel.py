"""Apply two different root paths to the existing local poses."""
from dataclasses import replace
from pathlib import Path
import runpy

from kit import Motion

wheel = runpy.run_path(str(Path(__file__).parents[1]/"hammer/air_wheel.py"))["move"]
move = replace(wheel, versions={
    "drop": Motion((0, 4), fall_bonus={}, over=(0, 17.25), tuck=.5, relative=True,
                   lift=((0, 1.25), (1, 1.2), (2, 1.05), (3, .8), (4, .45))),
    "hop": Motion((0, 3), over=(0, 17.25), tuck=.5, relative=True,
                  lift=((1, 0), (2, .45), (3, .8), (4, 1), (5, 1), (6, .8),
                        (7, .45), (8, 0), (9, 0), (10, .95), (11, 1.55),
                        (12, 1.85), (13, 1.75), (14, 1.3), (15, .55), (15.5, 0))),
})
