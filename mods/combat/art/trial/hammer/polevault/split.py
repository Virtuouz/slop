"""Run in Blender on the cached 80 Hz hammer-2 scene of the vault. Keeps the Action intact.

blender -b --factory-startup --python-exit-code 1 -P split.py -- SCENE_FOLDER DEST
The scene shows the whole throw. The game throws the player itself, so the clip is the
drawing with the throw taken out: after the launch every point is counted from the flying root."""
from hashlib import sha256
import json
from math import dist
from pathlib import Path
import sys

import bpy

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parents[2]))
from vault import drawing
from bake import write
from hammer_bake import evaluate
from kit import hammer_lift
from kit.export import bundle, fragments, java
from kit.hammer_check import check, compare
from kit.hammer_exchange import JOINTS, OPTIONAL, PROBES, branches, convert
from hammer_rig import identity


def split(base, dest):
    source = base/"master.blend"
    bpy.ops.wm.open_mainfile(filepath=str(source))
    scene = bpy.context.scene
    cut = json.loads(scene["slop_cut"])
    (start, end), events, throw = cut["frames"], cut["events"], cut["throw"]
    if (scene["slop_rig"] != "hammer-2" or start or scene.frame_end != end
            or scene.render.fps/scene.render.fps_base != 80):
        raise ValueError("Review the vault's timings")
    action = scene.objects["Controls"].animation_data.action.name
    spec = dict(frames=[start, end], events=events, throw=throw, action=action,
                scene_sha256=sha256(source.read_bytes()).hexdigest())
    move, motion, marks = drawing(spec)
    scene["slop_frames"] = json.dumps(events)
    aliases, _ = hammer_lift.setup(scene)
    names = {k: aliases.get(k, k) for k in [*JOINTS, *OPTIONAL, *PROBES]}
    names.update(aliases, main_goal="goal.r", off_goal="goal.l")
    frames = list(range(start, end+1))
    launch, (_, up, ahead), gravity, landing = throw["launch"][0], throw["launch"][1:], throw["gravity"], throw["landing"]
    rows, fixed = [], None
    for frame in frames:
        row = evaluate(scene, frame, names, True)
        if not rows:
            origin = row["travel"][:3]
        a = max(0, min(frame/4, landing)-launch)
        flown = (0, max(0, up*a-.5*gravity*a*a), ahead*a)
        for values in row.values():
            for i in range(3):
                values[i] -= origin[i]+flown[i]
        for hand in ("main", "off"):
            if dist(row[hand][:3], row[hand+"_goal"][:3]) > 1e-5:
                raise ValueError(f"{hand} missed grip at {frame}")
        if frame/4 >= launch:
            fixed = fixed or row["travel"][:3]
            if dist(row["travel"][:3], fixed) > 1e-4:
                raise ValueError(f"the scene's root is not the throw at {frame}")
        rows.append(row)
    dest.mkdir(parents=True)
    folder = dest/"check"
    manifest = identity() | spec | dict(scene=source.name, frames=frames, rate=4, fps=80,
                                       split_sha256=sha256(Path(__file__).read_bytes()).hexdigest(),
                                       ticks=(end-start)/4, demo=False, lift="direct",
                                       exporter="hammer exchange 2 / vault 1", packs=["sketch"],
                                       inputs="one clip", targets=names)
    write(folder/"bake.json", manifest)
    write(folder/"world.json", rows)
    write(folder/"branches.json", branches(rows, 4, marks, move.leave))
    clip = convert(rows, 4, marks, shaft_grip=True)
    write(folder/"source/sketch/cut.gltf", clip)
    bundle(folder, *fragments(move, clip["extras"]["slop_support"], motion))
    java("HammerSamples", folder, "4")
    # The kit's full check wants a step for every root row. A thrown node keeps only the run-up.
    reports = check(folder, compiled=False)
    reports["packed"] = compare(rows, json.loads((folder/"packed.json").read_text()), frames,
                                clip["extras"]["slop_support"]["spans"], 4)
    for layer, report in reports.items():
        print(layer, "blocks", report["worst_position"], "degrees", report["worst_turn"])
        if report["worst_position"]["error"] > .02 or report["worst_turn"]["error"] > 1:
            raise ValueError(f"the {layer} clip left the drawing")
    write(folder/"deviation.json", reports)
    write(dest/"vault.gltf", clip)
    write(dest/"cut.json", spec)


if __name__ == "__main__":
    base, dest = map(Path, sys.argv[sys.argv.index("--")+1:])
    split(base.resolve(), dest.resolve())
