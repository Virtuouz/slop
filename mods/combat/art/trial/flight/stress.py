"""One disposable mace move in every slot. Bake with sketch.py set --stage."""
from pathlib import Path
from dataclasses import replace
import runpy

from kit import Motion
from kit.table import COLUMNS

# Reuse our trial poses relative to the moving feet. Stretch the bow across the hang.
vault = runpy.run_path(str(Path(__file__).parent.parent/"hammer/vault.py"))
times = {9: 11, 9.5: 12, 10: 14, 12.5: 29, 14: 34, 14.5: 36, 14.75: 37}


def local(key):
    t = key.tick
    if t >= 15.5:
        return replace(key, tick=t+23.5)
    if t <= 4:
        return key
    pose = key.changes
    up = pose["height"]-10.5
    z = pose["shift"][1]
    feet = tuple((x, y-up, f-z) for x, y, f in pose["feet"])
    return replace(key, tick=times.get(t, t),
                   changes=pose | dict(height=10.5, shift=(0, 0), feet=feet))


motion = Motion((0, 12), over=(0, 39), lift=((4, 0), (14, 5), (29, 5), (39, 0)),
                relative=True, fall_bonus={}, ease_lift=True, cross_edges=True,
                plants=(("right_toe", 39, 40.5), ("left_toe", 39, 40.5)))
move = replace(vault["move"], keys=tuple(map(local, vault["keys"])), live=(36, 39.25),
               leave=40.5, markers=dict(apex=14, drop=29, land=39), versions=dict(test=motion))
steps = {"one": {c: "stress.py" if c == "still" else "fallback one still" for c in COLUMNS}}
