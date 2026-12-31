"""Does the cutting edge find a target, and does the blade ever stand still?

For every light and opener of the table: the nearest the calibrated edge comes to a husk-sized
box standing 0.6, 1.5, 3 and 4 blocks ahead of where the stroke begins, inside the live span
(0 is a hit), and every stretch before the next press is taken in which the tip moves slower
than a tenth of a block a tick for two ticks or more.

    python3 mods/combat/art/trial/ultra/reach.py
"""
from math import dist
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
sys.path.insert(0, str(Path(__file__).resolve().parent))

from bake import apply  # noqa: E402
from coulter import COULTER  # noqa: E402
from kit.drawn import RATE, frame, place, speeds  # noqa: E402

RANGES = (.6, 1.5, 3, 4)
EDGE = COULTER.calibration["sections"]["edge"]
SLOW, STOP = .1, 2


def edge(clip, t, limit):
    """Points along the edge in the room, the fighter stopped where its body meets the target."""
    row, root = clip.row(t), clip.root(t)
    forward = min(root[2], max(0, limit))
    q, at = frame(row), place(row["grip"])
    points = []
    for a, b in zip(EDGE, EDGE[1:]):
        for i in range(9):
            p = [u+(v-u)*i/8 for u, v in zip(a, b)]
            x, y, z = (m+n for m, n in zip(at, apply(q, p)))
            points.append((x+root[0], y, z+forward))
    return points


def gap(clip, away):
    """The least distance in blocks from the edge to the box inside the live span, and when."""
    best = (9, 0)
    for i in range(round(clip.live[0]*RATE), round(clip.live[1]*RATE)+1):
        for x, y, z in edge(clip, i/RATE, away-.6):
            near = (max(-.3, min(.3, x)), max(0, min(1.95, y)), max(away-.3, min(away+.3, z)))
            best = min(best, (dist((x, y, z), near), i/RATE))
    return round(best[0], 2), best[1]


def stops(clip):
    """Stretches before the next press goes in which the tip all but stands, as (from, to)."""
    fast, out, start = speeds(clip, COULTER), [], None
    for i in range(1, round(clip.leave*RATE)+1):
        if fast[i] < SLOW:
            start = i if start is None else start
        else:
            if start is not None and (i-start)/RATE >= STOP:
                out.append((start/RATE, i/RATE))
            start = None
    if start is not None and (clip.leave-start/RATE) >= STOP:
        out.append((start/RATE, clip.leave))
    return out


def report(clips, names):
    lines = ["move | live | "+" | ".join(f"{r} blocks" for r in RANGES)+" | stands still"]
    for name in names:
        clip = clips[name]
        cells = " | ".join("%.2f at %s" % gap(clip, r) for r in RANGES)
        lines.append(f"{name} | {clip.live[0]}-{clip.live[1]} | {cells} | {stops(clip) or 'never'}")
    return lines


NAMES = ("s1_still", "s2_still", "s3_still", "s4_still", "s5_forward", "vault1", "haul1", "skim1",
         "haul2", "flip2")

if __name__ == "__main__":
    import moves
    print("\n".join(report(moves.cells(), NAMES)))
