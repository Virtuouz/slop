"""Render the baked take. Optional pose pass uses black body silhouettes."""
import sys
from pathlib import Path
import bpy

scene = bpy.context.scene
root = Path(bpy.data.filepath).parent
mode,view,*frames = sys.argv[sys.argv.index('--')+1:]
scene.camera = scene.objects[view]
folder = root/mode/view
folder.mkdir(exist_ok=True,parents=True)
if mode=='Body':
    for o in scene.objects:
        if o.type in ('CURVE','MESH'):
            if (o.type=='CURVE' or o.parent and o.parent.name in ('Dart','Shelf','Enemy')
                    or not o.parent and o.name.startswith('Plate')):
                o.hide_render = True
            else:
                o.color = (0,0,0,1)
    scene.display.shading.show_shadows = False
    scene.display.shading.light = 'FLAT'
    scene.world.color = (.77,)*3
scene.render.filepath = str(folder/'####')
if frames and frames[0]=='span':
    scene.frame_start,scene.frame_end = map(int,frames[1:])
    frames = []
if frames:
    for f in map(int,frames):
        scene.frame_set(f)
        scene.render.filepath = str(folder/f'{f:04}.png')
        bpy.ops.render.render(write_still=True)
else:
    bpy.ops.render.render(animation=True)
