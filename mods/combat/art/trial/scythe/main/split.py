"""Sample Final at 80 Hz, solve the wheel subframes and add two optional returns."""
import json
from math import atan2, degrees, hypot, sqrt
from pathlib import Path
import sys

import bpy
from mathutils import Matrix, Vector

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import take
from take import rig, Z, midpoint
from final import Final
from hammer_bake import evaluate
from kit.hammer_lift import setup
from kit.hammer_exchange import JOINTS, OPTIONAL, PROBES, convert
from kit import Motion, contacts
from bake import write
from trial.scythe.main.pack import sections

AXES = Matrix(((1, 0, 0), (0, 0, 1), (0, -1, 0)))


def world(pose, names):
    row = {}
    for name, target in names.items():
        p, turn = pose[target]
        mat = AXES @ turn.to_matrix()
        q = (mat if name == 'hammer' else mat @ AXES.transposed()).to_quaternion()
        row[name] = [*(AXES @ p), q.x, q.y, q.z, q.w]
    return row


def recover(scene, names, frame, root):
    c = rig.controls()

    def controls(f):
        scene.frame_set(f)
        return ({n: (rig.at(b), rig.rotation(b)) for n, b in c.items()
                 if n in ('Pelvis', 'Chest', 'Waist', 'Look', 'Hammer', 'toe.r', 'toe.l',
                          'PoleLeg.r', 'PoleLeg.l', 'PoleArm.r', 'PoleArm.l')},
                [c['Hand.'+side]['slide'] for side in 'lr'])

    rest, grip = controls(0)
    start, slides = controls(frame)
    offset = AXES.transposed() @ Vector(root)
    for i in range(1, 41):
        u = i/40
        w = u*u*(3-2*u)
        for n, (pos, q) in start.items():
            a, b = rest[n]
            point = pos.lerp(a+offset, w)
            if n.startswith('toe'):
                step = max(0, min(1, (i-(20 if n == 'toe.l' else 0))/20))
                point = pos.lerp(a+offset, step*step*(3-2*step))
                point.z += .44*step*(1-step)
            turn = q.slerp(b, w)
            if n in ("Chest", "Look", "Waist"):
                base, goal = start["Pelvis"][1], rest["Pelvis"][1]
                turn = base.slerp(goal, w) @ (base.inverted() @ q).slerp(goal.inverted() @ b, w)
            rig.transform(c[n], point, turn)
        pose = rig.pose()
        shoulders = {sign: pose['arm.'+s][0] for s, sign in rig.SIDES.items()}
        l, r = [a+(b-a)*w for a, b in zip(slides, grip)]
        _, q = pose['hammer']
        axis = q @ Z
        guide = start['Hammer'][0]+start['Hammer'][1] @ Z*(sum(slides)/2)
        end = rest['Hammer'][0]+rest['Hammer'][1] @ Z*(sum(grip)/2)+offset
        mid = midpoint(guide.lerp(end, w), axis, (r-l)/2, shoulders)
        rig.transform(c['Hammer'], mid-axis*((r+l)/2), q)
        c['Hand.l']['slide'], c['Hand.r']['slide'] = l, r
        pose = rig.pose()
        row = world(pose, names)
        row['travel'][:3] = root
        yield row


def model(dest, row):
    # ItemGrip aligns the lower-left diagonal to +Z and the face to +X.
    # Each 45 degree voxel of the take is thus an axis-aligned item pixel.
    g = .22*16
    unit = .9375/16
    scale = 2.5/(.78*16*sqrt(2)*unit)
    px = 1/(scale*unit)
    elements = []
    for z, w, depth, color, name in take.PIXELS:
        x = g+(z-take.BUTT+w)*px/sqrt(2)
        y = g+(z-take.BUTT-w)*px/sqrt(2)
        a = px*take.UNIT*(take.SCALE if name == 'scythe_blade' else 1)/2
        b = depth*take.UNIT*px/2
        elements.append(([x-a, y-a, 8-b], [x+a, y+a, 8+b], color))
    elements.append(([g+.735*px, g-.0475*px, 8-.045*px],
                     [g+1.665*px, g+.0475*px, 8+.045*px], (.32, .23, .14)))
    display = {view+'_'+arm+'hand':dict(scale=[scale]*3)
               for view in ('firstperson', 'thirdperson') for arm in ('right', 'left')}
    boxes = []
    palette = bpy.data.images.new('scythe', width=16, height=16)
    palette.colorspace_settings.name = 'Non-Color'
    colors = list(palette.pixels)
    for i, (a, b, rgb) in enumerate(elements):
        u, v = i%16, i//16
        j = ((15-v)*16+u)*4
        colors[j:j+4] = [*rgb, 1]
        face = dict(texture='#particle', uv=[u, v, u+1, v+1])
        boxes.append({'from':a, 'to':b, 'faces':dict.fromkeys('up down north south east west'.split(), face)})
    boxes[-1]['rotation'] = dict(origin=[g, g, 8], axis='z', angle=45)
    palette.pixels = colors
    palette.filepath_raw = str(dest/'scythe.png')
    palette.save()
    write(dest/'model.json', dict(textures=dict(particle='sketch:item/scythe'), elements=boxes,
                                  display=display))
    from bake import apply
    from kit.hammer_exchange import inv, sub
    q = row['hammer'][3:]
    x, y, z = apply(q, (0, 0, 1))
    def slide(hand):
        return apply(inv(q), sub(row[hand][:3], row['hammer'][:3]))[2]/2.5
    def point(name):
        x, y, z = row[name][:3]
        return [-x/unit, y/unit, z/unit]
    write(dest/'carry.json', dict(blade=[degrees(atan2(-x, z)), degrees(atan2(y, hypot(x, z)))],
          flat=[-v if i == 0 else v for i, v in enumerate(apply(q, (1, 0, 0)))],
          hand=point('main'), hold=[slide('main'), slide('off'), 1],
          hips=[point('hips')[0], point('hips')[1]-12, point('hips')[2]],
          turn=[54, 84], lean=[14, 10], rear_foot=point('right_toe'), front_foot=point('left_toe'),
          view_hand=[.93, -.97, 1.75], view_blade=[15, 24], view_flat=[.96, 0, .26], aim=.15))


def split(dest):
    scene = bpy.context.scene
    assert scene.frame_end == 224
    scene['slop_frames'] = '{}'
    aliases, _ = setup(scene)
    names = {k:aliases.get(k, k) for k in JOINTS+list(OPTIONAL)+PROBES}
    rows = [evaluate(scene, f, names, True) for f in range(225)]
    dest.mkdir(parents=True, exist_ok=True)
    model(dest, rows[0])
    # The study has no Travel bone keys. Factor the horizontal path and
    # authored flight out of every world transform, leaving the crouch local.
    takeoff = Final()
    for f, row in enumerate(rows):
        t = takeoff.clock(f/4)
        leg, height = takeoff.leap(t)
        lift = height*max(0, 1-((leg-21.5)/6.5)**2) if 15 < t < 28 else 0
        x, _, z = row['hips'][:3]
        row['travel'][:3] = [x-rows[0]['hips'][0], lift, z]
    links = json.loads(Path(bpy.data.filepath).with_name('links.json').read_text())
    for name, start, end in [('reap', 0, 16), ('wheel', 16, 35.25), ('plant', 35.25, 56)]:
        last = int(end*4)
        part = rows[int(start*4):last+1]
        if end < 56:
            part += list(recover(scene, names, last, part[-1]['travel'][:3]))
        times = None
        if name == 'wheel':
            # Re-solve the short grip between the cached poses where the
            # wide angular changes would otherwise pull the fists off the tool.
            dense = [part[0]]
            frames = last-int(start*4)
            times = [i/8 for i in range(2*frames+1)]
            times.extend(i/4 for i in range(frames+1, len(part)))
            for i, (a, b) in enumerate(zip(part[:frames], part[1:])):
                f = int(start*4)+i
                scene.frame_set(f, subframe=.5)
                pose = rig.pose()
                c = rig.controls()
                l, r = (c['Hand.'+k]['slide'] for k in 'lr')
                pos, q = pose['hammer']
                half = (q @ Z)*((l+r)/2)
                shoulders = {sign:pose['arm.'+k][0] for k, sign in rig.SIDES.items()}
                mid = midpoint(pos+half, q @ Z, (r-l)/2, shoulders)
                rig.transform(c['Hammer'], mid-half, q)
                row = world(rig.pose(), names)
                row['travel'][:3] = [(x+y)/2 for x, y in zip(a["travel"][:3], b["travel"][:3])]
                dense.extend([row, b])
            # Only the original wheel needs subframes.
            part = dense+part[frames+1:]
        origin = part[0]['travel'][:3]
        local = [{k:[*(a-b for a, b in zip(v, origin)), *v[3:]] for k, v in r.items()} for r in part]
        spans = []
        for foot, intervals in [('right', [(0, 1.75), (8, 9), (12, 13.75), (17, 20.25), (28.25, 30), (34, 35.25),
                                           (40, 42.5), (46, 48), (48, 48.75), (48.75, 52)]),
                                ('left', [(2, 6.5), (9.5, 11), (14, 16), (16, 20.25), (30, 31.5), (34, 35.25),
                                         (38, 44)])]:
            spans.extend((foot+'_toe', a-start, min(b, end)-start, 'pivot')
                         for a, b in intervals if start <= a < end)
        markers = {'exit_'+e['after'].lower().replace(' ', '_'):e['tick']-start
                   for e in links if start < e['tick'] <= end}
        length = end-start+(10 if end < 56 else 0)
        marks = dict(entries=dict(catch=0), cosmetic=markers,
                     spans=contacts(Motion(plants=tuple(spans)), length, 0, length))
        clip = convert(local, 4, marks, shaft_grip=True, times=times)
        clip['extras']['slop_support'].update(sections(name))
        write(dest/(name+'.gltf'), clip)


if __name__ == '__main__':
    split(Path(sys.argv[-1]).resolve())
