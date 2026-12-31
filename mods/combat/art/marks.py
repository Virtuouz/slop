"""Draft editable move marks from a finished kit drawing, table chain or supported glTF."""
import argparse
import json
from math import isfinite
from pathlib import Path
import runpy
import sys
from tempfile import TemporaryDirectory

from bake import write
from kit import ROOT, draw
from kit.export import DATA, java, prepare
from kit.marks import frames, propose
from kit.observed import compare_take, evidence
from kit.pickup import pickups
from kit.table import table


def drawings(source, chain, context):
    if source.suffix == ".gltf":
        if chain or context:
            raise ValueError("give one finished glTF without a context or chain")
        yield source.stem, json.loads(source.read_text()), None, None
        return
    spec = runpy.run_path(str(source))
    if "move" in spec:
        move = spec["move"]
        if chain:
            raise ValueError("use a movement table with --chain")
        if not move.versions or (context and context not in move.versions):
            raise ValueError(f"choose a context from {list(move.versions)}")
        name = context or next(iter(move.versions))
        yield name, draw(move, move.versions[name]), move, (None, None, move.versions[name].reverse)
        return
    if context:
        raise ValueError("choose table cells with --chain")
    _, cells, _ = table(source, spec["steps"], spec.get("dash", .8), spec.get("heavy"))
    chain = chain or [row+" still" for row in spec["steps"]]
    for i, (name, (node, entry)) in enumerate(zip(chain, pickups(spec, cells, chain))):
        _, move, motion = cells[tuple(name.split())]
        yield name, draw(move, motion), move, (node, entry if i or entry else None, motion.reverse)


def danger(move, track, reverse):
    if reverse and move.kind and move.kind.pair:
        track = "main" if track == "off" else "off"
    return [(s.start, s.end) for s in move.spans if s.hand == track]


def read(folder, drawings, surface):
    clips = []
    for i, (name, drawing, move, entry) in enumerate(drawings):
        if "slop_support" not in drawing.get("extras", {}):
            raise ValueError(f"{name} needs version 2 support for travel and strike sections")
        write(folder/f"source/sketch/m{i}.gltf", drawing)
        clips.append((name, move, entry))
    java("ClipCompiler", folder/"source", folder)
    for i, (name, move, entry) in enumerate(clips):
        path, support = [json.loads((folder/DATA/f"{part}/m{i}.json").read_text())
                         for part in ("path", "support")]
        samples = list(frames(path, support, surface))
        hand = None
        if move:
            node, offset, reverse = entry
            sections = support["art"]["strike"]
            selected = surface or next(iter(sections))
            hand = dict(node=node, entry=offset, surface=selected,
                        danger=danger(move, sections[selected]["track"], reverse),
                        leave=move.leave if move.leave is not None else move.keys[-1].tick,
                        impact=move.impact, step=samples[-1].root,
                        lift=max(frame.root[1] for frame in samples), markers=move.markers)
        yield name, samples, hand


def compare(clips, **target):
    for i, (name, samples, hand) in enumerate(clips):
        following = clips[i+1][1] if i+1 < len(clips) else None
        if following:
            pickup = (clips[i+1][2] or {}).get("entry") or 0
            following = following[round(pickup*4):]
            if len(following) < 2:
                following = None
        draft = propose(samples, following, entry=(hand or {}).get("entry"), **target)
        yield dict(clip=name, hand=hand, draft=draft)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--helper", type=Path)
    parser.add_argument("--context")
    parser.add_argument("--take", type=Path, nargs="+", help="one-target table takes to compare")
    parser.add_argument("--chain", nargs="+")
    parser.add_argument("--surface", help="strike section to measure")
    parser.add_argument("--speed", type=float, default=.45, help="minimum blocks per clip tick")
    parser.add_argument("--fraction", type=float, default=.4, help="share of peak for another blow")
    parser.add_argument("--bottom", type=float, default=0, help="target feet above floor")
    parser.add_argument("--height", type=float, default=2.25, help="target top above floor")
    parser.add_argument("--width", type=float, default=1.25, help="blocks either side of aim")
    args = parser.parse_args()
    if not all(isfinite(v) and v > 0 for v in (args.speed, args.height, args.width)):
        parser.error("give positive finite speed, height and width")
    if not isfinite(args.bottom) or args.bottom >= args.height:
        parser.error("give a finite bottom below the target top")
    if not 0 <= args.fraction <= 1:
        parser.error("give a fraction between 0 and 1")
    if args.output.suffix != ".json":
        parser.error("choose a .json file for the draft")
    prepare(args.helper)
    (ROOT/"build").mkdir(exist_ok=True)
    with TemporaryDirectory(dir=ROOT/"build") as folder:
        sources = drawings(args.source, args.chain, args.context)
        clips = list(read(Path(folder), sources, args.surface))
    target = dict(speed=args.speed, height=args.height, bottom=args.bottom,
                  width=args.width, fraction=args.fraction)
    rows = list(compare(clips, **target))
    args.output.parent.mkdir(parents=True, exist_ok=True)
    report = dict(source=args.source.name, surface=args.surface, target=target, moves=rows)
    if args.take:
        if not rows[0]["hand"] or not rows[0]["hand"]["node"]:
            parser.error("--take needs a table")
        report["takes"] = [compare_take(t, rows, rows[0]["hand"]["surface"]) for t in args.take]
        evidence(report["takes"], rows)
    args.output.write_text(json.dumps(report, indent=2)+"\n")
    for row in rows:
        draft, hand = row["draft"], row["hand"]
        danger = [b["at"] for b in draft["graph"]["blows"]]
        leave = draft["profile"]["exits"][0]["yield_at"]
        if "observed" in row:
            print(row["clip"], "observed", row["observed"])
        print(row["clip"], "hand", (hand["danger"], hand["leave"]) if hand else "—",
              "draft", danger, leave, "contacts", draft["contacts"], "peak", draft["peak"])


if __name__ == "__main__":
    try:
        main()
    except (ValueError, KeyError, OSError) as error:
        sys.exit(f"Check the drawing or selection. {error}")
