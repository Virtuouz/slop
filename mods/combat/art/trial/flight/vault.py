"""Use the vault drawing on a single launch. The same throw clears the ledge."""
from dataclasses import replace
from pathlib import Path
import runpy

from kit import Motion
from kit.table import COLUMNS

study = runpy.run_path(str(Path(__file__).with_name("stress.py")))
# Unfold out of the plant, reach full extension at the crest, then fold into the blow.
times = {11: 12, 12: 15, 14: 20, 29: 25, 34: 32}
keys = tuple(replace(key, tick=times.get(key.tick, key.tick)) for key in study["move"].keys)
motion = Motion(relative=True, fall_bonus={}, plants=study["motion"].plants,
                ballistic=dict(launch=[4, 0, .625, .375], gravity=.0390625,
                               apex=20, fall=25, landing=39))
move = replace(study["move"], keys=keys, markers=dict(apex=20, drop=25, land=39),
               versions=dict(sprinting=motion))
steps = {"one": {c: "vault.py" if c == "still" else "fallback one still" for c in COLUMNS}}
