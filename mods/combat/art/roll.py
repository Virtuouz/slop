"""Check, draw and bake the rolls of trusted Python files. Needs only Python 3.

python3 -B mods/combat/art/roll.py sheet build/review/907-dagger.png mods/combat/art/rolls/dagger.py
python3 -B mods/combat/art/roll.py close build/review/close.png mods/combat/art/rolls/dagger.py --only "dagger left"
python3 -B mods/combat/art/roll.py check mods/combat/art/rolls/dagger.py
python3 -B mods/combat/art/roll.py bake mods/combat/art/rolls/dagger.py
"""
import argparse
import json
from pathlib import Path
import runpy

from bake import write
from kit import ROOT
from kit.roll import export, report, solved
from kit.rollsheet import Canvas, block_height, draw, panel


def load(files, only):
    for file in files:
        rolls = runpy.run_path(str(file))["rolls"]
        for name, roll in rolls.items():
            if not only or name in only:
                yield Path(file).stem, name, solved(roll)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("command", choices=("check", "sheet", "close", "bake"))
    parser.add_argument("paths", nargs="+", type=Path)
    parser.add_argument("--view", choices=("rear", "side", "front", "three"))
    parser.add_argument("--only", nargs="*", help="names of rolls to keep")
    args = parser.parse_args()
    out = args.paths.pop(0) if args.command in ("sheet", "close") else None
    found = list(load(args.paths, args.only))
    if args.command == "sheet":
        height = sum(block_height(len(report(s))) for _, _, s in found)
        canvas = Canvas(2060, height+20)
        top = 10
        for _, name, s in found:
            top += draw(canvas, top, name, s)
        canvas.save(out)
        print(out)
    if args.command == "close":
        # The telling view of each roll, twice as large, for a look at single keys.
        canvas = Canvas(1980, 880*len(found))
        for row, (_, name, s) in enumerate(found):
            view = args.view or ("rear" if s.roll.way in ("left", "right") else "side")
            for k in range(10):
                t = round(s.roll.end*k/9*2)/2
                canvas.paste(panel(s, t, view, 392, 432, 7.8), 10+(k % 5)*394,
                             10+row*880+(k//5)*436)
        canvas.save(out)
        print(out)
    flagged = 0
    for stem, name, s in found:
        print(name)
        for ok, words in report(s):
            flagged += not ok
            print("  "+("ok    " if ok else "FLAG  ")+words)
        if args.command == "bake":
            folder = ROOT/"build/roll"/stem
            clip = f"slop_combat:roll/{name.replace(' ', '_')}"
            drawing, data = export(s, clip)
            file = name.replace(" ", "_")
            write(folder/f"{file}.gltf", drawing)
            (folder/f"{file}.json").write_text(json.dumps(data, separators=(",", ":"))+"\n")
            print("  wrote", folder/f"{file}.gltf", "and .json")
    print(f"{flagged} flagged")


if __name__ == "__main__":
    main()
