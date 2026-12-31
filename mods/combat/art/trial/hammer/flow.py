"""Where the hammer stops, cell by cell, and how each link of a chain joins, without rendering.

A stop is a tick or more in which the head moves less than a tenth of a block a tick and the
hips less than half a pixel, anywhere after the first tick. A join is how far the head must
go from where a move lets go (its leave tick) to where the next begins: at tick 0, as the
engine enters every link today, and at the tick before the next move's danger that lies
nearest, which is where the link would enter if the engine could.

python3 -B mods/combat/art/trial/hammer/flow.py [word ...]"""
from math import cos, dist, radians, sin
from pathlib import Path
import runpy
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1]))
from kit import EASE, PIXEL
from kit.hammer import REACH
from kit.table import table

SLOW, STILL = 1.6, .5  # pixels a tick: the head, the hips


def places(move, motion):
    """Hips and head every eighth of a tick, in pixels in the room the move began in."""
    poses, keys = move.poses(motion), move.keys
    out = []
    for n in range(int(keys[-1].tick*8)+1):
        t = n/8
        i = max(k for k in range(len(keys)-1) if keys[k].tick <= t)
        a, b = poses[i], poses[i+1]
        u = EASE[keys[i+1].ease]((t-keys[i].tick)/(keys[i+1].tick-keys[i].tick))
        mix = lambda name: [x+(y-x)*u for x, y in zip(getattr(a, name), getattr(b, name))]
        one = lambda name: getattr(a, name)+(getattr(b, name)-getattr(a, name))*u
        shift, grip, blade, height = mix("shift"), mix("grip"), mix("blade"), one("height")
        h, e, f = (radians(v) for v in (*blade, one("face")))
        right = grip[0]-shift[0]+REACH*sin(h)*cos(e)
        ahead = grip[2]+shift[1]+REACH*cos(h)*cos(e)
        hips = (-shift[0]*cos(f)+shift[1]*sin(f), height, shift[0]*sin(f)+shift[1]*cos(f))
        head = (right*cos(f)+ahead*sin(f), height+grip[1]+REACH*sin(e),
                -right*sin(f)+ahead*cos(f))
        out.append((t, hips, head, one("twist")+one("face")))
    return out


def stops(rows):
    step = rows[1][0]-rows[0][0]
    quiet = [a[0] for a, b in zip(rows, rows[1:])
             if dist(a[2], b[2])/step < SLOW and dist(a[1], b[1])/step < STILL
             and abs(a[3]-b[3])/step < 4]
    spans = []
    for t in quiet:
        if spans and t-spans[-1][1] <= step+1e-6:
            spans[-1][1] = t
        else:
            spans.append([t, t])
    return [(a, b+step) for a, b in spans if b+step-a >= 1 and b+step > 1]


def at(rows, tick):
    return min(rows, key=lambda r: abs(r[0]-tick))


def main():
    spec = runpy.run_path(str(HERE/"slice.py"))
    lines, resolved, errors = table(HERE/"slice.py", spec["steps"], spec["dash"], spec["heavy"])
    want = sys.argv[1:]
    drawn, seen = {}, set()
    for cell, (origin, move, motion) in resolved.items():
        name = " ".join(cell)
        drawn[name] = move, places(move, motion)
        if (id(move), repr(motion)) in seen or (want and not any(w in name for w in want)):
            continue
        seen.add((id(move), repr(motion)))
        rows = drawn[name][1]
        end = rows[-1][0]
        speed = lambda t: dist(at(rows, t)[2], at(rows, t+.5)[2])/.5*PIXEL
        found = stops(rows)
        print(f"{name}: live {move.live[0]:g}-{move.live[1]:g}, leave {move.leave:g}, ends "
              f"{end:g}; head at leave {speed(move.leave):.2f} blocks a tick, two ticks later "
              f"{speed(min(end-.5, move.leave+2)):.2f}; "
              + ("stops " + ", ".join(f"{a:g}-{b:g}" for a, b in found) if found else "no stop"))
    print()
    order = list(spec["steps"])
    links = [(a, b) for a, b in zip(spec["chain"], spec["chain"][1:])]
    for row, after in zip(order, order[1:]+order[:1]):
        for column in ("still", "forward", "sprint"):
            links.append((f"{row} {column}", f"{after} {'still' if column == 'sprint' else column}"))
    for a, b in dict.fromkeys(links):
        if want and not any(w in a or w in b for w in want):
            continue
        (move, rows), (after, next_rows) = drawn[a], drawn[b]
        _, hips, head, _ = at(rows, move.leave)
        offset = lambda r: dist([h-c for h, c in zip(head, hips)], [h-c for h, c in zip(r[2], r[1])])
        early = [r for r in next_rows if r[0] <= after.live[0]-2]
        best = min(early, key=offset, default=next_rows[0])
        print(f"{a} (leave {move.leave:g}) -> {b}: head {offset(next_rows[0]):.0f} px from "
              f"where the next begins at tick 0; nearest before its danger is tick {best[0]:g} "
              f"({offset(best):.0f} px, live {after.live[0]:g})")


if __name__ == "__main__":
    main()
