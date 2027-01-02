"""Intersect the visible plates, bent sleeves and trousers with the two pixel meshes."""
from collections import defaultdict
import sys
import json
from pathlib import Path
import math

import bpy
from mathutils import Vector
from mathutils.bvhtree import BVHTree

sys.path.insert(0, str(Path(__file__).resolve().parent))
from take import POINT, Z, Y


def tree(parts):
    pts, faces, names = [], [], []
    for obj in parts:
        mesh = obj.data
        start = len(pts)
        pts.extend(obj.matrix_world @ p.co for p in mesh.vertices)
        for face in mesh.polygons:
            faces.append([start+i for i in face.vertices])
            name = obj.parent.name if obj.parent else obj.name
            if name.startswith('sleeve'):
                name += str(face.index//4+1)
            names.append(name)
    return BVHTree.FromPolygons(pts, faces), names, pts


def runs(frames):
    ranges = []
    for f in sorted(set(frames)):
        if ranges and f == ranges[-1][1]+1:
            ranges[-1][1] = f
        else:
            ranges.append([f, f])
    return ' '.join(f'{a/4:g}-{b/4:g}' for a, b in ranges)


scene = bpy.context.scene
marks = json.loads(Path(bpy.data.filepath).with_name('marks.json').read_text())
MARKS = {s['contact']: s['name'] for s in marks['swings']}
plant, release = marks['pins'][0]
objects = scene.objects
tool = objects['hammer']
body = [o for o in objects if o.type=='MESH' and not o.hide_render and
        (o.name.startswith(('sleeve', 'trouser')) or (o.parent and
         o.parent.name.split('.')[0] in ('head', 'hips', 'waist', 'chest', 'arm', 'leg', 'ankle')))]
hits = defaultdict(list)
floors, misses, toes, rolls = [], [], [], []
boots, drift = [], []
for f in range(scene.frame_end+1):
    scene.frame_set(f)
    graph = bpy.context.evaluated_depsgraph_get()
    player, names, _ = tree(o.evaluated_get(graph) for o in body)
    # Test the centre of the bend, halfway between the two middle rings.
    for side in "lr":
        centre = (objects["sleeve."+side+".2"].location+objects["sleeve."+side+".3"].location)/2
        for joint in ("chest","waist"):
            for plate in objects[joint].children:
                if all(abs(a)<b/2 for a,b in zip(plate.matrix_world.inverted() @ centre, plate.dimensions)):
                    hits["elbow",side].append(f)
    dummy, _, _ = tree(objects['Target'].children)
    tags = []
    for part in ('long_handle', 'scythe_blade'):
        bvh, _, pts = tree(o for o in tool.children if o.name.startswith(part))
        floors.append((min(p.z for p in pts), f/4))
        for i, j in player.overlap(bvh):
            hits[part, names[i]].append(f)
        if dummy.overlap(bvh):
            hits[part, 'target'].append(f)
            tags.append(part)
    for side in ('r', 'l'):
        def gap(a, b):
            return (objects[a+'.'+side].location-objects[b+'.'+side].location).length
        misses.append((gap('socket', 'wrist'), f/4))
        toes.append((gap('load', 'toe'), f/4))
        for block in objects['ankle.'+side].children:
            boots.append((min((block.matrix_world @ Vector(c)).z for c in block.bound_box), f/4))
    tip = tool.matrix_world @ POINT
    if f == plant*4:
        pin = tip.copy()
    if plant*4 <= f <= release*4:
        drift.append((tip-pin).length)
    butt = tool.location.copy()
    q = tool.rotation_quaternion.copy()
    if f:
        transport = (last @ Z).rotation_difference(q @ Z) @ last
        rolls.append((math.degrees((transport @ Y).angle(q @ Y))*4, f/4))
        if f/4 in MARKS:
            velocity = ((butt-base) if MARKS[f/4] == 'Butt' else (tip-old))*80
            error = math.degrees(math.asin(velocity.normalized().dot(q @ Vector((1, 0, 0)))))
            print(MARKS[f/4], 'speed', velocity.length, 'plane angle', error)
    if f%4 == 0:
        def xyz(p):
            return ' '.join('%5.2f'%x for x in (p.x, -p.y, p.z))
        print('%2d'% (f//4), xyz(tip), xyz(butt), xyz(objects['hips'].location),
              '%.2f'%((tip-old).length*80 if f else 0),
              '%.2f'%((butt-base).length*80 if f else 0), ', '.join(tags))
    old, base, last = tip, butt, q
print('floor', min(floors), 'grip', max(misses), 'toe', max(toes), 'roll', max(rolls))
print('boot floor', min(boots), 'pin movement', max(drift))
if min(boots)[0] < -.00002 or max(drift) > .00001:
    raise ValueError('Check boot corners and planted point')
for key in sorted(hits):
    print(*key, runs(hits[key]))

# The rig's first five sleeve spans end at the cuff. The next five
# make the gripping glove. Report those overlaps separately above.
for (part, body_part), frames in hits.items():
    # Report the shared carry's left elbow overlap, but preserve the pose.
    if (part, body_part) == ('elbow', 'l') and set(frames) <= {0, scene.frame_end}:
        continue
    if body_part == 'target' or (body_part.startswith('sleeve.') and int(body_part[8:]) > 5):
        continue
    raise ValueError((part, body_part, runs(frames)))
for tick in MARKS:
    if tick:
        part = 'long_handle' if MARKS[tick] == 'Butt' else 'scythe_blade'
        if tick*4 not in hits[part, 'target']:
            raise ValueError(f'Missed target at {tick}')
if min(floors)[0] < 0 or max(misses)[0] > .00001 or max(toes)[0] > .00001:
    raise ValueError('Check floor, grip and toe contacts')
