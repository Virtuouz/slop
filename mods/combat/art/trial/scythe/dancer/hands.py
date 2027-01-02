"""Blender inspection view across both grips, with the blade end to the right."""
from pathlib import Path
import bpy
from mathutils import Vector, Matrix

folder = Path(bpy.data.filepath).parent
scene = bpy.context.scene
objects = scene.objects
camera = scene.camera
camera.animation_data_clear()
camera.data.type = 'ORTHO'
camera.data.ortho_scale = 1.26
scene.render.resolution_x,scene.render.resolution_y = 720,450
scene.display.shading.show_shadows = False
for obj in objects:
    if obj.type=='MESH':
        obj.hide_render = not (obj.name.startswith('sleeve') or
            obj.parent and obj.parent.name.startswith(('hammer','wrist','arm','chest')))
for tick in ([3.5,6,9.5,13.25,14.25,15.25,17,21] if folder.name.startswith('sprint') else
             [3,7.5,9.25,12.5,16.25,19.5,19.75,23]):
    scene.frame_set(round(tick*4))
    left,right = [objects['wrist.'+k].location for k in 'lr']
    mid = (left+right)/2
    x = (right-left).normalized()
    up = (objects['elbow.l'].location+objects['elbow.r'].location)/2-mid
    z = x.cross(up).normalized()
    camera.matrix_world = Matrix.Translation(mid+z*3) @ Matrix((x,z.cross(x),z)).transposed().to_4x4()
    scene.render.filepath = str(folder/'Hands'/f'{round(tick*4):04}.png')
    bpy.ops.render.render(write_still=True)
