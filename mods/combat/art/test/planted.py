"""P2 replay. Reuse the shipped sword keys, adding only P1 metadata."""
import json
from pathlib import Path
import sys

mod = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(mod / "art/clips"))
import sword
from bake import X, support

spans = []
for side, stands in zip(("right", "left"), sword.FEET):
    last = 0
    for start, end, *_ in stands:
        if start > 26:
            spans.append(dict(point=side+"_toe", mode="release", **{"from": last, "to": sword.END}))
            break
        if start > last:
            spans.append(dict(point=side+"_toe", mode="release", **{"from": last, "to": start}))
        spans.append(dict(point=side+"_toe", mode="plant", **{"from": start, "to": end}))
        last = end

art = support(
    lambda t: ((0, 0, sword.carried(t)/sword.BLOCK), X(0)),
    spans=spans, sockets={"main": ("main", lambda t: ((0, 0, 0), X(0)))},
    strike={"edge": dict(track="main", start=[0, 0, .3], end=[0, 0, .815], radius=.01)},
    solid={"blade": dict(track="main", start=[0, 0, 0], end=[0, 0, .9], radius=.02)},
    entries={"wrath": 0, "middle": 8, "high": 21}, cosmetic={})
out = mod / "src/test/resources/planted.json"
out.write_text(json.dumps(art([i/4 for i in range(321)]))+"\n")
