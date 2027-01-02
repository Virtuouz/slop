"""Pose the hammer-2 rig from the numbers in moves.py. Blender 4.3.2.

blender -b --factory-startup --python-exit-code 1 -P pose.py -- OUT MODE
MODE: sheet (pictures and track.json, no keys) or bake (keyed scene, cache, world bake, master.blend)
Ticks are game ticks, four 80 Hz frames each. Fighter space is left, forward, up.
"""
import sys, math, json, shutil, os
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[4]))
from hammer_rig import *
from math import radians as rad

args = sys.argv[sys.argv.index('--')+1:]
out, mode = args[0], (args[1] if len(args) > 1 else 'sheet')
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import moves as M

folder = Path(out).resolve()
folder.mkdir(parents=True)
for name in ('pose.py', 'moves.py'):
    shutil.copyfile(HERE/name, folder/name)
bpy.ops.wm.read_factory_settings(use_empty=True)
s = bpy.context.scene
s.render.fps = 80
s.frame_start = 0
s.render.engine = "BLENDER_WORKBENCH"
s.display.shading.color_type = "OBJECT"
s.display.shading.light = "STUDIO"
s.display.render_aa = "FXAA"
s.world = bpy.data.worlds.new("Studio")
s.world.color = (.085, .11, .15)
s["slop_rig"] = SCHEMA
obj = armature(s)
c = controls()
END = M.END
s.frame_end = round(END*4)
SPAN = M.SPAN


def zq(a): return Quaternion((0, 0, 1), rad(a))
def xq(a): return Quaternion((1, 0, 0), rad(a))
def yq(a): return Quaternion((0, 1, 0), rad(a))
def v(x, y, z): return Vector((x, -y, z))


CORNERS = [Vector((u*BASE*j/2, (offset+w*k/2)*BASE, a*BASE+SPAN))
           for a0, b, w, u, _, offset in HAMMER.parts for a in (a0, b) for j in (-1, 1) for k in (-1, 1)]


def frame_q(axis, hint):
    y = hint-axis*hint.dot(axis)
    if y.length < 1e-4:
        y = state['q'] @ Vector((0, 1, 0))
        y = y-axis*y.dot(axis)
    y.normalize()
    return Matrix((y.cross(axis), y, axis)).transposed().to_quaternion()


state = {'q': Quaternion()}


def figure(t):
    x, y, h, belt, pitch, twist, fold, bank, look = M.body(t)
    rz, ry = M.root(t)
    root = v(0, rz, ry)
    hip = v(x, y, h)
    pelvis = zq(belt) @ xq(pitch)
    chest = zq(twist) @ xq(fold) @ yq(bank)
    waist = zq((belt+twist)/2) @ xq(pitch+(fold-pitch)*.5)
    return dict(root=root, hip=hip, pelvis=pelvis, chest=chest, waist=waist, twist=twist, look=look)


def neck_of(b):
    return b['root']+b['hip']-pixels(*down(*map(file_turn, (b['chest'], b['waist'], b['pelvis']))))


def shoulders(b, axis):
    neck = neck_of(b)
    return [neck+b['chest'] @ pixels(sign*5, 2, 0)+axis*sign*SPAN for sign in (-1, 1)]


def reach_mid(mid, b, axis):
    """Pull the grip inside both arms' reach."""
    for _ in range(60):
        moved = 0
        for centre in shoulders(b, axis):
            vec = mid-centre
            new = centre+vec.normalized()*min(M.FAR, max(M.NEAR, vec.length))
            moved += (new-mid).length
            mid = new
        if moved < 1e-7:
            break
    return mid


def reach_body(mid, b, axis, weight):
    """Hang the body from the grip: move the hips until both arms reach."""
    for _ in range(60):
        moved = 0
        for centre in shoulders(b, axis):
            vec = mid-centre
            want = centre+vec.normalized()*min(M.FAR, max(M.NEAR, vec.length))
            b['hip'] = b['hip']+(mid-want)*weight
            moved += (mid-want).length
        if moved < 1e-7:
            break


def weapon(t, b):
    h = M.hammer(t, RADIUS)
    a, bt = rad(h['alpha']), rad(h['beta'])
    axis = v(math.sin(bt), math.cos(bt)*math.cos(a), math.cos(bt)*math.sin(a))
    q = frame_q(axis, v(*h['face']))
    neck = neck_of(b)
    free = neck+b['chest'] @ v(*h['hands'])
    w = h['pin']
    before = b['hip'].copy()
    if w >= 1:
        mid = v(*h['spot'])-q @ (PATCH[h['patch']]+Vector((0, 0, SPAN+h['grip'])))
        reach_body(mid, b, axis, 1)
    else:
        if w > 0:
            free = free.lerp(v(*h['spot'])-q @ (PATCH[h['patch']]+Vector((0, 0, SPAN+h['grip']))), w)
        mid = reach_mid(free, b, axis)
        # Nothing goes into the floor.
        low = mid.z+min((q @ (p+Vector((0, 0, h['grip'])))).z for p in CORNERS)
        if low < M.FLOOR:
            mid.z += M.FLOOR-low
            reach_body(mid, b, axis, 1)
    # Let the rim go as the handle dips, before it pulls the knees into the floor.
    if M.LAND+5 < t <= M.LAND+7:
        u = (t-M.LAND-5)/2
        b['hip'] = b['hip'].lerp(before, u*u*(3-2*u))
        mid = reach_mid(mid, b, axis)
    state['nudge'] = b['hip']-before
    state['q'] = q
    return mid, axis, q, h


def solve(t):
    b = figure(t)
    mid, axis, q, h = weapon(t, b)
    root, pelvis, chest = b['root'], b['pelvis'], b['chest']
    hips = root+b['hip']
    feet = {}
    for side, sign in SIDES.items():
        joint = hips+pelvis @ pixels(RIG["leg_"+side][1][0], 0, 0)
        feet[side] = M.foot(side, t, lambda p: v(*p), lambda sw, sp, ln, joint=joint, sign=sign: joint+pelvis @ (
            v(sign*math.sin(rad(sp)), math.sin(rad(sw))*math.cos(rad(sp)), -math.cos(rad(sw))*math.cos(rad(sp)))*ln))
        transform(c['toe.'+side], feet[side])
        c['Leg.'+side]['pivot'] = 2
        kx, ky, kz = M.knee(side, t)
        transform(c['PoleLeg.'+side], joint+pelvis @ v(sign*kx, ky, kz))
        ex, ey, ez = M.elbow(side, t)
        transform(c['PoleArm.'+side], neck_of(b)+chest @ v(sign*ex, ey, ez))
    transform(c['Travel'], root)
    transform(c['Pelvis'], b['hip'], pelvis)
    for name, turn in [('Waist', b['waist']), ('Chest', chest), ('Look', zq(b['twist']*.5) @ xq(b['look']))]:
        c[name].rotation_euler = turn.to_euler('XYZ', c[name].rotation_euler)
    c['Hand.r']['slide'] = -h['grip']
    c['Hand.l']['slide'] = -h['grip']-2*SPAN
    transform(c['Hammer'], mid+axis*(SPAN+h['grip']), q)
    return dict(root=root, mid=mid, axis=axis, q=q, hips=hips, feet=feet, neck=neck_of(b))


KEYED = ['Hammer', 'Pelvis', 'Travel', 'toe.r', 'toe.l', 'PoleArm.r', 'PoleArm.l', 'PoleLeg.r',
         'PoleLeg.l', 'Chest', 'Waist', 'Look']
K = float(os.getenv('SCALE', '1'))
W, H = round(480*K), round(270*K)
LENS = 18/(math.tan(rad(30))*W/H)  # the stand films at 60 degrees


def cameras():
    for cam, eye, aim, parent in M.CAMERAS:
        o = s.objects.get(cam)
        if o is None:
            o = node(cam, data=bpy.data.cameras.new(cam))
        o.parent = s.objects['root'] if parent else None
        o.location = v(*eye)
        o.rotation_quaternion = (v(*aim)-o.location).to_track_quat('-Z', 'Y')
        o.data.lens = LENS
        o.data.clip_end = 200


def stage_target(t):
    for name, rows in M.TARGETS.items():
        o = s.objects.get(name)
        if o is None:
            o = node(name)
            o.rotation_mode = 'XYZ'
            box(o, (0, 0, .975), (.60, .60, 1.95), (.32, .16, .115))
            box(o, (0, 0, 1.45), (.61, .61, .14), TRIM)
        x, y, z, tilt = M.track(t, rows)
        o.location = v(x, y, z)
        o.rotation_euler = (rad(tilt), 0, 0)
        yield o


def measure(t, m, solved):
    r = m['root']
    def rel(n): return [round(x, 4) for x in (solved[n][0].x, -solved[n][0].y, solved[n][0].z)]
    return dict(t=t, nudge=[round(x, 3) for x in (state['nudge'].x, -state['nudge'].y, state['nudge'].z)], root=[-r.y, r.z], hips=rel('hips'), neck=rel('chest'), centre=rel('centre'), A=rel('A'), B=rel('B'),
                Atip=rel('A.tip'), Btip=rel('B.tip'), butt=rel('butt'), wrist_r=rel('wrist.r'), toe_r=rel('toe.r'),
                toe_l=rel('toe.l'), heel_r=rel('heel.r'), heel_l=rel('heel.l'),
                low=min((solved['hammer'][0]+m['q'] @ (p-Vector((0, 0, SPAN)))).z for p in CORNERS),
                miss={k: round((solved[e][0]-solved[g][0]).length, 4) for k, e, g in
                      (('arm_r', 'wrist.r', 'goal.r'), ('arm_l', 'wrist.l', 'goal.l'),
                       ('leg_r', 'toe.r', 'load.r'), ('leg_l', 'toe.l', 'load.l'))})


if mode == 'sheet':
    geometry(s)
    s.objects['Target'].hide_render = True
    for o in s.objects['Target'].children:
        o.hide_render = True
    # Floor stripes a block apart far along the run, as on the stand.
    for i in range(-8, 40):
        box(None, (0, -i, .002), (24, .5, .004), (.20, .25, .30) if i % 2 else (.13, .16, .20))
    cameras()
    s.render.resolution_x, s.render.resolution_y = W, H
    s.render.resolution_percentage = 100
    s.render.use_stamp = True
    for k in ('date', 'time', 'render_time', 'frame', 'frame_range', 'memory', 'hostname', 'camera',
              'lens', 'scene', 'marker', 'filename', 'sequencer_strip'):
        setattr(s.render, 'use_stamp_'+k, False)
    s.render.use_stamp_note = True
    s.render.stamp_font_size = round(18*K)
    s.render.stamp_background = (0, 0, 0, .6)
    fps = float(os.getenv('SHEET_FPS', '30'))
    first = float(os.getenv('SHEET_FROM', '0'))
    last = float(os.getenv('SHEET_TO', str(END)))
    views = os.getenv('VIEWS', 'Rear,Side,Wide').split(',')
    n = int((last-first)*fps/20+1e-6)+1
    log = []
    for i in range(n):
        t = first+i*20/fps
        if i == 0:
            for k in range(8, 0, -1):
                solve(max(0, t-k*.25))
        m = solve(t)
        solved = pose()
        display(solved)
        list(stage_target(t))
        log.append(measure(t, m, solved))
        s.render.stamp_note_text = f"{t:.2f}t {t/20:.2f}s {M.label(t)}"
        for cam in views if not os.getenv('NORENDER') else ():
            s.camera = s.objects[cam]
            s.render.filepath = str(folder/cam/f"{i:04d}.png")
            bpy.ops.render.render(write_still=True)
    (folder/'track.json').write_text(json.dumps(log))
    sys.exit(0)

for f in range(s.frame_end+1):
    s.frame_set(f)
    solve(f/4)
    if not f:
        initial_keys(c)
    for n in KEYED:
        key(c[n], *[k for k, lock in [('location', c[n].lock_location), ('rotation_euler', c[n].lock_rotation)] if not all(lock)])
    key(c['Hand.r'], 'slide')
    key(c['Hand.l'], 'slide')
finish_demo(s, 'Vault', [(round(t*4), label) for t, label in M.LABELS])
geometry(s)
s.objects['Target'].hide_render = True
for o in s.objects['Target'].children:
    o.hide_render = True
for f in range(s.frame_end+1):
    for o in stage_target(f/4):
        o.keyframe_insert('location', frame=f)
        o.keyframe_insert('rotation_euler', frame=f)
cameras()
s.render.resolution_x, s.render.resolution_y = 1280, 720
s["slop_cut"] = json.dumps(M.cut())
s.frame_set(0)
bake(folder/'bake', 0, s.frame_end, cache=True, scene_file='master.blend')
bpy.ops.wm.save_as_mainfile(filepath=str(folder/'master.blend'))
