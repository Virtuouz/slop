"""The rehearsal and the review sheet of the ultra's trial table.

    python3 mods/combat/art/trial/ultra/sheet.py [look NAME...]
"""
import json
import os
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
sys.path.insert(0, str(Path(__file__).resolve().parent))

from coulter import COULTER  # noqa: E402
from kit import ROOT  # noqa: E402
from kit.drawn import java  # noqa: E402
import compare  # noqa: E402
import moves  # noqa: E402

FOLDER = moves.FOLDER
HAFT = [-.39, .12, .07]
# A clip, the cell that shows it, and the five beats of a new move's row.
NEW = dict(vault1=("s1_rising", [3, 6, 8, 10, 12]), haul1=("s1_landed", [2, 5.75, 7, 9.5, 28]),
           skim1=("s1_crouch", [2, 5, 7, 10, 29]), flip2=("s2_rising", [1, 4.75, 8.5, 10, 14]),
           flip4=("s4_rising", [1, 4.75, 8.5, 10, 14]), haul3=("s3_landed", [2, 5.75, 7, 9.5, 28]),
           s5_left_fix=("s5_left", [2, 3.5, 5, 9, 32]), s5_right_fix=("s5_right", [2, 3.5, 5, 9, 32]))


# Read from behind the weapon's shoulder: from the other side the blade hides behind the body.
FLANK = ("s5_right_fix", "flip2", "flip3", "flip4", "haul1", "haul2", "haul3", "haul4")


def heights(clip):
    if not clip.air:
        return None
    return [clip.air[min(len(clip.air)-2, i//4)]*(1-i % 4/4)
            + clip.air[min(len(clip.air)-1, i//4+1)]*(i % 4/4) for i in range(int(clip.end*4)+1)]


def rehearse(clips, wanted, target=None):
    """Runs the packed nodes through the version 2 solver. wanted maps a name to (clip, node,
    ticks). Gives the rows of each: see Slab.java for what they hold."""
    jobs = []
    for name, (clip, node, ticks) in wanted.items():
        job = dict(graph="heavy" if node.startswith("heavy") else "cut", node=node, name=name,
                   ticks=ticks, out=str(FOLDER/("look_"+name)))
        if heights(clips[clip]):
            job["air"] = heights(clips[clip])
        if target:
            job["target"] = target
        if name in FLANK:
            job["flank"] = -1
        jobs.append(job)
    (FOLDER/"jobs.json").write_text(json.dumps(dict(
        outline=COULTER.outline, thick=COULTER.thick, haft=HAFT, jobs=jobs)))
    java("Slab", FOLDER, FOLDER/"jobs.json")
    return {name: json.loads((FOLDER/f"look_{name}.json").read_text()) for name in wanted}


def facts(clip, rows):
    """What the checks say about one node."""
    gap = min(rows, key=lambda r: r[19])
    return dict(end=clip.end, live=clip.live, leave=clip.leave, loose=clip.loose,
                floor=(round(gap[19], 2), gap[0]), main=round(max(r[20] for r in rows), 2),
                off=round(max(r[21] for r in rows), 2),
                travel=[round(v, 2) for v in clip.root(clip.end)])


def contact(rows, live, target=(0, 2.0)):
    """A side finish against a target ahead of where it began: the nearest the steel's line
    comes to it inside the live span, when, how far the fighter has slid by then and how far
    off the fighter's own facing the target stands (the rear camera looks along it)."""
    from math import atan2, degrees, hypot
    from kit import PIXEL
    best = None
    for r in rows:
        if not live[0] <= r[0] <= live[1]:
            continue
        mx, mz = r[26]*PIXEL, -r[27]*PIXEL  # left, forward
        a = (r[4]*PIXEL+mx, -r[6]*PIXEL+mz)
        b = (r[1]*PIXEL+mx, -r[3]*PIXEL+mz)
        dx, dz = b[0]-a[0], b[1]-a[1]
        u = max(0, min(1, ((target[0]-a[0])*dx+(target[1]-a[1])*dz)/(dx*dx+dz*dz)))
        gap = hypot(a[0]+u*dx-target[0], a[1]+u*dz-target[1])-.3
        bearing = degrees(atan2(target[0]-mx, target[1]-mz))
        if best is None or gap < best[0]:
            best = (round(gap, 2), r[0], round(hypot(mx, mz), 2), round(bearing))
    return best


def frame(take, view, tick, out):
    """One picture of a control film, which runs at twenty ticks a second."""
    import subprocess
    out.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run([os.environ.get("FFMPEG", "ffmpeg"), "-loglevel", "error", "-y", "-ss",
                    f"{tick/20:.3f}", "-i", str(compare.CONTROL/take.rsplit("/", 1)[0]/view/"film.mp4"),
                    "-frames:v", "1", str(out)], check=True)
    return out


def review(out=ROOT/"build/review/904.png"):
    clips, revision = moves.build()
    steps, held = moves.table()
    node = {}
    for row, cells in [*steps.items(), ("heavy", held)]:
        for column, clip in cells.items():
            node.setdefault(clip, f"{row}_{column}")
    old = ["s1_still", "s2_still", "s3_still", "s4_still", "s5_forward", "s5_back", "heavy_still"]
    wanted = {n: (n, node[n], [2, clips[n].check, clips[n].check+5]) for n in old}
    wanted |= {n: (n, node[n], ticks) for n, (_, ticks) in NEW.items() if n in node}

    for extra in ("haul2", "haul4", "flip3", "flip4"):
        if extra in node:
            NEW.setdefault(extra, (node[extra], NEW["haul1" if extra[0] == "h" else "flip2"][1]))
            wanted[extra] = (extra, node[extra], NEW[extra][1])
    wanted["s1_left"] = ("s1_left", node["s1_left"], [2, 5, 7, 10, 30])
    rows = rehearse(clips, wanted, target=None)
    sides = rehearse(clips, {n: wanted[n] for n in ("s5_left_fix", "s5_right_fix")},
                     target=[0, 2.0])
    rows |= sides
    W, H, lines, text, y = 2160, 0, [], [], 40
    pad = ROOT/"build/review/904"

    def say(x, yy, size, words):
        lines.append(f"text {x} {yy} {size} {words}")

    def panel(x, yy, w, h, name, row, view):
        lines.append(f"paste {x} {yy} {w} {h} {360*view} {272*row} 360 272 "
                     f"{FOLDER}/look_{name}.png")

    say(20, y, 26, f"Ultra greatsword on move profiles, trial revision {revision}: "
        "hop-in aerial, landing, lights 1 to 5 with the directed finish, jump attack")
    y += 14
    chain = [("vault1", 1, "hop-in 6"), ("vault1", 2, "hop-in 8"), ("haul2", 2, "landing 7"),
             ("s1_still", 1, "light 1"), ("s2_still", 1, "light 2"), ("s3_still", 1, "light 3"),
             ("s4_still", 1, "light 4"), ("s5_forward", 1, "finish"), ("flip2", 1, "jump 4.75"),
             ("flip2", 3, "jump 10")]
    for i, (name, row, label) in enumerate(chain):
        if name not in wanted:
            continue
        panel(i*216, y, 216, 163, name, row, 1)
        say(i*216+8, y+158, 14, label)
    y += 200
    say(20, y, 22, "Preserved: today's film (left three) beside the trial through the version 2 "
        "solver (right three) at tick 2, the stock hit check and five ticks on")
    y += 12
    text.append("PRESERVED (blocks; film against the packed trial clip, about the fighter's feet)")
    for name in old:
        e = compare.equivalence(name, clips[name], rows[name])
        f = facts(clips[name], rows[name])
        for i, tick in enumerate(wanted[name][2]):
            shot = frame(e["take"], "side", e["start"]+tick, pad/f"{name}_{i}.png")
            lines.append(f"paste {i*250} {y} 250 140 0 0 854 480 {shot}")
            panel(760+i*186, y, 186, 140, name, i, 0)
        mean, worst = e["mean"], e["worst"]
        words = [f"{name}: tip mean {mean['tip']:.3f} worst {worst['tip'][0]:.3f} at tick {worst['tip'][1]}",
                 f"fists {mean['fist']:.3f} / {mean['off']:.3f}, neck {mean['neck']:.3f} "
                 f"({e['frames']} film pictures, start {e['start']:.1f})",
                 f"hit check {clips[name].check}, live {f['live'][0]}-{f['live'][1]}, next at "
                 f"{f['leave']}, ends {f['end']}",
                 f"travel film {e['film_travel'][0]:+.2f} {e['film_travel'][1]:+.2f}, trial "
                 f"{e['trial_travel'][0]:+.2f} {e['trial_travel'][1]:+.2f}; floor {f['floor'][0]}"
                 + ("; off hand on its arm" if f["loose"] else "")]
        for i, w in enumerate(words):
            say(1330, y+26+i*28, 17, w)
        text.append(" | ".join(words))
        y += 146
    y += 30
    say(20, y, 22, "New and changed cells: five beats from the side, the same from the rear at "
        "eight blocks, black at the first live tick")
    y += 12
    text.append("NEW")
    for name, (cell, ticks) in list(NEW.items())+[("s1_left", ("s1_left", [2, 5, 7, 10, 30]))]:
        if name not in wanted:
            continue
        for i in range(5):
            panel(i*196, y, 196, 148, name, i, 0)
            panel(980+i*196, y, 196, 148, name, i, 1)
        f = facts(clips[name], rows[name])
        first = min(range(5), key=lambda i: abs(ticks[i]-f["live"][0]))
        lines.append(f"paste 1960 {y} 196 148 720 {272*first} 360 272 {FOLDER}/look_{name}.png")
        words = (f"{name} in {cell}: beats {ticks}, live {f['live'][0]}-{f['live'][1]}, next at "
                 f"{f['leave']}, ends {f['end']}, travel {f['travel'][0]:+.2f} {f['travel'][2]:+.2f}, "
                 f"floor {f['floor'][0]}, reach {f['main']}/{f['off']} px"
                 + ("; off hand on its arm" if f["loose"] else ""))
        if name.startswith("s5_"):
            words += "; steel to target %.2f at tick %s, slid %.2f, target %d deg off facing" % contact(
                rows[name], f["live"])
        if clips[name].note:
            words += "; "+clips[name].note
        say(8, y+166, 15, words[:250])
        text.append(words)
        y += 176
    lines.insert(0, f"{W} {y+10}")
    plan = pad/"layout.txt"
    plan.write_text("\n".join(lines)+"\n")
    java("Review", plan, out)
    out.with_suffix(".txt").write_text("\n".join(text)+"\n")
    return text


if __name__ == "__main__":
    if sys.argv[1:2] == ["look"]:
        clips, revision = moves.build()
        names = sys.argv[2:] or list(NEW)
        rows = rehearse(clips, {n: (n, *NEW[n]) for n in names})
        for n in names:
            print(n, facts(clips[n], rows[n]))
    else:
        print("\n".join(review()))
