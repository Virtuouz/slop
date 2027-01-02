"""Draw and cache the rough on the hammer-2 stand."""
import json
import math
import sys
from pathlib import Path

import bpy
from mathutils import Vector, Quaternion

here = Path(__file__).resolve().parent
sys.path[:0] = [str(here), str(here.parents[1]/'main')]
from poses import moves, balance
from review import boxes, shapes, overlap
from take import rig, limit, v, sample, yaw, fold, turn, midpoint, Y, Z, CORNERS, dummy

out = Path(sys.argv[-1]).resolve()
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene['slop_rig'] = rig.SCHEMA
rig.armature(scene)
c = rig.controls()
rig.geometry(scene)
target = scene.objects['Target']
for obj in target.children:
    obj.hide_render = obj.hide_viewport = True
dummy(target, 19)
target.animation_data_clear()
bpy.context.view_layer.update()
wood = list(shapes('Target'))
drum = [p for p in shapes('hammer') if p[0].z >= 1]


def pose(name, t, previous, constrain=None):
    body, feet = moves[name]
    x, y, z, belt, twist, bend, bank, az, el, push, lift, slide, *flip = sample(body, t)
    root = v(x, y, 0)
    hip = v(x, y, z)
    spin = fold(flip[0] if flip else 0)
    pelvis = spin @ yaw(belt)
    chest = spin @ yaw(twist) @ fold(bend) @ turn(Y, bank)
    waist = spin @ yaw((twist+belt)/2) @ fold(bend*.61) @ turn(Y, bank*.41)
    look = spin @ yaw(twist+max(-60, min(60, ((180-twist) % 360-180)*.8))
                      ) @ fold(bend*.45) @ turn(Y, bank*.55)
    if name in ('back', 'sprintjump'):
        look = yaw(twist+sample([(0, 59), (6, 42), (13, 27), (19, 34),
                   (26, 41), (32, 59)], t)[0]) @ fold(bend*.45)
    boots = {}
    for s, keys in zip('lr', feet):
        toe = v(*sample(keys, t))
        joint = pelvis @ rig.pixels(rig.RIG['leg_'+s][1][0], 0, 0)
        boots[s] = (toe, joint)
    for _ in range(10):
        for toe, joint in boots.values():
            if toe.z < .001 or (toe-hip-joint).length < .417 and toe.z < .1:
                line = hip+joint-toe
                hip += line.normalized()*(max(.417, min(.718, line.length))-line.length)
    for s, (toe, joint) in boots.items():
        sign = rig.SIDES[s]
        if toe.z > .001:
            line = toe-hip-joint
            toe += line.normalized()*(max(.417, min(.718, line.length))-line.length)
            if toe.z < .01:
                toe.z = .01
                flat = toe-hip-joint
                flat.z = 0
                toe += flat.normalized()*max(0, math.sqrt(max(0, .417**2-(hip.z+joint.z-toe.z)**2))-flat.length)
        rig.transform(c['toe.'+s], toe)
        c['Leg.'+s]['pivot'] = 2
        pole = hip+joint+pelvis @ v(sign*.5, 1, .24)
        rig.transform(c['PoleLeg.'+s], pole)
        rig.transform(c['PoleArm.'+s], hip+chest @ v(sign*.88, -.35, .12))
    rig.transform(c['Travel'], root)
    rig.transform(c['Pelvis'], hip-root, pelvis)
    for k, q in [('Waist', waist), ('Chest', chest), ('Look', look)]:
        c[k].rotation_euler = q.to_euler()
    neck = hip-rig.pixels(*rig.down(*map(rig.file_turn, (chest, waist, pelvis))))
    shoulders = {s: neck+chest @ rig.pixels(s*5, 2, 0) for s in (-1, 1)}
    guide = neck+chest @ rig.pixels(0, 2, 0)+spin @ yaw(twist) @ v(0, push, lift)
    anchor = max(-.61, slide-.33)
    span = (slide-anchor)/2
    for _ in range(14):
        axis = yaw(az) @ fold(90-el) @ Z
        q = ((previous @ Z).rotation_difference(axis) @ previous if previous
             else yaw(-171) @ fold(94) @ yaw(96))
        q.normalize()
        origin = midpoint(guide, axis, span, shoulders, False)+axis*(span-slide)
        low = origin.z+min((q @ p).z for p in CORNERS)
        if low >= -.0001:
            break
        el -= low*25*(1 if math.cos(math.radians(el)) > 0 else -1)
    if constrain:
        origin, q, slide, anchor = constrain(name, t, previous, shoulders, guide, origin, q, slide, anchor)
        axis = q @ Z
    rig.transform(c['Hammer'], origin, q)
    c['Hand.r']['slide'] = slide
    c['Hand.l']['slide'] = anchor
    free, *reach = sample(balance[name], t)
    c["Hand.l"]["free"] = int(free > 0)
    start = shoulders[1]
    arm = origin+axis*anchor-start
    hand = arm.lerp(v(*reach).normalized()*.52, free)
    hand.z -= .26*math.sin(free*math.pi)
    rig.transform(c["Hand.l"], start+limit(hand))
    return {k: [*p, *r] for k, (p, r) in rig.pose().items()}, q


def contact(rows, distance):
    body = boxes([0, -distance, 0, 1, 0, 0, 0], wood)
    for j, row in enumerate(rows):
        if abs(row['centre'][1]+distance) < 1.3 and any(
                overlap(p, b) for p in boxes(row['hammer'], drum) for b in body):
            return j/4


def perform(name, q=None):
    body = moves[name][0]
    length = body[-1][0]
    rows = []
    for i in range(length*4+1):
        row, q = pose(name, i/4, q)
        rows.append(row)
    distance = 4 if name == 'sprintjump' else 2.5
    hit = contact(rows, distance)
    speeds = [math.dist(a['centre'][:3], b['centre'][:3])*20 for a, b in zip(rows, rows[4:])]
    if hit is None:
        raise ValueError(f"{name} missed the target")
    print(name, hit, 'peak', round(max(speeds), 1), speeds.index(max(speeds))/4+.5,
          'contact', round(speeds[int(hit*4)-2], 1), flush=True)
    print(' '.join(str(round(n)) for n in speeds[2::4]))
    for j, row in enumerate(rows):
        dt = max(0, j/4-hit)
        kick, tilt, rise = sample([(0, 0, 0, 0), (2, .36, 29, .13), (5, .67, 13, 0), (9, .8, 0, 0)], dt)
        row['Target'] = [0, -distance-kick, rise, *fold(tilt)]
    return rows, q, hit


takes = {}
if __name__ == '__main__':
    for name, (body, feet) in moves.items():
        rows, q, hit = perform(name)
        takes[name] = rows
        folder = out/name
        folder.mkdir(exist_ok=True, parents=True)
        length = body[-1][0]
        end = dict(forward=20, back=21, left=19, right=19, crouch=20, jump=22, sprintjump=21)[name]
        marks = dict(tool='centre', mass='centre', ends=[[0, 0], [length, length]], first_contact_by=14,
                     poses=[p[0] for p in body], swings=[dict(name=name, start=8, contact=hit, end=end, grip="long" if name not in ("forward", "jump") else "short")])
        (folder/'marks.json').write_text(json.dumps(marks, indent=2))
        (folder/'world.json').write_text(json.dumps([dict(frame=i, tracks=row) for i, row in enumerate(rows)]))


def chain():
    # Overlap the last catch with the following load. Both boots are home.
    phrase = []
    travel = 0
    q = None
    contacts = []
    for name in ('forward', 'jump', 'crouch', 'back'):
        rows, q, hit = perform(name, q)
        advance = moves[name][0][-1][2]
        for row in rows:
            for track in row.values():
                track[1] -= travel
            # One continuous opponent. Keep the new ground after each stagger.
            if name != 'back':
                row['Target'][1] -= (advance-.8)*(-row['Target'][1]-travel-2.5)/.8
        overlap_frames = 8 if phrase else 0
        start = len(phrase)-1-overlap_frames if phrase else 0
        contacts.append([name, start/4, hit+start/4])
        if phrase:
            for i in range(overlap_frames):
                u = i/overlap_frames
                mix = u*u*(3-2*u)
                a, b = phrase[start+i], rows[i]
                for k, p in a.items():
                    r = b[k]
                    b[k] = [*Vector(p[:3]).lerp(Vector(r[:3]), mix),
                            *Quaternion(p[3:]).slerp(Quaternion(r[3:]), mix)]
            phrase = phrase[:start]
        phrase.extend(rows)
        travel += advance
    takes['chain'] = phrase
    (out/'chain').mkdir(exist_ok=True)
    (out/'chain/marks.json').write_text(json.dumps(dict(poses=[0, (len(phrase)-1)//4], contacts=contacts)))


def bake():
    scene.render.engine = 'BLENDER_WORKBENCH'
    scene.display.shading.color_type = 'OBJECT'
    scene.display.render_aa = 'FXAA'
    scene.world = bpy.data.worlds.new('Studio')
    scene.world.color = (.29, .34, .41)
    scene.render.resolution_x, scene.render.resolution_y = 960, 600
    scene.render.resolution_percentage = 100
    scene.render.fps = 240
    scene.render.image_settings.compression = 10
    scene.render.image_settings.color_mode = 'RGB'
    bpy.data.objects.remove(scene.objects['Controls'], do_unlink=True)
    for obj in scene.objects:
        if obj.type == 'MESH' and obj.parent is None and obj.dimensions.x > 25:
            obj.color = (.44, .50, .55, 1)
    cam = rig.node('Over', data=bpy.data.cameras.new('Over'))
    cam.parent = scene.objects['root']
    cam.location = (-3.36, 3.47, 3.30)
    cam.rotation_quaternion = Vector((3, -8.1, -1.5)).to_track_quat('-Z', 'Y')
    cam.data.sensor_fit = 'VERTICAL'
    cam.data.angle = math.radians(70)
    cam.data.shift_y, cam.data.shift_x = -.17, -.08
    if "A" in takes:
        cam.data.angle = math.radians(66)
        cam.data.shift_y = -.18
    scene.camera = cam
    side = scene.objects['Side']
    side.location = (-7, -1.45, 1.83)
    side.rotation_quaternion = Vector((7, 0, -.22)).to_track_quat('-Z', 'Y')
    side.data.type = 'ORTHO'
    side.data.ortho_scale = 8.8
    frames = []
    starts = {}
    for name, rows in takes.items():
        starts[name] = len(frames)*3
        scene.timeline_markers.new(name, frame=len(frames)*3)
        frames.extend(rows)
        frames.extend([rows[-1]]*3)
    (out/'starts.json').write_text(json.dumps(starts))
    for key in frames[0]:
        obj = scene.objects[key]
        obj.animation_data_create().action = action = bpy.data.actions.new(key+' • Pendulum')
        points = [row[key][:] for row in frames]
        for prev, now in zip(points, points[1:]):
            if sum(a*b for a, b in zip(prev[3:], now[3:])) < 0:
                now[3:] = [-v for v in now[3:]]
        for n in range(7):
            curve = action.fcurves.new(
                'location' if n < 3 else 'rotation_quaternion', index=n if n < 3 else n-3)
            keys = curve.keyframe_points
            keys.add(len(points))
            keys.foreach_set('co', [v for i, p in enumerate(points) for v in (i*3, p[n])])
            for k in keys:
                k.interpolation = 'LINEAR'
            curve.update()
    scene.frame_start, scene.frame_end = 0, 3*(len(frames)-4)
    scene.frame_set(0)
    bpy.context.preferences.filepaths.save_version = 0
    bpy.ops.wm.save_as_mainfile(filepath=str(out/'master.blend'), compress=True)


if __name__ == '__main__' and 'measure' not in sys.argv:
    chain()
    bake()
