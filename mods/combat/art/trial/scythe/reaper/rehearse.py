"""Bake the Reaper take on the trial rig in Blender."""
import json
from math import hypot, radians, tan, degrees, atan2
from pathlib import Path
import sys

import bpy
from mathutils import Vector

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE), str(HERE.parent/'main')]
from poses import moves, targets, beats, pins, links, timing, staging, stage_clock, spacing, playback
import take
import weight
from take import CENTRE, POINT, Y, Z, fold, midpoint, rig, sample, stage, turn, v, yaw


def carry():
    angles = {'l':[], 'r':[]}
    for i in range(5):
        take.draw(i/4,angles)
    poles = {k:[sum((5-abs(j))*a[max(0,j)] for j in range(-4,5))/25] for k,a in angles.items()}
    return poles


def draw(name, rows, t, poles, shaft=None, load=0, level=None, tick=None):
    body, left, right = rows
    x, y, h, belt, ribs, bend, bank, gaze, az, el, roll, lift, grip = sample(body, t)
    arc = 0
    if shaft is not None:
        az, el, roll = sample(body, shaft)[8:11]
        h -= load
        if name == "jump":
            # Choke up and bring the edge around while the legs are still rising.
            arc = sample([(3,0),(6,33),(7,35),(9,1),(10,0)],t)[0] * (1 if level == "A" else 1.28)
            az += arc
            grip += sample([(3,0),(6,.43),(8,.36),(10.8,0)],t)[0]
    # Lift the blade slightly on the return to carry.
    el += sample([(body[-1][0]-4,0),(body[-1][0]-1.8,6),(body[-1][0],0)],t)[0]
    if name == "jump":
        release = [(13.6,19),(14,20)] if tick is None else [(14,15),(14.6,20)]
        el += sample([(13,0),*release,(16,4),(18,0)],t)[0]
    if tick is not None and name == "jump":
        roll += sample([(2,0),(5,-38),(7.75,-63),(8.5,-54),(9.5,-10),(11,0)],tick)[0]
    hip = v(x, y, h)
    # Keep the line of action independent of the twist across the shoulders.
    lean = turn(Vector((bend, bank, 0)).normalized(), hypot(bend, bank))
    # Meet the main drawing at rest, then lean into the attack line.
    settle = 3
    blend = sample([(0,0),(3,1),(body[-1][0]-settle,1),(body[-1][0],0)],t)[0]
    pelvis = yaw(belt)
    chest = lean @ yaw(ribs)
    waist = turn(Vector((bend, bank, 0)).normalized(), 1.23*hypot(bend, bank)) @ yaw((belt+ribs)/2)
    tuck = sample([(0,0),(4,1),(15,1),(19,0)], t)[0] if name == "crouch" else 0
    look = rig.I.slerp(lean, .35+.23*tuck) @ yaw(gaze) @ fold(6)
    chest = (yaw(ribs) @ fold(bend) @ turn(Y,bank)).slerp(chest,blend)
    waist = (yaw((belt+ribs)/2) @ fold(.72*bend) @ turn(Y,.67*bank)).slerp(waist,blend)
    look = (yaw(gaze) @ fold(6+.34*bend) @ turn(Y,.12*bank)).slerp(look,blend)
    # Open the shoulders to the staff, keeping the deeper fold in the waist.
    across = yaw(az+90) @ v(0,1,0)
    pitch = across.dot(v(bank,bend,0))
    wind = sample(body,(t if shaft is None else shaft+.22*(t-shaft))+.24)[8]-az
    if name == "back":
        wind += sample([(17,0),(19,2),(21,-2),(25,0)],t)[0]
    wind += arc
    frame = yaw(az+90+wind) @ turn(Y, el*.68) @ fold(.58*pitch)
    chest = chest.slerp(frame, blend)
    look = look.slerp(yaw(gaze) @ fold(5), blend*.68)
    if name == "jump":
        arch = sample([(4,0),(7,1),(9.5,0)],t)[0]
        look = fold(-42*arch) @ look
        chest = fold(-6*arch) @ chest
    if name == "sprint":
        skid = sample([(6,0),(8,1),(11,1),(14,0)],t)[0]
        look = turn(Y,-8*skid) @ fold(-18*skid) @ look
        chest = fold(-4*skid) @ chest
    # Throw the rib cage across the supporting leg.
    accents = {
        'forward': [(4,0),(6.7,.83),(7.3,.5),(8.3,0),(9,.15),(10,.55),(13,0)],
        'back': [(10,0),(14,.06),(18,.15),(21,0)],
        'crouch': [(4,0),(7,.51),(10,.27),(13,0)],
        'jump': [(10,0),(12,.65),(13,.98),(16,0)],
        'sprint': [(5,0),(8,.38),(11,.42),(14,0)],
    }
    accent = sample(accents[name],t)[0]
    waist = waist.slerp(turn(Vector((bend,bank,0)).normalized(),122) @ yaw((belt+ribs)/2),accent)
    if name != "sprint":
        chest = chest @ fold(accent*pitch*(.63 if name=="crouch" else (.62 if name=="jump" else .39)))
    else:
        chest = chest.slerp(lean @ yaw(az+90),accent)
    look = look.slerp((lean.inverted() if name == "jump" else lean) @ yaw(gaze),.23*accent)
    c = rig.controls()
    toes = dict(l=v(*sample(left, t)), r=v(*sample(right, t)))
    offsets = {s:pelvis @ rig.pixels(rig.RIG['leg_'+s][1][0], 0, 0) for s in toes}
    for _ in range(8):
        for s, toe in toes.items():
            d = hip+offsets[s]-toe
            hip += d.normalized()*(max(.47, min(.735, d.length))-d.length)
    rig.transform(c['Pelvis'], hip, pelvis)
    for bone, q in [('Chest', chest), ('Waist', waist), ('Look', look)]:
        c[bone].rotation_euler = q.to_euler('XYZ', c[bone].rotation_euler)
    neck = hip-rig.pixels(*rig.down(*map(rig.file_turn, (chest, waist, pelvis))))
    shoulders = {s:neck+chest @ rig.pixels(5*s, 2, 0) for s in (-1, 1)}
    q = yaw(az) @ fold(90-el) @ yaw(roll-90)
    axis = q @ Z
    guide = (shoulders[-1]+shoulders[1])/2+yaw(ribs) @ v(0, .35+.34*blend, lift)
    centre = (shoulders[-1]+shoulders[1])/2
    normal = chest @ v(0,1,0)
    push = (normal-axis*axis.dot(normal)).normalized()*.51+Z*(lift*.14)
    if name == 'crouch':
        push.z += sample([(2,0),(5,.18),(9,0),(12,-.01),(16,-.03),(18,0)], t)[0]
    if name == 'jump':
        push.z -= sample([(4,0),(7,.13),(10,.11),(12,0)],t)[0]
    push.z += accent*(.13 if name=="sprint" else .025)
    if name == 'forward':
        push.z += sample([(6,0),(8,.14),(9,.16),(10,0),(11,0)],t)[0]
    if name == 'crouch':
        push.z += sample([(3,0),(5,0),(7,-.06),(9,0)],t)[0]
    guide = guide.lerp(centre+push, blend)
    wide = name != "back"
    span = .20+(.065 if wide else -.01)*blend
    mid = midpoint(guide, axis, span, shoulders)
    origin = mid-axis*(grip+span)
    if name == "jump":
        pin = sample([(11,0),(12,1),(13,1),(15 if tick is not None else 14,0)], t)[0]
        origin = origin.lerp(v(.283,3.21,.064)-q @ POINT, pin)
        origin = midpoint(origin+axis*(grip+span), axis, span, shoulders)-axis*(grip+span)
    rig.transform(c['Hammer'], origin, q)
    for hand, sign in rig.SIDES.items():
        c['Hand.'+hand]['slide'] = grip+span*(1-sign)
        line = (origin+axis*(grip+span*(1-sign))-shoulders[sign]).normalized()
        home = turn(line,poles[hand][0]) @ (chest @ v(.35*sign,-.35,-1))
        flare = .28 if wide else .12
        if shaft is not None and name == "back" and hand == "l":
            flare += sample([(1,0),(3,-.28),(5,0)],t)[0]
        if name == "crouch" and hand == "r":
            flare += sample([(4,0),(5,.23),(7,.23),(9,0)],t)[0]
        pole = home.lerp(chest @ v(flare*sign,-.26,-1),blend)
        if tick is not None:
            # A stable bend plane even when the old pole crosses the reach line.
            plane = line.cross(axis).normalized()
            projected = (pole-line*pole.dot(line)).normalized()
            guide = {"crouch": .32, "jump": .98}.get(name, .77)
            pole = projected.lerp(plane,guide*blend).normalized()
        rig.transform(c['PoleArm.'+hand], shoulders[sign]+pole)
        rig.transform(c['PoleLeg.'+hand], hip+pelvis @ v(.53*sign, 1, .28))
        c['Leg.'+hand]['pivot'] = 2
        rig.transform(c['toe.'+hand], toes[hand])
    # Roll the boots onto the lowest corner as the knee swings out.
    for side, toe in toes.items():
        start = hip+offsets[side]
        goal = toe.copy()
        pole = c['PoleLeg.'+side]
        default = rig.at(pole)-start
        for _ in range(30):
            axis = (goal-start).normalized()
            if name == "sprint":
                default.z = sample([(0,.28),(3,.08),(4,.08),(6,.28),(13,.28),(15,.07),(20,.07),(22,.28)],t)[0]
            if name == "forward":
                default.z = sample([(4,.28),(6,0),(10,0),(11.5,.28)],t)[0]
            right = default.cross(axis).normalized()
            local = pelvis.inverted() @ right
            angle = degrees(atan2(local.y,local.x))
            if abs(angle)>68:
                right = yaw(belt+max(-68,min(68,angle))) @ v(1,0,0)
                right.z = -right.dot(axis)/min(-.02,axis.z)
                right.normalize()
            rig.transform(pole,start+axis.cross(right))
            _, boot, sole = rig.limb(c, 'Leg.'+side, start, goal, 0, -2)
            low = min((sole+boot @ rig.pixels(i, h, j)).z
                      for i in (-2,2) for j in (-2,2) for h in (-4,0))
            if abs(toe.z+.0006-low)<.00001:
                break
            goal.z += .72*(toe.z+.0006-low)
        rig.transform(c['toe.'+side],goal)
    if tick is not None:
        # Centre each closed fist on its socket. Roll the sleeve with the
        # forearm, letting the fingers square to the haft outside carry.
        arms = rig.pose()
        for hand in rig.SIDES:
            lower = arms['elbow.'+hand][1]
            local = lower.inverted() @ (q @ Z)
            align = Vector((-1,0,0)).rotation_difference(local)
            c['Wrist.'+hand].rotation_euler = rig.I.slerp(align,blend).to_euler()
    if not t:
        take.draw(0, {}, poles)
    return rig.pose()


def gloves(scene):
    """Closed gauntlets on the existing fist centres. The studded grip
    reaches .159 from the shaft, beyond the stock .073 palm half-depth."""
    for side, sign in rig.SIDES.items():
        parent = scene.objects['wrist.'+side]
        def band(x, width, radius, colour):
            r, b = radius, radius*.57
            ring = [(r,b),(b,r),(-b,r),(-r,b),(-r,-b),(-b,-r),(b,-r),(r,-b)]
            points = [(x+u,y,z) for u in (-width/2,width/2) for y,z in ring]
            faces = [(j,(j+1)%8,8+(j+1)%8,8+j) for j in range(8)]
            mesh = bpy.data.meshes.new('Grip')
            mesh.from_pydata(points, [], [*faces,tuple(reversed(range(8))),tuple(range(8,16))])
            obj = bpy.data.objects.new('Glove',mesh)
            scene.collection.objects.link(obj)
            obj.parent = parent
            obj.color = (*colour,1)
        band(0,.232,.161,rig.DARK)
        for i in range(4):
            x = (i-1.5)*.056
            band(x,.051,.166,(.075,.093,.128))
            rig.box(parent,(x,sign*.166,-.011),(.05,.023,.123),rig.IRON)
        rig.box(parent,(sign*.065,-sign*.121,-.096),(.093,.111,.126),rig.IRON)
        rig.box(parent,(sign*.024,-sign*.092,-.149),(.124,.092,.065),rig.DARK)


def bake(root, name, rows, preview):
    body = rows[0]
    keys = playback[name]
    end, original_end = keys[-1]
    # Continue the first and last slopes so the interpolation adds no hold.
    rate = [(-keys[1][0], -keys[1][1]), *keys,
            (2*end-keys[-2][0], 2*original_end-keys[-2][1])]
    source = [sample(rate, f/4)[0] for f in range(end*4+1)]
    level = root.name if mode == 'weight' else None
    final = mode == 'final'
    if final:
        level = 'B'
    contact_limit = 10
    def screen(t):
        return t
    if level:
        rows = weight.prepare(name, rows)
        schedule = weight.paths[level][name]
        if final and name == 'jump':
            schedule = schedule[:-2]+[(13.5,11.1),(14,11.43),(15.5,12.9),(16.5,13.99),(17.5,15.42),(18.5,16.89),(19.5,18.86),(20,19.7),(21,21)]
        if final and name == 'back':
            rows = weight.brace(rows)
        end = schedule[-1][0]
        contact_limit = 12 if level == 'A' else 14
        def screen(t):
            return round(4*weight.curve([(b,a) for a,b in schedule],t))/4
        clocks = [weight.clocks(level,name,f/4,schedule,final) for f in range(end*4+1)]
        source = [sample(rate,u)[0] for u,_,_ in clocks]
    folder = root/name
    folder.mkdir(parents=True, exist_ok=True)
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.world = bpy.data.worlds.new('Studio')
    scene.world.color = (.29, .34, .41)
    scene.view_settings.view_transform = 'Standard'
    scene.view_settings.exposure = .6
    scene.render.fps = 80
    scene.frame_start, scene.frame_end = 0, end*4
    scene.render.engine = 'BLENDER_WORKBENCH'
    scene.display.shading.color_type = 'OBJECT'
    scene.display.shading.show_shadows = True
    scene.display.shading.shadow_intensity = .22
    scene.display.render_aa = 'FXAA'
    scene.render.resolution_percentage = 100
    scene.render.image_settings.compression = 10
    controls = rig.armature(scene)
    target, _ = stage(scene)
    if final:
        gloves(scene)
    over = scene.camera = scene.objects['Over']
    eye = v(-3, -3.1, 1.62+1.5)
    over.location = eye
    over.rotation_quaternion = (v(0,5,1.62)-eye).to_track_quat('-Z','Y')
    over.data.sensor_fit = 'VERTICAL'
    over.data.lens = over.data.sensor_height / (2 * tan(radians(35)))
    scene.render.resolution_x, scene.render.resolution_y = 896, 504
    side = scene.objects["Side"]
    if name == "jump":
        side.data.lens = 25
        side.location.z += .4
    if name == "sprint":
        side.location = (6.4, 1.6, 3.1)
        side.rotation_quaternion = (v(0,.6,1.2)-side.location).to_track_quat("-Z","Y")
    eyes = {k:scene.objects[k].location.copy() for k in ('Side', 'Over')}
    ticks = [min(range(end+1), key=lambda i: abs(source[4*i]-r[0])) for r in body]
    for tick in ticks:
        scene.timeline_markers.new(str(tick), frame=4*tick)
    poles = carry()
    world = []
    link, foot = links[name]
    link = screen(link)
    clock = [(-1, -.45), *[(i, i+dt) for i,dt in enumerate(spacing[name])],
             (original_end+1,original_end+.85)]
    for f, beat in enumerate(source):
        t, = sample(clock, beat)
        t += sample(timing.get(name, [(0,0),(end,0)]),t)[0]
        shaft, load = None, 0
        if level:
            _, tool, load = clocks[f]
            shaft = sample(clock,sample(rate,tool)[0])[0]
            shaft += sample(timing[name],shaft)[0]
        solved = draw(name, rows, t, poles, shaft, load, level, f/4 if final else None)
        base, rotation = solved['hammer']
        tracks = {k:[*solved[k][0], *solved[k][1]]
                  for k in ('hips', 'chest', 'head', 'toe.l', 'toe.r')}
        for k, offset in [('butt', Vector()), ('tip', POINT), ('centre', CENTRE)]:
            tracks[k] = [*(base+rotation @ offset), *rotation]
        world.append(dict(tracks=tracks))
        if f == 4*link:
            grips = {hand:round((solved['socket.'+side][0]-base).length,4)
                     for hand,side in [('left','l'), ('right','r')]}
            side = 'left' if tracks['centre'][0]>tracks['hips'][0] else 'right'
            transition = dict(tick=link, hands_from_butt=grips, blade_side=side, weight=foot,
                              pose=tracks)
        if preview:
            continue
        rig.display(solved)
        camera_tick = beat + sample(stage_clock[name], beat)[0]
        x, y, z, spin, bank = sample(targets[name], camera_tick)
        target.location = v(x, y, z)
        target.rotation_quaternion = turn(Y, bank) @ yaw(spin)
        follow = sum((v(*sample(staging[name], camera_tick+i)[:2], 0) for i in range(-3, 4)), Vector())/7
        for k, eye in eyes.items():
            cam = scene.objects[k]
            cam.location = eye+follow
            cam.keyframe_insert('location', frame=f)
        for k in [*solved, 'Target']:
            obj = scene.objects[k]
            obj.keyframe_insert('location', frame=f)
            obj.keyframe_insert('rotation_quaternion', frame=f)
    before, after = [Vector(world[int(i)]['tracks']['hips'][:2]) for i in (4*link-2,4*link+2)]
    velocity = (after-before)*20
    transition.update(travel_speed=round(velocity.length,4), velocity_xy=list(velocity))
    (folder/'links.json').write_text(json.dumps(transition,indent=2)+'\n')
    (folder/'world.json').write_text(json.dumps(world))
    (folder/'ticks.json').write_text(json.dumps(ticks))
    swings = [dict(name=k, start=screen(a), contact=screen(t), end=screen(b)) for k,a,t,b in beats[name]]
    if level and name == 'jump':
        swings[0]["start"] = 6.5 if level == "A" else 5.75
    # The brace changes reach. Use first mesh contact on the new stance.
    if level and name == "back":
        swings[0]["contact"] += .25
    marks = dict(first_contact_by=contact_limit, tool="centre", mass="centre", swings=swings, handovers=[],
                 ends=[[0,0],[end,end]], pins=[[screen(a),screen(b)] for a,b in pins.get(name, [])])
    (folder/"marks.json").write_text(json.dumps(marks, indent=2))
    if not preview:
        controls.hide_set(True)
        scene.frame_set(0)
        bpy.context.preferences.filepaths.save_version = 0
        bpy.ops.wm.save_as_mainfile(filepath=str(folder/(name+'.blend')))


root, mode, *names = sys.argv[sys.argv.index('--')+1:]
for name in names or moves:
    bake(Path(root).resolve(), name, moves[name], mode == 'preview')

paths = {k: Path(root)/k/'links.json' for k in moves}
catalog = {k:json.loads(p.read_text()) for k,p in paths.items() if p.exists()}
(Path(root)/'links.json').write_text(json.dumps(catalog,indent=2)+'\n')
