"""Drive the point through a deep arch and let the wrist close on the way down."""
from dataclasses import replace
from pathlib import Path
import runpy

study = runpy.run_path(str(Path(__file__).with_name("spine.py")))["move"]
arch = study.versions["after"]
wrists = {12: (-14, 10, 0), 18: (-12, 12, 0), 32: (42, 0, 0),
          38: (56, 0, 0), 46: (86, -6, 0), 52: (70, -12, 0)}
edits = {tick: dict(arch.edits[tick], wrist=wrist) for tick, wrist in wrists.items()}
move = replace(study, versions={"arch": replace(arch, edits=edits)}, beats=(15, 35, 46, 54))
