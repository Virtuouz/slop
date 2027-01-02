"""Re-stage the rough on the exact camera and dummy tracks of a comparison take."""
from math import radians
from pathlib import Path
import sys

import bpy
from mathutils import Quaternion

source, stage, output, name = sys.argv[sys.argv.index('--')+1:]
undo = Quaternion((0, 0, 1), radians({'back':48, 'sprint':37, 'crouch':22}.get(name,43)))


def load(root):
    bpy.ops.wm.open_mainfile(filepath=str((Path(root)/name/(name+'.blend')).resolve()))
    return bpy.context.scene


scene = load(source)
actor = [o.name for o in scene.objects if o.animation_data and o.animation_data.action
         and o.type == 'EMPTY' and o.name != 'Target']
assert 'hammer' in actor and 'hips' in actor
frames = []
for f in range(scene.frame_end):
    scene.frame_set(f)
    frames.append([(undo @ scene.objects[k].location, undo @ scene.objects[k].rotation_quaternion)
                   for k in actor])

scene = load(stage)
assert len(frames) == scene.frame_end
for k in actor:
    scene.objects[k].animation_data_clear()
for i, frame in enumerate(frames):
    scene.frame_set(i)
    for k, (p, q) in zip(actor, frame):
        scene.objects[k].location = p
        scene.objects[k].rotation_quaternion = q
    scene.render.filepath = str((Path(output)/name/f'{i:04}.png').resolve())
    bpy.ops.render.render(write_still=True)
