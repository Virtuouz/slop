"""Blender background command for the great hammer exchange trial. See hammer-bake.md."""
import argparse
from dataclasses import replace
from hashlib import sha256
import json
from math import dist, floor, tau
import os
from pathlib import Path
import runpy
import subprocess
import sys

import bpy
from mathutils import Matrix

ART = Path(__file__).resolve().parent
sys.path.insert(0, str(ART))
os.environ.update(SLOP_HAMMER_CARRY="A", SLOP_HAMMER_GRIP="0")

from bake import write
from kit import ROOT, draw, hammer_lift
from kit.export import bundle, fragments, java
from kit.hammer import HAMMER
from kit.hammer_check import check
from kit.hammer_exchange import JOINTS, OPTIONAL, PROBES, branches, convert, fixture, timeline


def build(folder):
    move = runpy.run_path(str(ART/"trial/hammer/drop.py"))["move"]
    source = draw(replace(move, derive_eye=True), move.versions["forward"])
    path = folder/"drop.gltf"
    write(path, fixture(source))
    art = source["extras"]["slop_support"]
    blow, = move.spans
    spec = dict(supports=[[s["point"], s["from"]*4, s["to"]*4, s["mode"]] for s in art["spans"]],
                markers={k: v*4 for k, v in art["cosmetic"].items()},
                entries={"catch": 0}, danger=[4*blow.start, 4*blow.end, 4*blow.mark],
                patches={"drum": ["rim", 44, 48]})
    spec["yield"] = 4*move.leave
    spec["markers"].update(launch=20, landing=44)
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = 80
    scene.frame_start = 0
    scene.frame_end = len(art["root"])-1
    bpy.ops.import_scene.gltf(filepath=str(path))
    scene["slop_frames"] = json.dumps(spec)
    scene["slop_rig"] = "drop-probes-1"
    bpy.ops.wm.save_as_mainfile(filepath=str(folder/"drop.blend"))


def edit(kind):
    if kind == "roll":
        # Test a full turn around the shaft that is invisible to a two-point probe.
        hammer = bpy.data.objects["hammer"]
        hammer.name = "shaft"
        child = bpy.data.objects.new("hammer", None)
        bpy.context.scene.collection.objects.link(child)
        child.parent = hammer
        control = bpy.data.objects.new("roll_control", None)
        bpy.context.scene.collection.objects.link(control)
        constraint = child.constraints.new("COPY_ROTATION")
        constraint.target = control
        constraint.owner_space = "LOCAL"
        constraint.target_space = "WORLD"
        for frame, turn in ((0, 0), (16, 0), (36, -tau), (78, -tau)):
            control.rotation_euler.y = turn
            control.keyframe_insert("rotation_euler", frame=frame)
    elif kind == "step":
        for curve in bpy.data.objects["travel"].animation_data.action.fcurves:
            if curve.data_path == "location" and curve.array_index == 1:
                for point in curve.keyframe_points:
                    point.co.y *= 1.25
                curve.update()


def evaluate(scene, frame, names, lift):
    scene.frame_set(floor(frame), subframe=frame-floor(frame))
    deps = bpy.context.evaluated_depsgraph_get()
    axes = Matrix(((1, 0, 0), (0, 0, 1), (0, -1, 0)))
    row = {}
    for name, target in names.items():
        obj = scene.objects[target].evaluated_get(deps)
        matrix = axes @ obj.matrix_world.to_3x3()
        # The lift rig models the prop directly in path coordinates.
        if not lift or name != "hammer":
            matrix = matrix @ axes.transposed()
        if (not matrix.is_orthogonal or abs(matrix.determinant()-1) > 1e-5
                or any(abs(v-1) > 1e-5 for v in matrix.to_scale())):
            raise ValueError(f"{name} scaled or sheared at frame {frame}")
        q = matrix.to_quaternion()
        row[name] = [*(axes @ obj.matrix_world.translation), q.x, q.y, q.z, q.w]
    return row


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=Path)
    source_args = parser.add_mutually_exclusive_group()
    source_args.add_argument("--demo", choices=["control", "roll", "slow", "step"])
    parser.add_argument("--rate", type=int, default=4, help="samples/tick, multiple of four")
    source_args.add_argument("--ticks", type=float)
    source_args.add_argument("--lift", choices=("direct", "fit"))
    parser.add_argument("--preview", action="store_true")
    args = parser.parse_args(sys.argv[sys.argv.index("--")+1:])
    folder = args.folder.resolve()
    folder.mkdir(parents=True)
    if args.demo:
        build(folder)
        edit(args.demo)
        if args.demo in ("roll", "step"):
            bpy.ops.wm.save_as_mainfile(filepath=str(folder/(args.demo+".blend")))
    scene = bpy.context.scene
    rig2 = scene.get("slop_rig") == "hammer-2"
    if rig2 and args.lift != "direct":
        parser.error("use --lift direct for the cached hammer-2 rig")
    if args.lift:
        aliases, spec = hammer_lift.setup(scene)
    else:
        aliases = json.loads(scene.get("slop_names", "{}"))
        spec = json.loads(scene["slop_frames"])
    start, stop = scene.frame_start, scene.frame_end
    if stop <= start:
        parser.error("empty scene range")
    fps = scene.render.fps/scene.render.fps_base
    end = args.ticks if args.ticks is not None else (stop-start)*20/fps
    if args.demo == "slow":
        end *= 2
    if not 0 < end <= 400 or end*4 % 1 or args.rate < 4 or args.rate % 4:
        parser.error("use quarter-tick duration through 400 ticks and a multiple of four samples/tick")
    if end*args.rate < stop-start:
        parser.error("increase --rate to sample at least once per source frame")
    move, motion, marks = timeline(spec, end, lambda f: (f-start)*end/(stop-start))
    frames = [start+(stop-start)*i/(end*args.rate) for i in range(round(end*args.rate)+1)]
    optional = [n for n in OPTIONAL if n in scene.objects or n in aliases]
    names = {n: aliases.get(n, n) for n in JOINTS+PROBES+optional}
    if args.lift:
        names.update(aliases)
    if rig2:
        names.update(main_goal="goal.r", off_goal="goal.l")
    missing = set(names.values()).difference(scene.objects.keys())
    if missing:
        parser.error(f"missing evaluated targets {sorted(missing)}")
    actions = {obj.name: obj.animation_data.action.name for obj in scene.objects
               if obj.animation_data and obj.animation_data.action}
    source = Path(bpy.data.filepath)

    def git(*args):
        return subprocess.check_output(["git", *args], cwd=ROOT, text=True).strip()

    manifest = dict(scene=source.name, sha256=sha256(source.read_bytes()).hexdigest(),
                    actions=actions, rig=scene.get("slop_rig", "hammer-1"),
                    lift=args.lift, exporter=2, blender=bpy.app.version_string,
                    item=HAMMER.item, player="sketch:player", model="great_hammer C",
                    calibration=HAMMER.calibration, hand="right",
                    carry="A configured, starts in front" if args.lift else "A", grip=0,
                    inputs="offline single visit from zero, no taps", packs=["sketch"],
                    nodes=["cut"], revision=git("rev-parse", "HEAD"), changes=git("status", "--short"),
                    demo=args.demo, fps=fps, ticks=end, rate=args.rate, frames=frames, events=spec,
                    targets=names, preview=args.preview,
                    losses=["joint translations except hips", "grip probe turns", "curve handles",
                            "helpers, drivers and constraints", "separate eye drawing",
                            "patch geometry and branch velocities stay in sidecars",
                            "launch and landing are markers only"])
    write(folder/"bake.json", manifest)
    rows = [evaluate(scene, f, names, args.lift) for f in frames]
    write(folder/"world.json", rows)
    if rig2:
        for row, frame in zip(rows, frames):
            for hand in ("main", "off"):
                if dist(row[hand][:3], row[hand+"_goal"][:3]) > 1e-5:
                    raise ValueError(f"{hand} IK miss at frame {frame}")
    write(folder/"branches.json", branches(rows, args.rate, marks, move.leave))
    if args.lift == "fit":
        rows = [hammer_lift.fit(row, i/args.rate) for i, row in enumerate(rows)]
    take = convert(rows, args.rate, marks, shaft_grip=rig2)
    write(folder/"source/sketch/cut.gltf", take)
    art = take["extras"]["slop_support"]
    route = tuple((*row[:4], "pass") for row in art["root"])
    graph, profile = fragments(move, art, replace(motion, route=route))
    try:
        bundle(folder, graph, profile)
    except ValueError:
        check(folder, compiled=False)
        raise
    java("HammerSamples", folder, str(args.rate))
    check(folder)
    java("Preview", folder, "false", "", str(HAMMER.length))
    if args.preview:
        os.environ["SKETCH_REVIEW"] = "1.8"
        java("Preview", folder, "false", "--chain", str(HAMMER.length), "cut", "0", str(end))
        subprocess.run([os.getenv("FFMPEG", "ffmpeg"), "-loglevel", "error", "-i", folder/"chain.mp4",
                        "-vf", "pad=1280:720", "-threads", "2", folder/"preview.mp4"], check=True)
        (folder/"chain.mp4").unlink()


if __name__ == "__main__":
    main()
