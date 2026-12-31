"""Rehearse the vault with both arms from the body drawing."""
from dataclasses import replace
from pathlib import Path
import runpy
from kit.table import COLUMNS

hammer = Path(__file__).parent/"hammer"
move = replace(runpy.run_path(str(hammer/"vault.py"))["move"], derive_eye=True)
one = dict.fromkeys(COLUMNS, "fallback one still")
one.update(still="hammer/scoop.py still", sprint="eye.py")
steps = {"one": one}
