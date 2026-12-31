"""Chart packed motion before link blending. See art/README.md for units and examples."""
import argparse
import csv
from dataclasses import dataclass
import json
from math import acos, atan2, degrees, dist, hypot
from pathlib import Path
import runpy
from tempfile import TemporaryDirectory

from bake import mul
from kit import Motion, Move
from kit.observed import points, record, summary
from kit.export import DATA, MOD, export, java, prepare
from kit.table import table
from kit.pickup import pickups


@dataclass
class Visit:
    name: str
    move: Move
    motion: Motion
    start: float
    stop: float


def visits(source, chain):
    spec = runpy.run_path(str(source))
    if "move" in spec:
        move = spec["move"]
        cells = {name: (move, motion) for name, motion in move.versions.items()}
        chain = chain or [next(iter(cells))]
    else:
        _, resolved, errors = table(source, spec["steps"], spec.get("dash", .8), spec.get("heavy"))
        cells = {" ".join(key): (move, motion) for key, (_, move, motion) in resolved.items()}
        chain = chain or spec.get("chain") or [row+" still" for row in spec["steps"]]
        if errors:
            print("Unavailable cells:", ", ".join(errors))
    names = [item.partition("@")[0] for item in chain]
    entries = ([entry for _, entry in pickups(spec, resolved, names)] if "move" not in spec
               and all(n in cells for n in names) else [0]*len(names))
    for i, item in enumerate(chain):
        name, _, window = item.partition("@")
        if name not in cells:
            raise ValueError(f"unknown {name!r}, choose from {', '.join(cells)}")
        move, motion = cells[name]
        end = move.keys[-1].tick
        first, _, last = window.partition(":")
        start = float(first or entries[i])
        stop = float(last or (end if i == len(chain)-1 else move.leave or end))
        if not (0 <= start < stop <= end and all((v*8).is_integer() for v in (start, stop))):
            raise ValueError(f"{item} needs an increasing eighth-tick range inside 0..{end}")
        yield Visit(name, move, motion, start, stop)


def sample(folder, visit, hand):
    move = visit.move
    if hand == "off" and not (move.kind and move.kind.pair):
        raise ValueError("choose off only for paired weapons")
    reach, _ = points(move)
    folder.mkdir()
    export(folder, move, visit.motion)
    java("MotionSheet", folder, hand, str(reach), str(visit.start), str(visit.stop))
    spans = json.loads((folder/DATA/"support/cut.json").read_text())["art"]["spans"]
    return json.loads((folder/"motion.json").read_text()), spans


def twist(a, b):
    """Signed twist of the relative rotation about local +Z. q and -q are the same."""
    x, y, z, w = a
    _, _, along, real = mul((-x, -y, -z, w), b)
    return (degrees(2*atan2(along, real))+180) % 360-180


def velocity(a, b, index):
    return tuple((b[k]-a[k])/(b[0]-a[0]) for k in range(index, index+3))


def change(before, after):
    speed, next_speed = hypot(*before), hypot(*after)
    angle = None
    if speed and next_speed:
        dot = sum(x*y for x, y in zip(before, after))/(speed*next_speed)
        angle = degrees(acos(max(-1, min(1, dot))))
    return next_speed-speed, angle


def above(a, b):
    """Fraction of a linear interval strictly above the takeoff plane."""
    if max(a, b) <= 0:
        return 0
    return 1 if min(a, b) >= 0 else max(a, b)/abs(b-a)


def measure(clips):
    clock = travel = hang = roll = base = free = 0
    previous = None
    for visit, (samples, spans) in clips:
        first = samples[0]
        rows = []
        for a, b in zip(samples, samples[1:]):
            dt = b[0]-a[0]
            head, hips = velocity(a, b, 1), velocity(a, b, 4)
            join = {}
            if not rows and previous:
                for label, now, old in (("head", head, last_head), ("hips", hips, last_hips)):
                    delta, angle = change(old, now)
                    join[label+"_delta"] = delta
                    join[label+"_angle"] = angle
                join["roll_gap"] = twist(previous[10:], a[10:])
                # The next root starts where the last one ended, even on a late pickup.
                for label, k in (("head", 1), ("hips", 4)):
                    join[label+"_gap"] = dist(
                        [previous[k+i]-previous[7+i] for i in range(3)],
                        [a[k+i]-a[7+i] for i in range(3)])
            gain = hypot(*head)-(hypot(*last_head) if previous else 0)
            turn = twist(a[10:], b[10:])
            roll += turn
            travel += hypot(b[7]-a[7], b[9]-a[9])
            lift = base+b[8]-first[8]
            air = above(base+a[8]-first[8], lift)
            hang += dt*air
            released = not any(s["mode"] != "release" and s["from"] < b[0] and s["to"] > a[0]
                               for s in spans)
            free += dt*released
            clock += dt
            rows.append(dict(tick=clock, local=b[0], head=hypot(*head), hips=hypot(*hips),
                             accel=gain/dt, twist=turn/dt, roll=roll, root_y=lift,
                             head_y=lift+b[2]-b[8], hips_y=lift+b[5]-b[8],
                             travel=travel, air=air, hang=hang, released=released, free=free, **join))
            previous, last_head, last_hips = b, head, hips
        base = rows[-1]["root_y"]
        yield visit, rows


GOLD, BLUE, GREEN = 0xffbf66, 0x70cff5, 0x84dfb5
WHITE, GREY, GRID, LINK = 0xeef4fa, 0xabbbcd, 0x293949, 0xe398ba


def chart(title, clips):
    marks = []

    def text(x, y, words, color=WHITE, size=14):
        marks.append(dict(color=color, size=size, points=[x, y], text=words))

    def line(color, width, *points):
        marks.append(dict(color=color, size=width, points=points))

    last = clips[-1][1][-1]
    end = last["tick"]

    def x(t):
        return 182+1066*t/end

    text(24, 32, title, WHITE, 21)
    text(602, 31, "Weapon", GOLD, 16)
    text(702, 31, "Hips", BLUE, 16)
    text(770, 31, "Root", GREEN, 16)
    text(851, 31, "Joins", LINK, 16)
    text(943, 31, f"{end:g} clip ticks   /   sampled every 1/8 tick", GREY)
    for i in range(11):
        t = i*end/10
        line(GRID, 1, x(t), 76, x(t), 533)
        text(x(t)-6, 553, f"{t:.2f}".rstrip("0").rstrip("."), GREY, 13)

    panels = [
        ("Head speed", "blocks / tick", [("head", GOLD)]),
        ("Hip speed", "blocks / tick", [("hips", BLUE)]),
        ("Speed change", "head · blocks / tick²", [("accel", GOLD)]),
        ("Axial roll", "degrees / tick", [("twist", GOLD)]),
        ("Height", "blocks", [("head_y", GOLD), ("hips_y", BLUE), ("root_y", GREEN)]),
        ("Root travel", "horizontal blocks", [("travel", GREEN)]),
    ]
    for i, (label, unit, curves) in enumerate(panels):
        top = 84+76*i
        values = [0]+[r[key] for key, _ in curves for _, rows in clips for r in rows]
        low, high = min(values), max(values)

        def y(v):
            return top+58-(v-low)*58/(high-low or 1)

        text(23, top+21, label, size=15)
        text(23, top+42, unit, GREY, 12)
        text(136, top+6, f"{high:.3g}", GREY, 12)
        text(136, top+61, f"{low:.3g}", GREY, 12)
        line(0x486077, 1, x(0), y(0), x(end), y(0))
        for key, color in curves:
            for _, rows in clips:
                points = [v for r in rows for v in (x(r["tick"]), y(r[key]))]
                line(color, 2, x(rows[0]["tick"]-.125), points[1], *points)

    text(23, 580, "Hang time", WHITE, 15)
    text(182, 580, f'{last["hang"]:g} ticks with root raised', GREEN)
    text(405, 580, f'{last["free"]:g} ticks with both feet released', BLUE)
    text(687, 580, f'{last["travel"]:.2f} blocks travelled'
         f'   /   {last["roll"]:+.1f}° net roll within clips', GREY)
    text(23, 609, "Links", LINK, 15)
    compact = len(clips) > 5
    gap = "" if compact else "position gap in blocks    ·    "
    text(182, 609, "Speed jump in blocks / tick    ·    turn between velocities    ·    "
         +gap+"before blending", GREY)
    if compact:
        scale = max(abs(rows[0][k+"_delta"]) for _, rows in clips[1:] for k in ("head", "hips"))
        text(23, 645, f"Speed  ±{scale:.3g}", GREY)
        text(23, 690, "Turn  0–180°", GREY)
        line(GRID, 1, x(0), 641, x(end), 641)
        line(GRID, 1, x(0), 703, x(end), 703)
    for i, (visit, rows) in enumerate(clips):
        start = rows[0]["tick"]-.125
        width = x(rows[-1]["tick"])-x(start)
        label = f"{i+1}   {visit.name}"
        for name in (f"{label}   {visit.start:g}–{visit.stop:g}", label, str(i+1)):
            if len(name)*8 < width:
                text(x(start), 63, name)
                break
        for r in rows:
            if r["released"]:
                line(BLUE, 3, x(r["tick"]-.125), 536, x(r["tick"]), 536)
            if r["air"]:
                line(GREEN, 4, x(r["tick"]-.125), 530, x(r["tick"]), 530)
        if not i:
            continue
        line(LINK, 1.3, x(start), 72, x(start), 533)
        join = rows[0]

        if compact:
            for key, color, dx in (("head", GOLD, -2), ("hips", BLUE, 2)):
                pos = x(start)+dx
                line(color, 3, pos, 641, pos, 641-21*join[key+"_delta"]/(scale or 1))
                angle = join[key+"_angle"]
                if angle is not None:
                    line(color, 3, pos, 703, pos, 703-32*angle/180)
            continue

        def jump(key):
            angle = join[key+"_angle"]
            turn = "n/a" if angle is None else f"{angle:.1f}°"
            return f'{join[key+"_delta"]:+.3f}   /   {turn}   /   {join[key+"_gap"]:.2f}'

        col = 24+(i-1)*1240/(len(clips)-1)
        text(col, 637, f'{i} → {i+1}    t {start:g}    roll gap {join["roll_gap"]:+.1f}°', LINK)
        text(col, 662, "Head   "+jump("head"), GOLD)
        text(col, 685, "Hips     "+jump("hips"), BLUE)
    if len(clips) == 1:
        text(182, 643, "Single clip   /   initial speed assumed zero", WHITE, 16)
    return marks


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("sheet", type=Path)
    parser.add_argument("--chain", nargs="+", help='versions or cells, e.g. "two still@3:12"')
    parser.add_argument("--hand", choices=("main", "off"), default="main")
    parser.add_argument("--helper")
    parser.add_argument("--take", type=Path, nargs="+",
                        help="single-target BossShots folders for this standing chain")
    args = parser.parse_args()
    if args.sheet.suffix.lower() != ".png":
        parser.error("give the chart a .png extension")
    chain = list(visits(args.source, args.chain))
    prepare(args.helper)
    args.sheet.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=MOD/"build") as work:
        folder = Path(work)
        clips = list(measure((v, sample(folder/str(i), v, args.hand)) for i, v in enumerate(chain)))
        title = f"{args.source.parent.name} / {args.source.stem}    ·    {args.hand} hand"
        layout = folder/"chart.json"
        layout.write_text(json.dumps(chart(title, clips), allow_nan=False))
        java("MotionSheet", layout, args.sheet)
        with args.sheet.with_suffix(".csv").open("w", newline="") as out:
            data = [dict(visit=i, name=v.name, **r)
                    for i, (v, rows) in enumerate(clips, 1) for r in rows]
            writer = csv.DictWriter(out, fieldnames=dict.fromkeys(k for r in data for k in r))
            writer.writeheader()
            writer.writerows(data)
    if args.take:
        results = []
        for i, take in enumerate(args.take):
            path = args.sheet.with_suffix(f".{i}.csv")
            samples, hurts = record(take, chain[0].move, args.hand, path)
            result = summary(samples, hurts)
            results.append(dict(take=take.name, path=path.name, **result))
            print(take.name, "peak by client node", result["peaks"], "crossings",
                  result["crossings"], "damage rows", len(result["hurts"]))
        args.sheet.with_suffix(".takes.json").write_text(json.dumps(results, indent=2)+"\n")


if __name__ == "__main__":
    main()
