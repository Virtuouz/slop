"""Inspect the baked block fists and arm rotations in a dancer Blender take."""
import math
from pathlib import Path

import bpy
from mathutils import Vector
from mathutils.bvhtree import BVHTree


def degrees(a,b):
    return math.degrees(2*math.acos(min(1,abs(a.dot(b)))))


def fist(wrist):
    block, = wrist.children
    points = [block.matrix_world @ v.co for v in block.data.vertices]
    return BVHTree.FromPolygons(points,[p.vertices[:] for p in block.data.polygons])


scene = bpy.context.scene
objects = scene.objects
previous = {}
peaks = {}
for frame in range(scene.frame_end+1):
    scene.frame_set(frame)
    shaft = objects['hammer']
    axis = shaft.rotation_quaternion @ Vector((0,0,1))
    if fist(objects['wrist.l']).overlap(fist(objects['wrist.r'])):
        raise ValueError(f'Fists intersect at tick {frame/4}')
    for hand in 'lr':
        wrist = objects['wrist.'+hand]
        glove = wrist.rotation_quaternion.copy()
        arm = objects['elbow.'+hand].rotation_quaternion.copy()
        delta = wrist.location-shaft.location
        slide = delta.dot(axis)
        values = {'off axis':delta.cross(axis).length, 'wrist bend':degrees(glove,arm)}
        if frame:
            g,a,s = previous[hand]
            values.update({'fist turn':degrees(glove,g),'forearm turn':degrees(arm,a),
                           'slide':abs(slide-s)})
        previous[hand] = glove,arm,slide
        for key,value in values.items():
            peaks[key] = max(peaks.get(key,(-1,)),(value,frame/4,hand))
print(Path(bpy.data.filepath).parent.name,'no fist overlap')
for name,(value,tick,hand) in peaks.items():
    print(f'{name} maximum {value:.5g} at tick {tick:g} on {hand}')
