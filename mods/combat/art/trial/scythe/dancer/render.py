"""Render all samples at 80 fps and the weapon-free key drawings."""
import json
from pathlib import Path
import sys
import bpy

scene = bpy.context.scene
folder = Path(bpy.data.filepath).parent
for view in sys.argv[sys.argv.index('--')+1:]:
    if view=='Body':
        scene.camera = scene.objects['Over']
        scene.world.color = (1,1,1)
        scene.display.shading.show_shadows = False
        scene.display.shading.light = 'FLAT'
        for obj in scene.objects:
            if obj.type=='MESH':
                obj.color = (0,0,0,1)
                if ((not obj.parent and obj.name.startswith('Plate')) or
                        obj.parent in (scene.objects['Target'],scene.objects['hammer'])):
                    obj.hide_render = True
        frames = [int(4*t) for t in json.loads((folder/'ticks.json').read_text())]
    else:
        scene.camera = scene.objects[view]
        scene.render.filepath = str(folder/view/"####")
        bpy.ops.render.render(animation=True)
        continue
    for f in frames:
        scene.frame_set(f)
        scene.render.filepath = str(folder/view/f'{f:04}.png')
        bpy.ops.render.render(write_still=True)
