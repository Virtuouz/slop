"""Measure target width clear of the fighter during and after contact."""
import json
from pathlib import Path

import bpy


scene = bpy.context.scene
folder = Path(bpy.data.filepath).parent
marks = json.loads((folder/'marks.json').read_text())
start = 8 if marks['pins'] else marks['swings'][0]['contact']
parts = {'arm','ankle','waist','leg','head','chest','hips','wrist'}
body = [obj for obj in scene.objects if obj.type=='MESH' and
        ((obj.parent and obj.parent.name.split('.')[0] in parts)
         or obj.name.startswith(('sleeve','trouser')))]


def span(objects,graph,inverse):
    # Focal length cancels in the ratio. Counting all player vertices even
    # when they are lower than the target makes this a conservative bound.
    xs = []
    for obj in objects:
        mesh = obj.evaluated_get(graph)
        transform = inverse @ mesh.matrix_world
        for vertex in mesh.data.vertices:
            p = transform @ vertex.co
            xs.append(-p.x/p.z)
    return min(xs),max(xs)


samples = []
for frame in range(round(start*4),scene.frame_end+1):
    scene.frame_set(frame)
    inverse = scene.objects['Over'].matrix_world.inverted()
    graph = bpy.context.evaluated_depsgraph_get()
    a,b = span(scene.objects['Target'].children,graph,inverse)
    c,d = span(body,graph,inverse)
    free = 1-max(0,min(b,d)-max(a,c))/(b-a)
    samples.append((free,frame/4))

minimum,tick = min(samples)
print(f'{folder.name} minimum clear width {minimum:.2%} at tick {tick:g}')
if minimum < .5:
    raise ValueError('Fighter masks more than half the target')
