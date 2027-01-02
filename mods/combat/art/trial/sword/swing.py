"""One-handed first-person study using the sword's first two standing cuts."""
from dataclasses import replace
from pathlib import Path
import runpy

from kit import Span
from kit.table import COLUMNS

opener = runpy.run_path(str(Path(__file__).with_name("one.py")))["move"]
move = replace(opener, derive_eye=True, live=(Span("cut", *opener.live, swing="fall_right"),))
steps = {
    "one": dict.fromkeys(COLUMNS, "fallback one still") | {"still": "swing.py still"},
    "two": dict.fromkeys(COLUMNS, "fallback two still") | {"still": "swing_back.py still"},
}
