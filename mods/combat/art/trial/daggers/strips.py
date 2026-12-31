"""The dash after a perfect dodge, large: its keys from the side, from behind to the right and
from straight behind, with a camera that follows the fighter, its outline at the pass, every
half tick, and the level lunge it replaced beside it.

python3 -B mods/combat/art/trial/daggers/strips.py build/review/911-dash.png
"""
import os
from pathlib import Path
import runpy
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1]))
from kit import ROOT
from kit.export import export, java, prepare

W, H = 360, 272
KEYS = [(1, "the coil"), (2, "open: a quarter round"), (3, "the pass: level, half round"),
        (4, "three quarters"), (5, "closing, righting"), (6, "down, low, turned")]


def render(folder, file, version, beats, **look):
    if folder.exists():
        shutil.rmtree(folder)
    folder.mkdir(parents=True)
    move = runpy.run_path(str(HERE/file))["move"]
    export(folder, move, move.versions[version])
    for name in ("SKETCH_REAR", "SKETCH_ZOOM", "SKETCH_FOLLOW"):
        os.environ.pop(name, None)
    os.environ.update({"SKETCH_"+k.upper(): str(v) for k, v in look.items()})
    java("Preview", folder, "false", Path(file).stem.upper(), str(move.kind.base), *map(str, beats))
    return folder/"sheet.png"


def main(out):
    base = ROOT/"build/review/911/dash"
    ticks = [t for t, _ in KEYS]
    keys = render(base/"keys", "dash.py", "still", ticks, follow=1, zoom=1.15)
    behind = render(base/"behind", "dash.py", "still", ticks, follow=1, zoom=1.15, rear=0)
    halves = [n/2 for n in range(0, 17)]
    film = render(base/"film", "dash.py", "still", halves, follow=1)
    old = render(base/"old", "lunge.py", "still", [.25, 1.5, 3.5, 5.5, 8], follow=1)
    w, h = 400, 302
    rows = ["text 8 22 18 THE DASH AFTER A PERFECT DODGE: the pinwheel. One turn, tipped to 74 "
            "degrees at tick 3. Both blades live 1.25 to 5. Leave 6."]
    top = 34
    for words, image, view in (("from the side", keys, 0), ("from behind, to the right", keys, 1),
                               ("from straight behind", behind, 1), ("the outline", keys, 3)):
        rows.append(f"text 8 {top+14} 15 {words.upper()}")
        top += 20
        for n, (tick, note) in enumerate(KEYS):
            rows.append(f"paste {n*w} {top} {w} {h} {W*view} {H*n} {W} {H} {image}")
            rows.append(f"text {n*w+6} {top+h-8} 13 {tick:g}  {note}")
        top += h+8
    rows.append(f"text 8 {top+14} 15 EVERY HALF TICK, 0 to 8: from behind to the right, then "
                "from the side")
    top += 20
    per = 9
    small = 6*w//per
    low = round(small*H/W)
    for n, tick in enumerate(halves):
        x, y = n % per*small, top+n//per*(2*low+8)
        for view in (1, 0):
            rows.append(f"paste {x} {y+(1-view)*low} {small} {low} {W*view} {H*n} {W} {H} {film}")
    top += 2*(2*low+8)
    rows.append(f"text 8 {top+14} 15 THE LEVEL LUNGE IT REPLACED (now the sprint opener): "
                "ticks 0.25, 1.5, 3.5, 5.5, 8, from the side over from behind to the right")
    top += 20
    for n in range(5):
        for view in (0, 1):
            rows.append(f"paste {n*w} {top+view*h} {w} {h} {W*view} {H*n} {W} {H} {old}")
    top += 2*h
    (base/"layout.txt").write_text("\n".join([f"{6*w} {top}"]+rows)+"\n")
    java("Review", base/"layout.txt", out)


if __name__ == "__main__":
    prepare(None)
    out = Path(sys.argv[1]).resolve()
    out.parent.mkdir(parents=True, exist_ok=True)
    main(out)
    print(out)
