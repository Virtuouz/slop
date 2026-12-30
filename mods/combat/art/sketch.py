"""Bake a trusted Python move file and show the packed result."""
import argparse
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
from time import perf_counter

from kit import ROOT, CALIBRATION
from kit.export import export, java, play, prepare


def render(folder, name, mirror):
    java("Preview", folder, str(mirror), name.upper(), str(CALIBRATION["base"]))


def sketch(source, move, context, mirror):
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
        for name in ("sheet.png", "quarter.mp4"):
            (folder/name).unlink(missing_ok=True)
        export(folder, move, move.versions[context])
        baked = perf_counter()
        render(folder, source.stem, mirror)
        message = (f"{source.stem} {context} passed packed grip, foot contacts, torso screen, "
                   f"catch and bundle checks. Live ticks {move.live}. "
                   f"Bake {baked-start:.2f}s, check and render {perf_counter()-baked:.2f}s.")
    except (ValueError, KeyError, TypeError, OSError, subprocess.CalledProcessError) as e:
        report.write_text(f"{source.stem} {context} failed. {e}\n")
        raise
    report.write_text(message+"\n")
    print(message, folder, flush=True)
    return folder


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=["bake", "play", "set"])
    parser.add_argument("source", type=Path)
    group = parser.add_mutually_exclusive_group()
    group.add_argument("--context")
    group.add_argument("--all", action="store_true")
    parser.add_argument("--left", action="store_true")
    parser.add_argument("--helper", type=Path, help="optional BossShots queue script")
    args = parser.parse_args()
    if args.command == "play" and (args.left or args.all):
        parser.error("play one context and set main arm in the client")
    if args.command == "set":
        from kit.table import moveset
        if args.left or args.context or args.all:
            parser.error("set builds all cells from the right-handed master")
        prepare(args.helper)
        return moveset(args.source)
    move = runpy.run_path(str(args.source))["move"]
    prepare(args.helper)
    if not move.versions:
        parser.error("give the move at least one version")
    contexts = move.versions if args.all else [args.context or next(iter(move.versions))]
    for context in contexts:
        folder = sketch(args.source, move, context, args.left)
        if args.command == "play":
            play(folder, move, args.helper)


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, TypeError, OSError, subprocess.CalledProcessError) as error:
        sys.exit(f"Check the drawing. {error}")
