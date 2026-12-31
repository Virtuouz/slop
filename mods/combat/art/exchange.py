"""Send a trusted sword sketch out to edit, or preview a returned take."""
import argparse
import json
from pathlib import Path
import runpy

from bake import write
from kit import draw
from kit.export import bundle, fragments
from kit.interchange import flatten, scene
from sketch import render


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("move", type=Path)
    parser.add_argument("context")
    parser.add_argument("output", type=Path, help="new output directory")
    parser.add_argument("--take", type=Path, help="edited .gltf, omit to export the rig")
    args = parser.parse_args()
    move = runpy.run_path(str(args.move))["move"]
    motion = move.versions[args.context]
    source = draw(move, motion)
    if move.weapon or move.kind or "slop_shield" in source["extras"]:
        parser.error("choose a single straight sword sketch")
    folder = args.output
    folder.mkdir(parents=True)
    if not args.take:
        write(folder/"fighter.gltf", scene(source))
        return
    take = flatten(source, json.loads(args.take.read_text()), args.take.parent)
    write(folder/"source/sketch/cut.gltf", take)
    (folder/"picture.txt").write_text("quiet\n" if move.quiet else "")
    graph, profile = fragments(move, take["extras"]["slop_support"], motion.reverse)
    bundle(folder, graph, profile)
    render(folder, args.take.stem, False, move.beats or ())


if __name__ == "__main__":
    main()
