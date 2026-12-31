"""Temporary contact-free lap from the existing orbit study."""
from pathlib import Path
import runpy

from kit import Motion, Move
from kit.hammer import HAMMER, STYLE

ring = runpy.run_path(str(Path(__file__).with_name("orbit.py")))["ring"]
move = Move(tuple(ring(t, 18*t) for t in range(0, 21, 4)),
            live=(0, 20), quiet=True, weapon=HAMMER, style=STYLE,
            versions={"still": Motion()})
