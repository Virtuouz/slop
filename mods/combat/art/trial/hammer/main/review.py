"""Render every second sample and measure the cached Blender take."""
import csv
import json
import math
from pathlib import Path
import sys

import bpy
from mathutils import Matrix, Quaternion, Vector


def shapes(name):
    for part in bpy.data.objects[name].children:
        if part.type == 'MESH' and not part.hide_render:
            a, b = Vector(part.bound_box[0]), Vector(part.bound_box[6])
            yield (a+b)/2+part.location, (b-a)/2


def boxes(track, parts):
    origin = Vector(track[:3])
    rotation = Quaternion(track[3:])
    axes = [rotation @ v for v in Matrix.Identity(3)]
    return [(origin+rotation @ offset, axes, radii) for offset, radii in parts]


def overlap(a, b):
    # Separating axes for two oriented boxes.
    delta = b[0]-a[0]
    for axis in a[1]+b[1]+[x.cross(y) for x in a[1] for y in b[1]]:
        radius = sum(abs(axis.dot(v))*size for box in (a, b)
                     for v, size in zip(box[1], box[2]))
        if abs(axis.dot(delta)) > radius+1e-6:
            return False
    return True


def legs(tracks):
    # The bent leg mesh joins consecutive hooked rings. Bound each span
    # including its interior, since the hook objects have no child boxes.
    for side in ('r', 'l'):
        name = 'trouser.'+side
        ring = bpy.data.objects[name].data.vertices
        previous = []
        for i in range(6):
            track = tracks[f'{name}.{i}']
            points = [Vector(track[:3])+Quaternion(track[3:]) @ ring[i*4+j].co
                      for j in range(4)]
            if previous:
                coords = list(zip(*(previous+points)))
                low, high = Vector(list(map(min, coords))), Vector(list(map(max, coords)))
                yield name, ((low+high)/2, list(Matrix.Identity(3)), (high-low)/2)
            previous = points


def arm_contacts(tracks, drum, hammer):
    # Test rigid shoulder plates and the hooked sleeve. Include the cuff
    # next to the gripping fist, but distinguish it from the upper arm.
    inverse = Quaternion(tracks['hammer'][3:]).inverted()
    origin = Vector(tracks['hammer'][:3])
    for side in ('r', 'l'):
        name = 'arm.'+side
        for plate in boxes(tracks[name], shapes(name)):
            for part, (offset, size) in zip(drum, hammer):
                if offset.z < 1 and overlap(plate, part):
                    yield name, 0, round(offset.z, 3)
        name = 'sleeve.'+side
        ring = bpy.data.objects[name].data.vertices
        previous = []
        for i in range(11):
            track = tracks[f'{name}.{i}']
            points = [inverse @ (Vector(track[:3])-origin+Quaternion(track[3:]) @ ring[i*4+j].co)
                      for j in range(4)]
            if previous:
                vertices = previous+points
                coords = list(zip(*vertices))
                low, high = Vector(list(map(min, coords))), Vector(list(map(max, coords)))
                for offset, size in hammer:
                    if offset.z >= 1 or any(a > c+r or b < c-r for a, b, c, r in zip(low, high, offset, size)):
                        continue
                    if span_overlap(vertices, offset, size):
                        yield name, i, round(offset.z, 3)
            previous = points


def span_overlap(points, centre, size):
    # The box axes were checked above. Test the hull faces and all
    # edge cross products, so an empty corner of a sleeve bound is safe.
    def separated(axis):
        radius = sum(abs(a)*b for a, b in zip(axis, size))
        distances = [axis.dot(p-centre) for p in points]
        return min(distances) > radius or max(distances) < -radius

    for i, a in enumerate(points):
        for j in range(i):
            edge = points[j]-a
            if any(separated(edge.cross(axis)) for axis in Matrix.Identity(3)):
                return False
            if any(separated(edge.cross(points[k]-a)) for k in range(j)):
                return False
    return True


def heights(a, b):
    """Clip the edges of a to the slabs of b to find contact heights."""
    for i, direction in enumerate(a[1]):
        j, k = (i+1) % 3, (i+2) % 3
        for u in (-1, 1):
            for v in (-1, 1):
                point = a[0]+a[1][j]*(u*a[2][j])+a[1][k]*(v*a[2][k])
                low, high = -a[2][i], a[2][i]
                for axis, size in zip(b[1], b[2]):
                    offset = (b[0]-point).dot(axis)
                    slope = direction.dot(axis)
                    if abs(slope) < 1e-8:
                        if abs(offset) > size:
                            break
                        continue
                    ends = ((offset-size)/slope, (offset+size)/slope)
                    low, high = max(low, min(ends)), min(high, max(ends))
                    if low > high:
                        break
                else:
                    yield point.z+low*direction.z
                    yield point.z+high*direction.z


def measure(folder):
    rows = json.loads((folder/'bake/world.json').read_text())
    previous = None
    last_velocity = None
    accelerations = []
    turns = []
    plan = side = 0
    start = 0
    hammer = list(shapes('hammer'))
    helmet = list(shapes('head'))
    guards = {k: list(shapes(k)) for k in rows[0]['tracks']
              if k in ('hips', 'chest', 'waist', 'head') or
              k.startswith(('leg.', 'ankle.'))}
    contacts = []
    arms = []
    target = bpy.data.objects['Target']
    body = list(shapes('Target'))
    touching = False
    held = True
    collisions = []
    floor = math.inf
    extent = 0
    with (folder/'motion.csv').open('w', newline='') as stream:
        writer = csv.writer(stream)
        writer.writerow(['seconds', 'ticks', 'drum_z', 'hips_z', 'drum_speed', 'hip_speed', 'chest_speed'])
        for row in rows:
            t = row['frame']/80
            tracks = row['tracks']
            centre = tracks['centre'][:3]

            def velocity(name):
                return math.dist(previous[name][:3], tracks[name][:3])*80 if previous else 0

            speed = velocity('centre')
            if previous:
                current = (Vector(centre)-Vector(previous['centre'][:3]))*80
                if last_velocity is not None:
                    accelerations.append((t*20-.25, (current-last_velocity).length*80))
                last_velocity = current
            x, y, z = (a-b for a, b in zip(centre, tracks['hips']))
            if previous and start is not None:
                plan += math.degrees(math.atan2(px*y-py*x, px*x+py*y))
                side += math.degrees(math.atan2(pz*y-py*z, pz*z+py*y))
            px, py, pz = x, y, z
            writer.writerow([t, t*20, centre[2], tracks['hips'][2], speed,
                             velocity('hips'), velocity('chest')])
            previous = tracks
            drum = boxes(tracks['hammer'], hammer)
            # Butt, shaft, grip and collar have local centres below one block.
            for name, parts in guards.items():
                guard = boxes(tracks[name], parts)
                for i, part in enumerate(hammer):
                    if part[0].z < 1 and any(overlap(drum[i], box) for box in guard):
                        contacts.append((t*20, name, round(part[0].z, 3)))
            for name, guard in legs(tracks):
                for i, part in enumerate(hammer):
                    if part[0].z < 1 and overlap(drum[i], guard):
                        contacts.append((t*20, name, round(part[0].z, 3)))
            arms.extend((t*20, *hit) for hit in arm_contacts(tracks, drum, hammer))
            head = boxes(tracks['head'], helmet)
            if any(overlap(a, b) for a in drum for b in head):
                collisions.append(row['frame'])
            bpy.context.scene.frame_set(row['frame'])
            pose = [*target.location, *target.rotation_quaternion]
            dummy = boxes(pose, body)
            hits = [offset.y for (offset, _), part in zip(hammer, drum)
                    if any(overlap(part, block) for block in dummy)]
            if t and (hits or row['frame'] % 8 == 0) and start is not None:
                turns.append([start, t*20, round(plan, 2), round(side, 2), round(centre[2], 3),
                              'L' if tracks['toe.l'][1] < tracks['toe.r'][1] else 'R'])
                start = None if hits else t*20
                plan = side = 0
            if hits and not touching:
                z_bounds = [z for a in drum for b in dummy if overlap(a, b)
                            for x, y in ((a, b), (b, a)) for z in heights(x, y)]
                print('Contact height range', round(min(z_bounds), 3), round(max(z_bounds), 3))
                print('First overlap at tick', t*20, 'centre speed', round(speed, 3),
                      'part offsets across drum', sorted(set(round(y, 3) for y in hits)))
            touching = bool(hits)
            grip = math.dist(tracks['wrist.l'][:3], tracks['socket.l'][:3]) < 1e-6
            if grip != held:
                print('Left grip', grip, 'at tick', t*20, 'centre height', centre[2],
                      'shoulders', tracks['arm.r'][2], tracks['arm.l'][2])
                held = grip
            for middle, axes, radii in drum:
                if t < 1:
                    extent = max(extent, -middle.y+sum(abs(v.y)*size for v, size in zip(axes, radii)))
                low = middle.z-sum(abs(v.z)*size for v, size in zip(axes, radii))
                floor = min(floor, low)
    with (folder/'turns.csv').open('w', newline='') as stream:
        writer = csv.writer(stream)
        writer.writerow(['from_tick', 'to_tick', 'plan_deg', 'side_deg', 'drum_z', 'forward_toe'])
        writer.writerows(turns)
    with (folder/'clearance.csv').open('w', newline='') as stream:
        writer = csv.writer(stream)
        writer.writerow(['tick', 'body_part', 'handle_offset'])
        writer.writerows(contacts)
    with (folder/'arms.csv').open('w', newline='') as stream:
        writer = csv.writer(stream)
        writer.writerow(['tick', 'sleeve', 'ring', 'offset'])
        writer.writerows(arms)
    with (folder/'acceleration.csv').open('w', newline='') as stream:
        writer = csv.writer(stream)
        writer.writerow(['tick', 'drum_acceleration'])
        writer.writerows(accelerations)
    print('Helmet overlap frames', collisions)
    print('Forward extent in first second', extent)
    print('Lowest hammer corner', floor)


def render(folder, views):
    scene = bpy.context.scene
    for name in views:
        if name not in ('Front', 'Side', 'Rear'):
            raise ValueError(name)
        scene.camera = scene.objects[name]
        for f in range(0, scene.frame_end+1, 2):
            scene.frame_set(f)
            scene.render.filepath = str(folder/name/f'{f//2:04}.png')
            bpy.ops.render.render(write_still=True)


if __name__ == '__main__':
    directory = Path(bpy.data.filepath).parent
    measure(directory)
    render(directory, sys.argv[sys.argv.index('--')+1:])
