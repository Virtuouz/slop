"""Does the whole arm cut, and does the edge find a target?

For every drawn cell of the sword table, two counts.

The sword arm at the load, the first live tick, the middle of danger, its end and the
follow-through: how far the upper arm is lifted from hanging straight down, which way it
points, and how far the elbow is bent. A cut whose upper arm stays within 30 degrees of
hanging while its elbow travels more than 40 is marked: there the elbow does the work. So is
one whose upper arm hangs within 30 degrees at the middle of danger, or within 35 all through
it: there the arm is not stretched into the cut at all.

The cutting edge against a husk-sized box 0.6, 1.5, 2.5 and 3.5 blocks ahead of where the
cut begins: the least distance inside danger, 0 being a hit, and the tick. The fighter stops
where its body would meet the target.

    python3 -B mods/combat/art/trial/sword/measure.py            both tables
    python3 -B mods/combat/art/trial/sword/measure.py --json f   and keep the numbers
"""
import argparse
import json
from math import acos, degrees, dist, sqrt
from pathlib import Path
import runpy
import shutil
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))

from bake import apply, arm  # noqa: E402
import kit  # noqa: E402
from kit import EASE, ROOT, SECTIONS, blend  # noqa: E402
from kit.export import DATA, export  # noqa: E402
from kit.table import table  # noqa: E402

RANGES = (.6, 1.5, 2.5, 3.5)
HANGS, TRAVELS = 30, 40


def at(move, poses, t):
    """The pose at a tick, as the drawing blends it."""
    for i, k in enumerate(move.keys[1:]):
        if t <= k.tick:
            a = move.keys[i].tick
            u = EASE[k.ease]((t-a)/(k.tick-a))
            return {name: blend(value, getattr(poses[i+1], name), u)
                    for name, value in vars(poses[i]).items() if name in ("arm", "blade")}
    return {name: getattr(poses[-1], name) for name in ("arm", "blade")}


def limb(move, poses, t):
    """Degrees the upper arm is lifted from hanging, where it points, the elbow's bend."""
    p = at(move, poses, t)
    upper, _, _ = arm(t, [(t, *p["arm"], *p["blade"], 0)])
    x, y, z = apply(upper, (0, 1, 0))
    lift = degrees(acos(max(-1, min(1, y))))
    # x is to the fighter's left, z behind. The sword is in the right hand.
    way = max((("forward", -z), ("back", z), ("out", -x), ("across", x)), key=lambda w: w[1])[0]
    if lift > 150:
        way = "up"
    return round(lift), way, round(p["arm"][3])


def beats(move):
    ticks = [k.tick for k in move.keys]
    a, b = move.live
    follow = next((t for t in ticks if t > b), b)
    return dict(load=max(t for t in ticks if t < a and t <= a-.5 or t == ticks[1]),
                first=a, mid=(a+b)/2, end=b, follow=follow)


def arms(move, motion):
    poses = move.poses(motion)
    marks = beats(move)
    rows = {name: limb(move, poses, t) for name, t in marks.items()}
    span = [limb(move, poses, i/4) for i in range(round(marks["load"]*4), round(marks["follow"]*4)+1)]
    lifted = max(row[0] for row in span)
    folds = [row[2] for row in span]
    travel = max(folds)-min(folds)
    live = [limb(move, poses, i/4) for i in range(round(move.live[0]*4), round(move.live[1]*4)+1)]
    return dict(rows=rows, lifted=lifted, travel=travel, straightest=min(r[2] for r in live),
                elbow_works=lifted <= HANGS and travel >= TRAVELS,
                hangs=max(r[0] for r in live) <= HANGS+5 or rows["mid"][0] <= HANGS,
                first=rows["load"][0] <= HANGS, last=rows["follow"][0] <= HANGS)


def read(folder):
    """The grip's place and turn and the root's place at every quarter tick."""
    rows = json.loads((folder/DATA/"path/cut.json").read_text())["tracks"]["main"]
    root = json.loads((folder/DATA/"support/cut.json").read_text())["art"]["root"]
    out = []
    for place in root:
        tick = place[0]
        i = max(1, next((j for j, row in enumerate(rows) if row[0] >= tick), len(rows)-1))
        a, b = rows[i-1], rows[i]
        u = max(0, min(1, (tick-a[0])/(b[0]-a[0])))
        way = 1 if sum(p*q for p, q in zip(a[4:], b[4:])) >= 0 else -1
        turn = [p+(way*q-p)*u for p, q in zip(a[4:], b[4:])]
        size = sqrt(sum(q*q for q in turn))
        out.append((tick, [p+(q-p)*u for p, q in zip(a[1:4], b[1:4])], [q/size for q in turn],
                    place[1:4]))
    return out


def gaps(folder, live):
    """For each range the least distance from the edge to the box inside danger, and when."""
    a, b = SECTIONS["edge"]
    found = []
    samples = [row for row in read(folder) if live[0]-1e-6 <= row[0] <= live[1]+1e-6]
    for away in RANGES:
        best = (9, 0)
        for tick, grip, turn, root in samples:
            forward = min(root[2], max(0, away-.6)) if root[2] > 0 else root[2]
            for i in range(13):
                local = [p+(q-p)*i/12 for p, q in zip(a, b)]
                x, y, z = (m+n for m, n in zip(grip, apply(turn, local)))
                x, z = x+root[0], z+forward
                near = (max(-.3, min(.3, x)), max(0, min(1.95, y)), max(away-.3, min(away+.3, z)))
                best = min(best, (round(dist((x, y, z), near), 2), tick))
        found.append(best)
    return found


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--json", type=Path)
    parser.add_argument("--only", nargs="*", help='cells such as "one still"')
    parser.add_argument("--source", type=Path, default=Path(__file__).with_name("slice.py"))
    args = parser.parse_args()
    spec = runpy.run_path(str(args.source))
    kit.set_off(spec.get("off"))
    lines, resolved, errors = table(args.source, spec["steps"], spec.get("dash", .8),
                                    spec.get("heavy"))
    if errors:
        raise SystemExit("\n".join(lines))
    base = ROOT/"build/measure"
    seen, out = {}, {}
    for cell, (origin, move, motion) in resolved.items():
        name = seen.setdefault((id(move), repr(motion)), " ".join(cell))
        if name != " ".join(cell) or (args.only and name not in args.only):
            continue
        folder = base/name.replace(" ", "_")
        if folder.exists():
            shutil.rmtree(folder)
        folder.mkdir(parents=True)
        export(folder, move, motion)
        out[name] = dict(arm=arms(move, motion), gaps=gaps(folder, move.live), live=move.live)
    print("THE SWORD ARM: lift from hanging in degrees, where it points, elbow bend")
    print("cell | load | first live | mid | end of live | follow-through | marks")
    for name, row in out.items():
        a = row["arm"]
        marks = [words for flag, words in (
            (a["elbow_works"], "ELBOW DOES THE WORK"),
            (a["hangs"], "UPPER ARM HANGS THROUGH THE CUT"), (a["first"], "starts hanging"),
            (a["last"], "ends hanging"),
            (a["straightest"] > 25, f"never under {a['straightest']} bent in danger")) if flag]
        cells = " | ".join("%d %s, %d" % tuple(a["rows"][b]) for b in
                           ("load", "first", "mid", "end", "follow"))
        print(f"{name} | {cells} | {'; '.join(marks) or 'whole arm'}")
    print("\nTHE EDGE: least distance to a husk in blocks inside danger, and the tick")
    print("cell | live | "+" | ".join(f"{r:g} blocks" for r in RANGES))
    for name, row in out.items():
        cells = " | ".join(("hit at %g" % t) if d <= .01 else ("%.2f at %g" % (d, t))
                           for d, t in row["gaps"])
        print(f"{name} | {row['live'][0]:g}-{row['live'][1]:g} | {cells}")
    if args.json:
        args.json.write_text(json.dumps(out, indent=1)+"\n")


if __name__ == "__main__":
    main()
