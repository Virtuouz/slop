"""Blender study, in blocks and twentieths of a second."""
import json
import math
from pathlib import Path
import sys

import bpy
import numpy as np
from mathutils.bvhtree import BVHTree
from mathutils import Quaternion, Vector

ART = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ART))
import hammer_rig as rig

LOOK = ART.parents[1]/'weapons/src/main/resources/assets/slop_weapons/weapon_looks/scythe/metal'
UNIT = .85*1.7/32
END = 43
POSES = (0, 4, 7.25, 9.5, 11, 13, 15, 17, 19.25, 21.5, 26.5, 30, 32, 33, 36.5, 39)
MARKS = {0:'Carry', 7.25:'Reap', 15:'Wheel I', 19.25:'Wheel II', 26.5:'Butt', 33:'Plant', 36.5:'Haul'}
Z = Vector((0, 0, 1))
Y = Vector((0, 1, 0))


# Monotone channels and two-arm reach projection from the main hammer take.
def sample(rows, t):
    """Cubic Hermite with monotone tangents on unevenly spaced knots."""
    def tangent(a, b, c, j):
        if a == b or b == c:
            return 0
        x = (b[j]-a[j])/(b[0]-a[0])
        y = (c[j]-b[j])/(c[0]-b[0])
        return 2*x*y/(x+y) if x*y > 0 else 0

    for i, (a, b) in enumerate(zip(rows, rows[1:])):
        if t <= b[0]:
            span = b[0]-a[0]
            u = max(0, (t-a[0])/span)
            p, n = rows[max(i-1, 0)], rows[min(i+2, len(rows)-1)]
            return [a[j]+(b[j]-a[j])*u*u*(3-2*u)+span*u*(1-u)*(
                (1-u)*tangent(p, a, b, j)-u*tangent(a, b, n, j)) for j in range(1, len(a))]
    return rows[-1][1:]


def v(x, y, z):
    return Vector((x, -y, z))


def turn(axis, angle):
    return Quaternion(axis, math.radians(angle))


def yaw(angle):
    return turn((0, 0, 1), angle)


def fold(angle):
    return turn((1, 0, 0), angle)


def limit(delta):
    return delta.normalized()*max(.275, min(.525, delta.length))


def midpoint(point, axis, span, shoulders):
    for _ in range(64):
        old = point
        for sign in (1, -1):
            base = shoulders[sign]+axis*(sign*span)
            point = base+limit(point-base)
        if (point-old).length < .000001:
            break
    return point


def metal():
    """Read plain form in grip space. Keep each painted pixel's diagonal and depth."""
    gx, gy = json.loads((LOOK/'long_handle.json').read_text())['grip']
    pixels = {}
    for name in ('long_handle', 'scythe_blade'):
        def read(suffix):
            image = bpy.data.images.load(str(LOOK/(name+suffix+'.png')))
            image.colorspace_settings.name = 'Non-Color'
            data = image.pixels[:]
            bpy.data.images.remove(image)
            return data
        paint, depth = read(''), read('_depth')
        for y in range(32):
            for x in range(32):
                i = ((31-y)*160+x)*4
                if paint[i+3]:
                    z = (x-y-gx+gy)*UNIT/math.sqrt(2)
                    w = (x+y+1-gx-gy)*UNIT/math.sqrt(2)
                    d = max(1, round(depth[i+2]*255)//32)
                    pixels[x, y] = (z, w, d, paint[i:i+3], name)
    return list(pixels.values())


PIXELS = metal()
PAD = UNIT/math.sqrt(2)
BUTT = min(p[0] for p in PIXELS)-PAD
EXTENSION = .88
SCALE = 1.125
PIXELS = [(z+(EXTENSION if z-BUTT > .76 else 0), w*(SCALE if n=='scythe_blade' else 1), d, c, n)
          for z, w, d, c, n in PIXELS]
TIP = max(PIXELS, key=lambda p:p[1])
POINT = Vector((0, TIP[1], TIP[0]-BUTT))
BLADE = [w for z, w, d, c, n in PIXELS if n=='scythe_blade']
HEAD = [(Vector((0, w, z-BUTT)), d) for z, w, d, _, n in PIXELS if n=='scythe_blade']
CENTRE = sum((pt*d for pt, d in HEAD), Vector())/sum(d for _, d in HEAD)
print('Grip from butt', -BUTT, 'socket', 17*UNIT-BUTT+EXTENSION, 'blade span',
      max(BLADE)-min(BLADE)+2*PAD*SCALE, 'tip', POINT)


# Tick, hips across / forward / up, belt and chest headings, fold, bank, gaze.
BODY = [
    (0, -.06, 0, .56, -54, -84, 14, 10, -18),
    (4, -.12, .06, .438, -46, -91, 29, 17, -16),
    (7, -.04, .26, .44, -6, -51, 21, 27, -6),
    (10, .06, .30, .55, 38, 46, 21, -40, -7),
    (13, .1, .77, .445, 113, 124, 7, 8, 142),
    (15, .16, .91, .65, 153, 179, -8, -6, 220),
    (18, .25, 1.17, .67, 229, 234, -31, -41, 260),
    (21, .27, 1.41, .66, 272, 249, -36, 15, 290),
    (24, .26, 1.39, .66, 311, 249, -36, 7, 295),
    (27, .26, 1.46, .66, 341, 249, -36, 17, 302),
    (28, .23, 1.33, .64, 343, 251, -36, 15, 310),
    (30, .15, 1.18, .614, 313, 256, -34, 0, 318),
    (32, .06, 1.05, .45, 291, 257, -19, 0, 328),
    (35, .01, .84, .53, 306, 283, 12, -19, 340),
    (39, -.02, 1.14, .31, 295, 272, 4, 63, 341),
    (41, -.04, .96, .43, 292, 270, 14, 63, 338),
    (45, -.06, 1.0, .495, 321, 282, 27, 14, 344),
    (49, -.04, .76, .62, 353, 337, -12, 38, 354),
    (53, 0, .64, .69, 389, 383, -43, 65, 362),
    (56, .06, .66, .55, 422, 424, -6, 53, 364),
    (58, .04, .76, .51, 423, 437, 5, 43, 370),
    (61, .02, .79, .47, 406, 431, 7, 43, 369),
    (65, -.04, .74, .48, 399, 417, 13, 25, 365),
    (68, -.07, .65, .50, 389, 397, 2, 9, 362),
    (71, -.13, .28, .41, 341, 389, -49, -24, 352),
    (75, -.14, .18, .36, 287, 342, -11, 25, 335),
    (80, -.09, .09, .52, 293, 286, 26, 16, 338),
    (84, -.06, 0, .56, 306, 276, 14, 10, 342),
]
# Direction and elevation of the shaft, then midpoint from shoulder centre
# in chest heading space. The returning butt has a lane outside the right ribs.
TOOL = [
    (0, -150, -5, 0, .35, -.31), (4, -141, -9, 0, .37, -.19),
    (7, -92, -3, 0, .41, -.13), (10, -21, 0, -.16, .45, -.09),
    (13, 38, 2, 0, .45, -.18), (16, 116, 3, 0, .47, -.07),
    (18, 148, 0, 0, .47, .06), (19, 175, 0, 0, .54, .045),
    (20, 195, 0, 0, .54, .005), (21, 276, 0, 0, .54, .005),
    (22, 348, 0, 0, .54, .005), (26, 566, 0, 0, .54, .005),
    (27, 636, 0, 0, .54, .005), (28, 708, 0, 0, .54, .005),
    (29, 770, 0, 0, .50, .035), (31, 870, 0, 0, .46, -.08),
    (35, 904, -8, 0, .46, -.19),
    (39, 918, -3, .03, .44, -.11), (41, 914, 8, .03, .44, -.16),
    (45, 917, 17, 0, .44, -.13), (49, 945, 30, 0, .54, .07),
    (52, 968, 52, 0, .55, .07), (54, 1001, 75, 0, .56, .02), (55.25, 1030, 87, 0, .55, .05),
    (57.6, 1063, 61, 0, .55, .04), (58, 1063, 51, 0, .55, .04), (61, 1063, 51, 0, .55, .04),
    (65, 1049, 29, 0, .53, .09), (68, 1035, 9, 0, .50, .02), (71, 1021, 6, 0, .52, .18),
    (75, 973, 6, 0, .46, -.11), (80, 938, -6, 0, .41, -.22),
    (84, 930, -5, 0, .35, -.31),
]
TILT = [(0, 0), (14, 0), (19, 54), (30, 54), (34, 0)]
ROLL = [(0, 19), (5, 9), (9, 0), (29, 0), (38, -22), (44, -23),
        (51, -66), (56, -90), (62, -90), (68, 0), (72, 0), (84, 19)]
LEFT = [(0, .10), (11, .09), (16, .68), (19, 1.435), (22, 1.47), (28, 1.48),
        (35, .81), (36.95, .59), (38.8, 1.59), (41.5, .55), (49, .62), (55, .12), (62, .12),
        (71, .43), (77, .24), (84, .10)]
RIGHT = [(0, .50), (9, .34), (13, .58), (19, 1.57), (21, 1.56), (28, 1.55),
         (35, 1.16), (36.95, .97), (38.8, 1.74), (41.5, .94), (51, .69), (57, .55), (62, .55),
         (71, .70), (80, .56), (84, .50)]


def feet(t, belt):
    # Load both legs under the turn. Right foot lands first.
    left = v(*sample([(0, .16, .30, 0), (3, .29, .53, .13), (5, .17, .79, 0),
                      (15, .17, .79, 0), (26, .37, 1.54, .45), (29.5, .29, 1.49, 0),
                      (34, .29, 1.49, 0), (35, .19, 1.52, .14), (37, .11, 1.59, 0), (42, .11, 1.59, 0),
                      (46, .23, 1.21, .19), (49, .21, .77, 0), (61, .21, .77, 0),
                      (67, .21, .77, 0), (69, .17, .87, .08), (71, .12, .91, 0), (73, .12, .91, 0),
                      (79, .17, .51, .11), (84, .16, .30, 0)], t))
    right = v(*sample([(0, -.42, -.12, 0), (7, -.42, -.12, 0), (10, -.21, .23, .2),
                       (12.5, .30, 1.14, 0), (15, .30, 1.14, 0), (26, .13, 1.13, .27),
                       (28, .02, .96, 0), (30, .02, .96, 0), (32, -.17, .86, .14),
                       (34, -.18, .63, 0), (45, -.18, .63, 0), (49, -.25, .69, .09),
                       (53, -.14, 1.08, 0), (61, -.14, 1.08, 0), (65, -.26, .54, .15),
                       (67, -.52, .07, 0), (74, -.52, .07, 0), (80, -.42, -.12, 0)], t))
    if 42 < t < 53:
        # Express each support in the turning frame so the toe stays fixed.
        pivot = v(0, 2.6, 0)
        rotation = yaw(-approach(t))
        step = v(*sample([(42, .11, 1.59, 0), (44, .10, 1.16, .16),
                          (46.75, .21, .77, 0)], t))
        blend, = sample([(42, 0), (46.75, 1)], t)
        left = step.lerp(pivot+rotation @ (v(.21, .77, 0)-pivot), blend)
        hold = pivot+yaw(-22) @ (v(-.18, .63, 0)-pivot)
        blend, = sample([(46.75, 0), (51, 1)], t)
        right = (pivot+rotation @ (hold-pivot)).lerp(right, blend)
    return {'l':left, 'r':right}


def approach(t):
    return sample([(22, 0), (28, -22), (45, -22), (49, 0)], t)[0]


def clock(t):
    # Map playback ticks to the original pose drawings. Keep the long
    # sweep, then progressively tighten the wheel and the final arch.
    return sample([(-1, -1), (0, 0), (3, 4.5), (7.25, 10), (10, 13.8),
                   (11, 15), (13, 18.1), (15, 21), (17, 24), (19.25, 27),
                   (20, 28.04), (21, 29.2), (22, 30.94), (23, 32.15), (23.5, 32.96), (24, 33.42), (24.5, 34.26), (25, 35.9), (25.5, 36.95),
                   (26.5, 38), (27.5, 39.6), (28.5, 41.06),
                   (29.5, 46.4), (31, 52.3), (32, 55), (33, 58),
                   (33.5, 61), (35, 66.4), (36, 68.9), (36.5, 70), (38, 74.5), (39, 76.6), (40, 78.35), (41, 80.25),
                   (43, 84), (44, 87)], t)[0]


def draw(t, angles, poles=None, lead_in=None):
    index = round(t*4)
    frame = lead_in.drawing(t) if lead_in else t
    t = lead_in.clock(t) if lead_in else clock(t)
    added = lead_in and 9 <= frame <= lead_in.ground+5
    c = rig.controls()
    x, y, h, belt, ribs, bend, bank, gaze = sample(lead_in.body, frame) if added else sample(BODY, t)
    flight = max(0, 1-((t-21.5)/6.5)**2)
    rise, = sample([(64, 0), (67, .08), (70, 0)], t)
    weighted = hasattr(lead_in, 'leap')
    if weighted:
        # Absorb the catch on the first landing knee before the thrust.
        h += sample([(28,0), (30,-.035), (33,0)], t)[0]
        bend += sample([(28,0), (30,-5), (34,0)], t)[0]
    if hasattr(lead_in, "drive"):
        compression, lead = lead_in.drive(t)
        h += compression
        belt += lead
    leg_time, height = t, .77
    if flight and weighted:
        leg_time, height = lead_in.leap(t)
        belt += sample([(15,0), (18,14), (21,0), (25,1), (27,0), (28,0)], t)[0]
        ribs += sample([(15,0), (19,4), (21,0), (25,3), (27,0), (28,0)], t)[0]
    lift = max(0, 1-((leg_time-21.5)/6.5)**2)
    hip = v(x, y, h+height*lift+rise)
    belt += (ribs-belt)*flight*.72
    pelvis = yaw(belt) @ fold(bend*flight*.75) @ turn(Y, bank*flight)
    chest = yaw(ribs) @ fold(bend) @ turn(Y, bank)
    lean, = sample([(0, 0), (18, 0), (21, 0), (27, 0), (31, 0),
                    (45, 0), (49, -37), (53, -42), (56, -59), (58, -102), (61, -108), (65, -57), (70, 0)], t)
    waist = yaw((belt+ribs)/2) @ fold(bend*.72) @ turn(Y, bank*.67+lean)
    dodge, = sample([(0, 0), (31, 0),
                     (45, 0), (48, 11), (50, 0), (54, -12), (58, -57), (65, -9), (68, 0)], t)
    look = yaw(gaze) @ fold(bend*.34+6) @ turn(Y, bank*.12+dodge)
    arch, = sample([(15, 0), (18, 1), (30, 1), (33, 0)], t)
    look = look.slerp(yaw(249) @ fold(-58), arch)
    toes = feet(leg_time, belt)
    if hasattr(lead_in, "stride") and 44 < t < 46.75:
        # Settle over the left toe before the right heel releases.
        pivot = v(0, 2.6, 0)
        plant = pivot+yaw(-approach(t)) @ (v(.21, .77, 0)-pivot)
        plant.z = toes["l"].z
        toes["l"] = toes["l"].lerp(plant, sample([(44, 0), (45.7, 1)], t)[0])
    if added:
        toes = dict(l=v(*sample(lead_in.left, frame)), r=v(*sample(lead_in.right, frame)))
    # On the way up, let the free toe follow the bent knee. A tight
    # tuck should never shove the pelvis sideways off the supporting toe.
    if flight:
        tuck, = sample([(15, 0), (17.5, 1), (25, 1), (28, 0)], leg_time)
        for side, sign in rig.SIDES.items():
            kick = pelvis @ v(.46*sign, -.135+.05*sign, -.26)
            if hasattr(lead_in, "stride"):
                kick = lead_in.stride(index/4, side, kick)
            toes[side] = toes[side].lerp(hip+kick, tuck)
    for _ in range(16):
        for side, toe in toes.items():
            base = toe-pelvis @ v(rig.RIG['leg_'+side][1][0]*rig.P, 0, 0)
            d = hip-base
            hip = base+d.normalized()*min(.718, max(.422, d.length))
    if added and hasattr(lead_in, "support"):
        # Retain the approved hip and hand path while delaying toe-off.
        toes = {s: v(*sample(curve, frame)) for s, curve in lead_in.support.items()}
    rig.transform(c['Pelvis'], hip, pelvis)
    for name, q in [('Chest', chest), ('Waist', waist), ('Look', look)]:
        c[name].rotation_euler = q.to_euler('XYZ', c[name].rotation_euler)
    neck = hip-rig.pixels(*rig.down(*map(rig.file_turn, (chest, waist, pelvis))))
    shoulders = {s:neck+chest @ rig.pixels(5*s, 2, 0) for s in (-1, 1)}
    az, el, side, push, lift = sample(getattr(lead_in, 'shaft', TOOL), t)
    roll, = sample(ROLL, t)
    tilt, = sample(TILT, t)
    if added:
        az, el, side, push, lift, roll, l, r = sample(lead_in.tool, frame)
    wheel = yaw(-111) @ fold(tilt) @ yaw(111)
    az -= flight*35
    if flight and weighted:
        az += lead_in.trail(t)
    q = wheel @ yaw(az) @ fold(90-el) @ yaw(roll-90)
    axis = q @ Z
    if not added:
        l, r = sample(LEFT, t)[0], sample(RIGHT, t)[0]
    guide = (shoulders[-1]+shoulders[1])/2+yaw(ribs) @ v(side, push, lift)
    disc, = sample([(16, 0), (19, 1), (30, 1), (34, 0)], t)
    cross = axis.dot(chest @ v(1, 0, 0))
    reach, = sample([(17, 0), (18.5, .045), (20, 0), (29, 0), (31, .14), (33, .12), (34, 0)], t)
    guard = (shoulders[1]+shoulders[-1])/2+wheel @ v(0, 0, .418-.009*cross+reach)
    guide = guide.lerp(guard, disc)
    extension, = sample([(48, 0), (52, 1), (55, 0)], t)
    guide += v(-.21, .07, 0)*extension
    # From the bite until the rear foot frees, hold a world-space pin.
    weight, = sample([(57.65, 0), (58, 1), (61, 1), (63.5, 0)], t)
    pinned = v(-.17, 2.71, 1.29)-q @ POINT+axis*((r+l)/2)
    mid = midpoint(guide.lerp(pinned, weight), axis, (r-l)/2, shoulders)
    # True the point through the bite. Keep the late descent in the
    # blade plane while the hips still carry the body across the lane.
    if 55 < t < 58:
        w, = sample([(55, 0), (57, 1), (58, 1)], t)
        normal = q @ Vector((1, 0, 0))
        mid = midpoint(mid+normal*((pinned-mid).dot(normal)*w), axis, (r-l)/2, shoulders)
    origin = mid-axis*((r+l)/2)
    rig.transform(c['Hammer'], origin, q)
    for hand, sign in rig.SIDES.items():
        slide = l if sign>0 else r
        c['Hand.'+hand]['slide'] = slide
        # Keep the rear boot planted through the haul. Step back into
        # carry only when the other foot can take the weight.
        if weighted and hand == 'r' and t > 74:
            toes[hand] = v(*sample([(74,-.52,.07,0), (79,-.52,.07,0),
                                    (81.5,-.47,-.04,.11), (84,-.42,-.12,0)], t))
        rig.transform(c['toe.'+hand], toes[hand])
        c['Leg.'+hand]['pivot'] = 2
        # The rear knee turns out in the lunge while the leading knee
        # tracks the boot toward the target.
        lead, = sample([(30, 0), (36, 1), (43, 1), (48, 0)], t)
        pole_yaw = belt+lead*(31 if hand=='l' else 5)
        if hasattr(lead_in, "brace"):
            pole_yaw += lead_in.brace(index/4, hand)
        if hand == "r":
            turn_out, = sample([(64, 0), (66.5, 12), (68, 12), (70, 0)], t)
            pole_yaw -= turn_out
        rig.transform(c['PoleLeg.'+hand], hip+yaw(pole_yaw) @ v(sign*.53, 1, .28))
        # The toe handle is at the centre of the front edge. Roll up
        # onto the actual lowest corner when the shin tilts sideways.
        if poles is not None and toes[hand].z < .20:
            start = hip+pelvis @ rig.pixels(rig.RIG['leg_'+hand][1][0], 0, 0)
            goal = toes[hand].copy()
            for _ in range(16):
                _, boot, sole = rig.limb(c, 'Leg.'+hand, start, goal, 0, -2)
                low = min((sole+boot @ rig.pixels(i, 0, j)).z
                          for i in (-2, 2) for j in (-2, 2))
                if weighted:
                    # Leave ground clearance while the stepping foot travels.
                    low -= .34*toes[hand].z
                if abs(low) < .00001:
                    break
                rise = math.sqrt(max(0, .418**2-(start-goal).xy.length_squared))
                goal.z = min(max(toes[hand].z, goal.z-.75*low), start.z-rise)
            rig.transform(c['toe.'+hand], goal)
        # Bend the elbow out of the shaft plane. Rotate the pole about
        # the shoulder-fist chord to square the forearm to the grip.
        shoulder = shoulders[sign]
        fist = origin+axis*slide
        line = (fist-shoulder).normalized()
        pole = c['PoleArm.'+hand]
        guide = chest @ v(sign*.35, -.35, -1)
        # Let each elbow lead its hand through the cross.
        crossing, = sample([(20, 0), (21, 1), (23, 1), (24, 0),
                            (26, 0), (27, 1), (29, 1), (30, 0)], t)
        guide = guide.lerp(-sign*axis, crossing)
        if poles is not None:
            angle = poles[hand][index]
            brace, = sample([(34, 0), (37, 1), (43, 1), (46, 0)], t)
            if hand == 'r':
                angle = (1-brace)*angle+38*brace
            pole_axis = turn(line, angle) @ guide
            rig.transform(pole, shoulder+pole_axis)
            continue
        rig.transform(pole, shoulder+guide)
        _, lower, _ = rig.limb(c, 'Arm.'+hand, shoulder, fist, sign)
        forearm = lower @ Z
        best = min(range(-100, 101, 3), key=lambda a:
                   (axis.dot(turn(line, a) @ forearm))**2+.000004*a*a)
        angles[hand].append(best)


def dummy(target):
    """Player-height practice figure. Give ground, recover, then get dragged forward."""
    wood = (.48, .21, .13)
    leather = (.21, .10, .08)
    rig.box(target, (0, 0, 1.07), (.46, .31, .64), wood)
    rig.box(target, (0, 0, 1.59), (.42, .42, .42), wood)
    rig.box(target, (0, 0, 1.60), (.43, .43, .07), leather)
    for sign in (-1, 1):
        rig.box(target, (sign*.31, 0, 1.08), (.14, .21, .57), leather)
        rig.box(target, (sign*.13, 0, .38), (.20, .26, .76), leather)
    # tick, lateral shift, distance, lift, spin, tilt, recoil
    return [(0, 0, 2.60, 0, 0, 0, 0), (10, 0, 2.60, 0, 0, 0, 0),
            (13, -.12, 2.62, 0, 29, 12, -7), (19, -.32, 2.55, 0, 7, 0, 0),
            (21, -.32, 2.55, 0, 7, 0, 0), (24, -.26, 2.63, .12, 81, 7, -9),
            (27, -.23, 2.63, .05, 142, 0, 0), (30, -.04, 2.6, 0, 248, -7, 8),
            (36, 0, 2.6, 0, 360, 0, 0), (38, 0, 2.6, 0, 360, 0, 0),
            (42, 0, 2.82, .04, 370, 0, -14), (48, 0, 2.85, 0, 360, 0, 3),
            (56.5, 0, 2.85, 0, 360, 0, 0), (58, 0, 2.86, 0, 360, 3, 3), (61, 0, 2.86, 0, 360, 3, 3),
            (66, .05, 2.58, 0, 355, 0, 3), (70, -.22, 2.34, .23, 346, -4, 5),
            (74, -.22, 1.70, .67, 294, -31, 40),
            (78, -.35, 1.46, .53, 268, -41, 56), (84, -.39, 1.40, .19, 250, -49, 76)]


def stage(scene):
    rig.geometry(scene)
    # Keep the rig's internal prop name, replacing only the preview mesh.
    prop = scene.objects['hammer']
    target = scene.objects['Target']
    for obj in list(prop.children)+list(target.children):
        bpy.data.objects.remove(obj, do_unlink=True)
    rig.box(prop, (0, 0, .76+EXTENSION/2), (.09, .095, EXTENSION+.05),
            (.32, .23, .14)).name = 'long_handle'
    for z, w, d, color, name in PIXELS:
        width = UNIT*(SCALE if name=='scythe_blade' else 1)
        part = rig.box(prop, (0, w, z-BUTT), (d*UNIT, width, width), color)
        part.rotation_quaternion = fold(45)
        part.name = name
    for item in scene.objects:
        if item.name.startswith('Plate') and not item.parent and .0005 < item.location.z < .002:
            item.location.z = .002
            item.color = (.36, .43, .50, 1)
        if item.name.startswith('Plate') and not item.parent and item.location.z > .003:
            item.hide_render = True
        if item.name.startswith('Plate') and not item.parent and item.location.z < 0:
            item.color = (.65, .71, .78, 1)
    rig.node('Over', data=bpy.data.cameras.new('Over'))
    for name, eye, aim, lens in [
        ('Over', (-3, 3.1, 3.12), (0, -5, 1.62), 24),
        ('Rear', (3.35, 4.75, 3.43), (0, -.6, 1.42), 29),
        ('Side', (-6.8, -.65, 1.75), (0, -.65, 1.52), 32),
        ('Front', (-5.45, -5.35, 2.1), (0, -.65, 1.50), 32),
    ]:
        cam = scene.objects[name]
        cam.location = eye
        cam.rotation_quaternion = (Vector(aim)-Vector(eye)).to_track_quat('-Z', 'Y')
        cam.data.lens = lens
    over = scene.objects['Over']
    over.data.sensor_fit = 'VERTICAL'
    over.data.lens = over.data.sensor_height/(2*math.tan(math.radians(35)))
    top = rig.node('Top', data=bpy.data.cameras.new('Top'))
    top.location = (0, -.53, 8)
    top.rotation_quaternion = yaw(180)
    top.data.type = 'ORTHO'
    top.data.ortho_scale = 9.6
    for camera in (scene.objects[n] for n in ('Over', 'Rear', 'Side', 'Front', 'Top')):
        camera.data.clip_start = 1.
        camera.data.clip_end = 36.
    return target, dummy(target)


def surface(parts):
    verts, faces = [], []
    for obj in parts:
        offset = len(verts)
        verts.extend(obj.matrix_local @ p.co for p in obj.data.vertices)
        faces.extend([offset+i for i in face.vertices] for face in obj.data.polygons)
    return verts, faces


def elbows(scene, controls, frames, free_left=False):
    """Choose the smoothest path around the arm circle that clears the metal."""
    verts, faces = surface(scene.objects['hammer'].children)
    metal = BVHTree.FromPolygons(verts, faces)
    ring = [rig.pixels(x, 0, y) for x, y in ((-2,-2),(2,-2),(2,2),(-2,2))]
    panels = [(i+j,i+4+j,i+4+(j+1)%4,i+(j+1)%4)
              for i in range(0,20,4) for j in range(4)]
    for side in 'lr':
        arm, plates = surface(scene.objects['arm.'+side].children)
        skin = panels+[[i+24 for i in face] for face in plates]
        trace, parents, cost, previous = [], [], None, None
        for f, (pose, poles) in enumerate(frames):
            base, q = pose['hammer']
            inverse = q.inverted()
            shoulder, upper = pose['arm.'+side]
            fist = pose['wrist.'+side][0]
            chord = (fist-shoulder).normalized()
            centre = sum((pose[f'sleeve.{side}.{i}'][0] for i in (2,3)), Vector())/2
            points = [p+rot @ corner for p, rot in
                      (pose[f'sleeve.{side}.{i}'] for i in range(6)) for corner in ring]
            points += [shoulder+upper @ p for p in arm]
            armour = [(pose[n][0], pose[n][1].inverted(), a.location, a.dimensions/2)
                      for n in ('chest','waist') for a in scene.objects[n].children]
            choices, coords, scores = [], [], []
            endpoint = f in (0, len(frames)-1)
            solve_carry = free_left and side == 'l'
            for angle in (range(-180,180,6) if not endpoint or solve_carry else [0]):
                delta = turn(chord, angle)
                e = shoulder+delta @ (centre-shoulder)
                clearance = min(max(abs(x)-h for x,h in zip(r @ (e-p)-offset, size))
                                for p,r,offset,size in armour)
                local = [inverse @ (shoulder-base+delta @ (pt-shoulder)) for pt in points]
                if angle and metal.overlap(BVHTree.FromPolygons(local, skin)):
                    continue
                choices.append(shoulder+delta @ (poles[side]-shoulder))
                coords.append([*e, *(shoulder+delta @ (pose['elbow.'+side][0]-shoulder))])
                scores.append(1200*max(0, .002-clearance)**2+max(0, .095-clearance)**2+
                              .00000002*angle**2)
            if endpoint and solve_carry:
                # Lock the same clear elbow on both sides of the loop.
                best = int(np.argmin(scores))
                choices, coords, scores = [choices[best]], [coords[best]], [scores[best]]
            trace.append(choices)
            coords = np.array(coords)
            scores = np.array(scores)
            if previous is not None:
                jump = ((coords[:,None,:]-previous[None,:,:])**2).sum(axis=2)
                paths = cost[None,:]+jump*2
                parents.append(paths.argmin(axis=1))
                scores += paths.min(axis=1)
            previous, cost = coords, scores
        index = 0
        for f in reversed(range(len(trace))):
            frames[f][1][side] = trace[f][index]
            if f:
                index = parents[f-1][index]


def links(folder, world, lead_in, labels):
    """Takeover positions and velocities in the same world frame as the samples."""
    entries = []
    exits = [(7.25, 8.75, 'left'), (15, 16.5, 'airborne'),
             (19.25, 21.5, 'right then both'), (26.5, 27.75, 'left'),
             (33, 33.5, 'right'), (36.5, 38, 'right')]
    if lead_in:
        exits = [(hit, tick, side) for _, _, hit, _, tick, side in lead_in.events]
    for hit, tick, support in exits:
        f = round(4*tick)
        tracks = world[f]['tracks']
        def point(key, i=f):
            return Vector(world[i]['tracks'][key][:3])
        def velocity(key):
            return (point(key, f+1)-point(key, f-1))*40
        slides = (lead_in.grips(tick) if lead_in else
                  [sample(curve, clock(tick))[0] for curve in (LEFT, RIGHT)])
        grip = dict(zip(('left', 'right'), slides))
        relative = point('centre')-point('hips')
        entries.append(dict(after=labels[hit], contact=hit, tick=tick,
                            hands_from_butt=grip, weight=support,
                            blade_side='left' if relative.x > 0 else 'right',
                            travel_speed=velocity('hips').xy.length,
                            hips_velocity=list(velocity('hips')),
                            blade_velocity=list(velocity('centre')), pose=tracks))
    if lead_in:
        (folder/'links.json').write_text(json.dumps(entries, indent=2))
    else:
        (folder.parent/'links.json').write_text(json.dumps(dict(main=entries), indent=2))


def build(folder, lead_in=None):
    end = lead_in.end if lead_in else END
    labels = MARKS
    if lead_in:
        labels = {0:'Carry', **{e[2]:e[0] for e in lead_in.events}}
    folder.mkdir(parents=True, exist_ok=True)
    if (folder/'main.blend').exists():
        raise FileExistsError('Choose another directory to preserve the existing take')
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
    scene.render.resolution_x, scene.render.resolution_y = 896, 504
    scene.render.resolution_percentage = 100
    scene.render.image_settings.compression = 10
    controls = rig.armature(scene)
    c = rig.controls()
    for hand in ('Hand.r', 'Hand.l'):
        c[hand].id_properties_ui('slide').update(min=0, max=2.1)
    target, poses = stage(scene)
    for t, label in labels.items():
        scene.timeline_markers.new(label, frame=round(t*4))
    angles = {'l':[], 'r':[]}
    for f in range(end*4+1):
        draw(f/4, angles, lead_in=lead_in)
    # Smooth the pole channels independently of the hand contacts.
    poles = {hand:[sum((5-abs(j))*values[min(max(f+j, 0), end*4)] for j in range(-4, 5))/25
                   for f in range(end*4+1)] for hand, values in angles.items()}
    if hasattr(lead_in, "drive"):
        poles["l"][-1] = poles["l"][0]
    world, frames = [], []
    for f in range(end*4+1):
        scene.frame_set(f)
        draw(f/4, angles, poles, lead_in)
        t = lead_in.clock(f/4) if lead_in else clock(f/4)
        target_pose = sample(poses, t)
        if lead_in and 9 <= lead_in.drawing(f/4) <= lead_in.ground+5:
            target_pose = lead_in.target(lead_in.drawing(f/4))
        x, y, z, spin, bank, bend = target_pose
        target.location = v(x, y, z)
        target.rotation_quaternion = turn(Y, bank) @ fold(bend) @ yaw(spin)
        target.keyframe_insert('location', frame=f)
        target.keyframe_insert('rotation_quaternion', frame=f)
        # Land on the diagonal. Hold the line through the thrust and
        # square up on the recoil between the two supporting steps.
        angle = approach(t)
        if angle:
            pivot = v(0, 2.6, 0)
            rotate = yaw(angle)
            for name in ('Pelvis', 'Hammer', 'toe.r', 'toe.l', 'PoleLeg.r', 'PoleLeg.l',
                         'PoleArm.r', 'PoleArm.l'):
                bone = c[name]
                rig.transform(bone, pivot+rotate @ (rig.at(bone)-pivot))
            for name in ('Pelvis', 'Waist', 'Chest', 'Look', 'Hammer'):
                bone = c[name]
                bone.rotation_euler = (rotate @ rig.rotation(bone)).to_euler('XYZ', bone.rotation_euler)
        if not f:
            rig.initial_keys(c)
        else:
            for name in ('Pelvis', 'Hammer', 'toe.r', 'toe.l', 'PoleLeg.r', 'PoleLeg.l', 'PoleArm.r', 'PoleArm.l'):
                rig.key(c[name], 'location')
            for name in ('Pelvis', 'Waist', 'Chest', 'Look', 'Hammer'):
                rig.key(c[name], 'rotation_euler')
            for hand in ('Hand.r', 'Hand.l'):
                rig.key(c[hand], 'slide')
        frames.append((rig.pose(), {k:rig.at(c['PoleArm.'+k]) for k in 'lr'}))
    scene.frame_set(0)
    elbows(scene, c, frames, hasattr(lead_in, 'drive'))
    for f, (_, targets) in enumerate(frames):
        scene.frame_set(f)
        for k, target in targets.items():
            bone = c['PoleArm.'+k]
            rig.transform(bone, target)
            rig.key(bone, 'location')
        solved = rig.pose()
        rig.display(solved)
        over = scene.objects['Over']
        root = sum((frames[min(end*4, max(0, f+4*i))][0]['hips'][0]
                    for i in range(-3, 4)), Vector())/7
        root.z = 0
        over.location = root+v(-3, -3.1, 3.12)
        over.keyframe_insert('location', frame=f)
        base, rotation = solved['hammer']
        tracks = {name: [*solved[name][0], *solved[name][1]]
                  for name in ('hips', 'chest', 'head', 'toe.l', 'toe.r')}
        for name, offset in [('butt', Vector()), ('tip', POINT), ('centre', CENTRE)]:
            tracks[name] = [*(base+rotation @ offset), *rotation]
        world.append(dict(tracks=tracks))
        for name in solved:
            obj = scene.objects[name]
            obj.keyframe_insert('location', frame=f)
            obj.keyframe_insert('rotation_quaternion', frame=f)
    links(folder, world, lead_in, labels)
    (folder/'world.json').write_text(json.dumps(world))
    if lead_in:
        g = lead_in.ground
        pins = getattr(lead_in, "pins", [[g+25, g+25.5], [g+26.5, g+29]])
        events = [(n, a, h, b) for n, a, h, b, _, _ in lead_in.events]
        scene['poses'] = [float(i) for i in lead_in.poses]
    else:
        pins = [[33, 33.5], [34.5, 37]]
        bounds = [(0, 10), (10, 17), (17, 22.75), (24.5, 28.5), (28.5, 33), (33.5, 39)]
        events = [(labels[h], a, h, b) for h, (a, b) in zip(list(labels)[1:], bounds)]
    swings = [dict(name=n, start=a, contact=h, end=b,
                   grip='short' if n in ('Wheel I', 'Wheel II', 'Butt') else 'long')
              for n, a, h, b in events]
    marks = dict(tool='centre', mass='centre', swings=swings, handovers=[],
                 ends=[[0, 0], [end, end]], first_contact_by=11, pins=pins)
    (folder/'marks.json').write_text(json.dumps(marks, indent=2))
    controls.animation_data.action.name = 'Scythe • Main'
    scene.camera = scene.objects["Over"]
    controls.hide_set(True)
    scene.frame_set(0)
    bpy.ops.wm.save_as_mainfile(filepath=str(folder/'main.blend'))


if __name__ == '__main__':
    build(Path(sys.argv[-1]).resolve())
