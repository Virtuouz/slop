"""The vault over a seven-block ledge. The floor sets the length of the fall."""
from dataclasses import replace
from pathlib import Path
import runpy

from kit.table import COLUMNS

vault = runpy.run_path(str(Path(__file__).parents[1]/"flight/vault.py"))
move = replace(vault["move"], impact=2)
steps = {"one": {c: "plunge.py" if c == "still" else "fallback one still" for c in COLUMNS}}
