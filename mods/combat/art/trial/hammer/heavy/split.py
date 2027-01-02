"""Sample a cached hammer-2 performance and cut its loop or its release pickup."""
from hashlib import sha256
import json
from math import dist
from pathlib import Path
import sys

import bpy

sys.path.insert(0, str(Path(__file__).resolve().parents[3]))
import hammer_bake as bake
import hammer_rig as rig
from kit import Motion, contacts, hammer_lift
from kit.hammer_exchange import JOINTS, OPTIONAL, PROBES, branches, convert


def cut(scene, folder, name, reel, loop=False):
    first, last = round(4*reel["start"])+1, round(4*reel["end"])+1
    if loop:
        first = 1
    aliases, _ = hammer_lift.setup(scene)
    names = {n: aliases.get(n, n) for n in JOINTS+PROBES+list(OPTIONAL)}
    names.update(aliases, main_goal="goal.r", off_goal="goal.l")
    frames = list(range(first, last+1))
    rows = [bake.evaluate(scene, frame, names, True) for frame in frames]
    start = rows[0]["travel"][:3]
    for frame, row in zip(frames, rows):
        for hand in ("main", "off"):
            if dist(row[hand][:3], row[hand+"_goal"][:3]) > 1e-5:
                raise ValueError(f"{name} {hand} IK miss at {frame}")
        for point in row.values():
            for i, x in enumerate(start):
                point[i] -= x

    end = (last-first)/4
    plants = []
    # The hold keeps its preview walk as the art's own root, so its feet can be
    # named as plants. The pack takes the walk out again: the player drives it.
    if True:
        # The drawing's own stances, kept where the baked toe really holds still:
        # the compiler allows a pixel of height and three of drift.
        for side, on, off in reel["plants"]:
            toe = [r[side+"_toe"][:3] for r in rows]
            a, b = (max(0, min(len(rows)-1, round(4*t)+1-first)) for t in (on, off))
            best = (0, 0)
            for i in range(a, b):
                j = i
                # Rows are x, up, forward.
                while (j < b and abs(toe[j+1][1]-toe[i][1]) < .045
                       and dist(toe[j+1][::2], toe[i][::2]) < .08):
                    j += 1
                if j-i > best[1]-best[0]:
                    best = (i, j)
            # A sample in from either end: the compiler also looks between samples.
            if best[1]-best[0] >= 6:
                plants.append((side+"_toe", (best[0]+1)/4, (best[1]-1)/4, "pivot"))
        plants.sort(key=lambda p: p[1])
    motion = Motion(plants=tuple(plants) or (("right_toe", 0, end, "release"),))
    spans = contacts(motion, end, 0, end)
    events = {"main_half_turn": 0}
    if not loop:
        events.update({k: reel[k]-reel["start"] for k in ("wind", "face_b", "face_a") if k in reel})
        events["recover"] = events.get("face_a", events["face_b"])+4
    marks = dict(spans=spans, entries={"catch": 0}, cosmetic=events)
    take = convert(rows, 4, marks, shaft_grip=True)
    source = Path(bpy.data.filepath)
    info = rig.identity()
    info.update(scene=source.name, sha256=sha256(source.read_bytes()).hexdigest(),
                action=scene.objects["Controls"].animation_data.action.name,
                exporter="hammer_exchange direct 2", frames=frames, ticks=end, rate=4,
                nodes=[name], events=marks, inputs="offline cut, no player inputs")
    bake.write(folder/name/"world.json", rows)
    bake.write(folder/name/"branches.json", branches(rows, 4, marks, end))
    bake.write(folder/name/"bake.json", info)
    bake.write(folder/"clips"/(name+".gltf"), take)


if __name__ == "__main__":
    folder = Path(sys.argv[-1])
    scene = bpy.context.scene
    reel = json.loads(scene["reel"])
    if scene.render.fps != 80 or scene["slop_rig"] != "hammer-2":
        raise ValueError("Review the reel timing before cutting")
    if reel["level"]:
        cut(scene, folder, f"heavy_{reel['level']}_{reel['kind']}", reel)
    else:
        cut(scene, folder, "heavy_still", reel, True)
