"""The hammer slice on one sheet: the chain, the carry stances, every drawn cell with its
numbers, and the eight tests as far as a drawing can be counted.

python3 -B mods/combat/art/trial/hammer/review.py build/review/903.png [--only scoop.py ...]
"""
import argparse
import json
from pathlib import Path
import runpy
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1]))
import review as sword
from kit import ROOT
from kit.export import export, java, prepare
from kit.hammer import HAMMER
from kit.table import table

W, H = 360, 272
# The tip the bars follow is the middle of the head.
sword.CALIBRATION = dict(base=HAMMER.head[0]/2+HAMMER.head[1]/2)
SKIP = ("FLAG blade square", "FLAG tip below flat floor")
BEHIND = (0, -.26, 4)  # straight behind at four blocks, looking down as players do


# Beats that show a move's own idea where the usual five miss it: the turn, the vault.
BEATS = {"aerial": [5, 9.75, 11.5, 13, 18], "orbit": [5, 9, 12, 15, 22],
         "finisher": [8.75, 9.75, 11, 13.25, 17.5], "ram": [5, 7, 10, 12.5, 17.5],
         "launcher": [5, 7, 9, 11, 16], "vault": [4, 14.5, 7, 11.25, 15.5]}


def render(folder, label, move, motion, beats, rear=None, frame=None):
    if folder.exists():
        shutil.rmtree(folder)
    folder.mkdir(parents=True)
    HAMMER.notes.clear()
    export(folder, move, motion)
    notes = sorted(set(HAMMER.notes))
    study = json.loads((folder/"study.json").read_text())
    # A move that leaves the floor by a block needs the wider frame.
    tall = max(p.height for p in move.poses(motion)) > 17
    (folder/"study.json").write_text(json.dumps(
        study | (dict(rear=rear) if rear else {}) | (dict(zoom=.44, drop=30) if tall else {}) | (frame or {})))
    java("Preview", folder, "false", label.upper().replace(" ", "_"), "1", *map(str, beats))
    return notes


def brought(notes):
    """One line for all the ticks on which the fists could not reach the haft as drawn."""
    hard = [(float(words.split()[3]), tick) for tick, words, soft in notes
            if not soft and words.startswith("fists brought in")]
    rest = [f"FLAG {words} at tick {tick:g}" for tick, words, soft in notes
            if not soft and not words.startswith(("fists brought in", "haft"))]
    if hard:
        rest.append(f"FLAG fists brought in up to {max(hard)[0]:.1f} px (at tick {max(hard)[1]:g}) "
                    f"to reach the haft, on {len(hard)/4:g} ticks from {min(t for _, t in hard):g}")
    return rest


def clearance(folder, move):
    """Flags from Preview's eighth-tick sweep of the head and haft against body and floor."""
    words = (folder/"clearance.txt").read_text().split()
    head, part, at = float(words[2]), words[3], float(words[4])
    haft, where, when = float(words[6]), words[7], float(words[8])
    rows = [tuple(map(float, row.split(":"))) for row in words[words.index("rows")+1:]]
    plant, lift = move.markers.get("plant"), move.markers.get("lift")
    under = [(low, t) for t, _, low in rows if low < -.05
             and not (plant is not None and plant-.01 <= t <= lift+.01)
             and not ("slam" in move.markers
                      and move.markers["slam"]-.01 <= t <= move.markers["out"]+.01)]
    buried = [(low, t) for t, _, low in rows if low < -.05]
    line = (f"head clears the body by {head:.1f} px ({part} at {at:g}), haft by {haft:.1f} "
            f"({where} at {when:g})")
    notes = []
    if buried:
        low, t = min(buried)
        line += f", head {-low:.1f} px into the floor at {t:g}"
        if plant is not None:
            line += f" (planted {plant:g} to {lift:g})"
    else:
        line += f", floor {min(low for _, _, low in rows):.1f} px"
    if head < .5:
        notes.append(f"FLAG head {head:.1f} px from the {part} at tick {at:g}")
    if haft < 0:
        notes.append(f"FLAG haft {-haft:.1f} px inside the {where} at tick {when:g}")
    if under:
        low, t = min(under)
        notes.append(f"FLAG head {-low:.1f} px under the floor at tick {t:g}, outside a plant")
    return line, notes


def bars(kind, move, motion, numbers):
    """What the plan asks of the hammer's clocks, by the kind of cell."""
    a, b = move.live
    poses = move.poses(motion)
    turned = [p.twist+p.face for p in poses]
    lean = [p.lean for p in poses]
    chest = max(max(turned)-min(turned), max(lean)-min(lean))+(360 if motion.turn else 0)
    notes = []
    if kind == "opener" and not 5 <= a <= 6:
        notes.append(f"opener live at tick {a:g} (old study 5 or 6)")
    if kind in ("follow", "finisher", "heavy") and a < 9:
        notes.append(f"follow-up or heavy live at tick {a:g} (old study 9 or later)")
    if kind in ("finisher", "heavy") and chest < 90:
        notes.append(f"FLAG chest turns or folds {chest:.0f} of 90 degrees")
    travel = abs(float(numbers.split("travel left ")[1].split()[0]))+abs(
        float(numbers.split("forward ")[1].split(",")[0]))
    return notes, travel


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("out", type=Path)
    parser.add_argument("--only", nargs="*")
    parser.add_argument("--scale", type=float, default=.5)
    args = parser.parse_args()
    prepare(None)
    spec = runpy.run_path(str(HERE/"slice.py"))
    lines, resolved, errors = table(HERE/"slice.py", spec["steps"], spec["dash"], spec["heavy"])
    if errors:
        raise SystemExit("\n".join(lines))
    kinds = {line.split("  ")[0]: line.split("  ", 1)[1] for line in lines}
    base = ROOT/"build/review/903"
    drawn, report, same = {}, [], {}
    for cell, (origin, move, motion) in resolved.items():
        name = same.setdefault((id(move), repr(motion)), " ".join(cell))
        same[" ".join(cell)] = name
        if name in drawn:
            continue
        wanted = not args.only or any(word in kinds[name] or word in name for word in args.only)
        authored = kinds[name].startswith("authored")
        if not wanted:
            continue
        kind = next((k for word, k in dict(scoop="opener", drop="follow", finisher="finisher",
                                           orbit="heavy").items() if word in kinds[name]),
                    "heavy" if kinds[name].endswith("heavy left") else "special")
        folder = base/name.replace(" ", "_")
        times = next((b for word, b in BEATS.items() if word+".py" in kinds[name]),
                     sword.beats(move))
        try:
            notes = brought(render(folder, name, move, motion, times))
            numbers, flags = sword.measure(folder, move, motion)
            more, travel = bars(kind, move, motion, numbers)
            room, low = clearance(folder, move)
        except ValueError as error:
            report.append(f"{name}  ({kinds[name]})\n  FAILED {error}\n  "+"\n  ".join(
                f"{t:g}: {w}" for t, w, soft in sorted(set(HAMMER.notes)) if not soft))
            drawn[name] = None
            continue
        if name.split()[1] in ("forward", "back", "left", "right", "sprint") and travel < .5:
            more.append(f"held direction moves {travel:.2f} blocks (old study .5)")
        flags = [f for f in flags if not f.startswith(SKIP)]
        sword.illustrate(folder, flags+more+low+notes, move)
        drawn[name] = (folder/"sheet.png", times) if authored or args.only else ()
        report.append("\n  ".join([f"{name}  ({kinds[name]})  {kind}  {folder.relative_to(ROOT)}/review.html", numbers, room,
                                   *flags, *more, *low, *notes]))
    stances = runpy.run_path(str(HERE/"stances.py"))["moves"]
    poses = []
    for name, (move, times) in stances.items():
        if args.only and "stance" not in args.only:
            break
        folder = base/("stance_"+name)
        try:
            notes = render(folder, name, move, move.versions["loop"], times, BEHIND)
        except ValueError as error:
            report.append(f"stance {name}\n  FAILED {error}\n  "+"\n  ".join(
                f"{t:g}: {w}" for t, w, soft in sorted(set(HAMMER.notes)) if not soft))
            continue
        room, low = clearance(folder, move)
        report.append("\n  ".join([f"stance {name}", room, *low,
                                   *(f"FLAG {w} at tick {t:g}" for t, w, soft in notes if not soft)]))
        poses += [(name, folder/"sheet.png", i, t) for i, t in enumerate(times)]

    s = args.scale
    w, h = round(W*s), round(H*s)
    width = 11*w
    rows, top = [], 30
    chain = [c for c in spec.get("chain", []) if drawn.get(same.get(c))]
    if chain and not args.only:
        rows.append(f"text 8 20 16 THE CHAIN: run in  >  {'  >  '.join(chain)}   "
                    "(rear three-quarter at play distance: anticipation, first live, follow-through)")
        big, tall = width//6, round(width/6*H/W)
        cells = [(poses[2][1], 1, 0), (poses[3][1], 1, 1)] if poses else []
        for name in chain:
            cells += [(drawn[same[name]][0], 1, beat) for beat in (0, 1, 3)]
        for n, (sheet, view, beat) in enumerate(cells):
            rows.append(f"paste {n % 6*big} {top+n//6*tall} {big} {tall} "
                        f"{W*view} {H*beat} {W} {H} {sheet}")
        top += tall*((len(cells)+5)//6)+34
    if poses:
        rows.append(f"text 8 {top-8} 14 THE CARRY by what the feet do: side, straight behind "
                    "at four blocks, filled black from behind")
        for n, (name, sheet, beat, tick) in enumerate(poses):
            x, y = n % 4, n//4
            for i, view in enumerate((0, 1, 3)):
                rows.append(f"paste {round((x*2.75+i*.9)*w)} {top+y*round(h*.9)} {round(w*.9)} "
                            f"{round(h*.9)} {W*view} {H*beat} {W} {H} {sheet}")
        top += round(h*.9)*((len(poses)+3)//4)+30
    failed = None in drawn.values()
    for name, value in drawn.items():
        if not value:
            continue
        sheet, times = value
        rows.append(f"text 8 {top-8} 14 {name.upper()}  {kinds[name]}   beats "
                    + " / ".join(f"{t:g}" for t in times)
                    + "   (side and rear three-quarter of each beat, then filled black at first live)")
        for beat in range(5):
            for view in (0, 1):
                rows.append(f"paste {(2*beat+view)*w} {top} {w} {h} {W*view} {H*beat} {W} {H} {sheet}")
        rows.append(f"paste {10*w} {top} {w} {h} {W*3} {H} {W} {H} {sheet}")
        top += h+26
    base.mkdir(parents=True, exist_ok=True)
    (base/"layout.txt").write_text("\n".join([f"{width} {top}"]+rows)+"\n")
    args.out.parent.mkdir(parents=True, exist_ok=True)
    java("Review", base/"layout.txt", args.out)
    text = "\n".join(report)+"\n"
    args.out.with_suffix(".txt").write_text(text)
    print(text, args.out)
    if failed:
        raise SystemExit("Some cells failed to render. Check the report.")


if __name__ == "__main__":
    main()
