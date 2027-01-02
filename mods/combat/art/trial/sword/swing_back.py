"""One-handed first-person study using the sword's standing back cut."""
from dataclasses import replace
from pathlib import Path
import runpy

from kit import Span
from kit.table import COLUMNS

back = runpy.run_path(str(Path(__file__).with_name("two.py")))["move"]
move = replace(back, derive_eye=True, live=(Span("cut", *back.live, swing="left"),))
