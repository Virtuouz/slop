"""Pose the hammer-2 rig from wheel.py. Blender 4.3.2.

blender -b --factory-startup --python-exit-code 1 -P block.py -- OUT MODE
MODE: sheet (pictures and track.json, no keys), bake (keyed scene, cache, world bake)
In the pictures the root flies as the game would carry it from WHEEL_H0. The baked clip stays
at the root: the game owns the flight. Four 80 Hz frames to a tick.
"""
import sys, math, json, shutil, os
from pathlib import Path
HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[3]))
from hammer_rig import *
from math import radians as rad

args = sys.argv[sys.argv.index('--')+1:]
out, mode = args[0], (args[1] if len(args) > 1 else 'bake')
sys.path.insert(0, str(HERE))
import wheel as W

folder = Path(out).resolve()
folder.mkdir(parents=True)
for name in ('block.py', 'wheel.py'):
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
s.render.resolution_x, s.render.resolution_y = 1280, 720
s.render.resolution_percentage = 100
s["slop_rig"] = SCHEMA
obj = armature(s)
c = controls()
END = W.END
s.frame_end = round(END*4)
FLY = mode == 'sheet'


def zq(a): return Quaternion((0, 0, 1), rad(a))
def v(x, y, z): return Vector((x, -y, z))


def tip(way, lean):
    """Tip the upright toward an angle seen from above."""
    a = rad(way)
    return Quaternion(Vector((0, 0, 1)).cross(Vector((math.sin(a), -math.cos(a), 0))), rad(lean))


SPAN = .165
CORNERS = [Vector((u*BASE*j/2, (offset+w*k/2)*BASE, a*BASE+SPAN))
           for a0, b, w, u, _, offset in HAMMER.parts for a in (a0, b) for j in (-1, 1) for k in (-1, 1)]


def frame_q(axis, hint, last):
    y = hint-axis*hint.dot(axis)
    if y.length < 1e-4:
        y = last @ Vector((0, 1, 0))
        y = y-axis*y.dot(axis)
    y.normalize()
    x = y.cross(axis)
    return Matrix((x, y, axis)).transposed().to_quaternion()


state = {'q': Quaternion()}


def root_at(t):
    d, up = W.flight(t)
    return v(0, d, up) if FLY else Vector()


def figure(t):
    """Body for one tick, seen from the root."""
    b = W.body(t)
    hip = v(b['x'], b['y'], b['h'])
    belt = tip(b['way'], b['lean']*.5) @ zq(b['belt'])
    chest = tip(b['way'], b['lean']) @ zq(b['twist'])
    waist = tip(b['way'], b['lean']*.75) @ zq((b['belt']+b['twist'])/2)
    feet = {}
    for side, sign in SIDES.items():
        foot = v(*W.foot(side, t))
        feet[side] = foot
        line = foot-hip-belt @ v(sign*.111, 0, 0)
        hip.z = min(hip.z, foot.z+math.sqrt(max(.10, .717**2-line.x**2-line.y**2)))
    neck = hip-pixels(*down(*map(file_turn, (chest, waist, belt))))
    return dict(hip=hip, chest=chest, waist=waist, belt=belt, b=b, feet=feet, neck=neck,
                base=neck+chest @ pixels(0, 2, 0))


def reachable(mid, axis, neck, chest):
    """Lay the two-hand grip inside both arms' reach."""
    for _ in range(400):
        moved = 0
        for sign in (-1, 1):
            center = neck+chest @ pixels(sign*5, 2, 0)+axis*sign*SPAN
            vec = mid-center
            new = center+vec.normalized()*min(.517, max(.276, vec.length))
            moved += (new-mid).length
            mid = new
        if moved < 1e-7:
            break
    return mid


def weapon(t, f):
    """Grip midpoint, shaft axis and turn of the hammer. Near the floor the shaft tips up, the hands stay."""
    side_, push, lift, hx, hy, hz, ax, ay, az = W.hammer(t)
    floor = .045-W.flight(t)[1]
    want = f['base']+zq(f['b']['twist']) @ v(side_, push, lift)
    head = v(hx, hy, hz)
    for k in range(8):
        axis = (head-want).normalized()
        mid = reachable(want.copy(), axis, f['neck'], f['chest'])
        axis = (head-mid).normalized()
        q = frame_q(axis, v(ax, ay, az), state['q'])
        under = floor-(mid.z+min((q @ p).z for p in CORNERS))
        if under < 1e-4:
            break
        head.z += under
    return mid, axis, q


def solve(t):
    """Set every control for one tick."""
    f = figure(t)
    root = root_at(t)
    b = f['b']
    for side, sign in SIDES.items():
        transform(c['toe.'+side], root+f['feet'][side])
        c['Leg.'+side]['pivot'] = 2
        transform(c['PoleLeg.'+side], root+f['hip']+zq(b['belt']) @ v(sign*.42, 1.1, .25))
        transform(c['PoleArm.'+side], root+f['neck']+f['chest'] @ v(sign*.9, -.3, -1.0))
    transform(c['Travel'], root)
    transform(c['Pelvis'], f['hip'], f['belt'])
    look = tip(b['way'], b['lean']*.4) @ zq(b['twist']+max(-40, min(40, (W.head(t)[0]-b['twist'])*.5)))
    for name, q in [('Waist', f['waist']), ('Chest', f['chest']), ('Look', look)]:
        c[name].rotation_euler = q.to_euler('XYZ', c[name].rotation_euler)
    mid, axis, q = weapon(t, f)
    state['q'] = q
    c['Hand.r']['slide'] = 0.
    c['Hand.l']['slide'] = -2*SPAN
    transform(c['Hammer'], root+mid+axis*SPAN, q)
    return dict(root=root, mid=mid, axis=axis, q=q, f=f)


KEYED = ['Hammer', 'Pelvis', 'Travel', 'toe.r', 'toe.l', 'PoleArm.r', 'PoleArm.l', 'PoleLeg.r',
         'PoleLeg.l', 'Chest', 'Waist', 'Look']


def place_target(target, t):
    dist0, tilt, lean = W.target(t)
    target.location = v(0, dist0, 0)
    target.rotation_euler = (rad(tilt), rad(lean), 0)


def cameras():
    # The client's follow cameras: rear 4.2 to the right, 4.5 behind, 3.6 up, side 6.25 to the right.
    for cam, eye, aim in [('Rear', (-4.2, 4.5, 3.6), (0, -.45, 1.9)), ('Side', (-6.25, -.25, 2), (0, -.25, 1.6))]:
        o = s.objects[cam]
        o.parent = s.objects['root']
        o.location = eye
        o.rotation_quaternion = (Vector(aim)-o.location).to_track_quat('-Z', 'Y')
        o.data.lens = 23.4
        if os.getenv('LEGS'):
            # Close on the body: same directions, longer lens.
            aim = [float(x) for x in os.getenv('LEGS').split(',')]
            o.rotation_quaternion = (Vector(aim[:3])-o.location).to_track_quat('-Z', 'Y')
            o.data.lens = aim[3]


if mode == 'sheet':
    geometry(s)
    cameras()
    target = s.objects['Target']
    target.rotation_mode = 'XYZ'
    s.render.resolution_x, s.render.resolution_y = 448, 336
    s.render.use_stamp = True
    for k in ('date', 'time', 'render_time', 'frame', 'frame_range', 'memory', 'hostname', 'camera',
              'lens', 'scene', 'marker', 'filename', 'sequencer_strip'):
        setattr(s.render, 'use_stamp_'+k, False)
    s.render.use_stamp_note = True
    s.render.stamp_font_size = 22
    s.render.stamp_background = (0, 0, 0, .6)
    fps = float(os.getenv('SHEET_FPS', '30'))
    first = float(os.getenv('SHEET_FROM', '0'))
    last = float(os.getenv('SHEET_TO', str(END)))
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
        place_target(target, t)
        root = m['root']
        rel = lambda name: list(solved[name][0]-root)
        log.append(dict(t=t, root=list(root), centre=rel('centre'), A=rel('A'), B=rel('B'), hips=rel('hips'),
                        neck=rel('chest'), mid=list(m['mid']), toe_r=rel('toe.r'), toe_l=rel('toe.l'),
                        target=W.target(t),
                        low=min((solved['hammer'][0]+m['q'] @ (p-Vector((0, 0, SPAN)))).z for p in CORNERS),
                        sole=min(solved[k+side][0].z for k in ('toe.', 'heel.') for side in 'rl'),
                        miss={k: (solved[e][0]-solved[g][0]).length for k, e, g in
                              (('arm_r', 'wrist.r', 'goal.r'), ('arm_l', 'wrist.l', 'goal.l'),
                               ('leg_r', 'toe.r', 'load.r'), ('leg_l', 'toe.l', 'load.l'))}))
        s.render.stamp_note_text = f"{t:.2f}t {t/20:.2f}s {W.label(t)}"
        for cam in ('Rear', 'Side') if not os.getenv('NORENDER') else ():
            s.camera = s.objects[cam]
            s.render.filepath = str(folder/cam/f"{i:04d}.png")
            bpy.ops.render.render(write_still=True)
    (folder/'track.json').write_text(json.dumps(log))
    sys.exit(0)

# Keyed scene, cache and world bake for the splitter.
for f in range(s.frame_end+1):
    s.frame_set(f)
    solve(f/4)
    if not f:
        initial_keys(c)
    for n in KEYED:
        key(c[n], *[k for k, lock in [('location', c[n].lock_location), ('rotation_euler', c[n].lock_rotation)] if not all(lock)])
finish_demo(s, 'Wheel', [(round(t*4), label) for t, label in W.LABELS])
geometry(s)
target = s.objects['Target']
target.rotation_mode = 'XYZ'
for f in range(s.frame_end+1):
    place_target(target, f/4)
    target.keyframe_insert('location', frame=f)
    target.keyframe_insert('rotation_euler', frame=f)
for curve in target.animation_data.action.fcurves:
    for k in curve.keyframe_points:
        k.interpolation = 'LINEAR'
cameras()
s["slop_cut"] = json.dumps(W.cut())
s.frame_set(0)
bake(folder/'bake', 0, s.frame_end, cache=True, scene_file='master.blend')
bpy.ops.wm.save_as_mainfile(filepath=str(folder/'master.blend'))
