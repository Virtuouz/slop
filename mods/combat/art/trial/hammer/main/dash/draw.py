"""Run on the through scene. Preserve its control clock, six frames per game tick."""
import json
import math
from pathlib import Path
import sys

import bpy
from mathutils import Vector, Quaternion

sys.path.insert(0, str(Path(__file__).resolve().parents[4]))
import hammer_rig as rig

POLISH = '--polish' in sys.argv
if POLISH:
    sys.path[:0] = [str(Path(__file__).resolve().parent), str(Path(__file__).resolve().parents[1])]
    import polish

OUT = Path(sys.argv[-1]).resolve()
WAYS = dict(none=(0, 0), forward=(0, -1), back=(0, 1), left=(1, 0), right=(-1, 0))
START_OFFSET = dict(none=0, left=.48, right=-.38, back=-.28, forward=0)
ROUTES = {k: [k]*3 for k in WAYS}
ROUTES['mixed'] = ['left', 'right', 'forward']
# Push, finish, distance, brace, contact
BEATS = [(2, 8, .8, 'l', 8), (15.5, 21, 1, 'l', 64/3), (33, 40, 1.5, 'r', 124/3)]
MARKS = dict(tool='centre', mass='centre', ends=[[0, 0], [56, 56]], pins=[[42, 45]],
             swings=[dict(name=name, start=a, contact=beat[-1], end=b, stops_on_hit=i == 2)
                     for i, (name, a, b, beat) in enumerate(zip(
                         ['sweep', 'cross', 'slam'], [7/1.5, 18, 56/1.5], [10, 35/1.5, 42], BEATS))])


def ease(t, a, b):
    u = min(1, max(0, (t-a)/(b-a)))
    return u*u*(3-2*u)


def pulse(t, a, peak, b):
    return ease(t, a, peak)*(1-ease(t, peak, b))


def steer(c, t, keys):
    shift = Vector()
    toes = dict(l=Vector(), r=Vector())
    target = Vector()
    delta = Vector()
    active = None
    lean = Quaternion()
    turn = 0
    lift = 0
    for i, (key, (a, b, distance, brace, _)) in enumerate(zip(keys, BEATS)):
        if key == 'none':
            continue
        way = Vector((*WAYS[key], 0))
        path = way*distance
        # Re-stage between impacts while preserving the original dummy reactions.
        if not POLISH:
            target += path*(1 if i == 0 else ease(t, [0, 10, 25][i], [0, 15, 33][i]))
        # Leftward casts gather later. Retreat and the opposing throw start at the belt.
        a += START_OFFSET[key]
        shift += path*ease(t, a, b)
        drag = 'l' if brace == 'r' else 'r'
        # Release the propelling toe, then fold it behind the airborne leading knee.
        release = a+[1.35, 1.05, 1.15][i]
        land = b+[.65, .65, .35][i]
        toes[drag] += path*ease(t, release, land)
        toes[drag].z += [.135, .115, .16][i]*pulse(t, release, (a+b)/2+.6, land)
        if i == 0 and key in ('right', 'back'):
            # Clear the loaded knee as the retreat crosses the old support.
            arc = Vector((-.26, .12, 0) if key == 'back' else (-.21, .10, 0))
            toes[drag] += arc*pulse(t, release, 5.8, land)
        lead = max([2.2, 16, 32][i], a-.4)
        toes[brace] += path*ease(t, lead, b-.65)
        toes[brace].z += [.08, .08, .13][i]*pulse(t, lead, (a+b)/2, b-.55)
        # Load, extend, compress. Keep the head's entire arc in the pelvis frame.
        lift += (-[0, .032, .036][i]*pulse(t, a-1, a+.4, a+2.2)
                 + [.075, .065, .06][i]*pulse(t, release, (a+b)/2+.3, b+.6)
                 - [0, .015, .015][i]*pulse(t, b-.9, b, b+1.6))
        if POLISH:
            if a-1 < t < b:
                lean, turn, delta = polish.accent(c, t, key, a, b, way)
                active = (key, i, a, b)
        else:
            effort = pulse(t, a-1, a+(2.8 if key == 'left' else 1.6), b+.5)
            brake = pulse(t, b-1.7, b, b+2)
            angle = dict(forward=16, back=19, right=17, left=12)[key]*effort-5*brake
            lean = Quaternion((-way.y, way.x, 0), math.radians(angle)) @ lean
            turn += way.x*(7*effort-9*brake)

    c['Travel'].location += shift
    c['Pelvis'].location += delta
    c['Pelvis'].location.z += lift
    for name in ('Hammer', 'Hand.l', 'PoleArm.r', 'PoleArm.l', 'PoleLeg.l', 'PoleLeg.r'):
        c[name].location += shift+delta+Vector((0, 0, lift))
    if turn or lean.angle:
        # Let a straightening elbow limit the reach of the torso.
        rest = {n: rig.rotation(c[n]) for n in ('Pelvis', 'Waist', 'Chest')}

        def set_lean(amount):
            for name, factor in [('Pelvis', .42), ('Waist', .72), ('Chest', 1)]:
                if POLISH and name == 'Waist':
                    factor *= amount*amount
                elif POLISH and name == 'Chest':
                    factor *= min(1, 2.4*amount)
                else:
                    factor *= amount
                q = Quaternion((0, 0, 1), math.radians(turn*factor))
                if name != 'Pelvis':
                    q = Quaternion().slerp(lean, factor) @ q
                bone = c[name]
                bone.rotation_euler = (q @ rest[name]).to_euler('XYZ', bone.rotation_euler)

        def reaches(amount):
            set_lean(amount)
            body = rig.pose()
            return all((body['goal.'+s][0]-body['wrist.'+s][0]).length < .0001 for s in toes)

        if not reaches(1):
            lo, hi = 0, 1
            for _ in range(9):
                mid = (lo+hi)/2
                if reaches(mid):
                    lo = mid
                else:
                    hi = mid
            set_lean(lo)
    hip = rig.at(c['Travel'])+rig.at(c['Pelvis'])
    for side, offset in toes.items():
        toe = c['toe.'+side]
        toe.location += offset
        joint = hip+rig.rotation(c['Pelvis']) @ rig.pixels(rig.RIG['leg_'+side][1][0], 0, 0)
        if POLISH and side == 'r':
            polish.pivot(c, t, joint)
        if offset.z > 0:
            if active:
                polish.skate(c, t, *active, joint, side, toe)
            line = rig.at(toe)-joint
            toe.location += line.normalized()*(max(.416, min(.719, line.length))-line.length)
    return target


def camera(scene, name, eye, aim, angle):
    cam = rig.node(name, data=bpy.data.cameras.new(name))
    cam.parent = scene.objects['root']
    cam.location = eye
    cam.rotation_quaternion = (Vector(aim)-Vector(eye)).to_track_quat('-Z', 'Y')
    cam.data.sensor_fit = 'VERTICAL'
    cam.data.angle = math.radians(angle)
    return cam


def build():
    scene = bpy.context.scene
    c = rig.controls()
    dummy = scene.objects['Target']
    scene.timeline_markers.clear()
    frames = []
    for route, keys in ROUTES.items():
        folder = OUT/route
        folder.mkdir(exist_ok=True, parents=True)
        start = len(frames)
        scene.timeline_markers.new(route, frame=start)
        for key, beat in zip(keys, BEATS):
            scene.timeline_markers.new(key+' hit', frame=start+round(6*beat[-1]))
        rows = []
        samples = {}
        misses = {}
        for j in range(56*12+1):
            if j%2 and j%3:
                continue
            scene.frame_set(j//2, subframe=(j%2)*.5)
            offset = steer(c, j/12, keys)
            pose = rig.pose()
            pose['Target'] = dummy.location+offset, dummy.rotation_quaternion.copy()
            for side in ('.l', '.r'):
                for end, goal in [('toe', 'load'), ('wrist', 'goal')]:
                    err = (pose[end+side][0]-pose[goal+side][0]).length
                    misses[end+side] = max(misses.get(end+side, (0, 0)), (err, j/12))
            tracks = {k: [*p, *q] for k, (p, q) in pose.items()}
            samples[j] = tracks
            if not j%3:
                rows.append(dict(frame=j//3, tracks=tracks))
            if not j%2 and j < 672:
                frames.append(tracks)
        if POLISH:
            hits = polish.reactions(samples)
            (folder/'contacts.json').write_text(json.dumps(hits))
            print(route, hits)
        print(route, misses, flush=True)
        (folder/'world.json').write_text(json.dumps(rows, allow_nan=False))
        dashes = [dict(key=k, start=a+START_OFFSET[k], end=b,
                       blocks=d if k != 'none' else 0, brace=foot)
                  for k, (a, b, d, foot, _) in zip(keys, BEATS)]
        (folder/'marks.json').write_text(json.dumps(dict(MARKS, keys=keys, dashes=dashes), indent=2))
    # The review reel is a world-space bake. Remove the old single-take rig and trails.
    bpy.data.objects.remove(scene.objects['Controls'], do_unlink=True)
    for group in ('Paths', 'Trails'):
        for obj in list(bpy.data.collections[group].objects):
            bpy.data.objects.remove(obj, do_unlink=True)
    for name in frames[0]:
        obj = scene.objects[name]
        obj.animation_data_clear()
        obj.animation_data_create().action = action = bpy.data.actions.new(name+' • dash')
        for f in range(1, len(frames)):
            prev, now = frames[f-1][name], frames[f][name]
            if sum(a*b for a, b in zip(prev[3:], now[3:])) < 0:
                now[3:] = [-x for x in now[3:]]
        for n in range(7):
            curve = action.fcurves.new('location' if n < 3 else 'rotation_quaternion', index=n if n < 3 else n-3)
            points = curve.keyframe_points
            points.add(len(frames))
            points.foreach_set('co', [v for f, row in enumerate(frames) for v in (f, row[name][n])])
            for p in points:
                p.interpolation = 'LINEAR'
            curve.update()
    scene.frame_start, scene.frame_end = 0, len(frames)-1
    scene.render.fps = 120
    scene.render.resolution_x, scene.render.resolution_y = 800, 600
    scene.render.image_settings.file_format = 'PNG'
    scene.render.image_settings.color_mode = 'RGB'
    scene.camera = camera(scene, 'Over', (-3, 3.1, 3.12), (0, -5, 1.62), 70)
    scene.camera.data.shift_y = -.15
    scene.camera.data.shift_x = -.08
    scene.objects['Side'].name = 'Original Side'
    side = camera(scene, 'Side', (-7, 0, 2.15), (0, 0, 1.55), 40)
    side.parent = None
    side.data.type = 'ORTHO'
    side.data.ortho_scale = 6.6
    top = camera(scene, 'Top', (0, 0, 10), (0, 0, 0), 42)
    top.parent = None
    top.rotation_quaternion = Quaternion((0, 0, 1), math.pi)
    top.data.type = 'ORTHO'
    top.data.ortho_scale = 10.6
    paths = bpy.data.collections.new('Ground paths')
    scene.collection.children.link(paths)
    paths.hide_render = paths.hide_viewport = True
    for i, route in enumerate(ROUTES):
        start = i*336
        path = [Vector(f['root'][:2]+[.03]) for f in frames[start:start+336]]
        # Keep the floor still in plan and keep the forward axis still from the side.
        top.location = (path[-1].x/2, path[-1].y/2-1, 10)
        for f in (start, start+335):
            top.keyframe_insert('location', frame=f)
        for j, point in enumerate(path):
            side.location = (point.x-7, -2.65 if route in ('none', 'forward') else -1+.42*path[-1].y, 2.15)
            side.keyframe_insert('location', frame=start+j)
        rig.path(route, path, paths.name, .036, rig.MINT)
        obj = scene.objects[route]
        for frame, hidden in [(start-1, True), (start, False), (start+336, True)]:
            obj.hide_render = hidden
            obj.keyframe_insert('hide_render', frame=frame)
    scene.frame_set(0)
    bpy.ops.wm.save_as_mainfile(filepath=str(OUT/'master.blend'), compress=True)


build()
