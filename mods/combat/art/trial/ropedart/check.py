"""Check exported samples and the saved scene independently at their native rates."""
from collections import defaultdict
import json
from pathlib import Path

import bpy

from mathutils import Vector, Quaternion
from mathutils.bvhtree import BVHTree


def crosses(p, q, low, high):
    start, end = 0, 1
    for a, b, left, right in zip(p, q, low, high):
        if abs(b-a) < 1e-6:
            if not left < a < right:
                return False
        else:
            u, v = sorted(((left-a)/(b-a), (right-a)/(b-a)))
            start, end = max(start, u), min(end, v)
            if end < start:
                return False
    return True


scene = bpy.context.scene
objects = scene.objects
boxes = []
pad = Vector((.019,)*3)
for key in ('hips', 'waist', 'chest', 'head'):
    for child in objects[key].children:
        if child.type == 'MESH':
            boxes.append((key, Vector(child.bound_box[0])+child.location-pad,
                          Vector(child.bound_box[6])+child.location+pad))


def check(label, points, joints):
    assert len(points) == 24
    for index, key in [(0, 'wrist.l'), (5, 'wrist.r'), (-1, 'Dart')]:
        assert (points[index]-joints[key][0]).length < .0001, (label, key)
    for key, low, high in boxes:
        origin, rotation = joints[key]
        inv = rotation.inverted()
        local = [inv @ (point-origin) for point in points]
        if any(crosses(p, q, low, high) for p, q in zip(local, local[1:])):
            print('Overlap', label, key)


count = 0
for path in Path(bpy.data.filepath).parent.glob('*/world.json'):
    for row in json.loads(path.read_text()):
        points = list(map(Vector, row['rope']))
        length = sum((a-b).length for a,b in zip(points, points[1:]))
        assert abs(length+row['wound']-12) < .0001 and row['wound'] >= 0
        check((path.parent.name, row['frame']/4), points,
              {k:(Vector(x[:3]), Quaternion(x[3:])) for k,x in row['tracks'].items()})
        count += 1
print(count, 'world samples')
for frame in range(scene.frame_start, scene.frame_end+1):
    scene.frame_set(frame)
    points = [p.co.xyz for p in objects['Line'].data.splines[0].points]
    check(frame, points, {k:(objects[k].location, objects[k].rotation_quaternion)
                          for k in ('wrist.l','wrist.r','Dart','hips','waist','chest','head')})
print(frame+1, 'film frames')

# Test the evaluated deforming sleeves and trousers as well as rigid plates.


def edge_hits(vertices, face, tree):
    for i, index in enumerate(face):
        a = vertices[face[i-1]]
        d = vertices[index]-a
        if d.length > 1e-6:
            hit = tree.ray_cast(a,d.normalized(),d.length)[0]
            if hit is not None:
                yield hit


def actor(o):
    if o.type != 'MESH' or o.name not in scene.objects:
        return False
    if not o.parent:
        return o.name.startswith(('sleeve','trouser'))
    return o.parent.name.split('.')[0] in ('Dart','ankle','arm','leg','wrist','head','chest','waist','hips')

meshes = [obj for obj in objects if actor(obj)]
issues = defaultdict(list)
minimum = {}
markers = sorted((m.frame,m.name) for m in scene.timeline_markers)
for frame in range(scene.frame_end+1):
    scene.frame_set(frame)
    start,name = max(pair for pair in markers if pair[0]<=frame)
    graph = bpy.context.evaluated_depsgraph_get()
    rope = [p.co.xyz for p in objects['Line'].data.splines[0].points]
    shelf = objects['Shelf'].location
    tube = objects['Line'].evaluated_get(graph)
    mesh = tube.to_mesh()
    tube_points = [v.co.copy() for v in mesh.vertices]
    faces = [p.vertices[:] for p in mesh.polygons]
    surface = BVHTree.FromPolygons(tube_points,faces)
    tube.to_mesh_clear()
    def ground(points,part):
        depth = max((4 if shelf.z==0 and abs(p.x)<2.5 and shelf.y-7<p.y<shelf.y else 0)-p.z
                    for p in points)
        minimum[part] = min(minimum.get(part,100),-depth)
        if depth>.001:
            issues[name,'terrain',part].append(((frame-start)/3,depth))
    ground(tube_points,'Line')
    for obj in meshes:
        o = obj.evaluated_get(graph)
        vertices = [o.matrix_world @ p.co for p in o.data.vertices]
        part = o.parent.name if o.parent else o.name
        ground(vertices,part)
        if part=='Dart':
            continue
        tree = BVHTree.FromPolygons(vertices,[p.vertices[:] for p in o.data.polygons])
        intersections = []
        for face,plate in surface.overlap(tree):
            intersections.extend(edge_hits(tube_points,faces[face],tree))
            intersections.extend(edge_hits(vertices,o.data.polygons[plate].vertices,surface))
        for hit in intersections:
            if any(part.endswith('.'+s) and (hit-rope[k]).length<.2 for s,k in [('l',0),('r',5)]):
                continue
            issues[name,'surface',part].append(((frame-start)/3,0))
            break
        dart = objects['Dart']
        hit = tree.ray_cast(dart.location,dart.rotation_quaternion @ Vector((0,0,1)),.42)[0]
        if hit is not None:
            issues[name,'spike',part].append(((frame-start)/3,(hit-dart.location).length))
        for i,(a,b) in enumerate(zip(rope,rope[1:])):
            line = b-a
            if line.length<.00001:
                continue
            hit = tree.ray_cast(a,line.normalized(),line.length)[0]
            if hit is None:
                continue
            if any(part.endswith('.'+s) and (hit-rope[k]).length<.2 for s,k in [('l',0),('r',5)]):
                continue
            issues[name,'cord',part].append(((frame-start)/3,i))
            break
with open(Path(bpy.data.filepath).parent/'clearance.txt','w') as report:
    print('Minimum terrain clearance by part, blocks',file=report)
    for part,value in sorted(minimum.items()):
        print(part,round(value,5),file=report)
    print('Exceptions by clip, test and part. Count, peak depth or index, local ticks',file=report)
    for key,values in sorted(issues.items()):
        print(*key,len(values),round(max(v for t,v in values),3),
              ' '.join(f'{t:.2f}' for t,v in values),file=report)

# Compare the solved toe pivot with the start of every continuous support.
root = Path(bpy.data.filepath).parent
with (root/'plants.txt').open('w') as report:
    for name in sorted(m.name for m in scene.timeline_markers):
        folder = root/name
        film = json.loads((folder/'frames.json').read_text())
        ticks = json.loads((folder/'ticks.json').read_text())
        assert film[::3] == ticks
        for clock,rows in [('world',json.loads((folder/'world.json').read_text())),('film',film)]:
            skid = {'Behind':28,'chain':174}.get(name)
            for side in 'lr':
                anchor = None
                drift = slide = 0
                for row in rows:
                    tracks = row['tracks']
                    if 'plant.'+side not in tracks:
                        anchor = None
                        continue
                    toe = Vector(tracks['toe.'+side][:2])
                    if anchor is None:
                        anchor = toe
                    if side=='l' and skid and skid<=row['tick']<=skid+2:
                        slide += (toe-anchor).length
                        anchor = toe
                    drift = max(drift,(toe-anchor).length)
                print(name,clock,side,'drift',round(drift,6),'skid',round(slide,6),file=report)
                assert drift<=.03 and (not slide or abs(slide-.5)<.03)
