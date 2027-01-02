"""Measure evaluated Blender poses in pixels. Optional 60 fps Workbench renders."""
from pathlib import Path
from math import tan
import json
import sys
import bpy

s = bpy.context.scene
out = Path(bpy.data.filepath).parent
rate = s.get('eye_rate', 1)
takes = {name: length/rate for name,length in
         [('Flow',336), ('Round three',336), ('Main',336), ('Single',248)]}


if 'Long' in bpy.data.collections:
    takes['Long'] = 336/rate
shift = s.get('second_shift', 0)
takes['Single'] += 4*shift/rate


def show(name):
    for k in takes:
        c = bpy.data.collections[k]
        c.hide_viewport = c.hide_render = name != k


def screen(p):
    f = s.render.resolution_y*.5 / tan(s.camera.data.angle_y*.5)
    x,y,z = s.camera.matrix_world.inverted() @ p
    return s.render.resolution_x*.5-f*x/z, s.render.resolution_y*.5+f*y/z


def sample(name, n):
    s.frame_set(n)
    head = bpy.data.objects[name+' cage']
    x,y = screen(head.matrix_world.translation)
    xs,ys = zip(*(screen(head.matrix_world @ v.co) for v in head.data.vertices))
    return [round(v,4) for v in (x,y,min(xs),min(ys),max(xs),max(ys))]


def joints(name, frame):
    s.frame_set(frame)
    result = []
    for part in ('drum', 'R', 'L'):
        m = s.camera.matrix_world.inverted() @ bpy.data.objects[name+' '+part].matrix_world
        result.append([*m.translation, *m.to_quaternion()])
    for side in ('R','L'):
        fist = bpy.data.objects.get(name+' '+side+' fist')
        if fist:
            m = s.camera.matrix_world.inverted() @ fist.matrix_world
            result.append([*m.translation,*m.to_quaternion()])
    return result


for name,last in takes.items():
    show(name)
    marks = {'Flow': [12,36.5], 'Single': [12,32]}.get(name, [12,32,62])
    if name=='Long':
        marks[1] = 36.5
    if name in ('Main','Single'):
        marks[1] += shift
    data = dict(hz=80, width=s.render.resolution_x, height=s.render.resolution_y,
                hits=[t/rate for t in marks],
                joints=[joints(name,i) for i in range(round(last)+1)],
                samples=[sample(name,i) for i in range(round(last)+1)])
    (out/(name.lower().replace(' ','-')+'.json')).write_text(json.dumps(data)+'\n')

for task in sys.argv[sys.argv.index('--')+1:]:
    name = task.split('-')[0].title()
    show(name)
    r = s.render
    r.frame_map_old = 1 if task.endswith('quarter') else 4
    r.frame_map_new = 3
    r.fps = 60
    s.frame_end = round(takes[name]*3/r.frame_map_old)-1
    r.image_settings.file_format = 'PNG'
    r.image_settings.compression = 5
    r.filepath = str(out.parent/'frames'/task) + '/'
    bpy.ops.render.render(animation=True)
