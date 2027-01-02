"""Run in Blender on play.blend. Retain all four poses per drawing tick."""
from itertools import groupby
from pathlib import Path
import sys

import bpy

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parents[2])]
from bake import write
from trial.hammer.special.take import drawing, END
from hammer_bake import evaluate
from kit.hammer_exchange import JOINTS, OPTIONAL, PROBES, convert
from kit.hammer_lift import setup

scene = bpy.context.scene
assert scene.frame_end == END*4 and scene['slop_rig'] == 'hammer-2'
scene['slop_frames'] = '{}'
aliases, _ = setup(scene)
names = {k: aliases.get(k, k) for k in [*JOINTS, *OPTIONAL, *PROBES]}
rows = [evaluate(scene, f, names, True) for f in range(scene.frame_end+1)]
origin = rows[0]['travel'][:3]
plants = []
for foot in ('right_toe', 'left_toe'):
    for down, frames in groupby(range(len(rows)), lambda i: rows[i][foot][1] < 1e-5):
        span = list(frames)
        if down and len(span) > 1:
            plants.append((foot, span[0]/4, span[-1]/4, 'pivot'))
for row in rows:
    for track in row.values():
        track[:3] = [a-b for a, b in zip(track, origin)]
_, _, marks = drawing(plants)
write(HERE/'special.gltf', convert(rows, 4, marks, shaft_grip=True))
