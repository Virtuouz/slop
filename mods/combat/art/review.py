"""One overview of a movement table: five beats of every drawn cell, and what the numbers say.

python3 -B mods/combat/art/review.py mods/combat/art/trial/sword/slice.py build/review/885.png \\
    --chain "one rising" "two landed" "three crouch" "one rising"
"""
import argparse
import json
import os
from math import acos, atan2, ceil, degrees, floor, sqrt
from pathlib import Path
import runpy
import shutil
import subprocess
import sys

from bake import apply
from kit import CALIBRATION, EASE, ROOT, strain
from kit.export import DATA, export, java, prepare
from kit.table import table
from kit.observations import illustrate, observations

W, H = 360, 272


def beats(move):
    """Anticipation, first live, midpoint, follow-through and return."""
    if move.beats:
        return list(move.beats)
    ticks = [k.tick for k in move.keys]
    a, b = move.window
    follow = next(t for t in ticks if t > b) if ticks[-2] > b else b
    marks = sorted(s.mark for s in move.spans)
    return [max((t for t in ticks if t < a), default=0), a, marks[len(marks)//2], follow, (follow+ticks[-1])/2]


def effect_line(cue):
    at = cue["at"]
    if at == "blade":
        at += f' {cue.get("point", 1):g}'
    when = f'{cue["tick"]:g}'
    if "until" in cue:
        when += f' to {cue["until"]:g}'
    return (f'FX  {when}  {cue["file"]}  at {at}  on {cue.get("on", "time")}  '
            f'strength {cue.get("strength", 1):g}')


def measure(folder, move, motion):
    """The bars of the plan that can be counted without the game."""
    extra = list(observations(folder, move, motion))
    if not (move.kind and move.kind.pair):
        if len(move.spans) == 1:
            numbers, notes = measure_hand(folder, move, motion)
            return numbers, extra+notes
        lines, notes = [], extra
        for s in move.spans:
            numbers, flags = measure_hand(folder, move, motion, span=(s.start, s.end))
            lines.append(f"{s.name} at {s.mark:g}: {numbers}")
            notes.extend(flags)
        return "\n  ".join(lines), notes
    # A pair: each blade against its own blows, as the hand that holds it in this cell.
    lines, notes = [], extra
    for hand in ("main", "off"):
        track = ("off" if hand == "main" else "main") if motion.reverse else hand
        spans = [(s.start, s.end) for s in move.spans if s.hand == hand]
        if not spans:
            lines.append(f"{track} hand: no blow of its own")
            continue
        span = min(a for a, _ in spans), max(b for _, b in spans)
        numbers, flags = measure_hand(folder, move, motion, track, span, hand == "off",
                                      min(spans))
        lines.append(f"{track} hand: {numbers}")
        notes += [f.replace("FLAG ", f"FLAG {track} hand: ") for f in flags]
    return "\n  ".join(lines), notes


def measure_hand(folder, move, motion, track="main", span=None, second=False, first=None):
    """first: the hand's first blow, if it has several. The load is weighed against that."""
    path = json.loads((folder/DATA/"path/cut.json").read_text())["tracks"][track]
    support = json.loads((folder/DATA/"support/cut.json").read_text())
    root = support["art"]["root"]
    # The packed pelvis, in pixels: what the legs really allowed.
    height = [row[2]*16/.9375 for row in support["pelvis"]]
    length = (sum(move.weapon.head[:2])/2 if move.weapon else
              move.kind.base if move.kind else CALIBRATION["base"])
    # The compiler leaves out rows that say nothing new. Read the path at every quarter tick.
    rows, path = path, []
    for place in root:
        tick = place[0]
        i = max(1, next((j for j, row in enumerate(rows) if row[0] >= tick), len(rows)-1))
        before, after = rows[i-1], rows[i]
        u = max(0, min(1, (tick-before[0])/(after[0]-before[0])))
        way = 1 if sum(p*q for p, q in zip(before[4:], after[4:])) >= 0 else -1
        turn = [p+(way*q-p)*u for p, q in zip(before[4:], after[4:])]
        size = sqrt(sum(q*q for q in turn))
        path.append([tick, *(p+(q-p)*u for p, q in zip(before[1:4], after[1:4])),
                     *(q/size for q in turn)])
    tips, edges, held = [], [], []
    for row, place in zip(path, root):
        along = apply(row[4:], (0, 0, length))
        tips.append([p+q+r for p, q, r in zip(row[1:4], along, place[1:4])])
        held.append([p+q for p, q in zip(row[1:4], along)])
        edges.append((apply(row[4:], (0, 1, 0)), apply(row[4:], (1, 0, 0))))
    speed = [sqrt(sum((q-p)**2 for p, q in zip(a, b)))*4 for a, b in zip(tips, tips[1:])]
    a, b = span or move.window
    end = move.keys[-1].tick
    live = range(floor(a*4), ceil(b*4))
    fast = max(speed[i] for i in live)
    slow = min(speed[:ceil(b*4)])
    poses = move.poses(motion)
    turn = 360 if motion.turn and motion.turn not in ("level", "dive") else 0
    twist = [p.twist for p in poses]
    lean = [p.lean for p in poses]
    chest = max(max(twist)-min(twist), max(lean)-min(lean))+turn
    notes = [effect_line(cue) for cue in support["art"].get("cues", [])]
    kink = lead = (0, 0)
    for i in live:
        u, v = ([q-p for p, q in zip(tips[j], tips[j+1])] for j in (max(0, i-1), i))
        dot = sum(p*q for p, q in zip(u, v))/max(1e-9, sqrt(sum(p*p for p in u)*sum(q*q for q in v)))
        way = sqrt(sum(q*q for q in v))
        if way*4 > .3*fast and sqrt(sum(q*q for q in u))*4 > .3*fast:
            kink = max(kink, (degrees(acos(max(-1, min(1, dot)))), i/4))
        # The edge is the blade's own up. Count how far the tip's way lies off it.
        if way*4 > .5*fast:
            edge, flat = (abs(sum(p*q for p, q in zip(axis, v))) for axis in edges[i])
            lead = max(lead, (degrees(atan2(flat, edge)), i/4))
    # Stillness is of the pose: the feet may carry it meanwhile.
    calm = [sqrt(sum((q-p)**2 for p, q in zip(a, b)))*4 for a, b in zip(held, held[1:])]
    run, longest = 0, (0, 0)
    for i, speed_here in enumerate(calm[:round(b*4)+16]):
        run = run+1 if speed_here <= .12*fast else 0
        longest = max(longest, (run, i+1-run))
    still = longest[0]/4
    if still:
        notes.append(f"near stillness for {still:g} ticks from tick {longest[1]/4:g}")
    travel = root[-1][1:4]
    if second:
        from kit.twin import strain2
    grip = max(((strain2 if second else strain)(p), k.tick) for p, k in zip(poses, move.keys))
    low, tick = min((tip[1], row[0]) for tip, row in zip(tips, root))
    # The own view: a fist over the aim, or steel lying on it for long, hides the target.
    from kit import aim, blend
    covered, lain = [], []
    danger = move.spans
    segments = zip(zip(move.keys, poses), zip(move.keys[1:], poses[1:]))
    if move.derive_eye:
        notes.append("Derived eye track. Check sight clearance in the rendered view.")
        segments = ()
    for (k, p), (l, q) in segments:
        for i in range(ceil(k.tick*4), ceil(l.tick*4)):
            now = i/4
            u = EASE[l.ease]((now-k.tick)/(l.tick-k.tick))
            x, y, z, yaw, pitch = (blend(p.eye2, q.eye2, u) if second
                                   else blend(p.eye, q.eye, u))
            if z > .1 and sqrt(x*x+y*y)/z < .3:
                covered.append(now)
            along = aim(yaw, pitch)
            near = min(sqrt((x+j*.1*along[0])**2+(y+j*.1*along[1])**2)/max(.1, z+j*.1*along[2])
                       for j in range(2, 9))
            if near < .06 and not any(s.start <= now <= s.end for s in danger):
                lain.append(now)
    from kit import off_hand_faults, off_hand_peak
    faults = []
    sleeve = ""
    if not move.weapon and not (move.kind and move.kind.pair):
        faults = off_hand_faults(move, motion)
        peak = off_hand_peak(move, motion)
        if peak is not None:
            wide, bent = peak
            sleeve = f", off hand out {wide:.1f} px and bent {bent:.0f} at most"
    for start, until, reason in move.off:
        notes.append(f"off hand excused {start:g} to {until:g}: {reason}")
    reach = max(tips[i][2] for i in live)
    # Horizontal distance to the live section from the moving player, before target size.
    for name, section in support["art"].get("strike", {}).items():
        if section["track"] != track:
            continue

        def gap(row):
            p, q = (apply(row[4:], section[key]) for key in ("start", "end"))
            x, z = row[1]+p[0], row[3]+p[2]
            dx, dz = q[0]-p[0], q[2]-p[2]
            u = min(1, max(0, -(x*dx+z*dz)/max(1e-12, dx*dx+dz*dz)))
            return max(0, sqrt((x+u*dx)**2+(z+u*dz)**2)-section["radius"])

        nearest, when = min((gap(path[i]), i/4) for i in live)
        notes.append(f"{name} nearest the player in plan view {nearest:.2f} blocks at tick {when:g}")
    bar = move.kind.kink if move.kind else 40
    bars = [
        ("off hand: "+"; ".join(f"tick {t:g} {words}" for t, words in faults[:3])
         + (f" and {len(faults)-3} more" if len(faults) > 3 else ""), not faults),
        (f"own view: fist over the aim at tick {covered[0] if covered else 0:g}", not covered),
        (f"own view: steel lies on the aim for {len(lain)/4:g} ticks outside danger"
         f" from tick {lain[0] if lain else 0:g}", len(lain) <= 4),
        (f"tip below flat floor by {-low:.2f} blocks at tick {tick:g}", low >= 0),
        ("load at least twice the live span", a >= 2*((first[1] if first else b)-a)),
        ("tip fastest at least three times slowest", fast >= 3*max(slow, 1e-6)),
        (f"near stillness below two-tick study at tick {longest[1]/4:g}", still >= 2),
        ("chest turns or folds 60 degrees", chest >= 60),
        ("hips rise or sink 3 px", max(height)-min(height) >= 3),
        (f"live path turns {kink[0]:.0f} degrees in a quarter tick at tick {kink[1]:g}",
         kink[0] < bar+(90/min((a+b)/2, 8) if motion.turn else 0)),
        (f"edge off {lead[0]:.0f} degrees at tick {lead[1]:g}", move.weapon or lead[0] < 30),
        (f"blade square to the forearm (off by {grip[0]:.0f} degrees at tick {grip[1]:g})",
         move.weapon or grip[0] < 8),
    ]
    for name, ok in bars:
        if not ok:
            notes.append("FLAG "+name)
    return (f"first live {a:g}, live {b-a:g}, total {end:g}, leave "
            f"{end if move.leave is None else move.leave:g}, travel left {travel[0]:.2f} forward "
            f"{travel[2]:.2f}, tip in danger up to {reach:.2f} ahead of the start, tip {fast:.2f} blocks a tick at most, slowest before the end of danger "
            f"{slow:.2f}, stillness {still:g}, chest {chest:.0f} degrees, hips "
            f"{max(height)-min(height):.1f} px, kink {kink[0]:.0f} at {kink[1]:g}, "
            f"edge off {lead[0]:.0f} at {lead[1]:g}{sleeve}"), notes


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("out", type=Path)
    parser.add_argument("--chain", nargs="*", default=[], help='cells in order, such as "one rising"')
    parser.add_argument("--only", nargs="*", help="cells to draw, all distinct ones otherwise")
    parser.add_argument("--scale", type=float, default=.5)
    parser.add_argument("--off", choices=("armed", "tucked", "balance", "loose", "firm"),
                        help="the empty arm's treatment, instead of the table's")
    parser.add_argument("--treatments", nargs="*", default=[],
                        help="cells to show with the empty arm armed, tucked and in balance, "
                             "side by side, with the fist's way drawn over the move")
    parser.add_argument("--styles", nargs="*", default=["armed", "tucked", "balance"],
                        help="the treatments to set side by side")
    parser.add_argument("--views", nargs="*", type=int, default=[1],
                        help="0 for the side, 1 for the rear quarter")
    parser.add_argument("--tag", default="", help="keeps this run's pictures in their own folder")
    parser.add_argument("--before", type=Path,
                        help="a kept copy of build/review/<table> from before a change: adds a "
                             "row of each authored move's load and follow-through, then and now")
    args = parser.parse_args()
    prepare(None)
    spec = runpy.run_path(str(args.source))
    import kit
    if args.off:
        os.environ["SLOP_OFF"] = args.off
    style = kit.set_off(spec.get("off"))
    lines, resolved, errors = table(args.source, spec["steps"], spec.get("dash", .8), spec.get("heavy"))
    if errors:
        raise SystemExit("\n".join(lines))
    kinds = {line.split("  ")[0]: line.split("  ", 1)[1] for line in lines}
    base = ROOT/"build/review"/(args.source.stem+args.tag)
    if args.treatments:
        # Each treatment is its own run, as the move files ask the kit which arm to draw.
        os.environ.setdefault("SLOP_FREE_ARM", "ff5cc8")
        for name in args.styles:
            subprocess.run([sys.executable, "-B", __file__, str(args.source),
                            str(ROOT/"build/review"/f"{args.source.stem}_{name}.png"),
                            "--off", name, "--tag", "_"+name, "--only", *args.treatments],
                           check=True, capture_output=True)
    drawn, report, same, effects = {}, [], {}, {}
    for cell, (origin, move, motion) in resolved.items():
        # A drawing that serves several cells is shown once, under the first of them.
        name = same.setdefault((id(move), repr(motion)), " ".join(cell))
        same[" ".join(cell)] = name
        if name in drawn or (args.only and name not in args.only and name not in args.chain):
            continue
        origin = name.split()
        folder = base/"_".join(origin)
        if folder.exists():
            shutil.rmtree(folder)
        folder.mkdir(parents=True)
        times = beats(move)
        try:
            export(folder, move, motion)
            java("Preview", folder, "false", "_".join(origin).upper(),
                 str(move.kind.base if move.kind else CALIBRATION["base"]), *map(str, times))
            numbers, notes = measure(folder, move, motion)
            illustrate(folder, notes, move)
        except ValueError as error:
            report.append(f"{name}  ({kinds[name]})\n  FAILED {error}")
            drawn[name] = None
            continue
        drawn[name] = folder/"sheet.png", times
        effects[name] = [line for line in notes if line.startswith("FX  ")]
        report.append("\n  ".join([f"{name}  ({kinds[name]})  {folder.relative_to(ROOT)}/review.html", numbers, *notes]))
    s = args.scale
    w, h = round(W*s), round(H*s)
    rows = []
    top = 30
    width = 11*w
    if args.chain:
        rows.append(f"text 8 20 16 THE CHAIN: {'  >  '.join(args.chain)}   "
                    "(rear view: anticipation, first live, follow-through of each)")
        # Twice the size of the cells below, cut close around the figure.
        big, tall = width//6, round(width/6*210/250)
        for i, name in enumerate(args.chain):
            if not drawn.get(same[name]):
                continue
            sheet, _ = drawn[same[name]]
            for j, beat in enumerate((0, 1, 3)):
                n = 3*i+j
                rows.append(f"paste {n % 6*big} {top+n//6*tall} {big} {tall} "
                            f"{W+55} {H*beat+30} 250 210 {sheet}")
        top += tall*((3*len(args.chain)+5)//6)+34
    failed = None in drawn.values()
    drawn = {k: v for k, v in drawn.items() if v}
    if args.treatments:
        cells = 2*len(args.styles)*len(args.views)
        big, tall = width//cells, round(width/cells*210/250)
        rows.append(f"text 8 {top-8} 16 THE EMPTY ARM, its fist's way dotted: first live and "
                    "follow-through" + (", side then rear quarter" if len(args.views) > 1 else
                                        ", rear quarter") + ":  " + "  |  ".join(args.styles))
        top += 6
        for name in args.treatments:
            rows.append(f"text 8 {top+12} 13 {name.upper()}")
            n = 0
            for style in args.styles:
                sheet = ROOT/"build/review"/f"{args.source.stem}_{style}"/same[name].replace(
                    " ", "_")/"sheet.png"
                for beat in (1, 3):
                    for view in args.views:
                        rows.append(f"paste {n*big} {top+18} {big} {tall} "
                                    f"{W*view+55} {H*beat+30} 250 210 {sheet}")
                        n += 1
            top += tall+24
        top += 30
    if args.before:
        # Run with SLOP_FREE_ARM=ff5cc8 both times and the empty arm stands out in pink.
        pairs = [(n, v) for n, v in drawn.items() if kinds[n].startswith("authored")
                 and "mirror" not in kinds[n] and (args.before/n.replace(" ", "_")/"sheet.png").exists()]
        big, tall = width//8, round(width/8*210/250)
        rows.append(f"text 8 {top-8} 16 BEFORE AND AFTER, rear view: each move's load before, "
                    "load after, follow-through before, follow-through after")
        top += 6
        for i, (name, (sheet, _)) in enumerate(pairs):
            x, y = i % 2*4*big, top+i//2*(tall+22)
            rows.append(f"text {x+8} {y+12} 13 {name.upper()}  {kinds[name]}")
            old = args.before/name.replace(" ", "_")/"sheet.png"
            for j, (beat, source) in enumerate(((0, old), (0, sheet), (3, old), (3, sheet))):
                rows.append(f"paste {x+j*big} {y+18} {big} {tall} {W+55} {H*beat+30} 250 210 {source}")
        top += (len(pairs)+1)//2*(tall+22)+34
    for name, (sheet, times) in drawn.items():
        rows.append(f"text 8 {top-8} 14 {name.upper()}  {kinds[name]}   beats "
                    + " / ".join(f"{t:g}" for t in times)
                    + "   (side and rear of each beat, then the silhouette at first live)")
        for beat in range(5):
            for view in (0, 1):
                rows.append(f"paste {(2*beat+view)*w} {top} {w} {h} {W*view} {H*beat} {W} {H} {sheet}")
        rows.append(f"paste {10*w} {top} {w} {h} {W*3} {H} {W} {H} {sheet}")
        for line in effects[name]:
            rows.append(f"text 8 {top+h+15} 13 {line}")
            top += 18
        top += h+26
    layout = base/"layout.txt"
    layout.write_text("\n".join([f"{width} {top}"]+rows)+"\n")
    args.out.parent.mkdir(parents=True, exist_ok=True)
    java("Review", layout, args.out)
    text = "\n".join(report)+"\n"
    args.out.with_suffix(".txt").write_text(text)
    print(text, args.out)
    if failed:
        raise SystemExit("Some cells failed to render. Check the report.")


if __name__ == "__main__":
    main()
