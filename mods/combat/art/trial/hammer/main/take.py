"""Continuous main attack. Run with Blender from a fresh scene, see README."""
from bisect import bisect_left
from itertools import accumulate
import math
import sys
from pathlib import Path

import bpy
from mathutils import Vector, Quaternion

ART = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ART))
import hammer_rig as rig


# Tick, travel, lateral shift, advance, belt height, belt and chest yaw, fold, bank.
BODY = [
    (0, 0, 0, 0, .59, -36, -72, 8, 0),
    (5, .025, -.09, -.03, .42, -25, -78, 28, -11),
    (10, .09, -.04, .03, .31, 18, -28, 51, -12),
    (14, .15, .06, .06, .34, 51, 32, 45, 9),
    (18, .20, .10, .07, .43, 58, 68, 19, 6),
    (22, .26, .09, .07, .54, 30, 51, -18, -18),
    (26, .31, .02, .06, .52, -5, 12, -48, -14),
    (30, .36, -.09, .04, .44, -18, -28, -42, 9),
    (34, .40, -.04, .05, .35, 4, -53, -14, 16),
    (37, .43, .06, .10, .39, 21, -31, 8, 9),
    (40, .47, .12, .15, .53, 26, 12, 9, 3),
    (43, .55, .10, .12, .49, 33, 67, 13, 13),
    (46, .61, .05, .06, .37, 41, 112, 25, -9),
    (49, .61, -.07, .04, .29, -28, -82, 55, 34),
    (54, .61, .04, -.02, .32, -22, -39, 91, 30),
    (59, .61, .07, -.03, .27, -21, -23, 106, 23),
    (65, .61, -.02, -.01, .29, -24, -38, 84, 16),
    (70, .61, -.11, .02, .30, -29, -53, 57, 16),
    (74, .63, -.16, -.04, .36, -23, -66, 12, -4),
    (78, .66, -.19, -.01, .52, -8, -37, -26, -16),
    (81, .69, -.33, .03, .65, 10, -19, -45, -14),
    (85, .76, -.28, .04, .74, 22, 0, -56, 33),
    (88, .87, -.05, .08, .68, 14, -8, -42, 30),
    (91, 1.04, .03, .03, .57, -8, -14, -27, 14),
    (94, 1.10, .08, .04, .49, -21, 0, -18, 5),
    (97, 1.13, .09, .11, .36, -19, 3, 27, -4),
    (99, 1.13, .09, .13, .30, -14, 8, 75, -7),
    (101, 1.13, .09, .13, .26, -12, 9, 89, -10),
]
# Tick, shaft yaw and elevation, grip midpoint in chest yaw space from
# shoulder centre, right palm distance along the shaft. Left starts at -.33.
TOOL = [
    (0, -171, -4, 0, .35, -.33, 0),
    (5, -151, -5, 0, .32, -.20, .06),
    (9, -86, 0, 0, .34, -.09, .12),
    (13, -8, 5, 0, .34, -.08, .11),
    (16, 47, 29, 0, .38, .01, .09),
    (20, 99, 49, .02, .40, .17, .04),
    (24, 145, 51, 0, .42, .30, 0),
    (27, 184, 45, 0, .44, .32, -.09),
    (30, 221, 37, 0, .45, .25, -.11),
    (34, 268, 29, 0, .47, .02, -.12),
    (37, 302, 4, 0, .47, -.08, -.12),
    (40, -23, 4, 0, .51, .03, -.13),
    (41, 3, 13, 0, .52, .11, -.13),
    (43, 60, 29, -.03, .46, .15, -.13),
    (46, 131, 24, 0, .38, -.13, -.12),
    (49, -547, -20, -.08, .32, -.29, -.06),
    (54, -564, -26, -.50, -.12, -.24, -.20),
    (59, -564, -26, -.50, -.18, -.24, -.23),
    (65, -558, -26, -.44, -.07, -.24, -.16),
    (71, -551, -24, -.36, .07, -.23, -.06),
    (76, -541, -25, -.16, .23, -.14, .14),
    (81, -522, -28, -.22, .28, .01, .14),
    (85, -536, -24, -.24, .35, .18, .13),
    (88, -531, -10, -.15, .40, .32, .02),
    (91, -535, 19, -.05, .43, .41, -.12),
    (94, -540, 65, 0, .43, .44, -.14),
    (96, -540, 110, 0, .45, .32, -.15),
    (98, -540, 164, 0, .52, .05, -.15),
    (99, -540, 188, 0, .48, -.10, -.13),
    (101, -540, 191, 0, .39, -.10, -.08),
]
# World toe paths. Only the unloaded leg advances.
LEFT = [(0, .2, .22, 0), (3, .2, .22, 0), (14, .39, .49, .21),
        (27, .46, .70, 0)]
RIGHT = [(0, -.22, -.07, 0)]
STEP = [(74, .51, .18, 0), (78, .34, .42, .14), (82, .15, .77, .37),
        (85, .12, 1.21, .62), (88, .16, 1.47, .38), (91, .25, 1.51, 0)]
# Left fist relative to shoulder in world axes, blended off the butt.
FREE = [(47, 0, .15, .3, -.15), (51, .75, .18, .38, -.13),
        (55, 1, .09, .49, -.08), (60, 1, .09, .45, -.19),
        (66, 1, .14, .49, .15), (71, 1, .20, .33, .37),
        (76, 1, .38, .0, .35), (80, 1, .42, -.21, .22),
        (82, .85, .39, .06, .22), (85, .41, .06, .27, .31),
        (87, 0, -.19, .30, .25)]
RETURN = [
    (105, 1.13, .00, -.04, .33, -19, -3, 82, -6),
    (110, 1.13, -.10, -.10, .44, -38, -27, 51, -18),
    (115, 1.13, -.10, -.04, .49, -53, -56, 38, -20),
    (120, 1.13, .01, .02, .54, -57, -88, 20, -11),
    (125, 1.13, *BODY[0][2:]),
]
BACK = [
    (105, -540, 193, 0, .34, -.18, .02),
    (110, -550, 201, 0, .46, -.32, .15),
    (115, -615, 186, -.04, .30, -.31, .21),
    (120, -691, 186, 0, .30, -.32, .06),
    (125, -711, 184, 0, .35, -.33, 0),
]


def opening(direct):
    if direct:
        BODY[1:13] = [
            (6, .07, -.12, .03, .43, -17, -65, 28, -8),
            (12, .17, -.04, .05, .34, 5, -52, 32, 5),
            (19, .27, .07, .09, .38, 24, -36, 4, 19),
            (25, .35, .02, .07, .49, 29, -28, -21, 29),
            (30, .40, .04, .06, .49, 28, -15, -40, 19),
            (33, .40, .07, .09, .40, 26, 5, -49, 8),
            (35, .40, .10, .12, .33, 32, 34, -38, -9),
            (37, .40, .10, .09, .41, 2, 54, -10, -11),
            (40, .47, .12, .12, .53, -20, -4, 6, 0),
            (43, .55, .10, .09, .49, -48, -69, 13, -14),
            (46, .61, .02, .06, .37, -51, -112, 25, 9)]
        TOOL[1:15] = [
            (8, -183, -7, 0, .37, -.20, .08),
            (16, -186, -6, 0, .39, -.06, .06),
            (24, -188, -1, 0, .40, .12, -.11),
            (30, -192, 7, 0, .43, .34, -.12),
            (34, -207, 5, 0, .42, .12, -.12),
            (36, -233, -5, .01, .45, -.03, -.12),
            (38, -281, -8, 0, .48, -.11, -.13),
            (40, -337, 3, 0, .51, .03, -.13),
            (41, -363, 12, 0, .52, .11, -.13),
            (43, -420, 29, .03, .46, .15, -.13),
            (46, -491, 24, 0, .38, -.13, -.12)]
        RIGHT.extend([(41, -.22, -.07, 0), (44, -.52, .44, .17), (47, -.54, .69, 0),
                      (115, -.54, .69, 0), (119, -.31, .99, .09), (123, -.22, 1.06, 0)])
        LEFT.extend([(47, .46, .70, 0), (50, .47, .45, .12), (53, .51, .18, 0),
                     *STEP, (109, .25, 1.51, 0), (112, .21, 1.43, .12), (115, .2, 1.35, 0)])
    else:
        LEFT[:] = [(0, .2, .22, 0), (3, .2, .22, 0), (8, .37, .4, .17),
                   (11, .39, .48, 0), (26, .39, .48, 0), (30, .47, .63, .15),
                   (34, .46, .70, 0)]
        RIGHT.extend([(14, -.22, -.07, 0), (20, -.33, .04, .16), (25, -.44, .14, 0)])
        BODY[:] = [(t, d, -x, y, h, -belt, -twist, bend, -bank)
                   if 49 <= t <= 101 else (t, d, x, y, h, belt, twist, bend, bank)
                   for t, d, x, y, h, belt, twist, bend, bank in BODY]
        TOOL[:] = [(t, -az-360, el, -x, y, z, slide) if 49 <= t <= 101 else
                   (t, az-360 if t < 40 else az, el, x, y, z, slide)
                   for t, az, el, x, y, z, slide in TOOL]
        # After ground arrest pull back around the right boot to carry.
        TOOL[-5:] = [(t, az+720, *row) for t, az, *row in BACK]
        LEFT.extend([(106, .46, .70, 0), (109, .43, 1.08, .08), (111, .2, 1.35, 0)])
        RIGHT.extend([(42, -.44, .14, 0), (45, -.48, .14, .10), (48, -.51, .18, 0),
                      (64, -.51, .18, 0), (76, -.39, .36, .11),
                      (82, -.25, .80, .34), (85, -.21, 1.21, .62),
                      (88, -.19, 1.47, .38), (91, -.25, 1.51, 0),
                      (111, -.25, 1.51, 0), (118, -.29, 1.29, .12), (124, -.22, 1.06, 0)])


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


def midpoint(point, axis, span, shoulders, released):
    for _ in range(64):
        old = point
        for sign in ([1, -1] if not released else [-1]):
            base = shoulders[sign]+axis*(sign*span)
            point = base+limit(point-base)
        if (point-old).length < .000001:
            break
    return point


Z = Vector((0, 0, 1))
Y = Vector((0, 1, 0))
CORNERS = [Vector((u*j/2, offset+w*k/2, z))*rig.BASE
           for a, b, w, u, _, offset in rig.HAMMER.parts
           for z in (a, b) for j in (-1, 1) for k in (-1, 1)]


def pose(t, previous, direct, correction=0):
    c = rig.controls()
    d, x, y, height, belt, twist, bend, bank = sample(BODY, t)
    root = v(0, d, 0)
    sink, = sample([(18, 0), (23, .09), (26, .09), (30, 0), (37, 0), (40, .07),
                    (42, .06), (45, 0), (88, 0), (91, .065), (94, 0),
                    (105, 0), (110, .09), (114, 0)], t)
    hip = v(x, y, height-sink)
    if not direct:
        load, = sample([(0, 0), (6, .055), (12, 0), (28, 0), (34, .045),
                        (39, 0), (103, 0), (109, .04), (117, 0)], t)
        hip.z -= load
        bend += 100*load
        arch, = sample([(17, 0), (26, 6), (32, 0), (75, 0), (84, 5), (89, 0)], t)
        bend -= arch
        reach, = sample([(85, 0), (91, 1), (94, 1), (96, .35), (97, 0)], t)
        twist += 35*reach
        bank -= 18*reach
        tuck, = sample([(91, 0), (94, 7), (95.5, 17), (97.5, 0)], t)
        bank -= tuck
        open_side, = sample([(46, 0), (53, 1), (70, 1), (83, .62), (88, .40), (91, .25), (94, 0)], t)
        twist += (135-twist)*open_side
        soften, = sample([(46, 0), (54, 9), (59, 24), (65, 8), (70, 0)], t)
        bend -= soften
        if 59 < t < 88:
            bend, bank = sample([(59, 82, -23), (68, 58, -16), (74, 16, -4),
                                 (80, -34, 5), (85, -56, -37), (88, -42, -37)], t)
        if 40 < t < 54:
            bend, bank = sample([(40, 9, 3), (43, 19, 8), (46, 37, -14),
                                 (49, 49, -23), (54, 82, -30)], t)
    pelvis = yaw(belt)
    chest = yaw(twist) @ fold(bend) @ turn(Y, bank)
    waist = yaw((belt+twist)/2) @ fold(bend*.63) @ turn(Y, bank*.38)
    nod, tilt = sample([(30, -45, 89), (32, -91, 46), (33, -100, 24),
                        (35, -99, -44), (37, -61, -61), (40, -8, 0),
                        (45, -8, 0), (54, 34, 8), (60, 42, 12), (71, 14, 3),
                        (81, -19, 4), (87, -22, 66), (89, -17, 90), (91, -18, 90), (94, -26, 83), (95, -28, 76), (96, -29, 19),
                        (100, 6, 0), (108, 3, 2), (119, 10, 0), (131, 4, 0)], t)
    if not direct:
        if t < 40:
            nod, tilt = sample([(0, 4, 0), (10, 12, -6), (16, 2, -16),
                                (21, -23, -66), (25, -61, -65), (27, -98, -35),
                                (30, -98, 42), (34, -38, 53), (40, -8, 0)], t)
        elif t <= 101:
            tilt = -tilt
    if direct and t < 33:
        nod, tilt = sample([(0, 4, 0), (10, 9, 12), (17, -15, 76), (22, -19, 91),
                            (27, -30, 92), (30, -52, 84), (30.5, -72, 97), (31.5, -102, 21), (33, -100, 24)], t)
    look = yaw(twist*.18) @ fold(nod) @ turn(Y, tilt)
    feet = {}
    for side, sign in rig.SIDES.items():
        toe = v(*sample(LEFT if sign > 0 else RIGHT, t))
        rig.transform(c['toe.'+side], toe)
        c['Leg.'+side]['pivot'] = 2
        feet[side] = toe-root-pelvis @ v(rig.RIG['leg_'+side][1][0]*rig.P, 0, 0)
    if not direct and 46 < t < 94:
        # Draw the loaded rebound in world space, independent of drum spacing.
        u = playback(t)
        mix, = sample([(46, 0), (51, 1), (91, 1), (94, 0)], t)
        hip = hip.lerp(belt_position(u)-root, mix)
    for _ in range(12):
        for foot in feet.values():
            delta = hip-foot
            if delta.length > .719:
                hip = foot+delta.normalized()*.719
            if delta.length < .416:
                hip = foot+delta.normalized()*.416
    for side, sign in rig.SIDES.items():
        pole = yaw(belt*.32) @ v(sign*.64, .95, .25)
        if side == ('l' if direct else 'r'):
            knee, = sample([(78, 0), (82, .65), (85, 1), (87, 1), (91, 0)], t)
            pole = pole.lerp(v(sign*.14, .9, 1.67), knee)
        if not direct:
            spread, = sample([(44, 0), (49, 1), (58, 1), (69, 0)] if sign > 0 else
                             [(92, 0), (98, 1), (109, 1), (112, 0)], t)
            pole += (v(-.84, .1, 0) if sign > 0 else v(-.9, -.6, .1))*spread
        rig.transform(c['PoleLeg.'+side], root+pole)
        rig.transform(c['PoleArm.'+side], root+hip+chest @ v(sign*.91, -.35, .05))
    rig.transform(c['Travel'], root)
    rig.transform(c['Pelvis'], hip, pelvis)
    for name, q in [('Chest', chest), ('Waist', waist), ('Look', look)]:
        c[name].rotation_euler = q.to_euler('XYZ', c[name].rotation_euler)
    neck = root+hip-rig.pixels(*rig.down(*map(rig.file_turn, (chest, waist, pelvis))))
    shoulders = {s: neck+chest @ rig.pixels(5*s, 2, 0) for s in (-1, 1)}
    az, el, side, push, lift, slide = sample(TOOL, t)
    want = neck+chest @ rig.pixels(0, 2, 0)+yaw(twist) @ v(side, push, lift)
    # Draw the butt out from under the chin while casting.
    choke, = sample([(0, 0), (7, 0), (12, 1), (23, 1), (27, .75), (32, 1),
                     (35, .9), (41, 1), (46, .3), (49, 0), (82, 0), (88, 1),
                     (109, 1), (116, .2), (123, 0)], t)
    slide = slide*(1-choke)-.29*choke
    shift, = sample([(21, 0), (24, .16), (36, .16), (39, 0)], t)
    slide -= shift
    anchor = -.33-.20*choke-.055*shift/.16
    if not direct:
        slide, anchor = sample([(0, 0, -.33), (6, -.34, -.55), (12, -.41, -.59),
                                (17, -.41, -.58), (21, -.47, -.61), (28, -.39, -.58), (37, -.39, -.59),
                                (41, -.32, -.56), (46, -.42, -.59), (52, -.57, -.61),
                                (80, -.53, -.61), (88, -.39, -.58), (96, -.39, -.50),
                                (99, -.35, -.57), (110, -.39, -.59), (116, -.38, -.59),
                                (121, -.14, -.40), (125, 0, -.33)], t)
    span = (slide-anchor)/2
    free, *offset = sample(FREE, t)
    catch = [(81, 1), (87, 0)]
    release, = sample([(47, 0), (52, 1)]+catch, t)
    lower, = sample([(0, 0), (9, 0), (15, .15), (20, .35), (22, .49), (24, .27), (27, 0),
                     (34, .07), (38, .11), (43, .28), (46, 0), (93, 0), (97, .12),
                     (101, .09), (112, .06), (118, 0)], t)
    if t >= 27:
        want.z -= lower
    if not direct and t < 39:
        over, x, y, z = sample([(15, 0, .28, .33, -.12), (20, 1, .34, .22, .02),
                                (24, 1, .32, .12, .26), (27, 1, .06, .08, .41),
                                (30, 1, -.22, .12, .32), (34, 1, -.39, .29, .02),
                                (37, 1, -.23, .41, -.18), (39, 0, -.09, .43, -.13)], t)
        want = want.lerp(neck+v(x, y, z), over)
    if direct and t < 39:
        path = [(0, 0, -.40, .12, -.30), (9, .7, -.44, .11, -.25),
                (16, 1, -.47, .07, -.12), (23, 1, -.45, .09, .14),
                (29, 1, -.29, .04, .50)]
        over, x, y, z = sample(path+[(33, 1, -.08, .12, .41),
                                    (35, 1, .10, .22, .38), (37, 1, .25, .50, .10),
                                    (39, 0, .35, .4, -.10)], t)
        want = want.lerp(neck+v(x, y, z), over)
    if 81 < t < 101:
        over, x, y, z = sample([(81, 0, -.44, .15, 0), (85, .75, -.45, .12, .05),
                                (88, 1, -.35, .23, .34), (91, 1, -.30, .08, .39),
                                (93, 1, -.33, .16, .42), (95, 1, -.24, .49, .26),
                                (96, 1, -.07, .58, .04), (98, 1, 0, .48, -.17),
                                (101, 0, 0, .4, -.2)], t)
        want = want.lerp(neck+v(x if direct else -x, y, z), over)
    if not direct:
        weight, = sample([(45, 0), (51, 1), (77, 1), (84, 0)], t)
        want = want.lerp(neck+v(.40, .04, -.12), weight)
    if not direct and 45 < t < 91:
        # Keep the drum travelling around the moving belt as the knee folds.
        blend, bearing = sample([(45, 0, 108), (48, 1, 139), (54, 1, 148),
                                 (60, 1, 149), (70, 1, 152), (80, 1, 157),
                                 (87, 1, 168), (89, 1, 171),
                                 (91, 0, 175)], t)
        base = az
    else:
        blend = 0
    if not direct:
        sweep, = sample([(91, 0), (94, 2), (95, 3), (96, -2), (97.25, -1.6), (98, -.58),
                          (100, 1.9), (102, 2.2), (106, 0)], t)
        az += sweep
    if not direct:
        # Set the grip in front of the breastplate as the chest folds.
        amount, lateral, depth, height = sample([
            (3, 0, 0, .39, -.10), (7, 1, 0, .39, -.09),
            (14, 1, 0, .39, -.07), (19, 1, -.09, .33, -.12),
            (23, 1, -.05, .34, -.12), (26, 1, 0, .35, -.10),
            (29, 0, 0, .36, -.10), (46, 0, 0, .37, -.08),
            (50, 1, -.34, .35, -.03), (65, 1, -.58, .33, -.08), (72, 1, -.18, .34, -.08),
            (79, 1, .12, .39, -.23), (84, 1, .17, .35, -.32),
            (88, 0, 0, .37, -.08), (96, 0, 0, .36, -.07),
            (98, 1, 0, .34, .02), (104, 1, 0, .30, .05),
            (109, 0, 0, .36, -.12)], t)
        guide = want.lerp(neck+chest @ v(lateral, depth, height), amount)
    else:
        guide = want
    for iteration in range(24):
        axis = yaw(az) @ fold(90-el) @ Z
        # Transport the drum by the shortest swing of its shaft.
        if previous is None:
            q = yaw(-171) @ fold(94) @ yaw(96)
        else:
            q = Quaternion(axis, correction) @ (previous @ Z).rotation_difference(axis) @ previous
        mid = midpoint(guide, axis, span, shoulders, release == 1)
        if 0 < release < 1:
            mid = midpoint(mid.lerp(midpoint(guide, axis, span, shoulders, True), release),
                           axis, span, shoulders, True)
        origin = mid+axis*(span-slide)
        low = origin.z+min((q @ p).z for p in CORNERS)
        if not direct and 82 < t < 91 and iteration == 0:
            # Ease the transition from floor support to free flight.
            margin = .11*min(1, (t-82)/2, (91-t)/2)
            if -margin < low < margin:
                el += (margin-low)**2/(4*margin)*27
                continue
        if blend:
            ray = origin+axis*rig.CENTER-root-hip
            angle = math.degrees(math.atan2(ray.x, -ray.y)) % 360
            step = blend*(bearing-angle)+(1-blend)*(base-az)
            if abs(step) > .001:
                az += max(-6, min(6, step*.55))
                if low >= -.0001:
                    continue
        if low >= -.0001:
            break
        el += (-low)*26*(1 if math.cos(math.radians(el)) > 0 else -1)
    rig.transform(c['Hammer'], origin, q)
    c['Hand.r']['slide'] = slide
    c['Hand.l']['slide'] = anchor
    c['Hand.l']['free'] = int(free > 0)
    start = shoulders[1]
    reach = (mid-axis*span-start).lerp(v(*offset), free)
    rig.transform(c['Hand.l'], start+limit(reach))
    if not direct:
        # Open the elbows around the line from shoulder to fist. Leave
        # the socket and transported shaft alone, including at regrip.
        right, left = sample([
            (0, 0, 0), (4, 24, 85), (9, 0, 72), (13, -15, 55),
            (18, -73, 38), (23, -111, 32), (31, -60, 80),
            (40, -53, 70), (47, -97, 24), (55, -85, 0),
            (70, -73, 0), (77, 0, 22), (81, 51, 31),
            (85, 31, -46), (88, -51, -110), (92, -95, -53),
            (98, -71, 12), (109, -81, 20), (115, -43, 63),
            (120, 0, 80), (125, 0, 0)], t)
        for side, sign in rig.SIDES.items():
            pole = c['PoleArm.'+side]
            shoulder = shoulders[sign]
            fist = mid+axis*span if sign < 0 else start+limit(reach)
            rotation = turn(fist-shoulder, right if sign < 0 else left)
            rig.transform(pole, shoulder+rotation @ (rig.at(pole)-shoulder))
    return q


def pace(times, direct, cut):
    """Space the whole pose by distance travelled by the drum."""
    lead = ([(0, .2), (5, 2), (11, 3.5), (16, 6.8)] if direct else
            [(0, .2), (7, 9), (12, 11), (18, 10), (28.5, 6.2), (31, 7.4)])
    profiles = [lead+[(37-cut, 10), (41-cut, 17), (43.5-cut, 21.2), (47-cut, 16), (50-cut, 12), (52-cut, 6 if direct else 4.65), (57-cut, .15)],
                [(79, 2.1), (82, 3.5), (85, 3.1), (89, 3.9),
                 (92, 5.1), (96, 12), (99, 20 if direct else 24), (101.25, 21 if direct else 26)],
                [(108, 1.5), (113, 3.2), (119, 9), (123, 7), (128, .1)]]
    for profile in profiles:
        start, end = profile[0][0], profile[-1][0]
        a, b = (0, times.index(54)) if start == 0 else (times.index(start-3), times.index(end-3))
        goal = list(accumulate((sample(profile, j/4+.125)[0]
                               for j in range(start*4, int(end*4))), initial=0))
        for _ in range(6 if start == 0 else 3):
            # Repeat to account for the changing support corner at the floor.
            seen = []
            q = None
            for j in range(b+1):
                q = pose(times[j], q, direct)
                if j >= a:
                    seen.append(rig.at(rig.controls()['Hammer'])+q @ rig.PATCH['centre'])
            arc = list(accumulate(((y-x).length for x, y in zip(seen, seen[1:])), initial=0))
            old = times[a:b+1]
            for i, value in enumerate(goal[1:-1], 1):
                d = value*arc[-1]/goal[-1]
                k = bisect_left(arc, d)
                f = (d-arc[k-1])/(arc[k]-arc[k-1])
                times[a+i] = old[k-1]+f*(old[k]-old[k-1])


def push_path():
    # Space the belt by distance around a single arc over the standing foot.
    knots = [(39, .04, .62, .27), (42, -.04, .59, .24),
             (45, .025, .598, .31), (48, .155, .65, .52),
             (51, .222, .79, .67), (54, .114, .929, .595),
             (57, -.018, 1.052, .495), (60, -.05, 1.12, .45)]
    points = [v(*sample(knots, i/16)) for i in range(42*16, 60*16+1)]
    arc = list(accumulate(((b-a).length for a, b in zip(points, points[1:])), initial=0))
    speed = [(42, .08), (45, .95), (49, 1.85), (52, 1.66), (56, 1.28), (60, .24)]
    travel = list(accumulate((sample(speed, 42+(i+.5)/16)[0] for i in range(len(points)-1)), initial=0))

    def position(t):
        if t <= 42:
            return v(*sample(knots, t))
        index = min((t-42)*16, len(points)-1)
        j = min(int(index), len(points)-2)
        d = (travel[j]+(index-j)*(travel[j+1]-travel[j]))*arc[-1]/travel[-1]
        k = min(bisect_left(arc, d), len(points)-1)
        return points[k-1].lerp(points[k], (d-arc[k-1])/(arc[k]-arc[k-1]))

    return position


belt_position = push_path()
REBOUND = [(46, 38), (49, 39.6), (53, 41.5), (60, 42.85), (68, 44.8),
           (74, 47), (81, 50), (85, 52), (89, 55.6), (92.1, 58), (95, 60.4)]


def playback(t):
    low, high = 38, 60.4
    for _ in range(16):
        mid = (low+high)/2
        if sample(DRAWINGS, mid)[0] < t:
            low = mid
        else:
            high = mid
    return (low+high)/2


DRAWINGS = [(tick, key) for key, tick in REBOUND]

# Playback ticks against the earlier three-contact take. Extend either
# end to keep a nonzero tangent where the original already eases.
CLOCK = [(-2, -2.6), (0, 0), (7, 8.8), (12, 14.5), (17, 20.2),
         (25, 31.1), (29, 35.58), (32, 39), (36, 43.55), (39.5, 48),
         (42, 52), (44, 58), (47, 63), (51, 68), (55, 74),
         (59, 81.08), (62, 84.75), (64, 87.12), (69, 94),
         (76, 103), (84, 113), (86, 115.35)]


def dummy(target, cut):
    """Player-height practice figure. Give ground, recover, then topple."""
    wood = (.48, .21, .13)
    leather = (.21, .10, .08)
    rig.box(target, (0, 0, 1.07), (.46, .31, .64), wood)
    rig.box(target, (0, 0, 1.59), (.42, .42, .42), wood)
    rig.box(target, (0, 0, 1.60), (.43, .43, .07), leather)
    for sign in (-1, 1):
        rig.box(target, (sign*.31, 0, 1.08), (.14, .21, .57), leather)
        rig.box(target, (sign*.13, 0, .38), (.20, .26, .76), leather)
    poses = [(0, 0, 2.99, 0, 0, 0), (42.75 if cut == 19 else 43, 0, 2.99, 0, 0, 0),
             (46, -.10, 3.24, .08, 19, -26), (51, -.15, 3.52, 0, 8, -7),
             (57, -.08, 3.49, 0, -4, 5), (66, 0, 3.48, 0, 0, 0)]
    if cut != 19:
        poses[2] = (46, -.19, 3.35, .08, 19, -26)
        poses[1:1] = [(18.5, 0, 2.99, 0, 0, 0), (21, -.05, 3.07, .02, 7, -10),
                      (25, -.04, 3.04, 0, 3, 2), (32, 0, 2.99, 0, 0, 0)]
    poses.extend([(99.75, 0, 3.48, 0, 0, 0), (102, 0, 4.06 if cut == 19 else 4.4, .14, 61, 5),
                      (105, 0, 4.40, .21, 90, 0), (107, 0, 4.44, .20, 85, 0),
                      (110, 0, 4.46, .21, 90, 0)])
    for t, x, y, z, pitch, bank in poses:
        if cut != 19:
            x, bank = -x, -bank
        target.location = v(x, y, z)
        target.rotation_quaternion = fold(pitch) @ turn(Y, bank)
        for prop in ('location', 'rotation_quaternion'):
            tick = max(0, t-cut-(11 if t >= 99 else 0))
            if cut != 19:
                tick = round(sample([(old, new) for new, old in CLOCK], tick)[0]*4)/4
            target.keyframe_insert(prop, frame=tick*4)
    for curve in target.animation_data.action.fcurves:
        for key in curve.keyframe_points:
            key.interpolation = 'LINEAR'


def cameras(scene):
    for name, eye, aim, lens in [
        ('Rear', (3.66, 5.65, 2.65), (0, -.20, 1.37), 31),
        ('Side', (-6.7, -1.28, 1.80), (0, -1.28, 1.60), 29),
        ('Front', (-3.7, -5.8, 1.40), (0, -.19, 1.40), 33),
    ]:
        cam = scene.objects[name]
        cam.parent = scene.objects['root']
        cam.location = eye
        cam.rotation_quaternion = (Vector(aim)-Vector(eye)).to_track_quat('-Z', 'Y')
        cam.data.lens = lens


def build(folder, variant):
    folder.mkdir(parents=True)
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = 80
    scene.frame_start = 0
    scene.render.engine = "BLENDER_WORKBENCH"
    scene.display.shading.color_type = "OBJECT"
    scene.display.render_aa = "FXAA"
    scene.world = bpy.data.worlds.new("Studio")
    scene.world.color = (.29, .34, .41)
    scene.render.resolution_x, scene.render.resolution_y = 480, 320
    scene.render.resolution_percentage = 100
    scene.render.image_settings.compression = 10
    scene["slop_rig"] = rig.SCHEMA
    rig.armature(scene)
    c = rig.controls()
    direct = variant == 'carry'
    cut = 19 if direct else 4
    BODY.extend(RETURN)
    TOOL.extend(BACK)
    opening(direct)
    # Both openings reach the same drawing at 37 minus the opening saving.
    # Spend nine ticks on the settling and rise, easing out of compression.
    def breath(t):
        return min(11, max(0, (t-57)*1.75), max(0, 11+(t-66)*.55))

    times = [j/4 for j in range((117-cut)*4+1)]
    times = [t*34/(37-cut) if t <= 37-cut else
             t+cut-3+breath(t+cut) for t in times]
    scene.frame_end = len(times)-1

    def frame(t):
        return min(range(len(times)), key=lambda i: abs(times[i]-t))

    rig.geometry(scene)
    cameras(scene)
    for obj in scene.objects:
        if obj.type == 'MESH' and obj.parent is None and obj.dimensions.x > 25:
            obj.color = (.44, .50, .55, 1)
    target = scene.objects['Target']
    for part in target.children:
        part.hide_render = True
        part.hide_viewport = True
    pace(times, direct, cut)
    original = times.copy()
    for i in range(10, len(times)-10):
        t = original[i]
        if 71 < t < 94:
            weight = min(1, (t-71)/4, (94-t)/4)
            radius = 10
            times[i] += weight*(sum(original[i-radius:i+radius+1])/(2*radius+1)-t)
    if not direct:
        old = times
        times = []
        for f in range(84*4+1):
            u = sample(CLOCK, f/4)[0]*4
            i = min(int(u), len(old)-2)
            drawing = old[i]+(old[i+1]-old[i])*(u-i)
            if 39.5 < f/4 < 58:
                drawing, = sample(DRAWINGS, f/4)
            times.append(drawing)
        # Keep the same pose arc, including the two end poses, but let
        # the grounded rim cover equal distances in each quarter tick.
        a, b = 43*4, 48*4
        path = [times[a]+(times[b]-times[a])*j/160 for j in range(161)]
        centres = []
        q = None
        for drawing in times[:a]:
            q = pose(drawing, q, False)
        for drawing in path:
            q = pose(drawing, q, False)
            centres.append(rig.at(c['Hammer'])+q @ rig.PATCH['centre'])
        arc = list(accumulate(((y-x).length for x, y in zip(centres, centres[1:])), initial=0))
        for j in range(a+1, b):
            distance = arc[-1]*(j-a)/(b-a)
            k = bisect_left(arc, distance)
            times[j] = path[k-1]+(path[k]-path[k-1])*(distance-arc[k-1])/(arc[k]-arc[k-1])
        scene.frame_end = len(times)-1
    dummy(target, cut)
    q = first = None
    # Settle the nearest equivalent end back into carry as the grip closes.
    # Re-evaluate floor clearance because the supporting corner moves.
    start = 101

    def ease(t):
        u = max(0, (t-start)/(times[-1]-start))
        return u*u*(3-2*u)

    delta = 0
    for _ in range(3):
        last = 0
        q = None
        for t in times:
            amount = delta*ease(t)
            q = pose(t, q, direct, amount-last)
            last = amount
            if first is None:
                first = q
        error = (q.inverted() @ first).to_euler().z
        delta += (error+math.pi/2) % math.pi-math.pi/2
    print("Return adjustment", math.degrees(delta))
    q = None
    last = 0
    for f, t in enumerate(times):
        scene.frame_set(f)
        amount = delta*ease(t)
        q = pose(t, q, direct, amount-last)
        last = amount
        if f == 0:
            rig.initial_keys(c)
        for name in ('Pelvis', 'Chest', 'Waist', 'Look', 'Travel', 'Hammer', 'Hand.l',
                     'toe.l', 'toe.r', 'PoleLeg.l', 'PoleLeg.r', 'PoleArm.l', 'PoleArm.r'):
            b = c[name]
            if not all(b.lock_location):
                rig.key(b, 'location')
            if not all(b.lock_rotation):
                rig.key(b, 'rotation_euler')
        rig.key(c['Hand.r'], 'slide')
        rig.key(c['Hand.l'], 'slide')
        if not f or c['Hand.l']['free'] != was_free:
            rig.key(c['Hand.l'], 'free')
        was_free = c['Hand.l']['free']
    marks = [(12, 'Load'), (30, 'Back'), (40, 'Cross'), (49, 'Knee'), (54, 'Settle')]
    marks.extend([(70, 'Open'), (85, 'Step'), (95, 'Crown'), (99, 'Floor')])
    rig.finish_demo(scene, 'Main • '+variant, [(frame(t), n) for t, n in marks])
    scene.frame_set(0)
    rig.bake(folder/'bake', 0, scene.frame_end, cache=True, scene_file='master.blend')
    bpy.ops.wm.save_as_mainfile(filepath=str(folder/'master.blend'))


if __name__ == '__main__':
    args = sys.argv[sys.argv.index('--')+1:]
    if len(args) != 2 or args[1] not in ('through', 'carry'):
        raise SystemExit("Expected a new directory and through or carry")
    build(Path(args[0]).resolve(), args[1])
