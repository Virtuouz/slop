"""Third pass of the trial hammer light chain. Blender 4.3.2, hammer-2 rig.

blender -b --factory-startup --python-exit-code 1 -P block.py -- OUT ROUTE MODE
ROUTE: travel plant miss stop single (continuous performances from the first press)
       c_single c_stop c_travel c_plant c_miss (clip scenes: rest entry first, then the flow)
MODE:  sheet (pictures only, no keys), bake (keyed scene, cache, world bake), dump (print rows)
Ticks are game ticks, four 80 Hz frames each. Fighter space is left, forward, up from the root.
"""
import sys, math, json, shutil, subprocess, os
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[4]))
from hammer_rig import *
from math import radians as rad

args = sys.argv[sys.argv.index('--')+1:]
out, route, mode = args[0], args[1], (args[2] if len(args) > 2 else 'bake')
sys.path.insert(0, str(Path(__file__).resolve().parent))
import phrase
P3 = phrase.build(route)

folder = Path(out).resolve()/route
folder.mkdir(parents=True)
for name in ('block.py', 'phrase.py'):
    shutil.copyfile(Path(__file__).resolve().parent/name, folder/name)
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
END = P3['end']
s.frame_end = round(END*4)


def zq(a): return Quaternion((0, 0, 1), rad(a))
def xq(a): return Quaternion((1, 0, 0), rad(a))
def v(x, y, z): return Vector((x, -y, z))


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
PIN = P3.get('pin')


def figure(t, P=P3):
    """Body for one tick, nothing applied yet."""
    d, x, y, h, belt, twist, fold, bank = P['body'](t)
    root = v(0, d, 0)
    hip = v(x, y, h)
    chest = zq(twist) @ xq(fold) @ Quaternion((0, 1, 0), rad(bank))
    waist = zq((belt+twist)/2) @ xq(fold*.58)
    feet = {}
    for side, sign in SIDES.items():
        foot = v(*P['foot'](side, t))
        feet[side] = foot
        line = foot-root-hip-zq(belt) @ v(sign*.111, 0, 0)
        hip.z = min(hip.z, foot.z+math.sqrt(max(.10, .717**2-line.x**2-line.y**2)))
    neck = root+hip-pixels(*down(*map(file_turn, (chest, waist, zq(belt)))))
    return dict(root=root, hip=hip, chest=chest, waist=waist, belt=belt, twist=twist, fold=fold,
                feet=feet, neck=neck, base=neck+chest @ pixels(0, 2, 0))


def reachable(mid, axis, q, neck, chest, floor):
    """Lay the two-hand grip inside both arms' reach and keep the drum off the floor."""
    low = min((q @ p).z for p in CORNERS)
    for _ in range(18 if floor is not None else 400):
        if floor is not None:
            mid.z = max(mid.z, floor-low)
        moved = 0
        for sign in (-1, 1):
            center = neck+chest @ pixels(sign*5, 2, 0)+axis*sign*SPAN
            vec = mid-center
            new = center+vec.normalized()*min(.517, max(.276, vec.length))
            moved += (new-mid).length
            mid = new
        if floor is None and moved < 1e-7:
            break
    return mid


TIP = Vector((0, -.875, 1.875+SPAN))     # B.tip seen from the middle of the grip
PINS = {'b_tip': TIP, 'rim': Vector((.28125, .875, 1.875+SPAN))}


def weapon(t, b, floor=.045, P=P3, hint=None):
    """Grip midpoint, shaft axis and turn of the hammer for one tick.
    `hint` is where face A points, about. Without one it comes from the table below."""
    ham = P['hammer'](t)
    neck, chest = b['neck'], b['chest']
    head = None
    if ham[0] == 'old':
        _, yaw, pitch, roll, push, lift = ham
        q = zq(yaw) @ xq(pitch) @ zq(roll)
        axis = q @ Vector((0, 0, 1))
        mid = b['base']+zq(b['twist']) @ v(0, push, lift)
    else:
        _, side_, push, lift, hx, hy, hz = ham
        if hint is None:
            hint = drum(t)
        mid = b['base']+zq(b['twist']) @ v(side_, push, lift)
        head = b['root']+v(hx, hy, hz)
        axis = (head-mid).normalized()
        q = frame_q(axis, hint, state['q'])
    if head is None:
        mid = reachable(mid, axis, q, neck, chest, floor)
    else:
        # The arms decide where the grip is. Near the floor the shaft tips up, the hands stay.
        want = mid.copy()
        for k in range(8):
            axis = (head-want).normalized()
            q = frame_q(axis, hint, state['q'])
            mid = reachable(want.copy(), axis, q, neck, chest, None)
            axis = (head-mid).normalized()
            q = frame_q(axis, hint, state['q'])
            if floor is None:
                break
            under = floor-(mid.z+min((q @ p).z for p in CORNERS))
            if under < 1e-4:
                break
            head.z += under
    return mid, axis, q


# The drum's turn about the shaft. Both ends of the head strike alike, so nothing aims a face at
# the target. From the opening on, the drum is carried along by the shaft: each small swing of the
# shaft turns it the shortest way and adds no roll of its own. Only where the head has to lie a
# certain way, on the ground or in the carry, a face is named, and then either end may be the one:
# the nearer is taken and the difference is spread over the stretch since the face before.
RATE = 12   # samples of the table in a tick


def carried(P, first, last, start, shared=None, until=-1):
    """Carry face A along from `start` with no roll. Returns shaft axes and faces per sample."""
    axes, sides = [], []
    side = start
    was = None
    for i in range(round(first*RATE), round(last*RATE)+1):
        t = i/RATE
        path = shared if t <= until else P
        b = figure(t, path)
        if path['hammer'](t)[0] == 'old':
            _, axis, q = weapon(t, b, .045, path)
            side = q @ Vector((0, 1, 0))
        else:
            _, axis, q = weapon(t, b, .045, path, side)
            for _ in range(2):
                trial = side if was is None else was.rotation_difference(axis) @ side
                _, axis, q = weapon(t, b, .045, path, trial)
            side = trial-axis*trial.dot(axis)
            side.normalize()
        was = axis.copy()
        axes.append(axis.copy())
        sides.append(side.copy())
    return axes, sides


def angle(axis, a, b):
    """Signed turn about the shaft from one face direction to another, in degrees."""
    b = b-axis*b.dot(axis)
    return math.degrees(math.atan2(a.cross(b).dot(axis), a.dot(b)))


def settled(first, axes, sides, named, held=0):
    """Add the eased turns that bring a named face, or its other end, to where it is asked."""
    turns = [(first-1e-3, held), (first, held)]
    for t, face in named:
        i = round((t-first)*RATE)
        if not 0 <= i < len(axes) or t <= turns[-1][0]:
            continue
        turn = turns[-1][1]
        if face != 'keep':
            want = angle(axes[i], sides[i], v(*face))
            turn += (want-turn+90) % 180-90
        turns.append((t, turn))
    out = []
    for i, (axis, side) in enumerate(zip(axes, sides)):
        out.append(Quaternion(axis, rad(phrase.interp(first+i/RATE, turns)[1])) @ side)
    return out, turns


def table():
    whole = P3['whole']
    # A branch's next key changes the spline just before yield. Transport along the same
    # approach up to that sample so the outgoing and incoming drum agree exactly.
    import moves
    until = moves.Y1 if route.removeprefix('c_') == 'single' else moves.Y2
    shared = phrase.build('travel')['whole']
    axes, sides = carried(whole, 0, P3['whole_end'], Vector((0, 1, 0)), shared, until)
    named = [(t, f) for t, f in P3['named'] if t >= phrase.SWITCH]
    faces, turns = settled(0, axes, sides, [(phrase.SWITCH, 'keep')]+named)
    print('TURNS whole', [(round(t, 2), round(a, 1)) for t, a in turns[2:]])
    if P3['named'] and P3['named'][-1][1] != 'keep':
        print('TURNS ends in the carry on', 'the same end' if faces[-1].dot(v(*P3['named'][-1][1])) > 0 else 'the other end')
    cut = P3.get('cut')
    if not cut:
        return lambda t: at(faces, t)
    S, G = cut['start'], cut['gather']
    if not G:
        return lambda t: at(faces, S+t)
    # From rest: leave the carry with whichever end of the head needs the smaller turn to join.
    goal = at(faces, S)
    best = None
    for sign in (1, -1):
        a, f = carried(P3, 0, G, v(*P3['rest'])*sign)
        need = angle(a[-1], f[-1], goal)
        if best is None or abs(need) < abs(best[0]):
            best = need, a, f, sign
    need, a, f, sign = best
    print('TURNS gather', 'other end' if sign < 0 else 'same end', round(need, 1))
    pre = [Quaternion(axis, rad(phrase.interp(i/RATE, [(0, 0), (G, need)])[1])) @ side
           for i, (axis, side) in enumerate(zip(a, f))]
    return lambda t: at(pre, t) if t < G else at(faces, S+t-G)


def at(rows, t):
    x = min(len(rows)-1, max(0, t*RATE))
    i = min(len(rows)-2, int(x))
    y = rows[i].lerp(rows[i+1], x-i)
    return y.normalized()


def solve(t):
    """Set every control for one tick. Returns measurements for the notes."""
    b = figure(t)
    root, chest, belt = b['root'], b['chest'], b['belt']
    for side, sign in SIDES.items():
        transform(c['toe.'+side], b['feet'][side])
        c['Leg.'+side]['pivot'] = 2
        transform(c['PoleLeg.'+side], root+zq(belt*.55) @ v(sign*.52, .95, .35))
        transform(c['PoleArm.'+side], root+chest @ v(sign*.9, -.3, .14))
    transform(c['Travel'], root)
    transform(c['Pelvis'], b['hip'], zq(belt))
    for name, q in [('Waist', b['waist']), ('Chest', chest), ('Look', zq(b['twist']*.23) @ xq(b['fold']*.27))]:
        c[name].rotation_euler = q.to_euler('XYZ', c[name].rotation_euler)
    mid, axis, q = weapon(t, b)
    if PIN and PIN[0] <= t <= PIN[1]:
        # The planted rim stays where it landed. Hands and body rock the drum about it.
        if 'pin' not in state:
            saved = state['q']
            m0, a0, q0 = weapon(PIN[0], figure(PIN[0]), None)
            state['q'] = saved
            # Whichever end of the drum came down is the one that stands. The kit can name the middle
            # of the far edge on face B and one corner of the far edge on face A.
            name, tip = min(PINS.items(), key=lambda p: (q0 @ p[1]).z)
            spot = m0+q0 @ tip
            print('PIN', name, 'lands at', tuple(round(x, 3) for x in spot))
            spot.z = 0
            state['pin'] = (tip, spot)
            if P3.get('cut'):
                P3['cut']['pin_point'] = name
        tip, spot = state['pin']
        up = Vector((0, 0, 1))
        for _ in range(8):
            # Turn the pinned point toward its spot, then about that line until the far edge lies level.
            e1 = (spot-mid).normalized()
            q1 = (q @ tip.normalized()).rotation_difference(e1) @ q
            best = min((abs((Quaternion(e1, rad(a/4)) @ q1 @ Vector((1, 0, 0))).dot(up)), abs(a), a) for a in range(-240, 241))[2]
            q = Quaternion(e1, rad(best/4)) @ q1
            axis = q @ Vector((0, 0, 1))
            mid = reachable(spot-e1*tip.length, axis, q, b['neck'], chest, None)
        e1 = (spot-mid).normalized()
        q = (q @ tip.normalized()).rotation_difference(e1) @ q
        axis = q @ Vector((0, 0, 1))
        mid = spot-e1*tip.length
    state['q'] = q
    c['Hand.r']['slide'] = 0.
    c['Hand.l']['slide'] = -2*SPAN
    transform(c['Hammer'], mid+axis*SPAN, q)
    return dict(root=root, neck=b['neck'], mid=mid, axis=axis, q=q, twist=b['twist'], base=b['base'], feet=b['feet'])


drum = table()
state['q'] = Quaternion()
state.pop('pin', None)


KEYED = ['Hammer', 'Pelvis', 'Travel', 'toe.r', 'toe.l', 'PoleArm.r', 'PoleArm.l', 'PoleLeg.r',
         'PoleLeg.l', 'Chest', 'Waist', 'Look']


def stage_target(t):
    rows = P3['target']
    a = rows[0]
    for b in rows[1:]:
        if t <= b[0]:
            u = (t-a[0])/(b[0]-a[0]) if b[0] > a[0] else 1
            return [p+(q-p)*u for p, q in zip(a[1:], b[1:])]
        a = b
    return list(rows[-1][1:])


def place_target(target, t):
    x, dist0, tilt, sink, lean = stage_target(t)
    target.location = v(x, dist0, -sink)
    target.rotation_euler = (rad(tilt), rad(lean), 0)


def cameras():
    for cam, eye in [('Rear', (-4.2, 4.5, 3.6)), ('Side', (-6.25, -.5, 2))]:
        o = s.objects[cam]
        o.parent = s.objects['root']
        o.location = eye
        o.rotation_quaternion = (Vector((0, -.65, 1.48))-o.location).to_track_quat('-Z', 'Y')
        o.data.lens = 23
        if os.getenv('LEGS'):
            # Close on the body for footwork: same directions, longer lens, aimed at the hips.
            o.rotation_quaternion = (Vector((0, -.45, .75))-o.location).to_track_quat('-Z', 'Y')
            o.data.lens = 52


if mode == 'dump':
    for t in [i/2 for i in range(0, 20)]:
        m = solve(t)
        head = m['mid']+m['axis']*(1.5+SPAN)-m['root']
        off = zq(m['twist']).inverted() @ (m['mid']-m['base'])
        a = m['q'] @ Vector((0, 1, 0))
        print(f"{t:5.1f} off {off.x:5.2f} {-off.y:5.2f} {off.z:5.2f}  head {head.x:5.2f} {-head.y:5.2f} {head.z:5.2f}"
              f"  A {a.x:5.2f} {-a.y:5.2f} {a.z:5.2f}  axis {m['axis'].x:5.2f} {-m['axis'].y:5.2f} {m['axis'].z:5.2f}")
    sys.exit(0)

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
    n = int((last-first)*fps/20)+1
    log = []
    for i in range(n):
        t = first+i*20/fps
        # Warm the roll continuity from a little earlier on the first picture.
        if i == 0:
            for k in range(8, 0, -1):
                solve(max(0, t-k*.25))
        m = solve(t)
        solved = pose()
        display(solved)
        place_target(target, t)
        centre, tipa, tipb = solved['centre'][0], solved['A'][0], solved['B'][0]
        log.append(dict(t=t, centre=list(centre-m['root']), A=list(tipa-m['root']), B=list(tipb-m['root']),
                        hips=list(solved['hips'][0]-m['root']), root=m['root'].y, mid=list(m['mid']), axis=list(m['axis']), neck=list(m['neck']),
                        target=stage_target(t), low=min((solved['hammer'][0]+m['q'] @ (p-Vector((0, 0, SPAN)))).z for p in CORNERS),
                        sole=min(solved[k+side][0].z for k in ('toe.', 'heel.') for side in 'rl'),
                        toe_r=list(solved['toe.r'][0]), toe_l=list(solved['toe.l'][0]),
                        miss={k: (solved[e][0]-solved[g][0]).length for k, e, g in
                              (('arm_r', 'wrist.r', 'goal.r'), ('arm_l', 'wrist.l', 'goal.l'),
                               ('leg_r', 'toe.r', 'load.r'), ('leg_l', 'toe.l', 'load.l'))}))
        s.render.stamp_note_text = f"{t:.2f}t {t/20:.2f}s {P3['label'](t)}"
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
finish_demo(s, 'Third • '+route, [(round(t*4), label) for t, label in P3['markers']])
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
s["slop_cut"] = json.dumps(P3.get('cut') or {})
s.frame_set(0)
bake(folder/'bake', 0, s.frame_end, cache=True, scene_file='master.blend')
bpy.ops.wm.save_as_mainfile(filepath=str(folder/'master.blend'))
