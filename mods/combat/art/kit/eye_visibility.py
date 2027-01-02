"""Measure cropped area of the trial cage and test both sleeve roots at 240 Hz."""
import csv
import math
from pathlib import Path

import bpy
import numpy as np

scene = bpy.context.scene
width = scene.render.resolution_x
height = scene.render.resolution_y
lens = scene.camera.data
focal = height / (2 * math.tan(lens.angle_y / 2))


def paint_box(mask, corners):
    """Each stage box has eight corners indexed by three axis bits.
    The projected box is convex, so fill between its outer edges on each row.
    """
    spans = {}
    for j in range(8):
        for axis in (1, 2, 4):
            if j & axis:
                continue
            (x, y), (u, v) = sorted((corners[j], corners[j+axis]), key=lambda p: p[1])
            for row in range(round(y), round(v)):
                edge = x + (row+.5-y)*(u-x)/(v-y)
                spans.setdefault(row, []).append(round(edge))
    for row, edges in spans.items():
        mask[row, min(edges):max(edges)] = True


def visibility(name):
    head = bpy.data.objects[name+' cage']
    xyz = [head.matrix_world @ v.co for v in head.data.vertices]
    points = [(width/2-focal*x/z, height/2+focal*y/z) for x,y,z in xyz]
    x, y = zip(*points)
    if min(x)>=0 and max(x)<=width and min(y)>=0 and max(y)<=height:
        return 1.
    x0, y0 = math.floor(min(x)), math.floor(min(y))
    mask = np.zeros((math.ceil(max(y))-y0, math.ceil(max(x))-x0), bool)
    for i in range(0, len(points), 8):
        paint_box(mask, [(u-x0,v-y0) for u,v in points[i:i+8]])
    clipped = mask[max(0,-y0):max(0,height-y0), max(0,-x0):max(0,width-x0)]
    return clipped.sum()/mask.sum()


def check_sleeves(name):
    # All four vertices must be outside a common frustum plane.
    for side in 'RL':
        arm = bpy.data.objects[name+' '+side+' skin']
        corners = [arm.matrix_world @ v.co for v in arm.data.vertices[:4]]
        if all(p.z > -lens.clip_start for p in corners):
            continue
        if not any(all(sign*p[axis]*focal + size*p.z/2 > 0 for p in corners)
                   for axis,size in enumerate((width,height)) for sign in (-1,1)):
            raise ValueError((name, side, scene.frame_current_final))


with open(Path(bpy.data.filepath).parent/'visibility.csv', 'w', newline='') as stream:
    writer = csv.writer(stream)
    writer.writerow(['take','tick','fraction in frame'])
    for name in ('Main','Single','Long'):
        if name not in bpy.data.collections:
            continue
        bpy.data.collections[name].hide_viewport = False
        action = bpy.data.objects[name+' drum'].animation_data.action
        for i in range(round(action.frame_range[1]*3)+1):
            scene.frame_set(i//3, subframe=i%3/3)
            check_sleeves(name)
            fraction = visibility(name)
            writer.writerow([name,i/12,fraction])
            if fraction < .5:
                raise ValueError((name, i/12, fraction))
