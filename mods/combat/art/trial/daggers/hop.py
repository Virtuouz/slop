"""Rising 1. The corkscrew. The fighter throws itself level, head first along its way, and
turns once about its own long axis. The arms stay tight to the ribs with the blades out to
either side like fins, so the turn itself cuts with the right fin. As the turn runs out the left
blade is let go out of it as a hook, the way the body was already turning."""
from pathlib import Path
import runpy

from kit import Motion
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

from kit import barrel

FIN_L = (-64, 34, 112), (-96, 4)
FIN_R = (64, 34, 112), (96, 4)

trunk = [
    body(0),
    body(1.25, "strike", height=13, twist=0, lean=4, bank=0, shift=(0, 0), head=(0, -30),
         feet=((0, .5, -1), (0, 1, 1))),
    body(5.5, "pass", height=13, twist=0, lean=0, bank=0, shift=(0, 0), head=(0, -44),
         feet=((1, .5, -1), (-1, 1, 1))),
    body(7.75, height=11, twist=0, lean=16, bank=0, shift=(0, 0), head=(0, -10),
         feet=((0, 3, -3), (0, 4, 3))),
    body(12),
]
left = [
    hand(0, *LEAD),
    hand(1.25, *FIN_L, "strike"),
    hand(4, (-66, 30, 108), (-100, 0)),
    hand(4.25, (-58, 28, 106), (-92, 2), "wind"),
    hand(5.5, (70, 14, 94), (34, 6), "pass", via=(-30, 4)),
    hand(7.75, (70, 14, 94), (34, 6)),
    hand(12, *LEAD),
]
right = [
    hand(0, *REAR),
    hand(1.25, *FIN_R, "strike"),
    hand(5.5, (66, 30, 108), (100, 0)),
    hand(12, *REAR),
]
move = S["move"](12, trunk, right, left, [
    ("fin", "main", 3.25, 4.25, 1), ("hook", "off", 4.5, 5.5, 1)], {
    "rising": barrel(tuck=1),
}, leave=7, beats=(1.25, 3.25, 4.5, 5.5, 8), markers={"blend_end": 1.25})
