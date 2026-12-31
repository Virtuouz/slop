"""Rehearse the same vault over a seven-block ledge, with or without a hit."""
from dataclasses import replace
from pathlib import Path
import runpy

from kit.table import COLUMNS

study = runpy.run_path(str(Path(__file__).parents[1]/"flight/stress.py"))
# The feet start seven blocks above the floor. Keep the hang, accelerate down.
motion = replace(study["motion"], fall_bonus={}, ease_lift=False,
                 lift=((0, 7), (4, 7), (8, 10.2), (11, 11.55), (14, 12), (29, 12),
                       (32, 11), (35, 8), (37, 4.5), (39, 0)))
move = replace(study["move"], versions=dict(test=motion), impact=2)
steps = {"one": {c: "plunge.py" if c == "still" else "fallback one still" for c in COLUMNS}}
