"""Blender review. Transform the existing world bake as one rigid assembly."""
import json
import math
import sys
from pathlib import Path

import bpy
from mathutils import Vector, Quaternion

out=Path(sys.argv[-2]).resolve()
view=sys.argv[-1]
takes=json.loads((out/'takes.json').read_text())
s=bpy.context.scene
s.camera=s.objects[view]
s.render.image_settings.compression=40
if view=='Side':
    s.render.resolution_x=1080
    s.camera.animation_data_clear()
    s.camera.location=(-7,-1,2.15)
target=s.objects['Target']
target.animation_data_clear()
target.rotation_quaternion=Quaternion()
root=s.objects['root']
group=bpy.data.objects.new('Reach',None)
s.collection.objects.link(group)
group.rotation_mode='QUATERNION'
for obj in list(s.objects):
    if obj!=target and obj.type=='EMPTY' and obj.animation_data and obj.parent is None:
        obj.parent=group
assert root.parent==group
for i,take in enumerate(takes):
    target.location=(0,-take['distance'],0)
    for j in range(0,336,3):
        s.frame_set(take['source']+j)
        x,y,yaw,_,_=take['poses'][j]
        q=Quaternion((0,0,1),yaw)
        group.rotation_quaternion=q
        group.location=Vector((x,y,0))-q @ root.location
        s.render.filepath=str(out/view/f'{112*i+j//3:04d}.png')
        bpy.ops.render.render(write_still=True)
