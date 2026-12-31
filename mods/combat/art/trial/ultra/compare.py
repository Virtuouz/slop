"""Stock against trial, in numbers: the control films' own traces of the stock ultra beside
the packed trial clips as the version 2 solver holds them."""
import json
from math import dist
import os
from pathlib import Path

from kit import PIXEL

CONTROL = Path(os.environ.get("ULTRA_CONTROL", "../../combat/ultra-control"))
# Which control take shows a node, and the film tick its stroke starts at.
TAKES = dict(s1_still=("three/forward/side", 10), s2_still=("three/forward/side", 40),
             s3_still=("three/forward/side", 70), s4_still=("three/forward/side", 105),
             s5_forward=("three/forward/side", 143), s5_back=("three/back/side", 143),
             s5_left=("three/left/side", 143), s5_right=("three/right/side", 143),
             heavy_still=("three/point/side", 14))


def trace(take):
    rows = [json.loads(line) for line in (CONTROL/take/"trace.jsonl").open()]
    return [r for r in rows if "body" in r]


def blocks(p):
    """A model place of the rehearsal in blocks: left, up, forward."""
    return p[0]*PIXEL, (24-p[1])*PIXEL, -p[2]*PIXEL


def equivalence(name, clip, solved):
    """One row of the table. solved are Slab's rows of the node, clip its Clip. The film's
    clock is not the game's to the tick: the start within a tick and a half of the noted one
    that fits best is taken, and given."""
    take, start = TAKES[name]
    film = trace(take)
    tries = [_measure(clip, solved, film, start+i/10) for i in range(-15, 16)]
    best = min(tries, key=lambda e: e["mean"]["tip"])
    return best | dict(name=name, take=take)


def _measure(clip, solved, film, start):
    origin = min(film, key=lambda r: abs(r["t"]-start))["at"]
    worst = dict(tip=(0, 0), fist=(0, 0), off=(0, 0), neck=(0, 0))
    total = dict.fromkeys(worst, 0)
    count, lead, path = 0, [], 0
    for frame in film:
        t = frame["t"]-start
        if not 0 <= t <= clip.leave:
            continue
        i = min(len(solved)-2, int(t*4))
        u = t*4-i
        row = [a+(b-a)*u for a, b in zip(solved[i], solved[i+1])]
        body, at = frame["body"], frame["at"]
        pairs = dict(tip=(row[1:4], "right_tip"), fist=(row[13:16], "right_fist"),
                     off=(row[16:19], "left_fist"), neck=(row[10:13], "neck"))
        for key, (mine, theirs) in pairs.items():
            # Both about the fighter's own feet: travel is counted apart.
            a = blocks(mine)
            b = [p-q for p, q in zip(body[theirs], at)]
            b = (b[0], b[1], b[2])
            d = dist(a, b)
            total[key] += d
            if d > worst[key][0]:
                worst[key] = (d, round(t, 2))
        count += 1
    ended = min(film, key=lambda r: abs(r["t"]-start-clip.leave))["at"]
    went = [ended[0]-origin[0], ended[2]-origin[2]]
    asked = clip.root(clip.leave)
    return dict(start=start, frames=count,
                mean={k: v/count for k, v in total.items()}, worst=worst,
                film_travel=went, trial_travel=[asked[0], asked[2]])
