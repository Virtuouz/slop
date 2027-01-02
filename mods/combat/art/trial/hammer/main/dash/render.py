"""Render a view of the baked Blender reel, every third frame."""
from pathlib import Path
import sys
import bpy

view = sys.argv[-1]
scene = bpy.context.scene
folder = Path(bpy.data.filepath).parent/'frames'/view
folder.mkdir(parents=True, exist_ok=True)
scene.camera = scene.objects[view if view != 'Body' else 'Over']
scene.frame_step = 3
if '--polish' in sys.argv:
    scene.render.image_settings.compression = 45
if view == 'Side':
    scene.render.resolution_x = 1080
if view == 'Front':
    from mathutils import Vector
    cam = scene.camera
    cam.location = (0, -7, 1.5)
    cam.rotation_quaternion = Vector((0, 7, -.5)).to_track_quat('-Z', 'Y')
    cam.data.type = 'ORTHO'
    cam.data.ortho_scale = 4
    scene.frame_step = 6
    for part in scene.objects['Target'].children:
        part.hide_render = True
if view == 'Top':
    bpy.data.collections['Ground paths'].hide_render = False
if view == 'Body':
    scene.display.shading.light = 'FLAT'
    scene.display.shading.color_type = 'SINGLE'
    scene.display.shading.single_color = (0, 0, 0)
    scene.render.film_transparent = True
    scene.render.image_settings.color_mode = 'RGBA'
    for obj in scene.objects:
        if obj.type == 'MESH' and ((not obj.parent and not obj.modifiers) or (obj.parent and obj.parent.name in ('hammer', 'Target'))):
            obj.hide_render = True
    if '--polish' in sys.argv:
        for i, f in enumerate((30, 111, 219)):
            for j in range(5):
                scene.frame_set(336*j+f)
                scene.render.filepath = str(folder/f'{5*i+j:04d}.png')
                bpy.ops.render.render(write_still=True)
    else:
        for start in range(0, scene.frame_end, 336):
            for i, t in enumerate((0, 3, 5, 8, 12, 16, 18, 21, 24, 28, 33, 35, 38, 41, 43, 50)):
                scene.frame_set(start+6*t)
                scene.render.filepath = str(folder/f'{start//336*16+i:04d}.png')
                bpy.ops.render.render(write_still=True)
else:
    scene.render.filepath = str(folder/'####')
    bpy.ops.render.render(animation=True)
