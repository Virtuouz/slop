"""Sword and shield. The shove with the beat it wants: two ticks held on the gather before the drive. A proposal: the engine's reply is five ticks with danger from one to two."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Move
from poses import CARRY
from shield_shove import motion, phrase

keys, live = phrase(2)
move = Move(keys, live=live, quiet=True, off=((0, 7, CARRY),), versions={"still": motion(2)})
beats = (0, .5, 2.75, 3.5, 4.25, 5, 7)
