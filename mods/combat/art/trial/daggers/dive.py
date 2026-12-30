"""Falling 1. The dive. The fighter tips past level and comes down head first behind both
blades held together above the head as one spike. The lead blade is the point that arrives.
The rear blade is driven in beside it a quarter tick later, and then the knees come up and
the body folds into the tuck it lands and rolls out of.

Drawn upright and tipped by the motion: what is above the head here is below it in the air."""
from pathlib import Path
import runpy

from kit import dive
from kit.twin import body, hand

S = runpy.run_path(str(Path(__file__).with_name("stance.py")))
LEAD, REAR = S["LEAD"], S["REAR"]

SPIKE_L = (-30, -66, 128), (-6, 78)
SPIKE_R = (30, -58, 130), (6, 70)
SEE_L, SEE_R = (-.22, -.34, .75, -6, -24), (.22, -.3, .75, 6, -24)

trunk = [
    body(0),
    body(1.25, "strike", height=13, twist=0, lean=-6, bank=0, shift=(0, 0), head=(0, -40),
         feet=((1, .5, -1), (-1, 1, 1))),
    body(5.25, "pass", height=13, twist=0, lean=-12, bank=0, shift=(0, 0), head=(0, -44),
         feet=((1, .5, -1), (-1, 1, 1))),
    body(7, height=9, twist=10, lean=50, bank=0, shift=(0, 0), head=(0, -6),
         feet=((0, 6, 2), (0, 7, 3))),
    body(8.75, height=9, twist=10, lean=50, bank=0, shift=(0, 0), head=(0, -6),
         feet=((0, 6, 2), (0, 7, 3))),
    body(12),
]
left = [
    hand(0, *LEAD),
    hand(1.25, *SPIKE_L, "strike", eye=SEE_L),
    hand(3.25, *SPIKE_L, eye=SEE_L),
    hand(4.5, (-30, -68, 90), (-6, 78), "pass", eye=(-.2, -.4, .8, -6, -40)),
    hand(5.25, (-30, -68, 90), (-6, 78), eye=(-.2, -.4, .8, -6, -40)),
    hand(7, (-20, 30, 120), (-40, 50)),
    hand(8.75, (-20, 30, 120), (-40, 50)),
    hand(12, *LEAD),
]
right = [
    hand(0, *REAR),
    hand(1.25, *SPIKE_R, "strike", via=(90, 40), eye=SEE_R),
    hand(3.5, *SPIKE_R, eye=SEE_R),
    hand(4.75, (30, -60, 92), (6, 70), "pass", eye=(.2, -.36, .8, 6, -40)),
    hand(5.25, (30, -60, 92), (6, 70), eye=(.2, -.36, .8, 6, -40)),
    hand(7, (36, 42, 110), (150, -40)),
    hand(8.75, (36, 42, 110), (150, -40)),
    hand(12, *REAR),
]
move = S["move"](12, trunk, right, left, [
    ("point", "off", 3.25, 4.5, 1), ("drive", "main", 3.5, 4.75, 1)], {
    "falling": dive(tuck=1),
}, leave=7, beats=(3, 3.25, 4, 5.25, 8), markers={"blend_end": 1.25})
