"""Evaluate the drawings on hammer-2, measure contacts, bake the review stage."""
import json
import math
from pathlib import Path
import sys

import bpy
from mathutils import Vector

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parents[1] / 'main')]
from poses import moves
from take import rig, sample, yaw, fold, v, turn, Y, Z, CORNERS, midpoint, dummy
sys.path.insert(0, str(HERE.parents[1] / "main"))
from review import shapes, boxes, overlap

finish = '--polish' in sys.argv
second_pass = '--second' in sys.argv
if finish:
    import polish
    if second_pass:
        import second as polish
    polish.revise(moves)

out = Path(sys.argv[-1]).resolve()
out.mkdir(parents=True, exist_ok=True)
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
rig.armature(scene)
rig.geometry(scene)
bpy.context.view_layer.update()
for obj in scene.objects:
    if obj.type == "MESH" and not obj.parent and obj.dimensions.x > 25:
        obj.color = (.49, .56, .62, 1)
c = rig.controls()
target = scene.objects['Target']
for obj in list(target.children):
    bpy.data.objects.remove(obj, do_unlink=True)
dummy(target, 19)
target.animation_data_clear()
wood = list(shapes('Target'))
drum = [part for part in shapes('hammer') if part[0].z >= 1]


chain_order = ('forward', 'jump', 'crouch', 'back')


if finish:
    polish.prepare()
    polish.gloves(rig, scene)
    chain_order = polish.chain


def linked_keys(name):
    # Replace the standing key with an unbroken curve from recovery to the next load.
    if finish:
        return polish.bridge(moves, name)
    i = chain_order.index(name)
    keys = moves[name][0][:]
    if i:
        prev = moves[chain_order[i - 1]][0]
        keys[:1] = [(t - prev[-1][0], x, y - prev[-1][2], *rest)
                    for t, x, y, *rest in prev[-3:-1]]
    if i + 1 < len(chain_order):
        end, _, advance = keys[-1][:3]
        keys[-1:] = [(t + end, x, y + advance, *rest)
                     for t, x, y, *rest in moves[chain_order[i + 1]][0][1:3]]
    return keys


def solve(name, t, previous, base, chain):
    if finish and name != "sweep":
        t = polish.clock(name, t)
    keys, left, right, _ = moves[name]
    if chain:
        keys = linked_keys(name)
    if finish and name == "sprint":
        keys = [(-3, 0, -.68, *keys[0][3:]), *keys]
    x, y, h, belt, twist, bend, bank, az, el, depth, lift, slide, gap, side = sample(keys, t)
    root = base + v(x, y, 0)
    hip = root + v(0, 0, h)
    pelvis = yaw(belt)
    chest = yaw(twist) @ fold(bend) @ turn(Y, bank)
    waist = yaw((belt + twist) / 2) @ fold(.63 * bend) @ turn(Y, .38 * bank)
    look = yaw(.23 * twist) @ fold(.49 * bend) @ turn(Y, .48 * bank)
    feet = {}
    for s, sign in rig.SIDES.items():
        toe = base + v(*sample(left if sign > 0 else right, t))
        joint = pelvis @ rig.pixels(rig.RIG['leg_' + s][1][0], 0, 0)
        feet[s] = toe, joint
    # Preserve the support point, fit the pelvis between the loaded boots.
    for _ in range(12):
        for toe, joint in feet.values():
            if toe.z < .23:
                leg = hip + joint - toe
                fit = toe - joint + leg.normalized() * min(.719, max(.416, leg.length))
                hip = hip.lerp(fit, max(0, 1 - toe.z / .23)**3)
    for s, (toe, joint) in feet.items():
        sign = rig.SIDES[s]
        leg = toe - hip - joint
        toe = hip + joint + leg.normalized() * min(.719, max(.416, leg.length))
        rig.transform(c['toe.' + s], toe)
        c['Leg.' + s]['pivot'] = 2
        spread = .52 + .42 * min(1, max(0, min(t - 4, 21 - t) / 3)) if name in ("jump", "crouch") else .52
        rig.transform(c['PoleLeg.' + s], hip + yaw(.55 * belt) @ v(sign * spread, 1, .08))
        rig.transform(c['PoleArm.' + s], hip + chest @ v(sign * .91, -.35, .05))
    rig.transform(c['Travel'], root)
    rig.transform(c['Pelvis'], hip - root, pelvis)
    for n, q in [('Chest', chest), ('Waist', waist), ('Look', look)]:
        c[n].rotation_euler = q.to_euler()
    neck = hip - rig.pixels(*rig.down(*map(rig.file_turn, (chest, waist, pelvis))))
    shoulders = {s: neck + chest @ rig.pixels(5 * s, 2, 0) for s in (-1, 1)}
    guide = neck + chest @ rig.pixels(0, 2, 0) + yaw(twist) @ v(side, depth, lift)
    # Parallel transport only. Raise the shaft as its lowest corner meets the floor.

    if finish and (not second_pass or name == "sweep"):
        pull = sample([(0, 0), (3, 1), (23, 1), (30, .45)], t)[0]
        guide = guide.lerp(neck + chest @ v(side, .53, -.06 + lift * .5), pull * .86)
    if finish and not second_pass and name == "sprint":
        slide = min(slide, sample([(12, 1), (13, -.03), (13.8, -.34), (15.25, -.32), (16.5, .08), (18, 1)], t)[0])
    slide0 = slide
    for _ in range(18):
        axis = yaw(az) @ fold(90 - el) @ Z
        q = (previous @ Z).rotation_difference(axis) @ previous
        if finish:
            mid, slide = polish.grip(axis, guide, shoulders, gap, slide0, chest, neck, hip, waist, look, pelvis, name, t)
        else:
            mid = midpoint(guide, axis, gap / 2, shoulders, False)
        origin = mid + axis * (gap / 2 - slide)
        low = origin.z + min((q @ p).z for p in CORNERS)
        if second_pass and name == "crouch" and 10 < t < 17 and low < 0:
            origin.z -= low
            break
        if low >= -.0001:
            break
        limit = 1.01 if el < -55 else slide0 + (1.01 - slide0) * min(1, max(0, (-el - 18) / 37))
        if name == "jump" and lift < -.1 and t < 13 and slide < limit - .0001:
            slide += min(limit - slide, -low / max(.4, -axis.z))
            continue
        el += (-low) * 31 * (-1 if name == 'back' and el > 90 else 1)
        if name != "back":
            el = min(el, 65)
    rig.transform(c['Hammer'], origin, q)
    c['Hand.r']['slide'] = slide
    c['Hand.l']['slide'] = slide - gap
    row = {n: [*p, *r] for n, (p, r) in rig.pose().items()}
    if finish:
        polish.hands(row, name, t, chain)
    return row, q


def take(name, base, prev, chain):
    keys, _, _, (a, b) = moves[name]
    end = int(keys[-1][0])
    start = base + v(0, 4 if name in ('sprintjump', 'sprint') else 2.5, 0)
    blocks = boxes([*start, 1, 0, 0, 0], wood)
    rows = []
    hit = None
    for i in range(4 * end + 1):
        t = i / 4
        row, prev = solve(name, t, prev, base, chain)
        if hit is None and any(overlap(p, k) for p in boxes(row['hammer'], drum) for k in blocks):
            hit = t
        rows.append(dict(frame=i, tracks=row))
    if finish:
        clashes = [(r['frame'] / 4, k) for r in rows for k in polish.collisions(r['tracks'])]
        assert not clashes, (name, clashes)
    if '--probe' not in sys.argv:
        assert hit is not None and (chain or 9 <= hit <= 14), name
    print(name, 'hit', hit, 'keys', len(keys))
    if '--probe' in sys.argv and not finish:
        for j in range(0, len(rows), 4):
            def pos(i): return Vector(rows[max(0, min(i, 4 * end))]['tracks']['centre'][:3])
            print('%2d %4.1f %5.2f %5.2f %5.2f' % (j / 4, (pos(j + 2) - pos(j - 2)).length * 20, *pos(j)))
    push = keys[-1][2] if chain and name != 'back' else (1.6 if name in ('sprintjump', 'sprint') else 1.05)
    bank = {'left': -23, 'right': 24, 'sprintjump': -35, 'sprint': -35}.get(name, 4)
    shove = v(0, push, 0)
    if finish and chain:
        shove = v(*keys[-1][1:3], 0)
        if name == 'sprint':
            shove.y += 1.5
        if name == 'sweep':
            shove = v(0, 1, 0)
    for r in rows:
        u = r['frame'] / 4 - (hit or end)
        d, z, p, k = sample([(0, 0, 0, 0, 0), (2, .47, .14, 32, bank), (5, .92, .045, 18, bank * .44),
                             (7, 1, 0, -5, 0), (11, 1, 0, 0, 0)], u)
        r['tracks']['Target'] = [*(start + shove * d + v(0, 0, z)), *(fold(p) @ turn(Y, k))]
    if not chain:
        folder = out / name
        folder.mkdir(exist_ok=True)
        marks = dict(tool='centre', mass='centre', ends=[[0, 0], [end, end]], first_contact_by=14,
                     swings=[dict(name=name, start=a, contact=hit, end=b)])
        if finish:
            link = dict(start=rows[0]['tracks'], end=rows[-1]['tracks'], follow_from=end - 5, through=end,
                        pose='running' if name == 'sprint' else 'carry',
                        exit="carry" if name == "sprint" or second_pass else 'low right')
            (folder / 'links.json').write_text(json.dumps(link, indent=2))
        (folder / 'world.json').write_text(json.dumps(rows))
        (folder / 'marks.json').write_text(json.dumps(marks, indent=2))
    return [r['tracks'] for r in rows], prev


startq = yaw(-171) @ fold(94) @ yaw(96)
frames = []
index = {}
for name in moves:
    index[name] = [len(frames), [int(4 * p[0]) for p in moves[name][0]]]
    frames.extend(take(name, Vector(), startq, False)[0][:-1])
if '--probe' not in sys.argv:
    if finish:
        polish.sweep(moves, Path(sys.argv[sys.argv.index("--sweep") + 1]))
    base = Vector()
    prev = startq
    index['chain'] = [len(frames), []]
    for name in chain_order:
        index['chain'][1].append(len(frames) - index['chain'][0])
        segment, prev = take(name, base, prev, True)
        base += v(*moves[name][0][-1][1:3], 0)
        frames.extend(segment[:-1])
    index['chain'][1].append(len(frames) - index['chain'][0])
    (out / 'index.json').write_text(json.dumps(index))
    # The ring follows the later contact with the floor.
    wave = rig.node('Quake')
    for j in range(32):
        q = yaw(j * 360 / 32)
        piece = rig.box(wave, q @ v(0, 1, 0), (.17, .033, .025), rig.TRIM)
        piece.rotation_quaternion = q
    for frame in [index['crouch'][0] + 46, index['chain'][0] + index['chain'][1][4 if finish else 2] + 46]:
        wave.location = Vector(frames[frame]['centre'][:2] + [.03])
        for delta, size in [(-1, 0), (0, .42), (7, 1.62), (18, 3.2 if second_pass else 2.75), (19, 0)]:
            wave.scale = (size,) * 3
            for prop in ('location', 'scale'):
                wave.keyframe_insert(prop, frame=frame + delta)
    for curve in wave.animation_data.action.fcurves:
        for k in curve.keyframe_points:
            k.interpolation = 'LINEAR'
    bpy.data.objects.remove(scene.objects['Controls'], do_unlink=True)
    scene.frame_start, scene.frame_end = 0, len(frames) - 1
    scene.render.fps = 80
    scene.render.engine = 'BLENDER_WORKBENCH'
    scene.display.shading.color_type = 'OBJECT'
    scene.display.shading.show_cavity = True
    scene.display.shading.cavity_type = 'SCREEN'
    scene.display.render_aa = 'FXAA'
    scene.world = bpy.data.worlds.new('Studio')
    scene.world.color = (.29, .34, .41)
    scene.render.resolution_x, scene.render.resolution_y = 800, 600
    scene.render.resolution_percentage = 100
    scene.render.image_settings.compression = 12
    for name, (start, keys) in index.items():
        scene.timeline_markers.new(name, frame=start)
    for name in frames[0]:
        obj = scene.objects[name]
        obj.animation_data_clear()
        obj.animation_data_create().action = action = bpy.data.actions.new(name)
        for i in range(1, len(frames)):
            p, q = frames[i - 1][name], frames[i][name]
            if sum(a * b for a, b in zip(p[3:], q[3:])) < 0:
                q[3:] = [-x for x in q[3:]]
        for n in range(7):
            curve = action.fcurves.new('location' if n < 3 else 'rotation_quaternion',
                                       index=n if n < 3 else n - 3)
            points = curve.keyframe_points
            points.add(len(frames))
            points.foreach_set('co', [v for i, row in enumerate(frames) for v in (i, row[name][n])])
            for p in points:
                p.interpolation = 'LINEAR'
            curve.update()
    over = rig.node('Over', data=bpy.data.cameras.new('Over'))
    scene.camera = over
    over.parent = scene.objects['root']
    over.location = (-3, 3.1, 3.12)
    over.rotation_quaternion = (Vector((0, -5, 1.62)) - over.location).to_track_quat('-Z', 'Y')
    over.data.sensor_fit = 'VERTICAL'
    over.data.angle = math.radians(74)
    over.data.shift_y, over.data.shift_x = -.115, -.08
    side = scene.objects['Side']
    side.data.type = 'ORTHO'
    side.data.ortho_scale = 8.6
    side.rotation_quaternion = Vector((7, 0, -.6)).to_track_quat('-Z', 'Y')
    side.location = (-7, -1.22, 2.23)
    for frame, depth, height in [(0, 1.22, 2.23), (index["jump"][0], 1.22, 2.81) if not finish else (index["crouch"][0], 1.22, 2.23),
                                 (index["sprint" if finish else "sprintjump"][0], 2.12, 2.23), (index["chain"][0], 1.22, 2.23)]:
        side.location.z = height
        side.location.y = -depth
        side.keyframe_insert("location", frame=frame)
    for curve in side.animation_data.action.fcurves:
        for key in curve.keyframe_points:
            key.interpolation = "CONSTANT"
    scene.frame_set(0)
    bpy.context.preferences.filepaths.save_version = 0
    bpy.ops.wm.save_as_mainfile(filepath=str(out / 'master.blend'), compress=True)
