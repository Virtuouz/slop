"""Run in Blender on a directory of cached 80 Hz hammer-2 scenes. Keep the Actions intact."""
from hashlib import sha256
import json
from math import dist
from pathlib import Path
import sys

import bpy

sys.path.insert(0, str(Path(__file__).resolve().parent))
from hammer_light import drawing
from bake import write
from hammer_bake import evaluate
from kit import hammer_lift
from kit.export import bundle, fragments, java
from kit.hammer_check import check
from kit.hammer_exchange import JOINTS, OPTIONAL, PROBES, branches, convert
from hammer_rig import identity

# Each scene is one clip from frame zero and carries its own marks in "slop_cut":
# frames, events and, for a planted drum, the frames its far rim stays down.
NODES = {
    "single": ["s1_still", "s1_forward"],
    "stop": ["s2_still"],
    "stopf": ["s2_forward"],
    "travel": ["s3_forward"],
    "plant": ["s3_still"],
    "miss": ["s3_miss"],
}


def split(base, dest, name):
    source = base/name/"master.blend"
    bpy.ops.wm.open_mainfile(filepath=str(source))
    scene = bpy.context.scene
    cut = json.loads(scene["slop_cut"])
    (start, end), events, nodes = cut["frames"], cut["events"], NODES[name]
    if (scene["slop_rig"] != "hammer-2" or start or scene.frame_end != end
            or scene.render.fps/scene.render.fps_base != 80):
        raise ValueError(f"Review {name} timings")
    action = scene.objects["Controls"].animation_data.action.name
    if cut.get("pin"):
        events["patches"] = {"drum": [cut.get("pin_point", "b_tip"), *cut["pin"]]}
    spec = dict(frames=[start, end], events=events, nodes=nodes, action=action,
                scene_sha256=sha256(source.read_bytes()).hexdigest())
    move, motion, marks = drawing(spec)
    scene["slop_frames"] = json.dumps(events)
    aliases, _ = hammer_lift.setup(scene)
    names = {k: aliases.get(k, k) for k in [*JOINTS, *OPTIONAL, *PROBES]}
    names.update(aliases, main_goal="goal.r", off_goal="goal.l")
    frames = list(range(start, end+1))
    rows = []
    for frame in frames:
        row = evaluate(scene, frame, names, True)
        if not rows:
            origin = row["travel"][:3]
        for values in row.values():
            for i, offset in enumerate(origin):
                values[i] -= offset
        for hand in ("main", "off"):
            if dist(row[hand][:3], row[hand+"_goal"][:3]) > 1e-5:
                raise ValueError(f"{name} {hand} missed grip at {frame}")
        rows.append(row)
    folder = dest/name
    manifest = identity() | spec | dict(scene=source.name, frames=frames, rate=4, fps=80,
                                       split_sha256=sha256(Path(__file__).read_bytes()).hexdigest(),
                                       ticks=(end-start)/4, demo=False, lift="direct",
                                       exporter="hammer exchange 2 / light 1", packs=["sketch"],
                                       inputs="one clip per scene", targets=names)
    write(folder/"bake.json", manifest)
    write(folder/"world.json", rows)
    write(folder/"branches.json", branches(rows, 4, marks, move.leave))
    clip = convert(rows, 4, marks, shaft_grip=True)
    write(folder/"source/sketch/cut.gltf", clip)
    bundle(folder, *fragments(move, clip["extras"]["slop_support"], motion))
    java("HammerSamples", folder, "4")
    check(folder)
    write(dest/(name+".gltf"), clip)
    return spec


if __name__ == "__main__":
    base, dest = map(Path, sys.argv[sys.argv.index("--")+1:])
    dest.mkdir(parents=True)
    write(dest/"cuts.json", {name: split(base.resolve(), dest.resolve(), name) for name in NODES})
