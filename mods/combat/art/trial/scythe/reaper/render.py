"""Workbench films at four samples per tick. Draw the pose numbers in camera space."""
import json
from pathlib import Path
import sys

import bpy

folder = Path(bpy.data.filepath).parent
scene = bpy.context.scene
font = bpy.data.curves.new('Tick', 'FONT')
label = bpy.data.objects.new('Tick', font)
scene.collection.objects.link(label)
label.parent = scene.objects['Over']
font.size = .145
label.color = (.015, .025, .04, 1)

for view in sys.argv[sys.argv.index('--')+1:]:
    scene.camera = scene.objects['Side' if view == 'Side' else 'Over']
    label.hide_render = view not in ('poses', 'Body')
    label.location = (-2.10,.37,-2) if view == "Body" else (-2.29,1.12,-2)
    frames = range(scene.frame_end)
    if view in ('poses', 'Body'):
        frames = [4*t for t in json.loads((folder/'ticks.json').read_text())]
    if view == "Body":
        scene.world.color = (1, 1, 1)
        scene.display.shading.show_shadows = False
        scene.display.shading.light = 'FLAT'
        for obj in scene.objects:
            if obj.type == 'MESH':
                obj.color = (0, 0, 0, 1)
                if (not obj.parent and obj.name.startswith('Plate')) or obj.parent in (scene.objects['Target'], scene.objects['hammer']):
                    obj.hide_render = True
    for i, f in enumerate(frames):
        font.body = str(f//4)
        scene.frame_set(f)
        scene.render.filepath = str(folder/view/f'{i:04}.png')
        bpy.ops.render.render(write_still=True)
