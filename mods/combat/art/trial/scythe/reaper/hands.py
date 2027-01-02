"""Blender grip inspections looking across both forearms."""
from pathlib import Path
import bpy
from mathutils import Matrix, Vector

folder = Path(bpy.data.filepath).parent
name = folder.name
scene = bpy.context.scene
o = scene.objects
cam = scene.camera = o['Side']
cam.animation_data_clear()
cam.rotation_mode = 'QUATERNION'
cam.data.sensor_fit = 'HORIZONTAL'
cam.data.type = 'ORTHO'
cam.data.ortho_scale = 1.44
scene.render.resolution_x, scene.render.resolution_y = 640,440
scene.display.shading.show_shadows = False
for obj in o:
    if obj.type == 'MESH' and (obj.parent == o['Target'] or
            (obj.name.startswith('Plate') and not obj.parent)):
        obj.hide_render = True
ticks = {'forward':[0,8,12.75,19,23.75], 'back':[3.5,9.25,10.5,14,18],
         'crouch':[8,11.5,17,22,28], 'jump':[8,11.25,12.75,13.75,16],
         'sprint':[3,9,12.5,16.75,23]}
(folder/"Hands").mkdir(exist_ok=True)
(folder/"Hands"/"ticks.txt").write_text(" ".join(map(str,ticks[name])))
for i,t in enumerate(ticks[name]):
    scene.frame_set(round(4*t))
    mid = (o['wrist.l'].location+o['wrist.r'].location)/2
    x = (o['wrist.r'].location-mid).normalized()
    y = (mid-(o['arm.l'].location+o['arm.r'].location)/2).normalized()
    z = x.cross(y).normalized()
    y = z.cross(x)
    z = (z+.38*y).normalized()
    y = z.cross(x)
    cam.location = mid-.13*y+3*z
    cam.rotation_quaternion = Matrix((x,y,z)).transposed().to_quaternion()
    scene.render.filepath = str(folder/'Hands'/f'{i:04}.png')
    bpy.ops.render.render(write_still=True)
