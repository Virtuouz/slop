"""Bake a trusted Python move file and show the packed result."""
import argparse
import json
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
from time import perf_counter

from kit import ROOT, CALIBRATION
from kit.export import export, java, play, prepare
from kit.observations import illustrate
from review import measure


def render(folder, name, mirror, beats=(), length=CALIBRATION["base"]):
    java("Preview", folder, str(mirror), name.upper(), str(length), *map(str, beats))


def sketch(source, move, context, mirror, beats=()):
    start = perf_counter()
    if not context.isidentifier() or context not in move.versions:
        raise ValueError(f"choose one of {list(move.versions)}")
    folder = ROOT/"build/sketch"/source.stem/(context+("-left" if mirror else ""))
    folder.mkdir(parents=True, exist_ok=True)
    report = folder/"report.txt"
    try:
        # Clear only our outputs, including the last good film if the next take fails.
        for name in ("source", "data", "assets", "frames"):
            if (folder/name).exists():
                shutil.rmtree(folder/name)
        for name in ("sheet.png", "quarter.mp4", "review.html", "clearance.txt"):
            (folder/name).unlink(missing_ok=True)
        export(folder, move, move.versions[context])
        baked = perf_counter()
        length = move.kind.base if move.kind else CALIBRATION["base"]
        room = ""
        if move.weapon:
            # Show the closest approaches too, even if the haft goes through the body.
            render(folder, "", mirror, length=length)
            line = (folder/"clearance.txt").read_text().split(" rows")[0]
            words = line.split()
            times = beats or [t for s in move.spans for t in (s.start, s.mark, s.end)]
            beats = sorted(set(times) | {float(words[4]), float(words[8])})
            room = f"Clearance in pixels (part and tick) {line}. "
        render(folder, source.stem, mirror, beats, length)
        numbers, notes = measure(folder, move, move.versions[context])
        illustrate(folder, notes, move)
        message = (f"{source.stem} {context} packed. See review.html and sheet.png. {room}"
                   f"Bake {baked-start:.2f}s, check and render {perf_counter()-baked:.2f}s.")
    except (ValueError, KeyError, TypeError, OSError, subprocess.CalledProcessError) as e:
        report.write_text(f"{source.stem} {context} failed. {e}\n")
        raise
    report.write_text("\n".join([message, numbers, *notes])+"\n")
    print(message, folder, flush=True)
    return folder


def stage(folder):
    """Leave a built table in the stand's run folder. It stays until the next stage or play."""
    for kind, target, version in (("data", "datapacks", 48), ("assets", "resourcepacks", 34)):
        pack = ROOT/"testbed/run/shots"/target/"sketch"
        if pack.exists():
            shutil.rmtree(pack)
        pack.mkdir(parents=True)
        (pack/"pack.mcmeta").write_text(json.dumps(
            dict(pack=dict(pack_format=version, description="Combat sketch"))))
        shutil.copytree(folder/kind, pack/kind)
        print(pack)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=["bake", "play", "set", "chain"])
    parser.add_argument("source", type=Path)
    group = parser.add_mutually_exclusive_group()
    group.add_argument("--context")
    group.add_argument("--all", action="store_true")
    parser.add_argument("--left", action="store_true")
    parser.add_argument("--beats", nargs="+", type=float, default=(),
                        help="ticks for the rows of the sheet instead of the three live beats")
    parser.add_argument("--route", nargs="+", help="chain visits, e.g. s1_still s2_still")
    parser.add_argument("--stage", action="store_true",
                        help="with set: leave the table in the film stand as packs called sketch")
    parser.add_argument("--helper", type=Path, help="optional BossShots queue script")
    args = parser.parse_args()
    if args.command == "play" and (args.left or args.all):
        parser.error("play one context and set main arm in the client")
    if args.command == "chain":
        from kit.chain import film
        from kit.export import CLASSPATH
        from kit.table import moveset
        if not CLASSPATH.exists():
            parser.error("ask for a prepared sketch classpath in this checkout")
        spec = runpy.run_path(str(args.source))
        rows = list(spec["steps"])

        def node(cell):
            row, column = cell.split()
            return ("heavy" if row == "heavy" else f"s{rows.index(row)+1}")+"_"+column

        nodes = args.route or [node(cell) for cell in spec.get("chain", [])]
        moveset(args.source)
        film(ROOT/"build/sketch"/args.source.stem/"set", nodes, args.left)
        return
    if args.command == "set":
        from kit.table import moveset
        if args.left or args.context or args.all:
            parser.error("set builds all cells from the right-handed master")
        prepare(args.helper)
        moveset(args.source)
        if args.stage:
            stage(ROOT/"build/sketch"/args.source.stem/"set")
        return
    move = runpy.run_path(str(args.source))["move"]
    prepare(args.helper)
    if not move.versions:
        parser.error("give the move at least one version")
    contexts = move.versions if args.all else [args.context or next(iter(move.versions))]
    for context in contexts:
        folder = sketch(args.source, move, context, args.left, args.beats)
        if args.command == "play":
            play(folder, move, args.helper)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, TypeError, OSError, subprocess.CalledProcessError) as error:
        sys.exit(f"Check the drawing. {error}")
