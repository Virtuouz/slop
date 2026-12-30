"""Sword, empty hand. The counter cut with the beat it wants: two ticks held on the deflection before the cut. A proposal: the engine's reply is five ticks with danger from one to two."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent))
from kit import Move
from sword_counter import motion, phrase

keys, live = phrase(2)
move = Move(keys, live=live, versions={"still": motion(2)})
beats = (0, .5, 2.5, 3.5, 4, 5, 7)
