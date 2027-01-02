"""Workbench frames from the baked stand."""
import bpy
import sys
import json
from pathlib import Path

out = Path(bpy.data.filepath).parent
scene = bpy.context.scene
view, *names = sys.argv[sys.argv.index('--')+1:]
scene.camera = scene.objects['Over' if view in ('Body', 'Poses') else view]
if view == 'Body':
    scene.display.shading.light = 'FLAT'
    scene.display.shading.color_type = 'SINGLE'
    scene.display.shading.single_color = (0, 0, 0)
    scene.world.color = (1, 1, 1)
    for obj in scene.objects:
        if obj.type == 'MESH' and ((not obj.parent and not obj.modifiers) or
                                   (obj.parent and obj.parent.name in ('hammer', 'Target', 'Furrow'))):
            obj.hide_render = True
if view == 'Side':
    scene.render.resolution_x = 1000
for name, start in json.loads((out/'starts.json').read_text()).items():
    if (names and name not in names) or (name == 'chain' and view != 'Over'):
        continue
    if view == 'Side':
        scene.camera.location.y = {'A': 0, 'B': -2.8, 'back': 0, 'sprintjump': -1.7}.get(name, -.83)
        scene.camera.data.ortho_scale = 12 if name == 'B' else 8.4
        if "rough-back" in scene.timeline_markers:
            scene.camera.location.y = {"back":-2.8, "sprintjump":-3.8}.get(name,-.83)
            scene.camera.data.ortho_scale = {"back":12, "sprintjump":12.6}.get(name,8.4)
    folder = out/'frames'/name/view
    folder.mkdir(exist_ok=True, parents=True)
    marks = json.loads((out/name/'marks.json').read_text())
    if view in ('Body', 'Poses'):
        for i, t in enumerate(marks['poses']):
            scene.frame_set(start+round(12*t))
            scene.render.filepath = str(folder/f'{i:03d}.png')
            bpy.ops.render.render(write_still=True)
    else:
        scene.frame_start = start
        scene.frame_end = start+int(12*marks['poses'][-1])-4
        scene.frame_step = 4
        scene.render.filepath = str(folder/'####')
        bpy.ops.render.render(animation=True)
