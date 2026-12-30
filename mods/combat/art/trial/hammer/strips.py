"""One move large: its keys from the side and from behind, and a filmstrip at tick steps. Or
several moves as thumbnail strips to choose between.

python3 -B mods/combat/art/trial/hammer/strips.py vault build/review/903-vault.png
python3 -B mods/combat/art/trial/hammer/strips.py air build/review/903-air.png
python3 -B mods/combat/art/trial/hammer/strips.py wheel build/review/903-wheel.png
"""
from importlib.util import module_from_spec, spec_from_file_location
from pathlib import Path
import runpy
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parents[1]))
# The hammer's review beside this file, whatever else is called review.
_spec = spec_from_file_location("hammer_review", HERE/"review.py")
review = module_from_spec(_spec)
_spec.loader.exec_module(review)
from kit import ROOT
from kit.export import java, prepare

W, H = review.W, review.H
QUARTER = (-.8, -.26, 4)  # round to the weapon side, down, blocks away: as far as the play camera


def sheet(folder, file, version, beats, name, frame=None):
    move = runpy.run_path(str(HERE/file))["move"]
    review.render(folder, name, move, move.versions[version], beats, frame=frame)
    return folder/"sheet.png"


def vault(out):
    base = ROOT/"build/review/903/vault"
    move = runpy.run_path(str(HERE/"vault.py"))["move"]
    motion = move.versions["sprinting"]
    wide = dict(zoom=.47, drop=32)
    ride = [(4, "set: the haft leans back at the fighter"), (5, "off the ground, behind it"),
            (6, "hips up past the fists"), (7, "flat over the head, haft upright"),
            (8, "past: the haft leans away"), (9, "it tears out")]
    rest = [(2, "the head swings out"), (14, "the tuck"), (14.75, "over the top, live"),
            (15.5, "the slam"), (16.5, "it jumps back: leave")]
    beats = [t for t, _ in ride+rest]
    review.render(base/"keys", "vault", move, motion, beats, frame=wide)
    review.render(base/"bow", "bow", move, motion, [10, 11.25, 12.5], frame=dict(zoom=.8, drop=60))
    review.render(base/"quarter", "bow", move, motion, [10, 11.25, 12.5], rear=QUARTER,
                  frame=dict(zoom=.8, drop=60))
    ticks = list(range(0, 24))
    review.render(base/"film", "vault", move, motion, ticks)
    keys, bow, quarter, film = (base/n/"sheet.png" for n in ("keys", "bow", "quarter", "film"))
    w, h = 330, 250
    rows = ["text 8 22 18 THE VAULT AND THE SLAM (one sprint). Live 14.5 to 15.75, one span. "
            "Leave 16.5."]
    top = 34
    rows.append(f"text 8 {top+14} 15 THE RIDE, from the side: the head lies still, the haft "
                "sweeps over it and the body swings through feet first")
    top += 20
    for n, (tick, words) in enumerate(ride):
        rows.append(f"text {n*w+6} {top+14} 13 {tick:g}  {words}")
        rows.append(f"paste {n*w} {top+18} {w} {h} 0 {H*n} {W} {H} {keys}")
    top += h+26
    rows.append(f"text 8 {top+14} 15 THE BOW, held 10 to 12.5, here at 11.25: from the side, "
                "from behind at play distance, from behind and to the side")
    top += 20
    big = 660, 500
    for n, image in enumerate((bow, bow, quarter)):
        rows.append(f"paste {n*big[0]} {top} {big[0]} {big[1]} {W*(n > 0)} {H} {W} {H} {image}")
    top += big[1]+6
    rows.append(f"text 8 {top+14} 15 BEFORE AND AFTER, side over rear")
    top += 20
    wide_w = 6*w//5
    tall = round(wide_w*H/W)
    for n, (tick, words) in enumerate(rest):
        rows.append(f"text {n*wide_w+6} {top+14} 13 {tick:g}  {words}")
        for view in (0, 1):
            rows.append(f"paste {n*wide_w} {top+18+view*tall} {wide_w} {tall} {W*view} "
                        f"{H*(len(ride)+n)} {W} {H} {keys}")
    top += 2*tall+26
    rows.append(f"text 8 {top+14} 14 EVERY TICK, 0 to 23: from behind, then from the side")
    top += 20
    small = 6*w//12
    low = round(small*H/W)
    for n, tick in enumerate(ticks):
        x, y = n % 12*small, top+n//12*(2*low+8)
        for view in (1, 0):
            rows.append(f"paste {x} {y+(1-view)*low} {small} {low} {W*view} {H*n} {W} {H} {film}")
    top += 2*(2*low+8)
    (base/"layout.txt").write_text("\n".join([f"{6*w} {top}"]+rows)+"\n")
    java("Review", base/"layout.txt", out)


def air(out):
    base = ROOT/"build/review/903/air"
    spec = runpy.run_path(str(HERE/"proposals.py"))["PROPOSALS"]
    w, h = 283, 214
    rows, top = ["text 8 22 18 THREE WAYS TO STRIKE FROM A JUMP: proposals, from the side and "
                 "from behind at play distance. None is in the table."], 34
    for name, (file, beats, words, *frame) in spec.items():
        image = sheet(base/name, file, "air", beats, name, *frame)
        rows.append(f"text 8 {top+16} 15 {name.upper()}: {words}")
        for n, tick in enumerate(beats):
            rows.append(f"text {n*w+6} {top+36} 12 tick {tick:g}")
            for view in (0, 1):
                rows.append(f"paste {n*w} {top+40+view*h} {w} {h} {W*view} {H*n} {W} {H} {image}")
        top += 2*h+52
    (base/"layout.txt").write_text("\n".join([f"{7*w} {top}"]+rows)+"\n")
    java("Review", base/"layout.txt", out)


def wheel(out):
    base = ROOT/"build/review/903/wheel"
    move = runpy.run_path(str(HERE/"air_wheel.py"))["move"]
    motion = move.versions["air"]
    keys = [(2.5, "the head goes out level"), (4.5, "leaning back against it"),
            (6.5, "round, live"), (8, "down: the sweep"), (8.5, "leave: head ahead, still turning"), (10.5, "no press: on round"),
            (13, "pulled round once more")]
    review.render(base/"keys", "wheel", move, motion, [t for t, _ in keys])
    ticks = list(range(0, int(move.keys[-1].tick)+1))
    review.render(base/"film", "wheel", move, motion, ticks)
    large, film = base/"keys/sheet.png", base/"film/sheet.png"
    w, h = 283, 214
    a, b = move.live
    rows = [f"text 8 22 18 THE WHEEL (one rising). Live {a:g} to {b:g}, one span. Leave "
            f"{move.leave:g}. Keys from the side and from behind at play distance."]
    top = 34
    for n, (tick, words) in enumerate(keys):
        rows.append(f"text {n*w+6} {top+14} 13 {tick:g}  {words}")
        for view in (0, 1):
            rows.append(f"paste {n*w} {top+18+view*h} {w} {h} {W*view} {H*n} {W} {H} {large}")
    top += 2*h+26
    rows.append(f"text 8 {top+14} 14 EVERY TICK: from behind, then from the side")
    top += 20
    per = (len(ticks)+1)//2
    small = 7*w//per
    low = round(small*H/W)
    for n, tick in enumerate(ticks):
        x, y = n % per*small, top+n//per*(2*low+8)
        for view in (1, 0):
            rows.append(f"paste {x} {y+(1-view)*low} {small} {low} {W*view} {H*n} {W} {H} {film}")
    top += 2*(2*low+8)
    (base/"layout.txt").write_text("\n".join([f"{7*w} {top}"]+rows)+"\n")
    java("Review", base/"layout.txt", out)


if __name__ == "__main__":
    prepare(None)
    out = Path(sys.argv[2]).resolve()
    out.parent.mkdir(parents=True, exist_ok=True)
    dict(vault=vault, air=air, wheel=wheel)[sys.argv[1]](out)
    print(out)
